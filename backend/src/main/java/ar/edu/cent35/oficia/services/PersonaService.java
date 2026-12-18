package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.configurations.ApiExceptionHandler.ServicioExternoException;
import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaActualizacionDTO;
import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaRegistroDTO;
import ar.edu.cent35.oficia.dtos.SolicitudesDTO;
import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.models.Usuario.TipoUsuario;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import javax.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Cuentas de personas: alta, perfil, sesión única y recuperación de clave por enlace de un solo uso. */
@Service
public class PersonaService {
    private static final Logger LOG = LoggerFactory.getLogger(PersonaService.class);
    /** Los correos de recuperación salen en otro hilo y después del commit: no retienen la base ni delatan si la cuenta existe. */
    private final ExecutorService envios = Executors.newFixedThreadPool(2, tarea -> {
        Thread hilo = new Thread(tarea, "oficia-envio-correo");
        hilo.setDaemon(true);
        return hilo;
    });
    @PreDestroy
    void cerrarEnvios() { envios.shutdown(); }

    /** Serializa los ingresos de una cuenta: sólo la última versión conserva acceso. */
    @Transactional
    public int iniciarSesionUnica(String email) {
        Persona persona = personaRepository.bloquearParaRecuperacion(normalizarEmail(email))
                .orElseThrow(() -> new IllegalArgumentException("La cuenta no está activa."));
        persona.revocarSesiones();
        return personaRepository.save(persona).getVersionSesion();
    }
    private final PersonaRepository personaRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService correo;
    private final String frontend;
    private final SecureRandom random = new SecureRandom();

    /** Dependencias inmutables por constructor para persistencia y codificación segura. */
    public PersonaService(PersonaRepository personaRepository, PasswordEncoder passwordEncoder,
                          EmailService correo,
                          @Value("${oficia.frontend.url:http://localhost:8080}") String frontend) {
        this.personaRepository = personaRepository;
        this.passwordEncoder = passwordEncoder;
        this.correo = correo;
        this.frontend = frontend;
    }

    /** Valida la entrada, codifica la clave y persiste los datos personales y habilidades. */
    @Transactional
    public Persona crear(PersonaRegistroDTO datos) {
        return crear(datos, false);
    }

    /** Codifica una clave con BCrypt (para guardar un registro pendiente sin dejar la clave en texto plano). */
    public String codificarClave(String clave) {
        if (clave == null || clave.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("La contraseña no puede superar 72 bytes.");
        }
        return passwordEncoder.encode(clave);
    }

    /** Igual que {@link #crear(PersonaRegistroDTO)}, pero la clave del DTO ya viene codificada con {@link #codificarClave}. */
    @Transactional
    public Persona crearConClaveCodificada(PersonaRegistroDTO datos) {
        return crear(datos, true);
    }

    private Persona crear(PersonaRegistroDTO datos, boolean claveYaCodificada) {
        validar(datos);
        String emailNormalizado = datos.getEmail().trim().toLowerCase(Locale.ROOT);
        if (personaRepository.existsByEmailIgnoreCase(emailNormalizado)) {
            throw new IllegalArgumentException("Ya existe una cuenta con ese correo.");
        }

        Persona persona = new Persona(datos.getNombre().trim(), datos.getApellido().trim(),
                emailNormalizado, claveYaCodificada ? datos.getPassword() : passwordEncoder.encode(datos.getPassword()),
                limitar(datos.getLocalidad(), 120, "localidad"));
        persona.setAniosExperiencia(datos.getAniosExperiencia());
        persona.setSectorPrevio(limitar(datos.getSectorPrevio(), 120, "rubro"));
        persona.setNivelEducativo(limitar(datos.getNivelEducativo(), 120, "nivel educativo"));
        persona.setDisponibilidadHoraria(limitar(datos.getDisponibilidadHoraria(), 120, "disponibilidad"));
        persona.setSituacionActual(limitar(datos.getSituacionActual(), 120, "situación actual"));
        persona.setIntereses(limitar(datos.getIntereses(), 300, "intereses"));
        persona.setComentarioLibre(limitar(datos.getComentarioLibre(), 1200, "comentario"));
        persona.setHabilidades(limpiarHabilidades(datos.getHabilidades()));
        persona.setRecibirNotificaciones(datos.isRecibirNotificaciones());
        return personaRepository.save(persona);
    }

    /** Busca el perfil activo de la sesión; evita que el cliente elija el ID de otra persona. */
    @Transactional(readOnly = true)
    public Persona obtenerPorEmail(String email) {
        return personaRepository.findWithHabilidadesByEmailIgnoreCaseAndActivoTrue(normalizarEmail(email))
                .orElseThrow(() -> new IllegalArgumentException("No se encontró un perfil activo para esta cuenta."));
    }

    /** Actualiza los campos propios del perfil sin permitir cambiar el rol ni el correo de acceso. */
    @Transactional
    public Persona actualizar(String email, PersonaActualizacionDTO datos) {
        if (datos == null) throw new IllegalArgumentException("Los datos del perfil son obligatorios.");
        validarNombre(datos.getNombre(), "nombre");
        validarNombre(datos.getApellido(), "apellido");
        Persona persona = obtenerPorEmail(email);
        persona.setNombre(datos.getNombre().trim());
        persona.setApellido(datos.getApellido().trim());
        persona.setLocalidad(limpiar(datos.getLocalidad()));
        persona.setSectorPrevio(limitar(datos.getSectorPrevio(), 120, "rubro"));
        persona.setNivelEducativo(limitar(datos.getNivelEducativo(), 120, "nivel educativo"));
        persona.setDisponibilidadHoraria(limitar(datos.getDisponibilidadHoraria(), 120, "disponibilidad"));
        persona.setSituacionActual(limitar(datos.getSituacionActual(), 120, "situación actual"));
        persona.setIntereses(limitar(datos.getIntereses(), 300, "intereses"));
        persona.setComentarioLibre(limitar(datos.getComentarioLibre(), 1200, "comentario"));
        persona.setAniosExperiencia(datos.getAniosExperiencia());
        persona.setHabilidades(limpiarHabilidades(datos.getHabilidades()));
        persona.setRecibirNotificaciones(datos.isRecibirNotificaciones());
        return personaRepository.save(persona);
    }

    /** Desactiva la cuenta y conserva su historial para que no se pierda trazabilidad. */
    @Transactional
    public void darDeBaja(String email) {
        Persona persona = obtenerPorEmail(email);
        persona.setActivo(false);
        persona.revocarSesiones();
        persona.cancelarRecuperacion();
        personaRepository.save(persona);
    }

    /** Comprueba la contraseña actual antes de reemplazar el hash almacenado. */
    @Transactional
    public void cambiarPassword(String email, SolicitudesDTO.CambioClave datos) {
        if (datos == null || datos.getActual() == null || datos.getNueva() == null) {
            throw new IllegalArgumentException("Ingresá la contraseña actual y la nueva.");
        }
        if (datos.getNueva().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("La nueva contraseña supera el límite seguro de 72 bytes.");
        }
        Persona persona = obtenerPorEmail(email);
        if (persona.getPassword() == null || !passwordEncoder.matches(datos.getActual(), persona.getPassword())) {
            throw new IllegalArgumentException("La contraseña actual no coincide.");
        }
        if (datos.getActual().equals(datos.getNueva())) {
            throw new IllegalArgumentException("La nueva contraseña debe ser distinta de la actual.");
        }
        persona.setPassword(passwordEncoder.encode(datos.getNueva()));
        persona.revocarSesiones();
        persona.cancelarRecuperacion();
        personaRepository.save(persona);
    }

    /**
     * Vincula la cuenta sólo luego de que Google validó el correo. Un perfil existente
     * se conserva; una cuenta suspendida no puede reactivarse mediante OAuth.
     */
    @Transactional
    public Persona obtenerOCrearDesdeGoogle(String email, String nombreCompleto, String avatar, String googleId) {
        if (vacio(email) || vacio(googleId)) {
            throw new IllegalArgumentException("Google no devolvió un identificador y correo válidos.");
        }
        String emailNormalizado = normalizarEmail(email);
        Persona persona = personaRepository.findByEmailIgnoreCase(emailNormalizado).orElse(null);
        if (persona != null && !persona.isActivo()) {
            throw new IllegalArgumentException("La cuenta está suspendida. Contactá a administración.");
        }
        // El identificador de Google es estable: no reemplazamos una vinculación diferente.
        if (persona != null && !vacio(persona.getGoogleId()) && !persona.getGoogleId().equals(googleId)) {
            throw new IllegalArgumentException("La cuenta ya está vinculada a otra identidad de Google.");
        }
        if (persona == null) {
            String[] nombre = separarNombre(nombreCompleto);
            persona = new Persona(nombre[0], nombre[1], emailNormalizado, null, "Río Grande");
            persona.setTipo(TipoUsuario.PERSONA);
            persona.setRecibirNotificaciones(false);
        }
        persona.setGoogleId(googleId);
        if (!vacio(avatar) && avatar.length() <= 2048) persona.setAvatarUrl(avatar);
        return personaRepository.save(persona);
    }

    /** Aplica reglas de formato y límites que deben cumplirse antes de tocar la base. */
    private void validar(PersonaRegistroDTO datos) {
        if (datos == null) throw new IllegalArgumentException("Los datos del perfil son obligatorios.");
        if (vacio(datos.getNombre()) || vacio(datos.getApellido())) {
            throw new IllegalArgumentException("Nombre y apellido son obligatorios.");
        }
        if (vacio(datos.getEmail()) || !datos.getEmail().trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("El correo no tiene un formato válido.");
        }
        if (datos.getPassword() == null || datos.getPassword().length() < 10) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 10 caracteres.");
        }
        if (datos.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("La contraseña no puede superar 72 bytes.");
        }
        if (datos.getAniosExperiencia() != null
                && (datos.getAniosExperiencia() < 0 || datos.getAniosExperiencia() > 80)) {
            throw new IllegalArgumentException("Los años de experiencia deben estar entre 0 y 80.");
        }
        if (datos.getHabilidades() != null && datos.getHabilidades().size() > 40) {
            throw new IllegalArgumentException("Se admiten hasta 40 habilidades.");
        }
        validarNombre(datos.getNombre(), "nombre");
        validarNombre(datos.getApellido(), "apellido");
        limitar(datos.getLocalidad(), 120, "localidad");
        limitar(datos.getSectorPrevio(), 120, "rubro");
        limitar(datos.getNivelEducativo(), 120, "nivel educativo");
        limitar(datos.getDisponibilidadHoraria(), 120, "disponibilidad");
        limitar(datos.getSituacionActual(), 120, "situación actual");
        limitar(datos.getIntereses(), 300, "intereses");
        limitar(datos.getComentarioLibre(), 1200, "comentario");
        validarHabilidades(datos.getHabilidades());
    }

    /** Recorta, elimina entradas vacías y evita habilidades duplicadas sin distinguir mayúsculas. */
    private List<String> limpiarHabilidades(List<String> habilidades) {
        if (habilidades == null) return new ArrayList<>();
        LinkedHashSet<String> unicas = new LinkedHashSet<>();
        for (String habilidad : habilidades) {
            if (habilidad != null && !habilidad.trim().isEmpty()) {
                String limpia = habilidad.trim();
                boolean existe = unicas.stream().anyMatch(actual -> actual.equalsIgnoreCase(limpia));
                if (!existe) unicas.add(limpia);
            }
        }
        return new ArrayList<>(unicas);
    }

    private boolean vacio(String texto) { return texto == null || texto.trim().isEmpty(); }

    private void validarHabilidades(List<String> habilidades) {
        if (habilidades == null) return;
        for (String habilidad : habilidades) {
            if (vacio(habilidad) || habilidad.trim().length() > 80) {
                throw new IllegalArgumentException("Cada habilidad debe tener entre 1 y 80 caracteres.");
            }
        }
    }

    private void validarNombre(String valor, String campo) {
        if (vacio(valor) || valor.trim().length() > 100) {
            throw new IllegalArgumentException("El " + campo + " es obligatorio y admite hasta 100 caracteres.");
        }
    }

    private String limitar(String valor, int maximo, String campo) {
        if (valor != null && valor.trim().length() > maximo) {
            throw new IllegalArgumentException("El campo " + campo + " supera " + maximo + " caracteres.");
        }
        return valor == null ? null : valor.trim();
    }

    private String limpiar(String valor) {
        return valor == null ? null : valor.trim();
    }

    private String normalizarEmail(String email) {
        if (vacio(email)) throw new IllegalArgumentException("El correo es obligatorio.");
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String[] separarNombre(String nombreCompleto) {
        String limpio = vacio(nombreCompleto) ? "Persona OficIA" : nombreCompleto.trim();
        int separador = limpio.indexOf(' ');
        if (separador < 0) return new String[]{limpio, ""};
        return new String[]{limpio.substring(0, separador), limpio.substring(separador + 1).trim()};
    }

    // ---- Recuperación de clave: token aleatorio, sólo su SHA-256 se guarda, vence a los 20 min ----

    /** Responde de forma genérica; limita envíos por cuenta a uno cada dos minutos. */
    @Transactional
    public void solicitar(String email) {
        if (!correo.estaConfigurado()) throw new ServicioExternoException("La recuperación por correo aún no está configurada.");
        Persona persona = personaRepository.bloquearParaRecuperacion(email.trim().toLowerCase(Locale.ROOT)).orElse(null);
        if (persona == null || persona.getPassword() == null) return;
        LocalDateTime ahora = LocalDateTime.now();
        if (persona.getRecuperacionSolicitada() != null &&
                persona.getRecuperacionSolicitada().plusMinutes(2).isAfter(ahora)) return;
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        persona.prepararRecuperacion(huella(token), ahora);
        personaRepository.save(persona);
        // El fragmento no se envía al servidor al abrir la página ni aparece en sus logs.
        String destino = persona.getEmail();
        String enlace = frontend + "/cuenta.html#recuperar=" + token;
        Runnable envio = () -> {
            try {
                correo.enviarRecuperacion(destino, enlace);
            } catch (RuntimeException error) {
                LOG.error("No se pudo enviar el correo de recuperación: {}", error.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { envios.execute(envio); }
            });
        } else {
            envios.execute(envio);
        }
    }

    /** Bloquea la fila durante el consumo: una segunda petición ya no encuentra el token. */
    @Transactional
    public void confirmar(String token, String nueva) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) throw invalido();
        if (nueva == null || nueva.isBlank() || nueva.length() < 10 ||
                nueva.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("La contraseña requiere al menos 10 caracteres y hasta 72 bytes.");
        Persona persona = personaRepository.findByRecuperacionHashAndActivoTrue(huella(token)).orElseThrow(this::invalido);
        if (persona.getRecuperacionVence() == null || !persona.getRecuperacionVence().isAfter(LocalDateTime.now()))
            throw invalido();
        persona.setPassword(passwordEncoder.encode(nueva));
        persona.cancelarRecuperacion();
        persona.revocarSesiones();
        personaRepository.save(persona);
    }
    private IllegalArgumentException invalido() {
        return new IllegalArgumentException("El enlace no es válido o venció. Solicitá uno nuevo.");
    }
    static String huella(String token) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte valor : bytes) hex.append(String.format("%02x", valor & 255));
            return hex.toString();
        } catch (NoSuchAlgorithmException error) { throw new IllegalStateException("SHA-256 no disponible.", error); }
    }
}
