package com.legadoseguro.service;

import com.legadoseguro.dao.ActivoBeneficiarioRepository;
import com.legadoseguro.dao.ActivoDigitalRepository;
import com.legadoseguro.dao.BeneficiarioRepository;
import com.legadoseguro.dao.DetalleTarjetaRepository;
import com.legadoseguro.dao.EntidadFinancieraRepository;
import com.legadoseguro.dao.HistorialMontoRepository;
import com.legadoseguro.dao.ProcesoActivoRepository;
import com.legadoseguro.dao.TipoActivoRepository;
import com.legadoseguro.dto.ActivoForm;
import com.legadoseguro.model.*;
import com.legadoseguro.util.Cifrado;
import com.legadoseguro.util.Web;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M2 — Activos digitales: alta, edición, baja lógica, herederos por activo, montos cifrados e historial. */
@Service
@Transactional
public class ActivoService {

    /** Lo que muestra la lista de activos, ya descifrado. */
    public record ActivoVista(Integer id, String nombre, String descripcion, String tipo, String sensibilidad,
            String entidad, boolean registrarMonto, String moneda, BigDecimal monto, String indicaciones,
            String tarjeta, List<String> herederos) {
        public boolean financiero() {
            return "FINANCIERA".equals(sensibilidad);
        }
    }

    public record MovimientoMonto(LocalDateTime fecha, BigDecimal monto, String moneda, String usuario) {
    }

    private final ActivoDigitalRepository activos;
    private final TipoActivoRepository tipos;
    private final EntidadFinancieraRepository entidades;
    private final BeneficiarioRepository beneficiarios;
    private final ActivoBeneficiarioRepository asignaciones;
    private final HistorialMontoRepository historial;
    private final DetalleTarjetaRepository tarjetas;
    private final ProcesoActivoRepository procesoActivos;
    private final AuditoriaService auditoria;
    private final Cifrado cifrado;

    public ActivoService(ActivoDigitalRepository activos, TipoActivoRepository tipos, EntidadFinancieraRepository entidades,
            BeneficiarioRepository beneficiarios, ActivoBeneficiarioRepository asignaciones, HistorialMontoRepository historial,
            DetalleTarjetaRepository tarjetas, ProcesoActivoRepository procesoActivos, AuditoriaService auditoria,
            Cifrado cifrado) {
        this.activos = activos;
        this.tipos = tipos;
        this.entidades = entidades;
        this.beneficiarios = beneficiarios;
        this.asignaciones = asignaciones;
        this.historial = historial;
        this.tarjetas = tarjetas;
        this.procesoActivos = procesoActivos;
        this.auditoria = auditoria;
        this.cifrado = cifrado;
    }

    // ---------- Consultas ----------

    @Transactional(readOnly = true)
    public List<ActivoVista> listar(Usuario u) {
        return activos.findByUsuarioIdAndEstadoOrderByIdAsc(u.getId(), "ACTIVO").stream().map(this::vista).toList();
    }

    public ActivoVista vista(ActivoDigital a) {
        String tarjeta = tarjetas.findById(a.getId()).map(t -> "Terminada en " + t.getUltimos4()
                + (t.getDiaPago() != null ? " · pago el día " + t.getDiaPago() : "")
                + (t.getDiaCierre() != null ? " · cierre el día " + t.getDiaCierre() : "")).orElse(null);
        List<String> herederos = asignaciones.herederosDelActivo(a.getId()).stream()
                .map(ab -> ab.getBeneficiario().getNombreCompleto()).toList();
        return new ActivoVista(a.getId(), a.getNombre(), cifrado.descifrar(a.getDescripcion()), a.getTipo().getNombre(),
                a.getTipo().getCategoriaSensibilidad(), a.getEntidad() != null ? a.getEntidad().getNombre() : null,
                a.isRegistrarMonto(), a.getMoneda(), montoDe(a), cifrado.descifrar(a.getIndicacionesCifradas()),
                tarjeta, herederos);
    }

    public BigDecimal montoDe(ActivoDigital a) {
        if (a.getMontoCifrado() != null) {
            return new BigDecimal(cifrado.descifrar(a.getMontoCifrado()));
        }
        return a.getMonto();
    }

    @Transactional(readOnly = true)
    public ActivoForm formulario(Usuario u, Integer id) {
        ActivoDigital a = propio(u, id);
        ActivoForm f = new ActivoForm();
        f.setNombre(a.getNombre());
        f.setDescripcion(cifrado.descifrar(a.getDescripcion()));
        f.setIdTipo(a.getTipo().getId());
        f.setIdEntidad(a.getEntidad() != null ? a.getEntidad().getId() : null);
        f.setRegistrarMonto(a.isRegistrarMonto());
        f.setMoneda(a.getMoneda());
        f.setMonto(montoDe(a));
        f.setIndicaciones(cifrado.descifrar(a.getIndicacionesCifradas()));
        tarjetas.findById(a.getId()).ifPresent(t -> {
            f.setUltimos4(t.getUltimos4());
            f.setDiaPago(t.getDiaPago() == null ? null : t.getDiaPago().intValue());
            f.setDiaCierre(t.getDiaCierre() == null ? null : t.getDiaCierre().intValue());
        });
        f.setBeneficiarios(asignaciones.herederosDelActivo(a.getId()).stream().map(ab -> ab.getBeneficiario().getId()).toList());
        return f;
    }

    @Transactional(readOnly = true)
    public List<MovimientoMonto> historial(Usuario u, Integer id) {
        ActivoDigital a = activos.findByIdAndUsuarioId(id, u.getId())
                .orElseThrow(() -> new ReglaNegocioException("Activo no encontrado"));
        return historial.findByActivoIdOrderByFechaDescIdDesc(a.getId()).stream().map(h -> new MovimientoMonto(
                h.getFecha(),
                h.getMontoCifrado() != null ? new BigDecimal(cifrado.descifrar(h.getMontoCifrado())) : h.getMonto(),
                h.getMoneda(), h.getUsuario() != null ? h.getUsuario().getNombreCompleto() : "Sistema")).toList();
    }

    @Transactional(readOnly = true)
    public String nombre(Usuario u, Integer id) {
        return activos.findByIdAndUsuarioId(id, u.getId()).map(ActivoDigital::getNombre)
                .orElseThrow(() -> new ReglaNegocioException("Activo no encontrado"));
    }

    // ---------- Altas y cambios ----------

    public Integer crear(Usuario u, ActivoForm f) {
        ActivoDigital a = new ActivoDigital();
        a.setUsuario(u);
        aplicar(u, a, f);
        activos.save(a);
        guardarTarjeta(a, f);
        reemplazarHerederos(u, a, f.getBeneficiarios());
        if (a.isRegistrarMonto()) {
            agregarHistorial(a, f.getMonto(), f.getMoneda(), u);
        }
        auditoria.registrar(u, "NUEVO_ACTIVO", "activo_digital", a.getId(), "Nuevo activo digital registrado: " + a.getNombre());
        return a.getId();
    }

    public void editar(Usuario u, Integer id, ActivoForm f) {
        ActivoDigital a = propio(u, id);
        boolean antesRegistraba = a.isRegistrarMonto();
        BigDecimal montoAntes = montoDe(a);
        String monedaAntes = a.getMoneda();
        aplicar(u, a, f);
        guardarTarjeta(a, f);
        reemplazarHerederos(u, a, f.getBeneficiarios());
        if (a.isRegistrarMonto()) {
            boolean cambio = !antesRegistraba || montoAntes == null || montoAntes.compareTo(f.getMonto()) != 0
                    || !Objects.equals(monedaAntes, f.getMoneda());
            if (cambio) {
                agregarHistorial(a, f.getMonto(), f.getMoneda(), u);
            }
        } else {
            historial.borrarDelActivo(a.getId());
        }
        auditoria.registrar(u, "EDITAR_ACTIVO", "activo_digital", a.getId(), "Activo editado: " + a.getNombre());
    }

    public void eliminar(Usuario u, Integer id) {
        ActivoDigital a = propio(u, id);
        if (procesoActivos.enProcesoAbierto(a.getId())) {
            throw new ReglaNegocioException("El activo está en un proceso de liberación abierto. Cancela el proceso primero.");
        }
        a.setEstado("INACTIVO");
        auditoria.registrar(u, "ELIMINAR_ACTIVO", "activo_digital", a.getId(), "Activo eliminado: " + a.getNombre());
    }

    public EntidadFinanciera crearEntidad(Usuario u, String nombre) {
        String n = StringUtils.normalizeSpace(nombre);
        if (n == null || n.length() < 2 || n.length() > 100) {
            throw new ReglaNegocioException("Escribe el nombre del banco (entre 2 y 100 caracteres)");
        }
        if (entidades.existsByNombreIgnoreCase(n)) {
            throw new ReglaNegocioException("Ese banco ya existe en la lista");
        }
        EntidadFinanciera e = new EntidadFinanciera();
        e.setNombre(n);
        e.setCreador(u);
        return entidades.save(e);
    }

    // ---------- Reglas ----------

    private void aplicar(Usuario u, ActivoDigital a, ActivoForm f) {
        TipoActivo tipo = tipos.findById(f.getIdTipo())
                .orElseThrow(() -> new ReglaNegocioException("El tipo de activo no existe"));
        boolean conTarjeta = StringUtils.isNotBlank(f.getUltimos4());
        if (tipo.isEsTarjeta() && !conTarjeta) {
            throw new ReglaNegocioException("Indica los datos de la tarjeta (4 últimos dígitos)");
        }
        if (!tipo.isEsTarjeta()) {
            f.setUltimos4(null);
            f.setDiaPago(null);
            f.setDiaCierre(null);
        }
        if (tipo.isEsCredito() && f.getDiaPago() == null) {
            throw new ReglaNegocioException("Indica el día de pago");
        }
        if (tipo.isEsCredito() && f.getDiaCierre() == null) {
            throw new ReglaNegocioException("Indica el día de cierre de facturación");
        }
        EntidadFinanciera entidad = null;
        if (f.getIdEntidad() != null) {
            entidad = entidades.visiblesPara(u.getId()).stream().filter(e -> e.getId().equals(f.getIdEntidad()))
                    .findFirst().orElseThrow(() -> new ReglaNegocioException("El banco elegido no existe"));
        } else if (tipo.isRequiereEntidad()) {
            throw new ReglaNegocioException("Elige el banco de la cuenta");
        }
        if (f.isRegistrarMonto()) {
            if (!"PEN".equals(f.getMoneda()) && !"USD".equals(f.getMoneda())) {
                throw new ReglaNegocioException("Elige la moneda (soles o dólares)");
            }
            if (f.getMonto() == null || f.getMonto().signum() < 0) {
                throw new ReglaNegocioException("Ingresa un monto válido (0 o mayor)");
            }
            f.setMonto(f.getMonto().setScale(2, RoundingMode.HALF_UP));
        } else {
            f.setMoneda(null);
            f.setMonto(null);
        }
        a.setNombre(f.getNombre().trim());
        a.setDescripcion(cifrado.cifrar(f.getDescripcion().trim()));
        a.setTipo(tipo);
        a.setEntidad(entidad);
        a.setRegistrarMonto(f.isRegistrarMonto());
        a.setMoneda(f.getMoneda());
        a.setMonto(null); // el monto va solo cifrado
        a.setMontoCifrado(f.getMonto() == null ? null : cifrado.cifrar(f.getMonto().toPlainString()));
        a.setIndicacionesCifradas(StringUtils.isBlank(f.getIndicaciones()) ? null : cifrado.cifrar(f.getIndicaciones().trim()));
    }

    private void guardarTarjeta(ActivoDigital a, ActivoForm f) {
        if (StringUtils.isBlank(f.getUltimos4())) {
            tarjetas.findById(a.getId()).ifPresent(tarjetas::delete);
            return;
        }
        DetalleTarjeta t = tarjetas.findById(a.getId()).orElseGet(() -> {
            DetalleTarjeta n = new DetalleTarjeta();
            n.setActivo(a);
            return n;
        });
        t.setUltimos4(f.getUltimos4());
        t.setDiaPago(f.getDiaPago() == null ? null : f.getDiaPago().shortValue());
        t.setDiaCierre(f.getDiaCierre() == null ? null : f.getDiaCierre().shortValue());
        tarjetas.save(t);
    }

    /** Reemplaza los herederos del activo; la prioridad sigue el orden recibido. */
    private void reemplazarHerederos(Usuario u, ActivoDigital a, List<Integer> ids) {
        List<Integer> unicos = new ArrayList<>(new LinkedHashSet<>(ids == null ? List.of() : ids));
        List<Beneficiario> lista = new ArrayList<>();
        for (Integer idB : unicos) {
            lista.add(beneficiarios.findByIdAndPropietarioIdAndEstado(idB, u.getId(), "ACTIVO")
                    .orElseThrow(() -> new ReglaNegocioException("Alguno de los herederos no existe")));
        }
        asignaciones.borrarDelActivo(a.getId());
        asignaciones.flush();
        int prioridad = 1;
        for (Beneficiario b : lista) {
            ActivoBeneficiario ab = new ActivoBeneficiario();
            ab.setActivo(a);
            ab.setBeneficiario(b);
            ab.setPrioridad(prioridad++);
            asignaciones.save(ab);
        }
    }

    private void agregarHistorial(ActivoDigital a, BigDecimal monto, String moneda, Usuario u) {
        HistorialMonto h = new HistorialMonto();
        h.setActivo(a);
        h.setMontoCifrado(cifrado.cifrar(monto.toPlainString()));
        h.setMoneda(moneda);
        h.setUsuario(u);
        h.setIpOrigen(Web.ip());
        historial.save(h);
    }

    private ActivoDigital propio(Usuario u, Integer id) {
        return activos.findByIdAndUsuarioId(id, u.getId()).filter(a -> "ACTIVO".equals(a.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("Activo no encontrado"));
    }
}
