package com.proyectomdweb.proyectomdweb.repository;

import com.proyectomdweb.proyectomdweb.model.EstadoPedido;
import com.proyectomdweb.proyectomdweb.model.Venta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface VentaRepository extends JpaRepository<Venta, Long> {
    // Suma el total de ingresos únicamente de transacciones exitosas (PAGADO)
    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v WHERE v.pedido.estado = :estado")
    BigDecimal sumarTotalIngresosPorEstado(@Param("estado") EstadoPedido estado);

    @Query("""
            SELECT v FROM Venta v WHERE v.pedido.estado = :estado
            AND ((v.fechaAcreditacion >= :inicio AND v.fechaAcreditacion < :fin)
              OR (v.origen = 'V1' AND v.fechaAcreditacion IS NULL
                  AND v.fechaEmision >= :inicio AND v.fechaEmision < :fin))
            """)
    List<Venta> buscarParaInformeEnPeriodo(@Param("estado") EstadoPedido estado,
                                         @Param("inicio") LocalDateTime inicio,
                                         @Param("fin") LocalDateTime fin);
}
