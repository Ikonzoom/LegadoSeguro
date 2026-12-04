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

    /** Envía una notificación de prueba a los dispositivos activados de quien la pide (propietario o heredero). */
    @PostMapping({"/notificaciones/push/prueba", "/portal/push/prueba"})
    public org.springframework.http.ResponseEntity<Map<String, String>> prueba(Principal p) {
        if (push.clavePublica() == null) {
            return org.springframework.http.ResponseEntity.status(503)
                    .body(Map.of("mensaje", "Las notificaciones push no están configuradas en el servidor."));
        }
        var usuario = usuarios.findByCorreoIgnoreCase(p.getName()).orElse(null);
        int dispositivos = usuario != null
                ? push.aUsuario(usuario, "LegadoSeguro: Prueba de notificación", "¡Listo! Así te avisaremos de la inactividad y de tu legado.", "/dashboard")
                : push.aHeredero(p.getName(), "LegadoSeguro: Prueba de notificación", "¡Listo! Así te avisaremos cuando se abra o se libere un legado.", "/portal");
        if (dispositivos == 0) {
            return org.springframework.http.ResponseEntity.status(409)
                    .body(Map.of("mensaje", "Primero activa las notificaciones en este dispositivo."));
        }
        return org.springframework.http.ResponseEntity.ok(Map.of("mensaje",
                "Enviamos la prueba a " + dispositivos + (dispositivos == 1 ? " dispositivo." : " dispositivos.")));
    }

    @PostMapping({"/notificaciones/push/quitar", "/portal/push/quitar"})
    public Map<String, String> quitar(@RequestBody Suscripcion s) {
        push.quitar(s.endpoint());
        return Map.of("mensaje", "Notificaciones desactivadas");
    }
}
