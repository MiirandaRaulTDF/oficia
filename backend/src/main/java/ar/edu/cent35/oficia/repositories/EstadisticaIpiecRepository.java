package ar.edu.cent35.oficia.repositories;

import ar.edu.cent35.oficia.models.DimensionEstadistica;
import ar.edu.cent35.oficia.models.EstadisticaIpiec;
import ar.edu.cent35.oficia.models.Indicador;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Mediciones importadas desde los CSV del IPIEC que traía el proyecto Python. */
public interface EstadisticaIpiecRepository extends JpaRepository<EstadisticaIpiec, Integer> {
    /** Trae de una vez el indicador y la dimensión de cada medición para no hacer una consulta por fila. */
    @EntityGraph(attributePaths = {"indicador", "dimension"})
    List<EstadisticaIpiec> findAllByOrderByFechaDesc();

    /** Permite reimportar sin duplicar: indicador + fecha + dimensión identifican la medición. */
    Optional<EstadisticaIpiec> findFirstByIndicadorAndFechaAndDimension(Indicador indicador, LocalDate fecha,
                                                                        DimensionEstadistica dimension);
}
