package ar.edu.cent35.oficia.dtos;

import ar.edu.cent35.oficia.dtos.CatalogoDTO.CursoDTO;
import ar.edu.cent35.oficia.models.Evaluacion;
import ar.edu.cent35.oficia.models.Evaluacion.Motor;
import ar.edu.cent35.oficia.models.ResultadoRuta;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import java.util.*;
import java.util.ArrayList;
import java.util.List;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Size;

/** Orientación: el cuestionario que llega, la ruta que se devuelve y el historial de la persona. */
public final class EvaluacionesDTO {
    private EvaluacionesDTO() { }

    /**
     * Perfil temporal de una evaluación; no obliga a crear una cuenta para recibir orientación.
     * No incluye un ID de persona: si hay sesión, el servidor la toma de la cookie, nunca del navegador.
     */
    public static class PerfilEvaluacionDTO {
        @Min(0) @Max(80) private Integer aniosExperiencia;
        @Size(max = 120) private String sectorPrevio;
        @Size(max = 120) private String disponibilidadHoraria;
        @Size(max = 200) private String interes;
        @Size(max = 60) private String rangoEdad;
        @Size(max = 120) private String nivelEducativo;
        @Size(max = 120) private String situacionActual;
        @Size(max = 40) private String personasACargo;
        @Size(max = 1200) private String comentarioLibre;
        @Size(max = 40) private List<@Size(max = 80) String> habilidades = new ArrayList<>();
        /** Ruta de respaldo (sin IA) que esta consulta vuelve a intentar: se reemplaza en lugar de crear otra. */
        private Integer reintentoDe;

        public Integer getReintentoDe() { return reintentoDe; }
        public void setReintentoDe(Integer reintentoDe) { this.reintentoDe = reintentoDe; }
        public Integer getAniosExperiencia() { return aniosExperiencia; }
        public void setAniosExperiencia(Integer aniosExperiencia) { this.aniosExperiencia = aniosExperiencia; }
        public String getSectorPrevio() { return sectorPrevio; }
        public void setSectorPrevio(String sectorPrevio) { this.sectorPrevio = sectorPrevio; }
        public String getDisponibilidadHoraria() { return disponibilidadHoraria; }
        public void setDisponibilidadHoraria(String disponibilidadHoraria) { this.disponibilidadHoraria = disponibilidadHoraria; }
        public String getInteres() { return interes; }
        public void setInteres(String interes) { this.interes = interes; }
        public String getRangoEdad() { return rangoEdad; }
        public void setRangoEdad(String rangoEdad) { this.rangoEdad = rangoEdad; }
        public String getNivelEducativo() { return nivelEducativo; }
        public void setNivelEducativo(String nivelEducativo) { this.nivelEducativo = nivelEducativo; }
        public String getSituacionActual() { return situacionActual; }
        public void setSituacionActual(String situacionActual) { this.situacionActual = situacionActual; }
        public String getPersonasACargo() { return personasACargo; }
        public void setPersonasACargo(String personasACargo) { this.personasACargo = personasACargo; }
        public String getComentarioLibre() { return comentarioLibre; }
        public void setComentarioLibre(String comentarioLibre) { this.comentarioLibre = comentarioLibre; }
        public List<String> getHabilidades() { return habilidades; }
        public void setHabilidades(List<String> habilidades) {
            this.habilidades = habilidades == null ? new ArrayList<>() : habilidades;
        }
    }

    /** Contrato JSON conservado del backend Python y ampliado con identificador de evaluación. */
    public static class EvaluacionRespuestaDTO {
        private Integer evaluacionId;
        @JsonProperty("sectores") private List<String> sectores=new ArrayList<>();
        @JsonProperty("cursos_relevantes") private List<CursoDTO> cursos=new ArrayList<>();
        @JsonProperty("plan_personalizado") private String planPersonalizado;
        @JsonProperty("modo_analisis") private String modoAnalisis;
        @JsonProperty("modelo_ia") private String modeloIa;
        @JsonProperty("advertencia") private String advertencia;
        public EvaluacionRespuestaDTO() { }
        /** Constructor de mapeo de la entidad cabecera a su salida agregada y ordenada. */
        public EvaluacionRespuestaDTO(Evaluacion evaluacion){evaluacionId=evaluacion.getId();sectores=new ArrayList<>(evaluacion.getSectores());planPersonalizado=evaluacion.getPlanPersonalizado();modoAnalisis=evaluacion.getMotorGeneracion()==null?null:evaluacion.getMotorGeneracion().name();advertencia=evaluacion.getAdvertenciaMotor();evaluacion.getResultados().stream().sorted(Comparator.comparing(r->r.getOrden()==null?Integer.MAX_VALUE:r.getOrden())).forEach(r->cursos.add(new CursoDTO(r.getCurso(),r.getPuntaje(),r.getJustificacion())));}
        public Integer getEvaluacionId(){return evaluacionId;} public void setEvaluacionId(Integer v){evaluacionId=v;}
        public List<String> getSectores(){return sectores;} public void setSectores(List<String> v){sectores=v==null?new ArrayList<>():v;}
        public List<CursoDTO> getCursos(){return cursos;} public void setCursos(List<CursoDTO> v){cursos=v==null?new ArrayList<>():v;}
        public String getPlanPersonalizado(){return planPersonalizado;} public void setPlanPersonalizado(String v){planPersonalizado=v;}
        public String getModoAnalisis(){return modoAnalisis;} public void setModoAnalisis(String v){modoAnalisis=v;}
        public String getModeloIa(){return modeloIa;} public void setModeloIa(String v){modeloIa=v;}
        public String getAdvertencia(){return advertencia;} public void setAdvertencia(String v){advertencia=v;}
    }

    /** Respuesta plana del historial para auditoría; no serializa asociaciones JPA recursivas. */
    public static class EvaluacionHistorialDTO {
        private Integer id; private LocalDateTime fecha; private String sectoresRecomendados; private String plan; private Motor motorGeneracion; private String advertenciaMotor; private List<CursoDTO> ruta=new ArrayList<>();
        public EvaluacionHistorialDTO() { }
        /** Mapea cabecera y cursos sugeridos al contrato de salida seguro. */
        public EvaluacionHistorialDTO(Evaluacion e){id=e.getId();fecha=e.getFecha();sectoresRecomendados=String.join(", ", e.getSectores());plan=e.getPlanPersonalizado();motorGeneracion=e.getMotorGeneracion();advertenciaMotor=e.getAdvertenciaMotor();e.getResultados().stream().sorted(Comparator.comparing(r->r.getOrden()==null?Integer.MAX_VALUE:r.getOrden())).forEach(r->ruta.add(new CursoDTO(r.getCurso(),r.getPuntaje(),r.getJustificacion())));}
        public Integer getId(){return id;} public void setId(Integer v){id=v;} public LocalDateTime getFecha(){return fecha;} public void setFecha(LocalDateTime v){fecha=v;}
        public String getSectoresRecomendados(){return sectoresRecomendados;} public void setSectoresRecomendados(String v){sectoresRecomendados=v;} public String getPlan(){return plan;} public void setPlan(String v){plan=v;}
        public List<CursoDTO> getRuta(){return ruta;} public void setRuta(List<CursoDTO> v){ruta=v==null?new ArrayList<>():v;}
        public Motor getMotorGeneracion(){return motorGeneracion;} public void setMotorGeneracion(Motor v){motorGeneracion=v;}
        public String getAdvertenciaMotor(){return advertenciaMotor;} public void setAdvertenciaMotor(String v){advertenciaMotor=v;}
    }
}
