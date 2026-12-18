package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;

/**
 * Qué se mide y cómo: "Tasa del mercado de trabajo" / "tasa_desocupacion", en porcentaje, publicado por tal fuente.
 * La unidad, la fuente y la periodicidad dependen del indicador y no de cada medición, por eso se guardan
 * una sola vez acá y las mediciones ({@link EstadisticaIpiec}) sólo apuntan a este registro (3FN).
 */
@Entity
@Table(name = "indicador", uniqueConstraints = @UniqueConstraint(columnNames = {"tema", "serie"}))
public class Indicador {
    /** Cada cuánto se publica el dato; sirve para armar el texto del período a partir de la fecha. */
    public enum Periodicidad { MENSUAL, TRIMESTRAL, ANUAL }

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO, generator = "native")
    @GenericGenerator(name = "native", strategy = "native")
    private Integer id;

    /** Tema general, por ejemplo "Tasa del mercado de trabajo". */
    @Column(nullable = false, length = 120) private String tema;
    /** Columna concreta del tema, por ejemplo "tasa_desocupacion". */
    @Column(nullable = false, length = 80) private String serie;
    @Column(length = 30) private String unidad;
    @Column(length = 150) private String fuente;
    @Enumerated(EnumType.STRING) @Column(length = 12) private Periodicidad periodicidad;

    public Indicador() { }

    public Indicador(String tema, String serie) {
        this.tema = tema;
        this.serie = serie;
    }

    /** Nombre completo con el formato que ya usaban Gemini y las pantallas: "tema: serie". */
    public String getNombre() { return tema + ": " + serie; }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getTema() { return tema; }
    public void setTema(String tema) { this.tema = tema; }
    public String getSerie() { return serie; }
    public void setSerie(String serie) { this.serie = serie; }
    public String getUnidad() { return unidad; }
    public void setUnidad(String unidad) { this.unidad = unidad; }
    public String getFuente() { return fuente; }
    public void setFuente(String fuente) { this.fuente = fuente; }
    public Periodicidad getPeriodicidad() { return periodicidad; }
    public void setPeriodicidad(Periodicidad periodicidad) { this.periodicidad = periodicidad; }
}
