package com.proyectomdweb.proyectomdweb.config;

import com.proyectomdweb.proyectomdweb.service.CookiesSesion;
import com.proyectomdweb.proyectomdweb.service.SesionService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final SesionService sesiones;
    private final CookiesSesion cookies;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = cookies.leer(request);
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                var identidad = sesiones.verificar(token);
                if (identidad.isPresent()) {
                    var i = identidad.get();
                    var auth = new UsernamePasswordAuthenticationToken(i.usuario(), null, i.usuario().getAuthorities());
                    auth.setDetails(i);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                } else {
                    cookies.borrar(response);
                }
            } catch (JwtException | IllegalArgumentException ex) {
                SecurityContextHolder.clearContext();
                cookies.borrar(response);
            }
        }
        chain.doFilter(request, response);
    }
}
