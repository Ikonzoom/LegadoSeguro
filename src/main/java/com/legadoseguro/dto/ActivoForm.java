package com.legadoseguro.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** Formulario de activo digital (crear y editar). */
@Getter
@Setter
public class ActivoForm {

    @NotBlank(message = "El nombre es obligatorio (máximo 150 caracteres)")
    @Size(max = 150, message = "El nombre es obligatorio (máximo 150 caracteres)")
    private String nombre;

    @NotBlank(message = "La descripción es obligatoria (máximo 300 caracteres)")
    @Size(max = 300, message = "La descripción es obligatoria (máximo 300 caracteres)")
    private String descripcion;

    @NotNull(message = "Elige el tipo de activo")
    private Integer idTipo;

    private Integer idEntidad;

    private boolean registrarMonto;

    private String moneda;

    @DecimalMin(value = "0", message = "Ingresa un monto válido (0 o mayor)")
    @DecimalMax(value = "999999999999.99", message = "Ingresa un monto válido (0 o mayor)")
    private BigDecimal monto;

    @Pattern(regexp = "^$|\\d{4}", message = "Escribe los 4 últimos dígitos de la tarjeta")
    private String ultimos4;

    @Min(value = 1, message = "Los días de pago y de cierre deben estar entre 1 y 31")
    @Max(value = 31, message = "Los días de pago y de cierre deben estar entre 1 y 31")
    private Integer diaPago;

    @Min(value = 1, message = "Los días de pago y de cierre deben estar entre 1 y 31")
    @Max(value = 31, message = "Los días de pago y de cierre deben estar entre 1 y 31")
    private Integer diaCierre;

    @Size(max = 1000, message = "Las indicaciones no son válidas (máximo 1000 caracteres)")
    private String indicaciones;

    private List<Integer> beneficiarios = new ArrayList<>();
}
