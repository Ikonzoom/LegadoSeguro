package com.legadoseguro.controller;

import com.legadoseguro.config.SecurityConfig;
import com.legadoseguro.security.JwtService;
import com.legadoseguro.security.SesionJwt;
import com.legadoseguro.service.LiberacionService;
import com.legadoseguro.service.ReglaNegocioException;
import com.legadoseguro.service.ValidadorPortalService;
import com.legadoseguro.util.LimitePorMinuto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Portal del validador externo: aprueba o rechaza la entrega de los activos financieros. */
@Controller
@RequestMapping("/validador")
public class ValidadorController {

    private final ValidadorPortalService validador;
    private final LiberacionService liberacion;
    private final SesionJwt sesion;
    private final LimitePorMinuto limite;
    private final Demo demo;

    public ValidadorController(ValidadorPortalService validador, LiberacionService liberacion, SesionJwt sesion,
            LimitePorMinuto limite, Demo demo) {
        this.validador = validador;
        this.liberacion = liberacion;
        this.sesion = sesion;
        this.limite = limite;
        this.demo = demo;
    }

    @GetMapping("/ingreso")
    public String ingreso(@RequestParam(required = false) String correo, Model model) {
        model.addAttribute("correo", correo);
        return "validador/ingreso";
    }

    @PostMapping("/ingreso/codigo")
    public String codigo(@RequestParam String correo, RedirectAttributes flash) {
        limite.verificar("validador-codigo", 5);
        demo.codigo(flash, validador.enviarCodigo(correo), correo);
        flash.addFlashAttribute("exito", "Si tu correo es de un validador externo, te enviamos un código");
        flash.addAttribute("correo", correo.trim().toLowerCase());
        return "redirect:/validador/ingreso";
    }

    @PostMapping("/ingreso/entrar")
    public String entrar(@RequestParam String correo, @RequestParam String codigo, HttpServletRequest request,
            HttpServletResponse response, RedirectAttributes flash) {
        limite.verificar("validador-entrar", 10);
        try {
            validador.entrar(correo, codigo);
        } catch (ReglaNegocioException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            flash.addAttribute("correo", correo);
            return "redirect:/validador/ingreso";
        }
        sesion.iniciar(correo, SecurityConfig.VALIDADOR, JwtService.DURACION_PORTAL, request, response);
        return "redirect:/validador";
    }

    @GetMapping
    public String inicio(Principal p, Model model) {
        model.addAttribute("correo", p.getName());
        model.addAttribute("solicitudes", validador.solicitudes(p.getName()));
        return "validador/inicio";
    }

    @PostMapping("/{id}/decision")
    public String decidir(@PathVariable Integer id, @RequestParam boolean aprobar,
            @RequestParam(required = false) String observacion, Principal p, RedirectAttributes flash) {
        liberacion.decidirValidacion(p.getName(), id, aprobar, observacion);
        flash.addFlashAttribute("exito", aprobar ? "Aprobaste la entrega de los activos financieros" : "Rechazaste la entrega");
        return "redirect:/validador";
    }
}
