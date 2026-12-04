package com.legadoseguro.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Envío de correos. Si no hay servidor SMTP configurado (spring.mail.host), el correo no sale:
 * queda en el log y la notificación se ve dentro de la aplicación (bandeja).
 */
@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String remitente;

    public CorreoService(ObjectProvider<JavaMailSender> mailSender,
            @Value("${SMTP_FROM:LegadoSeguro <no-responder@legadoseguro.pe>}") String remitente) {
        this.mailSender = mailSender;
        this.remitente = remitente;
    }

    public boolean configurado() {
        return mailSender.getIfAvailable() != null;
    }

    /** Hilos virtuales para enviar los correos en segundo plano (el SMTP no frena la pantalla). */
    private final java.util.concurrent.ExecutorService envios = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor();

    /** Encola el correo. Devuelve true si hay SMTP. Las cuentas de prueba @legadoseguro.pe no tienen buzón: no se envían. */
    public boolean enviar(String destino, String asunto, String cuerpo) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || destino == null || destino.toLowerCase().endsWith("@legadoseguro.pe")) {
            log.info("[correo no enviado: sin SMTP o cuenta de prueba] Para: {} | Asunto: {}", destino, asunto);
            return sender != null;
        }
        envios.submit(() -> enviarAhora(sender, destino, asunto, cuerpo));
        return true;
    }

    private void enviarAhora(JavaMailSender sender, String destino, String asunto, String cuerpo) {
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(remitente);
            m.setTo(destino);
            m.setSubject(asunto);
            m.setText(cuerpo);
            sender.send(m);
            log.info("Correo enviado a {}: {}", destino, asunto);
        } catch (Exception e) {
            log.warn("No se pudo enviar el correo a {}: {}", destino, e.getMessage());
        }
    }
}
