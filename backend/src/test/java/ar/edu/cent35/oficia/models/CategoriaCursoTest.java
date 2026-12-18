package ar.edu.cent35.oficia.models;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Comprueba que una misma categoría no pueda quedar repetida por escribirse distinto. */
class CategoriaCursoTest {

    @Test
    void nombresEscritosDistintoDanLaMismaCategoria() {
        assertEquals("formacion_profesional", CategoriaCurso.nombreCanonico("Formación profesional"));
        assertEquals("formacion_profesional", CategoriaCurso.nombreCanonico("formacion_profesional"));
        assertEquals("formacion_profesional", CategoriaCurso.nombreCanonico("  FORMACIÓN   Profesional "));
    }

    @Test
    void tiposSimplesSoloPasanAMinusculas() {
        assertEquals("taller", CategoriaCurso.nombreCanonico("Taller"));
        assertEquals("carrera", CategoriaCurso.nombreCanonico("carrera"));
    }

    @Test
    void textoVacioNoGeneraCategoria() {
        assertNull(CategoriaCurso.nombreCanonico(null));
        assertNull(CategoriaCurso.nombreCanonico("   "));
    }
}
