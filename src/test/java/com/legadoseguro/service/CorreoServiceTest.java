package com.legadoseguro.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Envío por la API web de Brevo (la que se usa en Render, porque su plan gratuito bloquea los puertos SMTP).
 * Un servidor HTTP local hace de Brevo: así se revisa lo que envía la aplicación sin mandar correos reales.
 */
class CorreoServiceTest {

    private HttpServer brevoFalso;
    private final AtomicReference<String> clave = new AtomicReference<>();
    private final AtomicReference<String> cuerpo = new AtomicReference<>();
    private int respuesta = 201;

    @BeforeEach
    void levantarBrevoFalso() throws Exception {
        brevoFalso = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        brevoFalso.createContext("/v3/smtp/email", intercambio -> {
            clave.set(intercambio.getRequestHeaders().getFirst("api-key"));
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] r = "{\"messageId\":\"<prueba@brevo>\"}".getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(respuesta, r.length);
            intercambio.getResponseBody().write(r);
            intercambio.close();
        });
        brevoFalso.start();
    }

    @AfterEach
    void apagar() {
        brevoFalso.stop(0);
    }

    @SuppressWarnings("unchecked")
    private CorreoService servicio(String claveBrevo) {
        ObjectProvider<JavaMailSender> sinSmtp = mock(ObjectProvider.class);
        return new CorreoService(sinSmtp, "LegadoSeguro <remitente@gmail.com>", claveBrevo,
                "http://127.0.0.1:" + brevoFalso.getAddress().getPort());
    }

    @Test
    void conClaveDeBrevoElCodigoSaleConRemitenteDestinoYPlantilla() throws Exception {
        CorreoService correo = servicio("clave-de-prueba");
        assertTrue(correo.configurado(), "Con BREVO_API_KEY hay envío de correos aunque no haya SMTP");

        assertTrue(correo.enviarPorBrevo("joel@correo.com", "Tu código de verificación de LegadoSeguro",
                "Tu código es: 482913", null, null));

        assertEquals("clave-de-prueba", clave.get());
        JsonNode enviado = new ObjectMapper().readTree(cuerpo.get());
        assertEquals("remitente@gmail.com", enviado.get("sender").get("email").asString());
        assertEquals("LegadoSeguro", enviado.get("sender").get("name").asString());
        assertEquals("joel@correo.com", enviado.get("to").get(0).get("email").asString());
        assertEquals("Tu código de verificación de LegadoSeguro", enviado.get("subject").asString());
        assertTrue(enviado.get("htmlContent").asString().contains("482913"));
    }

    @Test
    void siBrevoRechazaElCorreoSeRegistraElFalloSinRomperLaPantalla() {
        respuesta = 401;
        assertFalse(servicio("clave-mal-copiada").enviarPorBrevo("joel@correo.com", "Asunto", "Texto", null, null));
    }

    @Test
    void sinBrevoNiSmtpNoHayEnvio() {
        assertFalse(servicio("").configurado());
    }
}
