package ar.edu.cent35.oficia.repositories;

import ar.edu.cent35.oficia.models.CategoriaCurso;
import ar.edu.cent35.oficia.models.Curso;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Consultas del catálogo usadas por el endpoint público, administración y el motor de matching. */
public interface CursoRepository extends JpaRepository<Curso, Integer> {
    List<Curso> findAllByActivoTrueOrderByNombreAsc();

    Optional<Curso> findByIdAndActivoTrue(Integer id);

    /** Cursos de una categoría: se usa al unificar categorías repetidas. */
    List<Curso> findByCategoria(CategoriaCurso categoria);

    /** Usado al iniciar para dar de baja entradas importadas por error. */
    List<Curso> findByNombreIn(Collection<String> nombres);
}
