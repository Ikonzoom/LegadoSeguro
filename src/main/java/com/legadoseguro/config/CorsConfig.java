package com.legadoseguro.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * CORS: qué otros orígenes (un frontend en otro puerto, por ejemplo) pueden llamar a la API REST desde el navegador.
 * Postman no necesita CORS (no es un navegador). Los orígenes se configuran con CORS_ORIGENES (separados por comas).
 */
@Configuration
public class CorsConfig {

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${CORS_ORIGENES:http://localhost:4200,http://localhost:3000,http://localhost:5173}") List<String> origenes) {
        CorsConfiguration api = new CorsConfiguration();
        api.setAllowedOrigins(origenes);
        api.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        api.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        api.setExposedHeaders(List.of("Authorization"));
        api.setAllowCredentials(false); // la API usa el JWT en la cabecera, no cookies
        api.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", api);
        return fuente;
    }
}
