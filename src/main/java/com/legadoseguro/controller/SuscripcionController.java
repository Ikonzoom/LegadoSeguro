package com.legadoseguro.controller;

import com.legadoseguro.model.Pago;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.ActivoService;
import com.legadoseguro.service.BeneficiarioService;
import com.legadoseguro.service.ComprobantePdfService;
import com.legadoseguro.service.NiubizService;
import com.legadoseguro.service.PlanService;
import com.legadoseguro.service.SuscripcionService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** M9 — Planes, pago (simulado), comprobantes y membresía. */
@Controller
@RequestMapping("/suscripcion")
public class SuscripcionController {

    private final SuscripcionService suscripciones;
    private final PlanService planes;
    private final ActivoService activos;
    private final BeneficiarioService herederos;
    private final NiubizService niubiz;
    private final ComprobantePdfService comprobantesPdf;
    private final Actual actual;

    public SuscripcionController(SuscripcionService suscripciones, PlanService planes, ActivoService activos,
            BeneficiarioService herederos, NiubizService niubiz, ComprobantePdfService comprobantesPdf, Actual actual) {
        this.niubiz = niubiz;
        this.comprobantesPdf = comprobantesPdf;
        this.suscripciones = suscripciones;
        this.planes = planes;
        this.activos = activos;
        this.herederos = herederos;
        this.actual = actual;
    }

    @GetMapping
    public String ver(@RequestParam(required = false) Integer pedido, Principal p, Model model) {
        Usuario u = actual.de(p);
        if (pedido != null) {
            suscripciones.pagosDe(u).stream().filter(x -> pedido.equals(x.getNumeroPedido())).findFirst().ifPresent(x -> {
                model.addAttribute("COMPLETADO".equals(x.getEstado()) ? "exito" : "error", suscripciones.mensajeResultado(x));
            });
        }
        var vigente = planes.suscripcionVigente(u.getId()).orElse(null);
        model.addAttribute("planActual", planes.planActual(u.getId()));
        model.addAttribute("suscripcion", vigente);
        model.addAttribute("membresia", SuscripcionService.membresia(vigente));
        model.addAttribute("planes", suscripciones.planesActivos());
        model.addAttribute("pagos", suscripciones.pagosDe(u));
        model.addAttribute("usoActivos", activos.listar(u).size());
        model.addAttribute("usoHerederos", herederos.activosDe(u).size());
        return "suscripcion";
    }

    @PostMapping("/pagar")
    public String iniciar(@RequestParam Integer idPlan, @RequestParam(defaultValue = "false") boolean aceptoTerminos,
            @RequestParam(defaultValue = "BOLETA") String tipoComprobante, @RequestParam(required = false) String ruc,
            @RequestParam(required = false) String razonSocial, Principal p) {
        Pago pago = suscripciones.iniciarPago(actual.de(p), idPlan, aceptoTerminos, tipoComprobante, ruc, razonSocial);
        return "redirect:/suscripcion/pago/" + pago.getId();
    }

    @GetMapping("/pago/{id}")
    public String pago(@PathVariable Integer id, Principal p, Model model) {
        Usuario u = actual.de(p);
        Pago pago = suscripciones.pagoPropio(u, id);
        model.addAttribute("pago", pago);
        model.addAttribute("niubiz", niubiz.activo());
        if (niubiz.activo() && "PENDIENTE".equals(pago.getEstado())) {
            model.addAttribute("sessionKey", niubiz.crearSesion(pago.getMonto(), com.legadoseguro.util.Web.ip()));
            model.addAttribute("merchantId", niubiz.merchantId());
            model.addAttribute("urlScript", niubiz.urlScript());
            model.addAttribute("pruebas", niubiz.modoPruebas());
            model.addAttribute("correo", niubiz.modoPruebas() ? null : u.getCorreo());
        }
        return "suscripcion-pago";
    }

    @PostMapping("/pago/{id}")
    public String confirmar(@PathVariable Integer id, @RequestParam(defaultValue = "true") boolean aprobar,
            @RequestParam(required = false) String numeroTarjeta, Principal p, RedirectAttributes flash) {
        String digitos = numeroTarjeta == null ? "" : numeroTarjeta.replaceAll("\\D", "");
        Pago pago = suscripciones.confirmarPagoSimulado(actual.de(p), id, aprobar,
                digitos.length() >= 4 ? digitos.substring(digitos.length() - 4) : null);
        if ("COMPLETADO".equals(pago.getEstado())) {
            flash.addFlashAttribute("exito", "Pago aprobado. Ya tienes el plan " + pago.getSuscripcion().getPlan().getNombre()
                    + ". Comprobante " + SuscripcionService.comprobante(pago) + ".");
        } else {
            flash.addFlashAttribute("error", "Operación denegada (simulación). No se cobró nada.");
        }
        return "redirect:/suscripcion";
    }

    @GetMapping("/comprobante/{id}")
    public String comprobante(@PathVariable Integer id, Principal p, Model model) {
        Pago pago = suscripciones.pagoPropio(actual.de(p), id);
        if (!"COMPLETADO".equals(pago.getEstado())) {
            throw new com.legadoseguro.service.ReglaNegocioException("Solo los pagos aprobados tienen comprobante");
        }
        BigDecimal subtotal = pago.getMonto().divide(new BigDecimal("1.18"), 2, RoundingMode.HALF_UP);
        model.addAttribute("pago", pago);
        model.addAttribute("numero", SuscripcionService.comprobante(pago));
        model.addAttribute("subtotal", subtotal);
        model.addAttribute("igv", pago.getMonto().subtract(subtotal));
        return "comprobante";
    }

    /** Descarga del comprobante en PDF (ticket de 80 mm). Solo el dueño del pago puede descargarlo. */
    @GetMapping("/comprobante/{id}/pdf")
    public ResponseEntity<byte[]> comprobantePdf(@PathVariable Integer id, Principal p) {
        Pago pago = suscripciones.pagoPropio(actual.de(p), id);
        ComprobantePdfService.Archivo pdf = comprobantesPdf.generar(pago.getId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + pdf.nombre() + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf.contenido());
    }

    @PostMapping("/cancelar")
    public String cancelar(Principal p, RedirectAttributes flash) {
        flash.addFlashAttribute("exito", suscripciones.cancelar(actual.de(p)));
        return "redirect:/suscripcion";
    }

    @PostMapping("/reanudar")
    public String reanudar(Principal p, RedirectAttributes flash) {
        flash.addFlashAttribute("exito", suscripciones.reanudar(actual.de(p)));
        return "redirect:/suscripcion";
    }
}
