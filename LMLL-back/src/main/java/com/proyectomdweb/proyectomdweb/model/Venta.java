package com.proyectomdweb.proyectomdweb.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Getter
@Setter
@Table(name = "ventas")
public class Venta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "tipo_comprobante", nullable = false, length = 12)
    private TipoComprobante tipoComprobante;

    @Column(name = "serie_correlativo", nullable = false, length = 32, unique = true)
    private String serieCorrelativo;

    @Column(name = "ruc", length = 11)
    private String ruc;

    @Column(name = "razon_social", length = 200)
    private String razonSocial;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "metodo_pago", length = 24)
    private MetodoPago metodoPago;

    @Column(name = "fecha_emision")
    private LocalDateTime fechaEmision;

    @Column(name = "fecha_acreditacion")
    private LocalDateTime fechaAcreditacion;

    @Column(name = "origen", nullable = false, length = 12, updatable = false)
    private String origen = "TIENDA";

    /** Solo el histórico V1 usa la fecha del comprobante si no hay acreditación. */
    public LocalDateTime fechaParaInforme() {
        return fechaAcreditacion == null && "V1".equals(origen) ? fechaEmision : fechaAcreditacion;
    }

    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "igv", nullable = false, precision = 12, scale = 2)
    private BigDecimal igv;

    @Column(name = "total", nullable = false, precision = 12, scale = 2)
    private BigDecimal total;
}
