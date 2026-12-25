package com.proyectomdweb.proyectomdweb.repository;

import com.proyectomdweb.proyectomdweb.model.SesionUsuario;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SesionUsuarioRepository extends JpaRepository<SesionUsuario, String> {
    long deleteByVenceEnBefore(LocalDateTime fecha);
}
