package com.legadoseguro.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "parte_llave")
@IdClass(ParteLlave.Clave.class)
@Getter
@Setter
@NoArgsConstructor
public class ParteLlave {
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_caja")
    private CajaCifrada caja;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_beneficiario")
    private Beneficiario beneficiario;

    @Column(name = "huella", nullable = false, length = 64)
    private String huella;

    /** Clave compuesta (id_caja, id_beneficiario). */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class Clave implements Serializable {
        private Integer caja;
        private Integer beneficiario;

        @Override
        public boolean equals(Object o) {
            return o instanceof Clave c && Objects.equals(caja, c.caja) && Objects.equals(beneficiario, c.beneficiario);
        }

        @Override
        public int hashCode() {
            return Objects.hash(caja, beneficiario);
        }
    }
}
