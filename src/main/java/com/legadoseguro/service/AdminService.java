package com.legadoseguro.service;

import com.legadoseguro.dao.*;
import com.legadoseguro.model.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M10 — Administración: planes, catálogo de documentos y herramientas de demostración del monitoreo. */
@Service
@Transactional
public class AdminService {

    private final PlanRepository planes;
    private final RequisitoDocumentalRepository requisitos;
    private final TipoActivoRepository tipos;
    private final AlertaInactividadRepository alertas;
    private final ProcesoLiberacionRepository procesos;
    private final ReglaLiberacionRepository reglas;
    private final UsuarioRepository usuarios;
    private final ActividadUsuarioRepository actividad;
    private final MonitoreoService monitoreo;
    private final AuditoriaService auditoria;

    public AdminService(PlanRepository planes, RequisitoDocumentalRepository requisitos, TipoActivoRepository tipos,
            AlertaInactividadRepository alertas, ProcesoLiberacionRepository procesos, ReglaLiberacionRepository reglas,
            UsuarioRepository usuarios, ActividadUsuarioRepository actividad, MonitoreoService monitoreo,
            AuditoriaService auditoria) {
        this.planes = planes;
        this.requisitos = requisitos;
        this.tipos = tipos;
        this.alertas = alertas;
        this.procesos = procesos;
        this.reglas = reglas;
        this.usuarios = usuarios;
        this.actividad = actividad;
        this.monitoreo = monitoreo;
        this.auditoria = auditoria;
    }

    // ---------- Planes ----------

    public void guardarPlan(Usuario admin, Integer id, String nombre, String descripcion, BigDecimal precio, Integer limite) {
        String n = StringUtils.normalizeSpace(StringUtils.trimToEmpty(nombre));
        if (n.isEmpty() || n.length() > 50) {
            throw new ReglaNegocioException("El nombre es obligatorio (máximo 50 caracteres)");
        }
        if (precio == null || precio.signum() < 0 || precio.compareTo(new BigDecimal("9999.99")) > 0 || precio.scale() > 2) {
            throw new ReglaNegocioException("El precio debe estar entre 0 y 9999.99, con dos decimales como máximo");
        }
        if (limite != null && (limite < 1 || limite > 100)) {
            throw new ReglaNegocioException("El límite de herederos debe estar entre 1 y 100 (vacío = ilimitado)");
        }
        boolean repetido = planes.findAll().stream().anyMatch(p -> p.getNombre().equalsIgnoreCase(n) && !p.getId().equals(id));
        if (repetido) {
            throw new ReglaNegocioException("Ya existe un plan con ese nombre");
        }
        Plan p;
        if (id == null) {
            if (precio.signum() <= 0) {
                throw new ReglaNegocioException("Un plan nuevo debe tener precio: el plan gratuito ya existe");
            }
            p = new Plan();
            p.setTipo("PREMIUM");
        } else {
            p = planes.findById(id).orElseThrow(() -> new ReglaNegocioException("Plan no encontrado"));
            if ("FREE".equals(p.getTipo()) && precio.signum() != 0) {
                throw new ReglaNegocioException("El plan gratuito debe costar S/ 0.00");
            }
            if (!"FREE".equals(p.getTipo()) && precio.signum() <= 0) {
                throw new ReglaNegocioException("Un plan de pago debe tener un precio mayor a 0");
            }
        }
        p.setNombre(n);
        p.setDescripcion(StringUtils.trimToNull(descripcion));
        p.setPrecio(precio);
        p.setLimiteHerederos(limite);
        planes.save(p);
        auditoria.registrar(admin, id == null ? "CREAR_PLAN" : "EDITAR_PLAN", "plan", p.getId(), "Plan " + n + ": S/ "
                + precio.setScale(2) + ", " + (limite == null ? "herederos ilimitados" : limite + " heredero(s)"));
    }

    public void cambiarEstadoPlan(Usuario admin, Integer id) {
        Plan p = planes.findById(id).orElseThrow(() -> new ReglaNegocioException("Plan no encontrado"));
        if ("FREE".equals(p.getTipo())) {
            throw new ReglaNegocioException("El plan gratuito no se puede desactivar: es el de todos los usuarios sin suscripción");
        }
        p.setEstado("ACTIVO".equals(p.getEstado()) ? "INACTIVO" : "ACTIVO");
        auditoria.registrar(admin, "ACTIVO".equals(p.getEstado()) ? "ACTIVAR_PLAN" : "DESACTIVAR_PLAN", "plan", p.getId(),
                "Plan " + p.getNombre() + ("ACTIVO".equals(p.getEstado()) ? " activado" : " desactivado"));
    }

    // ---------- Catálogo de documentos ----------

    public void guardarRequisito(Usuario admin, Integer id, String nombre, String descripcion, boolean obligatorio,
            List<Integer> idsTipos, String estado) {
        String n = StringUtils.normalizeSpace(StringUtils.trimToEmpty(nombre));
        if (n.isEmpty() || n.length() > 150) {
            throw new ReglaNegocioException("El nombre es obligatorio (máximo 150 caracteres)");
        }
        if (descripcion != null && descripcion.length() > 300) {
            throw new ReglaNegocioException("La descripción no es válida (máximo 300 caracteres)");
        }
        if (id == null ? requisitos.existsByNombreIgnoreCase(n) : requisitos.existsByNombreIgnoreCaseAndIdNot(n, id)) {
            throw new ReglaNegocioException("Ya existe un requisito con ese nombre");
        }
        Set<TipoActivo> set = new HashSet<>();
        for (Integer t : idsTipos == null ? List.<Integer>of() : idsTipos) {
            set.add(tipos.findById(t).orElseThrow(() -> new ReglaNegocioException("Alguno de los tipos de activo no existe")));
        }
        RequisitoDocumental r = id == null ? new RequisitoDocumental()
                : requisitos.findById(id).orElseThrow(() -> new ReglaNegocioException("Requisito no encontrado"));
        r.setNombre(n);
        r.setDescripcion(StringUtils.trimToNull(descripcion));
        r.setObligatorio(obligatorio);
        if (id != null && estado != null) {
            if (!"ACTIVO".equals(estado) && !"INACTIVO".equals(estado)) {
                throw new ReglaNegocioException("Estado no válido");
            }
            r.setEstado(estado);
        }
        r.getTipos().clear();
        r.getTipos().addAll(set);
        requisitos.save(r);
        auditoria.registrar(admin, id == null ? "CREAR_REQUISITO" : "EDITAR_REQUISITO", "requisito_documental", r.getId(),
                "Documento: " + n);
    }

    // ---------- Monitoreo y pruebas ----------

    public MonitoreoService.Resumen ejecutarMonitoreo(Usuario admin) {
        MonitoreoService.Resumen r = monitoreo.ejecutar();
        auditoria.registrar(admin, "EJECUTAR_MONITOREO", null, null, r.toString());
        return r;
    }

    public void adelantarAlerta(Usuario admin, Integer id) {
        AlertaInactividad a = alertas.findById(id).filter(x -> "ENVIADA".equals(x.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("La alerta no existe o ya no está pendiente"));
        a.setFechaLimite(LocalDateTime.now());
        auditoria.registrar(admin, "ADELANTAR_ALERTA", "alerta_inactividad", id, "(prueba) Se venció el plazo de gracia");
    }

    public void adelantarEspera(Usuario admin, Integer id) {
        ProcesoLiberacion p = procesos.findById(id).filter(x -> LiberacionService.EN_ESPERA.equals(x.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("El proceso no está en espera final"));
        p.setFechaEspera(LocalDateTime.now().minusDays(p.getRegla().getDiasPeriodoEspera()));
        auditoria.registrar(admin, "ADELANTAR_ESPERA", "proceso_liberacion", id, "(prueba) Se terminó la espera final");
    }

    /** Envía ya la alerta de inactividad a un usuario con regla activa (para demostrar el flujo sin esperar). */
    public void simularInactividad(Usuario admin, Integer idUsuario) {
        Usuario u = usuarios.findById(idUsuario).orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado"));
        ReglaLiberacion r = reglas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(u.getId(), "ACTIVA")
                .orElseThrow(() -> new ReglaNegocioException("Ese usuario no tiene una regla de liberación activa"));
        if (procesos.existsByPropietarioIdAndFechaFinIsNull(u.getId())) {
            throw new ReglaNegocioException("Ese usuario ya tiene un proceso abierto");
        }
        if (alertas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(u.getId(), "ENVIADA").isPresent()) {
            throw new ReglaNegocioException("Ese usuario ya tiene una alerta pendiente");
        }
        monitoreo.enviarAlerta(u, r, actividad.ultimaActividad(u.getId()).orElse(u.getFechaRegistro()));
        auditoria.registrar(admin, "SIMULAR_INACTIVIDAD", "usuario", u.getId(), "(prueba) Alerta enviada a " + u.getCorreo());
    }

    @Transactional(readOnly = true)
    public List<AlertaInactividad> alertas() {
        return alertas.findAllByOrderByIdDesc();
    }

    @Transactional(readOnly = true)
    public List<ProcesoLiberacion> procesos() {
        return procesos.findAllByOrderByIdDesc();
    }

    @Transactional(readOnly = true)
    public LocalDateTime ultimoAcceso(Integer idUsuario) {
        return actividad.ultimaActividad(idUsuario).orElse(null);
    }
}
