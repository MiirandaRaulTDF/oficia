package ar.edu.cent35.oficia.security;

import ar.edu.cent35.oficia.configurations.ApiExceptionHandler.DemasiadosIntentosException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LimitadorIntentosTest {
    /** login 10, recuperación 5, correos 5, evaluaciones 2 por IP, 3 globales por hora, registros 2, ventana 15 min. */
    private LimitadorIntentos limitador() {
        return new LimitadorIntentos(10, 5, 5, 2, 3, 2, 15);
    }

    @Test
    void evaluacionesSeLimitanPorIp() {
        LimitadorIntentos limitador = limitador();
        limitador.consumirEvaluacion("10.0.0.1");
        limitador.consumirEvaluacion("10.0.0.1");
        assertThrows(DemasiadosIntentosException.class, () -> limitador.consumirEvaluacion("10.0.0.1"));
        // Otra dirección no se ve afectada.
        assertDoesNotThrow(() -> limitador.consumirEvaluacion("10.0.0.2"));
    }

    @Test
    void evaluacionesTienenUnTopeGlobalPorHora() {
        LimitadorIntentos limitador = limitador();
        limitador.consumirEvaluacion("10.0.1.1");
        limitador.consumirEvaluacion("10.0.1.2");
        limitador.consumirEvaluacion("10.0.1.3");
        assertThrows(DemasiadosIntentosException.class, () -> limitador.consumirEvaluacion("10.0.1.4"));
    }

    @Test
    void confirmarYReenviarRegistroSeLimitanPorIp() {
        LimitadorIntentos limitador = limitador();
        limitador.consumirRegistro("10.0.2.1");
        limitador.consumirRegistro("10.0.2.1");
        assertThrows(DemasiadosIntentosException.class, () -> limitador.consumirRegistro("10.0.2.1"));
    }

    @Test
    void unLoginFallidoNoBloqueaHastaSuperarElLimite() {
        LimitadorIntentos limitador = new LimitadorIntentos(2, 5, 5, 15, 300, 20, 15);
        limitador.registrarLoginFallido("10.0.3.1");
        assertDoesNotThrow(() -> limitador.verificarLogin("10.0.3.1"));
        limitador.registrarLoginFallido("10.0.3.1");
        assertThrows(DemasiadosIntentosException.class, () -> limitador.verificarLogin("10.0.3.1"));
    }
}
