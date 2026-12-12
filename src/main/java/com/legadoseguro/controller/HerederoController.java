package com.legadoseguro.controller;

import com.legadoseguro.dao.ActivoDigitalRepository;
import com.legadoseguro.dto.BeneficiarioForm;
import com.legadoseguro.model.Beneficiario;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.BeneficiarioService;
import com.legadoseguro.service.DocumentoService;
import com.legadoseguro.service.PlanService;
import com.legadoseguro.service.ReglaNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** M3 — Mis herederos y su checklist de documentos. */
@Controller
@RequestMapping("/herederos")
public class HerederoController {

    private final BeneficiarioService herederos;
    private final DocumentoService documentos;
    private final ActivoDigitalRepository activos;
    private final PlanService planes;
    private final Actual actual;
    private final Demo demo;

    public HerederoController(BeneficiarioService herederos, DocumentoService documentos, ActivoDigitalRepository activos,
            PlanService planes, Actual actual, Demo demo) {
        this.herederos = herederos;
        this.documentos = documentos;
        this.activos = activos;
        this.planes = planes;
        this.actual = actual;
        this.demo = demo;
    }

    @GetMapping
    public String lista(Principal p, Model model) {
        Usuario u = actual.de(p);
        model.addAttribute("herederos", herederos.listar(u));
        model.addAttribute("limite", planes.limiteDeHerederos(u.getId()));
        model.addAttribute("plan", planes.planActual(u.getId()).getNombre());
        return "herederos/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(@RequestParam(required = false) String correo, Principal p, Model model, RedirectAttributes flash) {
        Usuario u = actual.de(p);
        // Si ya usó todos los herederos de su plan, en vez del formulario se le ofrece mejorar el plan (igual que en JS)
        if (planes.limiteAlcanzado(u.getId())) {
            flash.addFlashAttribute("avisoPlan", true);
            return "redirect:/herederos";
        }
        BeneficiarioForm f = new BeneficiarioForm();
        f.setCorreo(correo);
        return formulario(u, f, null, model);
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Integer id, Principal p, Model model) {
        Usuario u = actual.de(p);
        return formulario(u, herederos.formulario(u, id), id, model);
    }

    /**
     * Envía el código al heredero sin recargar la página (botón del formulario, con fetch): así no se pierde
     * lo que el propietario ya escribió. Responde {"mensaje": ...} o, si algo falla, 400 con {"error": ...}.
     */
    @PostMapping(value = "/codigo", headers = "X-Requested-With=fetch")
    @ResponseBody
    public org.springframework.http.ResponseEntity<Map<String, String>> codigoSinRecargar(@RequestParam String correo,
            @RequestParam(required = false) Integer id, Principal p) {
        try {
            herederos.enviarCodigo(actual.de(p), correo, id);
        } catch (ReglaNegocioException ex) {
            return org.springframework.http.ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
        return org.springframework.http.ResponseEntity.ok(Map.of("mensaje",
                "Enviamos el código a " + correo.trim().toLowerCase() + ". Pídele al heredero que te lo dicte."));
    }

    /** Paso opcional: enviar al heredero el código que confirmará su correo (sin JavaScript: recarga la página). */
    @PostMapping("/codigo")
    public String codigo(@RequestParam String correo, @RequestParam(required = false) Integer id, Principal p,
            RedirectAttributes flash) {
        demo.codigo(flash, herederos.enviarCodigo(actual.de(p), correo, id), correo);
        flash.addFlashAttribute("exito", "Enviamos el código al correo del heredero. Pídele que te lo dicte.");
        if (id != null) {
            return "redirect:/herederos/" + id + "/editar";
        }
        flash.addAttribute("correo", correo.trim().toLowerCase());
        return "redirect:/herederos/nuevo";
    }

    @PostMapping({"", "/{id}"})
    public String guardar(@PathVariable(required = false) Integer id, @Valid @ModelAttribute("form") BeneficiarioForm form,
            BindingResult errores, Principal p, Model model, RedirectAttributes flash) {
        Usuario u = actual.de(p);
        if (id != null) {
            form.setDni(herederos.propio(u, id).getDni()); // el DNI no se edita
        }
        if (errores.hasErrors() && !(id != null && errores.getErrorCount() == errores.getFieldErrorCount("dni"))) {
            return formulario(u, form, id, model);
        }
        try {
            if (id == null) {
                herederos.crear(u, form);
                flash.addFlashAttribute("exito", "Heredero designado");
            } else {
                herederos.editar(u, id, form);
                flash.addFlashAttribute("exito", "Heredero actualizado");
            }
        } catch (ReglaNegocioException ex) {
            if (id == null && ex.getMessage().contains("DNI")) {
                errores.rejectValue("dni", "duplicado", ex.getMessage()); // el mensaje se ve junto al campo DNI
            } else {
                errores.reject("regla", ex.getMessage());
            }
            return formulario(u, form, id, model);
        }
        return "redirect:/herederos";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        herederos.eliminar(actual.de(p), id);
        flash.addFlashAttribute("exito", "Heredero eliminado");
        return "redirect:/herederos";
    }

    @GetMapping("/{id}/documentos")
    public String documentos(@PathVariable Integer id, Principal p, Model model) {
        Beneficiario b = herederos.propio(actual.de(p), id);
        model.addAttribute("heredero", b);
        model.addAttribute("items", documentos.checklist(b));
        return "herederos/documentos";
    }

    @PostMapping("/{id}/documentos")
    public String guardarDocumentos(@PathVariable Integer id, Principal p, HttpServletRequest request, RedirectAttributes flash) {
        Beneficiario b = herederos.propio(actual.de(p), id);
        Map<Integer, String> ubicaciones = new HashMap<>();
        request.getParameterMap().forEach((k, v) -> {
            if (k.startsWith("ubicacion_")) {
                ubicaciones.put(Integer.valueOf(k.substring(10)), v[0]);
            }
        });
        documentos.guardarUbicaciones(b, ubicaciones);
        flash.addFlashAttribute("exito", "Documentos actualizados");
        return "redirect:/herederos/" + id + "/documentos";
    }

    private String formulario(Usuario u, BeneficiarioForm form, Integer id, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("idHeredero", id);
        model.addAttribute("parentescos", BeneficiarioForm.PARENTESCOS);
        model.addAttribute("activos", activos.findByUsuarioIdAndEstadoOrderByIdAsc(u.getId(), "ACTIVO"));
        // Cupos del plan (el mismo dato que aplica el backend al guardar)
        model.addAttribute("limite", planes.limiteDeHerederos(u.getId()));
        model.addAttribute("usados", herederos.listar(u).size());
        model.addAttribute("plan", planes.planActual(u.getId()).getNombre());
        if (id != null) {
            // Para avisar en pantalla si se cambia el correo de un heredero ya verificado
            Beneficiario b = herederos.propio(u, id);
            model.addAttribute("correoOriginal", b.getCorreo());
            model.addAttribute("verificado", b.isCorreoVerificado());
        }
        return "herederos/form";
    }
}
