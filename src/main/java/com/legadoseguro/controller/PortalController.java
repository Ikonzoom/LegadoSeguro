package com.legadoseguro.controller;

import com.legadoseguro.config.SecurityConfig;
import com.legadoseguro.security.JwtService;
import com.legadoseguro.security.SesionJwt;
import com.legadoseguro.model.Beneficiario;
import com.legadoseguro.service.DocumentoService;
import com.legadoseguro.service.FallecimientoService;
import com.legadoseguro.service.PortalService;
import com.legadoseguro.service.ReglaNegocioException;
import com.legadoseguro.util.LimitePorMinuto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Portal del heredero: ingreso con código, verificación en tres capas, confirmación, documentos y lo recibido. */
@Controller
@RequestMapping("/portal")
public class PortalController {

    public record Designacion(Beneficiario heredero, List<DocumentoService.ItemChecklist> documentos, boolean listos,
            Object avisoEnviado, Object reporte, boolean puedeReportar) {
    }

    private final PortalService portal;
    private final DocumentoService documentos;
    private final FallecimientoService fallecimientos;
    private final SesionJwt sesion;
    private final LimitePorMinuto limite;
    private final Demo demo;

    public PortalController(PortalService portal, DocumentoService documentos, FallecimientoService fallecimientos,
            SesionJwt sesion, LimitePorMinuto limite, Demo demo) {
        this.portal = portal;
        this.documentos = documentos;
        this.fallecimientos = fallecimientos;
        this.sesion = sesion;
        this.limite = limite;
        this.demo = demo;
    }

    // ---------- Ingreso con código ----------

    @GetMapping("/ingreso")
    public String ingreso(@RequestParam(required = false) String correo, Model model) {
        model.addAttribute("correo", correo);
        return "portal/ingreso";
    }

    @PostMapping("/ingreso/codigo")
    public String codigo(@RequestParam String correo, RedirectAttributes flash) {
        limite.verificar("portal-codigo", 5);
        demo.codigo(flash, portal.enviarCodigo(correo), correo);
        flash.addFlashAttribute("exito", "Si tu correo está registrado como heredero, te enviamos un código");
        flash.addAttribute("correo", correo.trim().toLowerCase());
        return "redirect:/portal/ingreso";
    }

    @PostMapping("/ingreso/entrar")
    public String entrar(@RequestParam String correo, @RequestParam String codigo, HttpServletRequest request,
            HttpServletResponse response, RedirectAttributes flash) {
        limite.verificar("portal-entrar", 10);
        try {
            portal.entrar(correo, codigo);
        } catch (ReglaNegocioException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            flash.addAttribute("correo", correo);
            return "redirect:/portal/ingreso";
        }
        sesion.iniciar(correo, SecurityConfig.BENEFICIARIO, JwtService.DURACION_PORTAL, request, response);
        return "redirect:/portal";
    }

    // ---------- Inicio del portal ----------

    @GetMapping
    public String inicio(Principal p, Model model) {
        String correo = p.getName();
        List<Designacion> designaciones = new ArrayList<>();
        for (Beneficiario b : portal.herederos(correo)) {
            if (b.isCorreoVerificado()) {
                designaciones.add(new Designacion(b, documentos.checklist(b), documentos.documentosListos(b),
                        portal.avisoEnviado(b).orElse(null), fallecimientos.ultimo(b).orElse(null),
                        fallecimientos.puedeReportar(b)));
            }
        }
        model.addAttribute("nombre", portal.nombre(correo));
        model.addAttribute("correo", correo);
        model.addAttribute("solicitudes", portal.solicitudes(correo));
        model.addAttribute("designaciones", designaciones);
        model.addAttribute("hoy", LocalDate.now());
        return "portal/inicio";
    }

    // ---------- Acciones sobre una solicitud ----------

    @PostMapping("/solicitudes/{p}/{b}/dni")
    public String dni(@PathVariable("p") Integer idProceso, @PathVariable("b") Integer idBeneficiario, @RequestParam String dni,
            Principal principal, RedirectAttributes flash) {
        limite.verificar("portal-dni", 10);
        String enmascarado = portal.validarDni(principal.getName(), idProceso, idBeneficiario, dni);
        flash.addFlashAttribute("exito", "DNI " + enmascarado + " validado");
        return "redirect:/portal";
    }

    @PostMapping("/solicitudes/{p}/{b}/selfie")
    public String selfie(@PathVariable("p") Integer idProceso, @PathVariable("b") Integer idBeneficiario,
            @RequestParam String imagen, @RequestParam(defaultValue = "false") boolean consentimiento, Principal principal,
            RedirectAttributes flash) {
        portal.guardarSelfie(principal.getName(), idProceso, idBeneficiario, imagen, consentimiento);
        flash.addFlashAttribute("exito", "Foto guardada cifrada");
        return "redirect:/portal";
    }

    @PostMapping("/solicitudes/{p}/{b}/selfie/borrar")
    public String borrarSelfie(@PathVariable("p") Integer idProceso, @PathVariable("b") Integer idBeneficiario,
            Principal principal, RedirectAttributes flash) {
        portal.borrarSelfie(principal.getName(), idProceso, idBeneficiario);
        flash.addFlashAttribute("exito", "Borramos tu foto y tu consentimiento");
        return "redirect:/portal";
    }

    @PostMapping("/solicitudes/{p}/{b}/confirmar")
    public String confirmar(@PathVariable("p") Integer idProceso, @PathVariable("b") Integer idBeneficiario,
            Principal principal, RedirectAttributes flash) {
        portal.confirmar(principal.getName(), idProceso, idBeneficiario);
        flash.addFlashAttribute("exito", "Confirmaste tu participación");
        return "redirect:/portal";
    }

    @PostMapping("/solicitudes/{p}/{b}/objecion")
    public String objetar(@PathVariable("p") Integer idProceso, @PathVariable("b") Integer idBeneficiario,
            @RequestParam String motivo, Principal principal, RedirectAttributes flash) {
        portal.objetar(principal.getName(), idProceso, idBeneficiario, motivo);
        flash.addFlashAttribute("exito", "Registramos tu objeción y avisamos al titular");
        return "redirect:/portal";
    }

    // ---------- Documentos y fallecimiento ----------

    @PostMapping("/documentos/{b}/{r}")
    public String marcar(@PathVariable("b") Integer idBeneficiario, @PathVariable("r") Integer idRequisito,
            @RequestParam boolean entregado, Principal principal) {
        portal.marcarDocumento(principal.getName(), idBeneficiario, idRequisito, entregado);
        return "redirect:/portal#documentos";
    }

    @PostMapping("/documentos/{b}/listos")
    public String listos(@PathVariable("b") Integer idBeneficiario, Principal principal, RedirectAttributes flash) {
        limite.verificar("portal-listos", 5);
        portal.avisarDocumentosListos(principal.getName(), idBeneficiario);
        flash.addFlashAttribute("exito", "Avisamos a quien te designó");
        return "redirect:/portal";
    }

    @PostMapping("/fallecimiento/{b}")
    public String fallecimiento(@PathVariable("b") Integer idBeneficiario,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFallecimiento,
            @RequestParam String documento, @RequestParam(defaultValue = "false") boolean declaracion, Principal principal,
            RedirectAttributes flash) {
        limite.verificar("portal-fallecimiento", 5);
        fallecimientos.reportar(portal.herederoVerificado(principal.getName(), idBeneficiario), fechaFallecimiento,
                documento, declaracion);
        flash.addFlashAttribute("exito", "Enviamos tu reporte. El administrador lo revisará.");
        return "redirect:/portal";
    }
}
