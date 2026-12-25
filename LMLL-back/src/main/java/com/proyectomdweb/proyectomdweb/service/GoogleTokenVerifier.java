package com.proyectomdweb.proyectomdweb.service;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class GoogleTokenVerifier {
    public record Identidad(String subject, String email, String nombre) {}
    public static class CredencialInvalida extends RuntimeException {}
    public static class NoDisponible extends RuntimeException {}
    private final boolean habilitado;
    private final String clientId;
    private final JwtDecoder decoder;

    @org.springframework.beans.factory.annotation.Autowired
    public GoogleTokenVerifier(@Value("${app.google.enabled}") boolean habilitado,
                               @Value("${app.google.client-id}") String clientId, Clock reloj) {
        this.habilitado = habilitado;
        this.clientId = clientId;
        if (habilitado) {
            var conexiones = new SimpleClientHttpRequestFactory();
            conexiones.setConnectTimeout(Duration.ofSeconds(3));
            conexiones.setReadTimeout(Duration.ofSeconds(3));
            var nimbus = NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                    .jwsAlgorithm(SignatureAlgorithm.RS256).restOperations(new RestTemplate(conexiones)).build();
            configurar(nimbus, clientId, reloj);
            this.decoder = nimbus;
        } else {
            this.decoder = null;
        }
    }

    // Constructor de alcance de paquete para verificar el contrato con una clave de prueba.
    GoogleTokenVerifier(JwtDecoder decoder) {
        this.decoder = decoder;
        this.habilitado = true;
        this.clientId = "prueba.apps.googleusercontent.com";
    }

    static void configurar(NimbusJwtDecoder decoder, String clientId, Clock reloj) {
        var tiempo = new JwtTimestampValidator(Duration.ZERO);
        tiempo.setClock(reloj);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                tiempo,
                new JwtClaimValidator<String>("iss", iss -> iss != null && Set.of("accounts.google.com", "https://accounts.google.com").contains(iss)),
                new JwtClaimValidator<List<String>>("aud", aud -> aud != null && aud.contains(clientId)),
                new JwtClaimValidator<java.time.Instant>("exp", exp -> exp != null && exp.isAfter(reloj.instant()))));
    }

    public boolean habilitado() { return habilitado; }
    public String clientId() { return habilitado ? clientId : ""; }

    public Identidad verificar(String credential) {
        if (!habilitado) throw new NoDisponible();
        try {
            var token = decoder.decode(credential);
            String sub = token.getSubject();
            String email = com.proyectomdweb.proyectomdweb.model.Usuario.normalizar(token.getClaimAsString("email"));
            String nombre = token.getClaimAsString("name");
            if (sub == null || sub.isBlank() || sub.length() > 255 || email == null || email.length() > 150
                    || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                    || !Boolean.TRUE.equals(token.getClaim("email_verified"))) {
                throw new CredencialInvalida();
            }
            return new Identidad(sub, email, nombre == null || nombre.isBlank() ? "Cliente" : nombre.substring(0, Math.min(120, nombre.length())));
        } catch (BadJwtException | IllegalArgumentException ex) {
            throw new CredencialInvalida();
        } catch (JwtException ex) {
            throw new NoDisponible();
        }
    }
}
