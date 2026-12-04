package com.legadoseguro.service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Conexión con Niubiz (formulario Pago Web, documento de integración v6.0): token de seguridad, sesión de pago y
 * autorización. Es el único archivo que habla con Niubiz (igual que niubiz.service.ts en LegadoSeguro JS).
 * Las credenciales vienen del .env; sin ellas el pago se simula.
 */
@Service
public class NiubizService {

    public record Resultado(boolean aprobado, String codigoAccion, String descripcion, String tarjeta, String idTransaccion,
            BigDecimal montoAutorizado, String codigoAutorizacion, String eci, String marca, LocalDateTime fecha) {
    }

    public record Codigo(String codigo, String mensajeCliente, String categoria, boolean observada) {
    }

    private final String merchantId;
    private final String usuario;
    private final String clave;
    private final String api;
    private final String script;
    private final boolean pruebas;
    private final Map<String, Codigo> codigos = new LinkedHashMap<>();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private final JsonMapper json = JsonMapper.builder().build();

    public NiubizService(@Value("${NIUBIZ_MERCHANT_ID:}") String merchantId, @Value("${NIUBIZ_USER:}") String usuario,
            @Value("${NIUBIZ_PASSWORD:}") String clave, @Value("${NIUBIZ_ENV:test}") String ambiente) throws Exception {
        this.merchantId = merchantId;
        this.usuario = usuario;
        this.clave = clave;
        this.pruebas = !"prod".equals(ambiente);
        try (var in = NiubizService.class.getResourceAsStream("/datos/niubiz.json")) {
            JsonNode datos = json.readTree(in);
            JsonNode amb = datos.path("ambientes").path(pruebas ? "test" : "prod");
            this.api = amb.path("api").asString();
            this.script = amb.path("script").asString();
            for (JsonNode c : datos.path("codigosAccion")) {
                codigos.put(c.path("codigo").asString(), new Codigo(c.path("codigo").asString(),
                        c.path("mensajeCliente").asString(), c.path("categoria").asString(), c.path("observada").asBoolean(false)));
            }
        }
    }

    public boolean activo() {
        return !merchantId.isBlank() && !usuario.isBlank() && !clave.isBlank();
    }

    public boolean modoPruebas() {
        return pruebas;
    }

    public String merchantId() {
        return merchantId;
    }

    public String urlScript() {
        return script;
    }

    public Optional<Codigo> codigo(String codigo) {
        return Optional.ofNullable(codigos.get(codigo));
    }

    /** Paso 1: token de seguridad (usuario y contraseña del comercio, solo desde el servidor). */
    private String tokenSeguridad() throws Exception {
        String basic = Base64.getEncoder().encodeToString((usuario + ":" + clave).getBytes(StandardCharsets.UTF_8));
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(api + "/api.security/v1/security"))
                .header("Authorization", "Basic " + basic).POST(HttpRequest.BodyPublishers.noBody())
                .timeout(Duration.ofSeconds(20)).build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() < 200 || r.statusCode() >= 300) {
            throw new IllegalStateException("Niubiz rechazó las credenciales (HTTP " + r.statusCode() + ")");
        }
        return r.body().trim();
    }

    /** Paso 2: sesión de pago de 30 minutos para ese monto. */
    public String crearSesion(BigDecimal monto, String ipCliente) {
        try {
            String cuerpo = json.writeValueAsString(Map.of("channel", "web", "amount", monto,
                    "antifraud", Map.of("clientIp", ipCliente == null ? "" : ipCliente, "merchantDefineData", Map.of())));
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(
                    URI.create(api + "/api.ecommerce/v2/ecommerce/token/session/" + merchantId))
                    .header("Content-Type", "application/json").header("Authorization", tokenSeguridad())
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).timeout(Duration.ofSeconds(20)).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() < 200 || r.statusCode() >= 300) {
                throw new IllegalStateException("Niubiz no creó la sesión de pago (HTTP " + r.statusCode() + ")");
            }
            String clave = json.readTree(r.body()).path("sessionKey").asString("");
            if (clave.isBlank()) {
                throw new IllegalStateException("Niubiz no devolvió el sessionKey");
            }
            return clave;
        } catch (IllegalStateException e) {
            throw new ReglaNegocioException("No se pudo abrir el pago con Niubiz: " + e.getMessage());
        } catch (Exception e) {
            throw new ReglaNegocioException("No se pudo contactar a Niubiz. Inténtalo en un momento.");
        }
    }

    /** Paso 4: autorización con el token que devolvió el formulario. Aprobado = código de acción "000". */
    public Resultado autorizar(String tokenTransaccion, int numeroPedido, BigDecimal monto) throws Exception {
        String cuerpo = json.writeValueAsString(Map.of("captureType", "manual", "channel", "web", "countable", true,
                "order", Map.of("amount", monto, "currency", "PEN", "purchaseNumber", String.valueOf(numeroPedido),
                        "tokenId", tokenTransaccion)));
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(
                URI.create(api + "/api.authorization/v3/authorization/ecommerce/" + merchantId))
                .header("Content-Type", "application/json").header("Authorization", tokenSeguridad())
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).timeout(Duration.ofSeconds(30)).build(),
                HttpResponse.BodyHandlers.ofString());
        JsonNode raiz = json.readTree(r.body());
        JsonNode d = raiz.has("dataMap") ? raiz.path("dataMap") : raiz.path("data");
        if (d.isMissingNode() || d.isEmpty()) {
            throw new IllegalStateException("Niubiz respondió sin datos de la operación (HTTP " + r.statusCode() + ")");
        }
        String codigo = d.path("ACTION_CODE").asString("");
        BigDecimal autorizado = raiz.path("order").has("authorizedAmount")
                ? new BigDecimal(raiz.path("order").path("authorizedAmount").asString())
                : d.has("AMOUNT") ? new BigDecimal(d.path("AMOUNT").asString()) : null;
        return new Resultado(r.statusCode() >= 200 && r.statusCode() < 300 && "000".equals(codigo), codigo,
                d.path("ACTION_DESCRIPTION").asString(""), texto(d, "CARD"), texto(d, "TRANSACTION_ID"), autorizado,
                texto(d, "AUTHORIZATION_CODE"), texto(d, "ECI"), texto(d, "BRAND") == null ? null : texto(d, "BRAND").toUpperCase(),
                fecha(texto(d, "TRANSACTION_DATE")));
    }

    private static String texto(JsonNode d, String campo) {
        JsonNode v = d.path(campo);
        return v.isMissingNode() || v.isNull() || v.asString("").isBlank() ? null : v.asString();
    }

    /** Niubiz informa la fecha como aammddhhmmss en hora de Perú. */
    private static LocalDateTime fecha(String texto) {
        try {
            return texto == null ? null : LocalDateTime.parse(texto, DateTimeFormatter.ofPattern("yyMMddHHmmss"));
        } catch (Exception e) {
            return null;
        }
    }
}
