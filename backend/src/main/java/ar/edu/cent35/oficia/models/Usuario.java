package ar.edu.cent35.oficia.models;

import org.hibernate.annotations.GenericGenerator;
import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Raíz de todas las cuentas que pueden iniciar sesión. Guarda sólo lo que cualquier
 * cuenta necesita para autenticarse (correo, clave, rol, estado, sesión y recuperación);
 * los datos de la persona (nombre, apellido, localidad) viven en la subclase Persona.
 * La estrategia JOINED crea la tabla `usuario` y la tabla `persona` unida por el mismo ID;
 * si algún día aparece otro tipo de cuenta, se agrega como otra subclase.
 */
@Entity
@Table(name = "usuario")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Usuario {
    /** Roles de cuenta. Ambos son personas; el rol decide qué puede hacer en el sistema. */
    public enum TipoUsuario { PERSONA, ADMINISTRADOR }


    /** La identidad compartida se genera usando exactamente el estilo de la cátedra. */
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO, generator = "native")
    @GenericGenerator(name = "native", strategy = "native")
    private Integer id;

    @Column(unique = true, nullable = false, length = 190)
    private String email;

    /** Hash BCrypt. Es null en cuentas creadas sólo con Google. */
    @Column(length = 100)
    private String password;

    /** Rol de la cuenta. Es necesario porque un administrador es una Persona con otro rol. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoUsuario tipo;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(length = 2048)
    private String avatarUrl;

    @Column(unique = true, length = 200)
    private String googleId;

    private LocalDateTime fechaAlta;
    private LocalDateTime fechaBaja;

    /** Se incrementa en cada login, cambio de clave o baja: invalida las sesiones anteriores. */
    private Integer versionSesion = 0;

    // Recuperación de contraseña: se guarda sólo la huella SHA-256 del enlace, nunca el token.
    @Column(length = 64)
    private String recuperacionHash;
    private LocalDateTime recuperacionVence;
    private LocalDateTime recuperacionSolicitada;

    /** Hibernate requiere constructor sin argumentos para reconstruir objetos desde filas. */
    protected Usuario() { this.fechaAlta = LocalDateTime.now(); }

    /** Inicializa los datos de acceso al crear una cuenta especializada. */
    protected Usuario(String email, String password, TipoUsuario tipo) {
        setEmail(email);
        this.password = password;
        this.tipo = tipo;
        this.activo = true;
        this.fechaAlta = LocalDateTime.now();
    }

    /** Asegura fechas consistentes aunque Hibernate use el constructor vacío. */
    @PrePersist
    protected void inicializarFechas() {
        if (fechaAlta == null) fechaAlta = LocalDateTime.now();
        if (activo) fechaBaja = null;
    }

    /** Cambiar credenciales revoca las sesiones anteriores en la siguiente petición. */
    public int getVersionSesion() { return versionSesion == null ? 0 : versionSesion; }
    public void revocarSesiones() { versionSesion = getVersionSesion() + 1; }

    public String getRecuperacionHash() { return recuperacionHash; }
    public LocalDateTime getRecuperacionVence() { return recuperacionVence; }
    public LocalDateTime getRecuperacionSolicitada() { return recuperacionSolicitada; }

    /** El enlace vence a los 20 minutos de pedirlo. */
    public void prepararRecuperacion(String hash, LocalDateTime ahora) {
        recuperacionHash = hash;
        recuperacionSolicitada = ahora;
        recuperacionVence = ahora.plusMinutes(20);
    }
    public void cancelarRecuperacion() { recuperacionHash = null; recuperacionVence = null; }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    /** Correo único que se usa como nombre de usuario; siempre se guarda en minúsculas. */
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email == null ? null : email.trim().toLowerCase(Locale.ROOT); }

    /** La capa de servicio debe guardar aquí únicamente el hash BCrypt, nunca texto plano. */
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public TipoUsuario getTipo() { return tipo; }
    public void setTipo(TipoUsuario tipo) { this.tipo = tipo; }

    /** Las cuentas inactivas no pueden autenticarse, pero permanecen para auditoría (baja lógica). */
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) {
        this.activo = activo;
        this.fechaBaja = activo ? null : LocalDateTime.now();
    }

    /** Foto opcional de Google o una imagen elegida por la persona. */
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public String getGoogleId() { return googleId; }
    public void setGoogleId(String googleId) { this.googleId = googleId; }
    public LocalDateTime getFechaAlta() { return fechaAlta; }
    public void setFechaAlta(LocalDateTime fechaAlta) { this.fechaAlta = fechaAlta; }
    public LocalDateTime getFechaBaja() { return fechaBaja; }
    public void setFechaBaja(LocalDateTime fechaBaja) { this.fechaBaja = fechaBaja; }
}
