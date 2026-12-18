package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Categoría por la que se desagrega una medición: una rama de actividad ("Hoteles y restaurantes")
 * o un nivel de instrucción ("Primario completo"). Se guarda una vez y cada medición la referencia.
 */
@Entity
@Table(name = "dimension_estadistica")
public class DimensionEstadistica {
    /** Los archivos del IPIEC nombran distinto a la misma rama; se unifican en un solo nombre. */
    private static final Map<String, String> EQUIVALENCIAS = new HashMap<>();
    static {
        EQUIVALENCIAS.put("pesca", "Pesca y acuicultura");
        EQUIVALENCIAS.put("servicios de salud y sociales", "Salud y servicios sociales");
        EQUIVALENCIAS.put("comercio al por mayor y menor", "Comercio y reparaciones");
    }

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO, generator = "native")
    @GenericGenerator(name = "native", strategy = "native")
    private Integer id;

    @Column(nullable = false, unique = true, length = 120)
    private String nombre;

    public DimensionEstadistica() { }

    public DimensionEstadistica(String nombre) {
        this.nombre = nombre;
    }

    /** Devuelve el nombre ya limpio y unificado; null si no hay texto. */
    public static String normalizar(String texto) {
        if (texto == null || texto.trim().isEmpty()) return null;
        String limpio = texto.trim().replaceAll("\\s+", " ");
        return EQUIVALENCIAS.getOrDefault(limpio.toLowerCase(Locale.ROOT), limpio);
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
}
