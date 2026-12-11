package com.legadoseguro.controller;

import com.legadoseguro.service.CorreoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Código de verificación de 6 dígitos: flujo real, se envía SOLO por correo y nunca se muestra en pantalla
 * ({@code legadoseguro.demo.mostrar-codigos=false}, el valor por defecto).
 * Con {@code true} se mostraría únicamente cuando el correo no puede llegar a ningún buzón:
 * <ul>
 *   <li>no hay servidor SMTP configurado (SMTP_HOST vacío), o</li>
 *   <li>el destino es una cuenta de prueba {@code @legadoseguro.pe}, que no tiene buzón.</li>
 * </ul>
 */
@Component
public class Demo {

    private final CorreoService correo;
    private final boolean permitido;

    public Demo(CorreoService correo, @Value("${legadoseguro.demo.mostrar-codigos:false}") boolean permitido) {
        this.correo = correo;
        this.permitido = permitido;
    }

    public void codigo(RedirectAttributes flash, String codigo, String destino) {
        if (codigo != null && permitido && !llegaAlCorreo(destino)) {
            flash.addFlashAttribute("codigoDemo", codigo);
        }
    }

    /** true si el código sale por correo hacia un buzón real. */
    private boolean llegaAlCorreo(String destino) {
        return correo.configurado() && destino != null && !destino.trim().toLowerCase().endsWith("@legadoseguro.pe");
    }
}
