package com.legadoseguro.service;

import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Envío de correos con la plantilla HTML de LegadoSeguro (y el texto plano de respaldo).
 * Dos formas de enviar: la API web de Brevo (BREVO_API_KEY, por HTTPS) o un servidor SMTP (SMTP_HOST).
 * Brevo tiene prioridad porque el plan gratuito de Render bloquea los puertos SMTP (25, 465 y 587).
 * Si no hay ninguna configurada, el correo no sale: queda en el log y la notificación se ve dentro de la
 * aplicación (bandeja).
 */
@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);
    private static final Pattern ENLACE = Pattern.compile("(https?://[^\\s<]+)");
    private static final Pattern CODIGO = Pattern.compile("\\b([0-9]{6})\\b");

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String remitente;
    private final String brevoClave;
    private final String brevoUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper();

    public CorreoService(ObjectProvider<JavaMailSender> mailSender,
            @Value("${SMTP_FROM:LegadoSeguro <no-responder@legadoseguro.pe>}") String remitente,
            @Value("${BREVO_API_KEY:}") String brevoClave,
            @Value("${BREVO_URL:https://api.brevo.com}") String brevoUrl) {
        this.mailSender = mailSender;
        this.remitente = remitente;
        this.brevoClave = brevoClave == null ? "" : brevoClave.trim();
        this.brevoUrl = brevoUrl;
    }

    public boolean configurado() {
        return usaBrevo() || mailSender.getIfAvailable() != null;
    }

    private boolean usaBrevo() {
        return !brevoClave.isEmpty();
    }

    /** Hilos virtuales para enviar los correos en segundo plano (el SMTP no frena la pantalla). */
    private final java.util.concurrent.ExecutorService envios = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor();

    /** Encola el correo. Devuelve true si hay SMTP. Las cuentas de prueba @legadoseguro.pe no tienen buzón: no se envían. */
    public boolean enviar(String destino, String asunto, String cuerpo) {
        return enviar(destino, asunto, cuerpo, null, null);
    }

    /** Igual que {@link #enviar(String, String, String)}, con un archivo adjunto (por ejemplo, el comprobante en PDF). */
    public boolean enviar(String destino, String asunto, String cuerpo, String nombreAdjunto, byte[] adjunto) {
        boolean hayEnvio = configurado();
        if (!hayEnvio || destino == null || destino.toLowerCase().endsWith("@legadoseguro.pe")) {
            log.info("[correo no enviado: sin Brevo ni SMTP, o cuenta de prueba] Para: {} | Asunto: {}{}", destino, asunto,
                    adjunto != null ? " | Adjunto: " + nombreAdjunto : "");
            return hayEnvio;
        }
        if (usaBrevo()) {
            envios.submit(() -> enviarPorBrevo(destino, asunto, cuerpo, nombreAdjunto, adjunto));
        } else {
            JavaMailSender sender = mailSender.getIfAvailable();
            envios.submit(() -> enviarAhora(sender, destino, asunto, cuerpo, nombreAdjunto, adjunto));
        }
        return true;
    }

    private void enviarAhora(JavaMailSender sender, String destino, String asunto, String cuerpo, String nombreAdjunto,
            byte[] adjunto) {
        try {
            MimeMessage m = sender.createMimeMessage();
            // multipart: texto plano + HTML (alternativas) y, si hay, el adjunto
            MimeMessageHelper h = new MimeMessageHelper(m, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, "UTF-8");
            h.setFrom(remitente);
            h.setTo(destino);
            h.setSubject(asunto);
            h.setText(cuerpo == null ? "" : cuerpo, plantillaHtml(asunto, cuerpo));
            if (adjunto != null && nombreAdjunto != null) {
                h.addAttachment(nombreAdjunto, new ByteArrayResource(adjunto),
                        nombreAdjunto.toLowerCase().endsWith(".pdf") ? "application/pdf" : "application/octet-stream");
            }
            sender.send(m);
            log.info("Correo enviado a {}: {}", destino, asunto);
        } catch (Exception e) {
            log.warn("No se pudo enviar el correo a {}: {}", destino, e.getMessage());
        }
    }

    /**
     * Envía por la API web de Brevo (POST /v3/smtp/email, por HTTPS). El remitente (SMTP_FROM) debe estar
     * verificado en Brevo. Devuelve true si Brevo aceptó el correo.
     */
    boolean enviarPorBrevo(String destino, String asunto, String cuerpo, String nombreAdjunto, byte[] adjunto) {
        try {
            InternetAddress de = new InternetAddress(remitente);
            ObjectNode datos = json.createObjectNode();
            ObjectNode sender = datos.putObject("sender").put("email", de.getAddress());
            if (de.getPersonal() != null) {
                sender.put("name", de.getPersonal());
            }
            datos.putArray("to").addObject().put("email", destino);
            datos.put("subject", asunto);
            datos.put("htmlContent", plantillaHtml(asunto, cuerpo));
            datos.put("textContent", cuerpo == null || cuerpo.isBlank() ? asunto : cuerpo);
            if (adjunto != null && nombreAdjunto != null) {
                datos.putArray("attachment").addObject()
                        .put("name", nombreAdjunto)
                        .put("content", Base64.getEncoder().encodeToString(adjunto));
            }
            HttpRequest req = HttpRequest.newBuilder(URI.create(brevoUrl + "/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(20))
                    .header("api-key", brevoClave)
                    .header("accept", "application/json")
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(datos)))
                    .build();
            HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() / 100 == 2) {
                log.info("Correo enviado a {} (Brevo): {}", destino, asunto);
                return true;
            }
            log.warn("No se pudo enviar el correo a {} (Brevo {}): {}", destino, r.statusCode(), r.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("No se pudo enviar el correo a {} (Brevo): envío interrumpido", destino);
        } catch (Exception e) {
            log.warn("No se pudo enviar el correo a {} (Brevo): {}", destino, e.getMessage());
        }
        return false;
    }

    private static String escapar(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Convierte el texto plano en un correo con el estilo de LegadoSeguro (cabecera azul, cuerpo y pie).
     * Las direcciones web se vuelven enlaces y los códigos de 6 dígitos se destacan en una caja grande.
     */
    static String plantillaHtml(String asunto, String texto) {
        StringBuilder parrafos = new StringBuilder();
        for (String linea : (texto == null ? "" : texto).split("\n", -1)) {
            String limpia = escapar(linea.trim());
            if (limpia.isEmpty()) {
                continue;
            }
            limpia = ENLACE.matcher(limpia).replaceAll(r -> Matcher.quoteReplacement(
                    "<a href=\"" + r.group(1) + "\" style=\"color:#1A4E8A;font-weight:700\">" + r.group(1) + "</a>"));
            String conCodigo = CODIGO.matcher(limpia).replaceAll(
                    "</p><div style=\"margin:18px 0;padding:14px;background:#EEF4FB;border-radius:8px;text-align:center;font-size:32px;"
                            + "font-weight:700;letter-spacing:8px;color:#1A4E8A\">$1</div><p style=\"margin:0 0 12px\">");
            parrafos.append("<p style=\"margin:0 0 12px\">").append(conCodigo).append("</p>");
        }
        return "<!doctype html>\n"
                + "<html lang=\"es\"><body style=\"margin:0;padding:24px 12px;background:#F2F4F7;font-family:Arial,Helvetica,sans-serif\">\n"
                + "  <table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\"><tr><td align=\"center\">\n"
                + "    <table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"max-width:520px;background:#ffffff;border-radius:12px;overflow:hidden\">\n"
                + "      <tr><td style=\"background:#1A4E8A;border-bottom:4px solid #C9962C;padding:20px 28px;color:#ffffff;font-size:20px;font-weight:700\">LegadoSeguro</td></tr>\n"
                + "      <tr><td style=\"padding:28px;color:#333333;font-size:15px;line-height:1.5\">\n"
                + "        <h2 style=\"margin:0 0 16px;font-size:18px;color:#1A4E8A\">" + escapar(asunto == null ? "" : asunto) + "</h2>\n"
                + "        " + parrafos + "\n"
                + "      </td></tr>\n"
                + "      <tr><td style=\"padding:16px 28px;background:#F8F9FB;color:#8A94A3;font-size:12px\">\n"
                + "        Este es un mensaje automático de LegadoSeguro. Si no esperabas este correo, puedes ignorarlo.\n"
                + "      </td></tr>\n"
                + "    </table>\n"
                + "  </td></tr></table>\n"
                + "</body></html>";
    }
}
