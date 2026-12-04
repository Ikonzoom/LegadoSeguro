package com.legadoseguro.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/** Swagger: documenta la API y permite probarla con el botón "Authorize" pegando el JWT. */
@Configuration
@OpenAPIDefinition(info = @Info(title = "LegadoSeguro API", version = "1.0",
        description = "API REST de LegadoSeguro. Obtén el token en POST /api/auth/login y úsalo como Bearer."),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
