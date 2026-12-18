package ar.edu.cent35.oficia.configurations;

import ar.edu.cent35.oficia.models.*;
import ar.edu.cent35.oficia.models.Curso.Modalidad;
import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.models.Usuario.TipoUsuario;
import ar.edu.cent35.oficia.repositories.*;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestTemplate;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.Locale;

/** Beans de arranque: cliente HTTP con timeouts, administrador inicial y carga idempotente del catálogo. */
@Configuration
public class AppConfig {

    /**
     * Limita espera de conexión y lectura: un servicio externo caído no deja
     * indefinidamente colgada la evaluación ni su indicador de progreso.
     */
    @Bean
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(8_000);
        requestFactory.setReadTimeout(25_000);
        return new RestTemplate(requestFactory);
    }

    @Bean
    public CommandLineRunner crearAdministrador(
            PersonaRepository personas, PasswordEncoder encoder,
            @Value("${oficia.admin.email:}") String email,
            @Value("${oficia.admin.password:}") String password) {
        return args -> {
            if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) return;
            if (password.length() < 12 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException("La clave inicial de administración debe tener 12 a 72 caracteres.");
            }
            String normalizado = email.trim().toLowerCase(Locale.ROOT);
            Persona admin = personas.findByEmailIgnoreCase(normalizado).orElse(null);
            if (admin == null) {
                admin = new Persona("Administración", "OficIA", normalizado,
                        encoder.encode(password), "Río Grande");
                admin.setTipo(TipoUsuario.ADMINISTRADOR);
                personas.save(admin);
            } else if (admin.getTipo() != TipoUsuario.ADMINISTRADOR) {
                throw new IllegalStateException("El correo configurado para administración ya pertenece a una cuenta común.");
            }
        };
    }


    /**
     * Textos de la página del Polo Creativo que una carga anterior guardó como si fueran
     * cursos (secciones de un formulario de inscripción). Ya no están en cursos.json; en
     * bases cargadas antes se desactivan con baja lógica para no romper historiales.
     */
    private static final List<String> ENTRADAS_QUE_NO_SON_CURSOS = Arrays.asList(
            "Información de Salud y Observaciones", "Políticas de Uso de Datos y Autorizaciones",
            "Datos de la empresa", "Políticas y Confirmaciones", "Términos y Condiciones", "Punto Empresarial");

    /** Columnas que describen la fila (período o dimensión) y no son un valor numérico. */
    private static final List<String> COLUMNAS_DESCRIPTIVAS = Arrays.asList(
            "anio", "mes", "trimestre", "sector", "rama_actividad", "nivel_instruccion");

    /** Bean de inicio: inicializa catálogos y contexto estadístico de forma idempotente. */
    @Bean
    CommandLineRunner cargarDatosIniciales(CursoRepository cursos,
                                          CategoriaRepository categorias,
                                          SectorRepository sectores,
                                          InstitucionRepository instituciones,
                                          EstadisticaIpiecRepository estadisticas,
                                          IndicadorRepository indicadores,
                                          DimensionEstadisticaRepository dimensiones,
                                          ObjectMapper mapper,
                                          ResourceLoader recursos,
                                          JdbcTemplate jdbc) {
        return args -> {
            migrarColumnasHeredadas(jdbc);
            SectorLaboral sectorGeneral = sectores.findByNombreIgnoreCase("Formación transversal")
                    .orElseGet(() -> sectores.save(new SectorLaboral("Formación transversal",
                            "Competencias aplicables a distintos sectores")));
            unificarCategorias(categorias, cursos);
            CategoriaCurso categoriaGeneral = categorias.findByNombreIgnoreCase("formacion_profesional")
                    .orElseGet(() -> categorias.save(new CategoriaCurso("formacion_profesional",
                            "Formación profesional: cursos, talleres y carreras sin un tipo más específico")));
            if (cursos.count() == 0) {
                importarCursos(cursos, categorias, sectores, instituciones,
                        categoriaGeneral, sectorGeneral, mapper, recursos);
            }
            desactivarEntradasQueNoSonCursos(cursos);
            separarTelefonosDeContacto(cursos, instituciones);
            // Relee el CSV de forma idempotente: los nuevos trimestres se incorporan
            // incluso si la base ya contenía indicadores de una ejecución anterior.
            importarEstadisticas(estadisticas, indicadores, dimensiones, recursos);
        };
    }

    /**
     * Mueve a la institución el teléfono que algunos cursos traían escrito dentro del horario
     * ("Ciclo 2026 — consultar (Tel: 436200 interno 2074)"): el teléfono es de la institución y no de cada curso.
     * Es idempotente: si el horario ya está limpio, no hace nada.
     */
    private void separarTelefonosDeContacto(CursoRepository cursos, InstitucionRepository instituciones) {
        for (Curso curso : cursos.findAll()) {
            String telefono = Institucion.extraerTelefono(curso.getHorario());
            Institucion institucion = curso.getInstitucion();
            if (telefono == null || institucion == null) continue;
            if (institucion.getTelefono() == null) {
                institucion.setTelefono(telefono);
                instituciones.save(institucion);
            } else if (!institucion.getTelefono().equals(telefono)) {
                continue; // La institución ya tiene otro teléfono: se deja el horario como está para no perder el dato.
            }
            curso.setHorario(Institucion.sinTelefono(curso.getHorario()));
            cursos.save(curso);
        }
    }

    /**
     * Une las categorías que significan lo mismo pero están escritas distinto
     * (por ejemplo "Formación profesional" y "formacion_profesional"). Conserva una por concepto,
     * le pasa los cursos de las repetidas, borra las repetidas y deja el nombre en su forma canónica.
     * Es idempotente: si no hay repetidas, no cambia nada.
     */
    private void unificarCategorias(CategoriaRepository categorias, CursoRepository cursos) {
        Map<String, List<CategoriaCurso>> porNombre = new LinkedHashMap<>();
        List<CategoriaCurso> todas = new ArrayList<>(categorias.findAll());
        todas.sort(Comparator.comparing(CategoriaCurso::getId));
        for (CategoriaCurso categoria : todas) {
            String clave = CategoriaCurso.nombreCanonico(categoria.getNombre());
            if (clave != null) porNombre.computeIfAbsent(clave, k -> new ArrayList<>()).add(categoria);
        }
        for (Map.Entry<String, List<CategoriaCurso>> grupo : porNombre.entrySet()) {
            String clave = grupo.getKey();
            List<CategoriaCurso> iguales = grupo.getValue();
            // Se conserva la que ya tiene el nombre canónico; si ninguna, la más antigua.
            CategoriaCurso principal = iguales.stream()
                    .filter(c -> clave.equals(c.getNombre())).findFirst().orElse(iguales.get(0));
            for (CategoriaCurso repetida : iguales) {
                if (repetida == principal) continue;
                List<Curso> afectados = cursos.findByCategoria(repetida);
                afectados.forEach(c -> c.setCategoria(principal));
                cursos.saveAll(afectados);
                categorias.delete(repetida);
            }
            if (!clave.equals(principal.getNombre())) {
                principal.setNombre(clave);
                categorias.save(principal);
            }
        }
    }

    /**
     * Pasa a las tablas nuevas los datos que una base anterior guardaba como texto
     * (curso.institucion_nombre, evaluacionia.sectores_recomendados).
     * Es idempotente y no borra nada: si la columna vieja no existe (base nueva) no hace nada.
     */
    private void migrarColumnasHeredadas(JdbcTemplate jdbc) {
        // Una tabla `institucion` de una versión anterior puede tener columnas obligatorias
        // que el modelo actual no usa (por ejemplo razon_social): se vuelven opcionales, sin borrar datos.
        aflojarColumnasHeredadas(jdbc, "institucion");
        copiarNombreARelacion(jdbc, "curso", "institucion_nombre", "institucion", "institucion_id");
        if (!existeColumna(jdbc, "evaluacionia", "sectores_recomendados")) return;
        try {
            jdbc.update("INSERT INTO evaluacionia_sectores (evaluacionia_id, orden, sectores) "
                    + "SELECT e.id, 0, TRIM(SUBSTRING_INDEX(e.sectores_recomendados, ',', 1)) FROM evaluacionia e "
                    + "WHERE e.sectores_recomendados IS NOT NULL AND TRIM(e.sectores_recomendados) <> '' "
                    + "AND NOT EXISTS (SELECT 1 FROM evaluacionia_sectores s WHERE s.evaluacionia_id = e.id AND s.orden = 0)");
            jdbc.update("INSERT INTO evaluacionia_sectores (evaluacionia_id, orden, sectores) "
                    + "SELECT e.id, 1, TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(e.sectores_recomendados, ',', 2), ',', -1)) "
                    + "FROM evaluacionia e WHERE e.sectores_recomendados LIKE '%,%' "
                    + "AND NOT EXISTS (SELECT 1 FROM evaluacionia_sectores s WHERE s.evaluacionia_id = e.id AND s.orden = 1)");
        } catch (RuntimeException e) {
            System.err.println("[OficIA] No se pudieron migrar los sectores guardados: " + e.getMessage());
        }
    }

    private void copiarNombreARelacion(JdbcTemplate jdbc, String tabla, String columnaVieja,
                                       String tablaRelacion, String columnaId) {
        if (!existeColumna(jdbc, tabla, columnaVieja) || !existeColumna(jdbc, tabla, columnaId)) return;
        try {
            jdbc.update("INSERT INTO " + tablaRelacion + " (nombre) SELECT DISTINCT TRIM(t." + columnaVieja + ") FROM " + tabla
                    + " t LEFT JOIN " + tablaRelacion + " r ON LOWER(r.nombre) = LOWER(TRIM(t." + columnaVieja + ")) "
                    + "WHERE t." + columnaVieja + " IS NOT NULL AND TRIM(t." + columnaVieja + ") <> '' AND r.id IS NULL");
            jdbc.update("UPDATE " + tabla + " t JOIN " + tablaRelacion + " r ON LOWER(r.nombre) = LOWER(TRIM(t." + columnaVieja
                    + ")) SET t." + columnaId + " = r.id WHERE t." + columnaId + " IS NULL AND t." + columnaVieja + " IS NOT NULL");
        } catch (RuntimeException e) {
            System.err.println("[OficIA] No se pudo migrar " + tabla + "." + columnaVieja + ": " + e.getMessage());
        }
    }

    /** Hace opcionales las columnas de texto obligatorias que ya no pertenecen al modelo y deja el id con AUTO_INCREMENT. */
    private void aflojarColumnasHeredadas(JdbcTemplate jdbc, String tabla) {
        try {
            List<String[]> obligatorias = jdbc.execute((java.sql.Connection c) -> {
                List<String[]> filas = new ArrayList<>();
                try (java.sql.ResultSet rs = c.getMetaData().getColumns(c.getCatalog(), null, tabla, null)) {
                    while (rs.next()) {
                        String nombre = rs.getString("COLUMN_NAME");
                        if ("id".equalsIgnoreCase(nombre) && !"YES".equals(rs.getString("IS_AUTOINCREMENT"))) {
                            // La tabla vieja tiene id sin AUTO_INCREMENT: se marca con tipo "ID" para corregirla.
                            filas.add(new String[]{nombre, "ID", rs.getString("TYPE_NAME")});
                            continue;
                        }
                        boolean obligatoria = rs.getInt("NULLABLE") == java.sql.DatabaseMetaData.columnNoNulls
                                && rs.getString("COLUMN_DEF") == null
                                && !"YES".equals(rs.getString("IS_AUTOINCREMENT"));
                        if (obligatoria && !"id".equalsIgnoreCase(nombre) && !"nombre".equalsIgnoreCase(nombre)) {
                            filas.add(new String[]{nombre, rs.getString("TYPE_NAME"), String.valueOf(rs.getInt("COLUMN_SIZE"))});
                        }
                    }
                }
                return filas;
            });
            if (obligatorias == null) return;
            for (String[] columna : obligatorias) {
                if ("ID".equals(columna[1])) {
                    jdbc.execute("ALTER TABLE " + tabla + " MODIFY COLUMN id " + columna[2] + " NOT NULL AUTO_INCREMENT");
                    continue;
                }
                if (!columna[1].toUpperCase(Locale.ROOT).contains("CHAR")) {
                    System.err.println("[OficIA] La columna " + tabla + "." + columna[0] + " (" + columna[1]
                            + ") es obligatoria y no se usa: revisala a mano.");
                    continue;
                }
                jdbc.execute("ALTER TABLE " + tabla + " MODIFY COLUMN " + columna[0] + " VARCHAR(" + columna[2] + ") NULL");
            }
        } catch (RuntimeException e) {
            System.err.println("[OficIA] No se pudo revisar la tabla " + tabla + ": " + e.getMessage());
        }
    }

    private boolean existeColumna(JdbcTemplate jdbc, String tabla, String columna) {
        try {
            return Boolean.TRUE.equals(jdbc.execute((java.sql.Connection c) -> {
                try (java.sql.ResultSet rs = c.getMetaData().getColumns(c.getCatalog(), null, tabla, columna)) {
                    return rs.next();
                }
            }));
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Baja lógica, no borrado: si alguna ruta guardada las referencia, el historial sigue intacto. */
    private void desactivarEntradasQueNoSonCursos(CursoRepository cursos) {
        for (Curso curso : cursos.findByNombreIn(ENTRADAS_QUE_NO_SON_CURSOS)) {
            if (curso.isActivo()) {
                curso.setActivo(false);
                cursos.save(curso);
            }
        }
    }

    /** Lee `data/cursos.json`, el catálogo original, y lo transforma en entidades relacionales. */
    private void importarCursos(CursoRepository repository, CategoriaRepository categorias, SectorRepository sectores,
                                InstitucionRepository instituciones,
                                CategoriaCurso categoria, SectorLaboral sector,
                                ObjectMapper mapper, ResourceLoader loader) throws IOException {
        Resource archivo = loader.getResource("classpath:data/cursos.json");
        if (!archivo.exists()) return;
        List<Map<String, Object>> filas = mapper.readValue(archivo.getInputStream(),
                new TypeReference<List<Map<String, Object>>>() { });
        List<Curso> guardados = new ArrayList<>();
        for (Map<String, Object> fila : filas) {
            String nombre = texto(fila.get("nombre"));
            if (nombre.isBlank()) continue;
            Curso curso = new Curso(nombre, texto(fila.get("descripcion")), texto(fila.get("duracion")),
                    modalidad(texto(fila.get("modalidad"))), texto(fila.get("url_fuente")));
            curso.setInstitucion(instituciones.obtenerOCrear(texto(fila.get("institucion"))));
            curso.setRubro(texto(fila.get("rubro")));
            curso.setTipo(texto(fila.get("tipo")));
            curso.setHorario(texto(fila.get("horario")));
            curso.setEdadDestinatarios(texto(fila.get("edad")));
            curso.setEstadoInscripcion(texto(fila.get("estado")));
            curso.setCupo(texto(fila.get("cupo")));

            String tipoCanonico = CategoriaCurso.nombreCanonico(curso.getTipo());
            String nombreCategoria = tipoCanonico == null ? categoria.getNombre() : tipoCanonico;
            curso.setCategoria(categorias.findByNombreIgnoreCase(nombreCategoria)
                    .orElseGet(() -> categorias.save(new CategoriaCurso(nombreCategoria, "Cursos de tipo " + nombreCategoria))));

            String nombreSector = curso.getRubro() == null || curso.getRubro().isBlank()
                    ? sector.getNombre() : curso.getRubro();
            curso.setSector(sectores.obtenerOCrear(nombreSector, "Sector/categoría de la oferta formativa"));

            guardados.add(curso);
        }
        repository.saveAll(guardados);
    }

    /** Importa las cinco series IPIEC/laborales presentes en la carpeta data de la app Python. */
    private void importarEstadisticas(EstadisticaIpiecRepository repository, IndicadorRepository indicadores,
                                      DimensionEstadisticaRepository dimensiones, ResourceLoader loader) throws IOException {
        importarArchivo(repository, indicadores, dimensiones, loader, "personal_industria.csv",
                "Personal en establecimientos industriales", "personas", "Estadísticas provinciales de industria");
        importarArchivo(repository, indicadores, dimensiones, loader, "tasas_mercado_trabajo.csv",
                "Tasa del mercado de trabajo", "porcentaje", "IPIEC, EPH - Aglomerado Ushuaia-Río Grande");
        importarArchivo(repository, indicadores, dimensiones, loader, "asalariados_privados_rama.csv",
                "Asalariados registrados por rama", "personas", "Estadísticas provinciales de empleo");
        importarArchivo(repository, indicadores, dimensiones, loader, "desocupados_nivel_instruccion.csv",
                "Desocupados por nivel de instrucción", "porcentaje", "Estadísticas laborales provinciales");
        importarArchivo(repository, indicadores, dimensiones, loader, "ipiec_18_1_01_empresas_por_sector.csv",
                "Empresas por sector productivo", "empresas", "IPIEC, indicador 18.1.01");
    }

    /**
     * Interpreta cada fila CSV. Por cada columna numérica busca (o crea) su indicador, con la unidad, la fuente y la
     * periodicidad guardadas una sola vez, y registra la medición con su fecha y su dimensión.
     */
    private void importarArchivo(EstadisticaIpiecRepository repository, IndicadorRepository indicadores,
                                 DimensionEstadisticaRepository dimensiones, ResourceLoader loader, String nombreArchivo,
                                 String tema, String unidad, String fuente) throws IOException {
        Resource recurso = loader.getResource("classpath:data/" + nombreArchivo);
        if (!recurso.exists()) return;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(recurso.getInputStream(), StandardCharsets.UTF_8))) {
            String encabezado = reader.readLine();
            if (encabezado == null) return;
            List<String> columnas = parsearCsv(encabezado.replace("﻿", ""));
            Indicador.Periodicidad periodicidad = columnas.contains("mes") ? Indicador.Periodicidad.MENSUAL
                    : columnas.contains("trimestre") ? Indicador.Periodicidad.TRIMESTRAL : Indicador.Periodicidad.ANUAL;
            Map<String, Indicador> indicadoresDelArchivo = new HashMap<>();
            String linea;
            while ((linea = reader.readLine()) != null) {
                List<String> valores = parsearCsv(linea);
                Map<String, String> fila = new HashMap<>();
                for (int i = 0; i < Math.min(columnas.size(), valores.size()); i++) {
                    fila.put(columnas.get(i), valores.get(i));
                }
                String nombreDimension = DimensionEstadistica.normalizar(
                        fila.getOrDefault("sector", fila.getOrDefault("rama_actividad", fila.get("nivel_instruccion"))));
                DimensionEstadistica dimension = null;
                if (nombreDimension != null) {
                    dimension = dimensiones.findByNombreIgnoreCase(nombreDimension)
                            .orElseGet(() -> dimensiones.save(new DimensionEstadistica(nombreDimension)));
                }
                LocalDate fecha = fecha(fila);
                for (Map.Entry<String, String> celda : fila.entrySet()) {
                    if (COLUMNAS_DESCRIPTIVAS.contains(celda.getKey())) continue;
                    Double valor = numero(celda.getValue());
                    if (valor == null) continue;
                    String serie = celda.getKey();
                    Indicador indicador = indicadoresDelArchivo.get(serie);
                    if (indicador == null) {
                        indicador = indicadores.findByTemaAndSerie(tema, serie).orElseGet(() -> new Indicador(tema, serie));
                        // Las tasas y las variaciones porcentuales ("_pct") se miden en porcentaje.
                        indicador.setUnidad(serie.contains("tasa") || serie.contains("porcentaje") || serie.endsWith("_pct")
                                ? "porcentaje" : unidad);
                        indicador.setFuente(fuente);
                        indicador.setPeriodicidad(periodicidad);
                        indicador = indicadores.save(indicador);
                        indicadoresDelArchivo.put(serie, indicador);
                    }
                    // Buscar antes de guardar hace que reiniciar la app no duplique mediciones.
                    EstadisticaIpiec estadistica = repository
                            .findFirstByIndicadorAndFechaAndDimension(indicador, fecha, dimension)
                            .orElseGet(EstadisticaIpiec::new);
                    estadistica.setIndicador(indicador);
                    estadistica.setDimension(dimension);
                    estadistica.setFecha(fecha);
                    estadistica.setValor(valor);
                    repository.save(estadistica);
                }
            }
        }
    }

    /** Tokenizador CSV mínimo que respeta comas encerradas entre comillas. */
    private List<String> parsearCsv(String linea) {
        List<String> celdas = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean comillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char ch = linea.charAt(i);
            if (ch == '"') {
                if (comillas && i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                    actual.append('"');
                    i++;
                } else {
                    comillas = !comillas;
                }
            } else if (ch == ',' && !comillas) {
                celdas.add(actual.toString().trim());
                actual.setLength(0);
            } else {
                actual.append(ch);
            }
        }
        celdas.add(actual.toString().trim());
        return celdas;
    }

    private LocalDate fecha(Map<String, String> fila) {
        int anio = entero(fila.get("anio"));
        if (anio < 1900 || anio > 2200) return null;
        int mes;
        if (fila.containsKey("mes")) {
            mes = Math.max(1, Math.min(12, entero(fila.get("mes"))));
        } else if (fila.containsKey("trimestre")) {
            mes = (Math.max(1, Math.min(4, entero(fila.get("trimestre")))) - 1) * 3 + 1;
        } else {
            mes = 1;
        }
        return LocalDate.of(anio, mes, 1);
    }

    private Integer entero(String valor) {
        try {
            return Integer.valueOf(valor);
        } catch (Exception ex) {
            return 0;
        }
    }

    private Double numero(String valor) {
        try {
            return valor == null || valor.isBlank() ? null : Double.valueOf(valor.replace(',', '.'));
        } catch (Exception ex) {
            return null;
        }
    }

    private String texto(Object valor) {
        return valor == null ? "" : String.valueOf(valor).trim();
    }

    private Modalidad modalidad(String valor) {
        String v = valor.toLowerCase(Locale.ROOT);
        if (v.contains("virtual")) return Modalidad.VIRTUAL;
        if (v.contains("hibrid")) return Modalidad.HIBRIDA;
        if (v.contains("presencial")) return Modalidad.PRESENCIAL;
        return Modalidad.A_DEFINIR;
    }
}
