package ar.edu.cent35.oficia.repositories;

import ar.edu.cent35.oficia.models.DimensionEstadistica;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Ramas de actividad y niveles de instrucción por los que se desagregan las estadísticas. */
public interface DimensionEstadisticaRepository extends JpaRepository<DimensionEstadistica, Integer> {
    Optional<DimensionEstadistica> findByNombreIgnoreCase(String nombre);
}
