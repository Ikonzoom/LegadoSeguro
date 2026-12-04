package com.legadoseguro.dto;

import com.legadoseguro.model.Usuario;
import java.time.LocalDateTime;

/** Representación pública del usuario: nunca expone el hash de la contraseña. */
public record UsuarioResponse(
        Integer id,
        String nombres,
        String apellidos,
        String correo,
        String rol,
        String estado,
        LocalDateTime fechaRegistro) {

    public static UsuarioResponse desde(Usuario u) {
        return new UsuarioResponse(u.getId(), u.getNombres(), u.getApellidos(), u.getCorreo(),
                u.getRol().getNombre(), u.getEstado(), u.getFechaRegistro());
    }
}
