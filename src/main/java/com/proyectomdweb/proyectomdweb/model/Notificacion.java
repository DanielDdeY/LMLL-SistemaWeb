package com.proyectomdweb.proyectomdweb.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "notificaciones")
public class Notificacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    @Column(name = "destinatario", nullable = false, length = 150)
    private String destinatario;

    @Column(name = "tipo", nullable = false, length = 48)
    private String tipo;

    @Column(name = "clave_operacion", nullable = false, length = 160, unique = true)
    private String claveOperacion;

    @Column(name = "estado", nullable = false, length = 16)
    private String estado = "PENDIENTE";

    @Column(name = "intentos", nullable = false)
    private Integer intentos = 0;

    @ColumnDefault("CURRENT_TIMESTAMP(6)")
    @Column(name = "creada_en", nullable = false, insertable = false, updatable = false)
    private LocalDateTime creadaEn;

    @Column(name = "siguiente_intento")
    private LocalDateTime siguienteIntento;

    @Column(name = "enviada_en")
    private LocalDateTime enviadaEn;
}
