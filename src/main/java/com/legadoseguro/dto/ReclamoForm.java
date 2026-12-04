package com.legadoseguro.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** Hoja del libro de reclamaciones virtual (Código de Protección al Consumidor). */
@Getter
@Setter
public class ReclamoForm {

    @Pattern(regexp = "RECLAMO|QUEJA", message = "Elige si es un reclamo o una queja")
    private String tipo = "RECLAMO";

    @Pattern(regexp = "DNI|CE|PASAPORTE", message = "Elige el tipo de documento")
    private String tipoDocumento = "DNI";

    @NotBlank(message = "Completa el número de documento")
    @Size(max = 15)
    private String documento;

    @NotBlank(message = "Completa tus nombres")
    @Size(max = 100)
    private String nombres;

    @NotBlank(message = "Completa tus apellidos")
    @Size(max = 100)
    private String apellidos;

    @NotBlank(message = "El correo no es válido")
    @Email(message = "El correo no es válido")
    @Size(max = 150)
    private String correo;

    @Pattern(regexp = "^$|\\d{9}", message = "El teléfono debe tener 9 dígitos")
    private String telefono;

    @NotBlank(message = "Completa tu dirección")
    @Size(max = 200)
    private String direccion;

    @DecimalMin(value = "0", message = "El monto reclamado no es válido")
    @DecimalMax(value = "1000000", message = "El monto reclamado no es válido")
    private BigDecimal monto;

    @NotBlank(message = "Describe tu reclamo o queja")
    @Size(max = 2000, message = "Máximo 2000 caracteres")
    private String detalle;

    @NotBlank(message = "Indica qué solicitas")
    @Size(max = 1000, message = "Máximo 1000 caracteres")
    private String pedido;

    @AssertTrue(message = "Debes autorizar el uso de tus datos para atender tu reclamo")
    private boolean autorizaDatos;

    @AssertTrue(message = "El número de documento no es válido")
    public boolean isDocumentoValido() {
        if (documento == null) {
            return true;
        }
        return "DNI".equals(tipoDocumento) ? documento.matches("\\d{8}") : documento.matches("[A-Za-z0-9]{6,15}");
    }
}
