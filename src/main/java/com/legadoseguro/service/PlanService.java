package com.legadoseguro.service;

import com.legadoseguro.dao.BeneficiarioRepository;
import com.legadoseguro.dao.PlanRepository;
import com.legadoseguro.dao.SuscripcionRepository;
import com.legadoseguro.model.Plan;
import com.legadoseguro.model.Suscripcion;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Plan vigente de cada usuario y su límite de herederos (M9). */
@Service
@Transactional(readOnly = true)
public class PlanService {

    public static final int DIAS_GRACIA = 7;

    private final SuscripcionRepository suscripciones;
    private final PlanRepository planes;
    private final BeneficiarioRepository beneficiarios;

    public PlanService(SuscripcionRepository suscripciones, PlanRepository planes, BeneficiarioRepository beneficiarios) {
        this.suscripciones = suscripciones;
        this.planes = planes;
        this.beneficiarios = beneficiarios;
    }

    /** Vigente = ACTIVA y (sin fin, o cancelada con fin futuro, o no cancelada con fin + 7 días de gracia futuro). */
    public static boolean vigente(Suscripcion s, LocalDateTime ahora) {
        if (!"ACTIVA".equals(s.getEstado())) {
            return false;
        }
        if (s.getFechaFin() == null) {
            return true;
        }
        return s.isRenovacionCancelada()
                ? s.getFechaFin().isAfter(ahora)
                : s.getFechaFin().plusDays(DIAS_GRACIA).isAfter(ahora);
    }

    public Optional<Suscripcion> suscripcionVigente(Integer idUsuario) {
        LocalDateTime ahora = LocalDateTime.now();
        return suscripciones.findByUsuarioIdOrderByFechaInicioDesc(idUsuario).stream()
                .filter(s -> vigente(s, ahora)).findFirst();
    }

    public Plan planGratuito() {
        return planes.findFirstByTipoAndEstado("FREE", "ACTIVO")
                .orElseThrow(() -> new IllegalStateException("No existe el plan gratuito"));
    }

    public Plan planActual(Integer idUsuario) {
        return suscripcionVigente(idUsuario).map(Suscripcion::getPlan).orElseGet(this::planGratuito);
    }

    /** null = ilimitado. */
    public Integer limiteDeHerederos(Integer idUsuario) {
        return planActual(idUsuario).getLimiteHerederos();
    }

    /** true si el plan tiene límite y ya se designaron todos los herederos que permite. */
    public boolean limiteAlcanzado(Integer idUsuario) {
        Integer limite = limiteDeHerederos(idUsuario);
        return limite != null && beneficiarios.countByPropietarioIdAndEstado(idUsuario, "ACTIVO") >= limite;
    }

    public void verificarLimiteHerederos(Integer idUsuario) {
        Integer limite = limiteDeHerederos(idUsuario);
        if (limiteAlcanzado(idUsuario)) {
            throw new ReglaNegocioException("Tu plan permite hasta " + limite + (limite == 1 ? " heredero" : " herederos")
                    + ". Mejora tu plan en Suscripción para designar más.");
        }
    }
}
