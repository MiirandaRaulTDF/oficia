package ar.edu.cent35.oficia.services;

import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Punto único de acceso: resuelve cuentas para el login local (correo+clave) y para Google. */
@Service
public class AccesoService implements UserDetailsService, OAuth2UserService<OAuth2UserRequest, OAuth2User> {
    private final PersonaRepository personas;
    private final PersonaService servicioPersonas;
    private final DefaultOAuth2UserService delegado = new DefaultOAuth2UserService();

    public AccesoService(PersonaRepository personas, PersonaService servicioPersonas) {
        this.personas = personas;
        this.servicioPersonas = servicioPersonas;
    }

    /** Login local: Spring Security llama aquí con el correo y compara el hash BCrypt. */
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Persona persona = personas.findByEmailIgnoreCaseAndActivoTrue(email.trim())
                .orElseThrow(() -> new UsernameNotFoundException("No se encontró una cuenta activa."));
        if (persona.getPassword() == null || persona.getPassword().isBlank()) {
            throw new UsernameNotFoundException("Esta cuenta inicia sesión mediante Google.");
        }
        return new User(persona.getEmail(), persona.getPassword(), autoridad(persona));
    }

    /** Login con Google: sólo acepta correo verificado y vincula la cuenta por el ID estable "sub". */
    @Override
    public OAuth2User loadUser(OAuth2UserRequest solicitud) throws OAuth2AuthenticationException {
        OAuth2User usuarioGoogle = delegado.loadUser(solicitud);
        Map<String, Object> datos = usuarioGoogle.getAttributes();
        String email = texto(datos.get("email"));
        String googleId = texto(datos.get("sub"));
        if (!Boolean.TRUE.equals(datos.get("email_verified")) || email.isBlank() || googleId.isBlank()) {
            throw new OAuth2AuthenticationException("Google no confirmó un correo válido.");
        }
        Persona persona;
        try {
            persona = servicioPersonas.obtenerOCrearDesdeGoogle(email, texto(datos.get("name")),
                    texto(datos.get("picture")), googleId);
        } catch (IllegalArgumentException ex) {
            throw new OAuth2AuthenticationException(new OAuth2Error("account_unavailable"),
                    "No se pudo vincular la cuenta de Google.", ex);
        }
        Set<GrantedAuthority> autoridades = new HashSet<>(usuarioGoogle.getAuthorities());
        autoridades.addAll(autoridad(persona));
        return new DefaultOAuth2User(autoridades, datos, "email");
    }

    /** El rol de dominio (TipoUsuario) se convierte en la autoridad ROLE_xxx de Spring. */
    private List<GrantedAuthority> autoridad(Persona persona) {
        String rol = persona.getTipo() == null ? "PERSONA" : persona.getTipo().name();
        return Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    private String texto(Object valor) {
        return valor == null ? "" : String.valueOf(valor).trim();
    }
}
