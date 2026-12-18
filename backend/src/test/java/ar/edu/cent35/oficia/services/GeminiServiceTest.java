package ar.edu.cent35.oficia.services;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Las claves de Gemini: se leen del entorno, no se repiten y cada una se envía en su propia petición. */
class GeminiServiceTest {

    private static Map<String, Object> respuestaConTexto(String texto) {
        Map<String, Object> parte = new HashMap<>();
        parte.put("text", texto);
        Map<String, Object> contenido = new HashMap<>();
        contenido.put("parts", Collections.singletonList(parte));
        Map<String, Object> candidato = new HashMap<>();
        candidato.put("content", contenido);
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("candidates", Collections.singletonList(candidato));
        return cuerpo;
    }

    @Test
    void cuentaLasClavesConfiguradasSinRepetirNiContarVacias() {
        RestTemplate rest = mock(RestTemplate.class);
        assertEquals(0, new GeminiService(rest, "", "", "m").cantidadClaves());
        assertFalse(new GeminiService(rest, " ", null, "m").estaConfigurado());
        assertEquals(1, new GeminiService(rest, "A", "", "m").cantidadClaves());
        assertEquals(1, new GeminiService(rest, "A", "A", "m").cantidadClaves());
        assertEquals(2, new GeminiService(rest, "A", "B", "m").cantidadClaves());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void laSegundaClaveSeEnviaEnSuPropiaPeticion() {
        RestTemplate rest = mock(RestTemplate.class);
        when(rest.postForEntity(anyString(), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok(respuestaConTexto("{}")));
        GeminiService gemini = new GeminiService(rest, "CLAVE-1", "CLAVE-2", "m");

        assertEquals("{}", gemini.completarJson("hola", 1));

        ArgumentCaptor<HttpEntity> peticion = ArgumentCaptor.forClass(HttpEntity.class);
        verify(rest).postForEntity(anyString(), peticion.capture(), any(Class.class));
        assertEquals("CLAVE-2", peticion.getValue().getHeaders().getFirst("x-goog-api-key"));
    }

    @Test
    void unaClaveInexistenteSeRechaza() {
        GeminiService gemini = new GeminiService(mock(RestTemplate.class), "A", "", "m");
        assertTrue(assertThrows(RuntimeException.class, () -> gemini.completarJson("hola", 1)).getMessage().contains("GEMINI_API_KEY"));
    }
}
