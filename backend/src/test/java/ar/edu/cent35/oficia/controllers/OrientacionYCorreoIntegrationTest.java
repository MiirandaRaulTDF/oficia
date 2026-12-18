package ar.edu.cent35.oficia.controllers;

import ar.edu.cent35.oficia.models.Curso;
import ar.edu.cent35.oficia.models.SectorLaboral;
import ar.edu.cent35.oficia.repositories.SectorRepository;
import ar.edu.cent35.oficia.models.Curso.Modalidad;
import ar.edu.cent35.oficia.repositories.CursoRepository;
import ar.edu.cent35.oficia.repositories.EvaluacionRepository;
import ar.edu.cent35.oficia.services.EmailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Orientación para cualquier perfil, envío de correo seguro y límites de intentos, con H2 y el catálogo real. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:oficia_orientacion;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "oficia.gemini.api-key=",
        "oficia.admin.email=",
        "oficia.admin.password=",
        "oficia.limite.login-fallidos=3",
        "oficia.limite.correos=3",
        "oficia.limite.evaluaciones=1000"
})
class OrientacionYCorreoIntegrationTest {

    @Autowired private ar.edu.cent35.oficia.services.PersonaService servicioPersonas;

    /** El alta por POST /api/personas está bloqueada (el registro real usa código por correo): las pruebas crean la cuenta con el servicio. */
    private void crearCuenta(String nombre, String apellido, String email, String password) {
        ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaRegistroDTO datos = new ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaRegistroDTO();
        datos.setNombre(nombre);
        datos.setApellido(apellido);
        datos.setEmail(email);
        datos.setPassword(password);
        servicioPersonas.crear(datos);
    }
    @Autowired private MockMvc mvc;
    @Autowired private CursoRepository cursos;
    @Autowired private SectorRepository sectores;
    @Autowired private EvaluacionRepository evaluaciones;
    @MockBean private EmailService correo;
    private final ObjectMapper json = new ObjectMapper();

    /** Cada prueba usa su propia IP para que los contadores del limitador no se mezclen. */
    private static RequestPostProcessor desde(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private JsonNode evaluar(String perfil, MockHttpSession sesion) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/evaluaciones").session(sesion)
                        .contentType(MediaType.APPLICATION_JSON).content(perfil))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(resultado.getResponse().getContentAsString());
    }

    @Test
    void personaSinRubroDefinidoRecibeFormacionDeBaseSinCoincidenciasInventadas() throws Exception {
        JsonNode respuesta = evaluar("{\"sector_previo\":\"Orientación general\",\"interes\":\"indiferente\","
                + "\"rango_edad\":\"26_35_anos\",\"habilidades\":[]}", new MockHttpSession());
        JsonNode cursos = respuesta.get("cursos_relevantes");
        assertTrue(cursos.size() > 0, "Antes no recibía ningún curso");
        for (JsonNode curso : cursos) {
            assertFalse(curso.get("justificacion").asText().contains("rubro previo"),
                    "No hay rubro previo con el que coincidir");
        }
    }

    @Test
    void reintentarUnaRutaDeRespaldoLaReemplazaSinSumarFilas() throws Exception {
        String perfil = "{\"sector_previo\":\"Cocina y gastronomía\",\"interes\":\"servicios\",\"rango_edad\":\"26_35_anos\"";
        MockHttpSession sesion = new MockHttpSession();
        int primera = evaluar(perfil + "}", sesion).get("evaluacion_id").asInt();
        long filas = evaluaciones.count();

        // Sin clave de Gemini el motor es LOCAL: el reintento reutiliza la misma ruta.
        int reintento = evaluar(perfil + ",\"reintento_de\":" + primera + "}", sesion).get("evaluacion_id").asInt();
        assertEquals(primera, reintento);
        assertEquals(filas, evaluaciones.count(), "Reintentar no debe sumar filas");

        // Otra sesión no puede pisar una ruta ajena: se crea una nueva.
        int ajena = evaluar(perfil + ",\"reintento_de\":" + primera + "}", new MockHttpSession()).get("evaluacion_id").asInt();
        assertNotEquals(primera, ajena);
        assertEquals(filas + 1, evaluaciones.count());

        // Una evaluación nueva (sin reintento_de) sí se suma.
        evaluar(perfil + "}", sesion);
        assertEquals(filas + 2, evaluaciones.count());
    }

    @Test
    void edadPublicadaSoloEnElTituloExcluyeElCursoParaOtraFranja() throws Exception {
        // Muy afín al perfil, pero el título dice que es para mayores de 60.
        Curso curso = new Curso("Pastelería y cocina saludable (+60 años)",
                "Cocina, pastelería, panadería y gastronomía para la comunidad.", "3 meses", Modalidad.VIRTUAL, null);
        // El rubro ya no es una columna de texto: se guarda como relación con el sector.
        curso.setSector(sectores.findByNombreIgnoreCase("Gastronomía")
                .orElseGet(() -> sectores.save(new SectorLaboral("Gastronomía", "Prueba"))));
        cursos.save(curso);
        JsonNode respuesta = evaluar("{\"sector_previo\":\"Cocina y gastronomía\",\"interes\":\"servicios\","
                + "\"rango_edad\":\"18_25_anos\",\"habilidades\":[\"Cocina y gastronomía\"]}", new MockHttpSession());
        assertTrue(respuesta.get("cursos_relevantes").size() > 0);
        for (JsonNode recomendado : respuesta.get("cursos_relevantes")) {
            assertFalse(recomendado.get("nombre").asText().contains("+60"), recomendado.get("nombre").asText());
        }
    }

    @Test
    void unaVisitaSoloPuedeEnviarseSuPropiaRutaPorCorreo() throws Exception {
        when(correo.estaConfigurado()).thenReturn(true);
        MockHttpSession propia = new MockHttpSession();
        int id = evaluar("{\"sector_previo\":\"Cocina y gastronomía\",\"interes\":\"servicios\","
                + "\"rango_edad\":\"26_35_anos\"}", propia).get("evaluacion_id").asInt();
        String pedido = "{\"email\":\"visita@example.com\",\"evaluacion_id\":" + id + "}";

        mvc.perform(post("/api/enviar-resultado").with(desde("10.1.0.1")).session(propia)
                .contentType(MediaType.APPLICATION_JSON).content(pedido)).andExpect(status().isOk());
        verify(correo).enviarRuta(eq("visita@example.com"), any());

        // Otra sesión que adivina el ID no puede reenviar esa ruta a su correo.
        mvc.perform(post("/api/enviar-resultado").with(desde("10.1.0.1")).session(new MockHttpSession())
                .contentType(MediaType.APPLICATION_JSON).content(pedido)).andExpect(status().isBadRequest());
        // El HTML libre del navegador ya no se acepta: falta el ID de la ruta.
        mvc.perform(post("/api/enviar-resultado").with(desde("10.1.0.2"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"x@example.com\",\"html\":\"<a href='http://phishing'>clic</a>\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void demasiadosEnviosDesdeLaMismaDireccionDevuelven429() throws Exception {
        String pedido = "{\"email\":\"x@example.com\",\"evaluacion_id\":999999}";
        for (int intento = 0; intento < 3; intento++) {
            mvc.perform(post("/api/enviar-resultado").with(desde("10.2.0.1"))
                    .contentType(MediaType.APPLICATION_JSON).content(pedido)).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/enviar-resultado").with(desde("10.2.0.1"))
                        .contentType(MediaType.APPLICATION_JSON).content(pedido))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void loginFallidoRepetidoSeBloqueaAunqueLuegoLaClaveSeaCorrecta() throws Exception {
        String email = "limite-login@example.com";
        crearCuenta("Ana", "Limite", email, "clave-correcta-2026");
        for (int intento = 0; intento < 3; intento++) {
            mvc.perform(post("/api/auth/login").with(desde("10.3.0.1")).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"clave-equivocada\"}"))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        }
        mvc.perform(post("/api/auth/login").with(desde("10.3.0.1")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"clave-correcta-2026\"}"))
                .andExpect(status().isTooManyRequests());
        // Desde otra dirección la persona sigue pudiendo entrar.
        mvc.perform(post("/api/auth/login").with(desde("10.3.0.2")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"clave-correcta-2026\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void metodoNoAdmitidoResponde405EnLugarDe500() throws Exception {
        mvc.perform(put("/api/health")).andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
    }
}
