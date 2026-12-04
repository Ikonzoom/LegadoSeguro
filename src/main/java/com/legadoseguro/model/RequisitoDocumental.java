package com.legadoseguro.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "requisito_documental")
@Getter
@Setter
@NoArgsConstructor
public class RequisitoDocumental {
    @Id

    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_requisito")
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 150)
    private String nombre;

    @Column(name = "descripcion", length = 300)
    private String descripcion;

    @Column(name = "obligatorio", nullable = false)
    private boolean obligatorio;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "ACTIVO";

    /** Tipos de activo para los que se pide este documento (tabla requisito_tipo). */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "requisito_tipo",
            joinColumns = @JoinColumn(name = "id_requisito"),
            inverseJoinColumns = @JoinColumn(name = "id_tipo"))
    private java.util.Set<TipoActivo> tipos = new java.util.HashSet<>();
}
