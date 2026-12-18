package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.AdminDTO.CursoAdminRequestDTO;
import ar.edu.cent35.oficia.dtos.CatalogoDTO.CursoDTO;
import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaDTO;
import ar.edu.cent35.oficia.models.CategoriaCurso;
import ar.edu.cent35.oficia.models.Curso;
import ar.edu.cent35.oficia.models.Institucion;
import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.repositories.CategoriaRepository;
import ar.edu.cent35.oficia.repositories.InstitucionRepository;
import ar.edu.cent35.oficia.repositories.CursoRepository;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import ar.edu.cent35.oficia.repositories.SectorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.stream.Collectors;

/** Reglas administrativas para las cuentas, y el catálogo educativo. */
@Service
public class AdministracionService {
    private final PersonaRepository personas;
    private final CursoRepository cursos;
    /** Tipo que se usa cuando el curso no indica ninguno. */
    private static final String CATEGORIA_GENERAL = "formacion_profesional";
    private final CategoriaRepository categorias;
    private final SectorRepository sectores;
    private final InstitucionRepository instituciones;
    private final EmailService notificaciones;

    public AdministracionService(PersonaRepository personas, CursoRepository cursos,
                                 CategoriaRepository categorias,
                                 SectorRepository sectores, InstitucionRepository instituciones,
                                 EmailService notificaciones) {
        this.personas = personas;
        this.cursos = cursos;
        this.categorias = categorias;
        this.sectores = sectores;
        this.instituciones = instituciones;
        this.notificaciones = notificaciones;
    }

    /** Devuelve perfiles de registro sin contraseñas ni hashes. */
    @Transactional(readOnly = true)
    public List<PersonaDTO> listarPersonas() {
        return personas.findAllByOrderByFechaAltaDesc().stream()
                .map(PersonaDTO::new).collect(Collectors.toList());
    }

    /** Activa o suspende una cuenta sin borrar datos ni consultas anteriores. */
    @Transactional
    public PersonaDTO cambiarEstadoPersona(Integer id, boolean activo, String emailAdministrador) {
        Persona persona = personas.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No existe una persona con ese ID."));
        // Suspender la propia cuenta cerraría la sesión y podría dejar el sistema sin administración.
        if (!activo && persona.getEmail() != null && persona.getEmail().equalsIgnoreCase(emailAdministrador)) {
            throw new IllegalArgumentException("No podés suspender la cuenta con la que iniciaste sesión.");
        }
        persona.setActivo(activo);
        persona.revocarSesiones();
        persona.cancelarRecuperacion();
        return new PersonaDTO(personas.save(persona));
    }

    /** Catálogo completo para administración; cada DTO informa si la fila sigue activa. */
    @Transactional(readOnly = true)
    public List<CursoDTO> listarCursos() {
        return cursos.findAll().stream().map(CursoDTO::new).collect(Collectors.toList());
    }

    /** Alta de curso con validaciones de negocio además de las reglas declaradas en el DTO. */
    @Transactional
    public CursoDTO crearCurso(CursoAdminRequestDTO datos) {
        validarCurso(datos);
        Curso curso = new Curso();
        completarCurso(curso, datos);
        curso.setActivo(true);
        Curso guardado = cursos.save(curso);
        notificaciones.notificarAlConfirmar(guardado);
        return new CursoDTO(guardado);
    }

    /** Modificación de un curso ya existente; una fila dada de baja puede reactivarse explícitamente. */
    @Transactional
    public CursoDTO actualizarCurso(Integer id, CursoAdminRequestDTO datos) {
        validarCurso(datos);
        Curso curso = cursos.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No existe un curso con ese ID."));
        completarCurso(curso, datos);
        curso.setActivo(true);
        return new CursoDTO(cursos.save(curso));
    }

    /** La baja sólo cambia el indicador activo; el historial sigue pudiendo mostrar el curso. */
    @Transactional
    public void darDeBajaCurso(Integer id) {
        Curso curso = cursos.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No existe un curso con ese ID."));
        curso.setActivo(false);
        cursos.save(curso);
    }

    private void completarCurso(Curso curso, CursoAdminRequestDTO datos) {
        curso.setNombre(datos.getNombre().trim());
        curso.setDescripcion(limpiar(datos.getDescripcion()));
        curso.setDuracion(limpiar(datos.getDuracion()));
        curso.setUrlFuente(validarEnlaceOpcional(datos.getUrlFuente(), "fuente"));
        curso.setModalidad(datos.getModalidad());
        Institucion institucion = instituciones.obtenerOCrear(datos.getInstitucion());
        // El teléfono es de la institución: si se carga desde un curso, se guarda en ella y lo ven todos sus cursos.
        if (institucion != null && !vacio(datos.getInstitucionTelefono())) {
            institucion.setTelefono(limpiar(datos.getInstitucionTelefono()));
            institucion = instituciones.save(institucion);
        }
        curso.setInstitucion(institucion);
        curso.setTipo(limpiar(datos.getTipo()));
        curso.setHorario(limpiar(datos.getHorario()));
        curso.setEdadDestinatarios(limpiar(datos.getEdad()));
        curso.setEstadoInscripcion(limpiar(datos.getEstado()));
        curso.setCupo(limpiar(datos.getCupo()));
        curso.setRubro(limpiar(datos.getRubro()));
        curso.setLugar(limpiar(datos.getLugar()));
        curso.setCantidadMaterias(datos.getCantidadMaterias());
        curso.setRequisitos(limpiar(datos.getRequisitos()));

        String categoriaNombre = vacio(datos.getTipo()) ? CATEGORIA_GENERAL : CategoriaCurso.nombreCanonico(datos.getTipo());
        CategoriaCurso categoria = categorias.findByNombreIgnoreCase(categoriaNombre)
                .orElseGet(() -> categorias.save(new CategoriaCurso(categoriaNombre, "Categoría general de formación.")));
        curso.setCategoria(categoria);
        if (!vacio(datos.getRubro())) {
            curso.setSector(sectores.obtenerOCrear(datos.getRubro(),
                    "Rubro de formación y empleo cargado por administración."));
        } else {
            curso.setSector(null);
        }
    }

    private void validarCurso(CursoAdminRequestDTO datos) {
        if (datos == null || vacio(datos.getNombre())) {
            throw new IllegalArgumentException("El nombre del curso es obligatorio.");
        }
        validarEnlaceOpcional(datos.getUrlFuente(), "fuente");
    }

    private String validarEnlaceOpcional(String enlace, String campo) {
        if (vacio(enlace)) return null;
        try {
            URI uri = new URI(enlace.trim());
            if (uri.getHost() == null || !("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))) {
                throw new IllegalArgumentException("El enlace de " + campo + " debe usar HTTP o HTTPS.");
            }
            return uri.toString();
        } catch (URISyntaxException error) {
            throw new IllegalArgumentException("El enlace de " + campo + " no tiene un formato válido.");
        }
    }

    private boolean vacio(String valor) {
        return valor == null || valor.trim().isEmpty();
    }

    private String limpiar(String valor) {
        return valor == null ? null : valor.trim();
    }
}
