package com.legadoseguro.controller;

import com.legadoseguro.dao.UsuarioRepository;
import com.legadoseguro.dto.UsuarioResponse;
import java.security.Principal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Pone en todas las vistas los datos del usuario con sesión (nombre e iniciales del menú lateral). */
@ControllerAdvice(basePackages = "com.legadoseguro.controller")
public class UsuarioActualAdvice {

    private final UsuarioRepository usuarioRepository;

    public UsuarioActualAdvice(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @ModelAttribute("usuarioActual")
    public UsuarioResponse usuarioActual(Principal principal) {
        if (principal == null) {
            return null;
        }
        return usuarioRepository.findByCorreoIgnoreCase(principal.getName()).map(UsuarioResponse::desde).orElse(null);
    }
}
