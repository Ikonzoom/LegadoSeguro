package com.legadoseguro.controller;

import com.legadoseguro.dao.ConfirmacionBeneficiarioRepository;
import com.legadoseguro.dao.EntregaRepository;
import com.legadoseguro.dao.ObjecionRepository;
import com.legadoseguro.dao.ProcesoLiberacionRepository;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.LiberacionService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** M5 — Procesos de liberación del propietario. */
@Controller
@RequestMapping("/procesos")
public class ProcesoController {

    private final ProcesoLiberacionRepository procesos;
    private final ConfirmacionBeneficiarioRepository confirmaciones;
    private final ObjecionRepository objeciones;
    private final EntregaRepository entregas;
    private final LiberacionService liberacion;
    private final Actual actual;

    public ProcesoController(ProcesoLiberacionRepository procesos, ConfirmacionBeneficiarioRepository confirmaciones,
            ObjecionRepository objeciones, EntregaRepository entregas, LiberacionService liberacion, Actual actual) {
        this.procesos = procesos;
        this.confirmaciones = confirmaciones;
        this.objeciones = objeciones;
        this.entregas = entregas;
        this.liberacion = liberacion;
        this.actual = actual;
    }

    @GetMapping
    public String lista(Principal p, Model model) {
        Usuario u = actual.de(p);
        model.addAttribute("procesos", procesos.findByPropietarioIdOrderByIdDesc(u.getId()));
        model.addAttribute("confirmaciones", confirmaciones);
        model.addAttribute("objeciones", objeciones);
        model.addAttribute("entregas", entregas);
        return "procesos";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        liberacion.cancelarPorPropietario(actual.de(p), id);
        flash.addFlashAttribute("exito", "Cancelaste el proceso de liberación: no se entregará nada.");
        return "redirect:/procesos";
    }

    @PostMapping("/{id}/objeciones/{idObjecion}/resolver")
    public String resolver(@PathVariable Integer id, @PathVariable Integer idObjecion, Principal p, RedirectAttributes flash) {
        liberacion.resolverObjecionPropietario(actual.de(p), id, idObjecion);
        flash.addFlashAttribute("exito", "Objeción marcada como resuelta");
        return "redirect:/procesos";
    }
}
