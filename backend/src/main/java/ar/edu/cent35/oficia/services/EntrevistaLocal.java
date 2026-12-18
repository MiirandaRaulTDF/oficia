package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.AsistenteDTO.ItemDevolucion;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.Pregunta;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Pattern;

/**
 * Respaldo del simulador de entrevista cuando la IA no está disponible: un banco de preguntas por rubro
 * y una evaluación por reglas simples y explicables (largo, ejemplo concreto, acción propia, resultado).
 * No usa red ni base de datos: sólo texto de entrada y texto de salida, por eso es fácil de probar.
 */
final class EntrevistaLocal {
    private EntrevistaLocal() { }

    private static final Pattern EJEMPLO = Pattern.compile(
            "\\b(una vez|por ejemplo|cuando|en mi (trabajo|empleo)|en el (trabajo|colegio|local|taller|negocio)|el (ano|mes) pasado|en ese momento|trabaje en|me toco)\\b|\\d");
    private static final Pattern ACCION = Pattern.compile(
            "\\b(logre|organice|resolvi|ayude|atendi|prepare|coordine|participe|trabaje|propuse|decidi|hice|cumpli|"
                    + "me encargue|ordene|vendi|cobre|arme|repare|limpie|capacite|explique|avise|busque|pedi|ofreci)\\b");
    private static final Pattern RESULTADO = Pattern.compile(
            "\\b(resultado|gracias a|consegui|mejoro|mejore|finalmente|al final|aprendi|se resolvio|quedo|aumente|reduje|ahorre|agradecio|felicit)");
    private static final Pattern NEGATIVO = Pattern.compile(
            "\\b(no se|odio|me da igual|cualquier cosa|lo que sea|no me importa|no tengo ganas)\\b");

    private static final String[][] GENERALES = {
            {"Contame un poco sobre vos y por qué te interesa este puesto.",
                    "Quiere ver si podés presentarte en un minuto y conectar tu historia con el trabajo."},
            {"¿Qué te motiva a trabajar en este rubro?",
                    "Busca interés real y ganas de aprender, no sólo la necesidad de un ingreso."},
            {"Contame de una situación difícil en un trabajo, en el colegio o en un curso, y cómo la resolviste.",
                    "Quiere ver cómo actuás bajo presión: qué hiciste vos y qué resultado tuvo."},
            {"¿Cómo te llevás trabajando en equipo? Dame un ejemplo concreto.",
                    "Evalúa tu comunicación y si sabés cumplir tu parte y pedir ayuda."},
            {"¿Cuál dirías que es tu mayor fortaleza y qué te falta mejorar?",
                    "Busca autoconocimiento y honestidad, con un ejemplo que respalde lo que decís."},
            {"¿Qué horarios y días tenés disponibles y cómo te organizás para ser puntual?",
                    "Quiere confirmar disponibilidad real y compromiso con los horarios."},
            {"Si te piden algo que nunca hiciste, ¿qué hacés?",
                    "Evalúa actitud para aprender y si preguntás antes de equivocarte."}
    };

    /** Preguntas propias de cada rubro; la clave es una palabra que se busca dentro del puesto escrito. */
    private static final Map<String, String[][]> POR_RUBRO = new LinkedHashMap<>();
    static {
        POR_RUBRO.put("comercio", new String[][]{
                {"Un cliente se enoja porque no hay el producto que busca. ¿Qué le decís y qué hacés?",
                        "Mide paciencia, empatía y capacidad de ofrecer una alternativa."},
                {"¿Cómo manejarías la caja o el cobro para evitar errores con el vuelto?",
                        "Busca orden y cuidado con el dinero."},
                {"¿Cómo ofrecerías un producto a alguien que dice que sólo está mirando?",
                        "Evalúa tu trato y si sabés acercarte sin presionar."}});
        POR_RUBRO.put("gastronomia", new String[][]{
                {"Hay mucha gente, se retrasan los pedidos y un cliente reclama. ¿Qué hacés?",
                        "Mide cómo trabajás con presión y cómo te comunicás en el equipo."},
                {"¿Qué cuidados de higiene y manejo de alimentos tenés en cuenta?",
                        "Busca conocimiento de buenas prácticas, algo clave en gastronomía."},
                {"¿Cómo te organizás cuando tenés varias tareas a la vez en un horario pico?",
                        "Evalúa prioridades y rapidez sin perder calidad."}});
        POR_RUBRO.put("industria", new String[][]{
                {"¿Qué medidas de seguridad e higiene tomás cuando trabajás con máquinas o herramientas?",
                        "La seguridad es prioridad en planta; busca que la tengas incorporada."},
                {"Si ves que una pieza sale con un defecto, ¿qué hacés?",
                        "Mide responsabilidad con la calidad y si avisás a tiempo."},
                {"¿Cómo te adaptás a trabajar por turnos y con tareas repetitivas?",
                        "Evalúa constancia y disponibilidad para los turnos rotativos."}});
        POR_RUBRO.put("administracion", new String[][]{
                {"¿Qué herramientas de oficina usás (planillas, procesadores de texto, correo) y para qué?",
                        "Busca manejo práctico de las herramientas básicas."},
                {"Si tenés varias tareas urgentes a la vez, ¿cómo decidís por cuál empezar?",
                        "Evalúa organización y criterio para priorizar."},
                {"¿Qué hacés si detectás un error en un documento que ya enviaste?",
                        "Mide honestidad y capacidad de corregir rápido."}});
        POR_RUBRO.put("construccion", new String[][]{
                {"¿Qué medidas de seguridad tomás en una obra o en un trabajo en altura?",
                        "Busca conciencia del riesgo y uso de elementos de protección."},
                {"Si el trabajo que te pidieron no se puede hacer como lo indicaron, ¿qué hacés?",
                        "Evalúa criterio técnico y si consultás antes de improvisar."},
                {"Contame un trabajo manual que hayas hecho de principio a fin.",
                        "Quiere un ejemplo concreto de tu experiencia práctica."}});
        POR_RUBRO.put("tecnologia", new String[][]{
                {"Contame de un problema técnico que tuviste que resolver y cómo lo encaraste.",
                        "Mide tu método para resolver problemas, no sólo el resultado."},
                {"¿Cómo le explicarías un problema técnico a alguien que no sabe del tema?",
                        "Evalúa comunicación clara, clave en soporte y trabajo con clientes."},
                {"¿Cómo hacés para aprender una herramienta nueva rápido?",
                        "Busca autonomía y hábito de aprender."}});
    }
    private static final String[][] GENERICAS_PUESTO = {
            {"¿Qué tareas imaginás que tendrías en este puesto y cuáles te sentís listo o lista para hacer ya?",
                    "Quiere ver si entendés el trabajo y si tus expectativas son realistas."},
            {"¿Qué cosas harías en tu primera semana para aprender el trabajo?",
                    "Evalúa iniciativa y capacidad de adaptarte."},
            {"¿Qué te gustaría saber de nosotros antes de empezar?",
                    "Preguntar bien muestra interés; siempre conviene llevar una pregunta preparada."}};

    /** Arma 5 preguntas: presentación, motivación, una del rubro, una de equipo o conflicto y una de cierre. */
    static List<Pregunta> preguntas(String puesto, String codigoRubro, Random azar) {
        Rubros.Rubro rubro = Rubros.resolver(codigoRubro, puesto);
        String[][] delRubro = rubro == null ? null : POR_RUBRO.get(rubro.codigo);
        String[][] rubroElegido = delRubro != null ? delRubro : GENERICAS_PUESTO;
        List<String[]> elegidas = new ArrayList<>();
        elegidas.add(GENERALES[0]);
        elegidas.add(GENERALES[1]);
        elegidas.add(uno(rubroElegido, azar));
        elegidas.add(azar.nextBoolean() ? GENERALES[2] : GENERALES[3]);
        String[][] cierre = {GENERALES[4], GENERALES[5], GENERALES[6]};
        elegidas.add(uno(cierre, azar));
        List<Pregunta> resultado = new ArrayList<>();
        for (int i = 0; i < elegidas.size(); i++) {
            resultado.add(new Pregunta(i + 1, elegidas.get(i)[0], elegidas.get(i)[1]));
        }
        return resultado;
    }

    private static String[] uno(String[][] opciones, Random azar) {
        return opciones[azar.nextInt(opciones.length)];
    }

    /** Evalúa una respuesta con reglas visibles; devuelve un puntaje de 1 a 5 (0 si no respondió). */
    static ItemDevolucion evaluar(String pregunta, String respuesta) {
        String texto = normalizar(respuesta);
        int palabras = texto.isEmpty() ? 0 : texto.split("\\s+").length;
        if (palabras == 0) {
            return new ItemDevolucion(pregunta, 0, null, "Saltaste esta pregunta. Practicala igual: ensayar en voz alta ayuda mucho.", null);
        }
        if (palabras < 6) {
            return new ItemDevolucion(pregunta, 1, "Respondiste la pregunta.",
                    "Fue muy breve. Apuntá a 3 o 4 oraciones con un ejemplo real y qué hiciste vos.", null);
        }
        boolean largo = palabras >= 25;
        boolean exceso = palabras > 180;
        boolean ejemplo = EJEMPLO.matcher(texto).find();
        boolean accion = ACCION.matcher(texto).find();
        boolean resultado = RESULTADO.matcher(texto).find();
        boolean negativo = NEGATIVO.matcher(texto).find();

        int puntaje = 1 + (largo ? 1 : 0) + (ejemplo ? 1 : 0) + (accion ? 1 : 0) + (resultado ? 1 : 0);
        if (negativo) puntaje = Math.max(1, puntaje - 1);

        List<String> bien = new ArrayList<>();
        if (ejemplo) bien.add("Contaste un caso concreto, eso da credibilidad.");
        if (accion) bien.add("Dijiste qué hiciste vos, no sólo qué hizo el equipo.");
        if (resultado) bien.add("Mostraste qué se logró con lo que hiciste.");
        if (largo && !exceso) bien.add("Tu respuesta tiene un largo adecuado.");
        if (bien.isEmpty()) bien.add("Respondiste la pregunta; ahora hay que darle más detalle.");

        List<String> mejorar = new ArrayList<>();
        if (negativo) mejorar.add("Evitá frases como \"no sé\" o \"lo que sea\": mostrá interés por el puesto.");
        if (!ejemplo) mejorar.add("Sumá un ejemplo real: una situación puntual en la que te tocó hacerlo.");
        if (!accion) mejorar.add("Explicá qué hiciste vos, en primera persona.");
        if (!resultado) mejorar.add("Cerrá con el resultado: qué cambió gracias a lo que hiciste.");
        if (!largo) mejorar.add("Desarrollala un poco más: apuntá a 3 o 4 oraciones.");
        if (exceso) mejorar.add("Intentá resumirla: lo ideal es que se pueda decir en un minuto.");
        if (mejorar.isEmpty()) mejorar.add("Muy buena base. Practicala en voz alta para decirla con seguridad.");

        return new ItemDevolucion(pregunta, puntaje, String.join(" ", bien.subList(0, Math.min(2, bien.size()))),
                String.join(" ", mejorar.subList(0, Math.min(2, mejorar.size()))), null);
    }

    /** Promedia sólo las respondidas y lo pasa a una escala de 0 a 100. */
    static int puntajeGeneral(List<ItemDevolucion> items) {
        int suma = 0, cantidad = 0;
        for (ItemDevolucion item : items) {
            if (item.getPuntaje() > 0) { suma += item.getPuntaje(); cantidad++; }
        }
        return cantidad == 0 ? 0 : Math.round(suma * 100f / (cantidad * 5));
    }

    static String nivel(int puntaje) {
        if (puntaje < 40) return "Hay mucho para practicar";
        if (puntaje < 70) return "Buen punto de partida";
        return "Muy buena preparación";
    }

    static List<String> consejos(List<ItemDevolucion> items) {
        List<String> consejos = new ArrayList<>(Arrays.asList(
                "Armá cada respuesta en cuatro pasos: situación, qué tenías que hacer, qué hiciste vos y qué resultó.",
                "Llevá preparada una pregunta para hacerle a quien te entrevista; demuestra interés.",
                "Llegá unos diez minutos antes y llevá el CV impreso."));
        long cortas = items.stream().filter(i -> i.getPuntaje() == 1).count();
        if (cortas > 0) consejos.add(0, "Varias respuestas quedaron muy cortas: ensayá en voz alta hasta llegar a casi un minuto por respuesta.");
        return Collections.unmodifiableList(consejos);
    }

    /** Minúsculas, sin tildes y con espacios simples, para que las reglas no dependan de cómo escribió la persona. */
    static String normalizar(String texto) {
        if (texto == null) return "";
        String sinTildes = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return sinTildes.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9ñ%\\s]", " ").replaceAll("\\s+", " ").trim();
    }
}
