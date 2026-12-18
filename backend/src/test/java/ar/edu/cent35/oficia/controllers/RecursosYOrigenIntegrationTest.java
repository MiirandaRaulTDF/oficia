package ar.edu.cent35.oficia.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Los archivos del front (imágenes, tipografías, animación) deben servirse sin sesión: si una carpeta
 * nueva no está en SecurityConfig, el navegador recibe 401 y la página pierde imágenes o fuentes.
 * También comprueba que una petición que cambia datos desde otro sitio se rechaza.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:oficia_recursos;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "oficia.gemini.api-key=",
        "oficia.admin.email=",
        "oficia.admin.password="
})
class RecursosYOrigenIntegrationTest {
    @Autowired private MockMvc mvc;

    @Test
    void imagenesTipografiasYAnimacionSeSirvenSinSesion() throws Exception {
        mvc.perform(get("/index.html")).andExpect(status().isOk());
        mvc.perform(get("/imagenes/acceso-ingreso.jpg")).andExpect(status().isOk());
        mvc.perform(get("/imagenes/acceso-registro.jpg")).andExpect(status().isOk());
        mvc.perform(get("/fonts/schibsted-grotesk-latin-400-normal.woff2")).andExpect(status().isOk());
        mvc.perform(get("/analytics.json")).andExpect(status().isOk());
    }

    @Test
    void unaRutaDeLaApiSigueExigiendoSesion() throws Exception {
        mvc.perform(get("/api/evaluaciones")).andExpect(status().isUnauthorized());
    }

    @Test
    void peticionQueCambiaDatosDesdeOtroSitioSeRechaza() throws Exception {
        String credenciales = "{\"email\":\"nadie@example.com\",\"password\":\"clave-cualquiera-1\"}";
        mvc.perform(post("/api/auth/login").header("Origin", "https://sitio-ajeno.example")
                .contentType(MediaType.APPLICATION_JSON).content(credenciales))
                .andExpect(status().isForbidden());
        // Desde el propio servidor o el frontend local configurado sigue funcionando (aquí: credenciales falsas, 401).
        mvc.perform(post("/api/auth/login").header("Origin", "http://localhost")
                .contentType(MediaType.APPLICATION_JSON).content(credenciales))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").header("Origin", "http://localhost:5500")
                .contentType(MediaType.APPLICATION_JSON).content(credenciales))
                .andExpect(status().isUnauthorized());
    }
}
