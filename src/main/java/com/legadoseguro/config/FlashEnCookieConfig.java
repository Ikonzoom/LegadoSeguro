package com.legadoseguro.config;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ResponseCookie;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.FlashMapManager;
import org.springframework.web.servlet.support.AbstractFlashMapManager;
import tools.jackson.databind.json.JsonMapper;

/**
 * Los mensajes que se muestran después de redirigir ("Activo guardado", errores...) viajan en una cookie
 * en lugar de la sesión del servidor: así la aplicación es 100 % sin sesiones (stateless).
 */
@Configuration
public class FlashEnCookieConfig {

    @Bean(name = "flashMapManager")
    FlashMapManager flashMapManager() {
        return new FlashEnCookie();
    }

    static final class FlashEnCookie extends AbstractFlashMapManager {

        private static final String NOMBRE = "LS_FLASH";
        private final JsonMapper json = JsonMapper.builder().build();

        @Override
        @SuppressWarnings("unchecked")
        protected List<FlashMap> retrieveFlashMaps(HttpServletRequest request) {
            if (request.getCookies() == null) {
                return null;
            }
            for (Cookie c : request.getCookies()) {
                if (NOMBRE.equals(c.getName()) && !c.getValue().isBlank()) {
                    try {
                        String texto = new String(Base64.getUrlDecoder().decode(c.getValue()), StandardCharsets.UTF_8);
                        List<Map<String, Object>> datos = json.readValue(texto, List.class);
                        List<FlashMap> lista = new ArrayList<>();
                        for (Map<String, Object> d : datos) {
                            FlashMap f = new FlashMap();
                            f.putAll((Map<String, Object>) d.get("atributos"));
                            f.setTargetRequestPath((String) d.get("ruta"));
                            ((Map<String, List<String>>) d.getOrDefault("parametros", Map.of()))
                                    .forEach((k, v) -> v.forEach(x -> f.addTargetRequestParam(k, x)));
                            f.setExpirationTime(((Number) d.get("vence")).longValue());
                            lista.add(f);
                        }
                        return lista;
                    } catch (Exception e) {
                        return null;
                    }
                }
            }
            return null;
        }

        @Override
        protected void updateFlashMaps(List<FlashMap> flashMaps, HttpServletRequest request, HttpServletResponse response) {
            ResponseCookie.ResponseCookieBuilder cookie;
            if (flashMaps.isEmpty()) {
                cookie = ResponseCookie.from(NOMBRE, "").maxAge(0);
            } else {
                List<Map<String, Object>> datos = new ArrayList<>();
                for (FlashMap f : flashMaps) {
                    Map<String, Object> atributos = new LinkedHashMap<>();
                    f.forEach((k, v) -> {
                        if (v instanceof String || v instanceof Number || v instanceof Boolean) {
                            atributos.put(k, v);
                        }
                    });
                    Map<String, Object> d = new LinkedHashMap<>();
                    d.put("atributos", atributos);
                    d.put("ruta", f.getTargetRequestPath());
                    d.put("parametros", f.getTargetRequestParams());
                    d.put("vence", f.getExpirationTime());
                    datos.add(d);
                }
                String valor = Base64.getUrlEncoder().withoutPadding()
                        .encodeToString(json.writeValueAsString(datos).getBytes(StandardCharsets.UTF_8));
                cookie = ResponseCookie.from(NOMBRE, valor).maxAge(180);
            }
            response.addHeader("Set-Cookie", cookie.httpOnly(true).secure(request.isSecure()).sameSite("Lax").path("/")
                    .build().toString());
        }

        @Override
        protected Object getFlashMapsMutex(HttpServletRequest request) {
            return null; // sin sesión no hay nada que sincronizar
        }
    }
}
