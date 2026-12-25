package com.proyectomdweb.proyectomdweb.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "alta_admin_control")
public class ControlAltaAdmin {
    @Id private Long id;
    @Column(name = "administrador_id") private Long administradorId;
    @Column(name = "completada_en") private LocalDateTime completadaEn;
}
