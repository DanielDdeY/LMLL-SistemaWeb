package com.proyectomdweb.proyectomdweb.service;

import jakarta.servlet.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccesoWebService {
    private final SesionService sesiones;
    private final CookiesSesion cookies;
    private final JwtService jwt;
    private final CookieCsrfTokenRepository csrf;

    public SesionService.Acceso ingresar(String email, String password, HttpServletRequest req, HttpServletResponse res) {
        var acceso = sesiones.ingresar(email, password);
        return completar(acceso, req, res);
    }

    public SesionService.Acceso ingresarGoogle(GoogleTokenVerifier.Identidad identidad, GoogleCuentaService cuentas,
                                               HttpServletRequest req, HttpServletResponse res) {
        return completar(sesiones.ingresarGoogle(identidad, cuentas), req, res);
    }

    private SesionService.Acceso completar(SesionService.Acceso acceso, HttpServletRequest req, HttpServletResponse res) {
        // Sustituir únicamente la sesión del navegador actual.
        sesiones.cerrar(cookies.leer(req));
        cookies.escribir(res, acceso.token(), jwt.vigenciaSegundos());
        renovarCsrf(req, res);
        res.setHeader("Cache-Control", "no-store");
        return acceso;
    }

    public void salir(HttpServletRequest req, HttpServletResponse res) {
        sesiones.cerrar(cookies.leer(req));
        cookies.borrar(res);
        renovarCsrf(req, res);
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        res.setHeader("Cache-Control", "no-store");
    }

    private void renovarCsrf(HttpServletRequest req, HttpServletResponse res) {
        csrf.saveToken(csrf.generateToken(req), req, res);
    }
}
