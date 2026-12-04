package com.legadoseguro.service;

import com.legadoseguro.dao.AuditoriaRepository;
import com.legadoseguro.model.Auditoria;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.util.Web;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Registro de auditoría: quién hizo qué, sobre qué entidad, cuándo y desde qué IP (RNF-05). */
@Service
public class AuditoriaService {

    private final AuditoriaRepository repo;

    public AuditoriaService(AuditoriaRepository repo) {
        this.repo = repo;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void registrar(Usuario usuario, String accion, String entidad, Integer idEntidad, String descripcion) {
        Auditoria a = new Auditoria();
        a.setUsuario(usuario);
        a.setAccion(accion);
        a.setEntidad(entidad);
        a.setIdEntidad(idEntidad);
        a.setDescripcion(StringUtils.abbreviate(descripcion, 300));
        a.setIpOrigen(Web.ip());
        repo.save(a);
    }

    /** Acción del sistema (monitoreo) o de un heredero/validador sin cuenta: sin usuario. */
    public void registrarSistema(String accion, String entidad, Integer idEntidad, String descripcion) {
        registrar(null, accion, entidad, idEntidad, descripcion);
    }
}
