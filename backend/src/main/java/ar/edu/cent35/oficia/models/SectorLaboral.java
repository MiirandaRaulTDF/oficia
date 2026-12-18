package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/** Catálogo amplio de rubros: gastronomía, servicios, tecnología, oficios y otros. */
@Entity
// El nombre físico anterior era `sector_industrial`; database/migracion-modelo.sql lo renombra sin perder datos.
@Table(name = "sector_laboral")
public class SectorLaboral {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO, generator = "native")
    @GenericGenerator(name = "native", strategy = "native")
    private Integer id;

    @Column(nullable = false, unique = true, length = 150)
    private String nombre;

    @Column(length = 1500)
    private String descripcion;

    public SectorLaboral() { }
    public SectorLaboral(String nombre, String descripcion) {
        this.nombre = nombre;
        this.descripcion = descripcion;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre == null ? null : nombre.trim(); }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
}
