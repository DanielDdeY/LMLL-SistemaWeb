package com.proyectomdweb.proyectomdweb.service;

import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.*;
import java.util.Date;
import org.junit.jupiter.api.*;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import static org.assertj.core.api.Assertions.*;

class GoogleTokenVerifierTest {
    static KeyPair claves;
    static final String CLIENTE = "prueba.apps.googleusercontent.com";
    static final Instant AHORA = Instant.parse("2026-12-22T12:00:00Z");
    GoogleTokenVerifier verificador;

    @BeforeAll
    static void claves() throws Exception {
        var generador = KeyPairGenerator.getInstance("RSA");
        generador.initialize(2048);
        claves = generador.generateKeyPair();
    }

    @BeforeEach
    void preparar() {
        var decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) claves.getPublic()).build();
        GoogleTokenVerifier.configurar(decoder, CLIENTE, Clock.fixed(AHORA, ZoneOffset.UTC));
        verificador = new GoogleTokenVerifier(decoder);
    }

    private String token(String emisor, String audiencia, Instant fin, String sub, Object verificado) {
        return Jwts.builder().issuer(emisor).audience().add(audiencia).and().subject(sub)
                .claim("email", "cliente@example.test").claim("name", "Cliente de prueba")
                .claim("email_verified", verificado).issuedAt(Date.from(AHORA.minusSeconds(10)))
                .expiration(Date.from(fin)).signWith(claves.getPrivate(), Jwts.SIG.RS256).compact();
    }

    @Test
    void validaIdentidadDePruebaConLosDosEmisoresPermitidos() {
        for (String iss : new String[]{"accounts.google.com", "https://accounts.google.com"}) {
            var identidad = verificador.verificar(token(iss, CLIENTE, AHORA.plusSeconds(60), "google-prueba", true));
            assertThat(identidad.subject()).isEqualTo("google-prueba");
            assertThat(identidad.email()).isEqualTo("cliente@example.test");
        }
    }

    @Test
    void rechazaAudienciaEmisorVencimientoIdentidadYCorreoNoVerificado() {
        String[][] invalidos = {{"https://otro.example.test", CLIENTE}, {"accounts.google.com", "otro.apps.googleusercontent.com"}};
        for (var datos : invalidos) {
            assertThatThrownBy(() -> verificador.verificar(token(datos[0], datos[1], AHORA.plusSeconds(60), "sub", true)))
                    .isInstanceOf(GoogleTokenVerifier.CredencialInvalida.class);
        }
        for (var fin : new Instant[]{AHORA.minusSeconds(1), AHORA}) {
            assertThatThrownBy(() -> verificador.verificar(token("accounts.google.com", CLIENTE, fin, "sub", true)))
                    .isInstanceOf(GoogleTokenVerifier.CredencialInvalida.class);
        }
        for (Object valor : new Object[]{false, "true"}) {
            assertThatThrownBy(() -> verificador.verificar(token("accounts.google.com", CLIENTE, AHORA.plusSeconds(60), "sub", valor)))
                    .isInstanceOf(GoogleTokenVerifier.CredencialInvalida.class);
        }
        assertThatThrownBy(() -> verificador.verificar(token("accounts.google.com", CLIENTE, AHORA.plusSeconds(60), null, true)))
                .isInstanceOf(GoogleTokenVerifier.CredencialInvalida.class);
    }

    @Test
    void noAceptaCredencialSinVerificacionDeFirma() throws Exception {
        var generador = KeyPairGenerator.getInstance("RSA");
        generador.initialize(2048);
        var otras = generador.generateKeyPair();
        var decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) otras.getPublic()).build();
        GoogleTokenVerifier.configurar(decoder, CLIENTE, Clock.fixed(AHORA, ZoneOffset.UTC));
        var otro = new GoogleTokenVerifier(decoder);
        assertThatThrownBy(() -> otro.verificar(token("accounts.google.com", CLIENTE, AHORA.plusSeconds(60), "sub", true)))
                .isInstanceOf(GoogleTokenVerifier.CredencialInvalida.class);
        assertThatThrownBy(() -> verificador.verificar("credencial-invalida"))
                .isInstanceOf(GoogleTokenVerifier.CredencialInvalida.class);
    }

    @Test
    void desactivadoNoRealizaVerificacion() {
        var desactivado = new GoogleTokenVerifier(false, "", Clock.systemUTC());
        assertThat(desactivado.habilitado()).isFalse();
        assertThat(desactivado.clientId()).isEmpty();
        assertThatThrownBy(() -> desactivado.verificar("cualquier-entrada")).isInstanceOf(GoogleTokenVerifier.NoDisponible.class);
    }
}
