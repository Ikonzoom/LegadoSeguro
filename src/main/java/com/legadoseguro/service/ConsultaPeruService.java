package com.legadoseguro.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Consulta de DNI (RENIEC) y de RUC (SUNAT) con un proveedor externo, igual que LegadoSeguro JS.
 * DNI_PROVIDER = "apiperu" (apiperu.dev, POST) o "apisnetpe" (apis.net.pe, GET). Sin DNI_API_TOKEN queda desactivada.
 */
@Service
public class ConsultaPeruService {

    public record Persona(String dni, String nombres, String apellidos) {
    }

    public record Empresa(String ruc, String razonSocial, String direccion, String estado, String condicion) {
    }

    /** Error de la consulta con el código HTTP que corresponde (404 no existe, 502 falla del proveedor, 503 sin configurar). */
    public static class ErrorConsulta extends ReglaNegocioException {
        private final int estado;

        public ErrorConsulta(int estado, String mensaje) {
            super(mensaje);
            this.estado = estado;
        }

        public int getEstado() {
            return estado;
        }
    }

    private final String proveedor;
    private final String token;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final ObjectMapper json = new ObjectMapper();

    public ConsultaPeruService(@Value("${DNI_PROVIDER:apisnetpe}") String proveedor, @Value("${DNI_API_TOKEN:}") String token) {
        this.proveedor = proveedor;
        this.token = token;
    }

    public boolean configurado() {
        return token != null && !token.isBlank();
    }

    private boolean apiperu() {
        return "apiperu".equals(proveedor);
    }

    public Persona dni(String dni) {
        if (dni == null || !dni.matches("[0-9]{8}")) {
            throw new ErrorConsulta(400, "El DNI debe tener 8 dígitos");
        }
        JsonNode d = consultar(apiperu() ? "https://apiperu.dev/api/dni" : "https://api.apis.net.pe/v2/reniec/dni",
                "dni", dni, "DNI");
        String nombres;
        String apellidos;
        if (apiperu()) {
            nombres = texto(d, "nombres");
            apellidos = (texto(d, "apellido_paterno") + " " + texto(d, "apellido_materno")).trim();
        } else {
            nombres = texto(d, "nombres");
            apellidos = (texto(d, "apellidoPaterno") + " " + texto(d, "apellidoMaterno")).trim();
        }
        if (nombres.isBlank() && apellidos.isBlank()) {
            throw new ErrorConsulta(404, "No se encontró ese DNI");
        }
        return new Persona(dni, nombres, apellidos);
    }

    public Empresa ruc(String ruc) {
        if (ruc == null || !ruc.matches("[0-9]{11}")) {
            throw new ErrorConsulta(400, "El RUC debe tener 11 dígitos");
        }
        JsonNode d = consultar(apiperu() ? "https://apiperu.dev/api/ruc" : "https://api.apis.net.pe/v2/sunat/ruc",
                "ruc", ruc, "RUC");
        String razon = texto(d, "nombre_o_razon_social").isBlank() ? texto(d, "razonSocial") : texto(d, "nombre_o_razon_social");
        if (razon.isBlank()) {
            throw new ErrorConsulta(404, "No se encontró ese RUC");
        }
        String direccion = texto(d, "direccion_completa").isBlank() ? texto(d, "direccion") : texto(d, "direccion_completa");
        return new Empresa(ruc, razon, direccion, texto(d, "estado").toUpperCase(), texto(d, "condicion").toUpperCase());
    }

    private JsonNode consultar(String url, String campo, String numero, String que) {
        if (!configurado()) {
            throw new ErrorConsulta(503, "La consulta de " + que + " no está configurada");
        }
        HttpRequest.Builder req = HttpRequest.newBuilder().timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + token).header("Accept", "application/json");
        if (apiperu()) {
            req.uri(URI.create(url)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"" + campo + "\":\"" + numero + "\"}"));
        } else {
            req.uri(URI.create(url + "?numero=" + URLEncoder.encode(numero, StandardCharsets.UTF_8))).GET();
        }
        HttpResponse<String> r;
        try {
            r = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new ErrorConsulta(502, "No se pudo contactar al servicio de consulta de " + que);
        }
        int s = r.statusCode();
        if (s == 400 || s == 404 || s == 422) {
            throw new ErrorConsulta(404, "No se encontró ese " + que);
        }
        if (s == 401 || s == 403) {
            throw new ErrorConsulta(502, "El token del servicio de consulta no es válido");
        }
        if (s < 200 || s >= 300) {
            throw new ErrorConsulta(502, "El servicio de consulta de " + que + " no respondió correctamente");
        }
        try {
            JsonNode raiz = json.readTree(r.body());
            if (apiperu()) {
                if (!raiz.path("success").asBoolean(false) || raiz.path("data").isMissingNode()) {
                    throw new ErrorConsulta(404, "No se encontró ese " + que);
                }
                return raiz.path("data");
            }
            return raiz;
        } catch (ErrorConsulta e) {
            throw e;
        } catch (Exception e) {
            throw new ErrorConsulta(502, "El servicio de consulta de " + que + " no respondió correctamente");
        }
    }

    private static String texto(JsonNode n, String campo) {
        JsonNode v = n.path(campo);
        return v.isMissingNode() || v.isNull() ? "" : v.asString("").trim();
    }
}
