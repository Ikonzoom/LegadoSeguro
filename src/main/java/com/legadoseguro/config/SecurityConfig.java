package com.legadoseguro.config;

import com.legadoseguro.dao.UsuarioRepository;
import com.legadoseguro.security.JwtService;
import com.legadoseguro.security.TokenCookie;
import com.legadoseguro.service.UsuarioDetallesService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Seguridad de LegadoSeguro con JWT y SIN sesiones (SessionCreationPolicy.STATELESS).
 *
 * <ul>
 *   <li>Login: {@code POST /login} (páginas) o {@code POST /api/auth/login} (Postman) → JWT firmado HS256 con el rol.</li>
 *   <li>Cada petición se verifica con el JWT: cookie HttpOnly {@code LS_TOKEN} en las páginas o cabecera
 *       {@code Authorization: Bearer} en la API.</li>
 *   <li>Roles: PROPIETARIO, ADMINISTRADOR, BENEFICIARIO (heredero) y VALIDADOR, cada uno con sus rutas.</li>
 *   <li>Contraseñas con BCrypt; CSRF con cookie (sin sesión) en los formularios; CORS en {@link CorsConfig}.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    public static final String ADMINISTRADOR = "ADMINISTRADOR";
    public static final String PROPIETARIO = "PROPIETARIO";
    public static final String BENEFICIARIO = "BENEFICIARIO";
    public static final String VALIDADOR = "VALIDADOR";

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Verifica correo y contraseña (BCrypt) al iniciar sesión. */
    @Bean
    AuthenticationManager authenticationManager(UsuarioDetallesService usuarios, PasswordEncoder encoder) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarios);
        proveedor.setPasswordEncoder(encoder);
        return new ProviderManager(proveedor);
    }

    @Bean
    SecurityFilterChain filtroDeSeguridad(HttpSecurity http, JwtService jwt, UsuarioRepository usuarios) throws Exception {
        http
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(rc -> rc.disable())
            .cors(Customizer.withDefaults())
            .formLogin(f -> f.disable())
            .httpBasic(b -> b.disable())
            .logout(l -> l.disable())
            .authorizeHttpRequests(auth -> auth
                // Público
                .requestMatchers("/", "/login", "/registro/**", "/recuperar/**", "/sigo-aqui", "/reclamaciones/**", "/terminos", "/privacidad",
                        "/portal/ingreso/**", "/validador/ingreso/**", "/asistente/**", "/consulta/**", "/pago/niubiz/**",
                        "/css/**", "/img/**", "/js/**", "/icons/**", "/manifest.webmanifest", "/sw.js", "/push/clave",
                        "/favicon.ico", "/error").permitAll()
                .requestMatchers("/api/auth/login", "/api/auth/registro", "/actuator/health").permitAll()
                // Administrador
                .requestMatchers("/admin/**", "/api/admin/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**",
                        "/actuator/**").hasRole(ADMINISTRADOR)
                // Heredero y validador externo
                .requestMatchers("/portal/**", "/api/portal/**").hasRole(BENEFICIARIO)
                .requestMatchers("/validador/**", "/api/validador/**").hasRole(VALIDADOR)
                // Propietario
                .requestMatchers("/dashboard", "/perfil/**", "/notificaciones", "/notificaciones/**").hasAnyRole(PROPIETARIO, ADMINISTRADOR)
                .requestMatchers("/activos/**", "/herederos/**", "/reglas/**", "/procesos/**", "/mensajes/**",
                        "/suscripcion/**", "/reportes/**", "/historial", "/tarjeta", "/api/propietario/**").hasRole(PROPIETARIO)
                .anyRequest().authenticated())
            // Verificación del JWT en cada petición
            .oauth2ResourceServer(o -> o
                .bearerTokenResolver(resolverDeToken())
                .jwt(j -> j.decoder(jwt.decoder()).jwtAuthenticationConverter(t -> convertir(t, usuarios)))
                .authenticationEntryPoint(sinAutenticar())
                .accessDeniedHandler(sinPermiso()))
            .exceptionHandling(e -> e.authenticationEntryPoint(sinAutenticar()).accessDeniedHandler(sinPermiso()))
            // CSRF sin sesión: el token va en una cookie y en cada formulario. La API usa Bearer, no cookies: se exime.
            .csrf(c -> c.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .ignoringRequestMatchers("/api/**", "/pago/niubiz/**"))
            .addFilterAfter(new CargarCsrf(), CsrfFilter.class);
        return http.build();
    }

    /** Páginas: JWT en la cookie LS_TOKEN (o cabecera). API: solo cabecera Authorization: Bearer (protege de CSRF). */
    private BearerTokenResolver resolverDeToken() {
        DefaultBearerTokenResolver cabecera = new DefaultBearerTokenResolver();
        return request -> {
            String desdeCabecera = cabecera.resolve(request);
            if (desdeCabecera != null || ruta(request).startsWith("/api/")) {
                return desdeCabecera;
            }
            return TokenCookie.leer(request);
        };
    }

    /** Lee el rol del JWT y, para las cuentas con contraseña, comprueba que sigan activas. */
    private static AbstractAuthenticationToken convertir(Jwt jwt, UsuarioRepository usuarios) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        if (roles == null || roles.isEmpty()) {
            throw new InvalidBearerTokenException("El token no tiene rol");
        }
        if (roles.contains(PROPIETARIO) || roles.contains(ADMINISTRADOR)) {
            boolean activa = usuarios.findByCorreoIgnoreCase(jwt.getSubject()).map(u -> "ACTIVO".equals(u.getEstado())).orElse(false);
            if (!activa) {
                throw new InvalidBearerTokenException("La cuenta está desactivada");
            }
        }
        return new JwtAuthenticationToken(jwt, roles.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList(),
                jwt.getSubject());
    }

    /** Sin token o con token inválido: la API responde 401 en JSON; las páginas vuelven al ingreso que corresponde. */
    private AuthenticationEntryPoint sinAutenticar() {
        return (req, res, ex) -> {
            String uri = ruta(req);
            if (uri.startsWith("/api/")) {
                json(res, 401, "No autenticado: envía un JWT válido en la cabecera Authorization: Bearer");
                return;
            }
            if (TokenCookie.leer(req) != null) {
                TokenCookie.borrar(res, req); // token vencido o revocado
            }
            String destino = uri.startsWith("/portal") ? "/portal/ingreso"
                    : uri.startsWith("/validador") ? "/validador/ingreso" : "/login";
            res.sendRedirect(req.getContextPath() + destino);
        };
    }

    private AccessDeniedHandler sinPermiso() {
        return (req, res, ex) -> {
            if (ruta(req).startsWith("/api/")) {
                json(res, 403, "No tienes permiso: tu rol no puede usar este recurso");
            } else {
                res.sendError(403);
            }
        };
    }

    private static void json(HttpServletResponse res, int estado, String mensaje) throws java.io.IOException {
        res.setStatus(estado);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"estado\":" + estado + ",\"error\":\"" + mensaje + "\"}");
    }

    private static String ruta(HttpServletRequest req) {
        return req.getRequestURI().substring(req.getContextPath().length());
    }

    /** Genera el token CSRF al inicio de la petición, para que su cookie salga antes de escribir la página. */
    private static final class CargarCsrf extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain cadena)
                throws jakarta.servlet.ServletException, java.io.IOException {
            CsrfToken token = (CsrfToken) req.getAttribute(CsrfToken.class.getName());
            if (token != null) {
                token.getToken();
            }
            cadena.doFilter(req, res);
        }
    }
}
