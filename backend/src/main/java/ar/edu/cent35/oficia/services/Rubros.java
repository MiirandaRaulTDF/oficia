package ar.edu.cent35.oficia.services;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Rubros de trabajo que reconocen las herramientas de práctica. Cada uno guarda cómo suele ser el proceso de selección,
 * qué conviene destacar en el CV y qué palabras buscan los filtros. Son orientaciones generales sacadas de guías de
 * empleo y de relatos de candidatos en Argentina: cada empresa puede hacerlo distinto, y la interfaz lo aclara.
 */
final class Rubros {
    private Rubros() { }

    static final class Rubro {
        final String codigo;
        final String nombre;
        /** Partes de palabra que, dentro del puesto escrito, indican este rubro. */
        final String[] claves;
        final List<String> proceso;
        final List<String> consejosCv;
        final String[] palabrasCv;

        Rubro(String codigo, String nombre, String[] claves, String[] proceso, String[] consejosCv, String[] palabrasCv) {
            this.codigo = codigo; this.nombre = nombre; this.claves = claves;
            this.proceso = Collections.unmodifiableList(java.util.Arrays.asList(proceso));
            this.consejosCv = Collections.unmodifiableList(java.util.Arrays.asList(consejosCv));
            this.palabrasCv = palabrasCv;
        }
    }

    static final List<Rubro> TODOS;
    static {
        List<Rubro> lista = new ArrayList<>();
        lista.add(new Rubro("comercio", "Comercio y atención al cliente",
                new String[]{"atencion", "cliente", "vendedor", "venta", "comercio", "cajer", "mostrador", "repositor", "supermerc", "kiosco", "local"},
                new String[]{"Suele empezar con una entrevista breve con RR.HH. o con el encargado del local.",
                        "En cadenas grandes puede sumarse un examen psicotécnico.",
                        "Preguntan por la disponibilidad horaria (turnos, fines de semana y feriados), la atención al cliente y cómo manejás la presión en horas pico."},
                new String[]{"Destacá la atención al cliente, el manejo de caja o de stock y tu disponibilidad horaria.",
                        "Si no tenés experiencia formal, sumá changas, emprendimientos o ayuda en un negocio familiar."},
                new String[]{"atención al cliente", "ventas", "caja", "comunicación", "trabajo en equipo", "stock", "facturación", "resolución de problemas"}));
        lista.add(new Rubro("gastronomia", "Gastronomía, hotelería y turismo",
                new String[]{"cocin", "gastronom", "mozo", "moza", "camarer", "bar", "restaur", "pizz", "panader", "hotel", "turism", "hosteler", "cafe"},
                new String[]{"Es posible que te propongan una prueba de trabajo: hacer la tarea durante un rato en el lugar.",
                        "Miran el trato con la gente, la presencia y la rapidez en los horarios pico.",
                        "Preguntan por la disponibilidad para turnos, fines de semana y temporada alta."},
                new String[]{"Indicá tu disponibilidad para turnos, fines de semana y temporada.",
                        "Si lo tenés, mencioná el carnet de manipulación de alimentos y los cursos de cocina o atención."},
                new String[]{"manipulación de alimentos", "atención al cliente", "trabajo en equipo", "higiene", "rapidez", "organización", "caja"}));
        lista.add(new Rubro("industria", "Industria y fábrica",
                new String[]{"fabrica", "industri", "operari", "electron", "produccion", "planta", "montaje", "ensambl", "linea", "metalurg", "textil", "calidad", "deposito", "logistica"},
                new String[]{"Suele tener varias etapas: entrevista con RR.HH. o una consultora, entrevista con el jefe del sector y, a veces, una entrevista grupal.",
                        "Puede incluir una prueba técnica o práctica del oficio.",
                        "Es habitual un examen psicotécnico y un examen preocupacional (psicofísico) antes de ingresar.",
                        "Pueden pedirte el analítico del secundario junto con el CV."},
                new String[]{"Indicá tu disponibilidad para turnos rotativos y tu formación técnica o secundario técnico.",
                        "Mencioná cursos de seguridad e higiene, manejo de herramientas, lectura de planos o instrumentos."},
                new String[]{"seguridad e higiene", "control de calidad", "trabajo en equipo", "turnos rotativos", "ensamblado", "lectura de planos", "herramientas"}));
        lista.add(new Rubro("administracion", "Administración y oficina",
                new String[]{"administr", "oficina", "secretar", "recepcion", "contab", "auxiliar", "compras", "facturacion", "rrhh"},
                new String[]{"Suele haber una entrevista con RR.HH. y otra con quien sería tu jefe o jefa.",
                        "Según el puesto, pueden hacerte una prueba de herramientas, como planillas de cálculo, o de redacción.",
                        "Preguntan por tu organización, el manejo de documentación y el trato con clientes o proveedores."},
                new String[]{"Detallá qué programas manejás (planillas, procesador de texto, correo) y con qué nivel.",
                        "Mostrá orden y precisión con logros concretos, por ejemplo \"archivé y actualicé 300 legajos\"."},
                new String[]{"planillas de cálculo", "procesador de texto", "atención telefónica", "archivo", "facturación", "organización", "correo electrónico"}));
        lista.add(new Rubro("construccion", "Construcción y oficios",
                new String[]{"construc", "albanil", "electricista", "plomer", "pintor", "mantenimiento", "obra", "soldad", "carpinter", "gasista", "herrer"},
                new String[]{"Se valora mucho una prueba práctica o una referencia de trabajos anteriores.",
                        "Es habitual el examen preocupacional y que pregunten por seguridad en obra y elementos de protección.",
                        "Preguntan por las herramientas que manejás, tu experiencia y tu disponibilidad."},
                new String[]{"Listá obras o trabajos que hiciste, con qué herramientas y durante cuánto tiempo.",
                        "Sumá cursos de seguridad en obra y matrículas o certificaciones, si las tenés."},
                new String[]{"seguridad en obra", "lectura de planos", "herramientas", "mantenimiento", "trabajo en altura", "trabajo en equipo", "puntualidad"}));
        lista.add(new Rubro("tecnologia", "Tecnología y soporte",
                new String[]{"sistema", "program", "inform", "soporte", "tecnic", "desarrol", "web", "datos", "redes", "software"},
                new String[]{"Suele incluir una entrevista con RR.HH. y otra técnica con el equipo.",
                        "Puede haber una prueba técnica o un ejercicio para resolver.",
                        "Importa cómo explicás un problema y cómo aprendés herramientas nuevas."},
                new String[]{"Nombrá las herramientas y lenguajes concretos que usaste, y sumá proyectos propios o del cursado.",
                        "Si tenés un repositorio o portfolio, incluí el enlace."},
                new String[]{"soporte técnico", "redes", "bases de datos", "programación", "resolución de problemas", "atención al usuario", "inglés técnico"}));
        TODOS = Collections.unmodifiableList(lista);
    }

    /** El rubro indicado por código; si no existe, el que se deduce del puesto; si tampoco, null. */
    static Rubro resolver(String codigo, String puesto) {
        String c = codigo == null ? "" : codigo.trim().toLowerCase(Locale.ROOT);
        for (Rubro r : TODOS) if (r.codigo.equals(c)) return r;
        String norm = normalizar(puesto);
        if (norm.isEmpty()) return null;
        for (Rubro r : TODOS) for (String clave : r.claves) if (norm.contains(clave)) return r;
        return null;
    }

    private static String normalizar(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }
}
