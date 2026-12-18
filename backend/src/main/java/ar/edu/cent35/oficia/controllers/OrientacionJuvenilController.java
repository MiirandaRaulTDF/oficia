package ar.edu.cent35.oficia.controllers;

import ar.edu.cent35.oficia.dtos.OrientacionJuvenilDTO.Respuesta;
import ar.edu.cent35.oficia.dtos.OrientacionJuvenilDTO.Solicitud;
import ar.edu.cent35.oficia.security.LimitadorIntentos;
import ar.edu.cent35.oficia.services.OrientacionJuvenilService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/** Test vocacional del modo juvenil: público, sin cuenta y sin guardar nada. Comparte el límite de consultas de IA. */
@RestController
@RequestMapping("/api")
public class OrientacionJuvenilController {
    private final OrientacionJuvenilService service;
    private final LimitadorIntentos limitador;

    public OrientacionJuvenilController(OrientacionJuvenilService service, LimitadorIntentos limitador) {
        this.service = service;
        this.limitador = limitador;
    }

    @PostMapping("/orientacion-juvenil")
    public Respuesta orientar(@Valid @RequestBody Solicitud solicitud, HttpServletRequest request) {
        service.prevalidar(solicitud);
        limitador.consumirEvaluacion(request.getRemoteAddr());
        return service.orientar(solicitud);
    }
}
