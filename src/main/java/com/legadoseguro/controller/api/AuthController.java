package com.legadoseguro.controller.api;

import com.legadoseguro.dto.RegistroRequest;
import com.legadoseguro.dto.UsuarioResponse;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.security.JwtService;
import com.legadoseguro.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;

/** M1 — Autenticación de la API REST con JWT (para Postman u otro cliente). */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Login con JWT (Bearer), registro y datos del usuario del token")
public class AuthController {

    public record LoginRequest(@NotBlank String correo, @NotBlank String password) {
    }

    public record LoginResponse(String token, String tipo, Instant expiraEn, String rol, UsuarioResponse usuario) {
    }

    private final UsuarioService usuarioService;
    private final AuthenticationManager autenticador;
    private final JwtService jwt;

    public AuthController(UsuarioService usuarioService, AuthenticationManager autenticador, JwtService jwt) {
        this.usuarioService = usuarioService;
        this.autenticador = autenticador;
        this.jwt = jwt;
    }

    @PostMapping("/login")
    @Operation(summary = "Inicia sesión y devuelve un JWT (enviarlo después en Authorization: Bearer <token>)")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest req) {
        Authentication auth;
        try {
            auth = autenticador.authenticate(new UsernamePasswordAuthenticationToken(req.correo().trim(), req.password()));
        } catch (DisabledException ex) {
            return error(HttpStatus.FORBIDDEN, "Tu cuenta está desactivada");
        } catch (LockedException ex) {
            return error(HttpStatus.FORBIDDEN, "Aún no confirmas tu correo");
        } catch (AuthenticationException ex) {
            return error(HttpStatus.UNAUTHORIZED, "Correo o contraseña incorrectos");
        }
        String rol = auth.getAuthorities().iterator().next().getAuthority().substring(5);
        usuarioService.registrarIngreso(auth.getName());
        Usuario u = usuarioService.buscarPorCorreo(auth.getName());
        return ResponseEntity.ok(new LoginResponse(jwt.emitir(u.getCorreo(), rol, JwtService.DURACION_CUENTA), "Bearer",
                Instant.now().plus(JwtService.DURACION_CUENTA), rol, UsuarioResponse.desde(u)));
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra un propietario (queda PENDIENTE hasta confirmar el código del correo)")
    public UsuarioResponse registro(@Valid @RequestBody RegistroRequest request) {
        return usuarioService.registrar(request);
    }

    @GetMapping("/yo")
    @Operation(summary = "Datos del usuario dueño del token")
    public UsuarioResponse yo(Principal principal) {
        return UsuarioResponse.desde(usuarioService.buscarPorCorreo(principal.getName()));
    }

    private static ResponseEntity<Map<String, Object>> error(HttpStatus estado, String mensaje) {
        return ResponseEntity.status(estado).body(Map.of("estado", estado.value(), "error", mensaje));
    }
}
