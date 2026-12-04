package com.legadoseguro.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "comprobante_serie")
@Getter
@Setter
@NoArgsConstructor
public class ComprobanteSerie {
    @Id

    @Column(name = "serie", length = 4)
    private String serie;

    @Column(name = "tipo", nullable = false, length = 8)
    private String tipo;

    @Column(name = "ultimo", nullable = false)
    private int ultimo;
}
