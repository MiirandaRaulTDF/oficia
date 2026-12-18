package ar.edu.cent35.oficia.controllers;

import ar.edu.cent35.oficia.dtos.AdminDTO.CursoAdminRequestDTO;
import ar.edu.cent35.oficia.dtos.CatalogoDTO.CursoDTO;
import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaDTO;
import ar.edu.cent35.oficia.dtos.SolicitudesDTO;
import ar.edu.cent35.oficia.services.AdministracionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/** Panel de administración (rol ADMINISTRADOR): cuentas y cursos. */
@RestController
@RequestMapping("/api/admin")
public class AdministracionController {
    private final AdministracionService administracion;

    public AdministracionController(AdministracionService administracion) {
        this.administracion = administracion;
    }

    /** Lista usuarios sin credenciales ni hashes. */
    @GetMapping("/usuarios")
    public List<PersonaDTO> usuarios() {
        return administracion.listarPersonas();
    }

    /** Cambia el estado de una cuenta sin eliminar sus datos. */
    @PatchMapping("/usuarios/{id}/estado")
    public PersonaDTO cambiarEstadoUsuario(@PathVariable Integer id,
                                           @Valid @RequestBody SolicitudesDTO.EstadoCuenta estado,
                                           Authentication autenticacion) {
        return administracion.cambiarEstadoPersona(id, estado.isActivo(), autenticacion.getName());
    }

    @GetMapping("/cursos")
    public List<CursoDTO> cursos() {
        return administracion.listarCursos();
    }

    @PostMapping("/cursos")
    public ResponseEntity<CursoDTO> crearCurso(@Valid @RequestBody CursoAdminRequestDTO datos) {
        return ResponseEntity.status(HttpStatus.CREATED).body(administracion.crearCurso(datos));
    }

    @PutMapping("/cursos/{id}")
    public CursoDTO actualizarCurso(@PathVariable Integer id,
                                    @Valid @RequestBody CursoAdminRequestDTO datos) {
        return administracion.actualizarCurso(id, datos);
    }

    @DeleteMapping("/cursos/{id}")
    public ResponseEntity<Void> darDeBajaCurso(@PathVariable Integer id) {
        administracion.darDeBajaCurso(id);
        return ResponseEntity.noContent().build();
    }
}
