package com.legadoseguro.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tipo_activo")
@Getter
@Setter
@NoArgsConstructor
public class TipoActivo {
    @Id

    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tipo")
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 80)
    private String nombre;

    @Column(name = "categoria_sensibilidad", nullable = false, length = 20)
    private String categoriaSensibilidad;

    @Column(name = "requiere_entidad", nullable = false)
    private boolean requiereEntidad;

    @Column(name = "es_tarjeta", nullable = false)
    private boolean esTarjeta;

    @Column(name = "es_credito", nullable = false)
    private boolean esCredito;

    @Column(name = "guia_indicaciones", length = 300)
    private String guiaIndicaciones;

    public boolean isFinanciero() {
        return "FINANCIERA".equals(categoriaSensibilidad);
    }
}
