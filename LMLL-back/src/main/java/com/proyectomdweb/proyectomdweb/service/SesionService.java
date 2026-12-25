package com.proyectomdweb.proyectomdweb.service;

import com.proyectomdweb.proyectomdweb.model.SesionUsuario;
import com.proyectomdweb.proyectomdweb.model.Usuario;
import com.proyectomdweb.proyectomdweb.repository.SesionUsuarioRepository;
import com.proyectomdweb.proyectomdweb.repository.UsuarioRepository;
import io.jsonwebtoken.JwtException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SesionService {
    public record Acceso(Usuario usuario, String token, Instant expiraEn) {}
    public record Identidad(Usuario usuario, String sesionId, Instant expiraEn) {}

    private final AuthenticationManager autenticacion;
    private final UsuarioRepository usuarios;
    private final SesionUsuarioRepository sesiones;
    private final JwtService jwt;

    @Transactional
    public Acceso ingresar(String email, String password) {
        var resultado = autenticacion.authenticate(
                new UsernamePasswordAuthenticationToken(Usuario.normalizar(email), password));
        var usuario = (Usuario) resultado.getPrincipal();
        return crear(usuario);
    }

    @Transactional
    public Acceso ingresarGoogle(GoogleTokenVerifier.Identidad identidad, GoogleCuentaService cuentas) {
        return crear(cuentas.ingresar(identidad));
    }

    private Acceso crear(Usuario usuario) {
        Instant inicio = jwt.ahora();
        Instant fin = inicio.plusSeconds(jwt.vigenciaSegundos());
        sesiones.deleteByVenceEnBefore(utc(inicio));
        var sesion = new SesionUsuario();
        sesion.setId(UUID.randomUUID().toString());
        sesion.setUsuarioId(usuario.getId());
        sesion.setCreadaEn(utc(inicio));
        sesion.setVenceEn(utc(fin));
        sesiones.save(sesion);
        return new Acceso(usuario, jwt.generarToken(usuario.getEmail(), sesion.getId(), inicio, fin), fin);
    }

    @Transactional(readOnly = true)
    public Optional<Identidad> verificar(String token) {
        var claims = jwt.leer(token);
        if (claims.getId() == null || claims.getSubject() == null || claims.getExpiration() == null) {
            return Optional.empty();
        }
        return sesiones.findById(claims.getId())
                .filter(s -> s.getVenceEn().isAfter(utc(jwt.ahora())))
                .flatMap(s -> usuarios.findById(s.getUsuarioId())
                        .filter(u -> u.isEnabled() && claims.getSubject().equals(u.getEmail()))
                        .map(u -> new Identidad(u, s.getId(), claims.getExpiration().toInstant())));
    }

    @Transactional
    public void cerrar(String token) {
        if (token == null) return;
        try {
            var identidad = verificar(token);
            identidad.ifPresent(i -> sesiones.deleteById(i.sesionId()));
        } catch (JwtException | IllegalArgumentException ex) {
            // Una cookie vencida o inválida también puede retirarse del navegador.
        }
    }

    private static LocalDateTime utc(Instant instante) {
        return LocalDateTime.ofInstant(instante, ZoneOffset.UTC);
    }
}
