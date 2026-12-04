package com.legadoseguro.controller;

import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.UsuarioService;
import java.security.Principal;
import org.springframework.stereotype.Component;

/** Obtiene la cuenta del usuario con sesión. */
@Component
public class Actual {

    private final UsuarioService usuarios;

    public Actual(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    public Usuario de(Principal principal) {
        return usuarios.buscarPorCorreo(principal.getName());
    }
}
