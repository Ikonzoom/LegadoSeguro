package com.legadoseguro.service;

import com.legadoseguro.dao.*;
import com.legadoseguro.model.*;
import com.legadoseguro.util.Cifrado;
import com.legadoseguro.util.Web;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Portal del heredero: entra con un código enviado a su correo (sin contraseña). */
@Service
@Transactional
public class PortalService {

    public record EntregaVista(String activo, String tipo, String estado, String detalle, String descripcion,
            String indicaciones) {
    }

    public record MensajeVista(String titulo, String contenido, LocalDateTime fecha) {
    }

    public record OrientacionVista(String activo, String entidad, String tema, String contenido) {
    }

    public record Solicitud(ProcesoLiberacion proceso, Beneficiario heredero, String benefactor, boolean dniValidado,
            boolean selfie, boolean confirmado, boolean objetado, long confirmaron, int activos,
            List<EntregaVista> entregas, List<MensajeVista> mensajes, List<OrientacionVista> orientaciones,
            List<CajaService.CajaParaAbrir> cajas) {
        public boolean abierta() {
            return proceso.getFechaFin() == null;
        }
    }

    private final BeneficiarioRepository beneficiarios;
    private final ConfirmacionBeneficiarioRepository confirmaciones;
    private final VerificacionBeneficiarioRepository verificaciones;
    private final ObjecionRepository objeciones;
    private final EntregaRepository entregas;
    private final MensajePostumoRepository mensajes;
    private final OrientacionLegalGeneradaRepository orientaciones;
    private final DetalleTarjetaRepository tarjetas;
    private final NotificacionRepository notificacionesRepo;
    private final DocumentoService documentos;
    private final CajaService cajas;
    private final LiberacionService liberacion;
    private final NotificacionService notificar;
    private final CodigoService codigos;
    private final AuditoriaService auditoria;
    private final Cifrado cifrado;

    public PortalService(BeneficiarioRepository beneficiarios, ConfirmacionBeneficiarioRepository confirmaciones,
            VerificacionBeneficiarioRepository verificaciones, ObjecionRepository objeciones, EntregaRepository entregas,
            MensajePostumoRepository mensajes, OrientacionLegalGeneradaRepository orientaciones,
            DetalleTarjetaRepository tarjetas, NotificacionRepository notificacionesRepo, DocumentoService documentos,
            CajaService cajas, LiberacionService liberacion, NotificacionService notificar, CodigoService codigos, AuditoriaService auditoria,
            Cifrado cifrado) {
        this.beneficiarios = beneficiarios;
        this.confirmaciones = confirmaciones;
        this.verificaciones = verificaciones;
        this.objeciones = objeciones;
        this.entregas = entregas;
        this.mensajes = mensajes;
        this.orientaciones = orientaciones;
        this.tarjetas = tarjetas;
        this.notificacionesRepo = notificacionesRepo;
        this.documentos = documentos;
        this.cajas = cajas;
        this.liberacion = liberacion;
        this.notificar = notificar;
        this.codigos = codigos;
        this.auditoria = auditoria;
        this.cifrado = cifrado;
    }

    // ---------- Ingreso ----------

    /** Siempre responde igual, para no revelar qué correos son de herederos. Devuelve el código (modo demo) o null. */
    public String enviarCodigo(String correo) {
        String c = correo == null ? "" : correo.trim().toLowerCase();
        if (!beneficiarios.existsByCorreoIgnoreCaseAndEstado(c, "ACTIVO")) {
            return null;
        }
        return codigos.enviar("PORTAL", c, null, "Usa este código para entrar a tu espacio de heredero en LegadoSeguro.");
    }

    public void entrar(String correo, String codigo) {
        if (!codigos.validar("PORTAL", correo, codigo)
                || !beneficiarios.existsByCorreoIgnoreCaseAndEstado(correo.trim(), "ACTIVO")) {
            throw new ReglaNegocioException("El código es incorrecto o ya venció");
        }
        auditoria.registrarSistema("ENTRAR_PORTAL", "beneficiario", null, "El heredero " + correo.trim().toLowerCase() + " entró a su portal");
    }

    @Transactional(readOnly = true)
    public List<Beneficiario> herederos(String correo) {
        return beneficiarios.findByCorreoIgnoreCaseAndEstado(correo, "ACTIVO");
    }

    @Transactional(readOnly = true)
    public String nombre(String correo) {
        return herederos(correo).stream().findFirst().map(Beneficiario::getNombres).orElse("heredero");
    }

    // ---------- Solicitudes ----------

    public List<Solicitud> solicitudes(String correo) {
        List<Beneficiario> mios = herederos(correo);
        List<Solicitud> lista = new ArrayList<>();
        if (mios.isEmpty()) {
            return lista;
        }
        for (ProcesoLiberacion p : confirmaciones.procesosDe(mios.stream().map(Beneficiario::getId).toList())) {
            for (Beneficiario b : mios) {
                List<ConfirmacionBeneficiario> filas = confirmaciones.findByProcesoIdAndBeneficiarioId(p.getId(), b.getId());
                if (!filas.isEmpty()) {
                    lista.add(armar(p, b, filas));
                }
            }
        }
        return lista;
    }

    private Solicitud armar(ProcesoLiberacion p, Beneficiario b, List<ConfirmacionBeneficiario> filas) {
        Optional<VerificacionBeneficiario> v = verificaciones.findByProcesoIdAndBeneficiarioId(p.getId(), b.getId());
        boolean dni = v.map(VerificacionBeneficiario::isDniValidado).orElse(false);
        boolean selfie = v.map(x -> x.getSelfieCifrada() != null).orElse(false);
        boolean confirmado = filas.stream().allMatch(c -> "CONFIRMADA".equals(c.getResultado()));
        boolean objetado = objeciones.existsByProcesoIdAndBeneficiarioIdAndEstado(p.getId(), b.getId(), "ABIERTA");
        String benefactor = b.isCorreoVerificado() || dni ? p.getPropietario().getNombreCompleto() : null;
        List<EntregaVista> ent = new ArrayList<>();
        List<MensajeVista> msj = new ArrayList<>();
        List<OrientacionVista> ori = new ArrayList<>();
        List<CajaService.CajaParaAbrir> cjs = new ArrayList<>();
        if (LiberacionService.LIBERADO.equals(p.getEstado())) {
            for (Entrega e : entregas.findByProcesoIdAndBeneficiarioId(p.getId(), b.getId())) {
                ActivoDigital a = e.getActivo();
                boolean autorizada = "AUTORIZADA".equals(e.getEstado());
                if (autorizada && e.getFechaAcceso() == null) {
                    e.setFechaAcceso(LocalDateTime.now());
                }
                String detalle = null;
                if (autorizada) {
                    detalle = a.getEntidad() != null ? a.getEntidad().getNombre() : null;
                    String t = tarjetas.findById(a.getId()).map(x -> "tarjeta terminada en " + x.getUltimos4()).orElse(null);
                    detalle = detalle == null ? t : (t == null ? detalle : detalle + " · " + t);
                }
                ent.add(new EntregaVista(a.getNombre(), a.getTipo().getNombre(), e.getEstado(), detalle,
                        autorizada ? cifrado.descifrar(a.getDescripcion()) : null,
                        autorizada ? cifrado.descifrar(a.getIndicacionesCifradas()) : null));
                orientaciones.findByProcesoId(p.getId()).stream().filter(o -> o.getActivo().getId().equals(a.getId()))
                        .forEach(o -> ori.add(new OrientacionVista(a.getNombre(), o.getEntidadReferencial(),
                                o.getGuia().getTema(), o.getGuia().getContenido())));
            }
            if (confirmado) {
                for (MensajePostumo m : mensajes.paraHeredero(p.getPropietario().getId(), b.getId())) {
                    msj.add(new MensajeVista(m.getTitulo(), cifrado.descifrar(m.getContenidoCifrado()), m.getFechaRegistro()));
                }
                cjs.addAll(cajas.paraHeredero(b));
            }
        }
        return new Solicitud(p, b, benefactor, dni, selfie, confirmado, objetado,
                confirmaciones.herederosQueConfirmaron(p.getId()), filas.size(), ent, msj, ori, cjs);
    }

    // ---------- Verificación en tres capas: correo (código), DNI y selfie ----------

    public String validarDni(String correo, Integer idProceso, Integer idBeneficiario, String dni) {
        Beneficiario b = participante(correo, idProceso, idBeneficiario);
        if (dni == null || !dni.matches("\\d{8}")) {
            throw new ReglaNegocioException("El DNI debe tener 8 dígitos");
        }
        if (!dni.equals(b.getDni())) {
            throw new ReglaNegocioException("El DNI no coincide con el registrado");
        }
        VerificacionBeneficiario v = verificacion(idProceso, b);
        v.setDniValidado(true);
        v.setFechaDni(LocalDateTime.now());
        verificaciones.save(v);
        b.setCorreoVerificado(true);
        auditoria.registrarSistema("VALIDAR_DNI", "beneficiario", b.getId(), "El heredero " + b.getCorreo() + " validó su DNI");
        return "****" + dni.substring(4);
    }

    public void guardarSelfie(String correo, Integer idProceso, Integer idBeneficiario, String imagen, boolean consentimiento) {
        Beneficiario b = participante(correo, idProceso, idBeneficiario);
        if (!consentimiento) {
            throw new ReglaNegocioException("Debes aceptar el tratamiento de tu foto para continuar");
        }
        if (imagen == null || !imagen.startsWith("data:image/jpeg;base64,") || imagen.length() > 400_000) {
            throw new ReglaNegocioException("La foto no es válida: tómala de nuevo");
        }
        VerificacionBeneficiario v = verificacion(idProceso, b);
        if (!v.isDniValidado()) {
            throw new ReglaNegocioException("Primero valida tu DNI");
        }
        v.setSelfieCifrada(cifrado.cifrar(imagen));
        v.setFechaSelfie(LocalDateTime.now());
        v.setFechaConsentimiento(LocalDateTime.now());
        v.setIpConsentimiento(Web.ip());
        verificaciones.save(v);
        auditoria.registrarSistema("GUARDAR_SELFIE", "beneficiario", b.getId(),
                "El heredero " + b.getCorreo() + " aceptó el tratamiento de su foto (Ley 29733) y la guardó cifrada");
    }

    public void borrarSelfie(String correo, Integer idProceso, Integer idBeneficiario) {
        Beneficiario b = participante(correo, idProceso, idBeneficiario);
        VerificacionBeneficiario v = verificaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId())
                .filter(x -> x.getSelfieCifrada() != null)
                .orElseThrow(() -> new ReglaNegocioException("No hay ninguna foto guardada"));
        v.setSelfieCifrada(null);
        v.setFechaSelfie(null);
        v.setFechaConsentimiento(null);
        v.setIpConsentimiento(null);
        ProcesoLiberacion p = v.getProceso();
        for (ConfirmacionBeneficiario c : confirmaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId())) {
            if ("CONFIRMADA".equals(c.getResultado())) {
                c.setResultado("PENDIENTE");
                c.setFecha(null);
            }
        }
        auditoria.registrarSistema("RETIRAR_CONSENTIMIENTO", "beneficiario", b.getId(),
                "El heredero " + b.getCorreo() + " retiró su consentimiento y se borró su foto");
        confirmaciones.flush();
        liberacion.reevaluar(p, false);
    }

    public void confirmar(String correo, Integer idProceso, Integer idBeneficiario) {
        Beneficiario b = participante(correo, idProceso, idBeneficiario);
        VerificacionBeneficiario v = verificaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId()).orElse(null);
        if (v == null || !v.isDniValidado() || v.getSelfieCifrada() == null) {
            throw new ReglaNegocioException("Completa las tres verificaciones primero");
        }
        if (objeciones.existsByProcesoIdAndBeneficiarioIdAndEstado(idProceso, b.getId(), "ABIERTA")) {
            throw new ReglaNegocioException("Tienes una objeción abierta: no puedes confirmar hasta que se resuelva");
        }
        for (ConfirmacionBeneficiario c : confirmaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId())) {
            c.setResultado("CONFIRMADA");
            c.setFecha(LocalDateTime.now());
        }
        confirmaciones.flush();
        auditoria.registrarSistema("CONFIRMAR_PARTICIPACION", "proceso_liberacion", idProceso,
                "El heredero " + b.getCorreo() + " confirmó su participación");
        liberacion.reevaluar(v.getProceso(), true);
    }

    public void objetar(String correo, Integer idProceso, Integer idBeneficiario, String motivo) {
        Beneficiario b = participante(correo, idProceso, idBeneficiario);
        String m = motivo == null ? "" : motivo.trim();
        if (m.length() < 10 || m.length() > 300) {
            throw new ReglaNegocioException("Explica el motivo de tu objeción (entre 10 y 300 caracteres)");
        }
        ProcesoLiberacion p = confirmaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId()).get(0).getProceso();
        Objecion o = new Objecion();
        o.setProceso(p);
        o.setBeneficiario(b);
        o.setMotivo(m);
        objeciones.save(o);
        for (ConfirmacionBeneficiario c : confirmaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId())) {
            c.setResultado("OBJETADA");
            c.setFecha(LocalDateTime.now());
        }
        confirmaciones.flush();
        auditoria.registrarSistema("PRESENTAR_OBJECION", "objecion", o.getId(), "El heredero " + b.getCorreo() + " presentó una objeción");
        liberacion.reevaluar(p, false);
        notificar.aUsuario(p.getPropietario(), p, "LegadoSeguro: un heredero presentó una objeción", "Hola "
                + p.getPropietario().getNombres() + ", " + b.getNombreCompleto()
                + " presentó una objeción en el proceso de liberación de tu legado. Revísala en Procesos.");
    }

    // ---------- Checklist de documentos ----------

    public Beneficiario herederoVerificado(String correo, Integer idBeneficiario) {
        return herederos(correo).stream().filter(b -> b.getId().equals(idBeneficiario) && b.isCorreoVerificado())
                .findFirst().orElseThrow(() -> new ReglaNegocioException("Heredero no encontrado"));
    }

    public void marcarDocumento(String correo, Integer idBeneficiario, Integer idRequisito, boolean entregado) {
        Beneficiario b = herederoVerificado(correo, idBeneficiario);
        documentos.marcar(b, idRequisito, entregado);
        auditoria.registrarSistema("MARCAR_DOCUMENTO_HEREDERO", "documento_heredero", idRequisito,
                "El heredero " + b.getCorreo() + " marcó un documento como " + (entregado ? "entregado" : "pendiente"));
    }

    public static final String ASUNTO_LISTOS = "Avisaste que tus documentos están listos";

    public void avisarDocumentosListos(String correo, Integer idBeneficiario) {
        Beneficiario b = herederoVerificado(correo, idBeneficiario);
        if (!documentos.documentosListos(b)) {
            throw new ReglaNegocioException("Marca primero todos los documentos obligatorios");
        }
        notificar.aUsuario(b.getPropietario(), null, b.getNombreCompleto() + " ya tiene sus documentos listos",
                "Tu heredero " + b.getNombreCompleto() + " avisó que ya reunió los documentos que le pediste. No tienes que hacer nada.");
        notificar.aHeredero(b, null, ASUNTO_LISTOS, "Constancia: avisaste a " + b.getPropietario().getNombreCompleto()
                + " que ya reuniste tus documentos.");
        auditoria.registrarSistema("AVISO_DOCUMENTOS_LISTOS", "beneficiario", b.getId(),
                "El heredero " + b.getCorreo() + " avisó que sus documentos están listos");
    }

    @Transactional(readOnly = true)
    public Optional<LocalDateTime> avisoEnviado(Beneficiario b) {
        return notificacionesRepo.ultimaConAsunto(b.getId(), ASUNTO_LISTOS);
    }

    // ---------- Auxiliares ----------

    /** El heredero debe ser del correo de la sesión, estar en el proceso y el proceso debe seguir abierto. */
    private Beneficiario participante(String correo, Integer idProceso, Integer idBeneficiario) {
        Beneficiario b = herederos(correo).stream().filter(x -> x.getId().equals(idBeneficiario)).findFirst()
                .orElseThrow(() -> new ReglaNegocioException("Solicitud no encontrada"));
        List<ConfirmacionBeneficiario> filas = confirmaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId());
        if (filas.isEmpty()) {
            throw new ReglaNegocioException("Solicitud no encontrada");
        }
        ProcesoLiberacion p = filas.get(0).getProceso();
        if (!LiberacionService.abierto(p) || LiberacionService.CANCELADO.equals(p.getEstado())) {
            throw new ReglaNegocioException("Esta solicitud ya terminó");
        }
        return b;
    }

    private VerificacionBeneficiario verificacion(Integer idProceso, Beneficiario b) {
        return verificaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId()).orElseGet(() -> {
            VerificacionBeneficiario v = new VerificacionBeneficiario();
            v.setProceso(confirmaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId()).get(0).getProceso());
            v.setBeneficiario(b);
            return v;
        });
    }
}
