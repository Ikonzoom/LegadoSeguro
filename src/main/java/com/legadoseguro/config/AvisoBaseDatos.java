package com.legadoseguro.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Al terminar de arrancar indica en la consola qué base de datos se está usando.
 * Si es la base en memoria (H2), avisa que los datos se perderán al reiniciar.
 */
@Component
public class AvisoBaseDatos {

    private static final Logger log = LoggerFactory.getLogger(AvisoBaseDatos.class);

    private final String url;

    public AvisoBaseDatos(@Value("${spring.datasource.url}") String url) {
        this.url = url;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void avisar() {
        if (url.startsWith("jdbc:h2:mem")) {
            log.warn("Base de datos EN MEMORIA (H2): lo que se registre se BORRA al reiniciar. "
                    + "Para guardar los datos arranca sin perfil o con --spring.profiles.active=postgres");
        } else {
            log.info("Base de datos persistente: {}", url.replaceAll("\\?.*$", ""));
        }
    }
}
