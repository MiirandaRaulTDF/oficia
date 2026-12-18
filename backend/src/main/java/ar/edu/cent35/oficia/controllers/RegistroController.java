package ar.edu.cent35.oficia.controllers;

import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaDTO;
import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaRegistroDTO;
import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.security.LimitadorIntentos;
import ar.edu.cent35.oficia.services.VerificacionRegistroService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.Map;

/** Registro en dos pasos: pedir el código por correo y confirmarlo para crear la cuenta. */
@RestController
@RequestMapping("/api/registro")
public class RegistroController {
    private final VerificacionRegistroService registro;
    private final LimitadorIntentos limitador;

    public RegistroController(VerificacionRegistroService registro, LimitadorIntentos limitador) {
        this.registro = registro;
        this.limitador = limitador;
    }

    /** Paso 1: valida los datos y manda el código de 6 dígitos. Todavía no se crea ninguna cuenta. */
    @PostMapping("/solicitar")
    public Map<String, Object> solicitar(@Valid @RequestBody PersonaRegistroDTO datos, HttpServletRequest request) {
        limitador.consumirCorreo(request.getRemoteAddr());
        int espera = registro.solicitar(datos);
        return respuesta(datos.getEmail(), espera);
    }

    /** Paso 2: con el código correcto se crea la cuenta (el navegador inicia sesión después). */
    @PostMapping("/confirmar")
    public ResponseEntity<PersonaDTO> confirmar(@Valid @RequestBody Confirmacion datos, HttpServletRequest request) {
        limitador.consumirRegistro(request.getRemoteAddr());
        Persona persona = registro.confirmar(datos.getEmail(), datos.getCodigo());
        return ResponseEntity.status(HttpStatus.CREATED).body(new PersonaDTO(persona));
    }

    /** Código nuevo para el mismo registro; hay que esperar un minuto entre envíos. */
    @PostMapping("/reenviar")
    public Map<String, Object> reenviar(@Valid @RequestBody Reenvio datos, HttpServletRequest request) {
        limitador.consumirRegistro(request.getRemoteAddr());
        return respuesta(datos.getEmail(), registro.reenviar(datos.getEmail()));
    }

    private static Map<String, Object> respuesta(String email, int espera) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("mensaje", "Te enviamos un código de 6 dígitos a " + email + ".");
        cuerpo.put("espera_reenvio", espera);
        cuerpo.put("vigencia_minutos", VerificacionRegistroService.MINUTOS_VIGENCIA);
        return cuerpo;
    }

    public static class Confirmacion {
        @NotBlank @Email @Size(max = 254) private String email;
        @NotBlank @Pattern(regexp = "\\d{6}", message = "El código tiene 6 dígitos.") private String codigo;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getCodigo() { return codigo; }
        public void setCodigo(String codigo) { this.codigo = codigo; }
    }

    public static class Reenvio {
        @NotBlank @Email @Size(max = 254) private String email;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
    }
}
