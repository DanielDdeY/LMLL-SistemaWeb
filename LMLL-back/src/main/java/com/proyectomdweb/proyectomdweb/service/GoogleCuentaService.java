package com.proyectomdweb.proyectomdweb.service;

import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GoogleCuentaService {
    public static class VinculacionRequerida extends RuntimeException {}
    public static class Conflicto extends RuntimeException {}
    private final UsuarioRepository usuarios;

    @Transactional
    public Usuario ingresar(GoogleTokenVerifier.Identidad identidad) {
        var existente = usuarios.findByGoogleId(identidad.subject());
        if (existente.isPresent()) {
            if (!existente.get().isEnabled()) throw new GoogleTokenVerifier.CredencialInvalida();
            return existente.get();
        }
        if (usuarios.findByEmail(identidad.email()).isPresent()) throw new VinculacionRequerida();
        var usuario = new Usuario();
        usuario.setGoogleId(identidad.subject());
        usuario.setEmail(identidad.email());
        usuario.setNombre(identidad.nombre());
        usuario.setRol(Rol.CLIENTE);
        usuario.setActivo(true);
        return usuarios.saveAndFlush(usuario);
    }

    @Transactional
    public Usuario vincular(Long usuarioId, GoogleTokenVerifier.Identidad identidad) {
        var usuario = usuarios.findById(usuarioId).orElseThrow(GoogleTokenVerifier.CredencialInvalida::new);
        if (!usuario.isEnabled() || !usuario.getEmail().equals(identidad.email())) throw new Conflicto();
        var titular = usuarios.findByGoogleId(identidad.subject());
        if (titular.isPresent() && !titular.get().getId().equals(usuarioId)) throw new Conflicto();
        if (usuario.getGoogleId() != null && !usuario.getGoogleId().equals(identidad.subject())) throw new Conflicto();
        usuario.setGoogleId(identidad.subject());
        return usuarios.saveAndFlush(usuario);
    }
}
