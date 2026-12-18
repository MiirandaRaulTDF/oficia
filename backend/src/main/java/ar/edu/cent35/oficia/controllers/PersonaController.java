package ar.edu.cent35.oficia.controllers;

import ar.edu.cent35.oficia.dtos.SolicitudesDTO;
import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaActualizacionDTO;
import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaDTO;
import ar.edu.cent35.oficia.services.PersonaService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/** Operaciones de autoservicio (el alta de cuentas está en RegistroController, con código por correo) limitadas a la cuenta de la sesión actual. */
@RestController
@RequestMapping("/api/personas")
public class PersonaController {
    private final PersonaService personas;

    public PersonaController(PersonaService personas) {
        this.personas = personas;
    }

    /** Recupera el perfil usando el correo autenticado, nunca un ID arbitrario del navegador. */
    @GetMapping("/me")
    public PersonaDTO miPerfil(Authentication autenticacion) {
        return new PersonaDTO(personas.obtenerPorEmail(autenticacion.getName()));
    }

    /** Actualiza datos personales, habilidades y consentimiento de notificaciones. */
    @PutMapping("/me")
    public PersonaDTO actualizar(Authentication autenticacion,
                                 @Valid @RequestBody PersonaActualizacionDTO datos) {
        return new PersonaDTO(personas.actualizar(autenticacion.getName(), datos));
    }

    /** Comprueba la clave anterior y reemplaza su hash; nunca almacena texto plano. */
    @PostMapping("/me/clave")
    public ResponseEntity<Void> cambiarPassword(Authentication autenticacion,
                                                @Valid @RequestBody SolicitudesDTO.CambioClave datos) {
        personas.cambiarPassword(autenticacion.getName(), datos);
        return ResponseEntity.noContent().build();
    }

    /** Baja lógica de la cuenta. Se invalida también la sesión actual desde el navegador. */
    @DeleteMapping("/me")
    public ResponseEntity<Void> darDeBaja(Authentication autenticacion) {
        personas.darDeBaja(autenticacion.getName());
        return ResponseEntity.noContent().build();
    }
}
