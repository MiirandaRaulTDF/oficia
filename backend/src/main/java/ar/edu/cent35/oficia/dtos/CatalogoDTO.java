package ar.edu.cent35.oficia.dtos;

import ar.edu.cent35.oficia.models.Curso;
import ar.edu.cent35.oficia.models.EstadisticaIpiec;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

/** Lectura pública del catálogo: cursos e indicadores IPIEC. */
public final class CatalogoDTO {
    private CatalogoDTO() { }

    /** Salida del catálogo compatible con los nombres de campos que consume el frontend anterior. */
    public static class CursoDTO {
        private Integer id;
        @JsonProperty("nombre") private String nombre;
        @JsonProperty("institucion") private String institucion;
        @JsonProperty("rubro") private String rubro;
        @JsonProperty("url_fuente") private String urlFuente;
        @JsonProperty("tipo") private String tipo;
        @JsonProperty("horario") private String horario;
        @JsonProperty("edad") private String edad;
        @JsonProperty("estado") private String estado;
        @JsonProperty("cupo") private String cupo;
        @JsonProperty("modalidad") private String modalidad;
        @JsonProperty("descripcion") private String descripcion;
        @JsonProperty("duracion") private String duracion;
        @JsonProperty("puntaje_compatibilidad") private Double puntajeCompatibilidad;
        @JsonProperty("justificacion") private String justificacion;
        @JsonProperty("lugar") private String lugar;
        @JsonProperty("institucion_telefono") private String institucionTelefono;
        @JsonProperty("cantidad_materias") private Integer cantidadMaterias;
        @JsonProperty("requisitos") private String requisitos;
        @JsonProperty("activo") private boolean activo;
        @JsonProperty("fecha_actualizacion") private java.time.LocalDateTime fechaActualizacion;

        public CursoDTO() { }

        /** Mapea los atributos persistidos evitando serializar relaciones Hibernate. */
        public CursoDTO(Curso curso) { this(curso,null,null); }
        /** Constructor usado por el matching para sumar puntaje y explicación a la respuesta. */
        public CursoDTO(Curso curso,Double puntaje,String motivo) {
            id=curso.getId(); nombre=curso.getNombre(); institucion=curso.obtenerInstitucion(); rubro=curso.getRubro();
            urlFuente=curso.getUrlFuente(); tipo=curso.getTipo(); horario=curso.getHorario(); edad=curso.getEdadDestinatarios();
            estado=curso.getEstadoInscripcion(); cupo=curso.getCupo(); modalidad=curso.getModalidad()==null?null:curso.getModalidad().name();
            descripcion=curso.getDescripcion(); duracion=curso.getDuracion(); puntajeCompatibilidad=puntaje; justificacion=motivo;
            lugar=curso.getLugar(); institucionTelefono=curso.obtenerTelefonoInstitucion(); cantidadMaterias=curso.getCantidadMaterias(); requisitos=curso.getRequisitos();
            activo=curso.isActivo();
            fechaActualizacion=curso.getFechaActualizacion();
        }
        public Integer getId(){return id;} public void setId(Integer v){id=v;}
        public String getNombre(){return nombre;} public void setNombre(String v){nombre=v;}
        public String getInstitucion(){return institucion;} public void setInstitucion(String v){institucion=v;}
        public String getRubro(){return rubro;} public void setRubro(String v){rubro=v;}
        public String getUrlFuente(){return urlFuente;} public void setUrlFuente(String v){urlFuente=v;}
        public String getTipo(){return tipo;} public void setTipo(String v){tipo=v;}
        public String getHorario(){return horario;} public void setHorario(String v){horario=v;}
        public String getEdad(){return edad;} public void setEdad(String v){edad=v;}
        public String getEstado(){return estado;} public void setEstado(String v){estado=v;}
        public String getCupo(){return cupo;} public void setCupo(String v){cupo=v;}
        public String getModalidad(){return modalidad;} public void setModalidad(String v){modalidad=v;}
        public String getDescripcion(){return descripcion;} public void setDescripcion(String v){descripcion=v;}
        public String getDuracion(){return duracion;} public void setDuracion(String v){duracion=v;}
        public Double getPuntajeCompatibilidad(){return puntajeCompatibilidad;} public void setPuntajeCompatibilidad(Double v){puntajeCompatibilidad=v;}
        public String getJustificacion(){return justificacion;} public void setJustificacion(String v){justificacion=v;}
        public String getInstitucionTelefono(){return institucionTelefono;} public void setInstitucionTelefono(String v){institucionTelefono=v;}
        public String getLugar(){return lugar;} public void setLugar(String v){lugar=v;}
        public Integer getCantidadMaterias(){return cantidadMaterias;} public void setCantidadMaterias(Integer v){cantidadMaterias=v;}
        public String getRequisitos(){return requisitos;} public void setRequisitos(String v){requisitos=v;}
        public boolean isActivo(){return activo;} public void setActivo(boolean v){activo=v;}
        public java.time.LocalDateTime getFechaActualizacion(){return fechaActualizacion;} public void setFechaActualizacion(java.time.LocalDateTime v){fechaActualizacion=v;}
    }

    /** DTO de mediciones IPIEC: junta en una sola respuesta la medición, su indicador y su dimensión. */
    public static class EstadisticaDTO {
        private Integer id;
        private String indicador;
        private Double valor;
        private String unidad;
        private LocalDate fecha;
        private String periodo;
        private String fuente;
        private String dimension;

        public EstadisticaDTO() { }

        public EstadisticaDTO(EstadisticaIpiec estadistica) {
            id = estadistica.getId();
            indicador = estadistica.getNombreIndicador();
            valor = estadistica.getValor();
            unidad = estadistica.getUnidad();
            fecha = estadistica.getFecha();
            periodo = estadistica.getPeriodo();
            fuente = estadistica.getFuente();
            dimension = estadistica.getNombreDimension();
        }

        public Integer getId() { return id; }
        public String getIndicador() { return indicador; }
        public Double getValor() { return valor; }
        public String getUnidad() { return unidad; }
        public LocalDate getFecha() { return fecha; }
        public String getPeriodo() { return periodo; }
        public String getFuente() { return fuente; }
        public String getDimension() { return dimension; }
    }
}
