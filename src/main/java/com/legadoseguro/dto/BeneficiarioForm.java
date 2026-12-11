package com.legadoseguro.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** Formulario de heredero (crear y editar; el DNI no se edita). */
@Getter
@Setter
public class BeneficiarioForm {

    public static final List<String> PARENTESCOS = List.of("Hijo/a", "Esposo/a", "Padre", "Madre", "Hermano/a", "Otro");

    @NotBlank(message = "Los nombres son obligatorios")
    @Size(max = 100)
    private String nombres;

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 100)
    private String apellidos;

    @NotBlank(message = "Ingresa el DNI del heredero")
    @Pattern(regexp = "\\d{8}", message = "El DNI debe tener 8 dígitos")
    private String dni;

    @NotBlank(message = "Ingresa un correo válido")
    @Email(message = "Ingresa un correo válido")
    @Size(max = 150)
    private String correo;

    @NotBlank(message = "Ingresa el celular del heredero")
    @Pattern(regexp = "\\d{9}", message = "El celular debe tener 9 dígitos")
    private String telefono;

    @NotBlank(message = "Elige el parentesco")
    private String parentesco;

    /** Código de 6 dígitos que el heredero le dicta al propietario (opcional). */
    @Pattern(regexp = "^$|\\d{6}", message = "El código debe tener 6 dígitos")
    private String codigo;

    private List<Integer> activos = new ArrayList<>();
}
