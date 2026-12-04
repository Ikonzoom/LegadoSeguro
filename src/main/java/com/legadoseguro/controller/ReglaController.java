package com.legadoseguro.controller;

import com.legadoseguro.dto.ReglaForm;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.ReglaNegocioException;
import com.legadoseguro.service.ReglaService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** M4 — Regla de liberación y validador externo. */
@Controller
@RequestMapping("/reglas")
public class ReglaController {

    private final ReglaService reglas;
    private final Actual actual;

    public ReglaController(ReglaService reglas, Actual actual) {
        this.reglas = reglas;
        this.actual = actual;
    }

    @GetMapping
    public String ver(Principal p, Model model) {
        Usuario u = actual.de(p);
        return pantalla(u, reglas.formulario(u), model);
    }

    @PostMapping
    public String guardar(@Valid @ModelAttribute("form") ReglaForm form, BindingResult errores, Principal p, Model model,
            RedirectAttributes flash) {
        Usuario u = actual.de(p);
        if (errores.hasErrors()) {
            return pantalla(u, form, model);
        }
        try {
            reglas.guardar(u, form);
        } catch (ReglaNegocioException ex) {
            errores.reject("regla", ex.getMessage());
            return pantalla(u, form, model);
        }
        flash.addFlashAttribute("exito", "Regla de liberación guardada");
        return "redirect:/reglas";
    }

    @PostMapping("/validador")
    public String validador(@RequestParam String nombres, @RequestParam String correo,
            @RequestParam(required = false) String telefono, Principal p, RedirectAttributes flash) {
        reglas.guardarValidador(actual.de(p), nombres, correo, telefono);
        flash.addFlashAttribute("exito", "Validador externo guardado");
        return "redirect:/reglas";
    }

    private String pantalla(Usuario u, ReglaForm form, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("activa", reglas.reglaActiva(u).isPresent());
        model.addAttribute("sugerencia", reglas.sugerencia(u));
        model.addAttribute("maxConfirmaciones", reglas.maxConfirmaciones(u));
        model.addAttribute("esperas", ReglaService.ESPERAS);
        model.addAttribute("validador", reglas.validador(u).orElse(null));
        return "reglas";
    }
}
