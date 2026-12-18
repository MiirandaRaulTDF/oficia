package ar.edu.cent35.oficia.repositories;

import ar.edu.cent35.oficia.models.Persona;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Consultas de perfiles; el controlador no accede directamente a la tabla. */
public interface PersonaRepository extends JpaRepository<Persona, Integer> {
    // El bloqueo evita que dos peticiones consuman el mismo enlace simultáneamente.
    @org.springframework.data.jpa.repository.Lock(javax.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Persona> findByRecuperacionHashAndActivoTrue(String hash);
    @org.springframework.data.jpa.repository.Lock(javax.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Persona p where lower(p.email) = lower(:email) and p.activo = true")
    Optional<Persona> bloquearParaRecuperacion(@org.springframework.data.repository.query.Param("email") String email);
    @EntityGraph(attributePaths = "perfil.habilidades")
    Optional<Persona> findWithHabilidadesByEmailIgnoreCaseAndActivoTrue(String email);
    Optional<Persona> findByEmailIgnoreCaseAndActivoTrue(String email);
    Optional<Persona> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<Persona> findAllByOrderByFechaAltaDesc();
    /** Trae las habilidades en la misma consulta porque los avisos se envían fuera de la transacción. */
    @EntityGraph(attributePaths = "perfil.habilidades")
    List<Persona> findByActivoTrueAndRecibirNotificacionesTrue();
}
