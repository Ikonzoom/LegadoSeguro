package com.legadoseguro.controller;

import com.legadoseguro.model.Beneficiario;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.BeneficiarioService;
import java.security.Principal;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * M11 — Tarjeta de emergencia: hoja imprimible que el propietario deja junto a sus papeles.
 * Lleva las instrucciones para el heredero y un QR al portal. No contiene datos sensibles:
 * solo el nombre del titular y el nombre y parentesco de sus herederos.
 */
@Controller
public class TarjetaController {

    private final BeneficiarioService herederos;
    private final Actual actual;
    private final String urlBase;

    public TarjetaController(BeneficiarioService herederos, Actual actual,
            @Value("${legadoseguro.url-base:http://localhost:8080}") String urlBase) {
        this.herederos = herederos;
        this.actual = actual;
        this.urlBase = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
    }

    @GetMapping("/tarjeta")
    public String tarjeta(Principal p, Model model) {
        Usuario u = actual.de(p);
        List<Beneficiario> lista = herederos.activosDe(u).stream()
                .sorted(Comparator.comparing(Beneficiario::getNombres, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
        // "Ana (Hija/o), Luis (Hermano/a)"
        String designados = lista.stream()
                .map(b -> b.getNombres() + " (" + b.getParentesco() + ")")
                .collect(Collectors.joining(", "));
        model.addAttribute("titular", u.getNombres() + " " + u.getApellidos());
        model.addAttribute("designados", designados);
        model.addAttribute("portal", urlBase + "/portal/ingreso");
        return "tarjeta";
    }
}
