package com.legadoseguro.controller;

import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.BeneficiarioService;
import com.legadoseguro.service.CajaService;
import com.legadoseguro.service.MensajeService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Mensajes póstumos cifrados para los herederos. */
@Controller
@RequestMapping("/mensajes")
public class MensajeController {

    private final MensajeService mensajes;
    private final BeneficiarioService herederos;
    private final CajaService cajas;
    private final Actual actual;

    public MensajeController(MensajeService mensajes, BeneficiarioService herederos, CajaService cajas, Actual actual) {
        this.cajas = cajas;
        this.mensajes = mensajes;
        this.herederos = herederos;
        this.actual = actual;
    }

    @GetMapping
    public String lista(@RequestParam(required = false) Integer ver, Principal p, Model model) {
        Usuario u = actual.de(p);
        model.addAttribute("mensajes", mensajes.listar(u));
        model.addAttribute("herederos", herederos.activosDe(u));
        model.addAttribute("maximo", MensajeService.MAXIMO);
        model.addAttribute("cajas", cajas.listar(u));
        model.addAttribute("maxCajas", CajaService.MAX_CAJAS);
        if (ver != null) {
            model.addAttribute("idVer", ver);
            model.addAttribute("contenido", mensajes.leer(u, ver));
        }
        return "mensajes";
    }

    @PostMapping
    public String crear(@RequestParam(defaultValue = "TEXTO") String tipo, @RequestParam String titulo,
            @RequestParam String contenido, @RequestParam(required = false) Integer idBeneficiario, Principal p,
            RedirectAttributes flash) {
        mensajes.crear(actual.de(p), tipo, titulo, contenido, idBeneficiario);
        flash.addFlashAttribute("exito", "Mensaje guardado y cifrado. Se entregará solo si se libera tu legado.");
        return "redirect:/mensajes";
    }

    /** Recibe la caja ya cifrada en el navegador (JSON): texto cifrado, iv y la huella de cada parte. */
    @PostMapping(value = "/cajas", consumes = "application/json")
    @ResponseBody
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> crearCaja(@RequestBody CajaService.DatosCaja datos,
            Principal p) {
        try {
            return org.springframework.http.ResponseEntity.ok(java.util.Map.of("id", cajas.crear(actual.de(p), datos)));
        } catch (com.legadoseguro.service.ReglaNegocioException e) {
            return org.springframework.http.ResponseEntity.status(409).body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/cajas/{id}/eliminar")
    public String eliminarCaja(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        cajas.eliminar(actual.de(p), id);
        flash.addFlashAttribute("exito", "Caja eliminada");
        return "redirect:/mensajes";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        mensajes.eliminar(actual.de(p), id);
        flash.addFlashAttribute("exito", "Mensaje eliminado");
        return "redirect:/mensajes";
    }
}
