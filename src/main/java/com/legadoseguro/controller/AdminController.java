package com.legadoseguro.controller;

import com.legadoseguro.dao.*;
import com.legadoseguro.model.Auditoria;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** M10 — Administración (solo el rol ADMINISTRADOR llega aquí; ver SecurityConfig). */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final DashboardService dashboard;
    private final UsuarioService usuarios;
    private final AdminService admin;
    private final FallecimientoService fallecimientos;
    private final LiberacionService liberacion;
    private final ReclamoService reclamos;
    private final SuscripcionService suscripciones;
    private final ReporteService reportes;
    private final AuditoriaRepository auditoria;
    private final PlanRepository planes;
    private final RequisitoDocumentalRepository requisitos;
    private final TipoActivoRepository tipos;
    private final ReporteFallecimientoRepository reportesFallecimiento;
    private final ObjecionRepository objeciones;
    private final PagoRepository pagos;
    private final ActivoDigitalRepository activos;
    private final ComprobantePdfService comprobantesPdf;
    private final Actual actual;

    public AdminController(DashboardService dashboard, UsuarioService usuarios, AdminService admin,
            FallecimientoService fallecimientos, LiberacionService liberacion, ReclamoService reclamos,
            SuscripcionService suscripciones, ReporteService reportes, AuditoriaRepository auditoria, PlanRepository planes,
            RequisitoDocumentalRepository requisitos, TipoActivoRepository tipos,
            ReporteFallecimientoRepository reportesFallecimiento, ObjecionRepository objeciones, PagoRepository pagos,
            ActivoDigitalRepository activos, ComprobantePdfService comprobantesPdf, Actual actual) {
        this.comprobantesPdf = comprobantesPdf;
        this.dashboard = dashboard;
        this.usuarios = usuarios;
        this.admin = admin;
        this.fallecimientos = fallecimientos;
        this.liberacion = liberacion;
        this.reclamos = reclamos;
        this.suscripciones = suscripciones;
        this.reportes = reportes;
        this.auditoria = auditoria;
        this.planes = planes;
        this.requisitos = requisitos;
        this.tipos = tipos;
        this.reportesFallecimiento = reportesFallecimiento;
        this.objeciones = objeciones;
        this.pagos = pagos;
        this.activos = activos;
        this.actual = actual;
    }

    @GetMapping
    public String inicio(Model model) {
        model.addAttribute("r", dashboard.admin());
        model.addAttribute("recientes", auditoria.buscar("", "", LocalDateTime.of(2000, 1, 1, 0, 0),
                LocalDateTime.now().plusDays(1), PageRequest.of(0, 8)));
        return "admin/inicio";
    }

    // ---------- Usuarios ----------

    @GetMapping("/usuarios")
    public String usuarios(Model model) {
        List<Usuario> lista = usuarios.todos();
        Map<Integer, LocalDateTime> accesos = new HashMap<>();
        Map<Integer, Long> nActivos = new HashMap<>();
        for (Usuario u : lista) {
            accesos.put(u.getId(), admin.ultimoAcceso(u.getId()));
            nActivos.put(u.getId(), activos.countByUsuarioIdAndEstado(u.getId(), "ACTIVO"));
        }
        model.addAttribute("usuarios", lista);
        model.addAttribute("accesos", accesos);
        model.addAttribute("nActivos", nActivos);
        return "admin/usuarios";
    }

    @PostMapping("/usuarios/{id}/estado")
    public String cambiarEstado(@PathVariable Integer id, Principal principal, RedirectAttributes flash) {
        var u = usuarios.cambiarEstado(id, principal.getName());
        String estado = "ACTIVO".equals(u.estado()) ? "activada" : "desactivada";
        flash.addFlashAttribute("exito", "La cuenta de " + u.nombres() + " " + u.apellidos() + " quedó " + estado + ".");
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/usuarios/{id}/simular-inactividad")
    public String simular(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        admin.simularInactividad(actual.de(p), id);
        flash.addFlashAttribute("exito", "Alerta de inactividad enviada (prueba). Revísala en Monitoreo.");
        return "redirect:/admin/monitoreo";
    }

    @PostMapping("/usuarios/{id}/adelantar-membresia")
    public String adelantarMembresia(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        flash.addFlashAttribute("exito", suscripciones.adelantarMembresia(actual.de(p), id));
        return "redirect:/admin/usuarios";
    }

    // ---------- Auditoría ----------

    @GetMapping("/auditoria")
    public String auditoria(@RequestParam(defaultValue = "") String accion, @RequestParam(defaultValue = "") String texto,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta, Model model) {
        model.addAttribute("filas", buscar(accion, texto, desde, hasta));
        model.addAttribute("acciones", auditoria.acciones());
        model.addAttribute("accion", accion);
        model.addAttribute("texto", texto);
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        return "admin/auditoria";
    }

    @GetMapping("/auditoria/excel")
    public ResponseEntity<byte[]> auditoriaExcel(@RequestParam(defaultValue = "") String accion,
            @RequestParam(defaultValue = "") String texto,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"LegadoSeguro_auditoria.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(reportes.excelAuditoria(buscar(accion, texto, desde, hasta)));
    }

    private List<Auditoria> buscar(String accion, String texto, LocalDate desde, LocalDate hasta) {
        String t = texto.isBlank() ? "" : "%" + texto.trim().toLowerCase() + "%";
        LocalDateTime d = desde == null ? LocalDateTime.of(2000, 1, 1, 0, 0) : desde.atStartOfDay();
        LocalDateTime h = hasta == null ? LocalDateTime.now().plusDays(1) : hasta.plusDays(1).atStartOfDay();
        return auditoria.buscar(accion, t, d, h, PageRequest.of(0, 300));
    }

    // ---------- Planes y pagos ----------

    @GetMapping("/planes")
    public String planes(Model model) {
        model.addAttribute("planes", planes.findAllByOrderByPrecioAsc());
        model.addAttribute("pagos", pagos.findAllByOrderByFechaPagoDesc().stream()
                .filter(p -> !"PENDIENTE".equals(p.getEstado()) && !"PROCESANDO".equals(p.getEstado())).limit(200).toList());
        model.addAttribute("total", pagos.totalCobrado());
        return "admin/planes";
    }

    /** Comprobante en PDF de cualquier pago aprobado (como GET /api/admin/pagos/:numeroPedido/comprobante en JS). */
    @GetMapping("/pagos/{id}/comprobante")
    public ResponseEntity<byte[]> comprobantePago(@PathVariable Integer id) {
        ComprobantePdfService.Archivo pdf = comprobantesPdf.generar(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + pdf.nombre() + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf.contenido());
    }

    @PostMapping("/planes")
    public String guardarPlan(@RequestParam(required = false) Integer id, @RequestParam String nombre,
            @RequestParam(required = false) String descripcion, @RequestParam BigDecimal precio,
            @RequestParam(required = false) Integer limite, Principal p, RedirectAttributes flash) {
        admin.guardarPlan(actual.de(p), id, nombre, descripcion, precio, limite);
        flash.addFlashAttribute("exito", "Plan guardado");
        return "redirect:/admin/planes";
    }

    @PostMapping("/planes/{id}/estado")
    public String estadoPlan(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        admin.cambiarEstadoPlan(actual.de(p), id);
        flash.addFlashAttribute("exito", "Estado del plan actualizado");
        return "redirect:/admin/planes";
    }

    // ---------- Catálogo de documentos ----------

    @GetMapping("/documentos")
    public String documentos(Model model) {
        model.addAttribute("requisitos", requisitos.catalogo());
        model.addAttribute("tipos", tipos.findAllByOrderByIdAsc());
        return "admin/documentos";
    }

    @PostMapping("/documentos")
    public String guardarDocumento(@RequestParam(required = false) Integer id, @RequestParam String nombre,
            @RequestParam(required = false) String descripcion, @RequestParam(defaultValue = "false") boolean obligatorio,
            @RequestParam(required = false) List<Integer> tipos, @RequestParam(required = false) String estado, Principal p,
            RedirectAttributes flash) {
        admin.guardarRequisito(actual.de(p), id, nombre, descripcion, obligatorio, tipos, estado);
        flash.addFlashAttribute("exito", "Documento guardado");
        return "redirect:/admin/documentos";
    }

    // ---------- Reportes de fallecimiento ----------

    @GetMapping("/fallecimientos")
    public String fallecimientos(Model model) {
        model.addAttribute("reportes", reportesFallecimiento.todosPrimeroPendientes());
        model.addAttribute("admin", admin);
        return "admin/fallecimientos";
    }

    @PostMapping("/fallecimientos/{id}/aprobar")
    public String aprobar(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        fallecimientos.aprobar(actual.de(p), id);
        flash.addFlashAttribute("exito", "Reporte aprobado: se abrió el proceso de liberación");
        return "redirect:/admin/fallecimientos";
    }

    @PostMapping("/fallecimientos/{id}/rechazar")
    public String rechazar(@PathVariable Integer id, @RequestParam String observacion, Principal p, RedirectAttributes flash) {
        fallecimientos.rechazar(actual.de(p), id, observacion);
        flash.addFlashAttribute("exito", "Reporte rechazado y heredero avisado");
        return "redirect:/admin/fallecimientos";
    }

    // ---------- Objeciones (disputas) ----------

    @GetMapping("/objeciones")
    public String objeciones(Model model) {
        model.addAttribute("objeciones", objeciones.todasPrimeroAbiertas());
        model.addAttribute("admin", admin);
        return "admin/objeciones";
    }

    @PostMapping("/objeciones/{id}/resolver")
    public String resolverObjecion(@PathVariable Integer id, @RequestParam String decision, @RequestParam String nota,
            Principal p, RedirectAttributes flash) {
        liberacion.resolverObjecionAdmin(actual.de(p), id, decision, nota);
        flash.addFlashAttribute("exito", "Objeción resuelta");
        return "redirect:/admin/objeciones";
    }

    // ---------- Reclamos ----------

    @GetMapping("/reclamos")
    public String reclamos(Model model) {
        model.addAttribute("reclamos", reclamos.listar());
        model.addAttribute("servicio", reclamos);
        return "admin/reclamos";
    }

    @PostMapping("/reclamos/{id}/en-proceso")
    public String enProceso(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        reclamos.enProceso(actual.de(p), id);
        flash.addFlashAttribute("exito", "Reclamo en proceso");
        return "redirect:/admin/reclamos";
    }

    @PostMapping("/reclamos/{id}/respuesta")
    public String responder(@PathVariable Integer id, @RequestParam String respuesta, Principal p, RedirectAttributes flash) {
        reclamos.responder(actual.de(p), id, respuesta);
        flash.addFlashAttribute("exito", "Respuesta guardada");
        return "redirect:/admin/reclamos";
    }

    // ---------- Monitoreo y herramientas de prueba ----------

    @GetMapping("/monitoreo")
    public String monitoreo(Model model) {
        model.addAttribute("alertas", admin.alertas());
        model.addAttribute("procesos", admin.procesos());
        model.addAttribute("usuarios", usuarios.todos());
        return "admin/monitoreo";
    }

    @PostMapping("/monitoreo/ejecutar")
    public String ejecutar(Principal p, RedirectAttributes flash) {
        flash.addFlashAttribute("exito", "Monitoreo ejecutado: " + admin.ejecutarMonitoreo(actual.de(p)));
        return "redirect:/admin/monitoreo";
    }

    @PostMapping("/alertas/{id}/adelantar")
    public String adelantarAlerta(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        admin.adelantarAlerta(actual.de(p), id);
        flash.addFlashAttribute("exito", "Plazo de gracia vencido (prueba). Ejecuta el monitoreo para abrir el proceso.");
        return "redirect:/admin/monitoreo";
    }

    @PostMapping("/procesos/{id}/adelantar-espera")
    public String adelantarEspera(@PathVariable Integer id, Principal p, RedirectAttributes flash) {
        admin.adelantarEspera(actual.de(p), id);
        flash.addFlashAttribute("exito", "Espera final terminada (prueba). Ejecuta el monitoreo para liberar.");
        return "redirect:/admin/monitoreo";
    }
}
