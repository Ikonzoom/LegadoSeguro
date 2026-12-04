package com.legadoseguro.controller;

import com.legadoseguro.dao.EntidadFinancieraRepository;
import com.legadoseguro.dao.TipoActivoRepository;
import com.legadoseguro.dto.ActivoForm;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.ActivoService;
import com.legadoseguro.service.BeneficiarioService;
import com.legadoseguro.service.ReglaNegocioException;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** M2 — Mis activos digitales. */
@Controller
@RequestMapping("/activos")
public class ActivoController {

    private final ActivoService activos;
    private final BeneficiarioService herederos;
    private final TipoActivoRepository tipos;
    private final EntidadFinancieraRepository entidades;
    private final Actual actual;

    public ActivoController(ActivoService activos, BeneficiarioService herederos, TipoActivoRepository tipos,
            EntidadFinancieraRepository entidades, Actual actual) {
        this.activos = activos;
        this.herederos = herederos;
        this.tipos = tipos;
        this.entidades = entidades;
        this.actual = actual;
    }

    @GetMapping
    public String lista(Principal p, Model model) {
        model.addAttribute("activos", activos.listar(actual.de(p)));
        return "activos/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Principal p, Model model) {
        return formulario(actual.de(p), new ActivoForm(), null, model);
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Integer id, Principal p, Model model) {
        Usuario u = actual.de(p);
        return formulario(u, activos.formulario(u, id), id, model);
    }

    @PostMapping({"", "/{id}"})
    public String guardar(@PathVariable(required = false) Integer id, @Valid @ModelAttribute("form") ActivoForm form,
            BindingResult errores, Principal p, Model model, RedirectAttributes flash) {
        Usuario u = actual.de(p);
        if (errores.hasErrors()) {
            return formulario(u, form, id, model);
        }
        try {
            if (id == null) {
                activos.crear(u, form);
                flash.addFlashAttribute("exito", "Activo registrado. Su descripción y su monto se guardaron cifrados.");
            } else {
                activos.editar(u, id, form);
                flash.addFlashAttribute("exito", "Activo actualizado");
            }
        } catch (ReglaNegocioException ex) {
            errores.reject("regla", ex.getMessage());
            return formulario(u, form, id, model);
        }
        return "redirect:/activos";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        activos.eliminar(actual.de(p), id);
        flash.addFlashAttribute("exito", "Activo eliminado");
        return "redirect:/activos";
    }

    @GetMapping("/{id}/historial")
    public String historial(@PathVariable Integer id, Principal p, Model model) {
        Usuario u = actual.de(p);
        model.addAttribute("nombre", activos.nombre(u, id));
        model.addAttribute("movimientos", activos.historial(u, id));
        return "activos/historial";
    }

    @PostMapping("/banco")
    public String nuevoBanco(@RequestParam String nombre, Principal p, RedirectAttributes flash) {
        activos.crearEntidad(actual.de(p), nombre);
        flash.addFlashAttribute("exito", "Banco agregado a tu lista: ya puedes elegirlo");
        return "redirect:/activos/nuevo";
    }

    private String formulario(Usuario u, ActivoForm form, Integer id, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("idActivo", id);
        model.addAttribute("tipos", tipos.findAllByOrderByIdAsc());
        model.addAttribute("entidades", entidades.visiblesPara(u.getId()));
        model.addAttribute("herederos", herederos.activosDe(u));
        return "activos/form";
    }
}
