package com.proyectomdweb.proyectomdweb.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey clave;
    private final long vigenciaMs;
    private final Clock reloj;

    public JwtService(@Value("${app.jwt.secret}") String secreto,
                      @Value("${app.jwt.expiration-ms}") long vigenciaMs, Clock reloj) {
        this.clave = Keys.hmacShaKeyFor(HexFormat.of().parseHex(secreto));
        this.vigenciaMs = vigenciaMs;
        this.reloj = reloj;
    }

    public int vigenciaSegundos() {
        return Math.toIntExact(vigenciaMs / 1000);
    }

    public Instant ahora() {
        return reloj.instant();
    }

    public String generarToken(String email, String sesion, Instant inicio, Instant fin) {
        return Jwts.builder().subject(email).id(sesion)
                .issuedAt(Date.from(inicio)).expiration(Date.from(fin)).signWith(clave).compact();
    }

    public Claims leer(String token) {
        return Jwts.parser().verifyWith(clave).clock(() -> Date.from(reloj.instant()))
                .build().parseSignedClaims(token).getPayload();
    }
}
