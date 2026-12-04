package com.legadoseguro.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** Inicia y cierra la "sesión" del navegador: en realidad solo pone o quita la cookie con el JWT. */
@Component
public class SesionJwt {

    private final JwtService jwt;

    public SesionJwt(JwtService jwt) {
        this.jwt = jwt;
    }

    public void iniciar(String correo, String rol, Duration duracion, HttpServletRequest request, HttpServletResponse response) {
        TokenCookie.guardar(response, request, jwt.emitir(correo, rol, duracion), duracion);
    }

    public void cerrar(org.springframework.security.core.Authentication auth, HttpServletRequest request,
            HttpServletResponse response) {
        if (auth != null && auth.getPrincipal() instanceof org.springframework.security.oauth2.jwt.Jwt token) {
            jwt.revocar(token);
        }
        TokenCookie.borrar(response, request);
    }
}
