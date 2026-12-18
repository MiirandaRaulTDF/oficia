package ar.edu.cent35.oficia.models;

import ar.edu.cent35.oficia.models.Indicador.Periodicidad;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Pruebas sin base de datos: nombres de dimensión unificados y texto del período armado desde la fecha. */
class EstadisticaIpiecTest {

    @Test
    void lasDimensionesEquivalentesSeUnificanEnUnSoloNombre() {
        assertEquals("Pesca y acuicultura", DimensionEstadistica.normalizar("Pesca"));
        assertEquals("Pesca y acuicultura", DimensionEstadistica.normalizar("  pesca "));
        assertEquals("Salud y servicios sociales", DimensionEstadistica.normalizar("Servicios de salud y sociales"));
        assertEquals("Comercio y reparaciones", DimensionEstadistica.normalizar("Comercio al por mayor y menor"));
        assertEquals("Construcción", DimensionEstadistica.normalizar("  Construcción "));
        assertNull(DimensionEstadistica.normalizar("   "));
        assertNull(DimensionEstadistica.normalizar(null));
    }

    @Test
    void elPeriodoSeArmaConLaFechaYLaPeriodicidadDelIndicador() {
        assertEquals("2022 T1", periodo(Periodicidad.TRIMESTRAL, LocalDate.of(2022, 1, 1)));
        assertEquals("2022 T4", periodo(Periodicidad.TRIMESTRAL, LocalDate.of(2022, 10, 1)));
        assertEquals("2016/03", periodo(Periodicidad.MENSUAL, LocalDate.of(2016, 3, 1)));
        assertEquals("2019", periodo(Periodicidad.ANUAL, LocalDate.of(2019, 1, 1)));
        assertEquals("sin período", periodo(Periodicidad.ANUAL, null));
    }

    private String periodo(Periodicidad periodicidad, LocalDate fecha) {
        Indicador indicador = new Indicador("Tema", "serie");
        indicador.setPeriodicidad(periodicidad);
        EstadisticaIpiec medicion = new EstadisticaIpiec();
        medicion.setIndicador(indicador);
        medicion.setFecha(fecha);
        return medicion.getPeriodo();
    }
}
