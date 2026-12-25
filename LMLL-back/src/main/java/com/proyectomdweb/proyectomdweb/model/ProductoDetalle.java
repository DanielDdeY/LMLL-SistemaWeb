package com.proyectomdweb.proyectomdweb.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "producto_detalles")
public class ProductoDetalle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(name = "nombre_completo", nullable = false, length = 200)
    private String nombreCompleto;

    @Column(name = "codigo", nullable = false, length = 80, unique = true)
    private String codigo;

    @Column(name = "imagen_url", nullable = false, length = 512)
    private String imagenUrl;

    @Column(name = "marca", nullable = false, length = 80)
    private String marca;

    @Column(name = "talla", nullable = false, length = 20)
    private String talla;

    @Column(name = "color", nullable = false, length = 60)
    private String color;

    @Column(name = "descripcion", nullable = false, length = 1000)
    private String descripcion;

    @Builder.Default
    @Column(name = "stock", nullable = false)
    private Integer stock = 0;

    @Builder.Default
    @Column(name = "reservado", nullable = false)
    private Integer reservado = 0;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "precio_base", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioBase;

    @Builder.Default
    @Column(name = "precio_adicional", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioAdicional = BigDecimal.ZERO;
}
