package com.legadoseguro.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "activo_beneficiario")
@IdClass(ActivoBeneficiario.Clave.class)
@Getter
@Setter
@NoArgsConstructor
public class ActivoBeneficiario {
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_activo")
    private ActivoDigital activo;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_beneficiario")
    private Beneficiario beneficiario;

    @Column(name = "prioridad", nullable = false)
    private int prioridad = 1;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "ACTIVO";

    /** Clave compuesta (id_activo, id_beneficiario). */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class Clave implements Serializable {
        private Integer activo;
        private Integer beneficiario;

        @Override
        public boolean equals(Object o) {
            return o instanceof Clave c && Objects.equals(activo, c.activo) && Objects.equals(beneficiario, c.beneficiario);
        }

        @Override
        public int hashCode() {
            return Objects.hash(activo, beneficiario);
        }
    }
}
