package ar.edu.cent35.oficia.models;

import ar.edu.cent35.oficia.models.Curso.Modalidad;
import ar.edu.cent35.oficia.models.Usuario.TipoUsuario;
import ar.edu.cent35.oficia.repositories.CategoriaRepository;
import ar.edu.cent35.oficia.repositories.CursoRepository;
import ar.edu.cent35.oficia.repositories.DimensionEstadisticaRepository;
import ar.edu.cent35.oficia.repositories.EstadisticaIpiecRepository;
import ar.edu.cent35.oficia.repositories.IndicadorRepository;
import ar.edu.cent35.oficia.repositories.InstitucionRepository;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import ar.edu.cent35.oficia.repositories.SectorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Comprueba que cada dato viva en la tabla que le corresponde y que las relaciones se resuelvan. */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:oficia_modelo;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "oficia.gemini.api-key=",
        "oficia.admin.email=",
        "oficia.admin.password="
})
class ModeloRelacionalTest {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PersonaRepository personas;
    @Autowired private CursoRepository cursos;
    @Autowired private SectorRepository sectores;
    @Autowired private CategoriaRepository categorias;
    @Autowired private IndicadorRepository indicadores;
    @Autowired private InstitucionRepository instituciones;
    @Autowired private DimensionEstadisticaRepository dimensiones;
    @Autowired private EstadisticaIpiecRepository estadisticas;

    private boolean existeColumna(String tabla, String columna) {
        Integer cantidad = jdbc.queryForObject(
                "select count(*) from information_schema.columns where upper(table_name) = ? and upper(column_name) = ?",
                Integer.class, tabla.toUpperCase(), columna.toUpperCase());
        return cantidad != null && cantidad > 0;
    }

    private boolean existeTabla(String tabla) {
        Integer cantidad = jdbc.queryForObject(
                "select count(*) from information_schema.tables where upper(table_name) = ?",
                Integer.class, tabla.toUpperCase());
        return cantidad != null && cantidad > 0;
    }

    @Test
    void losDatosPersonalesVivenEnPersonaYNoEnUsuario() {
        assertTrue(existeColumna("persona", "nombre"));
        assertTrue(existeColumna("persona", "apellido"));
        assertTrue(existeColumna("persona", "localidad"));
        assertFalse(existeColumna("usuario", "nombre"));
        assertFalse(existeColumna("usuario", "apellido"));
        assertFalse(existeColumna("usuario", "localidad"));
    }

    @Test
    void usuarioGuardaSoloAccesoYRecuperacion() {
        for (String columna : new String[]{"email", "password", "tipo", "activo", "version_sesion",
                "recuperacion_hash", "recuperacion_vence", "google_id"}) {
            assertTrue(existeColumna("usuario", columna), columna);
        }
        assertFalse(existeColumna("persona", "recuperacion_hash"));
    }

    @Test
    void personaGuardaIdentidadYElPerfilVaEnOtraTabla() {
        assertFalse(existeTabla("empresa"));
        assertFalse(existeTabla("fuente_scraping"));
        assertFalse(existeTabla("curso_etiquetas"));
        assertFalse(existeTabla("habilidad"));
        assertFalse(existeTabla("curso_habilidad"));
        assertTrue(existeTabla("institucion"));
        assertTrue(existeColumna("curso", "institucion_id"));
        assertFalse(existeTabla("oferta_laboral")); // las ofertas laborales se quitaron del proyecto
        // El seguimiento de páginas (scraping) se quitó: el curso conserva sólo su enlace (url_fuente).
        for (String columna : new String[]{"estado_scraping", "ultimo_error", "fecha_ultimo_intento", "fecha_ultimo_scraping"}) {
            assertFalse(existeColumna("curso", columna), columna);
        }
        assertTrue(existeColumna("curso", "url_fuente"));
        assertTrue(existeTabla("evaluacion_sectores"));
        assertFalse(existeTabla("evaluacionia"));
        assertFalse(existeTabla("institucion_educativa"));
        assertTrue(existeTabla("perfil_laboral"));
        assertTrue(existeColumna("perfil_laboral", "anios_experiencia"));
        assertTrue(existeColumna("perfil_laboral", "comentario_libre"));
        assertTrue(existeColumna("persona", "perfil_id"));
        assertFalse(existeColumna("persona", "anios_experiencia"));
    }

    @Test
    void laTablaDeRubrosYaNoSeLlamaIndustrial() {
        assertTrue(existeTabla("sector_laboral"));
        assertFalse(existeTabla("sector_industrial"));
    }

    @Test
    void cursoNoRepiteRubroNiTipoComoColumnas() {
        assertFalse(existeColumna("curso", "rubro"));
        assertFalse(existeColumna("curso", "tipo"));
        assertTrue(existeColumna("curso", "sector_id"));
        assertTrue(existeColumna("curso", "categoria_id"));
    }

    @Test
    @Transactional
    void personaGuardaSusDatosYElCorreoSeNormaliza() {
        Persona persona = new Persona("Ana", "Pérez", "  ANA.Modelo@Example.com ", "hash", "Río Grande");
        persona.setRecibirNotificaciones(true);
        personas.saveAndFlush(persona);
        Persona leida = personas.findByEmailIgnoreCase("ana.modelo@example.com").orElseThrow(AssertionError::new);
        assertEquals("Ana", leida.getNombre());
        assertEquals("Pérez", leida.getApellido());
        assertEquals("ana.modelo@example.com", leida.getEmail());
        assertEquals(TipoUsuario.PERSONA, leida.getTipo());
        assertTrue(leida.isRecibirNotificaciones());
    }

    @Test
    @Transactional
    void rubroYTipoDelCursoSeLeenDeSusRelaciones() {
        SectorLaboral sector = sectores.findByNombreIgnoreCase("Rubro de prueba")
                .orElseGet(() -> sectores.save(new SectorLaboral("Rubro de prueba", "Para el test")));
        CategoriaCurso categoria = categorias.findByNombreIgnoreCase("taller de prueba")
                .orElseGet(() -> categorias.save(new CategoriaCurso("taller de prueba", "Para el test")));
        Curso curso = new Curso("Curso del modelo", "Descripción", "1 mes", Modalidad.PRESENCIAL, null);
        curso.setSector(sector);
        curso.setCategoria(categoria);
        cursos.saveAndFlush(curso);
        Curso leido = cursos.findById(curso.getId()).orElseThrow(AssertionError::new);
        assertEquals("Rubro de prueba", leido.getRubro());
        assertEquals("taller de prueba", leido.getTipo());
    }

    @Test
    void cursoNoGuardaColumnasQueNuncaSeUsaron() {
        assertFalse(existeColumna("curso", "turno"));
        assertFalse(existeColumna("curso", "edad_minima"));
        assertFalse(existeColumna("curso", "edad_maxima"));
        assertTrue(existeColumna("curso", "edad_destinatarios"));
    }

    @Test
    void laEstadisticaGuardaSoloLaMedicionYLoDemasVaEnSusTablas() {
        assertTrue(existeTabla("indicador"));
        assertTrue(existeTabla("dimension_estadistica"));
        for (String columna : new String[]{"indicador_id", "dimension_id", "fecha", "valor"}) {
            assertTrue(existeColumna("estadistica_ipiec", columna), columna);
        }
        for (String columna : new String[]{"indicador", "unidad", "fuente", "observacion", "periodo", "sector_id"}) {
            assertFalse(existeColumna("estadistica_ipiec", columna), columna);
        }
        for (String columna : new String[]{"tema", "serie", "unidad", "fuente", "periodicidad"}) {
            assertTrue(existeColumna("indicador", columna), columna);
        }
    }

    @Test
    @Transactional
    void laUnidadYLaFuenteSeLeenDelIndicadorYLasDimensionesNoSeRepiten() {
        assertFalse(indicadores.findAll().isEmpty());
        assertFalse(dimensiones.findAll().isEmpty());
        // La variación anual se mide en porcentaje, no en personas.
        Indicador variacion = indicadores
                .findByTemaAndSerie("Personal en establecimientos industriales", "variacion_anual_pct").orElseThrow(AssertionError::new);
        assertEquals("porcentaje", variacion.getUnidad());
        // Cada rama quedó una sola vez, aunque los archivos la escriban distinto.
        assertTrue(dimensiones.findByNombreIgnoreCase("Pesca y acuicultura").isPresent());
        assertFalse(dimensiones.findByNombreIgnoreCase("Pesca").isPresent());
        assertFalse(dimensiones.findByNombreIgnoreCase("Comercio al por mayor y menor").isPresent());
        assertFalse(dimensiones.findByNombreIgnoreCase("Servicios de salud y sociales").isPresent());
        // La medición lee unidad, fuente y período a través del indicador y la fecha.
        EstadisticaIpiec primera = estadisticas.findAllByOrderByFechaDesc().get(0);
        assertEquals(primera.getIndicador().getUnidad(), primera.getUnidad());
        assertEquals(primera.getIndicador().getFuente(), primera.getFuente());
        assertTrue(primera.getPeriodo().startsWith(String.valueOf(primera.getFecha().getYear())));
    }

    @Test
    void elTelefonoDeContactoVaEnLaInstitucionYNoEnElHorarioDelCurso() {
        assertTrue(existeColumna("institucion", "telefono"));
        Integer conTelefonoEnElHorario = jdbc.queryForObject(
                "select count(*) from curso where lower(horario) like '%(tel%'", Integer.class);
        assertEquals(0, conTelefonoEnElHorario);
        Institucion ccm = instituciones.findByNombreIgnoreCase("CCM Austral").orElseThrow(AssertionError::new);
        assertEquals("436200 interno 2074", ccm.getTelefono());
    }
}
