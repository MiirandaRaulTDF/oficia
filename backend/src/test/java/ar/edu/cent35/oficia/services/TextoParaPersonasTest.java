package ar.edu.cent35.oficia.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Los IDs internos de los cursos no deben llegar al texto que lee la persona. */
class TextoParaPersonasTest {
    @Test
    void quitaReferenciasAIdsSinTocarElRestoDelTexto() {
        assertEquals("Anotate en Office Inicial y Elaboración de CV.",
                EvaluacionService.quitarIdsInternos("Anotate en Office Inicial (ID 198) y Elaboración de CV (ID: 184)."));
        assertEquals("Probá Alfabetización Digital en el Polo Creativo.",
                EvaluacionService.quitarIdsInternos("Probá Alfabetización Digital [ID 30] en el Polo Creativo."));
        assertEquals("Tus IDeas valen.", EvaluacionService.quitarIdsInternos("Tus IDeas valen."));
    }
}
