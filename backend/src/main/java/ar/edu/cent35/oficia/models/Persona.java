package ar.edu.cent35.oficia.models;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Table;
import javax.persistence.JoinColumn;
import javax.persistence.OneToOne;
import java.util.List;

/**
 * Persona que usa OficIA. Guarda solo lo que la identifica (nombre, apellido, localidad,
 * aviso de novedades); el acceso a la cuenta lo aporta Usuario y los datos de orientación
 * viven en PerfilLaboral. Un administrador también es una Persona, distinguida por el rol.
 */
@Entity
@Table(name = "persona")
public class Persona extends Usuario {
    @Column(nullable = false, length = 100)
    private String nombre;
    @Column(nullable = false, length = 100)
    private String apellido;
    @Column(length = 120)
    private String localidad;
    /** Preferencia explícita para avisos de nuevas oportunidades de formación. */
    @Column(nullable = false)
    private boolean recibirNotificaciones;

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "perfil_id")
    private PerfilLaboral perfil = new PerfilLaboral();

    public Persona() {
        super();
        setTipo(TipoUsuario.PERSONA);
    }

    /** Construye una persona y define su tipo para las consultas polimórficas. */
    public Persona(String nombre, String apellido, String email, String password, String localidad) {
        super(email, password, TipoUsuario.PERSONA);
        this.nombre = nombre;
        this.apellido = apellido;
        this.localidad = localidad;
    }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getApellido() { return apellido; }
    public void setApellido(String apellido) { this.apellido = apellido; }
    public String getLocalidad() { return localidad; }
    public void setLocalidad(String localidad) { this.localidad = localidad; }
    public boolean isRecibirNotificaciones() { return recibirNotificaciones; }
    public void setRecibirNotificaciones(boolean recibirNotificaciones) { this.recibirNotificaciones = recibirNotificaciones; }

    public PerfilLaboral getPerfil() {
        if (perfil == null) perfil = new PerfilLaboral();
        return perfil;
    }

    // Atajos al perfil: el resto del código sigue pidiendo estos datos a la Persona.
    public Integer getAniosExperiencia() { return getPerfil().getAniosExperiencia(); }
    public void setAniosExperiencia(Integer valor) { getPerfil().setAniosExperiencia(valor); }
    public String getSectorPrevio() { return getPerfil().getSectorPrevio(); }
    public void setSectorPrevio(String valor) { getPerfil().setSectorPrevio(valor); }
    public String getNivelEducativo() { return getPerfil().getNivelEducativo(); }
    public void setNivelEducativo(String valor) { getPerfil().setNivelEducativo(valor); }
    public String getDisponibilidadHoraria() { return getPerfil().getDisponibilidadHoraria(); }
    public void setDisponibilidadHoraria(String valor) { getPerfil().setDisponibilidadHoraria(valor); }
    public String getSituacionActual() { return getPerfil().getSituacionActual(); }
    public void setSituacionActual(String valor) { getPerfil().setSituacionActual(valor); }
    public String getIntereses() { return getPerfil().getIntereses(); }
    public void setIntereses(String valor) { getPerfil().setIntereses(valor); }
    public String getComentarioLibre() { return getPerfil().getComentarioLibre(); }
    public void setComentarioLibre(String valor) { getPerfil().setComentarioLibre(valor); }
    public List<String> getHabilidades() { return getPerfil().getHabilidades(); }
    public void setHabilidades(List<String> valor) { getPerfil().setHabilidades(valor); }
    public void agregarHabilidad(String valor) { getPerfil().agregarHabilidad(valor); }
}
