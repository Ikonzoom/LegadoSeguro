package com.legadoseguro.service;

import com.legadoseguro.dao.BeneficiarioRepository;
import com.legadoseguro.dao.MensajePostumoRepository;
import com.legadoseguro.model.MensajePostumo;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.util.Cifrado;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Mensajes póstumos: cartas cifradas que se entregan a los herederos al liberarse el legado. */
@Service
@Transactional
public class MensajeService {

    public static final int MAXIMO = 10;
    /** Caracteres del audio en base64 (unos 650 KB: más de un minuto y medio de voz), igual que la versión web. */
    public static final int MAX_AUDIO = 900_000;
    private static final java.util.regex.Pattern AUDIO =
            java.util.regex.Pattern.compile("^data:audio/(webm|ogg|mp4|mpeg)(;codecs=[a-z0-9.]+)?;base64,[A-Za-z0-9+/=]+$");

    private final MensajePostumoRepository mensajes;
    private final BeneficiarioRepository beneficiarios;
    private final AuditoriaService auditoria;
    private final Cifrado cifrado;

    public MensajeService(MensajePostumoRepository mensajes, BeneficiarioRepository beneficiarios, AuditoriaService auditoria,
            Cifrado cifrado) {
        this.mensajes = mensajes;
        this.beneficiarios = beneficiarios;
        this.auditoria = auditoria;
        this.cifrado = cifrado;
    }

    @Transactional(readOnly = true)
    public List<MensajePostumo> listar(Usuario u) {
        return mensajes.findByUsuarioIdOrderByFechaRegistroDesc(u.getId());
    }

    @Transactional(readOnly = true)
    public String leer(Usuario u, Integer id) {
        return cifrado.descifrar(propio(u, id).getContenidoCifrado());
    }

    public void crear(Usuario u, String titulo, String contenido, Integer idBeneficiario) {
        crear(u, "TEXTO", titulo, contenido, idBeneficiario);
    }

    /** Guarda una carta (TEXTO) o un audio grabado en el navegador (AUDIO, como data URL en base64), siempre cifrados. */
    public void crear(Usuario u, String tipo, String titulo, String contenido, Integer idBeneficiario) {
        String t = titulo == null ? "" : titulo.trim();
        String c = contenido == null ? "" : contenido.trim();
        String clase = "AUDIO".equals(tipo) ? "AUDIO" : "TEXTO";
        if (t.isEmpty() || t.length() > 100) {
            throw new ReglaNegocioException("Escribe un título (máximo 100 caracteres)");
        }
        if (clase.equals("AUDIO")) {
            if (!AUDIO.matcher(c).matches() || c.length() > MAX_AUDIO) {
                throw new ReglaNegocioException("El audio no es válido o es demasiado largo (máximo un minuto y medio)");
            }
        } else if (c.length() < 10 || c.length() > 5000) {
            throw new ReglaNegocioException("Escribe la carta (entre 10 y 5000 caracteres)");
        }
        if (mensajes.countByUsuarioId(u.getId()) >= MAXIMO) {
            throw new ReglaNegocioException("Puedes guardar hasta " + MAXIMO + " mensajes");
        }
        MensajePostumo m = new MensajePostumo();
        m.setUsuario(u);
        m.setTitulo(t);
        m.setTipo(clase);
        m.setContenidoCifrado(cifrado.cifrar(c));
        if (idBeneficiario != null) {
            m.setBeneficiario(beneficiarios.findByIdAndPropietarioIdAndEstado(idBeneficiario, u.getId(), "ACTIVO")
                    .orElseThrow(() -> new ReglaNegocioException("El heredero elegido no existe")));
        }
        mensajes.save(m);
        auditoria.registrar(u, "CREAR_MENSAJE", "mensaje_postumo", m.getId(),
                "Mensaje póstumo (" + (clase.equals("AUDIO") ? "audio" : "carta") + ") guardado: " + t);
    }

    public void eliminar(Usuario u, Integer id) {
        MensajePostumo m = propio(u, id);
        mensajes.delete(m);
        auditoria.registrar(u, "ELIMINAR_MENSAJE", "mensaje_postumo", id, "Mensaje póstumo eliminado: " + m.getTitulo());
    }

    private MensajePostumo propio(Usuario u, Integer id) {
        return mensajes.findById(id).filter(m -> m.getUsuario().getId().equals(u.getId()))
                .orElseThrow(() -> new ReglaNegocioException("Mensaje no encontrado"));
    }
}
