package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.dtos.PersonasDTO.PersonaRegistroDTO;
import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pruebas unitarias de reglas de cuenta sin depender de un MySQL en ejecución. */
class PersonaServiceTest {
    @Test
    void googleNoReemplazaUnaIdentidadYaVinculada() {
        Persona persona = new Persona("Ana", "Prueba", "ana@example.com", null, "Río Grande");
        persona.setGoogleId("google-original");
        when(personas.findByEmailIgnoreCase("ana@example.com")).thenReturn(java.util.Optional.of(persona));
        assertThrows(IllegalArgumentException.class, () ->
                servicio.obtenerOCrearDesdeGoogle("ana@example.com", "Ana Prueba", "", "otro-google"));
        assertEquals("google-original", persona.getGoogleId());
        verify(personas, never()).save(any(Persona.class));
    }

    @Test
    void googleCreaPerfilSinInventarPasswordNiSuscripcion() {
        when(personas.save(any(Persona.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        Persona persona = servicio.obtenerOCrearDesdeGoogle("ANA@example.com", "Ana Prueba", "", "google-123");
        assertEquals("ana@example.com", persona.getEmail());
        assertEquals("google-123", persona.getGoogleId());
        org.junit.jupiter.api.Assertions.assertNull(persona.getPassword());
        assertFalse(persona.isRecibirNotificaciones());
    }
    private PersonaRepository personas;
    private PasswordEncoder encoder;
    private PersonaService servicio;

    @BeforeEach
    void preparar() {
        personas = mock(PersonaRepository.class);
        encoder = mock(PasswordEncoder.class);
        servicio = new PersonaService(personas, encoder, mock(EmailService.class), "http://localhost:8080");
    }

    @Test
    void altaNormalizaCorreoGuardaHashYQuitaHabilidadesDuplicadas() {
        PersonaRegistroDTO datos = new PersonaRegistroDTO();
        datos.setNombre(" Ana ");
        datos.setApellido(" Pérez ");
        datos.setEmail(" ANA@EJEMPLO.COM ");
        datos.setPassword("una-clave-segura-123");
        datos.setHabilidades(Arrays.asList(" Cocina ", "cocina", "Atención al público"));
        datos.setRecibirNotificaciones(true);

        when(personas.existsByEmailIgnoreCase("ana@ejemplo.com")).thenReturn(false);
        when(encoder.encode("una-clave-segura-123")).thenReturn("$2a$hash-de-prueba");
        when(personas.save(any(Persona.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        Persona creada = servicio.crear(datos);

        assertEquals("ana@ejemplo.com", creada.getEmail());
        assertEquals("$2a$hash-de-prueba", creada.getPassword());
        assertEquals(Arrays.asList("Cocina", "Atención al público"), creada.getHabilidades());
        assertTrue(creada.isRecibirNotificaciones());
        verify(encoder).encode("una-clave-segura-123");
    }

    @Test
    void registroRechazaCorreoExistenteAntesDeGuardar() {
        PersonaRegistroDTO datos = new PersonaRegistroDTO();
        datos.setNombre("Ana");
        datos.setApellido("Pérez");
        datos.setEmail("ana@ejemplo.com");
        datos.setPassword("una-clave-segura-123");
        when(personas.existsByEmailIgnoreCase("ana@ejemplo.com")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> servicio.crear(datos));
        verify(personas, never()).save(any(Persona.class));
        verify(encoder, never()).encode(any(CharSequence.class));
    }

    @Test
    void altaRechazaExperienciaNegativa() {
        PersonaRegistroDTO datos = new PersonaRegistroDTO();
        datos.setNombre("Ana");
        datos.setApellido("Pérez");
        datos.setEmail("ana@ejemplo.com");
        datos.setPassword("una-clave-segura-123");
        datos.setAniosExperiencia(-1);
        when(personas.existsByEmailIgnoreCase("ana@ejemplo.com")).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> servicio.crear(datos));
        assertFalse(personas.findByEmailIgnoreCase("ana@ejemplo.com").isPresent());
    }
}
