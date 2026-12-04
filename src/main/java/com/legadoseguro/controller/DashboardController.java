package com.legadoseguro.controller;

import com.legadoseguro.dao.AuditoriaRepository;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.DashboardService;
import com.legadoseguro.service.ReporteService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Pantalla principal del propietario. */
@Controller
public class DashboardController {

    private final DashboardService dashboard;
    private final AuditoriaRepository auditoria;
    private final Actual actual;

    public DashboardController(DashboardService dashboard, AuditoriaRepository auditoria, Actual actual) {
        this.dashboard = dashboard;
        this.auditoria = auditoria;
        this.actual = actual;
    }

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        Usuario u = actual.de(principal);
        if (u.esAdmin()) {
            return "redirect:/admin";
        }
        model.addAttribute("r", dashboard.propietario(u));
        model.addAttribute("recientes", dashboard.actividadReciente(u, auditoria));
        model.addAttribute("legible", new ReporteService.Legible());
        return "dashboard";
    }
}
