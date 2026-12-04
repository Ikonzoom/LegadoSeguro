package com.legadoseguro.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "regla_liberacion")
@Getter
@Setter
@NoArgsConstructor
public class ReglaLiberacion {
    @Id

    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_regla")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "dias_inactividad", nullable = false)
    private int diasInactividad = 90;

    @Column(name = "min_confirmaciones", nullable = false)
    private int minConfirmaciones = 1;

    @Column(name = "dias_periodo_espera", nullable = false)
    private int diasPeriodoEspera = 7;

    @Column(name = "requiere_validador", nullable = false)
    private boolean requiereValidador;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "ACTIVA";

    @Column(name = "dias_gracia", nullable = false)
    private int diasGracia = 7;
}
