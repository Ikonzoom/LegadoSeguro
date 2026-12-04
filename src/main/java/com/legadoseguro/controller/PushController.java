package com.legadoseguro.controller;

import com.legadoseguro.dao.UsuarioRepository;
import com.legadoseguro.service.NotificacionPushService;
import java.security.Principal;
import java.util.HashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

/** Activa o desactiva las notificaciones push del dispositivo (propietario/administrador o heredero). */
@RestController
public class PushController {

    public record Suscripcion(String endpoint, Map<String, String> keys) {
    }

    private final NotificacionPushService push;
    private final UsuarioRepository usuarios;

    public PushController(NotificacionPushService push, UsuarioRepository usuarios) {
        this.push = push;
        this.usuarios = usuarios;
    }

    @GetMapping("/push/clave")
    public Map<String, String> clave() {
        Map<String, String> m = new HashMap<>();
        m.put("clave", push.clavePublica());
        return m;
    }

    @PostMapping({"/notificaciones/push/suscribir", "/portal/push/suscribir"})
    public Map<String, String> suscribir(@RequestBody Suscripcion s, Principal p) {
        var usuario = usuarios.findByCorreoIgnoreCase(p.getName()).orElse(null);
        push.suscribir(usuario, p.getName(), s.endpoint(), s.keys() == null ? null : s.keys().get("p256dh"),
                s.keys() == null ? null : s.keys().get("auth"));
        return Map.of("mensaje", "Notificaciones activadas en este dispositivo");
    }

    @PostMapping({"/notificaciones/push/quitar", "/portal/push/quitar"})
    public Map<String, String> quitar(@RequestBody Suscripcion s) {
        push.quitar(s.endpoint());
        return Map.of("mensaje", "Notificaciones desactivadas");
    }
}
