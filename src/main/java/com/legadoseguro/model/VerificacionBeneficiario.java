package com.legadoseguro.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "verificacion_beneficiario")
@IdClass(VerificacionBeneficiario.Clave.class)
@Getter
@Setter
@NoArgsConstructor
public class VerificacionBeneficiario {
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_proceso")
    private ProcesoLiberacion proceso;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_beneficiario")
    private Beneficiario beneficiario;

    @Column(name = "dni_validado", nullable = false)
    private boolean dniValidado;

    @Column(name = "fecha_dni")
    private LocalDateTime fechaDni;

    @Column(name = "selfie_cifrada", columnDefinition = "TEXT")
    private String selfieCifrada;

    @Column(name = "fecha_selfie")
    private LocalDateTime fechaSelfie;

    @Column(name = "fecha_consentimiento")
    private LocalDateTime fechaConsentimiento;

    @Column(name = "ip_consentimiento", length = 45)
    private String ipConsentimiento;

    /** Clave compuesta (id_proceso, id_beneficiario). */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class Clave implements Serializable {
        private Integer proceso;
        private Integer beneficiario;

        @Override
        public boolean equals(Object o) {
            return o instanceof Clave c && Objects.equals(proceso, c.proceso) && Objects.equals(beneficiario, c.beneficiario);
        }

        @Override
        public int hashCode() {
            return Objects.hash(proceso, beneficiario);
        }
    }
}
