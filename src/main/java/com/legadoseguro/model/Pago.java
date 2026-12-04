package com.legadoseguro.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "pago")
@Getter
@Setter
@NoArgsConstructor
public class Pago {
    @Id

    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pago")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_suscripcion", nullable = false)
    private Suscripcion suscripcion;

    @Column(name = "monto", nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(name = "fecha_pago", nullable = false)
    private LocalDateTime fechaPago = LocalDateTime.now();

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "COMPLETADO";

    @Column(name = "referencia_pago_externa", length = 100)
    private String referenciaPagoExterna;

    @Column(name = "numero_pedido")
    private Integer numeroPedido;

    @Column(name = "id_transaccion", length = 30)
    private String idTransaccion;

    @Column(name = "tarjeta_enmascarada", length = 25)
    private String tarjetaEnmascarada;

    @Column(name = "codigo_accion", length = 5)
    private String codigoAccion;

    @Column(name = "descripcion_accion", length = 200)
    private String descripcionAccion;

    @Column(name = "codigo_autorizacion", length = 12)
    private String codigoAutorizacion;

    @Column(name = "eci", length = 3)
    private String eci;

    @Column(name = "marca", length = 20)
    private String marca;

    @Column(name = "fecha_transaccion")
    private LocalDateTime fechaTransaccion;

    @Column(name = "tipo_comprobante", nullable = false, length = 8)
    private String tipoComprobante = "BOLETA";

    @Column(name = "serie", length = 4)
    private String serie;

    @Column(name = "numero_comprobante")
    private Integer numeroComprobante;

    @Column(name = "ruc_cliente", length = 11)
    private String rucCliente;

    @Column(name = "razon_social", length = 150)
    private String razonSocial;
}
