package ar.edu.cent35.oficia.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

/** Comprueba el inicio OAuth sin enviar credenciales ni peticiones a Google. */
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:google_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
    "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "oficia.admin.email=", "oficia.admin.password=", "oficia.gemini.api-key=",
    "GOOGLE_CLIENT_ID=cliente-de-prueba", "GOOGLE_CLIENT_SECRET=secreto-de-prueba"
})
@ActiveProfiles("google")
@AutoConfigureMockMvc
class GoogleConfiguracionIntegrationTest {
    @Autowired private MockMvc mvc;

    @Test
    void perfilGoogleHabilitaBotonYRedirigeConCallbackYState() throws Exception {
        mvc.perform(get("/api/auth/google/estado")).andExpect(status().isOk())
                .andExpect(jsonPath("$.habilitado").value(true));
        String destino = mvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertNotNull(destino);
        assertTrue(destino.startsWith("https://accounts.google.com/"));
        String decoded = java.net.URLDecoder.decode(destino, java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(decoded.contains("redirect_uri=http://localhost/login/oauth2/code/google"));
        assertTrue(decoded.contains("state="));
        assertTrue(decoded.contains("response_type=code"));
        assertFalse(decoded.contains("secreto-de-prueba"));
    }
}
