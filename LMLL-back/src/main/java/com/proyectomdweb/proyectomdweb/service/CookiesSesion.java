package com.proyectomdweb.proyectomdweb.service;

import jakarta.servlet.http.*;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class CookiesSesion {
    private final boolean segura;
    public CookiesSesion(@Value("${app.cookie-secure}") boolean segura) {
        this.segura = segura;
    }

    public String leer(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (var c : request.getCookies()) {
                if ("jwt_token".equals(c.getName())) return c.getValue();
            }
        }
        return null;
    }

    public void escribir(HttpServletResponse response, String token, int segundos) {
        response.addHeader("Set-Cookie", ResponseCookie.from("jwt_token", token)
                .httpOnly(true).secure(segura).sameSite("Lax").path("/")
                .maxAge(Duration.ofSeconds(segundos)).build().toString());
    }

    public void borrar(HttpServletResponse response) {
        escribir(response, "", 0);
    }
}
