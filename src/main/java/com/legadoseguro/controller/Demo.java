package com.legadoseguro.controller;

import com.legadoseguro.service.CorreoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Modo demostración: muestra en pantalla el código de 6 dígitos que se envió por correo, para poder probar
 * con las cuentas de prueba (que no tienen buzón). En producción: legadoseguro.demo.mostrar-codigos=false.
 */
@Component
public class Demo {

    private final CorreoService correo;
    private final boolean mostrar;

    public Demo(CorreoService correo, @Value("${legadoseguro.demo.mostrar-codigos:true}") boolean mostrar) {
        this.correo = correo;
        this.mostrar = mostrar;
    }

    public void codigo(RedirectAttributes flash, String codigo) {
        if (codigo != null && mostrar) {
            flash.addFlashAttribute("codigoDemo", codigo);
        }
    }
}
