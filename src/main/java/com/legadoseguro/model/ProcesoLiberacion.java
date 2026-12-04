package com.legadoseguro.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "proceso_liberacion")
@Getter
@Setter
@NoArgsConstructor
public class ProcesoLiberacion {
    @Id

    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_proceso")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario_propietario", nullable = false)
    private Usuario propietario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_regla", nullable = false)
    private ReglaLiberacion regla;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_reporte_origen")
    private ReporteFallecimiento reporteOrigen;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDateTime fechaInicio = LocalDateTime.now();

    @Column(name = "fecha_fin")
    private LocalDateTime fechaFin;

    @Column(name = "estado", nullable = false, length = 30)
    private String estado = "DETECTADO";

    @Column(name = "motivo", length = 200)
    private String motivo;

    @Column(name = "fecha_espera")
    private LocalDateTime fechaEspera;
}
