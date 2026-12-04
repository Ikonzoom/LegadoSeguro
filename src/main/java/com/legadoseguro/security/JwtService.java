package com.legadoseguro.security;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

/**
 * Emite y verifica los JWT de LegadoSeguro (HS256, firmados con JWT_SECRET).
 * El token lleva el correo (sub), el rol y una fecha de vencimiento: no hay sesiones en el servidor.
 * Al cerrar sesión el identificador del token (jti) queda revocado hasta que venza.
 */
@Service
public class JwtService {

    public static final String EMISOR = "legadoseguro";
    public static final Duration DURACION_CUENTA = Duration.ofHours(8);
    public static final Duration DURACION_PORTAL = Duration.ofHours(4);

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    /** Tokens revocados (logout): se olvidan solos cuando ya habrían vencido. Caché de Google Guava. */
    private final Cache<String, Boolean> revocados = CacheBuilder.newBuilder()
            .expireAfterWrite(DURACION_CUENTA.toHours(), TimeUnit.HOURS).maximumSize(100_000).build();

    public JwtService(@Value("${JWT_SECRET:}") String secreto) {
        if (secreto == null || secreto.length() < 32) {
            log.warn("Falta JWT_SECRET (mínimo 32 caracteres): se usa una clave solo para desarrollo");
            secreto = "clave-jwt-solo-para-desarrollo-cambiala-en-el-env-1234567890";
        }
        SecretKey clave = new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableSecret<>(clave));
        NimbusJwtDecoder d = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
        d.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(EMISOR), noRevocado()));
        this.decoder = d;
    }

    public JwtDecoder decoder() {
        return decoder;
    }

    /** Crea el token firmado para el correo y el rol indicados. */
    public String emitir(String correo, String rol, Duration duracion) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(EMISOR)
                .subject(correo.trim().toLowerCase())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(duracion))
                .id(UUID.randomUUID().toString())
                .claim("roles", List.of(rol))
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
    }

    public void revocar(Jwt jwt) {
        if (jwt != null && jwt.getId() != null) {
            revocados.put(jwt.getId(), Boolean.TRUE);
        }
    }

    private OAuth2TokenValidator<Jwt> noRevocado() {
        return jwt -> jwt.getId() != null && revocados.getIfPresent(jwt.getId()) != null
                ? OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "El token fue revocado (cerraste sesión)", null))
                : OAuth2TokenValidatorResult.success();
    }
}
