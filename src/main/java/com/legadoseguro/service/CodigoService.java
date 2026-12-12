package com.legadoseguro.service;

import com.legadoseguro.dao.CodigoVerificacionRepository;
import com.legadoseguro.model.CodigoVerificacion;
import com.legadoseguro.model.Usuario;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Códigos de 6 dígitos (REGISTRO, RECUPERACION, HEREDERO, PORTAL, VALIDADOR).
 * Se guarda solo el hash BCrypt; vencen en 10 minutos; máximo 5 intentos; un solo uso.
 */
@Service
public class CodigoService {

    public static final int MINUTOS = 10;
    public static final int MAX_INTENTOS = 5;

    private final CodigoVerificacionRepository repo;
    private final PasswordEncoder encoder;
    private final CorreoService correo;
    private final SecureRandom azar = new SecureRandom();

    public CodigoService(CodigoVerificacionRepository repo, PasswordEncoder encoder, CorreoService correo) {
        this.repo = repo;
        this.encoder = encoder;
        this.correo = correo;
    }

    /** Borra los códigos de un registro pendiente antes de eliminarlo (si no, la base de datos no deja borrarlo). */
    @Transactional
    public void borrarDe(Usuario usuario) {
        repo.borrarDeUsuario(usuario);
    }

    /** Genera, guarda y envía un código. Devuelve el código para el modo demostración (sin SMTP). */
    @Transactional
    public String enviar(String proposito, String destino, Usuario usuario, String motivo) {
        String correoDestino = destino.trim().toLowerCase();
        repo.findByPropositoAndDestinoAndUsadoFalse(proposito, correoDestino).forEach(c -> c.setUsado(true));
        String codigo = String.valueOf(100000 + azar.nextInt(900000));
        CodigoVerificacion c = new CodigoVerificacion();
        c.setProposito(proposito);
        c.setDestino(correoDestino);
        c.setUsuario(usuario);
        c.setCodigoHash(encoder.encode(codigo));
        c.setFechaExpiracion(LocalDateTime.now().plusMinutes(MINUTOS));
        repo.save(c);
        correo.enviar(correoDestino, "Tu código de verificación de LegadoSeguro",
                "Hola,\n\n" + motivo + "\n\nTu código es: " + codigo
                        + "\n\nVence en 10 minutos. Si no fuiste tú, ignora este mensaje.\n\nLegadoSeguro");
        return codigo;
    }

    /** Cada intento cuenta, acierte o no; si acierta, el código queda usado. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public boolean validar(String proposito, String destino, String codigo) {
        if (codigo == null || !codigo.matches("\\d{6}")) {
            return false;
        }
        var opt = repo.findFirstByPropositoAndDestinoAndUsadoFalseAndFechaExpiracionAfterOrderByIdDesc(
                proposito, destino.trim().toLowerCase(), LocalDateTime.now());
        if (opt.isEmpty() || opt.get().getIntentos() >= MAX_INTENTOS) {
            return false;
        }
        CodigoVerificacion c = opt.get();
        c.setIntentos(c.getIntentos() + 1);
        repo.saveAndFlush(c);
        if (!encoder.matches(codigo, c.getCodigoHash())) {
            return false;
        }
        return repo.marcarUsado(c.getId()) == 1;
    }

    public boolean correoConfigurado() {
        return correo.configurado();
    }
}
