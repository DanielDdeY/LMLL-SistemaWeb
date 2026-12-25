package com.proyectomdweb.proyectomdweb.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "eventos_pago")
public class EventoPago {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "intento_id", nullable = false)
    private IntentoPago intento;

    @Column(name = "clave_evento", nullable = false, length = 160, unique = true)
    private String claveEvento;

    @Column(name = "transaccion_payu", length = 100)
    private String transaccionPayu;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado;

    @Column(name = "importe", nullable = false, precision = 12, scale = 2)
    private BigDecimal importe;

    @Column(name = "moneda", nullable = false, length = 3)
    private String moneda;

    @ColumnDefault("CURRENT_TIMESTAMP(6)")
    @Column(name = "recibido_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime recibidoEn;

    @Column(name = "procesado_en")
    private LocalDateTime procesadoEn;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_acreditado_id")
    private Pedido pedidoAcreditado;
}
