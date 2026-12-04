package com.legadoseguro.service;

import com.legadoseguro.dao.ActividadUsuarioRepository;
import com.legadoseguro.dao.AlertaInactividadRepository;
import com.legadoseguro.dao.ProcesoLiberacionRepository;
import com.legadoseguro.dao.ReglaLiberacionRepository;
import com.legadoseguro.model.ActividadUsuario;
import com.legadoseguro.model.AlertaInactividad;
import com.legadoseguro.model.ProcesoLiberacion;
import com.legadoseguro.model.ReglaLiberacion;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.util.Cifrado;
import com.legadoseguro.util.Web;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * M4 — Monitoreo de inactividad (tarea programada, cada hora; también lo puede ejecutar el administrador).
 * 1) resuelve alertas si el usuario volvió, 2) abre procesos de alertas vencidas, 3) alerta a los inactivos,
 * 4) libera los procesos cuya espera terminó, 5) revisa las membresías.
 */
@Service
public class MonitoreoService {

    public record Resumen(int revisados, int alertas, int iniciados, int liberados, int membresias) {
        @Override
        public String toString() {
            return revisados + " usuario(s) revisados, " + alertas + " alerta(s), " + iniciados + " proceso(s) iniciados, "
                    + liberados + " liberado(s), " + membresias + " cambio(s) de membresía";
        }
    }

    private static final Logger log = LoggerFactory.getLogger(MonitoreoService.class);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ReglaLiberacionRepository reglas;
    private final AlertaInactividadRepository alertas;
    private final ActividadUsuarioRepository actividad;
    private final ProcesoLiberacionRepository procesos;
    private final LiberacionService liberacion;
    private final SuscripcionService suscripciones;
    private final NotificacionService notificar;
    private final AuditoriaService auditoria;
    private final Cifrado cifrado;
    private final String urlBase;
    private final org.springframework.transaction.support.TransactionTemplate transaccion;

    public MonitoreoService(ReglaLiberacionRepository reglas, AlertaInactividadRepository alertas,
            ActividadUsuarioRepository actividad, ProcesoLiberacionRepository procesos, LiberacionService liberacion,
            SuscripcionService suscripciones, NotificacionService notificar, AuditoriaService auditoria, Cifrado cifrado,
            @Value("${legadoseguro.url-base:http://localhost:8080}") String urlBase,
            org.springframework.transaction.support.TransactionTemplate transaccion) {
        this.transaccion = transaccion;
        this.reglas = reglas;
        this.alertas = alertas;
        this.actividad = actividad;
        this.procesos = procesos;
        this.liberacion = liberacion;
        this.suscripciones = suscripciones;
        this.notificar = notificar;
        this.auditoria = auditoria;
        this.cifrado = cifrado;
        this.urlBase = urlBase;
    }

    @Scheduled(initialDelayString = "${legadoseguro.monitoreo.retraso-inicial:PT1M}",
            fixedDelayString = "${legadoseguro.monitoreo.cada:PT1H}")
    public void programado() {
        // Se llama desde la misma clase: @Transactional no aplica, por eso se abre la transacción a mano
        Resumen r = transaccion.execute(estado -> ejecutar());
        log.info("Monitoreo programado: {}", r);
    }

    @Transactional
    public Resumen ejecutar() {
        LocalDateTime ahora = LocalDateTime.now();
        // 1. Alertas resueltas: el usuario volvió a entrar después de la alerta
        for (AlertaInactividad a : alertas.findByEstado("ENVIADA")) {
            if (actividad.existsByUsuarioIdAndFechaAfter(a.getUsuario().getId(), a.getFechaAlerta())) {
                a.setEstado("RESUELTA");
            }
        }
        int revisados = 0;
        int nuevasAlertas = 0;
        int iniciados = 0;
        for (ReglaLiberacion r : reglas.activasDeUsuariosActivos()) {
            revisados++;
            Usuario u = r.getUsuario();
            if (procesos.existsByPropietarioIdAndFechaFinIsNull(u.getId())) {
                continue;
            }
            var alerta = alertas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(u.getId(), "ENVIADA");
            if (alerta.isPresent()) {
                // 2. Alerta vencida sin respuesta: se abre el proceso
                if (!alerta.get().getFechaLimite().isAfter(ahora)) {
                    liberacion.crearProceso(u, r, "Inactividad superior a " + r.getDiasInactividad() + " días",
                            "El sistema detectó inactividad de más de " + r.getDiasInactividad() + " días", null);
                    alerta.get().setEstado("VENCIDA");
                    iniciados++;
                }
                continue;
            }
            // 3. ¿Está inactivo? Última actividad (o fecha de registro) anterior a los días de la regla
            LocalDateTime ultima = actividad.ultimaActividad(u.getId()).orElse(u.getFechaRegistro());
            if (ultima.isBefore(ahora.minusDays(r.getDiasInactividad()))) {
                enviarAlerta(u, r, ultima);
                nuevasAlertas++;
            }
        }
        // 4. Liberar los procesos cuya espera final terminó (sin objeciones abiertas)
        int liberados = 0;
        for (ProcesoLiberacion p : liberacion.listosParaLiberar()) {
            liberados += liberacion.liberar(p);
        }
        // 5. Membresías mensuales
        int membresias = suscripciones.revisarMembresias();
        return new Resumen(revisados, nuevasAlertas, iniciados, liberados, membresias);
    }

    /** Alerta "¿sigues ahí?" con un enlace de un solo uso; el plazo son los días de gracia de la regla. */
    @Transactional
    public AlertaInactividad enviarAlerta(Usuario u, ReglaLiberacion r, LocalDateTime ultima) {
        String token = cifrado.tokenAleatorio();
        AlertaInactividad a = new AlertaInactividad();
        a.setUsuario(u);
        a.setRegla(r);
        a.setFechaLimite(LocalDateTime.now().plusDays(r.getDiasGracia()));
        a.setTokenHash(Cifrado.sha256(token));
        alertas.save(a);
        long dias = ChronoUnit.DAYS.between(ultima, LocalDateTime.now());
        notificar.aUsuario(u, null, "LegadoSeguro: ¿sigues ahí? Confirma que estás bien",
                "Hola " + u.getNombres() + ", llevas " + dias + " días sin entrar a LegadoSeguro y tu regla pide actuar a los "
                        + r.getDiasInactividad() + ". Tienes hasta el " + a.getFechaLimite().format(FECHA) + " ("
                        + r.getDiasGracia() + " días) para iniciar sesión. Si no entras, avisaremos a tus herederos y comenzará"
                        + " el proceso de liberación. Confirma con un clic: " + urlBase + "/sigo-aqui?t=" + token
                        + " (el enlace sirve una sola vez y vence con el plazo; no lo compartas).");
        auditoria.registrarSistema("ALERTA_INACTIVIDAD", "alerta_inactividad", a.getId(),
                "Alerta por " + dias + " días sin actividad; plazo hasta el " + a.getFechaLimite().format(FECHA));
        return a;
    }

    /** Enlace "sigo aquí": resuelve la alerta y reinicia el contador de inactividad. */
    @Transactional
    public String sigoAqui(String token) {
        if (token == null || !token.matches("^[0-9a-f]{64}$")) {
            throw new ReglaNegocioException("El enlace no es válido");
        }
        AlertaInactividad a = alertas.findByTokenHash(Cifrado.sha256(token))
                .orElseThrow(() -> new ReglaNegocioException("El enlace no es válido"));
        if (a.getFechaToken() != null || !"ENVIADA".equals(a.getEstado())) {
            throw new ReglaNegocioException("Este enlace ya se usó: tu contador ya está al día");
        }
        if (!a.getFechaLimite().isAfter(LocalDateTime.now())) {
            throw new ReglaNegocioException("El enlace venció. Inicia sesión en LegadoSeguro para confirmar que estás bien");
        }
        a.setEstado("RESUELTA");
        a.setFechaToken(LocalDateTime.now());
        ActividadUsuario act = new ActividadUsuario();
        act.setUsuario(a.getUsuario());
        act.setTipoEvento("SIGO_AQUI");
        act.setIpOrigen(Web.ip());
        actividad.save(act);
        auditoria.registrar(a.getUsuario(), "SIGO_AQUI", "alerta_inactividad", a.getId(), "Confirmó que está bien con el enlace del correo");
        return "Gracias, " + a.getUsuario().getNombres() + ". Confirmamos que estás bien y reiniciamos tu contador de inactividad.";
    }
}
