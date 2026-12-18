package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaRegistroDTO;
import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerificacionRegistroServiceTest {
    private PersonaRepository personas;
    private PersonaService personaService;
    private EmailService correo;
    private VerificacionRegistroService servicio;

    @BeforeEach
    void preparar() {
        personas = mock(PersonaRepository.class);
        personaService = mock(PersonaService.class);
        correo = mock(EmailService.class);
        when(correo.estaConfigurado()).thenReturn(true);
        when(personaService.codificarClave("clave-segura-2026")).thenReturn("$2a$10$hash-de-prueba");
        servicio = new VerificacionRegistroService(personas, personaService, correo);
    }

    private PersonaRegistroDTO datos(String email) {
        PersonaRegistroDTO datos = new PersonaRegistroDTO();
        datos.setNombre("Ana");
        datos.setApellido("Pérez");
        datos.setEmail(email);
        datos.setPassword("clave-segura-2026");
        return datos;
    }

    private String codigoEnviado() {
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(correo).enviarCodigoVerificacion(anyString(), anyString(), codigo.capture());
        return codigo.getValue();
    }

    @Test
    void laClaveEsperaElCodigoCodificadaYLaCuentaSeCreaConEsaClave() {
        PersonaRegistroDTO datos = datos(" Ana@Ejemplo.com ");
        servicio.solicitar(datos);
        assertEquals("$2a$10$hash-de-prueba", datos.getPassword());
        String codigo = codigoEnviado();
        Persona creada = new Persona("Ana", "Pérez", "ana@ejemplo.com", "$2a$10$hash-de-prueba", "Río Grande");
        when(personaService.crearConClaveCodificada(datos)).thenReturn(creada);

        assertEquals(creada, servicio.confirmar("ANA@ejemplo.com", codigo));
        verify(personaService).crearConClaveCodificada(datos);
        verify(personaService, never()).crear(any());
    }

    @Test
    void unCodigoIncorrectoNoCreaLaCuentaYSeAgotanLosIntentos() {
        servicio.solicitar(datos("ana@ejemplo.com"));
        for (int i = 0; i < 4; i++) {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> servicio.confirmar("ana@ejemplo.com", "000000"));
            assertTrue(error.getMessage().contains("Te quedan"));
        }
        assertThrows(IllegalArgumentException.class, () -> servicio.confirmar("ana@ejemplo.com", "000000"));
        // Tras el quinto error el registro se descartó: ya no existe nada que confirmar.
        assertThrows(IllegalArgumentException.class, () -> servicio.confirmar("ana@ejemplo.com", "123456"));
        verify(personaService, never()).crearConClaveCodificada(any());
    }

    @Test
    void rechazaNombresConNumerosCorreosMalFormadosYClavesDebiles() {
        PersonaRegistroDTO conNumeros = datos("ana@ejemplo.com");
        conNumeros.setNombre("Ana2");
        assertThrows(IllegalArgumentException.class, () -> servicio.solicitar(conNumeros));
        assertThrows(IllegalArgumentException.class, () -> servicio.solicitar(datos("sin-arroba")));
        PersonaRegistroDTO debil = datos("ana@ejemplo.com");
        debil.setPassword("corta1");
        assertThrows(IllegalArgumentException.class, () -> servicio.solicitar(debil));
        verify(correo, never()).enviarCodigoVerificacion(anyString(), anyString(), anyString());
    }

    @Test
    void noPermiteReenviarAntesDeUnMinuto() {
        servicio.solicitar(datos("ana@ejemplo.com"));
        assertThrows(ar.edu.cent35.oficia.configurations.ApiExceptionHandler.DemasiadosIntentosException.class,
                () -> servicio.reenviar("ana@ejemplo.com"));
    }

    @Test
    void rechazaUnCorreoYaRegistrado() {
        when(personas.existsByEmailIgnoreCase("ana@ejemplo.com")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> servicio.solicitar(datos("ana@ejemplo.com")));
        verify(correo, never()).enviarCodigoVerificacion(eq("ana@ejemplo.com"), anyString(), anyString());
    }
}
