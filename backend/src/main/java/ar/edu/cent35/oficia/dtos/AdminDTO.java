package ar.edu.cent35.oficia.dtos;

import ar.edu.cent35.oficia.models.Curso.Modalidad;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Administración: altas y ediciones de cursos. */
public final class AdminDTO {
    private AdminDTO() { }

    /** Entrada validada para altas y modificaciones manuales del catálogo por administración. */
    public static class CursoAdminRequestDTO {
        @NotBlank @Size(max = 350) private String nombre;
        @Size(max = 6000) private String descripcion;
        @Size(max = 120) private String duracion;
        @Size(max = 1500) private String urlFuente;
        private Modalidad modalidad = Modalidad.A_DEFINIR;
        @Size(max = 200) private String institucion;
        @Size(max = 120) private String tipo;
        @Size(max = 200) private String horario;
        @Size(max = 120) private String edad;
        @Size(max = 200) private String estado;
        @Size(max = 200) private String cupo;
        @Size(max = 120) private String rubro;
        @Size(max = 500) private String lugar;
        @Size(max = 80) private String institucionTelefono;
        @Min(0) @Max(500) private Integer cantidadMaterias;
        @Size(max = 1500) private String requisitos;

        public String getNombre() { return nombre; }
        public void setNombre(String nombre) { this.nombre = nombre; }
        public String getDescripcion() { return descripcion; }
        public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
        public String getDuracion() { return duracion; }
        public void setDuracion(String duracion) { this.duracion = duracion; }
        public String getUrlFuente() { return urlFuente; }
        public void setUrlFuente(String urlFuente) { this.urlFuente = urlFuente; }
        public Modalidad getModalidad() { return modalidad; }
        public void setModalidad(Modalidad modalidad) { this.modalidad = modalidad; }
        public String getInstitucion() { return institucion; }
        public void setInstitucion(String institucion) { this.institucion = institucion; }
        public String getTipo() { return tipo; }
        public void setTipo(String tipo) { this.tipo = tipo; }
        public String getHorario() { return horario; }
        public void setHorario(String horario) { this.horario = horario; }
        public String getEdad() { return edad; }
        public void setEdad(String edad) { this.edad = edad; }
        public String getEstado() { return estado; }
        public void setEstado(String estado) { this.estado = estado; }
        public String getCupo() { return cupo; }
        public void setCupo(String cupo) { this.cupo = cupo; }
        public String getRubro() { return rubro; }
        public void setRubro(String rubro) { this.rubro = rubro; }
        public String getInstitucionTelefono() { return institucionTelefono; }
        public void setInstitucionTelefono(String institucionTelefono) { this.institucionTelefono = institucionTelefono; }
        public String getLugar() { return lugar; }
        public void setLugar(String lugar) { this.lugar = lugar; }
        public Integer getCantidadMaterias() { return cantidadMaterias; }
        public void setCantidadMaterias(Integer cantidadMaterias) { this.cantidadMaterias = cantidadMaterias; }
        public String getRequisitos() { return requisitos; }
        public void setRequisitos(String requisitos) { this.requisitos = requisitos; }
    }
}
