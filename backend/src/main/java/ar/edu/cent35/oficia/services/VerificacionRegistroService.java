package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.configurations.ApiExceptionHandler.DemasiadosIntentosException;
import ar.edu.cent35.oficia.configurations.ApiExceptionHandler.ServicioExternoException;
import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaRegistroDTO;
import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Alta de cuentas con correo verificado: primero se manda un código de 6 dígitos y la
 * cuenta recién se crea cuando la persona lo escribe. Los registros pendientes viven en
 * memoria (15 minutos) con la clave ya codificada; si el servidor se reinicia, se vuelve a pedir el código.
 * Sólo se guarda un hash del código, con tope de intentos y espera entre reenvíos.
 */
@Service
public class VerificacionRegistroService {
    public static final int MINUTOS_VIGENCIA = 15;
    private static final int MAXIMO_INTENTOS = 5;
    private static final int SEGUNDOS_ENTRE_ENVIOS = 60;
    private static final int MAXIMO_PENDIENTES = 2_000;

    private final Map<String, Pendiente> pendientes = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final PersonaRepository personaRepository;
    private final PersonaService personaService;
    private final EmailService correo;

    public VerificacionRegistroService(PersonaRepository personaRepository, PersonaService personaService,
                                       EmailService correo) {
        this.personaRepository = personaRepository;
        this.personaService = personaService;
        this.correo = correo;
    }

    /** Valida los datos, manda el código y devuelve los segundos que faltan para poder reenviarlo. */
    public int solicitar(PersonaRegistroDTO datos) {
        String email = normalizar(datos.getEmail());
        validarDatos(datos, email);
        if (datos.getPassword() == null || datos.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("La contraseña es demasiado larga; usá hasta 72 bytes.");
        }
        if (personaRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Ya existe una cuenta con ese correo.");
        }
        if (!correo.estaConfigurado()) {
            throw new ServicioExternoException("La verificación por correo aún no está configurada.");
        }
        limpiarVencidos();
        Pendiente anterior = pendientes.get(email);
        if (anterior != null) esperarEntreEnvios(anterior);
        datos.setEmail(email);
        // La clave espera el código como hash BCrypt: en memoria no queda en texto plano.
        datos.setPassword(personaService.codificarClave(datos.getPassword()));
        Pendiente nuevo = new Pendiente(datos);
        enviarCodigo(email, datos.getNombre(), nuevo);
        pendientes.put(email, nuevo);
        return SEGUNDOS_ENTRE_ENVIOS;
    }

    private static final java.util.regex.Pattern NOMBRE =
            java.util.regex.Pattern.compile("^\\p{L}[\\p{L}\\p{M}'’.\\- ]{1,49}$");
    private static final java.util.regex.Pattern CORREO =
            java.util.regex.Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9\\-]+(\\.[A-Za-z0-9\\-]+)*\\.[A-Za-z]{2,}$");

    private void validarDatos(PersonaRegistroDTO d, String email) {
        d.setNombre(validarNombre(d.getNombre(), "nombre"));
        d.setApellido(validarNombre(d.getApellido(), "apellido"));
        if (email == null || email.length() > 254 || !CORREO.matcher(email).matches() || email.contains("..")) {
            throw new IllegalArgumentException("Ingresá un correo electrónico válido.");
        }
        String clave = d.getPassword();
        if (clave == null || clave.length() < 10 || !clave.matches(".*\\p{L}.*") || !clave.matches(".*\\d.*")) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 10 caracteres, con letras y números.");
        }
    }

    private String validarNombre(String valor, String campo) {
        String v = valor == null ? "" : valor.trim().replaceAll("\\s+", " ");
        long letras = v.chars().filter(Character::isLetter).count();
        if (!NOMBRE.matcher(v).matches() || letras < 2) {
            throw new IllegalArgumentException("El " + campo + " debe tener al menos 2 letras y no puede incluir números ni símbolos.");
        }
        return v;
    }

    /** Genera un código nuevo para un registro pendiente (el anterior deja de servir). */
    public int reenviar(String emailCrudo) {
        String email = normalizar(emailCrudo);
        Pendiente pendiente = pendientes.get(email);
        if (pendiente == null || pendiente.vencido()) {
            pendientes.remove(email);
            throw new IllegalArgumentException("El registro venció. Volvé a completar tus datos.");
        }
        esperarEntreEnvios(pendiente);
        enviarCodigo(email, pendiente.datos.getNombre(), pendiente);
        return SEGUNDOS_ENTRE_ENVIOS;
    }

    /** Comprueba el código y, sólo si es correcto, crea la cuenta. */
    public Persona confirmar(String emailCrudo, String codigo) {
        String email = normalizar(emailCrudo);
        Pendiente pendiente = pendientes.get(email);
        if (pendiente == null || pendiente.vencido()) {
            pendientes.remove(email);
            throw new IllegalArgumentException("El código venció o no existe. Pedí uno nuevo.");
        }
        synchronized (pendiente) {
            pendiente.intentos++;
            boolean correcto = codigo != null && MessageDigest.isEqual(
                    huella(email, codigo.trim()).getBytes(StandardCharsets.UTF_8),
                    pendiente.hash.getBytes(StandardCharsets.UTF_8));
            if (!correcto) {
                int quedan = MAXIMO_INTENTOS - pendiente.intentos;
                if (quedan <= 0) {
                    pendientes.remove(email, pendiente);
                    throw new IllegalArgumentException("Pusiste demasiados códigos incorrectos. Pedí uno nuevo.");
                }
                throw new IllegalArgumentException("El código no es correcto. Te quedan " + quedan
                        + (quedan == 1 ? " intento." : " intentos."));
            }
        }
        // Sólo una petición puede consumir el registro: si llegan dos a la vez, la segunda ya no lo encuentra.
        if (!pendientes.remove(email, pendiente)) {
            throw new IllegalArgumentException("El código venció o no existe. Pedí uno nuevo.");
        }
        return personaService.crearConClaveCodificada(pendiente.datos);
    }

    private void enviarCodigo(String email, String nombre, Pendiente pendiente) {
        String codigo = String.format("%06d", random.nextInt(1_000_000));
        correo.enviarCodigoVerificacion(email, nombre, codigo);
        // Se guarda recién cuando el correo salió: si falla el envío, no queda un código que nadie recibió.
        pendiente.registrarEnvio(huella(email, codigo));
    }

    private void esperarEntreEnvios(Pendiente pendiente) {
        long falta = pendiente.enviado + SEGUNDOS_ENTRE_ENVIOS * 1000L - System.currentTimeMillis();
        if (falta > 0) {
            throw new DemasiadosIntentosException("Ya te enviamos un código. Podés pedir otro en "
                    + (falta / 1000 + 1) + " segundos.");
        }
    }

    private void limpiarVencidos() {
        pendientes.values().removeIf(Pendiente::vencido);
        if (pendientes.size() > MAXIMO_PENDIENTES) pendientes.clear();
    }

    private static String normalizar(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String huella(String email, String codigo) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest((email + ":" + codigo).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte valor : bytes) hex.append(String.format("%02x", valor & 255));
            return hex.toString();
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 no disponible.", error);
        }
    }

    /** Registro a medio hacer: los datos esperan el código. */
    private static final class Pendiente {
        private final PersonaRegistroDTO datos;
        private volatile String hash = "";
        private volatile long enviado;
        private volatile long vence;
        private int intentos;

        private Pendiente(PersonaRegistroDTO datos) {
            this.datos = datos;
        }

        private synchronized void registrarEnvio(String nuevoHash) {
            this.hash = nuevoHash;
            this.enviado = System.currentTimeMillis();
            this.vence = enviado + MINUTOS_VIGENCIA * 60_000L;
            this.intentos = 0;
        }

        private boolean vencido() {
            return vence != 0 && System.currentTimeMillis() > vence;
        }
    }
}
