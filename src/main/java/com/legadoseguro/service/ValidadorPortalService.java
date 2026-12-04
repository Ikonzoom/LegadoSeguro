package com.legadoseguro.service;

import com.legadoseguro.dao.EntregaRepository;
import com.legadoseguro.dao.ValidacionExternaRepository;
import com.legadoseguro.dao.ValidadorExternoRepository;
import com.legadoseguro.model.Entrega;
import com.legadoseguro.model.ValidacionExterna;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Portal del validador externo: entra con un código y aprueba o rechaza las entregas financieras. */
@Service
@Transactional
public class ValidadorPortalService {

    public record SolicitudValidacion(ValidacionExterna validacion, List<Entrega> entregasFinancieras) {
    }

    private final ValidadorExternoRepository validadores;
    private final ValidacionExternaRepository validaciones;
    private final EntregaRepository entregas;
    private final CodigoService codigos;
    private final AuditoriaService auditoria;

    public ValidadorPortalService(ValidadorExternoRepository validadores, ValidacionExternaRepository validaciones,
            EntregaRepository entregas, CodigoService codigos, AuditoriaService auditoria) {
        this.validadores = validadores;
        this.validaciones = validaciones;
        this.entregas = entregas;
        this.codigos = codigos;
        this.auditoria = auditoria;
    }

    public String enviarCodigo(String correo) {
        String c = correo == null ? "" : correo.trim().toLowerCase();
        if (!validadores.existsByCorreoIgnoreCaseAndEstado(c, "ACTIVO")) {
            return null;
        }
        return codigos.enviar("VALIDADOR", c, null, "Usa este código para entrar como validador externo en LegadoSeguro.");
    }

    public void entrar(String correo, String codigo) {
        if (!codigos.validar("VALIDADOR", correo, codigo)
                || !validadores.existsByCorreoIgnoreCaseAndEstado(correo.trim(), "ACTIVO")) {
            throw new ReglaNegocioException("El código es incorrecto o ya venció");
        }
        auditoria.registrarSistema("ENTRAR_VALIDADOR", "validador_externo", null, "El validador " + correo.trim().toLowerCase() + " entró a su portal");
    }

    @Transactional(readOnly = true)
    public List<SolicitudValidacion> solicitudes(String correo) {
        return validaciones.delValidador(correo).stream().map(v -> new SolicitudValidacion(v,
                entregas.findByProcesoId(v.getProceso().getId()).stream()
                        .filter(e -> e.getActivo().getTipo().isFinanciero()).toList())).toList();
    }
}
