package ar.edu.cent35.oficia.configurations;

import ar.edu.cent35.oficia.dtos.SolicitudesDTO.ApiErrorDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import javax.servlet.http.HttpServletRequest;
import javax.validation.ConstraintViolationException;
import java.util.stream.Collectors;

/** Traduce fallos previsibles a respuestas REST que el frontend pueda explicar. */
@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** Una misma dirección repitió demasiado una acción sensible: se responde HTTP 429. */
    public static class DemasiadosIntentosException extends RuntimeException {
        public DemasiadosIntentosException(String mensaje) { super(mensaje); }
    }

    /** Falla de un servicio externo (SMTP, Gemini) o falta de configuración: se responde HTTP 503. */
    public static class ServicioExternoException extends RuntimeException {
        public ServicioExternoException(String mensaje) { super(mensaje); }
        public ServicioExternoException(String mensaje, Throwable causa) { super(mensaje, causa); }
    }

    /** Un ID con letras es entrada inválida, no un error inesperado del servidor. */
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorDTO> tipoInvalido(HttpServletRequest request) {
        return ResponseEntity.badRequest().body(new ApiErrorDTO(400,
                "Parámetro inválido", "Revisá el formato de los parámetros de la dirección.", request.getRequestURI()));
    }

    /** Devuelve los errores de los campos marcados con anotaciones de validación. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorDTO> datosInvalidos(MethodArgumentNotValidException error,
                                                      HttpServletRequest request) {
        String detalle = error.getBindingResult().getFieldErrors().stream()
                .map(campo -> campo.getField() + ": " + campo.getDefaultMessage())
                .distinct().collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(new ApiErrorDTO(400,
                "Validación fallida", detalle, request.getRequestURI()));
    }

    /** Atiende parámetros inválidos en rutas o consultas, además del cuerpo JSON. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorDTO> parametroInvalido(ConstraintViolationException error,
                                                        HttpServletRequest request) {
        return ResponseEntity.badRequest().body(new ApiErrorDTO(400,
                "Parámetro inválido", error.getMessage(), request.getRequestURI()));
    }

    /** Responde 400 cuando el JSON tiene un tipo incorrecto o no puede convertirse. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorDTO> jsonInvalido(HttpServletRequest request) {
        return ResponseEntity.badRequest().body(new ApiErrorDTO(400,
                "JSON inválido", "Revisá los tipos y el formato del cuerpo enviado.", request.getRequestURI()));
    }

    /** Las reglas del servicio también devuelven 400 con un mensaje orientativo. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorDTO> solicitudInvalida(IllegalArgumentException error,
                                                         HttpServletRequest request) {
        return ResponseEntity.badRequest().body(new ApiErrorDTO(400,
                "Solicitud inválida", error.getMessage(), request.getRequestURI()));
    }

    /**
     * Correo u otro servicio externo sin configurar o caído. Sólo se usa la excepción
     * propia: una IllegalStateException de Spring o Hibernate es un error interno y
     * su mensaje no debe llegar al navegador.
     */
    @ExceptionHandler(ServicioExternoException.class)
    public ResponseEntity<ApiErrorDTO> servicioNoDisponible(ServicioExternoException error,
                                                            HttpServletRequest request) {
        LOG.warn("Servicio externo no disponible en {}: {}", request.getRequestURI(), error.getMessage(), error.getCause());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ApiErrorDTO(503,
                "Servicio no disponible", error.getMessage(), request.getRequestURI()));
    }

    /** Demasiados intentos desde la misma dirección: 429 en lugar de seguir procesando. */
    @ExceptionHandler(DemasiadosIntentosException.class)
    public ResponseEntity<ApiErrorDTO> demasiadosIntentos(DemasiadosIntentosException error,
                                                          HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(new ApiErrorDTO(429,
                "Demasiados intentos", error.getMessage(), request.getRequestURI()));
    }

    /** Un método HTTP que la ruta no acepta (por ejemplo PUT en /api/health) es 405, no 500. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorDTO> metodoNoPermitido(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(new ApiErrorDTO(405,
                "Método no permitido", "Esta ruta no admite el método " + request.getMethod() + ".",
                request.getRequestURI()));
    }

    /** El cuerpo debe enviarse como JSON. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorDTO> formatoNoSoportado(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(new ApiErrorDTO(415,
                "Formato no soportado", "Enviá el cuerpo con Content-Type: application/json.",
                request.getRequestURI()));
    }

    /** Falta un parámetro obligatorio de la dirección. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorDTO> parametroFaltante(MissingServletRequestParameterException error,
                                                        HttpServletRequest request) {
        return ResponseEntity.badRequest().body(new ApiErrorDTO(400,
                "Parámetro faltante", "Falta el parámetro " + error.getParameterName() + ".",
                request.getRequestURI()));
    }

    /** Evita devolver detalles SQL cuando una restricción única detecta un duplicado. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorDTO> conflictoDeDatos(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiErrorDTO(409,
                "Conflicto de datos", "El registro ya existe o contradice una relación vigente.",
                request.getRequestURI()));
    }

    /** Mensaje genérico: no revela SQL, credenciales, URLs ni trazas a quien consume la API. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorDTO> errorInterno(Exception error, HttpServletRequest request) {
        // El detalle queda sólo en el log del servidor; al navegador no se le devuelve.
        LOG.error("Error interno en {} {}", request.getMethod(), request.getRequestURI(), error);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ApiErrorDTO(500,
                "Error interno", "No se pudo completar la operación solicitada.",
                request.getRequestURI()));
    }
}
