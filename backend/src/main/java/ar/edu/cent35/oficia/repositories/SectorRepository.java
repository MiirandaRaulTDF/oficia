package ar.edu.cent35.oficia.repositories;

import ar.edu.cent35.oficia.models.SectorLaboral;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Repositorio del catálogo general de actividades y rubros laborales. */
public interface SectorRepository extends JpaRepository<SectorLaboral, Integer> {
    Optional<SectorLaboral> findByNombreIgnoreCase(String nombre);

    /**
     * Devuelve el sector existente o lo crea; el nombre se limpia antes (espacios y guiones bajos de más) para que
     * "Cocina  y gastronomía" y "Cocina y gastronomía" no terminen como dos rubros distintos.
     */
    default SectorLaboral obtenerOCrear(String nombre, String descripcion) {
        String limpio = nombre == null ? null : nombre.trim().replaceAll("\\s+", " ");
        if (limpio == null || limpio.isEmpty()) return null;
        if (limpio.length() > 255) limpio = limpio.substring(0, 255);
        final String buscado = limpio;
        return findByNombreIgnoreCase(buscado).orElseGet(() -> save(new SectorLaboral(buscado, descripcion)));
    }
}
