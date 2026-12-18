package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.AsistenteDTO.SeccionCv;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Controles de sentido común para lo que escribe la persona: puesto, respuestas de la entrevista y texto del CV.
 * Son reglas locales y baratas que frenan el texto sin sentido (teclazos como "asdfgh", letras repetidas, sólo
 * números) antes de gastar una consulta de IA. No pueden saber si una palabra real es o no un trabajo: eso
 * lo valida además la IA cuando está disponible.
 */
final class Sentido {
    private Sentido() { }

    static final String MENSAJE_OFENSIVO = "Ese nombre no corresponde a un puesto de trabajo. Escribí el nombre de un puesto real, por ejemplo: cajero, auxiliar administrativo o mozo.";
    static final String MENSAJE_PUESTO = "Escribí el nombre de un puesto de trabajo real, por ejemplo: cajero, auxiliar administrativo o mozo.";

    private static final Pattern PALABRA = Pattern.compile("\\p{L}+");
    private static final Pattern PUESTO_PERMITIDO = Pattern.compile("^[\\p{L}\\p{N} .,/&()+'’°ªº-]+$");
    private static final Pattern TECLADO = Pattern.compile("asdf|sdfg|dfgh|fghj|ghjk|hjkl|qwer|wert|erty|rtyu|zxcv|xcvb|cvbn|wasd|lkjh|kjhg");
    private static final Pattern SIN_VOCAL_CONSECUTIVAS = Pattern.compile("[^aeiouy\\P{L}]{5,}");
    private static final Pattern LETRA_REPETIDA = Pattern.compile("(\\p{L})\\1\\1");
    private static final Pattern UNIDAD_TRIPLE = Pattern.compile("(\\p{L}{2,3})\\1\\1");
    private static final Pattern SILABA_REPETIDA = Pattern.compile("^(\\p{L}{2,3})\\1+$");
    private static final Pattern LETRAS_ALARGADAS = Pattern.compile("(\\p{L})\\1{2,}");
    private static final Pattern ANIO = Pattern.compile("\\b(19[6-9]\\d|20[0-3]\\d)\\b");

    /** Minúsculas y sin tildes; conserva la ñ como n. */
    static String base(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    /** Siglas y términos técnicos sin vocales o muy cortos que son válidos aunque se escriban en minúscula. */
    private static final Set<String> SIGLAS = new HashSet<>(java.util.Arrays.asList(
            "sql", "php", "erp", "crm", "cnc", "plc", "www", "pdf", "cad", "css", "xml", "ftp", "vpn", "lan", "wan", "tcp", "dns",
            "ssd", "hdd", "gps", "mig", "tig", "mag", "pvc", "dvr", "cctv", "html", "http", "json", "sap"));

    /** Palabra de 3 letras o más que no puede ser una palabra real del español. */
    static boolean palabraIlegible(String palabra) {
        String p = base(palabra);
        if (p.length() < 3 || SIGLAS.contains(p)) return false;
        if (!p.matches(".*[aeiouy].*")) return true;
        if (p.length() < 4) return false;
        return !p.matches(".*[^aeiouy].*")
                || SIN_VOCAL_CONSECUTIVAS.matcher(p).find()
                || LETRA_REPETIDA.matcher(p).find()
                || TECLADO.matcher(p).find()
                || UNIDAD_TRIPLE.matcher(p).find()
                || (p.length() >= 6 && SILABA_REPETIDA.matcher(p).matches());
    }

    /** Palabras de 3 letras o más, sin las siglas en mayúsculas (SQL, CRM, DNI), que son válidas aunque no tengan vocales. */
    private static int[] contar(String texto) {
        int total = 0, ilegibles = 0;
        Set<String> distintas = new HashSet<>();
        Matcher m = PALABRA.matcher(texto);
        while (m.find()) {
            String w = m.group();
            if (w.length() < 3 || w.equals(w.toUpperCase(Locale.ROOT))) continue;
            total++;
            distintas.add(base(w));
            if (palabraIlegible(w)) ilegibles++;
        }
        return new int[]{total, ilegibles, distintas.size()};
    }

    /** true si el texto es un teclazo, está lleno de palabras imposibles, repite una sola palabra o casi no tiene letras. */
    static boolean sinSentido(String texto) {
        if (texto == null) return true;
        String t = texto.trim();
        long letras = t.chars().filter(Character::isLetter).count();
        long visibles = t.chars().filter(c -> !Character.isWhitespace(c)).count();
        if (letras == 0 || letras * 2 < visibles) return true;
        int[] c = contar(t);
        int total = c[0], ilegibles = c[1], distintas = c[2];
        if (total == 0) return false; // "no", "sí", "ok": respuestas cortas pero válidas
        if (total >= 4 && distintas == 1) return true;
        if (total <= 3) return ilegibles > 0;
        return ilegibles * 100 >= total * 40;
    }

    /** Insultos y groserías frecuentes (sin tildes y en minúscula). Se comparan palabra por palabra, no por fragmentos. */
    private static final Set<String> OFENSIVAS = new HashSet<>(java.util.Arrays.asList(
            "mierda", "puta", "puto", "putas", "putos", "putita", "putito", "pelotudo", "pelotuda", "boludo", "boluda", "forro", "forra",
            "concha", "conchudo", "conchuda", "verga", "pija", "pijas", "poronga", "pete", "culo", "culos", "cagon", "cagona", "sorete",
            "idiota", "imbecil", "estupido", "estupida", "tarado", "tarada", "mogolico", "mogolica", "trolo", "trola", "garca", "pajero",
            "pajera", "chupapija", "hdp", "ctm", "lpm", "hijoputa", "hijodeputa", "pene", "vagina", "teta", "tetas", "porno", "nazi"));

    /** Cambia números y símbolos usados para disfrazar letras (p0ta, m1erda) y achica las letras alargadas (putaaa). */
    private static String sinDisfraz(String texto) {
        String t = base(texto)
                .replace('0', 'o').replace('1', 'i').replace('3', 'e').replace('4', 'a').replace('5', 's').replace('7', 't')
                .replace('@', 'a').replace('$', 's');
        return LETRAS_ALARGADAS.matcher(t).replaceAll("$1");
    }

    /** true si el texto tiene alguna grosería o insulto como palabra completa. */
    static boolean ofensivo(String texto) {
        if (texto == null) return false;
        Matcher m = PALABRA.matcher(sinDisfraz(texto));
        while (m.find()) if (OFENSIVAS.contains(m.group())) return true;
        return false;
    }

    /** Mensaje de error si el puesto no es plausible; null si está bien. */
    static String errorPuesto(String puesto) {
        if (puesto == null || puesto.isEmpty()) return "Indicá el puesto para el que querés practicar.";
        if (ofensivo(puesto)) return MENSAJE_OFENSIVO;
        if (!PUESTO_PERMITIDO.matcher(puesto).matches()) return "El puesto tiene caracteres que no corresponden. " + MENSAJE_PUESTO;
        long letras = puesto.chars().filter(Character::isLetter).count();
        if (letras < 3 || sinSentido(puesto)) return MENSAJE_PUESTO;
        return null;
    }

    /** Mensaje de error si el texto no parece un CV; null si lo parece. */
    static String motivoNoEsCv(String texto) {
        if (sinSentido(texto)) {
            return "El texto no parece un CV: tiene muchas palabras que no se entienden. Revisá que hayas subido el CV correcto.";
        }
        int senales = 0;
        for (SeccionCv s : CvLocal.secciones(texto)) if (s.isPresente()) senales++;
        if (ANIO.matcher(texto).find()) senales++;
        if (senales < 2) {
            return "No parece un CV: no encontramos secciones (experiencia, estudios, habilidades), datos de contacto ni fechas. "
                    + "Subí tu CV completo.";
        }
        return null;
    }
}
