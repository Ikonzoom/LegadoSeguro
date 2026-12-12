package com.legadoseguro.service;

import com.legadoseguro.dao.ActivoBeneficiarioRepository;
import com.legadoseguro.dao.ActivoDigitalRepository;
import com.legadoseguro.dao.BeneficiarioRepository;
import com.legadoseguro.dao.ConfirmacionBeneficiarioRepository;
import com.legadoseguro.dto.BeneficiarioForm;
import com.legadoseguro.model.ActivoBeneficiario;
import com.legadoseguro.model.ActivoDigital;
import com.legadoseguro.model.Beneficiario;
import com.legadoseguro.model.Usuario;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M3 — Herederos: designación (con verificación opcional por código), activos asignados y baja lógica. */
@Service
@Transactional
public class BeneficiarioService {

    public record HerederoVista(Beneficiario heredero, List<String> activos) {
    }

    private final BeneficiarioRepository beneficiarios;
    private final ActivoDigitalRepository activos;
    private final ActivoBeneficiarioRepository asignaciones;
    private final ConfirmacionBeneficiarioRepository confirmaciones;
    private final PlanService planes;
    private final CodigoService codigos;
    private final AuditoriaService auditoria;

    public BeneficiarioService(BeneficiarioRepository beneficiarios, ActivoDigitalRepository activos,
            ActivoBeneficiarioRepository asignaciones, ConfirmacionBeneficiarioRepository confirmaciones,
            PlanService planes, CodigoService codigos, AuditoriaService auditoria) {
        this.beneficiarios = beneficiarios;
        this.activos = activos;
        this.asignaciones = asignaciones;
        this.confirmaciones = confirmaciones;
        this.planes = planes;
        this.codigos = codigos;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public List<HerederoVista> listar(Usuario u) {
        return activosDe(u).stream().map(b -> new HerederoVista(b,
                asignaciones.activosDelHeredero(b.getId()).stream().map(ab -> ab.getActivo().getNombre()).toList())).toList();
    }

    @Transactional(readOnly = true)
    public List<Beneficiario> activosDe(Usuario u) {
        return beneficiarios.findByPropietarioIdAndEstadoOrderByIdAsc(u.getId(), "ACTIVO");
    }

    @Transactional(readOnly = true)
    public Beneficiario propio(Usuario u, Integer id) {
        return beneficiarios.findByIdAndPropietarioIdAndEstado(id, u.getId(), "ACTIVO")
                .orElseThrow(() -> new ReglaNegocioException("Heredero no encontrado"));
    }

    @Transactional(readOnly = true)
    public BeneficiarioForm formulario(Usuario u, Integer id) {
        Beneficiario b = propio(u, id);
        BeneficiarioForm f = new BeneficiarioForm();
        f.setNombres(b.getNombres());
        f.setApellidos(b.getApellidos());
        f.setDni(b.getDni());
        f.setCorreo(b.getCorreo());
        f.setTelefono(b.getTelefono());
        f.setParentesco(b.getParentesco());
        f.setActivos(asignaciones.activosDelHeredero(b.getId()).stream().map(ab -> ab.getActivo().getId()).toList());
        return f;
    }

    /** Envía al correo del heredero el código que él le dictará al propietario. Devuelve el código (modo demo). */
    public String enviarCodigo(Usuario u, String correo) {
        return enviarCodigo(u, correo, null);
    }

    /** Con {@code idHeredero} (al editar uno propio) no se revisa el cupo del plan: no se agrega un heredero nuevo. */
    public String enviarCodigo(Usuario u, String correo, Integer idHeredero) {
        if (StringUtils.isBlank(correo) || !correo.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new ReglaNegocioException("Escribe un correo válido para el heredero");
        }
        if (idHeredero == null) {
            planes.verificarLimiteHerederos(u.getId());
        } else {
            propio(u, idHeredero); // solo sus propios herederos
        }
        return codigos.enviar("HEREDERO", correo, u, u.getNombreCompleto()
                + " quiere registrarte como heredero en LegadoSeguro. Si estás de acuerdo, entrégale este código.");
    }

    public synchronized Integer crear(Usuario u, BeneficiarioForm f) {
        validarParentesco(f);
        planes.verificarLimiteHerederos(u.getId());
        if (beneficiarios.existsByPropietarioIdAndDniAndEstado(u.getId(), f.getDni(), "ACTIVO")) {
            throw new ReglaNegocioException("Ya registraste un heredero con ese DNI");
        }
        List<ActivoDigital> lista = activosPropios(u, f.getActivos());
        boolean verificado = validarCodigo(f);
        Beneficiario b = new Beneficiario();
        b.setPropietario(u);
        b.setDni(f.getDni());
        aplicar(b, f);
        b.setCorreoVerificado(verificado);
        try {
            beneficiarios.saveAndFlush(b);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // índice único ux_beneficiario_dni_propietario: dos envíos casi simultáneos con el mismo DNI
            throw new ReglaNegocioException("Ya registraste un heredero con ese DNI");
        }
        asignarActivos(u, b, lista);
        auditoria.registrar(u, "NUEVO_HEREDERO", "beneficiario", b.getId(), "Heredero designado: " + b.getNombreCompleto()
                + (verificado ? " (correo verificado)" : " (pendiente de validar)"));
        return b.getId();
    }

    public void editar(Usuario u, Integer id, BeneficiarioForm f) {
        validarParentesco(f);
        Beneficiario b = propio(u, id);
        List<ActivoDigital> lista = activosPropios(u, f.getActivos());
        boolean conCodigo = StringUtils.isNotBlank(f.getCodigo());
        boolean correoCambio = !b.getCorreo().equalsIgnoreCase(f.getCorreo().trim());
        if (conCodigo) {
            b.setCorreoVerificado(validarCodigo(f));
        } else if (correoCambio) {
            b.setCorreoVerificado(false);
        }
        aplicar(b, f);
        asignarActivos(u, b, lista);
        auditoria.registrar(u, "EDITAR_HEREDERO", "beneficiario", b.getId(), "Heredero editado: " + b.getNombreCompleto());
    }

    public void eliminar(Usuario u, Integer id) {
        Beneficiario b = propio(u, id);
        if (confirmaciones.enProcesoAbierto(b.getId())) {
            throw new ReglaNegocioException("El heredero participa en un proceso de liberación abierto. Cancela el proceso primero.");
        }
        b.setEstado("INACTIVO");
        asignaciones.borrarDelHeredero(b.getId());
        auditoria.registrar(u, "ELIMINAR_HEREDERO", "beneficiario", b.getId(), "Heredero eliminado: " + b.getNombreCompleto());
    }

    private void aplicar(Beneficiario b, BeneficiarioForm f) {
        b.setNombres(f.getNombres().trim());
        b.setApellidos(f.getApellidos().trim());
        b.setCorreo(f.getCorreo().trim().toLowerCase());
        b.setTelefono(f.getTelefono());
        b.setParentesco(f.getParentesco());
    }

    private boolean validarCodigo(BeneficiarioForm f) {
        if (StringUtils.isBlank(f.getCodigo())) {
            return false;
        }
        if (!codigos.validar("HEREDERO", f.getCorreo(), f.getCodigo())) {
            throw new ReglaNegocioException("El código es incorrecto o ya venció");
        }
        return true;
    }

    private static void validarParentesco(BeneficiarioForm f) {
        if (!BeneficiarioForm.PARENTESCOS.contains(f.getParentesco())) {
            throw new ReglaNegocioException("Elige el parentesco");
        }
    }

    private List<ActivoDigital> activosPropios(Usuario u, List<Integer> ids) {
        List<ActivoDigital> lista = new ArrayList<>();
        for (Integer id : new LinkedHashSet<>(ids == null ? List.<Integer>of() : ids)) {
            lista.add(activos.findByIdAndUsuarioId(id, u.getId()).filter(a -> "ACTIVO".equals(a.getEstado()))
                    .orElseThrow(() -> new ReglaNegocioException("Alguno de los activos no existe")));
        }
        return lista;
    }

    /** El heredero queda al final de la cola de prioridad de cada activo que recibe. */
    private void asignarActivos(Usuario u, Beneficiario b, List<ActivoDigital> lista) {
        asignaciones.borrarDelHeredero(b.getId());
        asignaciones.flush();
        for (ActivoDigital a : lista) {
            ActivoBeneficiario ab = new ActivoBeneficiario();
            ab.setActivo(a);
            ab.setBeneficiario(b);
            ab.setPrioridad(asignaciones.maxPrioridad(a.getId()) + 1);
            asignaciones.save(ab);
        }
    }
}
