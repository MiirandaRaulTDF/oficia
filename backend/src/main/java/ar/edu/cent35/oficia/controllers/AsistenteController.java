package ar.edu.cent35.oficia.controllers;

import ar.edu.cent35.oficia.dtos.AsistenteDTO.CvRespuesta;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.CvSolicitud;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.Devolucion;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.DevolucionSolicitud;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.PreguntasRespuesta;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.PreguntasSolicitud;
import ar.edu.cent35.oficia.security.LimitadorIntentos;
import ar.edu.cent35.oficia.services.AnalizadorCvService;
import ar.edu.cent35.oficia.services.EntrevistaService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * Herramientas de práctica: simulador de entrevista y analizador de CV. Son públicas y no guardan nada;
 * cada consulta consume cuota de IA, así que comparten el límite por IP y el límite global de las evaluaciones.
 */
@RestController
@RequestMapping("/api")
public class AsistenteController {
    private final EntrevistaService entrevista;
    private final AnalizadorCvService analizadorCv;
    private final LimitadorIntentos limitador;

    public AsistenteController(EntrevistaService entrevista, AnalizadorCvService analizadorCv, LimitadorIntentos limitador) {
        this.entrevista = entrevista;
        this.analizadorCv = analizadorCv;
        this.limitador = limitador;
    }

    @PostMapping("/entrevista/preguntas")
    public PreguntasRespuesta preguntas(@Valid @RequestBody PreguntasSolicitud solicitud, HttpServletRequest request) {
        limitador.consumirEvaluacion(request.getRemoteAddr());
        return entrevista.generarPreguntas(solicitud);
    }

    @PostMapping("/entrevista/devolucion")
    public Devolucion devolucion(@Valid @RequestBody DevolucionSolicitud solicitud, HttpServletRequest request) {
        limitador.consumirEvaluacion(request.getRemoteAddr());
        return entrevista.evaluar(solicitud);
    }

    @PostMapping("/analisis-cv")
    public CvRespuesta analizarCv(@Valid @RequestBody CvSolicitud solicitud, HttpServletRequest request) {
        limitador.consumirEvaluacion(request.getRemoteAddr());
        return analizadorCv.analizar(solicitud);
    }
}
