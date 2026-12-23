package com.proyectomdweb.proyectomdweb.controller;

import com.proyectomdweb.proyectomdweb.dtos.*;
import com.proyectomdweb.proyectomdweb.model.Usuario;
import com.proyectomdweb.proyectomdweb.service.*;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class ApiAuthController {
    public record Perfil(Long id, String nombre, String email, String telefono, String direccion,
                         String rol, List<String> roles, Instant expiraEn) {
        static Perfil de(Usuario u, Instant fin) {
            return new Perfil(u.getId(), u.getNombre(), u.getEmail(), u.getTelefono(), u.getDireccion(),
                    "ROLE_" + u.getRol().name(),
                    u.getAuthorities().stream().map(a -> a.getAuthority()).toList(), fin);
        }
    }
    public record ConfigCsrf(String cookieName, String headerName) {}

    private final AccesoWebService acceso;
    private final UsuarioService usuarios;

    @GetMapping("/csrf")
    public ResponseEntity<ConfigCsrf> csrf(CsrfToken token) {
        token.getToken();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ConfigCsrf("XSRF-TOKEN", token.getHeaderName()));
    }

    @PostMapping("/login")
    public Perfil login(@Valid @RequestBody AccesoLocalDTO datos, HttpServletRequest req, HttpServletResponse res) {
        var sesion = acceso.ingresar(datos.username(), datos.password(), req, res);
        return Perfil.de(sesion.usuario(), sesion.expiraEn());
    }

    @PostMapping("/registro")
    public ResponseEntity<Perfil> registro(@Valid @RequestBody UsuarioRegistroDTO datos,
                                          HttpServletRequest req, HttpServletResponse res) {
        if (usuarios.existePorEmail(datos.getEmail())) throw new CorreoRegistradoException();
        try {
            usuarios.registrarNuevoUsuario(datos);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            if (usuarios.existePorEmail(datos.getEmail())) throw new CorreoRegistradoException();
            throw ex;
        }
        var sesion = acceso.ingresar(datos.getEmail(), datos.getPassword(), req, res);
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(Perfil.de(sesion.usuario(), sesion.expiraEn()));
    }

    @GetMapping("/me")
    public ResponseEntity<Perfil> me(Authentication auth) {
        var identidad = (SesionService.Identidad) auth.getDetails();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Perfil.de(identidad.usuario(), identidad.expiraEn()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest req, HttpServletResponse res) {
        acceso.salir(req, res);
        return ResponseEntity.noContent().build();
    }

    public static class CorreoRegistradoException extends RuntimeException {}
}
