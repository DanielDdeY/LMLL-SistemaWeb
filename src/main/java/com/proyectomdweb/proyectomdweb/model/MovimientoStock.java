package com.proyectomdweb.proyectomdweb.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "movimientos_stock")
public class MovimientoStock {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_detalle_id", nullable = false)
    private ProductoDetalle productoDetalle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "clave_evento", nullable = false, length = 160)
    private String claveEvento;

    @Column(name = "tipo", nullable = false, length = 16)
    private String tipo;

    @Column(name = "cantidad", nullable = false)
    private Integer cantidad;

    @ColumnDefault("CURRENT_TIMESTAMP(6)")
    @Column(name = "fecha", nullable = false, insertable = false, updatable = false)
    private LocalDateTime fecha;
}
