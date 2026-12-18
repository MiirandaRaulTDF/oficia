package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;
import javax.persistence.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Datos de orientación de una Persona: experiencia, estudios, disponibilidad, intereses y habilidades.
 * Se guardan aparte porque cambian seguido y no identifican a la persona: son la entrada
 * del análisis (IA o local) y no deben mezclarse con nombre, apellido y localidad.
 */
@Entity
@Table(name = "perfil_laboral")
public class PerfilLaboral {
    @Id @GeneratedValue(strategy = GenerationType.AUTO, generator = "native") @GenericGenerator(name = "native", strategy = "native")
    private Integer id;
    private Integer aniosExperiencia;
    private String sectorPrevio;
    private String nivelEducativo;
    private String disponibilidadHoraria;
    private String situacionActual;
    @Column(length = 300) private String intereses;
    @Column(length = 1200) private String comentarioLibre;
    /** Habilidades escritas por la persona; JPA las guarda en la tabla perfil_laboral_habilidades. */
    @ElementCollection private List<String> habilidades = new ArrayList<>();

    public Integer getId() { return id; }

    public Integer getAniosExperiencia() { return aniosExperiencia; }
    public void setAniosExperiencia(Integer aniosExperiencia) {
        if (aniosExperiencia != null && aniosExperiencia < 0) throw new IllegalArgumentException("La experiencia no puede ser negativa.");
        this.aniosExperiencia = aniosExperiencia;
    }
    public String getSectorPrevio() { return sectorPrevio; }
    public void setSectorPrevio(String sectorPrevio) { this.sectorPrevio = sectorPrevio; }
    public String getNivelEducativo() { return nivelEducativo; }
    public void setNivelEducativo(String nivelEducativo) { this.nivelEducativo = nivelEducativo; }
    public String getDisponibilidadHoraria() { return disponibilidadHoraria; }
    public void setDisponibilidadHoraria(String disponibilidadHoraria) { this.disponibilidadHoraria = disponibilidadHoraria; }
    public String getSituacionActual() { return situacionActual; }
    public void setSituacionActual(String situacionActual) { this.situacionActual = situacionActual; }
    public String getIntereses() { return intereses; }
    public void setIntereses(String intereses) { this.intereses = intereses; }
    public String getComentarioLibre() { return comentarioLibre; }
    public void setComentarioLibre(String comentarioLibre) { this.comentarioLibre = comentarioLibre; }
    public List<String> getHabilidades() { return habilidades; }
    public void setHabilidades(List<String> habilidades) {
        this.habilidades = habilidades == null ? new ArrayList<>() : new ArrayList<>(habilidades);
    }
    /** Agrega habilidad sin duplicarla por diferencia de mayúsculas y espacios. */
    public void agregarHabilidad(String habilidad) {
        if (habilidad == null || habilidad.trim().isEmpty()) return;
        boolean existe = habilidades.stream().anyMatch(actual -> actual.equalsIgnoreCase(habilidad.trim()));
        if (!existe) habilidades.add(habilidad.trim());
    }
}
