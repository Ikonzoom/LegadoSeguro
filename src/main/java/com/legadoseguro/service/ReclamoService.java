package com.legadoseguro.service;

import com.legadoseguro.dao.ReclamoRepository;
import com.legadoseguro.dto.ReclamoForm;
import com.legadoseguro.model.Reclamo;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.util.Web;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Libro de reclamaciones virtual: registro público, plazo de 15 días hábiles y respuesta del administrador. */
@Service
@Transactional
public class ReclamoService {

    private final ReclamoRepository reclamos;
    private final CorreoService correo;
    private final AuditoriaService auditoria;

    public ReclamoService(ReclamoRepository reclamos, CorreoService correo, AuditoriaService auditoria) {
        this.reclamos = reclamos;
        this.correo = correo;
        this.auditoria = auditoria;
    }

    public Reclamo registrar(ReclamoForm f) {
        Reclamo r = new Reclamo();
        r.setCodigo("LR-" + Year.now().getValue() + "-" + String.format("%06d", reclamos.count() + 1));
        r.setTipo(f.getTipo());
        r.setTipoDocumento(f.getTipoDocumento());
        r.setDocumento(f.getDocumento().trim());
        r.setNombres(f.getNombres().trim());
        r.setApellidos(f.getApellidos().trim());
        r.setCorreo(f.getCorreo().trim().toLowerCase());
        r.setTelefono(StringUtils.trimToNull(f.getTelefono()));
        r.setDireccion(f.getDireccion().trim());
        r.setMonto(f.getMonto());
        r.setDetalle(f.getDetalle().trim());
        r.setPedido(f.getPedido().trim());
        r.setIpOrigen(Web.ip());
        reclamos.save(r);
        correo.enviar(r.getCorreo(), "Copia de tu hoja de reclamación " + r.getCodigo(), "Registramos tu " + r.getTipo().toLowerCase()
                + " " + r.getCodigo() + ".\n\nDetalle: " + r.getDetalle() + "\n\nPedido: " + r.getPedido()
                + "\n\nTe responderemos en un plazo máximo de 15 días hábiles.");
        return r;
    }

    /** 15 días hábiles (sin sábados ni domingos). */
    public static LocalDateTime fechaLimite(LocalDateTime registro) {
        LocalDateTime f = registro;
        int habiles = 0;
        while (habiles < 15) {
            f = f.plusDays(1);
            if (f.getDayOfWeek() != DayOfWeek.SATURDAY && f.getDayOfWeek() != DayOfWeek.SUNDAY) {
                habiles++;
            }
        }
        return f;
    }

    @Transactional(readOnly = true)
    public List<Reclamo> listar() {
        return reclamos.findAllByOrderByFechaRegistroDesc().stream()
                .sorted((a, b) -> Boolean.compare("RESUELTO".equals(a.getEstado()), "RESUELTO".equals(b.getEstado()))).toList();
    }

    public void enProceso(Usuario admin, Integer id) {
        Reclamo r = reclamos.findById(id).filter(x -> "REGISTRADO".equals(x.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("El reclamo no existe o ya se está atendiendo"));
        r.setEstado("EN_PROCESO");
        auditoria.registrar(admin, "ATENDER_RECLAMO", "reclamo", r.getId(), "Hoja " + r.getCodigo() + " en proceso");
    }

    public void responder(Usuario admin, Integer id, String respuesta) {
        String txt = respuesta == null ? "" : respuesta.trim();
        if (txt.length() < 10 || txt.length() > 2000) {
            throw new ReglaNegocioException("Escribe la respuesta (entre 10 y 2000 caracteres)");
        }
        Reclamo r = reclamos.findById(id).filter(x -> !"RESUELTO".equals(x.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("El reclamo no existe o ya fue respondido"));
        r.setRespuesta(txt);
        r.setEstado("RESUELTO");
        r.setFechaRespuesta(LocalDateTime.now());
        auditoria.registrar(admin, "RESPONDER_RECLAMO", "reclamo", r.getId(), "Hoja " + r.getCodigo() + " respondida");
        correo.enviar(r.getCorreo(), "Respuesta a tu hoja de reclamación " + r.getCodigo(), txt
                + "\n\nSi no estás conforme con la respuesta, puedes acudir al Indecopi.");
    }
}
