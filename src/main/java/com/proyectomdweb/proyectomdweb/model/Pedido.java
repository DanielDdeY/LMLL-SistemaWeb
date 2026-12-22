package com.proyectomdweb.proyectomdweb.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Getter
@Setter
@Table(name = "pedidos")
public class Pedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "estado", nullable = false, length = 16)
    private EstadoPedido estado = EstadoPedido.PENDIENTE;

    @Column(name = "codigo_seguimiento", nullable = false, length = 48, unique = true)
    private String codigoSeguimiento = UUID.randomUUID().toString();

    @Column(name = "clave_operacion", nullable = false, length = 100)
    private String claveOperacion = UUID.randomUUID().toString();

    @ColumnDefault("CURRENT_TIMESTAMP(6)")
    @Column(name = "fecha_pedido", insertable = false, updatable = false)
    private LocalDateTime fechaPedido;

    @Column(name = "origen_fecha", nullable = false, length = 20, updatable = false)
    private String origenFecha = "TIENDA";

    @Column(name = "fecha_envio")
    private LocalDateTime fechaEnvio;

    @Column(name = "fecha_entrega")
    private LocalDateTime fechaEntrega;

    @Column(name = "fecha_cancelacion")
    private LocalDateTime fechaCancelacion;

    @Column(name = "direccion_envio", length = 255)
    private String direccionEnvio;

    @Column(name = "distrito", length = 80)
    private String distrito;

    @Column(name = "provincia", length = 80)
    private String provincia;

    @Column(name = "departamento", length = 80)
    private String departamento;

    @Column(name = "referencia_envio", length = 160)
    private String referenciaEnvio;

    @Column(name = "telefono_contacto", length = 20)
    private String telefonoContacto;

    @Column(name = "pin_hash", length = 255)
    private String pinHash;

    @Column(name = "cupon_codigo", length = 40)
    private String cuponCodigo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tarifa_id")
    private TarifaEnvio tarifa;

    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "descuento", nullable = false, precision = 12, scale = 2)
    private BigDecimal descuento = BigDecimal.ZERO;

    @Column(name = "costo_envio", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoEnvio = BigDecimal.ZERO;

    @Column(name = "total", nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "tipo_cambio", precision = 12, scale = 6)
    private BigDecimal tipoCambio;

    @Column(name = "historico_incompleto", nullable = false)
    private boolean historicoIncompleto = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", insertable = false, updatable = false)
    private Usuario usuario;
}
