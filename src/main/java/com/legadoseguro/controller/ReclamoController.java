package com.legadoseguro.controller;

import com.legadoseguro.dto.ReclamoForm;
import com.legadoseguro.model.Reclamo;
import com.legadoseguro.service.ReclamoService;
import com.legadoseguro.util.LimitePorMinuto;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

/** Libro de reclamaciones virtual (público). */
@Controller
@RequestMapping("/reclamaciones")
public class ReclamoController {

    private final ReclamoService reclamos;
    private final LimitePorMinuto limite;

    public ReclamoController(ReclamoService reclamos, LimitePorMinuto limite) {
        this.reclamos = reclamos;
        this.limite = limite;
    }

    @GetMapping
    public String form(Model model) {
        model.addAttribute("form", new ReclamoForm());
        return "reclamaciones";
    }

    @PostMapping
    public String registrar(@Valid @ModelAttribute("form") ReclamoForm form, BindingResult errores, Model model) {
        if (errores.hasErrors()) {
            return "reclamaciones";
        }
        limite.verificar("reclamo", 3);
        Reclamo r = reclamos.registrar(form);
        model.addAttribute("reclamo", r);
        model.addAttribute("limite", ReclamoService.fechaLimite(r.getFechaRegistro()));
        return "reclamaciones-ok";
    }
}
