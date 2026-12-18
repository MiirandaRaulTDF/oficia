package ar.edu.cent35.oficia.repositories;

import ar.edu.cent35.oficia.models.Evaluacion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Consultas de historial; las búsquedas de cuenta limitan cada persona a sus propios datos. */
public interface EvaluacionRepository extends JpaRepository<Evaluacion, Integer> {
    @EntityGraph(attributePaths = {"resultados", "resultados.curso", "sectores"})
    List<Evaluacion> findByPersona_EmailIgnoreCaseAndActivoTrueOrderByFechaDesc(String email);

    @EntityGraph(attributePaths = {"resultados", "resultados.curso", "sectores"})
    Optional<Evaluacion> findByIdAndPersona_EmailIgnoreCaseAndActivoTrue(Integer id, String email);

    /** Ruta de una visita sin cuenta; se usa sólo si la sesión demuestra que la creó ese navegador. */
    @EntityGraph(attributePaths = {"resultados", "resultados.curso", "sectores"})
    Optional<Evaluacion> findByIdAndPersonaIsNullAndActivoTrue(Integer id);
}
