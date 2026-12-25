package com.proyectomdweb.proyectomdweb.service;

import com.proyectomdweb.proyectomdweb.dtos.UsuarioRegistroDTO;
import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.repository.*;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AltaAdminService {
    private final UsuarioRepository usuarios;
    private final ControlAltaAdminRepository control;
    private final AuditoriaRepository auditoria;
    private final PasswordEncoder encoder;
    private final Validator validacion;
    private final Clock reloj;

    @Transactional
    public void crear(String nombre, String email, String password) {
        var datos = new UsuarioRegistroDTO();
        datos.setNombre(nombre);
        datos.setEmail(email);
        datos.setPassword(password);
        if (!validacion.validate(datos).isEmpty() || password == null || password.length() < 12) {
            throw new IllegalArgumentException("Revisa los datos del administrador y usa una clave de 12 caracteres a 72 bytes");
        }
        control.prepararBloqueo();
        var alta = control.bloquear().orElseThrow();
        if (alta.getAdministradorId() != null || usuarios.existsByRol(Rol.ADMIN)) {
            throw new IllegalStateException("El alta inicial ya está cerrada o existe un administrador");
        }
        if (usuarios.findByEmail(datos.getEmail()).isPresent()) {
            throw new IllegalStateException("El correo ya pertenece a una cuenta. No se modificaron sus privilegios");
        }
        var usuario = new Usuario();
        usuario.setNombre(nombre.strip());
        usuario.setEmail(datos.getEmail());
        usuario.setPassword(encoder.encode(password));
        usuario.setRol(Rol.ADMIN);
        usuario.setActivo(true);
        usuarios.saveAndFlush(usuario);
        alta.setAdministradorId(usuario.getId());
        alta.setCompletadaEn(LocalDateTime.now(reloj));
        control.saveAndFlush(alta);
        var evento = new Auditoria();
        evento.setActor(usuario);
        evento.setAccion("ALTA_ADMIN_INICIAL");
        evento.setEntidad("USUARIO");
        evento.setEntidadId(usuario.getId());
        evento.setMotivo("Alta inicial mediante comando local");
        auditoria.saveAndFlush(evento);
    }
}
