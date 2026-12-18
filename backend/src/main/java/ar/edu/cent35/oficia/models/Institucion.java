package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Institución que dicta cursos (escuela, centro de formación, cooperativa). Un curso pertenece a una; una institución tiene muchos cursos. */
@Entity
@Table(name = "institucion")
public class Institucion {
    /** Teléfono escrito entre paréntesis dentro de un texto: "Ciclo 2026 — consultar (Tel: 436200 interno 2074)". */
    private static final Pattern TELEFONO_EN_TEXTO =
            Pattern.compile("\\s*\\(\\s*Tel(?:[eé]fono)?\\.?\\s*:?\\s*([^)]*)\\)", Pattern.CASE_INSENSITIVE);

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO, generator = "native")
    @GenericGenerator(name = "native", strategy = "native")
    private Integer id;

    /** Nombre único: evita repetir el mismo texto en cada curso. */
    @Column(nullable = false, unique = true, length = 255)
    private String nombre;

    /** Teléfono de contacto: es un dato de la institución, no de cada curso, por eso se guarda una sola vez acá. */
    @Column(length = 80)
    private String telefono;

    public Institucion() { }

    public Institucion(String nombre) {
        this.nombre = nombre;
    }

    /** Nombre sin espacios de más ni guiones bajos: "CCM  Austral" y "CCM_Austral" son la misma institución. */
    public static String limpiarNombre(String texto) {
        if (texto == null || texto.trim().isEmpty()) return null;
        return texto.trim().replaceAll("[\\s_]+", " ");
    }

    /** Teléfono que un texto trae entre paréntesis, o null si no tiene. */
    public static String extraerTelefono(String texto) {
        if (texto == null) return null;
        Matcher encontrado = TELEFONO_EN_TEXTO.matcher(texto);
        if (!encontrado.find()) return null;
        String telefono = encontrado.group(1).trim();
        return telefono.isEmpty() ? null : telefono;
    }

    /** El mismo texto sin el teléfono entre paréntesis; null si no quedó nada. */
    public static String sinTelefono(String texto) {
        if (texto == null) return null;
        String resto = TELEFONO_EN_TEXTO.matcher(texto).replaceAll("").trim();
        return resto.isEmpty() ? null : resto;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
}
