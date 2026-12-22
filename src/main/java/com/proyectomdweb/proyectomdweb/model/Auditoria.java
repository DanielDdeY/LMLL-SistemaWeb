package com.proyectomdweb.proyectomdweb.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "auditoria")
public class Auditoria {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private Usuario actor;

    @Column(name = "accion", nullable = false, length = 64)
    private String accion;

    @Column(name = "entidad", nullable = false, length = 64)
    private String entidad;

    @Column(name = "entidad_id", nullable = false)
    private Long entidadId;

    @Column(name = "motivo", length = 255)
    private String motivo;

    @ColumnDefault("CURRENT_TIMESTAMP(6)")
    @Column(name = "fecha", nullable = false, insertable = false, updatable = false)
    private LocalDateTime fecha;
}
