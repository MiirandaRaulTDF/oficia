package ar.edu.cent35.oficia.repositories;

import ar.edu.cent35.oficia.models.Institucion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Consulta de instituciones por nombre; `obtenerOCrear` evita duplicados al importar o editar. */
public interface InstitucionRepository extends JpaRepository<Institucion, Integer> {
    Optional<Institucion> findByNombreIgnoreCase(String nombre);

    /** Devuelve la existente o la crea; un nombre vacío significa "sin institución". */
    default Institucion obtenerOCrear(String nombre) {
        String limpio = Institucion.limpiarNombre(nombre);
        if (limpio == null) return null;
        if (limpio.length() > 255) limpio = limpio.substring(0, 255);
        final String buscado = limpio;
        return findByNombreIgnoreCase(buscado).orElseGet(() -> save(new Institucion(buscado)));
    }
}
