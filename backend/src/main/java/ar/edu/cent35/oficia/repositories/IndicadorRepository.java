package ar.edu.cent35.oficia.repositories;

import ar.edu.cent35.oficia.models.Indicador;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Catálogo de indicadores estadísticos (unidad, fuente y periodicidad se guardan una sola vez). */
public interface IndicadorRepository extends JpaRepository<Indicador, Integer> {
    Optional<Indicador> findByTemaAndSerie(String tema, String serie);
}
