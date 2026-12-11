package com.legadoseguro.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Datos del formulario web de registro (la página {@code /registro}). */
@Getter
@Setter
public class RegistroForm {

    @NotBlank(message = "Ingresa tus nombres")
    @Size(max = 100)
    private String nombres;

    @NotBlank(message = "Ingresa tus apellidos")
    @Size(max = 100)
    private String apellidos;

    @NotBlank(message = "Ingresa tu DNI")
    @Pattern(regexp = "\\d{8}", message = "El DNI debe tener 8 dígitos")
    private String dni;

    @NotBlank(message = "Ingresa tu correo")
    @Email(message = "El correo no es válido")
    @Size(max = 150)
    private String correo;

    @NotBlank(message = "Ingresa tu celular")
    @Pattern(regexp = "\\d{9}", message = "El celular debe tener 9 dígitos")
    private String telefono;

    @NotBlank(message = "Ingresa una contraseña")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
    private String password;

    @NotBlank(message = "Repite la contraseña")
    private String confirmarPassword;

    @AssertTrue(message = "Las contraseñas no coinciden")
    public boolean isPasswordConfirmada() {
        return password == null || password.equals(confirmarPassword);
    }

    public RegistroRequest aSolicitud() {
        return new RegistroRequest(nombres, apellidos, dni, correo, password,
                telefono == null || telefono.isBlank() ? null : telefono);
    }
}
