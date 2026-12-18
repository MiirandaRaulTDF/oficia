package ar.edu.cent35.oficia.dtos;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * Cuerpos de petición chicos (uno o dos campos) agrupados en un solo archivo.
 * Cada clase interna es lo que llega por JSON a un endpoint concreto; las validaciones
 * se aplican con @Valid antes de entrar al servicio.
 */
public final class SolicitudesDTO {
    private SolicitudesDTO() { }

    /** POST /api/auth/login */
    public static class Login {
        @NotBlank @Email @Size(max = 254) private String email;
        @NotBlank @Size(max = 72) private String password;
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    /** PUT /api/personas/me/clave */
    public static class CambioClave {
        @NotBlank @Size(max = 72) private String actual;
        @NotBlank @Size(min = 10, max = 72) private String nueva;
        public String getActual() { return actual; }
        public void setActual(String actual) { this.actual = actual; }
        public String getNueva() { return nueva; }
        public void setNueva(String nueva) { this.nueva = nueva; }
    }

    /** POST /api/auth/recuperacion: correo al que se enviará el enlace si existe una cuenta local activa. */
    public static class RecuperacionSolicitud {
        @NotBlank @Email @Size(max = 254) private String email;
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
    }

    /** POST /api/auth/recuperacion/confirmar: el token acredita posesión del correo, no da sesión. */
    public static class RecuperacionConfirmacion {
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") private String token;
        @NotBlank @Size(min = 10, max = 72) private String nueva;
        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
        public String getNueva() { return nueva; }
        public void setNueva(String nueva) { this.nueva = nueva; }
    }

    /** PATCH /api/admin/usuarios/{id}/estado: activa o suspende una cuenta sin borrarla. */
    public static class EstadoCuenta {
        @NotNull(message = "Indicá si la cuenta debe quedar activa.") private Boolean activo;
        public boolean isActivo() { return Boolean.TRUE.equals(activo); }
        public void setActivo(Boolean activo) { this.activo = activo; }
    }

    /** POST /api/enviar-resultado: sólo viaja el ID de la ruta; el servidor arma el contenido. */
    public static class EnviarResultado {
        @Email @Size(max = 254) private String email;
        @NotNull(message = "Indicá qué ruta querés recibir.") @Positive private Integer evaluacionId;
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public Integer getEvaluacionId() { return evaluacionId; }
        public void setEvaluacionId(Integer evaluacionId) { this.evaluacionId = evaluacionId; }
    }

    /** Estructura uniforme de error que permite al frontend mostrar mensajes REST claros. */
    public static class ApiErrorDTO {
        private LocalDateTime fecha = LocalDateTime.now();
        private int status;
        private String error;
        private String mensaje;
        private String ruta;

        public ApiErrorDTO() { }

        public ApiErrorDTO(int status, String error, String mensaje, String ruta) {
            this.status = status;
            this.error = error;
            this.mensaje = mensaje;
            this.ruta = ruta;
        }

        public LocalDateTime getFecha() { return fecha; }
        public int getStatus() { return status; }
        public String getError() { return error; }
        public String getMensaje() { return mensaje; }
        public String getRuta() { return ruta; }
    }
}
