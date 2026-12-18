package ar.edu.cent35.oficia.dtos;

import com.fasterxml.jackson.annotation.JsonProperty;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

/**
 * Herramientas de práctica de OficIA: simulador de entrevista y analizador de CV.
 * Ninguna guarda datos: llega el texto, se analiza en memoria y se devuelve el resultado.
 * Los nombres de los campos JSON se fijan a mano porque el proyecto usa SNAKE_CASE.
 */
public final class AsistenteDTO {
    private AsistenteDTO() { }

    /** Quién generó el resultado: la IA (Gemini o Groq) o el respaldo local por reglas. */
    public static final String MOTOR_IA = "IA";
    public static final String MOTOR_LOCAL = "LOCAL";

    // ---------- Simulador de entrevista ----------

    public static class PreguntasSolicitud {
        @NotBlank @Size(max = 60) private String puesto;
        /** Código del rubro (comercio, industria...). Opcional: si falta o no existe se deduce del puesto. */
        @Size(max = 30) private String rubro;
        public String getPuesto() { return puesto; } public void setPuesto(String v) { puesto = v; }
        public String getRubro() { return rubro; } public void setRubro(String v) { rubro = v; }
    }

    public static class Pregunta {
        @JsonProperty("id") private int id;
        @JsonProperty("texto") private String texto;
        /** Qué busca quien entrevista con esa pregunta. */
        @JsonProperty("pista") private String pista;
        public Pregunta() { }
        public Pregunta(int id, String texto, String pista) { this.id = id; this.texto = texto; this.pista = pista; }
        public int getId() { return id; } public String getTexto() { return texto; } public String getPista() { return pista; }
    }

    public static class PreguntasRespuesta {
        @JsonProperty("puesto") private String puesto;
        /** Nombre del rubro que se usó (puede ser null si no se pudo deducir). */
        @JsonProperty("rubro") private String rubro;
        /** Cómo suele ser el proceso de selección en ese rubro; es orientación general, no una regla. */
        @JsonProperty("proceso") private List<String> proceso = new ArrayList<>();
        @JsonProperty("preguntas") private List<Pregunta> preguntas = new ArrayList<>();
        @JsonProperty("motor") private String motor;
        @JsonProperty("modelo") private String modelo;
        @JsonProperty("aviso") private String aviso;
        public PreguntasRespuesta() { }
        public PreguntasRespuesta(String puesto, String rubro, List<String> proceso, List<Pregunta> preguntas,
                                  String motor, String modelo, String aviso) {
            this.puesto = puesto; this.rubro = rubro; this.proceso = proceso; this.preguntas = preguntas;
            this.motor = motor; this.modelo = modelo; this.aviso = aviso;
        }
        public String getPuesto() { return puesto; } public String getRubro() { return rubro; }
        public List<String> getProceso() { return proceso; } public List<Pregunta> getPreguntas() { return preguntas; }
        public String getMotor() { return motor; } public String getModelo() { return modelo; } public String getAviso() { return aviso; }
    }

    public static class ParRespuesta {
        @NotBlank @Size(max = 250) private String pregunta;
        /** Puede venir vacía si la persona saltó la pregunta. */
        @NotNull @Size(max = 900) private String respuesta;
        public String getPregunta() { return pregunta; } public void setPregunta(String v) { pregunta = v; }
        public String getRespuesta() { return respuesta; } public void setRespuesta(String v) { respuesta = v; }
    }

    public static class DevolucionSolicitud {
        @NotBlank @Size(max = 60) private String puesto;
        @Size(max = 30) private String rubro;
        @NotEmpty @Size(max = 5) @Valid private List<ParRespuesta> respuestas = new ArrayList<>();
        public String getPuesto() { return puesto; } public void setPuesto(String v) { puesto = v; }
        public String getRubro() { return rubro; } public void setRubro(String v) { rubro = v; }
        public List<ParRespuesta> getRespuestas() { return respuestas; }
        public void setRespuestas(List<ParRespuesta> v) { respuestas = v == null ? new ArrayList<>() : v; }
    }

    public static class ItemDevolucion {
        @JsonProperty("pregunta") private String pregunta;
        /** De 1 a 5; 0 si la pregunta quedó sin responder. */
        @JsonProperty("puntaje") private int puntaje;
        @JsonProperty("bien") private String bien;
        @JsonProperty("mejorar") private String mejorar;
        /** Ejemplo de cómo redactarla mejor; sólo lo da la IA. */
        @JsonProperty("ejemplo") private String ejemplo;
        public ItemDevolucion() { }
        public ItemDevolucion(String pregunta, int puntaje, String bien, String mejorar, String ejemplo) {
            this.pregunta = pregunta; this.puntaje = puntaje; this.bien = bien; this.mejorar = mejorar; this.ejemplo = ejemplo;
        }
        public String getPregunta() { return pregunta; } public int getPuntaje() { return puntaje; }
        public String getBien() { return bien; } public String getMejorar() { return mejorar; } public String getEjemplo() { return ejemplo; }
    }

    public static class Devolucion {
        @JsonProperty("puesto") private String puesto;
        /** De 0 a 100. */
        @JsonProperty("puntaje_general") private int puntajeGeneral;
        @JsonProperty("nivel") private String nivel;
        @JsonProperty("items") private List<ItemDevolucion> items = new ArrayList<>();
        @JsonProperty("consejos") private List<String> consejos = new ArrayList<>();
        @JsonProperty("motor") private String motor;
        @JsonProperty("modelo") private String modelo;
        @JsonProperty("aviso") private String aviso;
        public Devolucion() { }
        public Devolucion(String puesto, int puntajeGeneral, String nivel, List<ItemDevolucion> items, List<String> consejos,
                          String motor, String modelo, String aviso) {
            this.puesto = puesto; this.puntajeGeneral = puntajeGeneral; this.nivel = nivel; this.items = items;
            this.consejos = consejos; this.motor = motor; this.modelo = modelo; this.aviso = aviso;
        }
        public String getPuesto() { return puesto; } public int getPuntajeGeneral() { return puntajeGeneral; }
        public String getNivel() { return nivel; } public List<ItemDevolucion> getItems() { return items; }
        public List<String> getConsejos() { return consejos; } public String getMotor() { return motor; }
        public String getModelo() { return modelo; } public String getAviso() { return aviso; }
    }

    // ---------- Analizador de CV ----------

    public static class CvSolicitud {
        /** CV pegado como texto. Mínimo y máximo para evitar tanto el vacío como el abuso. */
        @NotBlank @Size(min = 80, max = 7000) private String texto;
        @Size(max = 60) private String puesto;
        @Size(max = 30) private String rubro;
        /** Aviso de empleo pegado (opcional): sirve para comparar sus términos con los del CV. */
        @Size(max = 3000) private String aviso;
        public String getTexto() { return texto; } public void setTexto(String v) { texto = v; }
        public String getPuesto() { return puesto; } public void setPuesto(String v) { puesto = v; }
        public String getRubro() { return rubro; } public void setRubro(String v) { rubro = v; }
        public String getAviso() { return aviso; } public void setAviso(String v) { aviso = v; }
    }

    public static class SeccionCv {
        @JsonProperty("nombre") private String nombre;
        @JsonProperty("presente") private boolean presente;
        public SeccionCv() { }
        public SeccionCv(String nombre, boolean presente) { this.nombre = nombre; this.presente = presente; }
        public String getNombre() { return nombre; } public boolean isPresente() { return presente; }
    }

    /** Fragmento del CV que se resalta: posiciones [desde, hasta) sobre {@code CvRespuesta.texto}. */
    public static class Marca {
        public static final String FUERTE = "fuerte";
        public static final String MEJORAR = "mejorar";
        public static final String SACAR = "sacar";
        @JsonProperty("desde") private int desde;
        @JsonProperty("hasta") private int hasta;
        /** "fuerte" (suma), "mejorar" (genérico o vago) o "sacar" (dato personal que conviene quitar). */
        @JsonProperty("tipo") private String tipo;
        @JsonProperty("motivo") private String motivo;
        public Marca() { }
        public Marca(int desde, int hasta, String tipo, String motivo) {
            this.desde = desde; this.hasta = hasta; this.tipo = tipo; this.motivo = motivo;
        }
        public int getDesde() { return desde; } public int getHasta() { return hasta; }
        public String getTipo() { return tipo; } public String getMotivo() { return motivo; }
    }

    public static class CvRespuesta {
        /** De 0 a 100. */
        @JsonProperty("puntaje") private int puntaje;
        @JsonProperty("resumen") private String resumen;
        @JsonProperty("secciones") private List<SeccionCv> secciones = new ArrayList<>();
        @JsonProperty("fortalezas") private List<String> fortalezas = new ArrayList<>();
        @JsonProperty("mejoras") private List<String> mejoras = new ArrayList<>();
        @JsonProperty("palabras_detectadas") private List<String> palabrasDetectadas = new ArrayList<>();
        @JsonProperty("palabras_sugeridas") private List<String> palabrasSugeridas = new ArrayList<>();
        @JsonProperty("rubro") private String rubro;
        @JsonProperty("consejos_rubro") private List<String> consejosRubro = new ArrayList<>();
        /** Porcentaje de términos del aviso que aparecen en el CV; null si no se pegó un aviso. */
        @JsonProperty("coincidencia") private Integer coincidencia;
        @JsonProperty("faltan_aviso") private List<String> faltanAviso = new ArrayList<>();
        /** Recomendaciones de formato para pasar los filtros automáticos (ATS). */
        @JsonProperty("formato") private List<String> formato = new ArrayList<>();
        /** El CV tal como se analizó (limpio y acotado): las marcas apuntan a posiciones de este texto. */
        @JsonProperty("texto") private String texto;
        @JsonProperty("marcas") private List<Marca> marcas = new ArrayList<>();
        @JsonProperty("motor") private String motor;
        @JsonProperty("modelo") private String modelo;
        @JsonProperty("aviso") private String aviso;
        /** Lo que Ofi averiguó en la web sobre el puesto u organización; null si no se buscó o no encontró nada. */
        @JsonProperty("contexto_puesto") private String contextoPuesto;
        public CvRespuesta() { }
        public String getContextoPuesto() { return contextoPuesto; } public void setContextoPuesto(String v) { contextoPuesto = v; }
        public String getTexto() { return texto; } public void setTexto(String v) { texto = v; }
        public List<Marca> getMarcas() { return marcas; } public void setMarcas(List<Marca> v) { marcas = v; }
        public int getPuntaje() { return puntaje; } public void setPuntaje(int v) { puntaje = v; }
        public String getResumen() { return resumen; } public void setResumen(String v) { resumen = v; }
        public List<SeccionCv> getSecciones() { return secciones; } public void setSecciones(List<SeccionCv> v) { secciones = v; }
        public List<String> getFortalezas() { return fortalezas; } public void setFortalezas(List<String> v) { fortalezas = v; }
        public List<String> getMejoras() { return mejoras; } public void setMejoras(List<String> v) { mejoras = v; }
        public List<String> getPalabrasDetectadas() { return palabrasDetectadas; } public void setPalabrasDetectadas(List<String> v) { palabrasDetectadas = v; }
        public List<String> getPalabrasSugeridas() { return palabrasSugeridas; } public void setPalabrasSugeridas(List<String> v) { palabrasSugeridas = v; }
        public String getRubro() { return rubro; } public void setRubro(String v) { rubro = v; }
        public List<String> getConsejosRubro() { return consejosRubro; } public void setConsejosRubro(List<String> v) { consejosRubro = v; }
        public Integer getCoincidencia() { return coincidencia; } public void setCoincidencia(Integer v) { coincidencia = v; }
        public List<String> getFaltanAviso() { return faltanAviso; } public void setFaltanAviso(List<String> v) { faltanAviso = v; }
        public List<String> getFormato() { return formato; } public void setFormato(List<String> v) { formato = v; }
        public String getMotor() { return motor; } public void setMotor(String v) { motor = v; }
        public String getModelo() { return modelo; } public void setModelo(String v) { modelo = v; }
        public String getAviso() { return aviso; } public void setAviso(String v) { aviso = v; }
    }
}
