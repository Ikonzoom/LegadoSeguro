package com.legadoseguro.service;

import com.legadoseguro.dao.ActividadUsuarioRepository;
import com.legadoseguro.dao.BeneficiarioRepository;
import com.legadoseguro.dao.ReglaLiberacionRepository;
import com.legadoseguro.dao.ValidadorExternoRepository;
import com.legadoseguro.dto.ReglaForm;
import com.legadoseguro.model.ReglaLiberacion;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.model.ValidadorExterno;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M4 — Regla de liberación, sugerencia de días de inactividad y validador externo. */
@Service
@Transactional
public class ReglaService {

    public static final List<Integer> ESPERAS = List.of(7, 15, 30, 60);

    public record Sugerencia(int dias, Integer intervaloTipico, int intervalos, boolean suficiente) {
    }

    private final ReglaLiberacionRepository reglas;
    private final BeneficiarioRepository beneficiarios;
    private final ValidadorExternoRepository validadores;
    private final ActividadUsuarioRepository actividad;
    private final PlanService planes;
    private final AuditoriaService auditoria;

    public ReglaService(ReglaLiberacionRepository reglas, BeneficiarioRepository beneficiarios,
            ValidadorExternoRepository validadores, ActividadUsuarioRepository actividad, PlanService planes,
            AuditoriaService auditoria) {
        this.reglas = reglas;
        this.beneficiarios = beneficiarios;
        this.validadores = validadores;
        this.actividad = actividad;
        this.planes = planes;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public Optional<ReglaLiberacion> reglaActiva(Usuario u) {
        return reglas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(u.getId(), "ACTIVA");
    }

    @Transactional(readOnly = true)
    public ReglaForm formulario(Usuario u) {
        ReglaForm f = new ReglaForm();
        reglaActiva(u).ifPresentOrElse(r -> {
            f.setDiasInactividad(r.getDiasInactividad());
            f.setDiasGracia(r.getDiasGracia());
            f.setDiasPeriodoEspera(r.getDiasPeriodoEspera());
            f.setMinConfirmaciones(r.getMinConfirmaciones());
            f.setRequiereValidador(r.isRequiereValidador());
        }, () -> f.setDiasInactividad(sugerencia(u).dias()));
        return f;
    }

    /** Máximo de confirmaciones que se pueden pedir: los herederos activos (y no más que el límite del plan). */
    @Transactional(readOnly = true)
    public long maxConfirmaciones(Usuario u) {
        long total = beneficiarios.countByPropietarioIdAndEstado(u.getId(), "ACTIVO");
        Integer limite = planes.limiteDeHerederos(u.getId());
        return limite == null ? total : Math.min(total, limite);
    }

    public ReglaLiberacion guardar(Usuario u, ReglaForm f) {
        if (!ESPERAS.contains(f.getDiasPeriodoEspera())) {
            throw new ReglaNegocioException("El período de espera no es válido");
        }
        long total = beneficiarios.countByPropietarioIdAndEstado(u.getId(), "ACTIVO");
        if (total == 0) {
            throw new ReglaNegocioException("Primero designa al menos un beneficiario");
        }
        if (f.getMinConfirmaciones() > total) {
            throw new ReglaNegocioException("Solo tienes " + total + " beneficiario(s): no puedes pedir más confirmaciones");
        }
        Integer limite = planes.limiteDeHerederos(u.getId());
        if (limite != null && f.getMinConfirmaciones() > limite) {
            throw new ReglaNegocioException("Tu plan permite hasta " + limite + " herederos: no puedes pedir más confirmaciones");
        }
        if (f.isRequiereValidador() && validador(u).isEmpty()) {
            throw new ReglaNegocioException("Registra primero a tu validador externo");
        }
        ReglaLiberacion r = reglaActiva(u).orElseGet(() -> {
            ReglaLiberacion n = new ReglaLiberacion();
            n.setUsuario(u);
            return n;
        });
        r.setDiasInactividad(f.getDiasInactividad());
        r.setDiasGracia(f.getDiasGracia());
        r.setDiasPeriodoEspera(f.getDiasPeriodoEspera());
        r.setMinConfirmaciones(f.getMinConfirmaciones());
        r.setRequiereValidador(f.isRequiereValidador());
        reglas.save(r);
        auditoria.registrar(u, "GUARDAR_REGLA", "regla_liberacion", r.getId(), "Regla: " + r.getDiasInactividad()
                + " días de inactividad, " + r.getDiasGracia() + " de gracia, " + r.getMinConfirmaciones()
                + " confirmación(es), espera de " + r.getDiasPeriodoEspera() + " días"
                + (r.isRequiereValidador() ? ", con validador externo" : ""));
        return r;
    }

    /** Percentil 90 de los intervalos entre ingresos de los últimos 12 meses × 3, redondeado a un plazo habitual. */
    @Transactional(readOnly = true)
    public Sugerencia sugerencia(Usuario u) {
        TreeSet<LocalDate> dias = new TreeSet<>();
        actividad.findByUsuarioIdAndTipoEventoAndFechaAfterOrderByFechaAsc(u.getId(), "INICIO_SESION",
                LocalDateTime.now().minusMonths(12)).forEach(a -> dias.add(a.getFecha().toLocalDate()));
        List<Long> intervalos = new ArrayList<>();
        LocalDate anterior = null;
        for (LocalDate d : dias) {
            if (anterior != null) {
                intervalos.add(ChronoUnit.DAYS.between(anterior, d));
            }
            anterior = d;
        }
        if (intervalos.size() < 5) {
            return new Sugerencia(90, null, intervalos.size(), false);
        }
        Collections.sort(intervalos);
        long p90 = intervalos.get((int) Math.ceil(0.9 * intervalos.size()) - 1);
        long valor = p90 * 3;
        int dias90 = (int) valor;
        for (int plazo : new int[] {15, 30, 90, 180, 365}) {
            if (valor <= plazo) {
                dias90 = plazo;
                break;
            }
        }
        return new Sugerencia(Math.max(7, Math.min(3650, dias90)), (int) p90, intervalos.size(), true);
    }

    // ---------- Validador externo ----------

    @Transactional(readOnly = true)
    public Optional<ValidadorExterno> validador(Usuario u) {
        return validadores.findFirstByPropietarioIdAndEstadoOrderByIdDesc(u.getId(), "ACTIVO");
    }

    public void guardarValidador(Usuario u, String nombres, String correo, String telefono) {
        String n = StringUtils.normalizeSpace(nombres);
        String c = StringUtils.trimToEmpty(correo).toLowerCase();
        String t = StringUtils.trimToNull(telefono);
        if (n == null || n.length() < 3 || n.length() > 100) {
            throw new ReglaNegocioException("Escribe el nombre del validador (entre 3 y 100 caracteres)");
        }
        if (!c.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") || c.length() > 150) {
            throw new ReglaNegocioException("Escribe un correo válido para el validador");
        }
        if (c.equalsIgnoreCase(u.getCorreo())) {
            throw new ReglaNegocioException("El validador debe ser otra persona: usa un correo distinto al tuyo");
        }
        if (t != null && !t.matches("\\d{9}")) {
            throw new ReglaNegocioException("El teléfono debe tener 9 dígitos");
        }
        Optional<ValidadorExterno> actual = validador(u);
        ValidadorExterno v;
        if (actual.isPresent() && actual.get().getCorreo().equalsIgnoreCase(c)) {
            v = actual.get();
        } else {
            actual.ifPresent(a -> a.setEstado("INACTIVO"));
            v = new ValidadorExterno();
            v.setPropietario(u);
            v.setCorreo(c);
        }
        v.setNombres(n);
        v.setTelefono(t);
        validadores.save(v);
        auditoria.registrar(u, "GUARDAR_VALIDADOR", "validador_externo", v.getId(), "Validador externo: " + n);
    }
}
