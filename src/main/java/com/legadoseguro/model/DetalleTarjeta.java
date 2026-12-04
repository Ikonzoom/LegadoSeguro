package com.legadoseguro.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Datos de una tarjeta (relación 1 a 1 con activo_digital: comparte su clave). */
@Entity
@Table(name = "detalle_tarjeta")
@Getter
@Setter
@NoArgsConstructor
public class DetalleTarjeta {

    @Id
    @Column(name = "id_activo")
    private Integer id;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "id_activo")
    private ActivoDigital activo;

    @Column(name = "ultimos4", nullable = false, length = 4)
    private String ultimos4;

    @Column(name = "dia_pago")
    private Short diaPago;

    @Column(name = "dia_cierre")
    private Short diaCierre;
}
