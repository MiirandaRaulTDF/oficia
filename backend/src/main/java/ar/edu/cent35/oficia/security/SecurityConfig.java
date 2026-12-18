package ar.edu.cent35.oficia.security;

import ar.edu.cent35.oficia.models.Persona;
import ar.edu.cent35.oficia.repositories.PersonaRepository;
import ar.edu.cent35.oficia.services.AccesoService;
import ar.edu.cent35.oficia.services.PersonaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Configuración de seguridad para API REST con sesión de servidor.
 * CSRF se desactiva por la convención de la cátedra. JSON, CORS y SameSite no
 * sustituyen por completo esa protección: debe revisarse antes de publicar.
 */
@Configuration
public class SecurityConfig {
    private final boolean googleHabilitado;
    private final String frontendUrl;

    public SecurityConfig(@Value("${oficia.auth.google.enabled:false}") boolean googleHabilitado,
                          @Value("${oficia.frontend.url:http://localhost:8080}") String frontendUrl) {
        this.googleHabilitado = googleHabilitado;
        this.frontendUrl = frontendUrl;
    }

    /** BCrypt guarda un hash lento y con sal; nunca persiste la clave que escribió la persona. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Expone el AuthenticationManager para que el endpoint JSON pueda iniciar una sesión. */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuracion)
            throws Exception {
        return configuracion.getAuthenticationManager();
    }

    /** Permite cookies de sesión sólo desde los orígenes conocidos del frontend local. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${oficia.cors.allowed-origins:http://localhost:5500,http://127.0.0.1:5500,http://localhost:8080}") String origenes) {
        CorsConfiguration cors = new CorsConfiguration();
        List<String> permitidos = Arrays.stream(origenes.split(","))
                .map(String::trim).filter(valor -> !valor.isEmpty()).collect(Collectors.toList());
        cors.setAllowedOrigins(permitidos);
        cors.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(Collections.singletonList("*"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource origen = new UrlBasedCorsConfigurationSource();
        origen.registerCorsConfiguration("/**", cors);
        return origen;
    }

    /** Define qué partes son públicas, cuáles requieren sesión y qué rutas son sólo de administración. */
    @Bean
    public SecurityFilterChain filterChain(
            org.springframework.security.config.annotation.web.builders.HttpSecurity http,
            AccesoService googleUserService,
            PersonaRepository personas,
            PersonaService servicioPersonas,
            @Value("${oficia.cors.allowed-origins:http://localhost:5500,http://127.0.0.1:5500,http://localhost:8080}") String origenesCors) throws Exception {
        http.addFilterAfter(new SesionVigenteFilter(personas),
                org.springframework.security.web.context.SecurityContextPersistenceFilter.class);
        // Segunda defensa contra CSRF: una petición que cambia datos y trae un Origin ajeno se rechaza.
        http.addFilterBefore(new OrigenConfiableFilter(origenesConfiables(origenesCors)),
                org.springframework.security.web.context.SecurityContextPersistenceFilter.class);
        http.csrf().disable()
                .headers().frameOptions().sameOrigin()
                .and()
                .cors()
                .and()
                .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .and()
                .authorizeRequests()
                // Archivos del front (HTML, CSS y JS de static/): públicos; los datos protegidos están en /api.
                .antMatchers("/", "/*.html", "/*.css", "/*.js", "/logos/**", "/imagenes/**", "/fonts/**", "/vendor/**", "/data/**",
                        "/analytics.json", "/api/health",
                        "/api/auth/login", "/api/auth/google/estado", "/api/auth/recuperacion/**",
                        "/api/registro/**", "/api/enviar-resultado",
                        "/oauth2/**", "/login/oauth2/**").permitAll()
                .antMatchers(HttpMethod.GET, "/api/cursos/**", "/api/estadisticas")
                .permitAll()
                .antMatchers(HttpMethod.POST, "/api/evaluaciones", "/api/orientacion-juvenil",
                        "/api/entrevista/preguntas", "/api/entrevista/devolucion", "/api/analisis-cv").permitAll()
                // El alta de cuentas sólo se hace por /api/registro, con código enviado al correo.
                .antMatchers(HttpMethod.POST, "/api/personas").denyAll()
                .antMatchers("/api/admin/**").hasRole("ADMINISTRADOR")
                .antMatchers("/api/auth/me", "/api/auth/logout",
                        "/api/personas/me/**", "/api/evaluaciones/**").authenticated()
                // Cualquier otra dirección del sitio (no /api) llega hasta la página 404 en vez de pedir sesión.
                .regexMatchers(HttpMethod.GET, "^/(?!api/).*").permitAll()
                .anyRequest().authenticated()
                .and()
                .formLogin().disable()
                .httpBasic().disable()
                .exceptionHandling()
                .authenticationEntryPoint((request, response, error) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"status\":401,\"error\":\"No autenticado\","
                            + "\"mensaje\":\"Iniciá sesión para acceder a este recurso.\"}");
                })
                .accessDeniedHandler((request, response, error) -> {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"status\":403,\"error\":\"Acceso denegado\","
                            + "\"mensaje\":\"Tu cuenta no tiene permisos para esta operación.\"}");
                });

        if (googleHabilitado) {
            // Este flujo sólo se habilita con el perfil google y sus credenciales.
            http.oauth2Login()
                    .userInfoEndpoint().userService(googleUserService)
                    .and()
                    .successHandler((request, response, auth) -> {
                        int version = servicioPersonas.iniciarSesionUnica(auth.getName());
                        request.getSession().setAttribute("oficiaVersionSesion", version);
                        response.sendRedirect(frontendUrl + "/cuenta.html?google=ok");
                    })
                    .failureUrl(frontendUrl + "/cuenta.html?google=error");
        } else {
            http.oauth2Login().disable();
        }
        return http.build();
    }

    /** Orígenes del frontend que pueden enviar peticiones que cambian datos: los de CORS y la URL pública configurada. */
    private Set<String> origenesConfiables(String origenesCors) {
        Set<String> conjunto = new LinkedHashSet<>();
        for (String origen : origenesCors.split(",")) {
            if (!origen.trim().isEmpty()) conjunto.add(sinBarraFinal(origen.trim()));
        }
        if (frontendUrl != null && !frontendUrl.trim().isEmpty()) conjunto.add(sinBarraFinal(frontendUrl.trim()));
        return conjunto;
    }

    private static String sinBarraFinal(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    /**
     * Rechaza POST, PUT, PATCH y DELETE cuyo encabezado Origin no sea el propio servidor ni un origen configurado.
     * Los navegadores siempre envían Origin en esas peticiones; si falta (curl, pruebas) no se bloquea,
     * porque sin navegador no hay una cookie de otra persona que aprovechar.
     */
    public static class OrigenConfiableFilter extends OncePerRequestFilter {
        private final Set<String> permitidos;

        public OrigenConfiableFilter(Set<String> permitidos) { this.permitidos = permitidos; }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String metodo = request.getMethod();
            boolean cambiaDatos = "POST".equals(metodo) || "PUT".equals(metodo)
                    || "PATCH".equals(metodo) || "DELETE".equals(metodo);
            String origen = request.getHeader("Origin");
            if (cambiaDatos && origen != null && !origen.isEmpty() && !"null".equals(origen)
                    && !esPropio(request, origen) && !permitidos.contains(sinBarraFinal(origen))) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"status\":403,\"error\":\"Origen no permitido\","
                        + "\"mensaje\":\"La petición proviene de un sitio no autorizado.\"}");
                return;
            }
            chain.doFilter(request, response);
        }

        private static boolean esPropio(HttpServletRequest request, String origen) {
            int puerto = request.getServerPort();
            boolean puertoPorDefecto = ("http".equals(request.getScheme()) && puerto == 80)
                    || ("https".equals(request.getScheme()) && puerto == 443);
            String propio = request.getScheme() + "://" + request.getServerName() + (puertoPorDefecto ? "" : ":" + puerto);
            return propio.equalsIgnoreCase(sinBarraFinal(origen));
        }
    }

    /** Revoca cookies viejas: la versión guardada en la sesión debe igualar usuario.version_sesion (sesión única). */
    public static class SesionVigenteFilter extends OncePerRequestFilter {
        private final PersonaRepository personas;

        public SesionVigenteFilter(PersonaRepository personas) { this.personas = personas; }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                Persona persona = personas.findByEmailIgnoreCaseAndActivoTrue(auth.getName()).orElse(null);
                HttpSession sesion = request.getSession(false);
                boolean vigente = persona != null && sesion != null
                        && Objects.equals(sesion.getAttribute("oficiaVersionSesion"), persona.getVersionSesion())
                        && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + persona.getTipo()));
                if (!vigente) {
                    if (sesion != null) sesion.invalidate();
                    SecurityContextHolder.clearContext();
                }
            }
            chain.doFilter(request, response);
        }
    }

    /**
     * Recuerda en la sesión HTTP qué evaluaciones generó este navegador: una visita sin cuenta
     * puede enviarse por correo su propia ruta, pero no la de otra persona aunque adivine el ID.
     */
    public static final class RutasDeLaSesion {
        private static final String ATRIBUTO = "oficiaEvaluacionesPropias";
        private static final int MAXIMO_POR_SESION = 20;

        private RutasDeLaSesion() { }

        @SuppressWarnings("unchecked")
        public static void registrar(HttpServletRequest request, Integer evaluacionId) {
            if (evaluacionId == null) return;
            HttpSession sesion = request.getSession(true);
            Set<Integer> ids = (Set<Integer>) sesion.getAttribute(ATRIBUTO);
            if (ids == null) ids = new LinkedHashSet<>();
            if (ids.size() >= MAXIMO_POR_SESION) ids.remove(ids.iterator().next());
            ids.add(evaluacionId);
            sesion.setAttribute(ATRIBUTO, ids);
        }

        @SuppressWarnings("unchecked")
        public static boolean pertenece(HttpServletRequest request, Integer evaluacionId) {
            HttpSession sesion = request.getSession(false);
            if (sesion == null || evaluacionId == null) return false;
            Set<Integer> ids = (Set<Integer>) sesion.getAttribute(ATRIBUTO);
            return ids != null && ids.contains(evaluacionId);
        }
    }
}
