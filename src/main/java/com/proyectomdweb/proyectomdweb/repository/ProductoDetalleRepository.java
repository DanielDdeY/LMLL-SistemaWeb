package com.proyectomdweb.proyectomdweb.repository;

import com.proyectomdweb.proyectomdweb.model.ProductoDetalle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface ProductoDetalleRepository extends JpaRepository<ProductoDetalle, Long> {
    // El llamador debe guardar la reserva y el movimiento en la misma transacción.
    // Devuelve 0 si falta stock o la cantidad es inválida. Recargar entidades tras el UPDATE.
    @Transactional(propagation = Propagation.MANDATORY)
    @Modifying(flushAutomatically = true)
    @Query("""
            update ProductoDetalle d
               set d.reservado = d.reservado + :cantidad, d.version = d.version + 1
             where d.id = :id and :cantidad > 0 and d.stock - d.reservado >= :cantidad
            """)
    int incrementarReservado(@Param("id") Long id, @Param("cantidad") int cantidad);
}
