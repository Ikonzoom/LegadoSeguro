package com.legadoseguro.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/** Regla de liberación del propietario (una sola activa). */
@Getter
@Setter
public class ReglaForm {

    @NotNull(message = "Los días de inactividad deben ser un número entre 7 y 3650")
    @Min(value = 7, message = "Los días de inactividad deben ser un número entre 7 y 3650")
    @Max(value = 3650, message = "Los días de inactividad deben ser un número entre 7 y 3650")
    private Integer diasInactividad = 90;

    @NotNull(message = "Los días de gracia deben ser un número entre 1 y 60")
    @Min(value = 1, message = "Los días de gracia deben ser un número entre 1 y 60")
    @Max(value = 60, message = "Los días de gracia deben ser un número entre 1 y 60")
    private Integer diasGracia = 7;

    @NotNull(message = "El período de espera no es válido")
    private Integer diasPeriodoEspera = 15;

    @NotNull(message = "Las confirmaciones mínimas deben ser al menos 1")
    @Min(value = 1, message = "Las confirmaciones mínimas deben ser al menos 1")
    private Integer minConfirmaciones = 1;

    private boolean requiereValidador;
}
