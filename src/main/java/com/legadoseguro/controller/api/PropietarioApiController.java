package com.legadoseguro.controller.api;

import com.legadoseguro.dto.ActivoForm;
import com.legadoseguro.model.ProcesoLiberacion;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** API del rol PROPIETARIO (requiere un JWT con ese rol). */
@RestController
@RequestMapping("/api/propietario")
@Tag(name = "Propietario", description = "Activos, herederos, regla, procesos y dashboard (rol PROPIETARIO)")
public class PropietarioApiController {

    public record Heredero(Integer id, String nombres, String apellidos, String dni, String correo, String parentesco,
            boolean verificado, List<String> activos) {
    }

    public record Proceso(Integer id, String estado, String motivo, LocalDateTime inicio, LocalDateTime fin) {
    }

    private final UsuarioService usuarios;
    private final ActivoService activos;
    private final BeneficiarioService herederos;
    private final ReglaService reglas;
    private final DashboardService dashboard;
    private final com.legadoseguro.dao.ProcesoLiberacionRepository procesos;

    public PropietarioApiController(UsuarioService usuarios, ActivoService activos, BeneficiarioService herederos,
            ReglaService reglas, DashboardService dashboard, com.legadoseguro.dao.ProcesoLiberacionRepository procesos) {
        this.usuarios = usuarios;
        this.activos = activos;
        this.herederos = herederos;
        this.reglas = reglas;
        this.dashboard = dashboard;
        this.procesos = procesos;
    }

    private Usuario yo(Principal p) {
        return usuarios.buscarPorCorreo(p.getName());
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Resumen del legado: cifras y salud")
    public DashboardService.Resumen resumen(Principal p) {
        return dashboard.propietario(yo(p));
    }

    @GetMapping("/activos")
    @Operation(summary = "Mis activos (descripción y monto descifrados)")
    public List<ActivoService.ActivoVista> listarActivos(Principal p) {
        return activos.listar(yo(p));
    }

    @PostMapping("/activos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra un activo (descripción y monto se guardan cifrados)")
    public Map<String, Integer> crearActivo(@Valid @RequestBody ActivoForm form, Principal p) {
        return Map.of("id", activos.crear(yo(p), form));
    }

    @DeleteMapping("/activos/{id}")
    @Operation(summary = "Elimina (baja lógica) un activo")
    public Map<String, String> eliminarActivo(@PathVariable Integer id, Principal p) {
        activos.eliminar(yo(p), id);
        return Map.of("mensaje", "Activo eliminado");
    }

    @GetMapping("/herederos")
    @Operation(summary = "Mis herederos")
    public List<Heredero> listarHerederos(Principal p) {
        return herederos.listar(yo(p)).stream().map(v -> new Heredero(v.heredero().getId(), v.heredero().getNombres(),
                v.heredero().getApellidos(), v.heredero().getDni(), v.heredero().getCorreo(), v.heredero().getParentesco(),
                v.heredero().isCorreoVerificado(), v.activos())).toList();
    }

    @GetMapping("/regla")
    @Operation(summary = "Mi regla de liberación")
    public Map<String, Object> regla(Principal p) {
        Usuario u = yo(p);
        var f = reglas.formulario(u);
        return Map.of("activa", reglas.reglaActiva(u).isPresent(), "diasInactividad", f.getDiasInactividad(),
                "diasGracia", f.getDiasGracia(), "minConfirmaciones", f.getMinConfirmaciones(),
                "diasPeriodoEspera", f.getDiasPeriodoEspera(), "requiereValidador", f.isRequiereValidador());
    }

    @GetMapping("/procesos")
    @Operation(summary = "Mis procesos de liberación")
    public List<Proceso> procesos(Principal p) {
        return procesos.findByPropietarioIdOrderByIdDesc(yo(p).getId()).stream()
                .map((ProcesoLiberacion x) -> new Proceso(x.getId(), x.getEstado(), x.getMotivo(), x.getFechaInicio(), x.getFechaFin()))
                .toList();
    }
}
