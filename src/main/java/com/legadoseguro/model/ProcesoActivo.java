package com.legadoseguro.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "proceso_activo")
@IdClass(ProcesoActivo.Clave.class)
@Getter
@Setter
@NoArgsConstructor
public class ProcesoActivo {
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_proceso")
    private ProcesoLiberacion proceso;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_activo")
    private ActivoDigital activo;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "PENDIENTE";

    /** Clave compuesta (id_proceso, id_activo). */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class Clave implements Serializable {
        private Integer proceso;
        private Integer activo;

        @Override
        public boolean equals(Object o) {
            return o instanceof Clave c && Objects.equals(proceso, c.proceso) && Objects.equals(activo, c.activo);
        }

        @Override
        public int hashCode() {
            return Objects.hash(proceso, activo);
        }
    }
}
