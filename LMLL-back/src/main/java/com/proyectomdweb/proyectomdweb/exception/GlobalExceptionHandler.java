package com.proyectomdweb.proyectomdweb.exception;

import com.proyectomdweb.proyectomdweb.config.ErroresAcceso;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@ControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler {
    @ExceptionHandler(Exception.class)
    public String manejar(Exception ex, HttpServletRequest req, HttpServletResponse res, Model model) throws IOException {
        int estado = 500;
        if (ex instanceof AccessDeniedException) estado = 403;
        else if (ex instanceof NoHandlerFoundException || ex instanceof NoResourceFoundException) estado = 404;
        else if (ex instanceof org.springframework.web.HttpRequestMethodNotSupportedException) estado = 405;
        else if (ex instanceof org.springframework.web.bind.MethodArgumentNotValidException
                || ex instanceof org.springframework.beans.TypeMismatchException
                || ex instanceof org.springframework.http.converter.HttpMessageNotReadableException
                || ex instanceof org.springframework.web.method.annotation.HandlerMethodValidationException) estado = 400;
        else if (ex instanceof org.springframework.dao.DataIntegrityViolationException) estado = 409;
        else if (ex instanceof ResponseStatusException error) estado = error.getStatusCode().value();

        String codigo = switch (estado) {
            case 400 -> "DATOS_INVALIDOS";
            case 403 -> "ACCESO_DENEGADO";
            case 404 -> "RECURSO_NO_ENCONTRADO";
            case 405 -> "METODO_NO_PERMITIDO";
            case 409 -> "CONFLICTO_DE_DATOS";
            default -> "ERROR_INTERNO";
        };
        String mensaje = switch (estado) {
            case 400 -> "Revisa los datos enviados";
            case 403 -> "No tienes permiso para esta operación";
            case 404 -> "No se encontró el recurso solicitado";
            case 405 -> "El método no está permitido para esta operación";
            case 409 -> "La operación entra en conflicto con los datos existentes";
            default -> "No se pudo completar la operación";
        };
        String ruta = req.getRequestURI().substring(req.getContextPath().length());
        if (ErroresAcceso.esApi(req) || ruta.startsWith("/ui/") || ruta.startsWith("/img/")
                || ruta.startsWith("/js/") || ruta.startsWith("/css/") || ruta.startsWith("/favicon")) {
            ErroresAcceso.json(res, estado, codigo, mensaje);
            return null;
        }
        res.setStatus(estado);
        model.addAttribute("errorTitulo", estado == 404 ? "Página no encontrada" : "No se pudo completar la operación");
        model.addAttribute("errorMensaje", mensaje);
        return "error";
    }
}
