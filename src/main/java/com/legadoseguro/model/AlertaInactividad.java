package com.legadoseguro.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "alerta_inactividad")
@Getter
@Setter
@NoArgsConstructor
public class AlertaInactividad {
    @Id

    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_alerta")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_regla", nullable = false)
    private ReglaLiberacion regla;

    @Column(name = "fecha_alerta", nullable = false)
    private LocalDateTime fechaAlerta = LocalDateTime.now();

    @Column(name = "fecha_limite", nullable = false)
    private LocalDateTime fechaLimite;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "ENVIADA";

    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @Column(name = "fecha_token")
    private LocalDateTime fechaToken;
}
