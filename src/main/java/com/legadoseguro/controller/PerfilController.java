package com.legadoseguro.controller;

import com.legadoseguro.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Perfil: datos personales y cambio de contraseña (el DNI no se edita). */
@Controller
@RequestMapping("/perfil")
public class PerfilController {

    private final UsuarioService usuarios;
    private final Actual actual;

    public PerfilController(UsuarioService usuarios, Actual actual) {
        this.usuarios = usuarios;
        this.actual = actual;
    }

    @GetMapping
    public String ver(Principal p, Model model) {
        model.addAttribute("u", actual.de(p));
        return "perfil";
    }

    @PostMapping
    public String guardar(@RequestParam String nombres, @RequestParam String apellidos, @RequestParam String correo,
            @RequestParam(required = false) String telefono, Principal p, HttpServletRequest request,
            jakarta.servlet.http.HttpServletResponse response, RedirectAttributes flash) {
        var u = actual.de(p);
        usuarios.editarPerfil(u, nombres, apellidos, correo, telefono);
        if (!u.getCorreo().equalsIgnoreCase(correo.trim())) {
            com.legadoseguro.security.TokenCookie.borrar(response, request); // con otro correo hay que volver a entrar
            return "redirect:/login?correo";
        }
        flash.addFlashAttribute("exito", "Datos actualizados");
        return "redirect:/perfil";
    }

    @PostMapping("/password")
    public String password(@RequestParam String actualPass, @RequestParam String nueva, Principal p, RedirectAttributes flash) {
        usuarios.cambiarPassword(actual.de(p), actualPass, nueva);
        flash.addFlashAttribute("exito", "Contraseña actualizada");
        return "redirect:/perfil";
    }
}
