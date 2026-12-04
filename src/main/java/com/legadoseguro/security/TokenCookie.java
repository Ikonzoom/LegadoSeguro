package com.legadoseguro.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.http.ResponseCookie;

/**
 * Las páginas web guardan el JWT en una cookie HttpOnly (JavaScript no la puede leer, así se protege de XSS).
 * Postman y otros clientes de la API mandan el mismo JWT en la cabecera Authorization: Bearer.
 */
public final class TokenCookie {

    public static final String NOMBRE = "LS_TOKEN";

    private TokenCookie() {
    }

    public static void guardar(HttpServletResponse response, HttpServletRequest request, String token, Duration duracion) {
        response.addHeader("Set-Cookie", ResponseCookie.from(NOMBRE, token).httpOnly(true).secure(request.isSecure())
                .sameSite("Lax").path("/").maxAge(duracion).build().toString());
    }

    public static void borrar(HttpServletResponse response, HttpServletRequest request) {
        response.addHeader("Set-Cookie", ResponseCookie.from(NOMBRE, "").httpOnly(true).secure(request.isSecure())
                .sameSite("Lax").path("/").maxAge(0).build().toString());
    }

    public static String leer(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (Cookie c : request.getCookies()) {
            if (NOMBRE.equals(c.getName()) && !c.getValue().isBlank()) {
                return c.getValue();
            }
        }
        return null;
    }
}
