package ar.edu.cent35.oficia.dtos;

import ar.edu.cent35.oficia.models.Persona;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.validation.constraints.Email;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Datos personales: la vista pública de la cuenta y los cuerpos de alta y de edición del perfil. */
public final class  PersonasDTO {
    private PersonasDTO() { }

    /** Respuesta segura del perfil: no expone la contraseña ni su hash. */
    public static class PersonaDTO {
        private Integer id;
        private Integer aniosExperiencia;
        private String nombre;
        private String apellido;
        private String email;
        private String localidad;
        private String sectorPrevio;
        private String nivelEducativo;
        private String disponibilidadHoraria;
        private String situacionActual;
        private String intereses;
        private String comentarioLibre;
        private String avatarUrl;
        private String tipo;
        private LocalDateTime fechaAlta;
        private boolean activo;
        private boolean recibirNotificaciones;
        private boolean cuentaGoogle;
        private List<String> habilidades = new ArrayList<>();

        public PersonaDTO() { }

        /** Mapea sólo datos que el dueño del perfil o el administrador pueden consultar. */
        public PersonaDTO(Persona persona) {
            id = persona.getId();
            aniosExperiencia = persona.getAniosExperiencia();
            nombre = persona.getNombre();
            apellido = persona.getApellido();
            email = persona.getEmail();
            localidad = persona.getLocalidad();
            sectorPrevio = persona.getSectorPrevio();
            nivelEducativo = persona.getNivelEducativo();
            disponibilidadHoraria = persona.getDisponibilidadHoraria();
            situacionActual = persona.getSituacionActual();
            intereses = persona.getIntereses();
            comentarioLibre = persona.getComentarioLibre();
            avatarUrl = persona.getAvatarUrl();
            tipo = persona.getTipo() == null ? null : persona.getTipo().name();
            fechaAlta = persona.getFechaAlta();
            activo = persona.isActivo();
            recibirNotificaciones = persona.isRecibirNotificaciones();
            cuentaGoogle = persona.getGoogleId() != null && !persona.getGoogleId().trim().isEmpty();
            habilidades = persona.getHabilidades() == null
                    ? new ArrayList<>() : new ArrayList<>(persona.getHabilidades());
        }

        public Integer getId() { return id; }
        public Integer getAniosExperiencia() { return aniosExperiencia; }
        public String getNombre() { return nombre; }
        public String getApellido() { return apellido; }
        public String getEmail() { return email; }
        public String getLocalidad() { return localidad; }
        public String getSectorPrevio() { return sectorPrevio; }
        public String getNivelEducativo() { return nivelEducativo; }
        public String getDisponibilidadHoraria() { return disponibilidadHoraria; }
        public String getSituacionActual() { return situacionActual; }
        public String getIntereses() { return intereses; }
        public String getComentarioLibre() { return comentarioLibre; }
        public String getAvatarUrl() { return avatarUrl; }
        public String getTipo() { return tipo; }
        public LocalDateTime getFechaAlta() { return fechaAlta; }
        public boolean isActivo() { return activo; }
        public boolean isRecibirNotificaciones() { return recibirNotificaciones; }
        public boolean isCuentaGoogle() { return cuentaGoogle; }
        public List<String> getHabilidades() { return habilidades; }
    }

    /**
     * Registro = los datos editables del perfil + correo y clave. Hereda de
     * PersonaActualizacionDTO para no repetir campos; nombre y apellido pasan a ser obligatorios.
     * No se usa como respuesta, para no filtrar la clave.
     */
    public static class PersonaRegistroDTO extends PersonaActualizacionDTO {
        @NotBlank @Email @Size(max = 254) private String email;
        @NotBlank @Size(min = 10, max = 72) private String password;

        @Override @NotBlank public String getNombre() { return super.getNombre(); }
        @Override @NotBlank public String getApellido() { return super.getApellido(); }

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    /** Campos editables del perfil (identidad + perfil laboral); el correo y el rol no se cambian desde acá. */
    public static class PersonaActualizacionDTO {
        @Size(max = 100) private String nombre;
        @Size(max = 100) private String apellido;
        @Size(max = 120) private String localidad;
        @Size(max = 120) private String sectorPrevio;
        @Size(max = 120) private String nivelEducativo;
        @Size(max = 120) private String disponibilidadHoraria;
        @Size(max = 120) private String situacionActual;
        @Size(max = 300) private String intereses;
        @Size(max = 1200) private String comentarioLibre;
        @Min(0) @Max(80) private Integer aniosExperiencia;
        @Size(max = 40) private List<@Size(max = 80) String> habilidades = new ArrayList<>();
        private boolean recibirNotificaciones;

        public String getNombre() { return nombre; }
        public void setNombre(String nombre) { this.nombre = nombre; }
        public String getApellido() { return apellido; }
        public void setApellido(String apellido) { this.apellido = apellido; }
        public String getLocalidad() { return localidad; }
        public void setLocalidad(String localidad) { this.localidad = localidad; }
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
        public Integer getAniosExperiencia() { return aniosExperiencia; }
        public void setAniosExperiencia(Integer aniosExperiencia) { this.aniosExperiencia = aniosExperiencia; }
        public List<String> getHabilidades() { return habilidades; }
        public void setHabilidades(List<String> habilidades) {
            this.habilidades = habilidades == null ? new ArrayList<>() : habilidades;
        }
        public boolean isRecibirNotificaciones() { return recibirNotificaciones; }
        public void setRecibirNotificaciones(boolean recibirNotificaciones) {
            this.recibirNotificaciones = recibirNotificaciones;
        }
    }
}
