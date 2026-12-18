package ar.edu.cent35.oficia.dtos;

import ar.edu.cent35.oficia.dtos.CatalogoDTO.CursoDTO;
import com.fasterxml.jackson.annotation.JsonProperty;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Test vocacional del modo juvenil (estudiantes del secundario).
 * No lleva cuenta ni se guarda: llega el cuestionario, se devuelve la orientación y ahí termina.
 * Los textos de las preguntas viven en el front; acá sólo viajan identificadores que el servidor valida
 * contra una lista cerrada, de modo que no se puede mandar texto libre salvo el comentario final.
 */
public final class OrientacionJuvenilDTO {
    private OrientacionJuvenilDTO() { }

    public static class Solicitud {
        /** 3_anio, 4_anio, 5_anio, 6_anio o ya_egrese. */
        @NotNull @Size(max = 20) private String anio;
        /** tecnica, bachiller, economia, arte u otra. */
        @NotNull @Size(max = 20) private String modalidad;
        /** Respuesta a cada actividad: 0 = no es lo mío, 1 = puede ser, 2 = me encanta. Deben llegar las 12. */
        @NotEmpty @Size(max = 12) private Map<@Size(max = 6) String, Integer> intereses = new LinkedHashMap<>();
        @Size(max = 3) private List<@Size(max = 30) String> materias = new ArrayList<>();
        @Size(max = 2) private List<@Size(max = 30) String> fortalezas = new ArrayList<>();
        @Size(max = 2) private List<@Size(max = 30) String> valores = new ArrayList<>();
        @NotNull @Size(max = 20) private String lugar;
        @NotNull @Size(max = 30) private String trabajo;
        // El proyecto usa SNAKE_CASE; se fija el nombre a mano para que no dependa de esa configuración.
        @JsonProperty("tipo_estudio") @NotNull @Size(max = 20) private String tipoEstudio;
        @NotNull @Size(max = 20) private String certeza;
        @Size(max = 3) private List<@Size(max = 30) String> frenos = new ArrayList<>();
        @Size(max = 300) private String comentario;

        public String getAnio() { return anio; } public void setAnio(String v) { anio = v; }
        public String getModalidad() { return modalidad; } public void setModalidad(String v) { modalidad = v; }
        public Map<String, Integer> getIntereses() { return intereses; }
        public void setIntereses(Map<String, Integer> v) { intereses = v == null ? new LinkedHashMap<>() : v; }
        public List<String> getMaterias() { return materias; }
        public void setMaterias(List<String> v) { materias = v == null ? new ArrayList<>() : v; }
        public List<String> getFortalezas() { return fortalezas; }
        public void setFortalezas(List<String> v) { fortalezas = v == null ? new ArrayList<>() : v; }
        public List<String> getValores() { return valores; }
        public void setValores(List<String> v) { valores = v == null ? new ArrayList<>() : v; }
        public String getLugar() { return lugar; } public void setLugar(String v) { lugar = v; }
        public String getTrabajo() { return trabajo; } public void setTrabajo(String v) { trabajo = v; }
        public String getTipoEstudio() { return tipoEstudio; } public void setTipoEstudio(String v) { tipoEstudio = v; }
        public String getCerteza() { return certeza; } public void setCerteza(String v) { certeza = v; }
        public List<String> getFrenos() { return frenos; }
        public void setFrenos(List<String> v) { frenos = v == null ? new ArrayList<>() : v; }
        public String getComentario() { return comentario; } public void setComentario(String v) { comentario = v; }
    }

    /** Uno de los seis estilos de interés (modelo de Holland) con su peso relativo en este perfil. */
    public static class Estilo {
        @JsonProperty("tipo") private String tipo;
        @JsonProperty("nombre") private String nombre;
        @JsonProperty("porcentaje") private int porcentaje;
        @JsonProperty("descripcion") private String descripcion;
        @JsonProperty("campos") private String campos;
        public Estilo() { }
        public Estilo(String tipo, String nombre, int porcentaje, String descripcion, String campos) {
            this.tipo = tipo; this.nombre = nombre; this.porcentaje = porcentaje; this.descripcion = descripcion; this.campos = campos;
        }
        public String getTipo() { return tipo; } public String getNombre() { return nombre; }
        public int getPorcentaje() { return porcentaje; } public String getDescripcion() { return descripcion; }
        public String getCampos() { return campos; }
    }

    public static class Respuesta {
        @JsonProperty("codigo") private String codigo;
        @JsonProperty("estilos") private List<Estilo> estilos = new ArrayList<>();
        @JsonProperty("resumen") private String resumen;
        @JsonProperty("fortalezas") private List<String> fortalezas = new ArrayList<>();
        @JsonProperty("propuestas") private List<CursoDTO> propuestas = new ArrayList<>();
        @JsonProperty("preguntas_para_pensar") private List<String> preguntas = new ArrayList<>();
        @JsonProperty("proximos_pasos") private List<String> pasos = new ArrayList<>();
        @JsonProperty("nota_lugar") private String notaLugar;
        @JsonProperty("aviso") private String aviso;
        @JsonProperty("modo_analisis") private String modoAnalisis;
        @JsonProperty("modelo_ia") private String modeloIa;
        @JsonProperty("advertencia") private String advertencia;

        public String getCodigo() { return codigo; } public void setCodigo(String v) { codigo = v; }
        public List<Estilo> getEstilos() { return estilos; } public void setEstilos(List<Estilo> v) { estilos = v; }
        public String getResumen() { return resumen; } public void setResumen(String v) { resumen = v; }
        public List<String> getFortalezas() { return fortalezas; } public void setFortalezas(List<String> v) { fortalezas = v; }
        public List<CursoDTO> getPropuestas() { return propuestas; } public void setPropuestas(List<CursoDTO> v) { propuestas = v; }
        public List<String> getPreguntas() { return preguntas; } public void setPreguntas(List<String> v) { preguntas = v; }
        public List<String> getPasos() { return pasos; } public void setPasos(List<String> v) { pasos = v; }
        public String getNotaLugar() { return notaLugar; } public void setNotaLugar(String v) { notaLugar = v; }
        public String getAviso() { return aviso; } public void setAviso(String v) { aviso = v; }
        public String getModoAnalisis() { return modoAnalisis; } public void setModoAnalisis(String v) { modoAnalisis = v; }
        public String getModeloIa() { return modeloIa; } public void setModeloIa(String v) { modeloIa = v; }
        public String getAdvertencia() { return advertencia; } public void setAdvertencia(String v) { advertencia = v; }
    }
}
