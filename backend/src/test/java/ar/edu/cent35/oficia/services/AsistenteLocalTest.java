package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.AsistenteDTO;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.CvRespuesta;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.Devolucion;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.ItemDevolucion;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.Marca;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.ParRespuesta;
import ar.edu.cent35.oficia.dtos.AsistenteDTO.Pregunta;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pruebas del simulador de entrevista y del analizador de CV: respaldo local y validación de lo que devuelve la IA. */
class AsistenteLocalTest {
    private final ObjectMapper mapper = new ObjectMapper();

    private static final String RESPUESTA_BUENA = "Una vez en mi trabajo anterior un cliente se enojó porque faltaba un producto. "
            + "Yo le expliqué la situación, le ofrecí otra marca y al final se fue conforme. Aprendí a mantener la calma.";

    @Test
    void generaCincoPreguntasDistintasParaCualquierPuesto() {
        for (String puesto : new String[]{"Vendedor", "Cocinero", "Operario de fábrica", "Administrativa", "Electricista", "Soporte técnico", "algo raro"}) {
            List<Pregunta> preguntas = EntrevistaLocal.preguntas(puesto, null, new Random(7));
            assertEquals(5, preguntas.size(), puesto);
            assertEquals(5, new HashSet<>(preguntas.stream().map(Pregunta::getTexto).collect(java.util.stream.Collectors.toList())).size(), puesto);
        }
    }

    @Test
    void laPreguntaDelRubroDependeDelPuesto() {
        String deFabrica = EntrevistaLocal.preguntas("Operario de fábrica", null, new Random(1)).get(2).getTexto().toLowerCase();
        assertTrue(deFabrica.contains("seguridad") || deFabrica.contains("pieza") || deFabrica.contains("turnos"), deFabrica);
    }

    @Test
    void unaRespuestaConEjemploAccionYResultadoPuntuaAlto() {
        ItemDevolucion item = EntrevistaLocal.evaluar("P", RESPUESTA_BUENA);
        assertEquals(5, item.getPuntaje());
    }

    @Test
    void unaRespuestaVaciaNoTienePuntajeYUnaMuyCortaPuntuaUno() {
        assertEquals(0, EntrevistaLocal.evaluar("P", "   ").getPuntaje());
        assertEquals(1, EntrevistaLocal.evaluar("P", "no sé").getPuntaje());
    }

    @Test
    void unaRespuestaGenericaSinEjemploPuntuaMenosQueUnaConcreta() {
        ItemDevolucion generica = EntrevistaLocal.evaluar("P",
                "Soy responsable y me gusta trabajar. Creo que puedo aportar mucho a la empresa porque tengo buena predisposición para todo.");
        assertTrue(generica.getPuntaje() < EntrevistaLocal.evaluar("P", RESPUESTA_BUENA).getPuntaje());
        assertNotNull(generica.getMejorar());
    }

    @Test
    void elPuntajeGeneralIgnoraLasPreguntasSaltadas() {
        List<ItemDevolucion> items = Arrays.asList(new ItemDevolucion("a", 5, null, null, null), new ItemDevolucion("b", 0, null, null, null));
        assertEquals(100, EntrevistaLocal.puntajeGeneral(items));
        assertEquals(0, EntrevistaLocal.puntajeGeneral(Arrays.asList(new ItemDevolucion("b", 0, null, null, null))));
    }

    @Test
    void laDevolucionDeLaIaSeValidaYAcota() throws Exception {
        List<ParRespuesta> pares = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            ParRespuesta par = new ParRespuesta();
            par.setPregunta("P" + i);
            par.setRespuesta(i == 1 ? "" : "algo");
            pares.add(par);
        }
        Devolucion devolucion = EntrevistaService.interpretarDevolucion(mapper.readTree(
                "{\"puntaje_general\":999,\"items\":[{\"puntaje\":9,\"bien\":\"ok\",\"mejorar\":\"m\"},{\"puntaje\":3,\"bien\":\"ok\",\"mejorar\":\"m\"}],\"consejos\":[\"c\"]}"),
                "Cajero", pares, Arrays.asList(0, 2), "modelo");
        assertEquals(80, devolucion.getPuntajeGeneral());
        assertEquals(5, devolucion.getItems().get(0).getPuntaje());
        assertEquals(0, devolucion.getItems().get(1).getPuntaje());
        // Si la IA devuelve una cantidad de ítems distinta, se descarta y se usa el respaldo local.
        assertNull(EntrevistaService.interpretarDevolucion(mapper.readTree("{\"items\":[]}"), "Cajero", pares, Arrays.asList(0, 2), "modelo"));
    }

    @Test
    void lasPreguntasDeLaIaSeDescartanSiNoSonCinco() throws Exception {
        assertNull(EntrevistaService.interpretarPreguntas(mapper.readTree("{\"preguntas\":[{\"texto\":\"Una sola pregunta larga\"}]}")));
        assertNull(EntrevistaService.interpretarPreguntas(mapper.readTree("{\"otra\":1}")));
    }

    @Test
    void ocultaCorreoTelefonoYDniPeroNoLosAnios() {
        String oculto = CvLocal.ocultarDatosPersonales("Tel 2964 123456, ana@mail.com, DNI 40.123.456. Trabajé 2019 - 2021 en un local.");
        assertFalse(oculto.contains("ana@mail.com"));
        assertFalse(oculto.contains("123456"));
        assertFalse(oculto.contains("40.123.456"));
        assertTrue(oculto.contains("2019 - 2021"));
    }

    @Test
    void unCvCompletoPuntuaAltoYUnoVacioPuntuaBajo() {
        String completo = "María Pérez - 2964 123456 - maria@mail.com\nPerfil: persona responsable que busca trabajo en atención al cliente.\n"
                + "Experiencia: 2019 - 2021 vendedora en local de ropa. Atendí 40 clientes por día, organicé el stock y coordiné turnos.\n"
                + "Educación: secundario completo 2018. Curso de caja 2020.\nHabilidades: comunicación, trabajo en equipo, planillas.";
        CvRespuesta alto = CvLocal.analizar(completo, "vendedora", null, null);
        CvRespuesta bajo = CvLocal.analizar("hola soy juan busco trabajo de lo que sea y tengo ganas de trabajar mucho y aprender cosas nuevas todos los dias", "", null, null);
        assertTrue(alto.getPuntaje() >= 80, "puntaje " + alto.getPuntaje());
        assertTrue(bajo.getPuntaje() < 30, "puntaje " + bajo.getPuntaje());
        assertTrue(bajo.getMejoras().size() > alto.getMejoras().size());
        assertTrue(alto.getPalabrasDetectadas().contains("atención al cliente"));
    }

    @Test
    void elRubroIndicadoTienePrioridadSobreElPuesto() {
        assertEquals("industria", Rubros.resolver("industria", "vendedor").codigo);
        assertEquals("comercio", Rubros.resolver(null, "Vendedora de ropa").codigo);
        assertEquals("industria", Rubros.resolver("inexistente", "Operario de fábrica").codigo);
        assertNull(Rubros.resolver(null, "algo raro"));
    }

    @Test
    void cadaRubroTieneProcesoYConsejosParaElCv() {
        for (Rubros.Rubro rubro : Rubros.TODOS) {
            assertFalse(rubro.proceso.isEmpty(), rubro.codigo);
            assertFalse(rubro.consejosCv.isEmpty(), rubro.codigo);
            assertTrue(rubro.palabrasCv.length >= 5, rubro.codigo);
        }
    }

    @Test
    void comparaElCvConElAvisoYListaLoQueFalta() {
        String aviso = "Buscamos operario de producción. Se requiere seguridad e higiene, control de calidad, turnos rotativos y trabajo en equipo. "
                + "Control de calidad y seguridad e higiene excluyente.";
        List<String> faltan = new ArrayList<>();
        Integer coincide = CvLocal.coincidenciaConAviso("Trabajé en equipo con control de calidad y seguridad e higiene en una planta.", aviso, faltan);
        Integer noCoincide = CvLocal.coincidenciaConAviso("Atendí clientes en un kiosco y organicé el stock.", aviso, new ArrayList<>());
        assertNotNull(coincide);
        assertTrue(coincide > noCoincide, coincide + " vs " + noCoincide);
        assertNull(CvLocal.coincidenciaConAviso("cualquier cv", "", new ArrayList<>()));
    }

    @Test
    void avisaCuandoElCvTraeDniOEstadoCivil() {
        CvRespuesta r = CvLocal.analizar("Perfil: busco trabajo. Estado civil: soltero. DNI 40123456. Experiencia: vendedor 2 años en local. "
                + "Educación: secundario. Habilidades: caja. correo a@b.com", "vendedor", null, null);
        assertTrue(r.getMejoras().stream().anyMatch(m -> m.contains("estado civil")));
    }

    // ---------- Texto sin sentido ----------

    @Test
    void rechazaPuestosQueSonTeclazosOSimbolos() {
        for (String malo : new String[]{"asdfgh", "qwerty", "aaaaaa", "12345", "???", "xyzxyz", "jajajaja", "<script>"}) {
            assertNotNull(Sentido.errorPuesto(malo), malo);
        }
        for (String bueno : new String[]{"Cajero", "Auxiliar administrativo", "Mozo/a", "Técnico en electrónica", "Operario CNC", "Soldador", "Electricista matriculado"}) {
            assertNull(Sentido.errorPuesto(bueno), bueno);
        }
    }

    @Test
    void detectaRespuestasSinSentidoPeroAceptaRespuestasCortas() {
        assertTrue(Sentido.sinSentido("asdasd qwerty zxcvb"));
        assertTrue(Sentido.sinSentido("fgfgfg hhhhhh jkjkjk lñlñlñ"));
        assertTrue(Sentido.sinSentido("..."));
        assertTrue(Sentido.sinSentido("hola hola hola hola hola"));
        assertFalse(Sentido.sinSentido("no"));
        assertFalse(Sentido.sinSentido("No sé, nunca me tocó esa situación."));
        assertFalse(Sentido.sinSentido(RESPUESTA_BUENA));
        assertFalse(Sentido.sinSentido("Manejo SQL y CRM, además de Excel."));
    }

    @Test
    void elServicioDeEntrevistaDaUnErrorClaro() {
        EntrevistaService servicio = new EntrevistaService(null);
        AsistenteDTO.PreguntasSolicitud solicitud = new AsistenteDTO.PreguntasSolicitud();
        solicitud.setPuesto("asdfgh");
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> servicio.generarPreguntas(solicitud));
        assertTrue(error.getMessage().contains("puesto de trabajo real"));

        AsistenteDTO.DevolucionSolicitud dev = new AsistenteDTO.DevolucionSolicitud();
        dev.setPuesto("Cajero");
        ParRespuesta par = new ParRespuesta();
        par.setPregunta("Contame sobre vos.");
        par.setRespuesta("asdasd qwerty zxcvb");
        dev.setRespuestas(Arrays.asList(par));
        IllegalArgumentException error2 = assertThrows(IllegalArgumentException.class, () -> servicio.evaluar(dev));
        assertTrue(error2.getMessage().contains("La respuesta 1"));
    }

    @Test
    void rechazaTextosQueNoSonUnCv() {
        assertNotNull(Sentido.motivoNoEsCv("La zanahoria es una verdura de raíz comestible que se cultiva en climas templados y se usa en ensaladas y guisos de todo tipo."));
        assertNotNull(Sentido.motivoNoEsCv("asdfgh qwerty zxcvbn lkjhgf poiuyt mnbvcx asdfgh qwerty zxcvbn lkjhgf poiuyt mnbvcx"));
        assertNull(Sentido.motivoNoEsCv("Juan Pérez - juan@mail.com\nExperiencia: vendedor 2021-2023.\nEducación: secundario completo.\nHabilidades: caja y atención al cliente."));
    }

    // ---------- Resaltado ----------

    @Test
    void marcaLoFuerteLoGenericoYLosDatosPersonalesSinPisarse() {
        String texto = "Soy una persona proactiva y dinámica. Estado civil: soltero. Atendí 40 clientes por día y organicé el stock.";
        List<Marca> marcas = CvLocal.marcar(texto, new ArrayList<>(), null);
        assertTrue(marcas.stream().anyMatch(m -> m.getTipo().equals(Marca.SACAR) && texto.substring(m.getDesde(), m.getHasta()).toLowerCase().contains("estado civil")));
        assertTrue(marcas.stream().anyMatch(m -> m.getTipo().equals(Marca.MEJORAR)));
        assertTrue(marcas.stream().anyMatch(m -> m.getTipo().equals(Marca.FUERTE) && texto.substring(m.getDesde(), m.getHasta()).contains("40 clientes")));
        for (int i = 1; i < marcas.size(); i++) {
            assertTrue(marcas.get(i - 1).getHasta() <= marcas.get(i).getDesde(), "las marcas no deben superponerse");
        }
    }

    @Test
    void lasObservacionesDeLaIaSoloValenSiElFragmentoExisteEnElCv() throws Exception {
        String texto = "Trabajé tres años en un kiosco, donde atendí clientes y controlé la caja.";
        com.fasterxml.jackson.databind.JsonNode json = mapper.readTree("[{\"fragmento\":\"atendí clientes\",\"tipo\":\"fuerte\",\"motivo\":\"Muestra atención\"},"
                + "{\"fragmento\":\"frase inventada que no está\",\"tipo\":\"mejorar\",\"motivo\":\"x\"},"
                + "{\"fragmento\":\"un kiosco\",\"tipo\":\"cualquiera\",\"motivo\":\"x\"}]");
        List<Marca> marcas = AnalizadorCvService.observaciones(json, texto);
        assertEquals(1, marcas.size());
        assertEquals("atendí clientes", texto.substring(marcas.get(0).getDesde(), marcas.get(0).getHasta()));
    }

    @Test
    void rechazaGroseriasComoPuestoYComoRespuesta() {
        for (String puesto : new String[]{"puto", "Hijo de puta", "m1erda", "mierdaaa", "pelotudo"}) {
            assertEquals(Sentido.MENSAJE_OFENSIVO, Sentido.errorPuesto(puesto), puesto);
        }
        for (String puesto : new String[]{"Computador", "Forrajero", "Cajero", "Operador de PC", "Peón de campo", "Pulidor", "Culinario"}) {
            assertNull(Sentido.errorPuesto(puesto), puesto);
        }
        assertTrue(Sentido.ofensivo("sos un idiota"));
        assertFalse(Sentido.ofensivo("Soy responsable, puntual y me gusta aprender"));
        assertFalse(Sentido.ofensivo(null));
    }
}
