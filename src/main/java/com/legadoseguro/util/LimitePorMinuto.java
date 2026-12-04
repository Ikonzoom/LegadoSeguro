package com.legadoseguro.util;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.legadoseguro.service.ReglaNegocioException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * Límite de intentos por IP y por minuto en las rutas públicas (códigos, portal, reclamos).
 * Usa la caché con vencimiento de Google Guava (librería del sílabo).
 */
@Component
public class LimitePorMinuto {

    private final LoadingCache<String, AtomicInteger> contadores = CacheBuilder.newBuilder()
            .expireAfterWrite(1, TimeUnit.MINUTES)
            .maximumSize(10_000)
            .build(CacheLoader.from(() -> new AtomicInteger()));

    public void verificar(String accion, int maximo) {
        String clave = accion + "|" + Web.ip();
        if (contadores.getUnchecked(clave).incrementAndGet() > maximo) {
            throw new ReglaNegocioException("Demasiadas consultas, espera un minuto");
        }
    }
}
