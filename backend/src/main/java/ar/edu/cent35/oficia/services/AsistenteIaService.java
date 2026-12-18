package ar.edu.cent35.oficia.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Punto único para pedirle un JSON a la IA desde las herramientas de práctica: prueba Gemini (con cada clave
 * configurada) y después Groq, igual que la orientación de cursos. Si ninguna responde devuelve null y quien llama
 * usa su respaldo local. No registra ni guarda el prompt: puede contener texto personal del CV o de las respuestas.
 */
@Service
public class AsistenteIaService {
    private static final Logger LOG = LoggerFactory.getLogger(AsistenteIaService.class);
    /** Tiempo máximo total de reintentos, para que la persona no espere más que esto antes de ver el respaldo. */
    private static final long LIMITE_MS = 14_000L;

    /** Respuesta ya interpretada como JSON y el modelo que la generó. */
    public static class Resultado {
        private final JsonNode json;
        private final String modelo;
        Resultado(JsonNode json, String modelo) { this.json = json; this.modelo = modelo; }
        public JsonNode getJson() { return json; }
        public String getModelo() { return modelo; }
    }

    private final GeminiService gemini;
    private final GroqService groq;
    private final ObjectMapper mapper;

    public AsistenteIaService(GeminiService gemini, GroqService groq, ObjectMapper mapper) {
        this.gemini = gemini;
        this.groq = groq;
        this.mapper = mapper;
    }

    /** Devuelve el JSON de la IA o null si Gemini y Groq no están disponibles. */
    public Resultado consultar(String prompt) {
        long inicio = System.currentTimeMillis();
        if (gemini.estaConfigurado()) {
            for (int clave = 0; clave < gemini.cantidadClaves(); clave++) {
                for (int intento = 1; ; intento++) {
                    try {
                        return new Resultado(mapper.readTree(gemini.completarJson(prompt, clave)), gemini.getModelo());
                    } catch (Exception exception) {
                        long espera = 1000L * intento;
                        if (!gemini.esTransitorio(exception) || System.currentTimeMillis() - inicio + espera >= LIMITE_MS) {
                            LOG.warn("Gemini (clave {}) no respondió a la herramienta de práctica: {}", clave + 1, exception.getClass().getSimpleName());
                            break;
                        }
                        if (!pausar(espera)) return null;
                    }
                }
            }
        } else {
            LOG.info("Gemini sin configurar para las herramientas de práctica.");
        }
        if (groq.estaConfigurado()) {
            for (int intento = 1; ; intento++) {
                try {
                    return new Resultado(mapper.readTree(groq.completarJson(prompt)), groq.getModelo());
                } catch (Exception exception) {
                    long espera = 1000L * intento;
                    if (!groq.esTransitorio(exception) || System.currentTimeMillis() - inicio + espera >= LIMITE_MS) {
                        LOG.warn("Groq no respondió a la herramienta de práctica: {}", exception.getClass().getSimpleName());
                        break;
                    }
                    if (!pausar(espera)) return null;
                }
            }
        } else {
            LOG.info("Groq sin configurar para las herramientas de práctica.");
        }
        return null;
    }

    /**
     * Pide a Gemini (con búsqueda web) un resumen breve sobre un puesto u organización. Devuelve null si no hay
     * Gemini, si falla o si no encontró nada confiable: quien llama sigue sin ese dato. Un intento por clave, sin esperas largas.
     */
    public String investigar(String consulta) {
        if (!gemini.estaConfigurado()) return null;
        for (int clave = 0; clave < gemini.cantidadClaves(); clave++) {
            try {
                String texto = gemini.investigar(consulta, clave);
                return texto == null || texto.trim().isEmpty() || texto.contains("SIN_DATOS") ? null : texto.trim();
            } catch (Exception exception) {
                LOG.warn("Gemini (clave {}) no pudo investigar el puesto: {}", clave + 1, exception.getClass().getSimpleName());
            }
        }
        return null;
    }

    /** Serializa los datos de la persona como JSON para que viajen como dato y no como instrucción dentro del prompt. */
    public String comoDato(Object datos) {
        try {
            return mapper.writeValueAsString(datos);
        } catch (Exception exception) {
            throw new IllegalArgumentException("No se pudo preparar la consulta.");
        }
    }

    private boolean pausar(long milisegundos) {
        try {
            Thread.sleep(milisegundos);
            return true;
        } catch (InterruptedException interrupcion) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
