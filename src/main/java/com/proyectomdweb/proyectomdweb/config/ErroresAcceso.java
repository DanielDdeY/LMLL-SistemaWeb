package com.proyectomdweb.proyectomdweb.config;

import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.http.MediaType;

public final class ErroresAcceso {
    private ErroresAcceso() {}

    public static boolean esApi(HttpServletRequest request) {
        return request.getRequestURI().startsWith(request.getContextPath() + "/api/");
    }

    public static void json(HttpServletResponse response, int estado, String codigo, String mensaje) throws IOException {
        response.setStatus(estado);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        // Solo se proporcionan mensajes constantes, nunca entradas de la solicitud.
        response.getWriter().write("{\"codigo\":\"" + codigo + "\",\"mensaje\":\"" + mensaje + "\"}");
    }
}
