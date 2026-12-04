package com.legadoseguro.config;

import java.util.Properties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** Correo SMTP con las mismas variables del .env de LegadoSeguro JS. Sin SMTP_HOST, no se envían correos. */
@Configuration
public class CorreoConfig {

    @Bean
    @ConditionalOnExpression("'${SMTP_HOST:}' != ''")
    JavaMailSender javaMailSender(@Value("${SMTP_HOST}") String host, @Value("${SMTP_PORT:587}") int puerto,
            @Value("${SMTP_USER:}") String usuario, @Value("${SMTP_PASS:}") String clave) {
        JavaMailSenderImpl s = new JavaMailSenderImpl();
        s.setHost(host);
        s.setPort(puerto);
        s.setUsername(usuario);
        s.setPassword(clave);
        s.setDefaultEncoding("UTF-8");
        Properties p = s.getJavaMailProperties();
        p.put("mail.smtp.auth", "true");
        p.put("mail.smtp.connectiontimeout", "10000");
        p.put("mail.smtp.timeout", "10000");
        if (puerto == 465) {
            p.put("mail.smtp.ssl.enable", "true");
        } else {
            p.put("mail.smtp.starttls.enable", "true");
        }
        return s;
    }
}
