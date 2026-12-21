package com.proyectomdweb.proyectomdweb.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import java.util.HexFormat;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey clave;
    private final long vigenciaMs;

    public JwtService(@Value("${app.jwt.secret}") String secreto,
                      @Value("${app.jwt.expiration-ms}") long vigenciaMs) {
        this.clave = Keys.hmacShaKeyFor(HexFormat.of().parseHex(secreto));
        this.vigenciaMs = vigenciaMs;
    }

    public int vigenciaSegundos() {
        return Math.toIntExact(vigenciaMs / 1000);
    }

    public String generarToken(UserDetails usuario) {
        long ahora = System.currentTimeMillis();
        return Jwts.builder()
                .subject(usuario.getUsername())
                .issuedAt(new Date(ahora))
                .expiration(new Date(ahora + vigenciaMs))
                .signWith(clave)
                .compact();
    }

    public String extraerUsername(String token) {
        return Jwts.parser().verifyWith(clave).build().parseSignedClaims(token).getPayload().getSubject();
    }
}
