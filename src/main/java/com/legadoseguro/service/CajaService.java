package com.legadoseguro.service;

import com.legadoseguro.dao.BeneficiarioRepository;
import com.legadoseguro.dao.CajaCifradaRepository;
import com.legadoseguro.dao.ParteLlaveRepository;
import com.legadoseguro.model.Beneficiario;
import com.legadoseguro.model.CajaCifrada;
import com.legadoseguro.model.ParteLlave;
import com.legadoseguro.model.Usuario;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Caja con llave compartida (Shamir k de N). El propietario cifra el secreto EN SU NAVEGADOR con AES-GCM y reparte
 * la llave entre sus herederos. El servidor guarda solo el texto cifrado y la huella SHA-256 de cada parte:
 * nunca la llave ni las partes, así que nadie (ni el sistema) puede abrir la caja sin k herederos.
 */
@Service
@Transactional
public class CajaService {

    public static final int MAX_CAJAS = 5;

    public record Parte(Integer idBeneficiario, String huella) {
    }

    public record DatosCaja(String titulo, String contenido, String iv, int minimo, List<Parte> partes) {
    }

    public record CajaVista(Integer id, String titulo, int minimo, int total, List<String> herederos) {
    }

    public record CajaParaAbrir(Integer id, String titulo, String contenido, String iv, int minimo, int total,
            List<String> huellas, List<String> herederos) {
    }

    private final CajaCifradaRepository cajas;
    private final ParteLlaveRepository partes;
    private final BeneficiarioRepository beneficiarios;
    private final AuditoriaService auditoria;

    public CajaService(CajaCifradaRepository cajas, ParteLlaveRepository partes, BeneficiarioRepository beneficiarios,
            AuditoriaService auditoria) {
        this.cajas = cajas;
        this.partes = partes;
        this.beneficiarios = beneficiarios;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public List<CajaVista> listar(Usuario u) {
        return cajas.findByUsuarioIdOrderByFechaRegistroDesc(u.getId()).stream().map(c -> new CajaVista(c.getId(), c.getTitulo(),
                c.getMinimoPartes(), c.getTotalPartes(),
                partes.findByCajaId(c.getId()).stream().map(p -> p.getBeneficiario().getNombreCompleto()).sorted().toList())).toList();
    }

    public Integer crear(Usuario u, DatosCaja d) {
        String titulo = d.titulo() == null ? "" : d.titulo().trim();
        if (titulo.isEmpty() || titulo.length() > 100) {
            throw new ReglaNegocioException("Escribe un título (máximo 100 caracteres)");
        }
        if (d.contenido() == null || d.contenido().isBlank() || d.contenido().length() > 20_000
                || d.iv() == null || !d.iv().matches("[A-Za-z0-9+/=]{16}")) {
            throw new ReglaNegocioException("La caja cifrada no es válida");
        }
        int total = d.partes() == null ? 0 : d.partes().size();
        if (total < 2 || total > 10 || d.minimo() < 2 || d.minimo() > total) {
            throw new ReglaNegocioException("Elige entre 2 y 10 herederos, y cuántos deben juntarse (mínimo 2)");
        }
        if (cajas.countByUsuarioId(u.getId()) >= MAX_CAJAS) {
            throw new ReglaNegocioException("Puedes tener hasta " + MAX_CAJAS + " cajas cifradas");
        }
        CajaCifrada c = new CajaCifrada();
        c.setUsuario(u);
        c.setTitulo(titulo);
        c.setContenido(d.contenido());
        c.setIv(d.iv());
        c.setMinimoPartes(d.minimo());
        c.setTotalPartes(total);
        cajas.save(c);
        for (Parte p : d.partes()) {
            Beneficiario b = beneficiarios.findByIdAndPropietarioIdAndEstado(p.idBeneficiario(), u.getId(), "ACTIVO")
                    .orElseThrow(() -> new ReglaNegocioException("Todas las partes deben ser para herederos tuyos"));
            if (p.huella() == null || !p.huella().matches("[0-9a-f]{64}")) {
                throw new ReglaNegocioException("La huella de una parte no es válida");
            }
            ParteLlave pl = new ParteLlave();
            pl.setCaja(c);
            pl.setBeneficiario(b);
            pl.setHuella(p.huella());
            partes.save(pl);
        }
        auditoria.registrar(u, "CREAR_CAJA", "caja_cifrada", c.getId(),
                "Caja cifrada \"" + titulo + "\": se abre con " + d.minimo() + " de " + total + " partes");
        return c.getId();
    }

    public void eliminar(Usuario u, Integer id) {
        CajaCifrada c = cajas.findById(id).filter(x -> x.getUsuario().getId().equals(u.getId()))
                .orElseThrow(() -> new ReglaNegocioException("La caja no existe"));
        partes.borrarDeLaCaja(c.getId());
        cajas.delete(c);
        auditoria.registrar(u, "ELIMINAR_CAJA", "caja_cifrada", id, "Caja cifrada eliminada: " + c.getTitulo());
    }

    /** Para el heredero (legado liberado y heredero confirmado): las cajas en las que recibió una parte. */
    @Transactional(readOnly = true)
    public List<CajaParaAbrir> paraHeredero(Beneficiario b) {
        return partes.findByBeneficiarioId(b.getId()).stream().map(ParteLlave::getCaja).map(c -> {
            List<ParteLlave> todas = partes.findByCajaId(c.getId());
            return new CajaParaAbrir(c.getId(), c.getTitulo(), c.getContenido(), c.getIv(), c.getMinimoPartes(),
                    c.getTotalPartes(), todas.stream().map(ParteLlave::getHuella).toList(),
                    todas.stream().map(p -> p.getBeneficiario().getNombres()).sorted().toList());
        }).toList();
    }
}
