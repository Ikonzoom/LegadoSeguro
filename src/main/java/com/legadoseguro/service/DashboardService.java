package com.legadoseguro.service;

import com.legadoseguro.dao.*;
import com.legadoseguro.model.Usuario;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M8 — Cifras del dashboard del propietario y del administrador. */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    public record Paso(boolean hecho, String texto, String ruta) {
    }

    public record Resumen(long activos, long sinHeredero, long herederos, long pendientes, boolean reglaActiva,
            long procesosEnCurso, int salud, List<Paso> pasos, Integer limiteDias, Long diasDesdeIngresoAnterior,
            String plan) {
    }

    public record ResumenAdmin(long usuarios, long activos, long procesosAbiertos, long liberados, long reportesPendientes,
            long objecionesAbiertas, long reclamosPendientes, long suscripcionesPagas, java.math.BigDecimal totalCobrado) {
    }

    private final ActivoDigitalRepository activos;
    private final ActivoBeneficiarioRepository asignaciones;
    private final BeneficiarioRepository beneficiarios;
    private final ReglaLiberacionRepository reglas;
    private final ProcesoLiberacionRepository procesos;
    private final ActividadUsuarioRepository actividad;
    private final UsuarioRepository usuarios;
    private final ReporteFallecimientoRepository reportes;
    private final ObjecionRepository objeciones;
    private final ReclamoRepository reclamos;
    private final SuscripcionRepository suscripciones;
    private final PagoRepository pagos;
    private final PlanService planes;

    public DashboardService(ActivoDigitalRepository activos, ActivoBeneficiarioRepository asignaciones,
            BeneficiarioRepository beneficiarios, ReglaLiberacionRepository reglas, ProcesoLiberacionRepository procesos,
            ActividadUsuarioRepository actividad, UsuarioRepository usuarios, ReporteFallecimientoRepository reportes,
            ObjecionRepository objeciones, ReclamoRepository reclamos, SuscripcionRepository suscripciones,
            PagoRepository pagos, PlanService planes) {
        this.activos = activos;
        this.asignaciones = asignaciones;
        this.beneficiarios = beneficiarios;
        this.reglas = reglas;
        this.procesos = procesos;
        this.actividad = actividad;
        this.usuarios = usuarios;
        this.reportes = reportes;
        this.objeciones = objeciones;
        this.reclamos = reclamos;
        this.suscripciones = suscripciones;
        this.pagos = pagos;
        this.planes = planes;
    }

    public Resumen propietario(Usuario u) {
        var misActivos = activos.findByUsuarioIdAndEstadoOrderByIdAsc(u.getId(), "ACTIVO");
        long sinHeredero = misActivos.stream().filter(a -> asignaciones.herederosDelActivo(a.getId()).isEmpty()).count();
        var herederos = beneficiarios.findByPropietarioIdAndEstadoOrderByIdAsc(u.getId(), "ACTIVO");
        long pendientes = herederos.stream().filter(b -> !b.isCorreoVerificado()).count();
        var regla = reglas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(u.getId(), "ACTIVA");
        long enCurso = procesos.findByPropietarioIdOrderByIdDesc(u.getId()).stream().filter(p -> p.getFechaFin() == null).count();
        List<Paso> pasos = new ArrayList<>();
        pasos.add(new Paso(!misActivos.isEmpty(), "Registra tu primer activo digital", "/activos"));
        pasos.add(new Paso(!misActivos.isEmpty() && sinHeredero == 0, sinHeredero > 0
                ? "Asigna herederos a " + sinHeredero + " activo(s)" : "Todos tus activos tienen heredero", "/activos"));
        pasos.add(new Paso(!herederos.isEmpty(), "Designa a tus herederos", "/herederos"));
        pasos.add(new Paso(!herederos.isEmpty() && pendientes == 0, pendientes == 1 ? "1 heredero pendiente de validar"
                : pendientes > 1 ? pendientes + " herederos pendientes de validar" : "Tus herederos están validados", "/herederos"));
        pasos.add(new Paso(regla.isPresent(), "Activa tu regla de liberación", "/reglas"));
        int salud = (int) pasos.stream().filter(Paso::hecho).count() * 20;
        var ingresos = actividad.findTop10ByUsuarioIdOrderByFechaDesc(u.getId()).stream()
                .filter(a -> "INICIO_SESION".equals(a.getTipoEvento())).toList();
        Long diasAnterior = ingresos.size() >= 2
                ? ChronoUnit.DAYS.between(ingresos.get(1).getFecha(), LocalDateTime.now()) : null;
        return new Resumen(misActivos.size(), sinHeredero, herederos.size(), pendientes, regla.isPresent(), enCurso, salud,
                pasos, regla.map(r -> r.getDiasInactividad()).orElse(null), diasAnterior, planes.planActual(u.getId()).getNombre());
    }

    public ResumenAdmin admin() {
        return new ResumenAdmin(usuarios.count(), activos.countByEstado("ACTIVO"), procesos.countByFechaFinIsNull(),
                procesos.countByEstado(LiberacionService.LIBERADO), reportes.countByEstado("PENDIENTE"),
                objeciones.countByEstado("ABIERTA"), reclamos.count() - reclamos.countByEstado("RESUELTO"),
                suscripciones.pagasActivas(), pagos.totalCobrado());
    }

    public List<com.legadoseguro.model.Auditoria> actividadReciente(Usuario u, AuditoriaRepository auditoria) {
        return auditoria.findByUsuarioIdOrderByFechaDesc(u.getId(), PageRequest.of(0, 6));
    }
}
