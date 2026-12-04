package com.legadoseguro.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "validacion_externa")
@Getter
@Setter
@NoArgsConstructor
public class ValidacionExterna {
    @Id

    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_validacion")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_proceso", nullable = false)
    private ProcesoLiberacion proceso;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_validador", nullable = false)
    private ValidadorExterno validador;

    @Column(name = "resultado", nullable = false, length = 20)
    private String resultado = "PENDIENTE";

    @Column(name = "fecha")
    private LocalDateTime fecha;

    @Column(name = "observacion", length = 300)
    private String observacion;
}
