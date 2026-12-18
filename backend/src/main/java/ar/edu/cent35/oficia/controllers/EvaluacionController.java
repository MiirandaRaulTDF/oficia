package ar.edu.cent35.oficia.controllers;

import ar.edu.cent35.oficia.dtos.EvaluacionesDTO.EvaluacionHistorialDTO;
import ar.edu.cent35.oficia.dtos.EvaluacionesDTO.EvaluacionRespuestaDTO;
import ar.edu.cent35.oficia.dtos.EvaluacionesDTO.PerfilEvaluacionDTO;
import ar.edu.cent35.oficia.dtos.SolicitudesDTO;
import ar.edu.cent35.oficia.models.Evaluacion;
import ar.edu.cent35.oficia.security.LimitadorIntentos;
import ar.edu.cent35.oficia.security.SecurityConfig.RutasDeLaSesion;
import ar.edu.cent35.oficia.services.EmailService;
import ar.edu.cent35.oficia.services.EvaluacionService;
import ar.edu.cent35.oficia.services.PersonaService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.List;
import java.util.Map;

/** Evaluaciones: generar una orientación (público), historial propio (con sesión) y envío por correo. */
@RestController
@RequestMapping("/api")
public class EvaluacionController {
    private final EvaluacionService service;
    private final EmailService correo;
    private final PersonaService personas;
    private final LimitadorIntentos limitador;

    public EvaluacionController(EvaluacionService service, EmailService correo,
                                PersonaService personas, LimitadorIntentos limitador) {
        this.service = service;
        this.correo = correo;
        this.personas = personas;
        this.limitador = limitador;
    }

    /** Un visitante puede evaluar sin registrarse; con sesión, el servidor asocia su cuenta. */
    @PostMapping("/evaluaciones")
    public EvaluacionRespuestaDTO evaluar(@Valid @RequestBody PerfilEvaluacionDTO perfil,
                                          Authentication autenticacion, HttpServletRequest request) {
        // Cada orientación consume cuota de las IA: se limita por IP y en total por hora.
        limitador.consumirEvaluacion(request.getRemoteAddr());
        String email = autenticacion == null || !autenticacion.isAuthenticated()
                || autenticacion instanceof AnonymousAuthenticationToken ? null : autenticacion.getName();
        // «Volver a intentar» reemplaza la ruta de respaldo anterior; sólo si la ruta es de esta cuenta o de esta sesión.
        Integer reemplazar = perfil.getReintentoDe();
        if (reemplazar != null && email == null && !RutasDeLaSesion.pertenece(request, reemplazar)) reemplazar = null;
        EvaluacionRespuestaDTO respuesta = service.evaluar(perfil, email, reemplazar);
        // La sesión recuerda la ruta para permitir enviarla por correo sin cuenta.
        RutasDeLaSesion.registrar(request, respuesta.getEvaluacionId());
        return respuesta;
    }

    /** Lista sólo las evaluaciones asociadas a la cuenta que tiene la sesión vigente. */
    @GetMapping("/evaluaciones")
    public List<EvaluacionHistorialDTO> historial(Authentication autenticacion) {
        return service.historial(autenticacion.getName());
    }

    /** Recupera una ruta propia; conocer el ID de otra persona no permite leerla. */
    @GetMapping("/evaluaciones/{id}")
    public ResponseEntity<EvaluacionHistorialDTO> obtener(@PathVariable Integer id,
                                                           Authentication autenticacion) {
        return service.obtenerPropia(id, autenticacion.getName())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** Baja lógica del historial: conserva trazabilidad y deja de mostrarlo al usuario. */
    @DeleteMapping("/evaluaciones/{id}")
    public ResponseEntity<Void> darDeBaja(@PathVariable Integer id, Authentication autenticacion) {
        service.darDeBaja(id, autenticacion.getName());
        return ResponseEntity.noContent().build();
    }

    /** Con sesión va al correo de la cuenta; sin sesión, sólo si la ruta se generó en este navegador. */
    @PostMapping("/enviar-resultado")
    public Map<String, Object> enviarPorCorreo(@Valid @RequestBody SolicitudesDTO.EnviarResultado solicitud,
                                               Authentication autenticacion, HttpServletRequest request) {
        limitador.consumirCorreo(request.getRemoteAddr());
        boolean conSesion = autenticacion != null && autenticacion.isAuthenticated()
                && !(autenticacion instanceof AnonymousAuthenticationToken);
        String correoSesion = conSesion ? autenticacion.getName() : null;
        String destinatario;
        if (conSesion) {
            destinatario = personas.obtenerPorEmail(correoSesion).getEmail();
        } else {
            if (solicitud.getEmail() == null || solicitud.getEmail().trim().isEmpty()) {
                throw new IllegalArgumentException("Ingresá un correo válido para recibir el resultado.");
            }
            destinatario = solicitud.getEmail().trim();
        }
        Evaluacion evaluacion = service.buscarParaEnvio(solicitud.getEvaluacionId(), correoSesion,
                RutasDeLaSesion.pertenece(request, solicitud.getEvaluacionId()));
        correo.enviarRuta(destinatario, evaluacion);
        Map<String, Object> respuesta = new java.util.LinkedHashMap<>();
        respuesta.put("ok", true);
        respuesta.put("destino", destinatario);
        return respuesta;
    }
}
