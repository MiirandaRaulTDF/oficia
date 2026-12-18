package ar.edu.cent35.oficia.controllers;

import ar.edu.cent35.oficia.dtos.SolicitudesDTO.ApiErrorDTO;
import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaDTO;
import ar.edu.cent35.oficia.dtos.SolicitudesDTO;
import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.security.LimitadorIntentos;
import ar.edu.cent35.oficia.services.PersonaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.validation.Valid;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Autenticación: login, sesión actual, logout, estado de Google y recuperación de contraseña. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthenticationManager autenticador;
    private final PersonaService personas;
    private final LimitadorIntentos limitador;
    private final boolean googleHabilitado;

    public AuthController(AuthenticationManager autenticador, PersonaService personas, LimitadorIntentos limitador,
                          @Value("${oficia.auth.google.enabled:false}") boolean googleHabilitado) {
        this.autenticador = autenticador;
        this.personas = personas;
        this.limitador = limitador;
        this.googleHabilitado = googleHabilitado;
    }

    /** Comprueba BCrypt y guarda el SecurityContext en la sesión HTTP del navegador. */
    @PostMapping("/login")
    public ResponseEntity<?> iniciarSesion(@Valid @RequestBody SolicitudesDTO.Login datos,
                                           HttpServletRequest request) {
        limitador.verificarLogin(request.getRemoteAddr());
        try {
            Authentication autenticacion = autenticador.authenticate(
                    new UsernamePasswordAuthenticationToken(datos.getEmail().trim(), datos.getPassword()));
            int version = personas.iniciarSesionUnica(autenticacion.getName());
            if (request.getSession(false) != null) request.changeSessionId();
            SecurityContext contexto = SecurityContextHolder.createEmptyContext();
            contexto.setAuthentication(autenticacion);
            SecurityContextHolder.setContext(contexto);
            HttpSession sesion = request.getSession(true);
            sesion.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, contexto);
            Persona persona = personas.obtenerPorEmail(autenticacion.getName());
            sesion.setAttribute("oficiaVersionSesion", version);
            return ResponseEntity.ok(sesion(persona));
        } catch (BadCredentialsException | AccountStatusException ex) {
            // El mismo mensaje para correo inexistente o clave errónea: no revela qué cuentas existen.
            limitador.registrarLoginFallido(request.getRemoteAddr());
            SecurityContextHolder.clearContext();
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiErrorDTO(401, "No autenticado",
                    "El correo o la contraseña no son correctos.", request.getRequestURI()));
        }
    }

    /** Devuelve el perfil vinculado a la cookie actual; el hash nunca sale del servidor. */
    @GetMapping("/me")
    public Map<String, Object> sesionActual(Authentication autenticacion) {
        return sesion(personas.obtenerPorEmail(autenticacion.getName()));
    }

    /** El frontend usa esta señal para mostrar el botón de Google sin exponer el secreto. */
    @GetMapping("/google/estado")
    public Map<String, Object> estadoGoogle() {
        return Collections.singletonMap("habilitado", googleHabilitado);
    }

    /** Invalida la sesión de servidor y borra el contexto de seguridad. */
    @PostMapping("/logout")
    public ResponseEntity<Void> cerrarSesion(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession sesion = request.getSession(false);
        if (sesion != null) sesion.invalidate();
        return ResponseEntity.noContent().build();
    }

    /** Paso 1 de recuperación: responde igual exista o no la cuenta, para no revelar quién está registrado. */
    @PostMapping("/recuperacion")
    public Map<String, String> solicitarRecuperacion(@Valid @RequestBody SolicitudesDTO.RecuperacionSolicitud datos,
                                                     HttpServletRequest request) {
        limitador.consumirRecuperacion(request.getRemoteAddr());
        personas.solicitar(datos.getEmail());
        return Collections.singletonMap("mensaje", "Si existe una cuenta local activa, recibirás un enlace. Revisá también correo no deseado. Si usás Google, recuperá el acceso desde Google.");
    }

    /** Paso 2: el token (256 bits aleatorios) acredita el correo; por eso no se limita por IP. */
    @PostMapping("/recuperacion/confirmar")
    public Map<String, String> confirmarRecuperacion(@Valid @RequestBody SolicitudesDTO.RecuperacionConfirmacion datos) {
        personas.confirmar(datos.getToken(), datos.getNueva());
        return Collections.singletonMap("mensaje", "Contraseña actualizada. Iniciá sesión con tu nueva contraseña.");
    }

    /** Respuesta común de login y /me: el hash de la clave nunca sale del servidor. */
    private Map<String, Object> sesion(Persona persona) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("autenticado", true);
        cuerpo.put("usuario", new PersonaDTO(persona));
        return cuerpo;
    }
}
