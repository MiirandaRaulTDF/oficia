package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.configurations.ApiExceptionHandler.ServicioExternoException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cliente HTTP para la API de Groq (formato compatible con OpenAI: /chat/completions).
 * Es la segunda IA que se puede elegir en la portada del chat. Recibe exactamente el mismo
 * prompt que Gemini y devuelve el mismo JSON, que EvaluacionService valida igual.
 * La clave se lee de la variable de entorno GROQ_API_KEY: no se guarda en el repositorio
 * ni se devuelve en las respuestas del backend.
 */
@Service
public class GroqService {

    private static final String ENDPOINT = "https://api.groq.com/openai/v1/chat/completions";
    /** Refuerza el idioma y el formato; el resto de las instrucciones viaja en el prompt compartido con Gemini. */
    private static final String SISTEMA = "Respondé siempre en español rioplatense, tratando de vos. "
            + "Devolvé únicamente un objeto JSON válido, sin Markdown ni texto fuera del JSON.";

    private final RestTemplate restTemplate;
    private final String apiKey;
    private final String model;

    public GroqService(RestTemplate restTemplate,
                       @Value("${oficia.groq.api-key:}") String apiKey,
                       @Value("${oficia.groq.model:openai/gpt-oss-120b}") String model) {
        this.restTemplate = restTemplate;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.trim().isEmpty() ? "openai/gpt-oss-120b" : model.trim();
    }

    /** Informa sólo si existe una clave; nunca expone ni registra su contenido. */
    public boolean estaConfigurado() {
        return !apiKey.isEmpty();
    }

    /** Nombre público del modelo, para que la interfaz indique qué motor se usó. */
    public String getModelo() {
        return model;
    }

    /** Envía el prompt y pide una salida JSON (modo json_object de Groq). */
    @SuppressWarnings("unchecked")
    public String completarJson(String prompt) {
        if (!estaConfigurado()) {
            throw new ServicioExternoException("GROQ_API_KEY no está configurada.");
        }
        List<Map<String, Object>> mensajes = new ArrayList<>();
        mensajes.add(mensaje("system", SISTEMA));
        mensajes.add(mensaje("user", prompt));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", mensajes);
        body.put("temperature", 0.4);
        // Los modelos gpt-oss "razonan" antes de responder y ese razonamiento cuenta como salida: se pide poco
        // razonamiento y un margen suficiente para el JSON. El plan gratis de Groq tiene un tope de 8.000 tokens por minuto.
        body.put("max_completion_tokens", 3500);
        if (model.startsWith("openai/gpt-oss")) body.put("reasoning_effort", "low");
        Map<String, Object> formato = new LinkedHashMap<>();
        formato.put("type", "json_object");
        body.put("response_format", formato);

        ResponseEntity<Map> response;
        try {
            response = restTemplate.postForEntity(ENDPOINT, new HttpEntity<>(body, headers()), Map.class);
        } catch (HttpStatusCodeException exception) {
            // Se conserva el estado HTTP, nunca el cuerpo ni la URL.
            throw new ServicioExternoException("Groq respondió con HTTP "
                    + exception.getRawStatusCode() + ".", exception);
        } catch (ResourceAccessException exception) {
            throw new ServicioExternoException("No se pudo conectar con Groq dentro del tiempo límite.", exception);
        } catch (RuntimeException exception) {
            throw new ServicioExternoException("Falló la comunicación con Groq.", exception);
        }

        try {
            Map<String, Object> cuerpo = response.getBody();
            List<Map<String, Object>> opciones = (List<Map<String, Object>>) cuerpo.get("choices");
            Map<String, Object> primera = opciones.get(0);
            Map<String, Object> mensajeIa = (Map<String, Object>) primera.get("message");
            String generado = String.valueOf(mensajeIa.get("content")).trim();
            if (generado.isEmpty() || "null".equals(generado)) {
                throw new ServicioExternoException("Groq devolvió una respuesta vacía.");
            }
            if ("length".equals(String.valueOf(primera.get("finish_reason")))) {
                throw new ServicioExternoException("Groq cortó la respuesta antes de terminar el JSON.");
            }
            return soloJson(generado);
        } catch (ServicioExternoException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ServicioExternoException("Groq respondió sin un bloque de texto utilizable.", exception);
        }
    }

    /**
     * Indica si vale la pena reintentar: caídas de conexión, 429, 5xx, respuestas vacías o JSON mal formado.
     * Una clave inválida o una petición rechazada (400/401/403/404/413) no mejora reintentando.
     */
    public boolean esTransitorio(Throwable error) {
        for (Throwable actual = error; actual != null; actual = actual.getCause()) {
            if (actual instanceof ResourceAccessException) return true;
            if (actual instanceof HttpStatusCodeException) {
                int estado = ((HttpStatusCodeException) actual).getRawStatusCode();
                return estado == 429 || estado == 408 || estado >= 500;
            }
        }
        String mensaje = error == null || error.getMessage() == null ? "" : error.getMessage();
        return !(error instanceof ServicioExternoException) || mensaje.contains("vacía") || mensaje.contains("bloque de texto");
    }

    /** Si el modelo envolvió el JSON en un bloque de código o agregó texto alrededor, se queda con el objeto JSON. */
    private String soloJson(String texto) {
        int desde = texto.indexOf('{');
        int hasta = texto.lastIndexOf('}');
        return desde >= 0 && hasta > desde ? texto.substring(desde, hasta + 1) : texto;
    }

    private Map<String, Object> mensaje(String rol, String contenido) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", rol);
        m.put("content", contenido);
        return m;
    }

    private HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.setBearerAuth(apiKey);
        return headers;
    }
}
