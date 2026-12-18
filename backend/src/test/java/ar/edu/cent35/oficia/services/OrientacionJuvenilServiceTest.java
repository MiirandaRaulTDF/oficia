package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.OrientacionJuvenilDTO.Estilo;
import ar.edu.cent35.oficia.dtos.OrientacionJuvenilDTO.Solicitud;
import ar.edu.cent35.oficia.models.Curso;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reglas del test vocacional juvenil que no dependen de la base ni de la IA. */
class OrientacionJuvenilServiceTest {

    private Solicitud base() {
        Solicitud s = new Solicitud();
        s.setAnio("5_anio"); s.setModalidad("tecnica"); s.setLugar("quedarme"); s.setTrabajo("no_se");
        s.setTipoEstudio("tecnicatura"); s.setCerteza("ideas");
        Map<String, Integer> intereses = new LinkedHashMap<>();
        for (int i = 1; i <= 12; i++) intereses.put("i" + i, 0);
        s.setIntereses(intereses);
        return s;
    }

    private Curso curso(String nombre, String edad) {
        Curso c = new Curso();
        c.setNombre(nombre);
        c.setEdadDestinatarios(edad);
        return c;
    }

    @Test
    void elEstiloConMasPuntosQuedaPrimeroYValeCien() {
        Solicitud s = base();
        s.getIntereses().put("i7", 2); s.getIntereses().put("i8", 2); s.getIntereses().put("i5", 1);
        s.getMaterias().add("lengua"); s.getFortalezas().add("escuchar");
        List<Estilo> estilos = OrientacionJuvenilService.ordenarEstilos(OrientacionJuvenilService.puntuarEstilos(s));
        assertEquals("S", estilos.get(0).getTipo());
        assertEquals(100, estilos.get(0).getPorcentaje());
        assertEquals("A", estilos.get(1).getTipo());
        assertEquals("SA", OrientacionJuvenilService.codigo(estilos));
    }

    @Test
    void sinNingunInteresNoSeInventaUnPerfil() {
        List<Estilo> estilos = OrientacionJuvenilService.ordenarEstilos(OrientacionJuvenilService.puntuarEstilos(base()));
        assertEquals(0, estilos.get(0).getPorcentaje());
        assertEquals("", OrientacionJuvenilService.codigo(estilos));
    }

    @Test
    void rechazaValoresFueraDeLasListasCerradas() {
        Solicitud anio = base(); anio.setAnio("9_anio");
        assertThrows(IllegalArgumentException.class, () -> OrientacionJuvenilService.validar(anio));

        Solicitud faltante = base(); faltante.getIntereses().remove("i1");
        assertThrows(IllegalArgumentException.class, () -> OrientacionJuvenilService.validar(faltante));

        Solicitud invento = base(); invento.getIntereses().remove("i1"); invento.getIntereses().put("zz", 1);
        assertThrows(IllegalArgumentException.class, () -> OrientacionJuvenilService.validar(invento));

        Solicitud valor = base(); valor.getIntereses().put("i1", 5);
        assertThrows(IllegalArgumentException.class, () -> OrientacionJuvenilService.validar(valor));

        Solicitud repetida = base(); repetida.getMaterias().add("matematica"); repetida.getMaterias().add("matematica");
        assertThrows(IllegalArgumentException.class, () -> OrientacionJuvenilService.validar(repetida));

        Solicitud demasiadas = base();
        demasiadas.getValores().add("ayudar"); demasiadas.getValores().add("plata"); demasiadas.getValores().add("aventura");
        assertThrows(IllegalArgumentException.class, () -> OrientacionJuvenilService.validar(demasiadas));
    }

    @Test
    void aceptaUnaSolicitudCompleta() {
        OrientacionJuvenilService.validar(base());
    }

    @Test
    void noSugiereCursosParaOtraEdad() {
        // Quien cursa 5.º tiene 16 o 17 años.
        assertFalse(OrientacionJuvenilService.edadCompatible(curso("Curso Laboral Peluquería +18", null), 16, 17));
        assertTrue(OrientacionJuvenilService.edadCompatible(curso("Hub Fab-Lab", "+16 AÑOS"), 16, 17));
        assertFalse(OrientacionJuvenilService.edadCompatible(curso("Más Juego", "4 a 7 AÑOS"), 16, 17));
        assertTrue(OrientacionJuvenilService.edadCompatible(curso("Robótica", "10 a 16 AÑOS"), 16, 17));
        assertTrue(OrientacionJuvenilService.edadCompatible(curso("Electricidad", null), 16, 17));
    }

    @Test
    void laLimpiezaQuitaMarcadoYIdsInternos() {
        assertEquals("Hola x fin", OrientacionJuvenilService.limpiar("Hola <b>x</b> (ID 12) ```json fin", 50));
        assertEquals(5, OrientacionJuvenilService.limpiar("abcdefghij", 5).length());
    }

    @Test
    void rechazaTextoDeLaIaConEnlacesOContacto() {
        assertTrue(OrientacionJuvenilService.contenidoSospechoso("Entrá a https://sitio.ar para inscribirte"));
        assertTrue(OrientacionJuvenilService.contenidoSospechoso("Escribile a alguien@mail.com"));
        assertTrue(OrientacionJuvenilService.contenidoSospechoso("Llamá al 2964 123456"));
        assertTrue(OrientacionJuvenilService.contenidoSospechoso("mirá [acá](http://x)"));
        assertTrue(OrientacionJuvenilService.contenidoSospechoso("&lt;img src=x"));
        assertFalse(OrientacionJuvenilService.contenidoSospechoso("Podés explorar diseño y música con calma. Son 2 o 3 años de cursada."));
    }

    @Test
    void quitaDatosDeContactoDelComentarioAntesDeEnviarloALaIa() {
        String r = OrientacionJuvenilService.quitarDatosDeContacto("Mi mail es ana@mail.com y mi DNI 45123456, mirá www.algo.com");
        assertFalse(r.contains("@"));
        assertFalse(r.contains("45123456"));
        assertFalse(r.contains("www."));
    }

    @Test
    void edadConGuionYDuracionNoSeConfunden() {
        assertTrue(OrientacionJuvenilService.edadCompatible(curso("Taller", "10-16 años"), 16, 17));
        assertFalse(OrientacionJuvenilService.edadCompatible(curso("Taller", "4-7 años"), 16, 17));
        // "2 a 3 años" es duración, no edad: no debe excluir el curso.
        assertTrue(OrientacionJuvenilService.edadCompatible(curso("Tecnicatura de 2 a 3 años", ""), 16, 17));
    }

    @Test
    void limpiarSacaMarcasSueltasDeHtml() {
        String r = OrientacionJuvenilService.limpiar("Hola <img src=x onerror=alert(1) mundo", 200);
        assertFalse(r.contains("<"));
        assertFalse(r.contains(">"));
    }
}
