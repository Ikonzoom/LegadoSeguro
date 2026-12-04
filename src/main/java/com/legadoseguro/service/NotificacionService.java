package com.legadoseguro.service;

import com.legadoseguro.dao.NotificacionRepository;
import com.legadoseguro.model.Beneficiario;
import com.legadoseguro.model.Notificacion;
import com.legadoseguro.model.ProcesoLiberacion;
import com.legadoseguro.model.Usuario;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

/** M7 — Notificaciones: se guardan en la tabla notificacion (bandeja) y se envían por correo si está configurado. */
@Service
public class NotificacionService {

    private final NotificacionRepository repo;
    private final CorreoService correo;
    private final NotificacionPushService push;

    public NotificacionService(NotificacionRepository repo, CorreoService correo, NotificacionPushService push) {
        this.repo = repo;
        this.correo = correo;
        this.push = push;
    }

    public void aUsuario(Usuario destino, ProcesoLiberacion proceso, String asunto, String mensaje) {
        aUsuario(destino, proceso, asunto, mensaje, null, null);
    }

    /** Igual que el anterior, con un archivo adjunto en el correo (por ejemplo, el comprobante en PDF). */
    public void aUsuario(Usuario destino, ProcesoLiberacion proceso, String asunto, String mensaje, String nombreAdjunto,
            byte[] adjunto) {
        guardar(destino, null, proceso, asunto, mensaje, destino.getCorreo(), nombreAdjunto, adjunto);
        push.aUsuario(destino, asunto, mensaje, "/notificaciones");
    }

    public void aHeredero(Beneficiario destino, ProcesoLiberacion proceso, String asunto, String mensaje) {
        guardar(null, destino, proceso, asunto, mensaje, destino.getCorreo(), null, null);
        push.aHeredero(destino.getCorreo(), asunto, mensaje, "/portal");
    }

    private void guardar(Usuario u, Beneficiario b, ProcesoLiberacion p, String asunto, String mensaje, String correoDestino,
            String nombreAdjunto, byte[] adjunto) {
        Notificacion n = new Notificacion();
        n.setUsuarioDestinatario(u);
        n.setBeneficiarioDestinatario(b);
        n.setProceso(p);
        n.setAsunto(StringUtils.abbreviate(asunto, 150));
        n.setMensaje(StringUtils.abbreviate(mensaje, 500));
        if (correo.configurado()) {
            n.setCanal("CORREO");
            n.setEstado(correo.enviar(correoDestino, asunto, mensaje, nombreAdjunto, adjunto) ? "ENVIADA" : "FALLIDA");
        } else {
            n.setCanal("SISTEMA");
            n.setEstado("ENVIADA");
            correo.enviar(correoDestino, asunto, mensaje, nombreAdjunto, adjunto); // queda en el log
        }
        repo.save(n);
    }
}
