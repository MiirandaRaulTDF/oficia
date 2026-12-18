package ar.edu.cent35.oficia.models;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Pruebas sin base de datos: el teléfono se separa del texto del horario y los nombres se limpian. */
class InstitucionTest {

    @Test
    void elTelefonoEntreParentesisSeSeparaDelHorario() {
        String horario = "Ciclo 2026 — consultar (Tel: 436200 interno 2074)";
        assertEquals("436200 interno 2074", Institucion.extraerTelefono(horario));
        assertEquals("Ciclo 2026 — consultar", Institucion.sinTelefono(horario));
    }

    @Test
    void elTelefonoConHorarioDeAtencionSeConservaEntero() {
        String horario = "Sujeto a fechas de inscripción y cupos (Tel: 436275, lu-vi 09-16 hs)";
        assertEquals("436275, lu-vi 09-16 hs", Institucion.extraerTelefono(horario));
        assertEquals("Sujeto a fechas de inscripción y cupos", Institucion.sinTelefono(horario));
    }

    @Test
    void unHorarioSinTelefonoQuedaIgual() {
        String horario = "Sábado de 14:00 a 15:30 hs";
        assertNull(Institucion.extraerTelefono(horario));
        assertEquals(horario, Institucion.sinTelefono(horario));
        assertNull(Institucion.extraerTelefono(null));
        assertNull(Institucion.sinTelefono(null));
    }

    @Test
    void losNombresSeLimpianDeEspaciosYGuionesBajosDeMas() {
        assertEquals("CCM Austral", Institucion.limpiarNombre("  CCM__Austral "));
        assertEquals("Centro Cultural Alem", Institucion.limpiarNombre("Centro   Cultural Alem"));
        assertNull(Institucion.limpiarNombre("   "));
        assertNull(Institucion.limpiarNombre(null));
    }
}
