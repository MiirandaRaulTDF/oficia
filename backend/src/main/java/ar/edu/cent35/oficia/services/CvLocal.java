package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.AsistenteDTO.CvRespuesta;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.Marca;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.SeccionCv;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Análisis de CV por reglas, sin IA: detecta secciones, mide largo, busca logros con números y compara con palabras
 * clave del rubro. Sirve de respaldo cuando la IA no responde y también completa lo que detecta la IA (las secciones).
 * Trabaja sólo en memoria: el texto nunca se guarda.
 */
final class CvLocal {
    private CvLocal() { }

    static final Pattern CORREO = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+");
    private static final Pattern NUMERO_LARGO = Pattern.compile("(?<![\\d])\\+?\\d[\\d\\s().-]{6,}\\d(?![\\d])");
    private static final Pattern DNI = Pattern.compile("\\b\\d{1,2}\\.\\d{3}\\.\\d{3}\\b");
    private static final Pattern LOGRO = Pattern.compile(
            "\\b\\d+([.,]\\d+)?\\s?(%|clientes|personas|ventas|unidades|anos|meses|pedidos|mesas|equipos|alumnos|pacientes|proyectos)");
    private static final Pattern VERBO = Pattern.compile(
            "\\b(organice|organizacion de|coordine|atendi|vendi|gestione|implemente|desarrolle|repare|prepare|capacite|"
                    + "controle|elabore|supervise|colabore|mejore|redacte|instale|operaba|atendia|encargado de|a cargo de)\\b");

    private static final Map<String, String[]> SECCIONES = new LinkedHashMap<>();
    static {
        SECCIONES.put("Perfil u objetivo", new String[]{"perfil", "objetivo", "resumen", "sobre mi", "presentacion"});
        SECCIONES.put("Experiencia", new String[]{"experiencia", "trabajos", "empleos", "antecedentes laborales", "pasantia", "practicas"});
        SECCIONES.put("Educación", new String[]{"educacion", "estudios", "formacion", "secundario", "terciario", "universidad", "titulo", "cursos"});
        SECCIONES.put("Habilidades", new String[]{"habilidades", "competencias", "conocimientos", "herramientas", "aptitudes"});
        SECCIONES.put("Idiomas", new String[]{"idioma", "ingles", "portugues"});
    }

    private static final String[] PALABRAS_GENERALES = {"trabajo en equipo", "comunicación", "responsabilidad", "puntualidad",
            "organización", "resolución de problemas", "aprendizaje rápido", "atención al cliente"};

    /** Reemplaza correos, teléfonos y DNI por marcas antes de mandar el texto a una IA externa. */
    static String ocultarDatosPersonales(String texto) {
        if (texto == null) return "";
        String sinCorreos = CORREO.matcher(texto).replaceAll("[correo]");
        sinCorreos = DNI.matcher(sinCorreos).replaceAll("[documento]");
        Matcher m = NUMERO_LARGO.matcher(sinCorreos);
        StringBuffer salida = new StringBuffer();
        while (m.find()) {
            long digitos = m.group().chars().filter(Character::isDigit).count();
            // Un rango de años ("2019 - 2021") tiene 8 dígitos: sólo se oculta lo que parece un teléfono (9 o más).
            m.appendReplacement(salida, digitos >= 9 ? "[teléfono]" : Matcher.quoteReplacement(m.group()));
        }
        m.appendTail(salida);
        return salida.toString();
    }

    static boolean tieneContacto(String texto) {
        if (CORREO.matcher(texto).find()) return true;
        Matcher m = NUMERO_LARGO.matcher(texto);
        while (m.find()) {
            if (m.group().chars().filter(Character::isDigit).count() >= 9) return true;
        }
        return false;
    }

    static List<SeccionCv> secciones(String texto) {
        String norm = EntrevistaLocal.normalizar(texto);
        List<SeccionCv> lista = new ArrayList<>();
        lista.add(new SeccionCv("Datos de contacto", tieneContacto(texto)));
        for (Map.Entry<String, String[]> e : SECCIONES.entrySet()) {
            boolean presente = false;
            for (String clave : e.getValue()) {
                if (norm.contains(clave)) { presente = true; break; }
            }
            lista.add(new SeccionCv(e.getKey(), presente));
        }
        return lista;
    }

    private static boolean tiene(List<SeccionCv> secciones, String nombre) {
        for (SeccionCv s : secciones) if (s.getNombre().equals(nombre)) return s.isPresente();
        return false;
    }

    static String[] palabrasDelRubro(Rubros.Rubro rubro) {
        return rubro == null ? PALABRAS_GENERALES : rubro.palabrasCv;
    }

    /** Palabras clave del rubro que aparecen (detectadas) y las que no (sugeridas); como máximo 6 sugeridas. */
    static void palabrasClave(String texto, Rubros.Rubro rubro, List<String> detectadas, List<String> sugeridas) {
        String norm = EntrevistaLocal.normalizar(texto);
        for (String palabra : palabrasDelRubro(rubro)) {
            if (norm.contains(EntrevistaLocal.normalizar(palabra))) detectadas.add(palabra);
            else if (sugeridas.size() < 6) sugeridas.add(palabra);
        }
    }

    private static final java.util.Set<String> SIN_VALOR = new java.util.HashSet<>(java.util.Arrays.asList(
            "para", "como", "pero", "sobre", "entre", "desde", "hasta", "este", "esta", "estos", "estas", "tambien", "donde", "cuando",
            "buscamos", "busca", "buscar", "empresa", "persona", "personas", "puesto", "trabajo", "trabajar", "requisitos", "ofrecemos",
            "incorporar", "incorporamos", "interesados", "postulantes", "postularse", "contamos", "tener", "tenes", "tendra", "deseable",
            "excluyente", "requiere", "requieren", "requisito", "minimo", "minima", "experiencia", "conocimientos", "capacidad", "ambos", "otros", "otras", "cada", "todo", "toda",
            "todos", "todas", "mismo", "misma", "segun", "ademas", "dentro", "durante", "mediante", "nuestro", "nuestra", "nuestros", "tareas",
            "funciones", "responsable", "horario", "lunes", "viernes", "zona", "grande", "tierra", "fuego", "enviar", "cuyo", "cual", "sera", "serán"));

    /**
     * Compara los términos que más se repiten en el aviso con el CV. Devuelve el porcentaje que aparece y, en
     * {@code faltantes}, los que no (hasta 8). Se comparan por la raíz de la palabra, para que "clientes" cuente como "cliente".
     */
    static Integer coincidenciaConAviso(String texto, String aviso, List<String> faltantes) {
        String normAviso = EntrevistaLocal.normalizar(aviso);
        if (normAviso.isEmpty()) return null;
        // Para mostrar cada término como lo escribió el aviso (con tildes), se recuerda la primera forma original.
        Map<String, String> original = new LinkedHashMap<>();
        for (String token : aviso.split("[^\\p{L}\\p{N}]+")) {
            original.putIfAbsent(EntrevistaLocal.normalizar(token), token.toLowerCase(java.util.Locale.ROOT));
        }
        Map<String, Integer> frecuencia = new LinkedHashMap<>();
        for (String palabra : normAviso.split(" ")) {
            if (palabra.length() < 5 || SIN_VALOR.contains(palabra) || palabra.matches("\\d+.*")) continue;
            frecuencia.merge(palabra, 1, Integer::sum);
        }
        List<Map.Entry<String, Integer>> orden = new ArrayList<>(frecuencia.entrySet());
        // Estable: ante igual frecuencia queda primero la que apareció antes en el aviso.
        orden.sort((x, y) -> y.getValue() - x.getValue());
        List<String> terminos = new ArrayList<>();
        for (Map.Entry<String, Integer> e : orden) if (terminos.size() < 15) terminos.add(e.getKey());
        if (terminos.isEmpty()) return null;
        String normCv = EntrevistaLocal.normalizar(texto);
        int presentes = 0;
        for (String termino : terminos) {
            String raiz = termino.substring(0, Math.min(termino.length(), 6));
            if (normCv.contains(raiz)) presentes++;
            else if (faltantes.size() < 8) faltantes.add(original.getOrDefault(termino, termino));
        }
        return Math.round(presentes * 100f / terminos.size());
    }

    /** Recomendaciones de formato para los filtros automáticos (ATS) y para enviar el CV. */
    static List<String> formato() {
        return java.util.Collections.unmodifiableList(java.util.Arrays.asList(
                "Usá un diseño simple, de una sola columna y sin tablas ni gráficos: los filtros automáticos leen mal los diseños complejos.",
                "Títulos de sección estándar: Experiencia, Formación, Habilidades.",
                "Una página (dos como máximo) y guardalo en PDF, salvo que el aviso pida otro formato.",
                "Usá los mismos términos que aparecen en el aviso, sin inventar experiencia que no tenés.",
                "Al enviarlo por correo, poné en el asunto el puesto al que te postulás y usá un correo formal."));
    }

    // ---------- Resaltado del CV ----------

    private static final Pattern CLICHE = Pattern.compile(
            "\\b(soy una persona \\p{L}+|persona (responsable|seria|proactiva|dinamica|comprometida|honesta)|proactiv[oa]s?|dinamic[oa]s?"
                    + "|buena predisposicion|buen[a]? trabajador(a)?|capacidad de trabajo en equipo|facilidad de palabra|excelente presencia"
                    + "|con ganas de aprender|ganas de crecer)\\b");
    private static final Pattern DATO_PERSONAL = Pattern.compile(
            "\\bdni[ \\t]*(n[o°º.]*)?[ \\t]*:?[ \\t]*[\\d.]{7,10}|\\bestado civil[ \\t]*:?[ \\t]*\\p{L}*|\\bfecha de nacimiento[ \\t]*:?[ \\t]*[\\d/.-]*"
                    + "|\\b(soltero|soltera|casado|casada|divorciado|divorciada)\\b|\\b\\d{1,2}\\.\\d{3}\\.\\d{3}\\b");
    private static final int MAXIMO_MARCAS = 40;

    /** Minúsculas y sin tildes, pero con el mismo largo que el original: así las posiciones coinciden con el texto mostrado. */
    static String mismoLargo(String texto) {
        StringBuilder sb = new StringBuilder(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            String c = java.text.Normalizer.normalize(String.valueOf(texto.charAt(i)), java.text.Normalizer.Form.NFD);
            sb.append(Character.toLowerCase(c.charAt(0)));
        }
        return sb.toString();
    }

    /** Agrega la marca sólo si no pisa otra ya aceptada, y la deja dentro del texto. */
    private static void agregar(List<Marca> marcas, Marca m, int largo) {
        if (m.getDesde() < 0 || m.getHasta() > largo || m.getHasta() <= m.getDesde() || marcas.size() >= MAXIMO_MARCAS) return;
        for (Marca otra : marcas) {
            if (m.getDesde() < otra.getHasta() && otra.getDesde() < m.getHasta()) return;
        }
        marcas.add(m);
    }

    private static void buscar(List<Marca> marcas, Pattern patron, String plano, String tipo, String motivo, int tope) {
        Matcher m = patron.matcher(plano);
        int puestas = 0;
        while (m.find() && puestas < tope) {
            int antes = marcas.size();
            agregar(marcas, new Marca(m.start(), m.end(), tipo, motivo), plano.length());
            if (marcas.size() > antes) puestas++;
        }
    }

    /**
     * Fragmentos del CV para resaltar. Parte de las observaciones que ya validó la IA (si hay) y suma las que detectan
     * las reglas: datos personales a quitar, frases genéricas, logros con números, verbos de acción y palabras del rubro.
     * Nunca se superponen y todas apuntan a posiciones del {@code texto} recibido.
     */
    static List<Marca> marcar(String texto, List<String> palabrasDetectadas, List<Marca> deIa) {
        List<Marca> marcas = new ArrayList<>();
        if (texto == null || texto.isEmpty()) return marcas;
        String plano = mismoLargo(texto);
        if (deIa != null) for (Marca m : deIa) agregar(marcas, m, texto.length());
        buscar(marcas, DATO_PERSONAL, plano, Marca.SACAR, "Dato personal que conviene sacar: ocupa lugar y puede generar sesgos.", 6);
        buscar(marcas, CLICHE, plano, Marca.MEJORAR, "Frase genérica: cambiala por algo concreto que hayas hecho.", 6);
        buscar(marcas, LOGRO, plano, Marca.FUERTE, "Logro con números: da credibilidad a lo que contás.", 4);
        buscar(marcas, VERBO, plano, Marca.FUERTE, "Verbo de acción: cuenta lo que hiciste.", 6);
        if (palabrasDetectadas != null) {
            int puestas = 0;
            for (String palabra : palabrasDetectadas) {
                if (puestas >= 6) break;
                String clave = mismoLargo(palabra);
                int i = plano.indexOf(clave);
                if (i < 0) continue;
                int antes = marcas.size();
                agregar(marcas, new Marca(i, i + clave.length(), Marca.FUERTE, "Palabra clave del rubro: ayuda con los filtros automáticos."), plano.length());
                if (marcas.size() > antes) puestas++;
            }
        }
        marcas.sort((a, b) -> Integer.compare(a.getDesde(), b.getDesde()));
        return marcas;
    }

    static int palabras(String texto) {
        String t = texto == null ? "" : texto.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    /** Análisis completo por reglas; el puntaje suma hasta 100. */
    static CvRespuesta analizar(String texto, String puesto, String codigoRubro, String aviso) {
        Rubros.Rubro rubro = Rubros.resolver(codigoRubro, puesto);
        String norm = EntrevistaLocal.normalizar(texto);
        List<SeccionCv> secciones = secciones(texto);
        int cantidad = palabras(texto);
        int logros = 0;
        Matcher ml = LOGRO.matcher(norm);
        while (ml.find()) logros++;
        int verbos = 0;
        Matcher mv = VERBO.matcher(norm);
        while (mv.find()) verbos++;

        int puntaje = 0;
        if (tiene(secciones, "Datos de contacto")) puntaje += 15;
        if (tiene(secciones, "Perfil u objetivo")) puntaje += 10;
        if (tiene(secciones, "Experiencia")) puntaje += 20;
        if (tiene(secciones, "Educación")) puntaje += 15;
        if (tiene(secciones, "Habilidades")) puntaje += 15;
        if (cantidad >= 120 && cantidad <= 600) puntaje += 10;
        else if ((cantidad >= 60 && cantidad < 120) || (cantidad > 600 && cantidad <= 900)) puntaje += 5;
        if (logros >= 1) puntaje += 8;
        if (verbos >= 3) puntaje += 7;

        List<String> fortalezas = new ArrayList<>();
        List<String> mejoras = new ArrayList<>();
        if (tiene(secciones, "Datos de contacto")) fortalezas.add("Incluye una forma de contacto, lo primero que busca quien lo lee.");
        else mejoras.add("Agregá un correo y un teléfono de contacto al principio.");
        if (tiene(secciones, "Perfil u objetivo")) fortalezas.add("Tiene un perfil u objetivo que presenta quién sos en pocas líneas.");
        else mejoras.add("Sumá un perfil de dos o tres líneas arriba: quién sos y qué puesto buscás.");
        if (tiene(secciones, "Experiencia")) fortalezas.add("Cuenta la experiencia, que es la sección más leída.");
        else mejoras.add("Agregá una sección de experiencia. Si no tenés trabajos formales, sumá prácticas, voluntariados o changas con lo que hacías.");
        if (tiene(secciones, "Educación")) fortalezas.add("Muestra la formación y los estudios.");
        else mejoras.add("Agregá tu educación: secundario, cursos y capacitaciones, con el año.");
        if (tiene(secciones, "Habilidades")) fortalezas.add("Tiene una sección de habilidades.");
        else mejoras.add("Sumá una sección de habilidades con herramientas y capacidades concretas del puesto.");
        if (logros >= 1) fortalezas.add("Usa números para mostrar lo que lograste, lo que más destaca.");
        else mejoras.add("Sumá al menos un logro con números (por ejemplo, \"atendía 40 clientes por día\").");
        if (verbos < 3) mejoras.add("Empezá las tareas con verbos de acción: organicé, atendí, coordiné, preparé.");
        if (cantidad < 60) mejoras.add("Es muy corto: desarrollá un poco más tu experiencia y tus estudios.");
        if (cantidad > 600) mejoras.add("Es largo: lo ideal es una sola hoja. Dejá lo más reciente y lo más relacionado al puesto.");
        if (norm.contains("estado civil") || norm.matches(".*\\bdni\\b.*") || norm.contains("fecha de nacimiento") || norm.matches(".*\\b(soltero|soltera|casado|casada)\\b.*")) {
            mejoras.add("Podés sacar el estado civil, el DNI y la fecha de nacimiento: la mayoría de las guías lo desaconsejan porque ocupan lugar, exponen datos personales y pueden generar sesgos. Alcanza con teléfono, correo y localidad.");
        }

        CvRespuesta respuesta = new CvRespuesta();
        respuesta.setPuntaje(Math.min(100, puntaje));
        respuesta.setSecciones(secciones);
        respuesta.setFortalezas(fortalezas);
        respuesta.setMejoras(mejoras);
        List<String> detectadas = new ArrayList<>();
        List<String> sugeridas = new ArrayList<>();
        palabrasClave(texto, rubro, detectadas, sugeridas);
        respuesta.setPalabrasDetectadas(detectadas);
        respuesta.setPalabrasSugeridas(sugeridas);
        respuesta.setTexto(texto);
        respuesta.setMarcas(marcar(texto, detectadas, null));
        respuesta.setRubro(rubro == null ? null : rubro.nombre);
        respuesta.setConsejosRubro(rubro == null ? new ArrayList<>() : new ArrayList<>(rubro.consejosCv));
        List<String> faltanAviso = new ArrayList<>();
        respuesta.setCoincidencia(coincidenciaConAviso(texto, aviso, faltanAviso));
        respuesta.setFaltanAviso(faltanAviso);
        respuesta.setFormato(formato());
        if (respuesta.getCoincidencia() != null && respuesta.getCoincidencia() < 60) {
            mejoras.add("Tu CV coincide poco con el aviso: sumá, sólo si son ciertos, los términos que el aviso repite y que figuran más abajo.");
        }
        long presentes = secciones.stream().filter(SeccionCv::isPresente).count();
        respuesta.setResumen("Tu CV tiene " + presentes + " de " + secciones.size() + " secciones clave y " + cantidad
                + " palabras. " + (puntaje >= 70 ? "Está bien armado; ajustá los detalles que siguen."
                : puntaje >= 40 ? "Tiene una base; completá lo que falta para que destaque."
                : "Necesita más estructura; empezá por las secciones que faltan."));
        return respuesta;
    }
}
