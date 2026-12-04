package com.legadoseguro.controller.api;

import com.legadoseguro.dao.AuditoriaRepository;
import com.legadoseguro.dto.UsuarioResponse;
import com.legadoseguro.service.DashboardService;
import com.legadoseguro.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

/** API del rol ADMINISTRADOR (requiere un JWT con ese rol). */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Administración", description = "Usuarios, estado de cuentas, auditoría y cifras (rol ADMINISTRADOR)")
public class UsuarioController {

    public record FilaAuditoria(LocalDateTime fecha, String usuario, String accion, String entidad, String descripcion, String ip) {
    }

    private final UsuarioService usuarioService;
    private final DashboardService dashboard;
    private final AuditoriaRepository auditoria;

    public UsuarioController(UsuarioService usuarioService, DashboardService dashboard, AuditoriaRepository auditoria) {
        this.usuarioService = usuarioService;
        this.dashboard = dashboard;
        this.auditoria = auditoria;
    }

    @GetMapping("/usuarios")
    @Operation(summary = "Lista los usuarios registrados")
    public List<UsuarioResponse> listar() {
        return usuarioService.listar();
    }

    @PatchMapping("/usuarios/{id}/estado")
    @Operation(summary = "Activa o desactiva una cuenta (no la propia)")
    public UsuarioResponse cambiarEstado(@PathVariable Integer id, Principal principal) {
        return usuarioService.cambiarEstado(id, principal.getName());
    }

    @GetMapping("/resumen")
    @Operation(summary = "Cifras de la plataforma")
    public DashboardService.ResumenAdmin resumen() {
        return dashboard.admin();
    }

    @GetMapping("/auditoria")
    @Operation(summary = "Últimas 100 acciones auditadas")
    public List<FilaAuditoria> auditoria() {
        return auditoria.buscar("", "", LocalDateTime.of(2000, 1, 1, 0, 0), LocalDateTime.now().plusDays(1), PageRequest.of(0, 100))
                .stream().map(a -> new FilaAuditoria(a.getFecha(), a.getUsuario() != null ? a.getUsuario().getCorreo() : "Sistema",
                        a.getAccion(), a.getEntidad(), a.getDescripcion(), a.getIpOrigen())).toList();
    }
}
