package ar.edu.cent35.oficia.repositories;

import ar.edu.cent35.oficia.models.CategoriaCurso;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Tabla maestra de categorías de curso (taller, carrera, curso corto, etc.). */
public interface CategoriaRepository extends JpaRepository<CategoriaCurso, Integer> {
    Optional<CategoriaCurso> findByNombreIgnoreCase(String nombre);
}
