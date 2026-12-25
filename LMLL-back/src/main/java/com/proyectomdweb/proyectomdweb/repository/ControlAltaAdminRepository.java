package com.proyectomdweb.proyectomdweb.repository;

import com.proyectomdweb.proyectomdweb.model.ControlAltaAdmin;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface ControlAltaAdminRepository extends JpaRepository<ControlAltaAdmin, Long> {
    @Modifying
    @Query(value = "insert ignore into alta_admin_control (id) values (1)", nativeQuery = true)
    int prepararBloqueo();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ControlAltaAdmin c where c.id = 1")
    Optional<ControlAltaAdmin> bloquear();
}
