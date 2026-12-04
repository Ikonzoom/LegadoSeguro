package com.legadoseguro.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Datos de la petición HTTP actual que los servicios necesitan para la auditoría. */
public final class Web {

    private Web() {
    }

    /** IP de origen de la petición en curso (o null si se ejecuta fuera de una petición, p. ej. el monitoreo). */
    public static String ip() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            return null;
        }
        HttpServletRequest req = attrs.getRequest();
        String reenviada = req.getHeader("X-Forwarded-For");
        String ip = reenviada != null && !reenviada.isBlank() ? reenviada.split(",")[0].trim() : req.getRemoteAddr();
        return ip != null && ip.length() > 45 ? ip.substring(0, 45) : ip;
    }
}
