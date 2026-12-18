package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;
import javax.persistence.*;
import java.time.LocalDate;

/**
 * Una medición: el valor de un {@link Indicador} en una fecha y, si corresponde, para una dimensión.
 * Todo lo que depende del indicador (nombre, unidad, fuente) se lee de él; acá sólo queda lo propio de la medición.
 */
@Entity
@Table(name = "estadistica_ipiec")
public class EstadisticaIpiec {
    @Id @GeneratedValue(strategy=GenerationType.AUTO,generator="native") @GenericGenerator(name="native",strategy="native")
    private Integer id;
    @ManyToOne(optional = false) private Indicador indicador;
    /** Rama o nivel de instrucción; null en los indicadores sin desagregación (las tasas del mercado de trabajo). */
    @ManyToOne private DimensionEstadistica dimension;
    private LocalDate fecha;
    private Double valor;

    public EstadisticaIpiec() { }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id=id; }

    public Indicador getIndicador() { return indicador; }
    public void setIndicador(Indicador indicador) { this.indicador=indicador; }

    public DimensionEstadistica getDimension() { return dimension; }
    public void setDimension(DimensionEstadistica dimension) { this.dimension=dimension; }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha=fecha; }

    public Double getValor() { return valor; }
    public void setValor(Double valor) { this.valor=valor; }

    // ---- Datos derivados: no son columnas, se calculan desde la fecha y las relaciones ----

    /** Texto del período ("2025 T1", "2025/03" o "2025") armado con la fecha y la periodicidad del indicador. */
    public String getPeriodo() {
        if (fecha == null) return "sin período";
        Indicador.Periodicidad periodicidad = indicador == null ? null : indicador.getPeriodicidad();
        if (periodicidad == Indicador.Periodicidad.MENSUAL) {
            return fecha.getYear() + "/" + String.format("%02d", fecha.getMonthValue());
        }
        if (periodicidad == Indicador.Periodicidad.TRIMESTRAL) {
            return fecha.getYear() + " T" + ((fecha.getMonthValue() - 1) / 3 + 1);
        }
        return String.valueOf(fecha.getYear());
    }

    public String getNombreIndicador() { return indicador == null ? null : indicador.getNombre(); }
    public String getUnidad() { return indicador == null ? null : indicador.getUnidad(); }
    public String getFuente() { return indicador == null ? null : indicador.getFuente(); }
    public String getNombreDimension() { return dimension == null ? null : dimension.getNombre(); }
}
