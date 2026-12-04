package com.legadoseguro.service;

import com.legadoseguro.dao.ComprobanteSerieRepository;
import com.legadoseguro.dao.PagoRepository;
import com.legadoseguro.dao.PlanRepository;
import com.legadoseguro.dao.SuscripcionRepository;
import com.legadoseguro.model.ComprobanteSerie;
import com.legadoseguro.model.Pago;
import com.legadoseguro.model.Plan;
import com.legadoseguro.model.Suscripcion;
import com.legadoseguro.model.Usuario;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * M9 — Suscripciones y pagos. Membresía mensual: vence al mes, avisa 3 días antes, 7 días de gracia,
 * se puede cancelar y reanudar. El pago con tarjeta se SIMULA (alcance académico: no se cobra dinero real).
 */
@Service
@Transactional
public class SuscripcionService {

    public static final int DIAS_AVISO = 3;
    public static final int DIAS_PARA_RENOVAR = 7;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public record Membresia(String estado, LocalDateTime vence, long diasRestantes, LocalDateTime graciaHasta,
            boolean puedeRenovar) {
    }

    private final SuscripcionRepository suscripciones;
    private final PlanRepository planes;
    private final PagoRepository pagos;
    private final ComprobanteSerieRepository series;
    private final PlanService planService;
    private final NotificacionService notificar;
    private final AuditoriaService auditoria;
    private final NiubizService niubiz;
    private final ComprobantePdfService comprobantesPdf;
    private final SecureRandom azar = new SecureRandom();

    public SuscripcionService(SuscripcionRepository suscripciones, PlanRepository planes, PagoRepository pagos,
            ComprobanteSerieRepository series, PlanService planService, NotificacionService notificar,
            AuditoriaService auditoria, NiubizService niubiz, ComprobantePdfService comprobantesPdf) {
        this.niubiz = niubiz;
        this.comprobantesPdf = comprobantesPdf;
        this.suscripciones = suscripciones;
        this.planes = planes;
        this.pagos = pagos;
        this.series = series;
        this.planService = planService;
        this.notificar = notificar;
        this.auditoria = auditoria;
    }

    public static Membresia membresia(Suscripcion s) {
        if (s == null || s.getFechaFin() == null) {
            return null;
        }
        LocalDateTime ahora = LocalDateTime.now();
        long dias = (long) Math.ceil(ChronoUnit.MINUTES.between(ahora, s.getFechaFin()) / 1440.0);
        String estado = s.isRenovacionCancelada() ? "CANCELADA"
                : !s.getFechaFin().isAfter(ahora) ? "EN_GRACIA"
                : dias <= DIAS_PARA_RENOVAR ? "POR_VENCER" : "VIGENTE";
        return new Membresia(estado, s.getFechaFin(), Math.max(dias, 0),
                s.isRenovacionCancelada() ? null : s.getFechaFin().plusDays(PlanService.DIAS_GRACIA),
                "POR_VENCER".equals(estado) || "EN_GRACIA".equals(estado));
    }

    @Transactional(readOnly = true)
    public List<Pago> pagosDe(Usuario u) {
        return pagos.findBySuscripcionUsuarioIdOrderByFechaPagoDesc(u.getId()).stream()
                .filter(p -> !"PENDIENTE".equals(p.getEstado()) && !"PROCESANDO".equals(p.getEstado())).toList();
    }

    @Transactional(readOnly = true)
    public List<Plan> planesActivos() {
        return planes.findByEstadoOrderByPrecioAsc("ACTIVO");
    }

    /** Paso A: crea la suscripción y el pago PENDIENTE. El monto sale siempre del plan, nunca del cliente. */
    public Pago iniciarPago(Usuario u, Integer idPlan, boolean aceptoTerminos, String tipoComprobante, String ruc,
            String razonSocial) {
        if (idPlan == null) {
            throw new ReglaNegocioException("Elige un plan");
        }
        if (!aceptoTerminos) {
            throw new ReglaNegocioException("Acepta los términos y condiciones para continuar");
        }
        boolean factura = "FACTURA".equals(tipoComprobante);
        String rucLimpio = StringUtils.trimToEmpty(ruc);
        String razon = StringUtils.normalizeSpace(StringUtils.trimToEmpty(razonSocial));
        if (factura) {
            if (!rucLimpio.matches("^(10|15|17|20)\\d{9}$")) {
                throw new ReglaNegocioException("El RUC debe tener 11 dígitos y empezar con 10, 15, 17 o 20");
            }
            if (razon.length() < 3 || razon.length() > 150) {
                throw new ReglaNegocioException("Escribe la razón social (entre 3 y 150 caracteres)");
            }
        }
        Plan plan = planes.findById(idPlan).filter(p -> "ACTIVO".equals(p.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("El plan no existe"));
        if (plan.isGratuito()) {
            throw new ReglaNegocioException("Este plan no requiere pago");
        }
        Optional<Suscripcion> vigente = planService.suscripcionVigente(u.getId())
                .filter(s -> s.getPlan().getId().equals(plan.getId()) && s.getFechaFin() != null);
        if (vigente.isPresent()) {
            if (vigente.get().isRenovacionCancelada()) {
                throw new ReglaNegocioException("Tu membresía está cancelada: primero pulsa \"Reanudar membresía\"");
            }
            if (!membresia(vigente.get()).puedeRenovar()) {
                throw new ReglaNegocioException("Tu plan vence el " + vigente.get().getFechaFin().format(FECHA)
                        + ": podrás renovarlo desde " + DIAS_PARA_RENOVAR + " días antes");
            }
        }
        for (Suscripcion s : suscripciones.findByUsuarioIdOrderByFechaInicioDesc(u.getId())) {
            if ("PENDIENTE".equals(s.getEstado())) {
                s.setEstado("CANCELADA");
                s.setFechaFin(LocalDateTime.now());
                pagos.findBySuscripcionUsuarioIdOrderByFechaPagoDesc(u.getId()).stream()
                        .filter(p -> p.getSuscripcion().getId().equals(s.getId()) && "PENDIENTE".equals(p.getEstado()))
                        .forEach(p -> p.setEstado("EXPIRADO"));
            }
        }
        Suscripcion s = new Suscripcion();
        s.setUsuario(u);
        s.setPlan(plan);
        s.setEstado("PENDIENTE");
        suscripciones.save(s);
        Pago p = new Pago();
        p.setSuscripcion(s);
        p.setMonto(plan.getPrecio());
        p.setEstado("PENDIENTE");
        p.setNumeroPedido(1000 + (int) (pagos.count() + 1));
        p.setTipoComprobante(factura ? "FACTURA" : "BOLETA");
        p.setRucCliente(factura ? rucLimpio : null);
        p.setRazonSocial(factura ? razon : null);
        pagos.save(p);
        auditoria.registrar(u, "ACEPTAR_TERMINOS", "pago", p.getId(),
                "Aceptó los términos y condiciones antes de pagar el pedido " + p.getNumeroPedido());
        return p;
    }

    /** Paso B (simulado): aprueba o deniega el pago pendiente. Idempotente: solo actúa sobre un pago PENDIENTE. */
    public Pago confirmarPagoSimulado(Usuario u, Integer idPago, boolean aprobar, String ultimos4) {
        Pago p = pagos.findByIdAndSuscripcionUsuarioId(idPago, u.getId())
                .orElseThrow(() -> new ReglaNegocioException("No encontramos ese pago"));
        if (!"PENDIENTE".equals(p.getEstado())) {
            return p;
        }
        p.setEstado("PROCESANDO");
        String fin = ultimos4 != null && ultimos4.matches("\\d{4}") ? ultimos4 : "1111";
        p.setTarjetaEnmascarada("411111******" + fin);
        p.setMarca("VISA");
        p.setFechaTransaccion(LocalDateTime.now());
        p.setIdTransaccion("SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        if (!aprobar) {
            denegar(p, "DENEGADO", "180", "Operación denegada (simulación). Contacta con la entidad emisora de tu tarjeta.");
            return p;
        }
        p.setCodigoAutorizacion(String.valueOf(100000 + azar.nextInt(900000)));
        p.setEci("05");
        aprobar(p, "Aprobado y completado con éxito (simulación)");
        return p;
    }

    /**
     * Paso B con Niubiz real: el formulario de Niubiz envía el transactionToken a /pago/niubiz/respuesta.
     * Toma el pedido de forma atómica (PENDIENTE → PROCESANDO) para no cobrar dos veces y pide la autorización.
     */
    public Pago confirmarNiubiz(Integer numeroPedido, String transactionToken) {
        Pago p = pagos.findByNumeroPedido(numeroPedido).orElseThrow(() -> new ReglaNegocioException("No encontramos ese pago"));
        if (!"PENDIENTE".equals(p.getEstado())) {
            return p;
        }
        p.setEstado("PROCESANDO");
        pagos.saveAndFlush(p);
        NiubizService.Resultado r;
        try {
            r = niubiz.autorizar(transactionToken, numeroPedido, p.getMonto());
        } catch (Exception e) {
            p.setEstado("REVISAR");
            p.setDescripcionAccion("No se pudo confirmar el resultado con Niubiz");
            return p;
        }
        p.setTarjetaEnmascarada(r.tarjeta());
        p.setMarca(r.marca());
        p.setIdTransaccion(r.idTransaccion());
        p.setFechaTransaccion(r.fecha() != null ? r.fecha() : LocalDateTime.now());
        p.setCodigoAutorizacion(r.codigoAutorizacion());
        p.setEci(r.eci());
        if (!r.aprobado()) {
            boolean observada = niubiz.codigo(r.codigoAccion()).map(NiubizService.Codigo::observada).orElse(false);
            denegar(p, observada ? "OBSERVADO" : "DENEGADO", r.codigoAccion(), StringUtils.abbreviate(r.descripcion(), 200));
            return p;
        }
        if (r.montoAutorizado() != null && r.montoAutorizado().subtract(p.getMonto()).abs().doubleValue() > 0.001) {
            p.setEstado("REVISAR");
            p.setCodigoAccion(r.codigoAccion());
            p.setDescripcionAccion("El monto autorizado no coincide con el precio del plan");
            return p;
        }
        aprobar(p, StringUtils.abbreviate(r.descripcion(), 200));
        return p;
    }

    /** Mensaje para el cliente según el estado del pago (y el código de acción de Niubiz). */
    public String mensajeResultado(Pago p) {
        return switch (p.getEstado()) {
            case "COMPLETADO" -> "Pago aprobado. Ya tienes el plan " + p.getSuscripcion().getPlan().getNombre() + ".";
            case "DENEGADO" -> niubiz.codigo(p.getCodigoAccion()).map(NiubizService.Codigo::mensajeCliente)
                    .orElse("Operación denegada. Contacta con la entidad emisora de tu tarjeta.");
            case "OBSERVADO" -> "Tu pago fue observado por el sistema de seguridad y no se cobró. Comunícate con soporte indicando el pedido "
                    + p.getNumeroPedido() + ".";
            case "PENDIENTE" -> "No se completó el pago. Puedes intentarlo de nuevo.";
            case "PROCESANDO" -> "Tu pago se está procesando. Actualiza esta página en unos segundos.";
            case "EXPIRADO" -> "Este intento de pago venció. Puedes intentarlo de nuevo.";
            default -> "No pudimos confirmar tu pago. Si te cobraron, comunícate con nosotros indicando el pedido " + p.getNumeroPedido() + ".";
        };
    }

    private void denegar(Pago p, String estado, String codigo, String descripcion) {
        p.setEstado(estado);
        p.setCodigoAccion(codigo);
        p.setDescripcionAccion(descripcion);
        p.getSuscripcion().setEstado("CANCELADA");
        p.getSuscripcion().setFechaFin(LocalDateTime.now());
    }

    /** Activa el plan: renovación (suma el mes a lo que quedaba) o cambio de plan, y emite el comprobante correlativo. */
    private void aprobar(Pago p, String descripcion) {
        Suscripcion s = p.getSuscripcion();
        Usuario u = s.getUsuario();
        LocalDateTime ahora = LocalDateTime.now();
        Optional<Suscripcion> anterior = planService.suscripcionVigente(u.getId())
                .filter(x -> x.getPlan().getId().equals(s.getPlan().getId()) && x.getFechaFin() != null);
        boolean renovacion = anterior.isPresent();
        for (Suscripcion otra : suscripciones.findByUsuarioIdOrderByFechaInicioDesc(u.getId())) {
            if (!otra.getId().equals(s.getId()) && "ACTIVA".equals(otra.getEstado())) {
                otra.setEstado(renovacion ? "RENOVADA" : "CANCELADA");
                if (otra.getFechaFin() == null || otra.getFechaFin().isAfter(ahora)) {
                    otra.setFechaFin(ahora);
                }
            }
        }
        LocalDateTime base = renovacion && anterior.get().getFechaFin().isAfter(ahora) ? anterior.get().getFechaFin() : ahora;
        s.setEstado("ACTIVA");
        s.setFechaInicio(ahora);
        s.setFechaFin(base.plusMonths(1));
        String serie = "FACTURA".equals(p.getTipoComprobante()) ? "F001" : "B001";
        ComprobanteSerie cs = series.bloquear(serie).orElseThrow(() -> new IllegalStateException("Falta la serie " + serie));
        cs.setUltimo(cs.getUltimo() + 1);
        p.setSerie(serie);
        p.setNumeroComprobante(cs.getUltimo());
        p.setEstado("COMPLETADO");
        p.setFechaPago(ahora);
        p.setCodigoAccion("000");
        p.setDescripcionAccion(descripcion);
        p.setReferenciaPagoExterna(p.getIdTransaccion());
        auditoria.registrar(u, "PAGO_PLAN", "pago", p.getId(),
                "Pago del plan " + s.getPlan().getNombre() + " (pedido " + p.getNumeroPedido() + ")");
        // Correo de confirmación con la boleta o factura en PDF adjunta (como en LegadoSeguro JS).
        // Si el PDF fallara, el aviso sale igual sin adjunto: el pago no se ve afectado.
        String tipo = "F001".equals(serie) ? "factura" : "boleta";
        ComprobantePdfService.Archivo pdf = null;
        try {
            pdf = comprobantesPdf.generar(p);
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(SuscripcionService.class)
                    .warn("No se pudo generar el PDF del comprobante del pedido {}: {}", p.getNumeroPedido(), e.getMessage());
        }
        notificar.aUsuario(u, null, "Tu " + tipo + " " + comprobante(p) + " de LegadoSeguro",
                "Hola " + u.getNombres() + ",\n\nTu pago fue aprobado y ya tienes el plan " + s.getPlan().getNombre() + ".\n\n"
                        + "Pedido: " + p.getNumeroPedido() + "\nMonto: S/ " + p.getMonto()
                        + "\nTarjeta: " + (p.getTarjetaEnmascarada() == null ? "—" : p.getTarjetaEnmascarada())
                        + "\nCódigo de autorización: " + (p.getCodigoAutorizacion() == null ? "—" : p.getCodigoAutorizacion()) + "\n\n"
                        + (pdf != null ? "Adjuntamos tu " + tipo + " electrónica en PDF. " : "")
                        + "También puedes descargarla cuando quieras desde Suscripción.",
                pdf != null ? pdf.nombre() : null, pdf != null ? pdf.contenido() : null);
    }

    public static String comprobante(Pago p) {
        return p.getSerie() == null ? null : p.getSerie() + "-" + String.format("%08d", p.getNumeroComprobante());
    }

    @Transactional(readOnly = true)
    public Pago pagoPropio(Usuario u, Integer idPago) {
        return pagos.findByIdAndSuscripcionUsuarioId(idPago, u.getId())
                .orElseThrow(() -> new ReglaNegocioException("No encontramos ese pago"));
    }

    public String cancelar(Usuario u) {
        Suscripcion s = planService.suscripcionVigente(u.getId()).filter(x -> !x.getPlan().isGratuito())
                .orElseThrow(() -> new ReglaNegocioException("No tienes un plan de pago que cancelar"));
        if (s.isRenovacionCancelada()) {
            throw new ReglaNegocioException("Tu membresía ya está cancelada");
        }
        s.setRenovacionCancelada(true);
        s.setFechaCancelacion(LocalDateTime.now());
        String msj;
        if (s.getFechaFin() != null && !s.getFechaFin().isAfter(LocalDateTime.now())) {
            s.setEstado("CANCELADA");
            msj = "Membresía cancelada: tu mes pagado ya había terminado, así que desde hoy tienes el plan Básico";
        } else {
            msj = "Membresía cancelada: conservas el plan " + s.getPlan().getNombre() + " hasta el "
                    + s.getFechaFin().format(FECHA) + "; después pasarás al plan Básico";
        }
        auditoria.registrar(u, "CANCELAR_MEMBRESIA", "suscripcion", s.getId(), msj);
        notificar.aUsuario(u, null, "LegadoSeguro: cancelaste tu membresía", msj
                + ". No pierdes tus activos ni tus herederos y el monitoreo de tu legado sigue funcionando. Puedes reanudarla cuando quieras.");
        return msj;
    }

    public String reanudar(Usuario u) {
        Suscripcion s = planService.suscripcionVigente(u.getId()).filter(Suscripcion::isRenovacionCancelada)
                .orElseThrow(() -> new ReglaNegocioException("No tienes una membresía cancelada que reanudar"));
        s.setRenovacionCancelada(false);
        s.setFechaCancelacion(null);
        auditoria.registrar(u, "REANUDAR_MEMBRESIA", "suscripcion", s.getId(), "Reanudó la membresía " + s.getPlan().getNombre());
        return "Membresía reanudada: tu plan " + s.getPlan().getNombre() + " vence el " + s.getFechaFin().format(FECHA)
                + (membresia(s).puedeRenovar() ? " y ya puedes renovarlo" : " y podrás renovarlo desde 7 días antes");
    }

    /** Tarea del monitoreo: avisos de vencimiento y fin de las membresías de pago. */
    public int revisarMembresias() {
        LocalDateTime ahora = LocalDateTime.now();
        int cambios = 0;
        for (Suscripcion s : suscripciones.findByEstado("ACTIVA")) {
            if (s.getFechaFin() == null || s.getPlan().isGratuito()) {
                continue;
            }
            Usuario u = s.getUsuario();
            String plan = s.getPlan().getNombre();
            LocalDateTime fin = s.getFechaFin();
            boolean cancelada = s.isRenovacionCancelada();
            if ((cancelada && !fin.isAfter(ahora)) || (!cancelada && !fin.plusDays(PlanService.DIAS_GRACIA).isAfter(ahora))) {
                s.setEstado(cancelada ? "CANCELADA" : "VENCIDA");
                String motivo = cancelada ? "terminó el mes de la membresía que cancelaste" : "no se renovó y terminaron los 7 días de gracia";
                auditoria.registrarSistema("FIN_MEMBRESIA", "suscripcion", s.getId(),
                        "Plan " + plan + " de " + u.getNombres() + ": " + motivo + "; pasa al plan Básico");
                notificar.aUsuario(u, null, "LegadoSeguro: ahora tienes el plan Básico", "Hola " + u.getNombres() + ", tu plan "
                        + plan + " terminó (" + motivo + "). No pierdes tus activos ni tus herederos; solo no podrás designar más"
                        + " de los que permite el plan Básico. Puedes volver a contratarlo en Suscripción.");
                cambios++;
            } else if (!cancelada && s.getAvisoVencida() == null && !fin.isAfter(ahora)) {
                s.setAvisoVencida(ahora);
                notificar.aUsuario(u, null, "LegadoSeguro: tu plan " + plan + " venció", "Hola " + u.getNombres() + ", tu plan "
                        + plan + " venció el " + fin.format(FECHA) + ". Lo conservas hasta el "
                        + fin.plusDays(PlanService.DIAS_GRACIA).format(FECHA) + " mientras lo renuevas en Suscripción.");
                cambios++;
            } else if (!cancelada && s.getAvisoPorVencer() == null && fin.isAfter(ahora) && !fin.isAfter(ahora.plusDays(DIAS_AVISO))) {
                s.setAvisoPorVencer(ahora);
                notificar.aUsuario(u, null, "LegadoSeguro: tu plan " + plan + " vence el " + fin.format(FECHA), "Hola "
                        + u.getNombres() + ", renueva tu plan desde Suscripción. Si no lo haces, tendrás 7 días de gracia.");
                cambios++;
            }
        }
        return cambios;
    }

    /** Herramienta de demostración del administrador: adelanta una etapa del vencimiento. */
    public String adelantarMembresia(Usuario admin, Integer idUsuario) {
        Suscripcion s = planService.suscripcionVigente(idUsuario).filter(x -> !x.getPlan().isGratuito() && x.getFechaFin() != null)
                .orElseThrow(() -> new ReglaNegocioException("Ese usuario no tiene un plan de pago activo"));
        LocalDateTime ahora = LocalDateTime.now();
        String etapa;
        if (s.getFechaFin().isAfter(ahora.plusHours(60))) {
            s.setFechaFin(ahora.plusDays(2));
            s.setAvisoPorVencer(null);
            s.setAvisoVencida(null);
            etapa = "ahora vence en 2 días";
        } else if (s.getFechaFin().isAfter(ahora)) {
            s.setFechaFin(ahora.minusMinutes(1));
            etapa = "ahora está vencida (en gracia)";
        } else {
            s.setFechaFin(ahora.minusDays(PlanService.DIAS_GRACIA).minusMinutes(1));
            etapa = "ahora terminó la gracia";
        }
        auditoria.registrar(admin, "ADELANTAR_MEMBRESIA", "suscripcion", s.getId(), "(prueba) " + etapa);
        return "Membresía de " + s.getUsuario().getNombreCompleto() + ": " + etapa + ". Ejecuta el monitoreo para ver el efecto.";
    }
}
