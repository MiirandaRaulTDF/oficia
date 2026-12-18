package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;
import javax.persistence.*;
import java.time.LocalDateTime;

/** Oferta educativa normalizada, cargada desde el catálogo inicial o desde el panel de administración. */
@Entity
@Table(name = "curso")
public class Curso {
    /** Modalidad normalizada de cursada, usada en filtros y en el matching. */
    public enum Modalidad { PRESENCIAL, VIRTUAL, HIBRIDA, A_DEFINIR }


    @Id @GeneratedValue(strategy=GenerationType.AUTO,generator="native") @GenericGenerator(name="native",strategy="native")
    private Integer id;

    @Column(nullable=false,length=350) private String nombre;
    @Column(length=6000) private String descripcion;
    private String duracion;
    @Column(length=1500) private String urlFuente;
    @Enumerated(EnumType.STRING) private Modalidad modalidad;
    @ManyToOne private Institucion institucion;
    private String horario;
    private String edadDestinatarios;
    private String estadoInscripcion;
    private String cupo;
    // `rubro` y `tipo` ya no son columnas: se leen del sector y de la categoría para no guardar el mismo dato dos veces.
    // Estos campos temporales sólo sirven mientras se arma un curso que todavía no se guardó (importación del catálogo).
    @Transient private String rubroTemporal;
    @Transient private String tipoTemporal;
    @Column(length = 500) private String lugar;
    private Integer cantidadMaterias;
    @Column(length = 1500) private String requisitos;
    @Column(nullable = false) private boolean activo = true;
    private LocalDateTime fechaActualizacion;

    @ManyToOne private CategoriaCurso categoria;
    @ManyToOne private SectorLaboral sector;

    public Curso() { }

    /** Constructor principal para crear una oferta desde el JSON del catálogo o el panel. */
    public Curso(String nombre, String descripcion, String duracion, Modalidad modalidad, String urlFuente) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.duracion = duracion;
        this.modalidad = modalidad;
        this.urlFuente = urlFuente;
        this.activo = true;
        this.fechaActualizacion = LocalDateTime.now();
    }

    /** Identificador relacional que devuelven los endpoints. */
    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    /** Título del curso tal como lo publica la institución. */
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre == null ? null : nombre.trim(); }

    /** Descripción extraída o completada por Gemini cuando el contenido original es escaso. */
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    /** Duración expresada en la unidad publicada por la fuente. */
    public String getDuracion() { return duracion; }
    public void setDuracion(String duracion) { this.duracion = duracion; }

    /** Enlace original para validar fechas, requisitos y cupos. */
    public String getUrlFuente() { return urlFuente; }
    public void setUrlFuente(String urlFuente) { this.urlFuente = urlFuente; }

    public Modalidad getModalidad() { return modalidad; }
    public void setModalidad(Modalidad modalidad) { this.modalidad = modalidad; }

    /** Institución que dicta el curso (relación muchos-a-uno). */
    public Institucion getInstitucion() { return institucion; }
    public void setInstitucion(Institucion institucion) { this.institucion = institucion; }
    public String getInstitucionNombre() { return institucion == null ? null : institucion.getNombre(); }
    /** Teléfono de contacto de la institución; null si no se conoce. */
    public String obtenerTelefonoInstitucion() { return institucion == null ? null : institucion.getTelefono(); }

    /** Tipo de curso: es el nombre de su categoría (taller, carrera, curso…). */
    public String getTipo() { return categoria != null ? categoria.getNombre() : tipoTemporal; }
    public void setTipo(String tipo) { this.tipoTemporal = tipo; }

    public String getHorario() { return horario; }
    public void setHorario(String horario) { this.horario = horario; }

    public String getEdadDestinatarios() { return edadDestinatarios; }
    public void setEdadDestinatarios(String edadDestinatarios) { this.edadDestinatarios = edadDestinatarios; }

    public String getEstadoInscripcion() { return estadoInscripcion; }
    public void setEstadoInscripcion(String estadoInscripcion) { this.estadoInscripcion = estadoInscripcion; }

    public String getCupo() { return cupo; }
    public void setCupo(String cupo) { this.cupo = cupo; }

    /** Rubro del curso: es el nombre de su sector laboral. */
    public String getRubro() { return sector != null ? sector.getNombre() : rubroTemporal; }
    public void setRubro(String rubro) { this.rubroTemporal = rubro; }

    /** Lugar o sede publicada; null significa que la fuente no lo informó. */
    public String getLugar() { return lugar; }
    public void setLugar(String lugar) { this.lugar = lugar; }
    public Integer getCantidadMaterias() { return cantidadMaterias; }
    public void setCantidadMaterias(Integer cantidadMaterias) {
        if (cantidadMaterias != null && cantidadMaterias < 0) {
            throw new IllegalArgumentException("La cantidad de materias no puede ser negativa.");
        }
        this.cantidadMaterias = cantidadMaterias;
    }
    public String getRequisitos() { return requisitos; }
    public void setRequisitos(String requisitos) { this.requisitos = requisitos; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
    public void setFechaActualizacion(LocalDateTime fechaActualizacion) { this.fechaActualizacion = fechaActualizacion; }

    public CategoriaCurso getCategoria() { return categoria; }
    public void setCategoria(CategoriaCurso categoria) { this.categoria = categoria; }

    public SectorLaboral getSector() { return sector; }
    public void setSector(SectorLaboral sector) { this.sector = sector; }


    /** Nombre de la institución que dicta el curso, o null si no tiene. */
    public String obtenerInstitucion() {
        return getInstitucionNombre();
    }

    /** Actualiza la marca temporal cada vez que Hibernate inserta o modifica la oferta. */
    @PrePersist
    @PreUpdate
    protected void marcarActualizacion() {
        if (nombre != null) nombre = nombre.trim();
        fechaActualizacion = LocalDateTime.now();
    }
}
