package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.CatalogoDTO.CursoDTO;
import ar.edu.cent35.oficia.dtos.EvaluacionesDTO.EvaluacionHistorialDTO;
import ar.edu.cent35.oficia.dtos.EvaluacionesDTO.EvaluacionRespuestaDTO;
import ar.edu.cent35.oficia.dtos.EvaluacionesDTO.PerfilEvaluacionDTO;
import ar.edu.cent35.oficia.models.Curso;
import ar.edu.cent35.oficia.models.Evaluacion;
import ar.edu.cent35.oficia.models.Evaluacion.Motor;
import ar.edu.cent35.oficia.models.Curso.Modalidad;
import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.models.ResultadoRuta;
import ar.edu.cent35.oficia.repositories.CursoRepository;
import ar.edu.cent35.oficia.repositories.EvaluacionRepository;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Núcleo de orientación laboral. Combina reglas explicables con Gemini: Java elige
 * cursos existentes del catálogo y la IA redacta la explicación usando esos cursos
 * y las estadísticas disponibles. El servicio guarda consulta, cabecera y detalles.
 */
@Service
public class EvaluacionService {

    private static final Logger LOG = LoggerFactory.getLogger(EvaluacionService.class);
    /** Texto para la persona; el detalle técnico queda en el log del servidor. */
    private static final String AVISO_SIN_IA = "El análisis con IA no está disponible en este momento: "
            + "la ruta se armó con las reglas locales de OficIA.";
    private static final int MAXIMO_CURSOS_RECOMENDADOS = 4;
    private static final int MAXIMO_CANDIDATOS_PARA_GEMINI = 35;
    /** Groq gratuito limita los tokens por minuto: se le manda un shortlist más corto que a Gemini. */
    private static final int MAXIMO_CANDIDATOS_PARA_GROQ = 8;
    private static final double PUNTAJE_MAXIMO = 100.0;
    /** Tiempo total durante el cual se sigue intentando conectar con Gemini antes de usar el respaldo local. */
    private static final long LIMITE_REINTENTOS_GEMINI_MS = 15_000L;
    /** Palabras de cursos de base que sirven para empezar cuando todavía no hay un rubro elegido. */
    private static final List<String> TERMINOS_TRANSVERSALES = Arrays.asList(
            "computacion", "informatica", "alfabetizacion digital", "herramientas digitales", "office",
            "empleabilidad", "estudiar y trabajar", "atencion al publico", "examen de conducir");
    /**
     * Palabras clave de cada habilidad del formulario. Antes se buscaba cualquier palabra
     * de la habilidad: "Tecnología básica" sumaba puntos en todos los cursos de rubro Tecnología.
     */
    private static final Map<String, List<String>> TERMINOS_HABILIDAD = new java.util.HashMap<>();
    static {
        TERMINOS_HABILIDAD.put("tecnologia basica y celular", Arrays.asList("computacion", "informatica", "alfabetizacion digital", "celular", "herramientas digitales"));
        TERMINOS_HABILIDAD.put("office planillas y correo", Arrays.asList("office", "excel", "planilla", "informatica", "computacion", "administrativ"));
        TERMINOS_HABILIDAD.put("atencion al publico y ventas", Arrays.asList("atencion al publico", "ventas", "vendedor", "comercio", "cliente"));
        TERMINOS_HABILIDAD.put("administracion y caja", Arrays.asList("administracion", "administrativ", "contable", "contabilidad", "caja", "liquidacion"));
        TERMINOS_HABILIDAD.put("cocina y gastronomia", Arrays.asList("cocina", "gastronom", "pasteler", "panader", "alimentos"));
        TERMINOS_HABILIDAD.put("textil costura o molderia", Arrays.asList("textil", "costura", "molderia", "confeccion", "indumentaria"));
        TERMINOS_HABILIDAD.put("barberia estetica o belleza", Arrays.asList("barberia", "estetica", "belleza", "peluquer", "maquillaje", "unas"));
        TERMINOS_HABILIDAD.put("electricidad gas o plomeria", Arrays.asList("electricidad", "electricista", "gasista", "plomer", "sanitari", "instalaciones"));
        TERMINOS_HABILIDAD.put("mantenimiento reparacion o herramientas", Arrays.asList("mantenimiento", "reparacion", "herramientas", "soldadura", "mecanica"));
        TERMINOS_HABILIDAD.put("conduccion logistica o reparto", Arrays.asList("conducir", "conduccion", "logistica", "transporte", "deposito", "reparto"));
        TERMINOS_HABILIDAD.put("limpieza orden y cuidado", Arrays.asList("limpieza", "mucama", "hoteleria", "cuidado"));
        TERMINOS_HABILIDAD.put("manualidades arte o artesania", Arrays.asList("arte", "artesan", "manualidades", "ceramica", "pintura", "tejido"));
        TERMINOS_HABILIDAD.put("comunicacion redes o diseno", Arrays.asList("comunicacion", "redes sociales", "diseno", "marketing", "fotografia", "video"));
        TERMINOS_HABILIDAD.put("cuidado de personas o salud", Arrays.asList("salud", "cuidado", "primeros auxilios", "enfermer", "geriatr", "acompanante"));
        TERMINOS_HABILIDAD.put("idiomas", Arrays.asList("ingles", "idioma", "portugues", "frances", "italiano"));
    }

    /** Palabras frecuentes en el comentario libre que no dicen nada sobre un curso. */
    private static final Set<String> PALABRAS_COMUNES = new java.util.HashSet<>(Arrays.asList(
            "quiero", "quisiera", "tengo", "trabajar", "trabajo", "aprender", "estudiar", "curso", "cursos",
            "porque", "donde", "sobre", "tiempo", "puedo", "podria", "gustaria", "necesito", "busco", "algun",
            "alguna", "mucho", "poder", "hacer", "completo", "incompleto", "secundario", "terciario", "universitario",
            "horas", "media", "flexible"));

    /** Palabras demasiado comunes para usarlas como coincidencia de rubro. */
    private static final List<String> PALABRAS_VACIAS = Arrays.asList(
            "del", "las", "los", "para", "con", "por", "una", "uno", "que", "otro", "otra", "otros",
            "general", "publica", "privada");

    private final CursoRepository cursoRepository;
    private final PersonaRepository personaRepository;
    private final EvaluacionRepository evaluacionRepository;
    private final CatalogoService catalogo;
    private final GeminiService geminiService;
    private final GroqService groqService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transaccionLectura;
    private final TransactionTemplate transaccionEscritura;

    /**
     * Constructor injection. Los campos final dejan explícito qué necesita el motor
     * para comparar perfiles, generar planes y guardar sus rutas.
     */
    public EvaluacionService(CursoRepository cursoRepository,
                             PersonaRepository personaRepository,
                             EvaluacionRepository evaluacionRepository,
                             CatalogoService catalogo,
                             GeminiService geminiService,
                             GroqService groqService,
                             ObjectMapper objectMapper,
                             PlatformTransactionManager transacciones) {
        this.cursoRepository = cursoRepository;
        this.personaRepository = personaRepository;
        this.evaluacionRepository = evaluacionRepository;
        this.catalogo = catalogo;
        this.geminiService = geminiService;
        this.groqService = groqService;
        this.objectMapper = objectMapper;
        this.transaccionLectura = new TransactionTemplate(transacciones);
        this.transaccionLectura.setReadOnly(true);
        this.transaccionEscritura = new TransactionTemplate(transacciones);
    }

    /**
     * Arma la ruta en tres pasos. La lectura del catálogo y el guardado usan
     * transacciones cortas; la llamada a Gemini (puede tardar hasta 30 s) queda
     * afuera para no retener una conexión de la base mientras se espera la respuesta.
     * Si falla el guardado, la transacción de escritura no deja cabecera sin detalles.
     */
    public EvaluacionRespuestaDTO evaluar(PerfilEvaluacionDTO perfil, String correoAutenticado) {
        return evaluar(perfil, correoAutenticado, null);
    }

    /**
     * Igual que {@link #evaluar(PerfilEvaluacionDTO, String)}. Si {@code reemplazarId} es la ruta de
     * respaldo (motor LOCAL) de esta misma persona, el resultado nuevo la reemplaza en lugar de sumar
     * otra fila: reintentar mientras Gemini falla no llena el historial ni la base de datos.
     */
    public EvaluacionRespuestaDTO evaluar(PerfilEvaluacionDTO perfil, String correoAutenticado, Integer reemplazarId) {
        validarPerfil(perfil);
        Preparacion preparacion = transaccionLectura.execute(estado -> {
            List<CursoPuntuado> candidatos = puntuarYSeleccionar(perfil);
            // Sólo si no hay nada específico se buscan cursos de base como alternativa.
            List<CursoPuntuado> base = seleccionarRespaldo(candidatos).isEmpty()
                    ? formacionDeBase(perfil) : Collections.<CursoPuntuado>emptyList();
            return new Preparacion(buscarPersona(correoAutenticado), candidatos, base,
                    recomendarSectores(perfil), catalogo.construirContexto(),
                    catalogo.resumenParaPersona(perfil.getSectorPrevio()));
        });
        AnalisisGenerado analisis = crearAnalisis(perfil, preparacion.candidatos, preparacion.base,
                preparacion.sectoresBase, preparacion.contexto, preparacion.datosCiudad);
        return transaccionEscritura.execute(estado -> {
            Evaluacion evaluacion = reemplazarRutaDeRespaldo(reemplazarId, preparacion.persona, analisis);
            if (evaluacion == null) evaluacion = guardarEvaluacion(preparacion.persona, analisis);
            return mapearRespuesta(evaluacion, analisis);
        });
    }

    /** Historial de la cuenta de la sesión; el filtro por correo impide ver rutas ajenas. */
    @Transactional(readOnly = true)
    public List<EvaluacionHistorialDTO> historial(String correoAutenticado) {
        return evaluacionRepository.findByPersona_EmailIgnoreCaseAndActivoTrueOrderByFechaDesc(correoAutenticado)
                .stream().distinct().map(EvaluacionHistorialDTO::new).collect(Collectors.toList());
    }

    /** Una ruta propia; si el ID es de otra persona responde igual que si no existiera. */
    @Transactional(readOnly = true)
    public java.util.Optional<EvaluacionHistorialDTO> obtenerPropia(Integer id, String correoAutenticado) {
        return evaluacionRepository.findByIdAndPersona_EmailIgnoreCaseAndActivoTrue(id, correoAutenticado)
                .map(EvaluacionHistorialDTO::new);
    }

    /**
     * Busca la ruta que se quiere enviar por correo. Con cuenta, debe ser propia.
     * Sin cuenta, sólo se acepta una ruta anónima creada desde esta misma sesión.
     */
    @Transactional(readOnly = true)
    public Evaluacion buscarParaEnvio(Integer id, String correoAutenticado, boolean creadaEnEstaSesion) {
        if (!vacio(correoAutenticado)) {
            java.util.Optional<Evaluacion> propia = evaluacionRepository
                    .findByIdAndPersona_EmailIgnoreCaseAndActivoTrue(id, correoAutenticado);
            if (propia.isPresent()) return cargarDatosParaCorreo(propia.get());
        }
        if (creadaEnEstaSesion) {
            java.util.Optional<Evaluacion> anonima = evaluacionRepository.findByIdAndPersonaIsNullAndActivoTrue(id);
            if (anonima.isPresent()) return cargarDatosParaCorreo(anonima.get());
        }
        throw new IllegalArgumentException("Esa ruta no está disponible para enviar desde esta sesión. "
                + "Generá una nueva evaluación o iniciá sesión con la cuenta que la guardó.");
    }

    /**
     * Lee ahora, con la sesión de base de datos todavía abierta, todo lo que el correo va a mostrar
     * (sectores, cursos e instituciones). Sin esto, EmailService fallaba con LazyInitializationException
     * porque esos datos se cargan "a demanda" y la sesión ya estaba cerrada.
     */
    private Evaluacion cargarDatosParaCorreo(Evaluacion evaluacion) {
        evaluacion.getSectores().size();
        for (ResultadoRuta resultado : evaluacion.getResultados()) {
            Curso curso = resultado.getCurso();
            curso.getNombre();
            curso.obtenerInstitucion();
            curso.obtenerTelefonoInstitucion();
        }
        return evaluacion;
    }

    /** Valida las entradas que afectan matching, longitud de columnas y geolocalización opcional. */
    private void validarPerfil(PerfilEvaluacionDTO perfil) {
        if (perfil == null) {
            throw new IllegalArgumentException("El perfil es obligatorio.");
        }
        boolean tieneHabilidades = perfil.getHabilidades() != null && !perfil.getHabilidades().isEmpty();
        if (vacio(perfil.getSectorPrevio()) && vacio(perfil.getInteres()) && !tieneHabilidades) {
            throw new IllegalArgumentException("Indicá tu rubro, un interés o al menos una habilidad.");
        }
        if (perfil.getAniosExperiencia() != null
                && (perfil.getAniosExperiencia() < 0 || perfil.getAniosExperiencia() > 80)) {
            throw new IllegalArgumentException("Los años de experiencia deben estar entre 0 y 80.");
        }
        if (perfil.getComentarioLibre() != null && perfil.getComentarioLibre().length() > 1200) {
            throw new IllegalArgumentException("El comentario supera el máximo de 1200 caracteres.");
        }
        if (perfil.getHabilidades() != null && perfil.getHabilidades().size() > 40) {
            throw new IllegalArgumentException("Podés informar hasta 40 habilidades.");
        }
    }

    /** Persona de la sesión, si la hay; sin sesión la evaluación queda anónima. */
    private Persona buscarPersona(String correoAutenticado) {
        if (vacio(correoAutenticado)) return null;
        return personaRepository.findByEmailIgnoreCaseAndActivoTrue(correoAutenticado.trim())
                .orElseThrow(() -> new IllegalArgumentException("La cuenta de la sesión no tiene un perfil activo."));
    }

    /** Marca la evaluación como inactiva sin borrar su contenido histórico. */
    @Transactional
    public void darDeBaja(Integer evaluacionId, String correoAutenticado) {
        Evaluacion evaluacion = evaluacionRepository
                .findByIdAndPersona_EmailIgnoreCaseAndActivoTrue(evaluacionId, correoAutenticado)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró esa ruta en tu historial."));
        evaluacion.setActivo(false);
        evaluacionRepository.save(evaluacion);
    }

    /**
     * Hace un primer filtro explicable por edad y pertinencia para reducir el catálogo
     * a candidatos reales. Gemini recibe los detalles de estos cursos y decide cuáles
     * forman mejor una ruta; el ranking local se usa como respaldo y no como respuesta final.
     */
    private List<CursoPuntuado> puntuarYSeleccionar(PerfilEvaluacionDTO perfil) {
        List<Curso> catalogo = cursoRepository.findAll().stream()
                .filter(Curso::isActivo).collect(Collectors.toList());
        return catalogo.stream()
                .filter(curso -> edadCompatible(perfil.getRangoEdad(), curso))
                .map(curso -> puntuarCurso(perfil, curso))
                .sorted(Comparator.comparingDouble(CursoPuntuado::getPuntaje).reversed())
                .filter(curso -> curso.puntaje >= 15.0)
                .limit(MAXIMO_CANDIDATOS_PARA_GEMINI)
                .collect(Collectors.toList());
    }

    /**
     * La afinidad es un porcentaje: puntos obtenidos sobre los puntos que ESTE perfil podía
     * obtener con ESTE curso. Antes se sumaban pesos fijos y nadie llegaba al máximo (casi nunca
     * se pasaba de 40) porque muchas respuestas, o datos del curso, no aplican a todos.
     * Pesos: rubro 30 (18 de formación de base si no hay rubro), interés 20, habilidades 20,
     * edad publicada y compatible 10, horario 5, nivel educativo 5, comentario 5, y hasta 5 de
     * bonificación por modalidad flexible. Es una heurística explicable, no una predicción.
     */
    private CursoPuntuado puntuarCurso(PerfilEvaluacionDTO perfil, Curso curso) {
        String textoCurso = textoIndexable(curso);
        double puntaje = 0.0;
        double posible = 0.0;
        List<String> razones = new ArrayList<>();

        // "Otro" u "Orientación general" no son un rubro: compararlos inventaba coincidencias.
        if (rubroDefinido(perfil.getSectorPrevio())) {
            posible += 30.0;
            int coincidenciasSector = contarCoincidencias(textoCurso, expandirTerminos(perfil.getSectorPrevio()));
            if (coincidenciasSector > 0) {
                puntaje += coincidenciasSector >= 2 ? 30.0 : 22.0;
                razones.add("El contenido del curso se conecta con el rubro en el que ya trabajaste");
            }
        } else {
            posible += 18.0;
            if (contarCoincidencias(textoCurso, TERMINOS_TRANSVERSALES) > 0) {
                puntaje += 18.0;
                razones.add("Es una formación de base: sirve para empezar aunque todavía no tengas un rubro definido");
            }
        }

        if (interesDefinido(perfil.getInteres())) {
            posible += 20.0;
            int coincidenciasInteres = contarCoincidencias(textoCurso, expandirTerminos(perfil.getInteres()));
            if (coincidenciasInteres > 0) {
                puntaje += coincidenciasInteres >= 2 ? 20.0 : 14.0;
                razones.add("Trata temas del interés que elegiste en el formulario");
            }
        }

        int habilidadesElegidas = contarHabilidadesElegidas(perfil.getHabilidades());
        boolean cursoInicial = esCursoInicial(textoCurso);
        if (habilidadesElegidas > 0) {
            posible += 20.0;
            int habilidadesCoincidentes = contarHabilidades(perfil.getHabilidades(), textoCurso);
            if (habilidadesCoincidentes > 0 && cursoInicial) {
                // Un curso desde cero sobre algo que la persona ya sabe no le suma: le enseña lo que ya domina.
                puntaje -= 15.0;
                razones.add("Es un curso inicial sobre algo que ya sabés hacer, por eso puede quedarte corto");
            } else if (habilidadesCoincidentes > 0) {
                puntaje += 20.0 * Math.min(1.0, habilidadesCoincidentes / (double) Math.min(habilidadesElegidas, 2));
                razones.add((habilidadesCoincidentes == 1 ? "Aprovecha 1 habilidad que ya tenés" : "Aprovecha " + habilidadesCoincidentes + " habilidades que ya tenés"));
            }
        }

        if (!vacio(curso.getEdadDestinatarios())) {
            posible += 10.0;
            if (edadCompatible(perfil.getRangoEdad(), curso)) {
                puntaje += 10.0;
                razones.add("La edad que pide el curso es compatible con la tuya");
            }
        }
        if (!vacio(perfil.getDisponibilidadHoraria()) && !vacio(curso.getHorario())) {
            posible += 5.0;
            if (horarioCompatible(perfil, curso)) {
                puntaje += 5.0;
                razones.add("Sus horarios coinciden con el tiempo que tenés disponible");
            }
        }
        if (!vacio(perfil.getNivelEducativo())) {
            posible += 5.0;
            if (coincideConTexto(textoCurso, perfil.getNivelEducativo())) {
                puntaje += 5.0;
                razones.add("Es adecuado para tu nivel de estudios");
            }
        }
        if (!vacio(perfil.getComentarioLibre())) {
            posible += 5.0;
            if (coincideConTexto(textoCurso, perfil.getComentarioLibre())) {
                puntaje += 5.0;
                razones.add("Tiene relación con lo que contaste en tu comentario");
            }
        }
        if (modalidadFlexible(curso)) {
            puntaje += 5.0;
            razones.add("Tiene modalidad flexible (virtual o con horarios variados), útil si tenés poco tiempo");
        }

        if (razones.isEmpty()) {
            razones.add("Es una alternativa general para ampliar tus opciones de formación");
        }
        double porcentaje = posible <= 0 ? 0.0 : Math.max(0.0, Math.min(PUNTAJE_MAXIMO, puntaje / posible * 100.0));
        return new CursoPuntuado(curso, Math.round(porcentaje), String.join("; ", razones));
    }

    /** Habilidades realmente marcadas (sin vacías ni "otro"): base para medir qué parte del perfil aprovecha el curso. */
    private int contarHabilidadesElegidas(List<String> habilidades) {
        if (habilidades == null) return 0;
        Set<String> unicas = new LinkedHashSet<>();
        for (String habilidad : habilidades) {
            String normalizada = normalizar(habilidad);
            if (!normalizada.isEmpty() && !normalizada.equals("otro")) unicas.add(normalizada);
        }
        return unicas.size();
    }

    /** Combina todos los campos de búsqueda del curso para comparar contenido de manera uniforme. */
    private String textoIndexable(Curso curso) {
        List<String> campos = new ArrayList<>();
        campos.add(valor(curso.getNombre()));
        campos.add(valor(curso.getDescripcion()));
        campos.add(valor(curso.obtenerInstitucion()));
        campos.add(valor(curso.getRubro()));
        campos.add(valor(curso.getTipo()));
        campos.add(valor(curso.getHorario()));
        return normalizar(String.join(" ", campos));
    }

    /** Expande nombres de rubros conocidos para que, por ejemplo, cocina cruce con gastronomía y pastelería. */
    private List<String> expandirTerminos(String entrada) {
        String rubro = normalizar(entrada);
        if (rubro.isEmpty()) return Collections.emptyList();
        if (rubro.contains("cocin") || rubro.contains("gastr")) return Arrays.asList("cocina", "gastronomia", "pasteleria", "alimentos", "panaderia", "servicio");
        if (rubro.contains("electron")) return Arrays.asList("electronica", "reparacion", "mantenimiento", "tecnologia", "electricidad", "soporte");
        if (rubro.contains("tecnolog") || rubro.contains("program")) return Arrays.asList("software", "programacion", "digital", "computacion", "robotica", "datos");
        if (rubro.contains("abog")) return Arrays.asList("derecho", "legal", "administracion", "gestion", "documentacion");
        if (rubro.contains("admin")) return Arrays.asList("administracion", "administrativ", "contable", "contabilidad", "office", "oficina", "liquidacion", "secretari");
        if (rubro.contains("industri") || rubro.contains("manufact")) return Arrays.asList("industria", "mantenimiento", "produccion", "calidad", "seguridad");
        if (rubro.contains("textil")) return Arrays.asList("textil", "costura", "confeccion", "molderia", "diseño");
        if (rubro.contains("turis")) return Arrays.asList("turismo", "hotel", "gastronomia", "atencion", "idiomas");
        if (rubro.contains("logist") || rubro.contains("transporte")) return Arrays.asList("logistica", "transporte", "deposito", "conducir", "reparto");
        if (rubro.contains("constru")) return Arrays.asList("construccion", "mantenimiento", "electricidad", "oficio", "herramientas");
        if (rubro.contains("barber") || rubro.contains("estetic") || rubro.contains("belleza")) return Arrays.asList("barberia", "estetica", "belleza", "peluqueria", "maquillaje", "unas");
        if (rubro.contains("salud")) return Arrays.asList("salud", "cuidado", "primeros auxilios", "enfermeria", "acompanante");
        if (rubro.contains("educa") || rubro.contains("docen")) return Arrays.asList("educacion", "docente", "pedagogia", "ensenanza", "acompanamiento");
        if (contienePalabra(rubro, "arte") || rubro.contains("cultur") || rubro.contains("diseno")) return Arrays.asList("arte", "cultura", "diseno", "musica", "teatro", "fotografia");
        if (rubro.contains("comercio") || rubro.contains("venta")) return Arrays.asList("comercio", "ventas", "atencion al publico", "marketing", "emprendimiento");
        if (rubro.contains("servicio") || rubro.contains("cuidado")) return Arrays.asList("atencion", "cuidado", "limpieza", "organizacion", "comercio");
        List<String> palabras = new ArrayList<>();
        for (String palabra : rubro.split(" ")) {
            if (!PALABRAS_VACIAS.contains(palabra)) palabras.add(palabra);
        }
        return palabras;
    }

    /** El formulario manda claves sin tilde ("tecnologia"); en el texto se muestran bien escritas. */
    private String nombreInteres(String interes) {
        String valor = normalizar(interes);
        if (valor.equals("tecnologia")) return "tecnología";
        if (valor.equals("oficios")) return "los oficios";
        if (valor.equals("servicios")) return "los servicios";
        return valor(interes);
    }

    /** "Otro", "Orientación general" o un campo vacío significan que todavía no hay rubro. */
    private boolean rubroDefinido(String sector) {
        String valor = normalizar(sector);
        return !valor.isEmpty() && !valor.equals("otro") && !valor.contains("orientacion general")
                && !valor.contains("sin rubro") && !valor.contains("todavia no") && !valor.equals("ninguno");
    }

    /** "Indiferente" o "no sé" no deben compararse como si fueran un área de interés. */
    private boolean interesDefinido(String interes) {
        String valor = normalizar(interes);
        return !valor.isEmpty() && !valor.equals("indiferente") && !valor.equals("no se") && !valor.equals("otro");
    }

    /** Cuenta términos de sector/interés presentes en los datos del curso. */
    private int contarCoincidencias(String texto, List<String> terminos) {
        int cantidad = 0;
        for (String termino : terminos) {
            String normalizado = normalizar(termino);
            if (normalizado.length() > 2 && empiezaPalabra(texto, normalizado)) cantidad++;
        }
        return cantidad;
    }

    /**
     * El término tiene que estar al comienzo de una palabra: "gestion" coincide con
     * "gestión de stock", pero ya no con "autogestionado".
     */
    private boolean empiezaPalabra(String texto, String termino) {
        return (" " + texto).contains(" " + termino);
    }

    /** Cursos pensados para quien empieza de cero: alfabetización, iniciación, nivel básico. */
    private boolean esCursoInicial(String textoCurso) {
        return contarCoincidencias(textoCurso, Arrays.asList(
                "alfabetizacion digital", "desde cero", "iniciacion", "introduccion a", "nivel inicial",
                "principiantes", "nivel basico", "curso basico")) > 0;
    }

    /** Cuenta las habilidades del perfil que aparecen en el curso, con palabras clave propias de cada una. */
    private int contarHabilidades(List<String> habilidades, String textoCurso) {
        if (habilidades == null) return 0;
        Set<String> unicas = new LinkedHashSet<>();
        for (String habilidad : habilidades) {
            String normalizada = normalizar(habilidad);
            if (normalizada.isEmpty() || normalizada.equals("otro")) continue;
            List<String> claves = TERMINOS_HABILIDAD.get(normalizada);
            boolean coincide = claves != null
                    ? contarCoincidencias(textoCurso, claves) > 0
                    : coincideConTexto(textoCurso, normalizada);
            if (coincide) unicas.add(normalizada);
        }
        return unicas.size();
    }

    /** Acepta modalidad a distancia o híbrida como señal de flexibilidad. */
    private boolean modalidadFlexible(Curso curso) {
        return curso.getModalidad() == Modalidad.VIRTUAL || curso.getModalidad() == Modalidad.HIBRIDA;
    }

    /** Compara disponibilidad con el horario publicado; para modalidad flexible no penaliza incompatibilidades. */
    private boolean horarioCompatible(PerfilEvaluacionDTO perfil, Curso curso) {
        if (vacio(perfil.getDisponibilidadHoraria()) || vacio(curso.getHorario())) return false;
        return coincideConTexto(curso.getHorario(), perfil.getDisponibilidadHoraria());
    }

    /**
     * Áreas de partida para cualquier rubro. Se mira primero el rubro y, si no hay uno
     * definido, el interés. Gemini puede corregirlas; el modo LOCAL las usa tal cual.
     */
    private List<String> recomendarSectores(PerfilEvaluacionDTO perfil) {
        List<String> porRubro = rubroDefinido(perfil.getSectorPrevio())
                ? sectoresParaTexto(normalizar(perfil.getSectorPrevio())) : null;
        if (porRubro != null) return porRubro;
        String interes = normalizar(perfil.getInteres());
        if (interes.contains("tecnolog")) return Arrays.asList("Servicios digitales y tecnología", "Formación transversal y competencias digitales");
        if (interes.contains("oficio")) return Arrays.asList("Construcción y oficios técnicos", "Mantenimiento y servicios técnicos");
        if (interes.contains("servicio")) return Arrays.asList("Comercio y atención al público", "Servicios y cuidado de personas");
        return Arrays.asList("Formación transversal y competencias digitales", "Comercio y atención al público");
    }

    /** Tabla de áreas vecinas: cada rubro del formulario tiene dos destinos posibles. */
    private List<String> sectoresParaTexto(String datos) {
        if (datos.contains("cocin") || datos.contains("gastr")) return Arrays.asList("Gastronomía y alimentos", "Turismo y atención al público");
        if (datos.contains("turis") || datos.contains("hotel")) return Arrays.asList("Turismo y hotelería", "Gastronomía y alimentos");
        if (datos.contains("electron")) return Arrays.asList("Mantenimiento y servicios técnicos", "Servicios digitales y tecnología");
        if (datos.contains("tecnolog") || datos.contains("program") || datos.contains("informat")) return Arrays.asList("Servicios digitales y tecnología", "Economía del conocimiento");
        if (datos.contains("industri") || datos.contains("manufact") || datos.contains("plastic")) return Arrays.asList("Mantenimiento y servicios técnicos", "Logística y depósito");
        if (datos.contains("textil") || datos.contains("confecc")) return Arrays.asList("Textil, diseño e indumentaria", "Comercio y emprendimientos");
        if (datos.contains("admin") || datos.contains("abog") || datos.contains("contab")) return Arrays.asList("Administración y gestión", "Comercio y atención al público");
        if (datos.contains("comercio") || datos.contains("venta")) return Arrays.asList("Comercio y atención al público", "Administración y gestión");
        if (datos.contains("logist") || datos.contains("transporte")) return Arrays.asList("Logística y transporte", "Comercio y atención al público");
        if (datos.contains("constru")) return Arrays.asList("Construcción y oficios técnicos", "Mantenimiento y servicios técnicos");
        if (datos.contains("barber") || datos.contains("estetic") || datos.contains("belleza")) return Arrays.asList("Estética y cuidado personal", "Comercio y emprendimientos");
        if (datos.contains("salud")) return Arrays.asList("Salud y cuidado de personas", "Servicios a la comunidad");
        if (datos.contains("educa") || datos.contains("docen")) return Arrays.asList("Educación y formación", "Servicios a la comunidad");
        if (contienePalabra(datos, "arte") || datos.contains("cultur") || datos.contains("diseno")) return Arrays.asList("Arte, cultura y diseño", "Comercio y emprendimientos");
        if (datos.contains("servicio") || datos.contains("cuidado") || datos.contains("limpieza")) return Arrays.asList("Servicios y cuidado de personas", "Comercio y atención al público");
        if (datos.contains("pesca")) return Arrays.asList("Logística y transporte", "Mantenimiento y servicios técnicos");
        if (datos.contains("petrol") || contienePalabra(datos, "gas")) return Arrays.asList("Energía y mantenimiento", "Mantenimiento y servicios técnicos");
        return null;
    }

    /** Palabras cortas se buscan completas: "arte" no debe coincidir dentro de "departamento". */
    private boolean contienePalabra(String texto, String palabra) {
        return (" " + texto + " ").contains(" " + palabra + " ");
    }

    /** Ejecuta el análisis generativo real o usa el matching local dejando explícito el motivo. */
    private AnalisisGenerado crearAnalisis(PerfilEvaluacionDTO perfil, List<CursoPuntuado> candidatos,
                                           List<CursoPuntuado> base, List<String> sectoresBase, String contexto,
                                           List<String> datosCiudad) {
        if (candidatos.isEmpty()) {
            String aviso = "No hay cursos del catálogo con edad compatible y relación suficiente con este perfil."
                    + (base.isEmpty() ? "" : " Se muestran formaciones de base como alternativa general.");
            return new AnalisisGenerado(base, sectoresBase,
                    crearPlanLocal(perfil, base, sectoresBase, datosCiudad), Motor.LOCAL, aviso);
        }
        // Orden de las IA: Gemini con la clave 1, luego Gemini con la clave 2 y, si ambas fallan, Groq.
        // Si ninguna responde se usa el ranking local.
        if (!geminiService.estaConfigurado()) {
            LOG.info("Gemini sin configurar (falta GEMINI_API_KEY): se prueba con Groq.");
            AnalisisGenerado deGroq = analizarConGroq(perfil, candidatos, sectoresBase, contexto);
            if (deGroq != null) return deGroq;
            LOG.info("Groq tampoco respondió: se usa el ranking local.");
            String aviso = AVISO_SIN_IA;
            List<CursoPuntuado> seleccion = seleccionarRespaldo(candidatos, base);
            return new AnalisisGenerado(seleccion, sectoresBase,
                    crearPlanLocal(perfil, seleccion, sectoresBase, datosCiudad), Motor.LOCAL, aviso);
        }
        try {
            String prompt = crearPrompt(perfil, candidatos, sectoresBase, contexto);
            // Gemini a veces falla en el primer intento (conexión recién abierta, 429/503 o JSON incompleto):
            // con cada clave se reintenta mientras no pasen LIMITE_REINTENTOS_GEMINI_MS. Si la primera clave
            // no logra resolverlo (o está inválida), se prueba la segunda con su propio margen de reintentos.
            RuntimeException ultimo = null;
            for (int clave = 0; clave < geminiService.cantidadClaves(); clave++) {
                long inicio = System.currentTimeMillis();
                for (int intento = 1; ; intento++) {
                    try {
                        return interpretarAnalisisGemini(geminiService.completarJson(prompt, clave),
                                candidatos, perfil, sectoresBase, contexto);
                    } catch (RuntimeException exception) {
                        ultimo = exception;
                        long transcurrido = System.currentTimeMillis() - inicio;
                        long espera = 1000L * intento;
                        if (!geminiService.esTransitorio(exception) || transcurrido + espera >= LIMITE_REINTENTOS_GEMINI_MS) break;
                        LOG.warn("Gemini (clave {}) falló en el intento {} ({}); se reintenta en {} ms.", clave + 1, intento, exception.getMessage(), espera);
                        try { Thread.sleep(espera); } catch (InterruptedException interrupcion) { Thread.currentThread().interrupt(); throw exception; }
                    }
                }
                if (clave + 1 < geminiService.cantidadClaves()) {
                    LOG.warn("Gemini no respondió con la clave {} ({}); se prueba con la clave {}.", clave + 1, ultimo.getMessage(), clave + 2);
                }
            }
            throw ultimo;
        } catch (RuntimeException exception) {
            LOG.warn("Gemini no completó el análisis ({}); se prueba con Groq.", exception.getMessage());
            AnalisisGenerado deGroq = analizarConGroq(perfil, candidatos, sectoresBase, contexto);
            if (deGroq != null) return deGroq;
            LOG.warn("Groq tampoco completó el análisis; se usa el respaldo local.");
            String aviso = AVISO_SIN_IA;
            List<CursoPuntuado> seleccion = seleccionarRespaldo(candidatos, base);
            return new AnalisisGenerado(seleccion, sectoresBase,
                    crearPlanLocal(perfil, seleccion, sectoresBase, datosCiudad), Motor.LOCAL, aviso);
        }
    }

    /**
     * Análisis con Groq (último recurso antes del ranking local): mismo prompt y misma validación del JSON que
     * con Gemini. Devuelve null si Groq no está configurado o no logró responder.
     */
    private AnalisisGenerado analizarConGroq(PerfilEvaluacionDTO perfil, List<CursoPuntuado> candidatos,
                                             List<String> sectoresBase, String contexto) {
        if (!groqService.estaConfigurado()) {
            LOG.info("Groq sin configurar (falta GROQ_API_KEY).");
            return null;
        }
        List<CursoPuntuado> acotados = candidatos.size() > MAXIMO_CANDIDATOS_PARA_GROQ
                ? new ArrayList<>(candidatos.subList(0, MAXIMO_CANDIDATOS_PARA_GROQ)) : candidatos;
        try {
            String prompt = crearPrompt(perfil, acotados, sectoresBase, contexto);
            LOG.info("Groq ({}): prompt de {} caracteres con {} cursos candidatos.", groqService.getModelo(), prompt.length(), acotados.size());
            long inicio = System.currentTimeMillis();
            for (int intento = 1; ; intento++) {
                try {
                    AnalisisGenerado resultado = interpretarAnalisisGemini(groqService.completarJson(prompt),
                            acotados, perfil, sectoresBase, contexto);
                    resultado.modelo = groqService.getModelo();
                    return resultado;
                } catch (RuntimeException exception) {
                    long transcurrido = System.currentTimeMillis() - inicio;
                    long espera = 1000L * intento;
                    if (!groqService.esTransitorio(exception) || transcurrido + espera >= LIMITE_REINTENTOS_GEMINI_MS) throw exception;
                    LOG.warn("Groq falló en el intento {} ({}); se reintenta en {} ms.", intento, exception.getMessage(), espera);
                    try { Thread.sleep(espera); } catch (InterruptedException interrupcion) { Thread.currentThread().interrupt(); throw exception; }
                }
            }
        } catch (RuntimeException exception) {
            LOG.warn("Groq no completó el análisis ({}).", exception.getMessage());
            return null;
        }
    }

    /** Selección con umbral mínimo para no llenar la ruta con opciones casi aleatorias. */
    private List<CursoPuntuado> seleccionarRespaldo(List<CursoPuntuado> candidatos) {
        return candidatos.stream().filter(curso -> curso.puntaje >= 30.0)
                .limit(MAXIMO_CURSOS_RECOMENDADOS).collect(Collectors.toList());
    }

    /** Si ningún curso supera el umbral, se ofrece la formación de base en lugar de una ruta vacía. */
    private List<CursoPuntuado> seleccionarRespaldo(List<CursoPuntuado> candidatos, List<CursoPuntuado> base) {
        List<CursoPuntuado> seleccion = seleccionarRespaldo(candidatos);
        return seleccion.isEmpty() ? base : seleccion;
    }

    /**
     * Hasta dos cursos de base (computación, empleabilidad, atención al público) con
     * edad compatible. La justificación aclara que no son específicos del rubro.
     */
    private List<CursoPuntuado> formacionDeBase(PerfilEvaluacionDTO perfil) {
        String motivo = "No encontramos cursos específicos para tu perfil en el catálogo; es una formación de base útil en muchos trabajos";
        return cursoRepository.findAllByActivoTrueOrderByNombreAsc().stream()
                .filter(curso -> edadCompatible(perfil.getRangoEdad(), curso))
                .filter(curso -> contarCoincidencias(textoBasico(curso), TERMINOS_TRANSVERSALES) > 0)
                .limit(2)
                .map(curso -> new CursoPuntuado(curso, 20.0, motivo))
                .collect(Collectors.toList());
    }

    private String textoBasico(Curso curso) {
        return normalizar(valor(curso.getNombre()) + " " + valor(curso.getDescripcion()) + " "
                + valor(curso.getRubro()) + " " + valor(curso.getTipo()));
    }

    /**
     * Le proporciona a Gemini perfil, cursos completos, criterios de elegibilidad y
     * estadísticas con fuente/período. La IA devuelve IDs; Java valida que existan y
     * que la edad siga siendo compatible antes de guardar la evaluación.
     */
    private String crearPrompt(PerfilEvaluacionDTO perfil, List<CursoPuntuado> cursos,
                               List<String> sectoresBase, String contexto) {
        try {
            List<Map<String, Object>> candidatos = new ArrayList<>();
            for (CursoPuntuado candidato : cursos) {
                Curso curso = candidato.curso;
                Map<String, Object> fila = new LinkedHashMap<>();
                fila.put("id", curso.getId());
                fila.put("nombre", curso.getNombre());
                fila.put("institucion", curso.obtenerInstitucion());
                fila.put("descripcion_publicada", curso.getDescripcion());
                fila.put("edad_destinatarios", curso.getEdadDestinatarios());
                fila.put("modalidad", curso.getModalidad());
                fila.put("duracion", curso.getDuracion());
                fila.put("horario", curso.getHorario());
                fila.put("telefono_institucion", curso.obtenerTelefonoInstitucion());
                fila.put("rubro", curso.getRubro());
                fila.put("tipo", curso.getTipo());
                fila.put("estado_inscripcion", curso.getEstadoInscripcion());
                fila.put("url_fuente", curso.getUrlFuente());
                fila.put("afinidad_preliminar", Math.round(candidato.puntaje));
                fila.put("coincidencias_preliminares", candidato.justificacion);
                candidatos.add(fila);
            }
            return "Sos OficIA, orientadora vocacional y laboral de Río Grande, Tierra del Fuego. Analizá y COMPARÁ "
                    + "el perfil con todos los cursos candidatos; no te limites a repetir el ranking preliminar. "
                    + "Elegí entre 2 y 5 IDs exactos, priorizando pertinencia real, edad, intereses, nivel educativo, "
                    + "experiencia (incluida experiencia cero), disponibilidad, responsabilidades, requisitos y salida "
                    + "posible. Nunca elijas actividades explícitamente dirigidas a menores para una persona adulta. "
                    + "Si la edad de un curso no está publicada, decí que debe confirmarse y no afirmes que es apto. "
                    + "Armá un trayecto progresivo: primer paso corto y opción de mediano plazo cuando el catálogo lo permita. "
                    + "Explicá con detalle qué se aprende (sin atribuir temarios no publicados como hechos), por qué encaja "
                    + "con ESTA persona, qué habilidades construye y qué trabajos/autoempleos podría explorar, sin prometer empleo. "
                    + "Conectá las recomendaciones con las estadísticas provistas, citando su período y fuente en lenguaje simple. "
                    + "Al hablar de los datos de la ciudad escribí en criollo, para alguien sin estudios en economía: no uses "
                    + "términos como 'tasa de actividad', 'tasa de empleo', 'desocupación', 'aglomerado', 'trimestre' ni 'empleo privado registrado'. "
                    + "Decilo con ejemplos: 'de cada 100 personas en edad de trabajar, 45 tienen trabajo' o 'más o menos 8 de cada 100 buscan trabajo y no consiguen'; "
                    + "'empleo registrado' es 'trabajo en blanco'; 'segundo trimestre de 2026' es 'entre abril y junio de 2026'. "
                    + "Poné las estadísticas en un título aparte que diga 'El panorama laboral', en 2 o 3 oraciones cortas, y cerrá diciendo qué significa para esta persona. "
                    + "No afirmes que un sector tiene 'alta demanda' si los datos no lo prueban; no inventes ofertas, fechas, "
                    + "cupos, certificaciones, direcciones, horarios de atención ni estadísticas que no estén en los datos. "
                    + "Si querés dar un teléfono, usá sólo el de telefono_institucion, tal cual figura, y nunca otro. "
                    + "Nunca escribas los IDs numéricos en el texto para la persona (ni en el plan ni en las justificaciones): "
                    + "nombrá cada curso por su nombre; los IDs van sólo en el campo seleccion. "
                    + "Si querés un paso numerado, usá una lista 1., 2., 3. bajo un título que diga 'Próximos pasos'. "
                    + "El estado del catálogo puede estar desactualizado: no asegures "
                    + "que una inscripción siga abierta y pedí verificarlo con la institución. Si la evidencia es agregada para "
                    + "Ushuaia-Río Grande, aclaralo. "
                    + "Usá español rioplatense, tratá de vos, tono cálido, útil y no paternalista. El plan debe ser sustancioso "
                    + "(aprox. 500-800 palabras), con introducción, lectura del perfil, 1-2 áreas, análisis individual de cada "
                    + "curso, pasos concretos y límites/validaciones pendientes. Respondé ÚNICAMENTE JSON válido, sin Markdown "
                    + "externo ni fences, con esta forma: {\"sectores\":[\"...\"],\"seleccion\":[{\"id\":123,\"afinidad\":78,\"justificacion\":\"...\"}],"
                    + "\"plan_personalizado\":\"Markdown detallado\"}. El campo seleccion sólo puede contener IDs del catálogo dado. "
                    + "\"afinidad\" es un entero de 0 a 100 que indica cuánto encaja ese curso con ESTA persona: "
                    + "85-100 si coinciden rubro, interés, edad y disponibilidad; 60-84 si coincide la mayoría; "
                    + "35-59 si es una opción parcial; menos de 35 sólo para una alternativa débil. "
                    + "Si la persona ya marcó una habilidad (por ejemplo tecnología básica u Office) o cuenta experiencia en ese tema, "
                    + "NO le recomiendes cursos de alfabetización o nivel inicial sobre lo mismo: dales afinidad baja y preferí cursos "
                    + "que den un paso más (nivel intermedio, formación profesional, programación). Leé también su comentario libre. "
                    + "Usá todo el rango y no pongas el mismo número en todos los cursos.\n\n"
                    + "PERFIL:\n" + objectMapper.writeValueAsString(perfilParaGemini(perfil))
                    + "\n\nÁREAS INICIALES A CONSIDERAR (podés corregirlas si la evidencia indica otra cosa):\n"
                    + objectMapper.writeValueAsString(sectoresBase)
                    + "\n\nCURSOS CANDIDATOS (oferta real conocida; preservá nombres e IDs):\n"
                    + objectMapper.writeValueAsString(candidatos)
                    + "\n\nCONTEXTO ESTADÍSTICO CON PERÍODO Y FUENTE:\n" + contexto;
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo construir el contexto para Gemini.", exception);
        }
    }

    /**
     * Copia del perfil que se manda a Google: deja afuera la ubicación del navegador,
     * que no hace falta para elegir cursos (minimización de datos personales).
     */
    private Map<String, Object> perfilParaGemini(PerfilEvaluacionDTO perfil) {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("rubro_previo", perfil.getSectorPrevio());
        datos.put("anios_experiencia", perfil.getAniosExperiencia());
        datos.put("habilidades", perfil.getHabilidades());
        datos.put("interes", perfil.getInteres());
        datos.put("disponibilidad_horaria", perfil.getDisponibilidadHoraria());
        datos.put("rango_edad", perfil.getRangoEdad());
        datos.put("nivel_educativo", perfil.getNivelEducativo());
        datos.put("situacion_actual", perfil.getSituacionActual());
        datos.put("personas_a_cargo", perfil.getPersonasACargo());
        datos.put("comentario", perfil.getComentarioLibre());
        return datos;
    }

    /** Valida el JSON generado y recupera únicamente cursos permitidos del shortlist. */
    private AnalisisGenerado interpretarAnalisisGemini(String json, List<CursoPuntuado> candidatos,
            PerfilEvaluacionDTO perfil, List<String> sectoresBase, String contexto) {
        try {
            com.fasterxml.jackson.databind.JsonNode raiz = objectMapper.readTree(json);
            Map<Integer, CursoPuntuado> porId = candidatos.stream().collect(Collectors.toMap(
                    curso -> curso.curso.getId(), curso -> curso, (primero, segundo) -> primero, LinkedHashMap::new));
            List<CursoPuntuado> seleccion = new ArrayList<>();
            Set<Integer> idsUnicos = new LinkedHashSet<>();
            com.fasterxml.jackson.databind.JsonNode seleccionJson = raiz.path("seleccion");
            if (seleccionJson.isArray()) {
                for (com.fasterxml.jackson.databind.JsonNode fila : seleccionJson) {
                    int id = fila.path("id").asInt(-1);
                    CursoPuntuado candidato = porId.get(id);
                    if (candidato == null || !idsUnicos.add(id) || !edadCompatible(perfil.getRangoEdad(), candidato.curso)) continue;
                    String motivo = quitarIdsInternos(fila.path("justificacion").asText("").trim());
                    // Gemini aporta su propia lectura (0 a 100); se promedia con la local para no depender de una sola.
                    double afinidad = candidato.puntaje;
                    if (fila.path("afinidad").isNumber()) {
                        double deIa = Math.max(0.0, Math.min(100.0, fila.path("afinidad").asDouble()));
                        afinidad = Math.round((candidato.puntaje + deIa) / 2.0);
                    }
                    seleccion.add(new CursoPuntuado(candidato.curso, afinidad,
                            motivo.isEmpty() ? candidato.justificacion : motivo));
                    if (seleccion.size() >= MAXIMO_CURSOS_RECOMENDADOS) break;
                }
            }
            String plan = sanitizar(raiz.path("plan_personalizado").asText(""));
            if (seleccion.isEmpty() || plan.length() < 120) {
                throw new IllegalStateException("Gemini devolvió una ruta vacía o referencias de cursos inválidas.");
            }
            List<String> sectores = new ArrayList<>();
            com.fasterxml.jackson.databind.JsonNode sectoresJson = raiz.path("sectores");
            if (sectoresJson.isArray()) {
                for (com.fasterxml.jackson.databind.JsonNode sector : sectoresJson) {
                    String nombre = sector.asText("").trim();
                    if (!nombre.isEmpty() && !sectores.contains(nombre) && sectores.size() < 2) sectores.add(nombre);
                }
            }
            if (sectores.isEmpty()) sectores.addAll(sectoresBase);
            return new AnalisisGenerado(seleccion, sectores, plan, Motor.GEMINI, null);
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Gemini no devolvió JSON válido para la ruta.", exception);
        }
    }

    /** Respuesta local de respaldo: concreta los cursos reales, sus puntajes y la situación del perfil. */
    private String crearPlanLocal(PerfilEvaluacionDTO perfil, List<CursoPuntuado> cursos,
                                  List<String> sectores, List<String> datosCiudad) {
        StringBuilder plan = new StringBuilder("## Tu punto de partida\n\n");
        plan.append(rubroDefinido(perfil.getSectorPrevio())
                ? "Partimos de tu experiencia en **" + valor(perfil.getSectorPrevio()) + "**"
                : "Todavía no marcaste un rubro, así que priorizamos formaciones de base que sirven en muchos trabajos");
        if (interesDefinido(perfil.getInteres())) plan.append(" y de tu interés en **").append(nombreInteres(perfil.getInteres())).append("**");
        plan.append(". También tuvimos en cuenta tu edad, tu nivel de estudios y el tiempo que podés dedicar.\n\n");

        plan.append("## Áreas para explorar\n\n");
        for (String sector : sectores) plan.append("- **").append(sector).append("**\n");
        plan.append("\nSon áreas cercanas a lo que ya hacés o a lo que te interesa: un punto de partida, no una obligación.\n\n");

        plan.append("## Por qué te sugerimos estos cursos\n\n");
        if (cursos.isEmpty()) {
            plan.append("No encontramos en el catálogo una propuesta con relación suficiente y edad compatible. ")
                .append("Consultá en la Oficina de Empleo: suelen abrir cursos nuevos durante el año.\n\n");
        } else {
            for (CursoPuntuado c : cursos) {
                plan.append("- **").append(c.curso.getNombre()).append("**")
                    .append(vacio(c.curso.obtenerInstitucion()) ? "" : " (" + valor(c.curso.obtenerInstitucion()) + ")")
                    .append(": ").append(c.justificacion).append(".\n");
            }
            plan.append("\n");
        }

        if (datosCiudad != null && !datosCiudad.isEmpty()) {
            plan.append("## Qué dicen los datos de Río Grande\n\n");
            for (String linea : datosCiudad) plan.append("- ").append(linea).append("\n");
            plan.append("\n");
        }

        plan.append("## Próximos pasos\n\n");
        if (!cursos.isEmpty()) {
            CursoPuntuado primero = cursos.get(0);
            String dondeConsultar = vacio(primero.curso.obtenerInstitucion())
                    ? "la institución" : "**" + valor(primero.curso.obtenerInstitucion()) + "**";
            if (!vacio(primero.curso.obtenerTelefonoInstitucion())) {
                dondeConsultar += " (teléfono: " + valor(primero.curso.obtenerTelefonoInstitucion()) + ")";
            }
            plan.append("1. Consultá en ").append(dondeConsultar)
                .append(" fechas, cupos y requisitos de **").append(primero.curso.getNombre()).append("**.\n");
            plan.append("2. Si podés sumar otra propuesta, elegí una de la lista que complemente la primera y que entre en tus horarios.\n");
        } else {
            plan.append("1. Acercate a la Oficina de Empleo para conocer los cursos que abran próximamente.\n");
            plan.append("2. Volvé a hacer la evaluación cambiando tu interés: puede mostrarte otras opciones.\n");
        }
        plan.append("3. Guardá esta ruta en PDF o creá una cuenta para tenerla en tu historial.\n\n");

        plan.append("## Tené en cuenta\n\n")
            .append("Esta ruta se armó con las reglas locales de OficIA, sin IA: ordena cursos por coincidencias con tus respuestas. ")
            .append("Confirmá siempre fechas, cupos y requisitos con cada institución.");
        return plan.toString();
    }

    /**
     * Si la consulta es el reintento de una ruta de respaldo propia (mismo dueño, o ambas anónimas), la
     * actualiza con el análisis nuevo: sea del respaldo otra vez o de Gemini si ya respondió. Devuelve
     * null cuando no corresponde reemplazar (otra persona, ruta ya hecha con IA o dada de baja).
     */
    private Evaluacion reemplazarRutaDeRespaldo(Integer id, Persona persona, AnalisisGenerado analisis) {
        if (id == null) return null;
        Evaluacion existente = evaluacionRepository.findById(id).orElse(null);
        if (existente == null || !existente.isActivo() || existente.getMotorGeneracion() != Motor.LOCAL) return null;
        Persona dueno = existente.getPersona();
        boolean mismoDueno = dueno == null ? persona == null : persona != null && dueno.getId().equals(persona.getId());
        if (!mismoDueno) return null;
        existente.setPlanPersonalizado(analisis.plan);
        existente.setSectores(new ArrayList<>(analisis.sectores));
        existente.setMotorGeneracion(analisis.modo);
        existente.setAdvertenciaMotor(analisis.advertencia);
        existente.setFecha(java.time.LocalDateTime.now());
        existente.getResultados().clear();
        for (int indice = 0; indice < analisis.cursos.size(); indice++) {
            CursoPuntuado curso = analisis.cursos.get(indice);
            existente.agregarResultado(new ResultadoRuta(existente, curso.curso, indice + 1, curso.justificacion, curso.puntaje));
        }
        return evaluacionRepository.save(existente);
    }

    /** Persiste la cabecera y una fila de ruta por curso, incluyendo orden, puntaje y justificación. */
    private Evaluacion guardarEvaluacion(Persona persona, AnalisisGenerado analisis) {
        try {
            Evaluacion evaluacion = new Evaluacion();
            evaluacion.setPersona(persona);
            evaluacion.setPlanPersonalizado(analisis.plan);
            evaluacion.setSectores(new ArrayList<>(analisis.sectores));
            evaluacion.setMotorGeneracion(analisis.modo);
            evaluacion.setAdvertenciaMotor(analisis.advertencia);
            for (int indice = 0; indice < analisis.cursos.size(); indice++) {
                CursoPuntuado curso = analisis.cursos.get(indice);
                evaluacion.agregarResultado(new ResultadoRuta(evaluacion, curso.curso,
                        indice + 1, curso.justificacion, curso.puntaje));
            }
            return evaluacionRepository.save(evaluacion);
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo guardar la evaluación con sus cursos.", exception);
        }
    }

    /** Mapea cursos con afinidad y explicación al DTO que el frontend existente puede renderizar. */
    private EvaluacionRespuestaDTO mapearRespuesta(Evaluacion evaluacion, AnalisisGenerado analisis) {
        EvaluacionRespuestaDTO respuesta = new EvaluacionRespuestaDTO();
        respuesta.setEvaluacionId(evaluacion.getId());
        respuesta.setSectores(analisis.sectores);
        respuesta.setPlanPersonalizado(analisis.plan);
        respuesta.setModoAnalisis(analisis.modo.name());
        respuesta.setModeloIa(analisis.modelo != null ? analisis.modelo : geminiService.getModelo());
        respuesta.setAdvertencia(analisis.advertencia);
        for (CursoPuntuado curso : analisis.cursos) {
            respuesta.getCursos().add(new CursoDTO(curso.curso, curso.puntaje, curso.justificacion));
        }
        return respuesta;
    }

    /**
     * Excluye cursos explícitamente destinados a menores y compara rangos numéricos
     * entre el rango de edad del formulario y el publicado por la institución.
     * Si el catálogo no publica edad, no se inventa una incompatibilidad: Gemini
     * debe señalar que el requisito se tiene que confirmar.
     */
    private boolean edadCompatible(String edadPerfil, Curso curso) {
        String edadCursoOriginal = valor(curso.getEdadDestinatarios());
        String textoCurso = normalizar(edadCursoOriginal + " " + valor(curso.getNombre())
                + " " + valor(curso.getDescripcion()));
        int[] perfil = rangoEdad(edadPerfil);
        if (perfil == null) return true;

        boolean lenguajeInfantil = textoCurso.matches(".*\\b(ninos|ninas|infantil|preescolar|primaria|kids|juego infantil)\\b.*");
        if (lenguajeInfantil && perfil[0] >= 18) return false;

        int[] cursoRango = rangoEdad(edadCursoOriginal);
        // Varios cursos sólo publican la edad en el título, por ejemplo "(+40 años)".
        if (cursoRango == null) cursoRango = rangoEdadEnTitulo(curso.getNombre());
        if (cursoRango == null) return true;
        return cursoRango[1] >= perfil[0] && cursoRango[0] <= perfil[1];
    }

    /** Interpreta valores como 18_25_anos, 46_o_mas, 4 a 7 años o +18 años. */
    private int[] rangoEdad(String entrada) {
        if (vacio(entrada)) return null;
        String normalizado = normalizar(entrada);
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\d{1,3}").matcher(normalizado);
        List<Integer> numeros = new ArrayList<>();
        while (matcher.find()) numeros.add(Integer.parseInt(matcher.group()));
        if (numeros.isEmpty()) return null;

        int minimo = numeros.get(0);
        int maximo;
        if (numeros.size() >= 2) {
            maximo = numeros.get(1);
        } else if (normalizado.contains("mas") || normalizado.contains("mayor")
                || entrada.trim().startsWith("+")) {
            maximo = 130;
        } else {
            return null;
        }
        if (minimo < 0 || minimo > 130 || maximo < minimo || maximo > 130) return null;
        return new int[]{minimo, maximo};
    }

    private static final Pattern EDAD_RANGO_TITULO = Pattern.compile("(\\d{1,3})\\s*(?:a|-|hasta)\\s*(\\d{1,3})\\s*anos");
    private static final Pattern EDAD_MINIMA_TITULO = Pattern.compile("(?:\\+\\s*|mayores de\\s*)(\\d{1,3})\\s*anos");

    /** Busca "4 a 7 años", "+18 años" o "mayores de 16 años" dentro del nombre del curso. */
    private int[] rangoEdadEnTitulo(String titulo) {
        if (vacio(titulo)) return null;
        String texto = Normalizer.normalize(titulo, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        Matcher rango = EDAD_RANGO_TITULO.matcher(texto);
        if (rango.find()) {
            int minimo = Integer.parseInt(rango.group(1));
            int maximo = Integer.parseInt(rango.group(2));
            return minimo <= maximo && maximo <= 130 ? new int[]{minimo, maximo} : null;
        }
        Matcher minimo = EDAD_MINIMA_TITULO.matcher(texto);
        if (minimo.find()) {
            int valor = Integer.parseInt(minimo.group(1));
            return valor <= 130 ? new int[]{valor, 130} : null;
        }
        return null;
    }

    /** Normaliza acentos, puntuación y mayúsculas antes de comparar texto libre en castellano. */
    private String normalizar(String texto) {
        return Normalizer.normalize(valor(texto), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /** Busca una frase completa o palabras de cuatro caracteres para permitir entradas naturales. */
    private boolean coincideConTexto(String texto, String frase) {
        if (vacio(texto) || vacio(frase)) return false;
        String objetivo = normalizar(frase);
        String base = normalizar(texto);
        if (objetivo.isEmpty()) return false;
        if (empiezaPalabra(base, objetivo)) return true;
        for (String palabra : objetivo.split(" ")) {
            // Palabras comunes ("para", "quiero", "curso") coincidían con casi cualquier curso.
            if (palabra.length() >= 5 && !PALABRAS_COMUNES.contains(palabra) && empiezaPalabra(base, palabra)) return true;
        }
        return false;
    }

    private boolean vacio(String valor) { return valor == null || valor.trim().isEmpty(); }
    private String valor(String valor) { return valor == null ? "" : valor.trim(); }

    /** Reemplaza el nombre anterior si una respuesta externa lo menciona y limpia fences Markdown. */
    private String sanitizar(String texto) {
        if (texto == null) return "";
        return quitarIdsInternos(texto.trim())
                .replaceAll("(?is)^```(?:markdown|text)?\\s*", "")
                .replaceAll("(?s)\\s*```$", "")
                .replaceAll("(?i)Formate", "OficIA")
                .replaceAll("(?i)IATHON", "OficIA")
                // Sólo compacta espacios horizontales: jamás elimina saltos de línea Markdown.
                .replaceAll("[ \\t]{2,}", " ")
                .trim();
    }

    /**
     * El ID del curso es un dato interno: aunque se le pida a Gemini no escribirlo,
     * se borra del texto por si igual aparece, por ejemplo "(ID 198)".
     */
    static String quitarIdsInternos(String texto) {
        if (texto == null) return "";
        return texto.replaceAll("(?i)\\s*[(\\[]\\s*(?:curso\\s+)?ID\\s*[:#Nº°n.]*\\s*\\d+\\s*[)\\]]", "")
                .replaceAll("(?i),?\\s*\\bID\\s*[:#Nº°n.]*\\s*\\d+\\b", "")
                .replaceAll("[ \\t]{2,}", " ");
    }

    /** Objeto de trabajo temporal; se convierte a ResultadoRuta antes de finalizar la transacción. */
    private static class CursoPuntuado {
        private final Curso curso;
        private final double puntaje;
        private final String justificacion;
        private CursoPuntuado(Curso curso, double puntaje, String justificacion) {
            this.curso = curso;
            this.puntaje = puntaje;
            this.justificacion = justificacion;
        }
        private double getPuntaje() { return puntaje; }
    }

    /** Datos leídos en la primera transacción y usados después de cerrarla. */
    private static class Preparacion {
        private final Persona persona;
        private final List<CursoPuntuado> candidatos;
        private final List<CursoPuntuado> base;
        private final List<String> sectoresBase;
        private final String contexto;
        private final List<String> datosCiudad;

        private Preparacion(Persona persona, List<CursoPuntuado> candidatos, List<CursoPuntuado> base,
                            List<String> sectoresBase, String contexto, List<String> datosCiudad) {
            this.datosCiudad = datosCiudad;
            this.persona = persona;
            this.candidatos = candidatos;
            this.base = base;
            this.sectoresBase = sectoresBase;
            this.contexto = contexto;
        }
    }

    /** Resultado interno que mantiene visible si Gemini realmente realizó el análisis. */
    private static class AnalisisGenerado {
        private final List<CursoPuntuado> cursos;
        private final List<String> sectores;
        private final String plan;
        private final Motor modo;
        private final String advertencia;
        /** Modelo que generó el análisis cuando no es el de Gemini (por ejemplo, el de Groq); null = el de Gemini. */
        private String modelo;

        private AnalisisGenerado(List<CursoPuntuado> cursos, List<String> sectores,
                                 String plan, Motor modo, String advertencia) {
            this.cursos = cursos;
            this.sectores = sectores;
            this.plan = plan;
            this.modo = modo;
            this.advertencia = advertencia;
        }
    }
}
