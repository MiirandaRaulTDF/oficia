package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;
import javax.persistence.*;
import java.text.Normalizer;
import java.util.Locale;

/** Tabla maestra que clasifica talleres, cursos cortos y carreras. */
@Entity
@Table(name = "categoria_curso")
public class CategoriaCurso {
    /** ID autonumérico según la estrategia solicitada por la cátedra. */
    @Id @GeneratedValue(strategy=GenerationType.AUTO,generator="native") @GenericGenerator(name="native",strategy="native")
    private Integer id;
    @Column(nullable=false,length=120) private String nombre;
    @Column(length=1000) private String descripcion;

    public CategoriaCurso() { }
    public CategoriaCurso(String nombre,String descripcion){this.nombre=nombre;this.descripcion=descripcion;}
    /**
     * Nombre único con el que se guarda cada tipo de curso: minúsculas, sin tildes y con guion bajo
     * en lugar de espacios ("Formación profesional" y "formacion_profesional" dan lo mismo).
     * Así una misma categoría nunca queda repetida por escribirse distinto.
     * Devuelve null si el texto está vacío.
     */
    public static String nombreCanonico(String texto) {
        if (texto == null || texto.trim().isEmpty()) return null;
        String sinTildes = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).replaceAll("[\\s_]+", "_");
    }
    /** Clave primaria utilizada por relaciones de curso. */
    public Integer getId(){return id;}
    public void setId(Integer id){this.id=id;}
    /** Nombre visible en filtros y resultados. */
    public String getNombre(){return nombre;}
    public void setNombre(String nombre){this.nombre=nombre==null?null:nombre.trim();}
    /** Descripción funcional de la categoría. */
    public String getDescripcion(){return descripcion;}
    public void setDescripcion(String descripcion){this.descripcion=descripcion;}
}
