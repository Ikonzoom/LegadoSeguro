package com.legadoseguro.controller;

import com.legadoseguro.dao.NotificacionRepository;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.ReporteService;
import java.security.Principal;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** M8 — Reportes, historial, exportación a Excel y bandeja de notificaciones. */
@Controller
public class ReporteController {

    private final ReporteService reportes;
    private final NotificacionRepository notificaciones;
    private final Actual actual;

    public ReporteController(ReporteService reportes, NotificacionRepository notificaciones, Actual actual) {
        this.reportes = reportes;
        this.notificaciones = notificaciones;
        this.actual = actual;
    }

    @GetMapping("/reportes")
    public String reportes(Principal p, Model model) {
        model.addAttribute("r", reportes.reporte(actual.de(p)));
        return "reportes";
    }

    @GetMapping("/reportes/excel")
    public ResponseEntity<byte[]> excel(Principal p) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"LegadoSeguro_mi_legado.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(reportes.excelPropietario(actual.de(p)));
    }

    @GetMapping("/historial")
    public String historial(Principal p, Model model) {
        model.addAttribute("filas", reportes.historial(actual.de(p)));
        return "historial";
    }

    @GetMapping("/notificaciones")
    public String notificaciones(Principal p, Model model) {
        Usuario u = actual.de(p);
        model.addAttribute("notificaciones", notificaciones.findByUsuarioDestinatarioIdOrderByFechaEnvioDesc(u.getId(), PageRequest.of(0, 50)));
        return "notificaciones";
    }
}
