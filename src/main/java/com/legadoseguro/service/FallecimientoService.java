package com.legadoseguro.service;

import com.legadoseguro.dao.ProcesoLiberacionRepository;
import com.legadoseguro.dao.ReglaLiberacionRepository;
import com.legadoseguro.dao.ReporteFallecimientoRepository;
import com.legadoseguro.model.Beneficiario;
import com.legadoseguro.model.ReglaLiberacion;
import com.legadoseguro.model.ReporteFallecimiento;
import com.legadoseguro.model.Usuario;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Segundo disparador del proceso: un heredero reporta el fallecimiento y el administrador lo revisa. */
@Service
@Transactional
public class FallecimientoService {

    private final ReporteFallecimientoRepository reportes;
    private final ProcesoLiberacionRepository procesos;
    private final ReglaLiberacionRepository reglas;
    private final LiberacionService liberacion;
    private final NotificacionService notificar;
    private final CorreoService correo;
    private final AuditoriaService auditoria;

    public FallecimientoService(ReporteFallecimientoRepository reportes, ProcesoLiberacionRepository procesos,
            ReglaLiberacionRepository reglas, LiberacionService liberacion, NotificacionService notificar,
            CorreoService correo, AuditoriaService auditoria) {
        this.reportes = reportes;
        this.procesos = procesos;
        this.reglas = reglas;
        this.liberacion = liberacion;
        this.notificar = notificar;
        this.correo = correo;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public Optional<ReporteFallecimiento> ultimo(Beneficiario b) {
        return reportes.findFirstByReportanteIdOrderByIdDesc(b.getId());
    }

    @Transactional(readOnly = true)
    public boolean puedeReportar(Beneficiario b) {
        boolean procesoEnCurso = procesos.findFirstByPropietarioIdAndFechaFinIsNullOrderByIdDesc(b.getPropietario().getId())
                .filter(p -> !LiberacionService.CANCELADO.equals(p.getEstado())).isPresent();
        boolean pendiente = ultimo(b).filter(r -> "PENDIENTE".equals(r.getEstado())).isPresent();
        return !procesoEnCurso && !pendiente;
    }

    public void reportar(Beneficiario b, LocalDate fechaFallecimiento, String documento, boolean declaracion) {
        if (fechaFallecimiento == null || fechaFallecimiento.isAfter(LocalDate.now()) || fechaFallecimiento.getYear() < 1900) {
            throw new ReglaNegocioException("Indica una fecha de fallecimiento válida (no futura)");
        }
        if (documento == null || !documento.trim().matches("^[A-Za-z0-9-]{4,30}$")) {
            throw new ReglaNegocioException("Escribe el número del acta o certificado de defunción (4 a 30 letras, números o guiones)");
        }
        if (!declaracion) {
            throw new ReglaNegocioException("Debes declarar que la información es verdadera");
        }
        if (!b.isCorreoVerificado()) {
            throw new ReglaNegocioException("Primero valida tu identidad");
        }
        if (!puedeReportar(b)) {
            throw new ReglaNegocioException("Ya hay un reporte en revisión o un proceso de liberación en curso");
        }
        ReporteFallecimiento r = new ReporteFallecimiento();
        r.setReportante(b);
        r.setFechaFallecimiento(fechaFallecimiento);
        r.setDocumentacionAdjunta(documento.trim());
        reportes.save(r);
        auditoria.registrarSistema("REPORTAR_FALLECIMIENTO", "reporte_fallecimiento", r.getId(),
                "El heredero " + b.getCorreo() + " reportó el fallecimiento de " + b.getPropietario().getNombreCompleto());
        Usuario titular = b.getPropietario();
        notificar.aUsuario(titular, null, "LegadoSeguro: se reportó tu fallecimiento",
                "Hola " + titular.getNombres() + ", uno de tus herederos reportó tu fallecimiento y el reporte está en revisión."
                        + " Si estás bien, inicia sesión: el administrador verá tu ingreso posterior al reporte y lo rechazará."
                        + " Si se llegara a abrir un proceso de liberación, también podrás cancelarlo desde tu cuenta.");
    }

    public void aprobar(Usuario admin, Integer idReporte) {
        ReporteFallecimiento r = pendiente(idReporte);
        Usuario titular = r.getReportante().getPropietario();
        ReglaLiberacion regla = reglas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(titular.getId(), "ACTIVA")
                .orElseThrow(() -> new ReglaNegocioException("El titular no tiene una regla de liberación activa: no se puede abrir el proceso"));
        if (procesos.existsByPropietarioIdAndFechaFinIsNull(titular.getId())) {
            throw new ReglaNegocioException("El titular ya tiene un proceso de liberación en curso");
        }
        r.setEstado("APROBADO");
        r.setRevisor(admin);
        r.setFechaRevision(LocalDateTime.now());
        auditoria.registrar(admin, "APROBAR_REPORTE", "reporte_fallecimiento", r.getId(),
                "Reporte de fallecimiento de " + titular.getNombreCompleto() + " aprobado");
        liberacion.crearProceso(titular, regla, "Fallecimiento reportado por un heredero y revisado por el administrador",
                "Se abrió el proceso por un reporte de fallecimiento aprobado", r);
    }

    public void rechazar(Usuario admin, Integer idReporte, String observacion) {
        String obs = observacion == null ? "" : observacion.trim();
        if (obs.length() < 10 || obs.length() > 300) {
            throw new ReglaNegocioException("Explica el motivo del rechazo (entre 10 y 300 caracteres)");
        }
        ReporteFallecimiento r = pendiente(idReporte);
        r.setEstado("RECHAZADO");
        r.setRevisor(admin);
        r.setFechaRevision(LocalDateTime.now());
        r.setObservacion(obs);
        auditoria.registrar(admin, "RECHAZAR_REPORTE", "reporte_fallecimiento", r.getId(),
                "Reporte de fallecimiento de " + r.getReportante().getPropietario().getNombreCompleto() + " rechazado");
        notificar.aHeredero(r.getReportante(), null, "LegadoSeguro: revisamos tu reporte", "Hola "
                + r.getReportante().getNombres() + ", revisamos tu reporte de fallecimiento y no pudimos aprobarlo por este motivo: "
                + obs + ". Puedes enviar un nuevo reporte desde tu espacio de heredero.");
    }

    private ReporteFallecimiento pendiente(Integer id) {
        return reportes.findById(id).filter(r -> "PENDIENTE".equals(r.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("El reporte no existe o ya fue revisado"));
    }
}
