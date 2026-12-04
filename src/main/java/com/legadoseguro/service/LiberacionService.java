package com.legadoseguro.service;

import com.legadoseguro.dao.*;
import com.legadoseguro.model.*;
import com.legadoseguro.util.Cifrado;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * M5 — Proceso de liberación (orquestación).
 * Estados: DETECTADO → EN_CONFIRMACION → EN_ESPERA → LIBERADO, o CANCELADO desde cualquiera abierto.
 */
@Service
@Transactional
public class LiberacionService {

    public static final String DETECTADO = "DETECTADO";
    public static final String EN_CONFIRMACION = "EN_CONFIRMACION";
    public static final String EN_ESPERA = "EN_ESPERA";
    public static final String LIBERADO = "LIBERADO";
    public static final String CANCELADO = "CANCELADO";

    private static final Logger log = LoggerFactory.getLogger(LiberacionService.class);

    private final ProcesoLiberacionRepository procesos;
    private final ProcesoActivoRepository procesoActivos;
    private final ConfirmacionBeneficiarioRepository confirmaciones;
    private final ActivoDigitalRepository activos;
    private final ActivoBeneficiarioRepository asignaciones;
    private final ObjecionRepository objeciones;
    private final EntregaRepository entregas;
    private final ValidacionExternaRepository validaciones;
    private final ValidadorExternoRepository validadores;
    private final OrientacionLegalGeneradaRepository orientaciones;
    private final GuiaLegalRepository guias;
    private final NotificacionService notificar;
    private final CorreoService correo;
    private final AuditoriaService auditoria;
    private final Cifrado cifrado;

    public LiberacionService(ProcesoLiberacionRepository procesos, ProcesoActivoRepository procesoActivos,
            ConfirmacionBeneficiarioRepository confirmaciones, ActivoDigitalRepository activos,
            ActivoBeneficiarioRepository asignaciones, ObjecionRepository objeciones, EntregaRepository entregas,
            ValidacionExternaRepository validaciones, ValidadorExternoRepository validadores,
            OrientacionLegalGeneradaRepository orientaciones, GuiaLegalRepository guias, NotificacionService notificar,
            CorreoService correo, AuditoriaService auditoria, Cifrado cifrado) {
        this.procesos = procesos;
        this.procesoActivos = procesoActivos;
        this.confirmaciones = confirmaciones;
        this.activos = activos;
        this.asignaciones = asignaciones;
        this.objeciones = objeciones;
        this.entregas = entregas;
        this.validaciones = validaciones;
        this.validadores = validadores;
        this.orientaciones = orientaciones;
        this.guias = guias;
        this.notificar = notificar;
        this.correo = correo;
        this.auditoria = auditoria;
        this.cifrado = cifrado;
    }

    public static boolean abierto(ProcesoLiberacion p) {
        return p.getFechaFin() == null;
    }

    // ---------- Inicio ----------

    /** Abre el proceso (por inactividad o por fallecimiento aprobado) y avisa al propietario y a los herederos. */
    public ProcesoLiberacion crearProceso(Usuario propietario, ReglaLiberacion regla, String motivo, String descripcion,
            ReporteFallecimiento reporte) {
        ProcesoLiberacion p = new ProcesoLiberacion();
        p.setPropietario(propietario);
        p.setRegla(regla);
        p.setMotivo(motivo);
        p.setReporteOrigen(reporte);
        procesos.save(p);
        for (ActivoDigital a : activos.findByUsuarioIdAndEstadoOrderByIdAsc(propietario.getId(), "ACTIVO")) {
            ProcesoActivo pa = new ProcesoActivo();
            pa.setProceso(p);
            pa.setActivo(a);
            procesoActivos.save(pa);
        }
        for (ActivoBeneficiario ab : asignaciones.asignacionesDelPropietario(propietario.getId())) {
            ConfirmacionBeneficiario c = new ConfirmacionBeneficiario();
            c.setProceso(p);
            c.setActivo(ab.getActivo());
            c.setBeneficiario(ab.getBeneficiario());
            confirmaciones.save(c);
        }
        auditoria.registrarSistema("INICIAR_PROCESO", "proceso_liberacion", p.getId(), descripcion);
        avisarInicio(p);
        return p;
    }

    private void avisarInicio(ProcesoLiberacion p) {
        Usuario u = p.getPropietario();
        notificar.aUsuario(u, p, "LegadoSeguro: detectamos que llevas mucho tiempo sin entrar",
                "Hola " + u.getNombres() + ", pasaron más de " + p.getRegla().getDiasInactividad()
                        + " días sin actividad en tu cuenta (o se aprobó un reporte), así que se inició un proceso de liberación"
                        + " de tu legado. Si estás bien, inicia sesión y cancela el proceso desde la sección Procesos.");
        for (Beneficiario b : confirmaciones.herederosDelProceso(p.getId())) {
            String texto = b.isCorreoVerificado()
                    ? "Hola " + b.getNombres() + ", " + u.getNombreCompleto() + " te designó como heredero. Entra a tu espacio"
                            + " de heredero en LegadoSeguro para completar tus verificaciones y confirmar tu participación."
                    : "Hola " + b.getNombres() + ", tienes una solicitud pendiente en LegadoSeguro. Entra a tu espacio de"
                            + " heredero con este correo y valida tu identidad para ver los detalles.";
            notificar.aHeredero(b, p, "LegadoSeguro: tienes una solicitud de liberación de legado", texto);
        }
        p.setEstado(EN_CONFIRMACION);
    }

    // ---------- Confirmaciones ----------

    /** Pasa a EN_ESPERA si confirmaron suficientes herederos, o vuelve a EN_CONFIRMACION si ya no alcanzan. */
    public void reevaluar(ProcesoLiberacion p, boolean avisar) {
        if (!abierto(p)) {
            return;
        }
        long confirmaron = confirmaciones.herederosQueConfirmaron(p.getId());
        boolean alcanza = confirmaron >= p.getRegla().getMinConfirmaciones();
        if (alcanza && !EN_ESPERA.equals(p.getEstado())) {
            p.setEstado(EN_ESPERA);
            p.setFechaEspera(LocalDateTime.now());
            if (avisar) {
                notificar.aUsuario(p.getPropietario(), p, "LegadoSeguro: comenzó la espera final de tu legado",
                        "Hola " + p.getPropietario().getNombres() + ", tus herederos confirmaron y empezó el período de espera"
                                + " final de " + p.getRegla().getDiasPeriodoEspera() + " días. Si estás bien, inicia sesión"
                                + " y cancela el proceso antes de que termine.");
            }
        } else if (!alcanza && EN_ESPERA.equals(p.getEstado())) {
            p.setEstado(EN_CONFIRMACION);
            p.setFechaEspera(null);
        }
    }

    // ---------- Cancelación y objeciones ----------

    public void cancelarPorPropietario(Usuario u, Integer idProceso) {
        ProcesoLiberacion p = procesos.findById(idProceso).filter(x -> x.getPropietario().getId().equals(u.getId()))
                .filter(LiberacionService::abierto)
                .orElseThrow(() -> new ReglaNegocioException("El proceso no existe o ya terminó"));
        p.setEstado(CANCELADO);
        p.setFechaFin(LocalDateTime.now());
        auditoria.registrar(u, "CANCELAR_PROCESO", "proceso_liberacion", p.getId(), "Proceso de liberación cancelado por el propietario");
    }

    public void resolverObjecionPropietario(Usuario u, Integer idProceso, Integer idObjecion) {
        Objecion o = objeciones.findById(idObjecion)
                .filter(x -> x.getProceso().getId().equals(idProceso))
                .filter(x -> x.getProceso().getPropietario().getId().equals(u.getId()))
                .filter(x -> "ABIERTA".equals(x.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("Objeción no encontrada"));
        o.setEstado("RESUELTA");
        o.setFechaResolucion(LocalDateTime.now());
        auditoria.registrar(u, "RESOLVER_OBJECION", "objecion", o.getId(), "El propietario resolvió una objeción");
    }

    /** El administrador desestima la objeción o cancela el proceso (titular fallecido o que no responde). */
    public void resolverObjecionAdmin(Usuario admin, Integer idObjecion, String decision, String nota) {
        String n = nota == null ? "" : nota.trim();
        if (n.length() < 10 || n.length() > 250) {
            throw new ReglaNegocioException("Escribe una nota de entre 10 y 250 caracteres");
        }
        Objecion o = objeciones.findById(idObjecion).filter(x -> "ABIERTA".equals(x.getEstado()))
                .filter(x -> abierto(x.getProceso()))
                .orElseThrow(() -> new ReglaNegocioException("La objeción ya fue resuelta o el proceso terminó"));
        ProcesoLiberacion p = o.getProceso();
        if ("DESESTIMAR".equals(decision)) {
            o.setEstado("RESUELTA");
            o.setFechaResolucion(LocalDateTime.now());
            auditoria.registrar(admin, "RESOLVER_OBJECION_ADMIN", "objecion", o.getId(), "Desestimada por el administrador: " + n);
            if (o.getBeneficiario() != null) {
                notificar.aHeredero(o.getBeneficiario(), p, "LegadoSeguro: se revisó tu objeción",
                        "Hola " + o.getBeneficiario().getNombres() + ", el administrador revisó tu objeción y la desestimó, así"
                                + " que el proceso continúa. Si estás de acuerdo, puedes volver a confirmar tu participación"
                                + " desde el portal. Motivo: " + n);
            }
        } else if ("CANCELAR_PROCESO".equals(decision)) {
            for (Objecion abierta : objeciones.findByProcesoIdAndEstado(p.getId(), "ABIERTA")) {
                abierta.setEstado("RESUELTA");
                abierta.setFechaResolucion(LocalDateTime.now());
                auditoria.registrar(admin, "RESOLVER_OBJECION_ADMIN", "objecion", abierta.getId(),
                        "Aceptada: el administrador canceló el proceso. " + n);
            }
            p.setEstado(CANCELADO);
            p.setFechaFin(LocalDateTime.now());
            auditoria.registrar(admin, "CANCELAR_PROCESO_ADMIN", "proceso_liberacion", p.getId(), "Proceso cancelado por objeción: " + n);
            for (Beneficiario b : confirmaciones.herederosDelProceso(p.getId())) {
                notificar.aHeredero(b, p, "LegadoSeguro: el proceso de liberación fue cancelado",
                        "Hola " + b.getNombres() + ", el administrador revisó la objeción presentada en el proceso de"
                                + " liberación del legado de " + p.getPropietario().getNombreCompleto() + " y lo canceló. Motivo: " + n);
            }
        } else {
            throw new ReglaNegocioException("Elige desestimar la objeción o cancelar el proceso");
        }
    }

    // ---------- Liberación ----------

    /** Termina la espera final: crea las entregas, la orientación legal y avisa a los herederos. */
    public int liberar(ProcesoLiberacion p) {
        if (!EN_ESPERA.equals(p.getEstado()) || !abierto(p)) {
            return 0;
        }
        p.setEstado(LIBERADO);
        p.setFechaFin(LocalDateTime.now());
        boolean conValidador = p.getRegla().isRequiereValidador();
        Map<String, ConfirmacionBeneficiario> parejas = new LinkedHashMap<>();
        for (ConfirmacionBeneficiario c : confirmaciones.findByProcesoId(p.getId())) {
            if ("CONFIRMADA".equals(c.getResultado())) {
                parejas.putIfAbsent(c.getActivo().getId() + "-" + c.getBeneficiario().getId(), c);
            }
        }
        Set<Integer> activosLiberados = new LinkedHashSet<>();
        Set<Beneficiario> herederos = new LinkedHashSet<>();
        int pendientesValidador = 0;
        for (ConfirmacionBeneficiario c : parejas.values()) {
            Entrega e = new Entrega();
            e.setProceso(p);
            e.setActivo(c.getActivo());
            e.setBeneficiario(c.getBeneficiario());
            e.setTokenAccesoHash(Cifrado.sha256(cifrado.tokenAleatorio()));
            boolean retenida = conValidador && c.getActivo().getTipo().isFinanciero();
            e.setEstado(retenida ? "PENDIENTE_VALIDADOR" : "AUTORIZADA");
            pendientesValidador += retenida ? 1 : 0;
            entregas.save(e);
            activosLiberados.add(c.getActivo().getId());
            herederos.add(c.getBeneficiario());
        }
        for (ProcesoActivo pa : procesoActivos.findByProcesoId(p.getId())) {
            if (activosLiberados.contains(pa.getActivo().getId())) {
                pa.setEstado("LIBERADO");
                generarOrientacion(p, pa.getActivo());
            }
        }
        auditoria.registrarSistema("LIBERAR_PROCESO", "proceso_liberacion", p.getId(),
                "Terminó la espera final: " + parejas.size() + " entrega(s) autorizadas");
        if (pendientesValidador > 0) {
            solicitarValidacion(p);
        }
        for (Beneficiario b : herederos) {
            notificar.aHeredero(b, p, "LegadoSeguro: el legado fue liberado", "Hola " + b.getNombres()
                    + ", terminó el período de espera y se liberó el legado. Entra a tu espacio de heredero para ver lo que recibes.");
        }
        return 1;
    }

    /** M6 — Paquete de orientación legal: para los activos financieros, nunca se entregan accesos. */
    private void generarOrientacion(ProcesoLiberacion p, ActivoDigital a) {
        if (!a.getTipo().isFinanciero()) {
            return;
        }
        String tema = switch (a.getTipo().getNombre()) {
            case "Cuenta bancaria" -> GuiaLegalSemilla.CUENTA_BANCARIA;
            case "Tarjeta de crédito", "Tarjeta de débito" -> GuiaLegalSemilla.TARJETAS;
            case "Billetera de cripto" -> GuiaLegalSemilla.CRIPTO;
            default -> GuiaLegalSemilla.HEREDEROS_INFORMADOS;
        };
        GuiaLegal guia = guias.findFirstByTema(tema).or(() -> guias.findFirstByTema(GuiaLegalSemilla.HEREDEROS_INFORMADOS))
                .orElse(null);
        if (guia == null) {
            return;
        }
        OrientacionLegalGenerada o = new OrientacionLegalGenerada();
        o.setProceso(p);
        o.setActivo(a);
        o.setGuia(guia);
        o.setEntidadReferencial(a.getEntidad() != null ? a.getEntidad().getNombre()
                : "SBS — Plataforma Herederos Informados");
        orientaciones.save(o);
    }

    private void solicitarValidacion(ProcesoLiberacion p) {
        if (validaciones.existsByProcesoId(p.getId())) {
            return;
        }
        var v = validadores.findFirstByPropietarioIdAndEstadoOrderByIdDesc(p.getPropietario().getId(), "ACTIVO");
        if (v.isEmpty()) {
            log.warn("El proceso {} requiere validador pero el titular no tiene uno activo", p.getId());
            return;
        }
        ValidacionExterna ve = new ValidacionExterna();
        ve.setProceso(p);
        ve.setValidador(v.get());
        validaciones.save(ve);
        correo.enviar(v.get().getCorreo(), "LegadoSeguro: te pedimos validar una entrega", p.getPropietario().getNombreCompleto()
                + " te eligió como validador externo. Hay activos financieros que esperan tu revisión. Entra a LegadoSeguro"
                + " → Validador con este mismo correo: te enviaremos un código para ingresar.");
    }

    /** El validador aprueba o rechaza todas las entregas financieras retenidas del proceso. */
    public void decidirValidacion(String correoValidador, Integer idValidacion, boolean aprobar, String observacion) {
        String obs = observacion == null ? "" : observacion.trim();
        if (!aprobar && (obs.length() < 10 || obs.length() > 300)) {
            throw new ReglaNegocioException("Para rechazar, explica el motivo (entre 10 y 300 caracteres)");
        }
        ValidacionExterna v = validaciones.findById(idValidacion)
                .filter(x -> x.getValidador().getCorreo().equalsIgnoreCase(correoValidador))
                .filter(x -> "PENDIENTE".equals(x.getResultado()))
                .orElseThrow(() -> new ReglaNegocioException("La solicitud no existe o ya fue decidida"));
        v.setResultado(aprobar ? "APROBADA" : "RECHAZADA");
        v.setFecha(LocalDateTime.now());
        v.setObservacion(obs.isEmpty() ? null : obs);
        ProcesoLiberacion p = v.getProceso();
        Set<Beneficiario> avisar = new LinkedHashSet<>();
        for (Entrega e : entregas.findByProcesoIdAndEstado(p.getId(), "PENDIENTE_VALIDADOR")) {
            e.setEstado(aprobar ? "AUTORIZADA" : "RECHAZADA");
            e.setFechaAutorizacion(LocalDateTime.now());
            avisar.add(e.getBeneficiario());
        }
        auditoria.registrarSistema(aprobar ? "APROBAR_VALIDACION" : "RECHAZAR_VALIDACION", "validacion_externa", v.getId(),
                "El validador " + correoValidador + (aprobar ? " aprobó" : " rechazó") + " la entrega de los activos financieros");
        String titular = p.getPropietario().getNombreCompleto();
        for (Beneficiario b : avisar) {
            if (aprobar) {
                notificar.aHeredero(b, p, "LegadoSeguro: se aprobó la entrega de los activos financieros", "Hola " + b.getNombres()
                        + ", el validador externo aprobó la entrega de los activos financieros del legado de " + titular
                        + ". Entra a tu espacio de heredero para verlos.");
            } else {
                notificar.aHeredero(b, p, "LegadoSeguro: el validador no aprobó los activos financieros", "Hola " + b.getNombres()
                        + ", el validador externo no aprobó la entrega de los activos financieros del legado de " + titular
                        + ". Motivo: " + obs + ". Los activos digitales siguen disponibles en tu espacio de heredero.");
            }
        }
    }

    @Transactional(readOnly = true)
    public List<ProcesoLiberacion> listosParaLiberar() {
        LocalDateTime ahora = LocalDateTime.now();
        return procesos.findByEstadoAndFechaFinIsNull(EN_ESPERA).stream()
                .filter(p -> p.getFechaEspera() != null
                        && !p.getFechaEspera().plusDays(p.getRegla().getDiasPeriodoEspera()).isAfter(ahora))
                .filter(p -> !objeciones.existsByProcesoIdAndEstado(p.getId(), "ABIERTA"))
                .toList();
    }
}
