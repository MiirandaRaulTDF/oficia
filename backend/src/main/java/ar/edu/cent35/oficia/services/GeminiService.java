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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cliente HTTP para la API de generación de contenido de Google Gemini.
 * La clave se lee del entorno del proceso Java: no se guarda en el repositorio
 * ni se devuelve en las respuestas del backend.
 */
@Service
public class GeminiService {

    private final RestTemplate restTemplate;
    /** Claves configuradas, en orden de uso: la segunda sólo se prueba si la primera falla. */
    private final List<String> apiKeys = new ArrayList<>();
    private final String model;

    /** Spring entrega las dependencias y la configuración mediante constructor. */
    public GeminiService(RestTemplate restTemplate,
                         @Value("${oficia.gemini.api-key:}") String apiKey,
                         @Value("${oficia.gemini.api-key-2:}") String apiKey2,
                         @Value("${oficia.gemini.model:gemini-3.5-flash-lite}") String model) {
        this.restTemplate = restTemplate;
        for (String clave : new String[]{apiKey, apiKey2}) {
            if (clave != null && !clave.trim().isEmpty() && !apiKeys.contains(clave.trim())) apiKeys.add(clave.trim());
        }
        this.model = model == null || model.trim().isEmpty() ? "gemini-3.5-flash-lite" : model.trim();
    }

    /** Informa sólo si existe una clave; nunca expone ni registra su contenido. */
    public boolean estaConfigurado() {
        return !apiKeys.isEmpty();
    }

    /** Cuántas claves hay configuradas (0, 1 o 2). */
    public int cantidadClaves() {
        return apiKeys.size();
    }

    /** Devuelve el nombre público del modelo para que la interfaz indique qué motor se usó. */
    public String getModelo() {
        return model;
    }

    /**
     * Envía el prompt y solicita una salida JSON para que el servicio de evaluación
     * pueda validar cursos y campos antes de guardarlos.
     */
    public String completarJson(String prompt) {
        return completar(prompt, true, 0);
    }

    /** Igual que {@link #completarJson(String)}, pero con la clave número {@code indiceClave} (0 = primera). */
    public String completarJson(String prompt, int indiceClave) {
        return completar(prompt, true, indiceClave);
    }

    /** Construye y ejecuta la petición HTTP compartida por las dos modalidades. */
    @SuppressWarnings("unchecked")
    private String completar(String prompt, boolean respuestaJson, int indiceClave) {
        return completar(prompt, respuestaJson, indiceClave, false);
    }

    /**
     * Consulta de texto libre con la búsqueda de Google activada: sirve para averiguar qué es un puesto o una
     * organización antes de analizar un CV. No usa el modo JSON, porque no siempre se puede combinar con la búsqueda.
     */
    public String investigar(String consulta, int indiceClave) {
        return completar(consulta, false, indiceClave, true);
    }

    @SuppressWarnings("unchecked")
    private String completar(String prompt, boolean respuestaJson, int indiceClave, boolean conBusqueda) {
        if (!estaConfigurado() || indiceClave < 0 || indiceClave >= apiKeys.size()) {
            throw new ServicioExternoException("GEMINI_API_KEY no está configurada.");
        }
        String apiKey = apiKeys.get(indiceClave);

        Map<String, Object> textoParte = new HashMap<>();
        textoParte.put("text", prompt);
        Map<String, Object> parte = new HashMap<>();
        parte.put("parts", Collections.singletonList(textoParte));
        Map<String, Object> body = new HashMap<>();
        body.put("contents", Collections.singletonList(parte));

        Map<String, Object> generationConfig = new HashMap<>();
        generationConfig.put("maxOutputTokens", 3500);
        if (respuestaJson) generationConfig.put("responseMimeType", "application/json");
        body.put("generationConfig", generationConfig);
        if (conBusqueda) {
            body.put("tools", Collections.singletonList(Collections.singletonMap("google_search", new HashMap<String, Object>())));
        }

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent";
        ResponseEntity<Map> response;
        try {
            response = restTemplate.postForEntity(endpoint,
                    new HttpEntity<>(body, headers(apiKey)), Map.class);
        } catch (HttpStatusCodeException exception) {
            // Se conserva el estado HTTP, nunca el texto de URL que puede contener la clave.
            throw new ServicioExternoException("Gemini respondió con HTTP "
                    + exception.getRawStatusCode() + ".", exception);
        } catch (ResourceAccessException exception) {
            throw new ServicioExternoException("No se pudo conectar con Gemini dentro del tiempo límite.", exception);
        } catch (RuntimeException exception) {
            throw new ServicioExternoException("Falló la comunicación con Gemini.", exception);
        }

        try {
            Map<String, Object> responseBody = response.getBody();
            List<Map<String, Object>> candidates = (List<Map<String, Object>>) responseBody.get("candidates");
            Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
            List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
            String generated = String.valueOf(parts.get(0).get("text")).trim();
            if (generated.isEmpty() || "null".equals(generated)) {
                throw new ServicioExternoException("Gemini devolvió una respuesta vacía.");
            }
            return generated;
        } catch (ServicioExternoException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ServicioExternoException("Gemini respondió sin un bloque de texto utilizable.", exception);
        }
    }

    /**
     * Indica si vale la pena reintentar: caídas de conexión, 429, 5xx, respuestas vacías o JSON mal formado.
     * Una clave inválida o una petición rechazada (400/401/403/404) no mejora reintentando.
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

    /** Define JSON en UTF-8 como formato de intercambio con el endpoint de Gemini. */
    private HttpHeaders headers(String apiKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set("x-goog-api-key", apiKey);
        return headers;
    }
}
