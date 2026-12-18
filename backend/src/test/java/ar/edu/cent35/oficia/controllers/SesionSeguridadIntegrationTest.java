package ar.edu.cent35.oficia.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Prueba la API y la sesión con una base H2 aislada; no depende del MySQL de XAMPP. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:oficia_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "oficia.gemini.api-key=",
        "oficia.admin.email=",
        "oficia.admin.password=",
        "oficia.limite.evaluaciones=1000"
})
class SesionSeguridadIntegrationTest {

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
    @Test
    void segundoIngresoReemplazaAlPrimeroYUnIntentoFallidoNoLoExpulsa() throws Exception {
        String email = "sesion-unica@example.com";
        crearCuenta("Ana", "Sesiones", email, "clave-sesiones-2026");
        String credenciales = "{\"email\":\"" + email + "\",\"password\":\"clave-sesiones-2026\"}";
        MockHttpSession primera = (MockHttpSession) mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(credenciales))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"clave-incorrecta\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").session(primera)).andExpect(status().isOk());
        MockHttpSession segunda = (MockHttpSession) mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(credenciales))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        mvc.perform(get("/api/auth/me").session(primera)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").session(segunda)).andExpect(status().isOk());
    }
    @org.springframework.boot.test.mock.mockito.MockBean
    private ar.edu.cent35.oficia.services.EmailService correo;
    @Autowired
    private ar.edu.cent35.oficia.repositories.PersonaRepository personas;
    @Autowired
    private ar.edu.cent35.oficia.repositories.CursoRepository cursos;

    @Test
    void administradorPuedeHacerAbmPeroUnaCuentaSuspendidaPierdeSesion() throws Exception {
        String email = "admin-prueba@example.com";
        crearCuenta("Admin", "Prueba", email, "clave-admin-test-2026");
        ar.edu.cent35.oficia.models.Persona admin = personas.findByEmailIgnoreCase(email).orElseThrow();
        admin.setTipo(ar.edu.cent35.oficia.models.Usuario.TipoUsuario.ADMINISTRADOR);
        personas.save(admin);
        MvcResult ingreso = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"clave-admin-test-2026\"}"))
                .andExpect(status().isOk()).andReturn();
        MockHttpSession sesion = (MockHttpSession) ingreso.getRequest().getSession(false);
        mvc.perform(post("/api/admin/cursos").session(sesion).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"\",\"cantidad_materias\":-1}")).andExpect(status().isBadRequest());
        MvcResult alta = mvc.perform(post("/api/admin/cursos").session(sesion).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Curso de prueba ABM\",\"modalidad\":\"VIRTUAL\",\"cantidad_materias\":3}"))
                .andExpect(status().isCreated()).andReturn();
        int id = new com.fasterxml.jackson.databind.ObjectMapper().readTree(alta.getResponse().getContentAsString()).get("id").asInt();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/admin/cursos/" + id)
                .session(sesion).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Curso actualizado\",\"modalidad\":\"PRESENCIAL\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Curso actualizado"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/admin/cursos/" + id)
                .session(sesion)).andExpect(status().isNoContent());
        org.junit.jupiter.api.Assertions.assertFalse(cursos.findById(id).orElseThrow().isActivo());
        // La propia cuenta no se puede suspender desde el panel: quedaría sin acceso.
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/admin/usuarios/" + admin.getId() + "/estado")
                .session(sesion).contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}"))
                .andExpect(status().isBadRequest());
        org.junit.jupiter.api.Assertions.assertTrue(personas.findById(admin.getId()).orElseThrow().isActivo());
        mvc.perform(get("/api/admin/usuarios").session(sesion)).andExpect(status().isOk());
        admin = personas.findById(admin.getId()).orElseThrow();
        admin.setActivo(false);
        personas.save(admin);
        mvc.perform(get("/api/admin/usuarios").session(sesion)).andExpect(status().isUnauthorized());
    }
    private final MockMvc mvc;

    @Autowired
    SesionSeguridadIntegrationTest(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    void registroLoginSesionYProteccionDeAdministracion() throws Exception {
        mvc.perform(get("/api/personas/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String correo = "prueba.oficia@example.com";
        String alta = String.format(
                "{\"nombre\":\"María\",\"apellido\":\"Prueba\",\"email\":\"%s\","
                        + "\"password\":\"clave-de-prueba-2026\",\"localidad\":\"Río Grande\","
                        + "\"recibir_notificaciones\":true,\"habilidades\":[\"organización\"]}",
                correo);

        // El alta directa está bloqueada: la cuenta sólo se crea con el código enviado por correo.
        mvc.perform(post("/api/personas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alta))
                .andExpect(status().isUnauthorized());
        crearCuenta("María", "Prueba", correo, "clave-de-prueba-2026");

        MvcResult ingreso = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\"clave-de-prueba-2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autenticado").value(true))
                .andReturn();

        MockHttpSession sesion = (MockHttpSession) ingreso.getRequest().getSession(false);
        mvc.perform(get("/api/auth/me").session(sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.email").value(correo))
                .andExpect(jsonPath("$.usuario.password").doesNotExist());

        MvcResult evaluacion = mvc.perform(post("/api/evaluaciones")
                        .session(sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sector_previo\":\"Gastronomía\","
                                + "\"interes\":\"administración\","
                                + "\"rango_edad\":\"18 a 24\","
                                + "\"habilidades\":[\"organización\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modo_analisis").value("LOCAL"))
                .andReturn();

        String respuesta = evaluacion.getResponse().getContentAsString();
        String id = respuesta.replaceAll("(?s).*\\\"evaluacion_id\\\":(\\d+).*", "$1");
        mvc.perform(get("/api/evaluaciones").session(sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(Integer.parseInt(id)));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/evaluaciones/{id}", id).session(sesion))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/evaluaciones").session(sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mvc.perform(get("/api/admin/usuarios").session(sesion))
                .andExpect(status().isForbidden());
    }

    @Test
    void recuperacionCaducaEsDeUnUsoYRevocaLaSesion() throws Exception {
        org.mockito.Mockito.when(correo.estaConfigurado()).thenReturn(true);
        String email = "recuperacion@example.com";
        crearCuenta("Ana", "Prueba", email, "clave-original-2026");
        MvcResult login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"clave-original-2026\"}"))
                .andExpect(status().isOk()).andReturn();
        MockHttpSession anterior = (MockHttpSession) login.getRequest().getSession(false);
        mvc.perform(post("/api/auth/recuperacion").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}")).andExpect(status().isOk());
        org.mockito.ArgumentCaptor<String> enlace = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(correo, org.mockito.Mockito.timeout(3000)).enviarRecuperacion(org.mockito.ArgumentMatchers.eq(email), enlace.capture());
        String token = enlace.getValue().split("#recuperar=")[1];
        ar.edu.cent35.oficia.models.Persona persona = personas.findByEmailIgnoreCase(email).orElseThrow();
        org.junit.jupiter.api.Assertions.assertNotEquals(token, persona.getRecuperacionHash());
        // Un enlace vencido no sirve aunque el token sea correcto.
        persona.prepararRecuperacion(persona.getRecuperacionHash(), java.time.LocalDateTime.now().minusHours(1));
        personas.save(persona);
        String cambio = "{\"token\":\"" + token + "\",\"nueva\":\"clave-reemplazada-2026\"}";
        mvc.perform(post("/api/auth/recuperacion/confirmar").contentType(MediaType.APPLICATION_JSON)
                .content(cambio)).andExpect(status().isBadRequest());
        persona.prepararRecuperacion(persona.getRecuperacionHash(), java.time.LocalDateTime.now());
        personas.save(persona);
        mvc.perform(post("/api/auth/recuperacion/confirmar").contentType(MediaType.APPLICATION_JSON)
                .content(cambio)).andExpect(status().isOk());
        mvc.perform(post("/api/auth/recuperacion/confirmar").contentType(MediaType.APPLICATION_JSON)
                .content(cambio)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/auth/me").session(anterior)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"clave-original-2026\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"clave-reemplazada-2026\"}"))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertTrue(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
                .matches("clave-reemplazada-2026", personas.findByEmailIgnoreCase(email).orElseThrow().getPassword()));
    }
}
