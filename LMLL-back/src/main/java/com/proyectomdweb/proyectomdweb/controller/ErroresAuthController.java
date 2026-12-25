package com.proyectomdweb.proyectomdweb.controller;

import org.springframework.http.*;
import com.proyectomdweb.proyectomdweb.service.GoogleTokenVerifier;
import com.proyectomdweb.proyectomdweb.service.GoogleCuentaService;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.converter.HttpMessageNotReadableException;

@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = ApiAuthController.class)
public class ErroresAuthController {
    public record Error(String codigo, String mensaje) {}

    private ResponseEntity<Error> error(int status, String codigo, String mensaje) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(new Error(codigo, mensaje));
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Error> credenciales() {
        return error(401, "CREDENCIALES_INVALIDAS", "Correo o contraseña incorrectos");
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    ResponseEntity<Error> entrada() {
        return error(400, "DATOS_INVALIDOS", "Revisa los datos enviados y los límites de los campos");
    }

    @ExceptionHandler(ApiAuthController.CorreoRegistradoException.class)
    ResponseEntity<Error> duplicado() {
        return error(409, "CORREO_REGISTRADO", "Ya existe una cuenta con ese correo");
    }
    @ExceptionHandler(GoogleTokenVerifier.CredencialInvalida.class)
    ResponseEntity<Error> googleInvalido() {
        return error(401, "GOOGLE_CREDENCIAL_INVALIDA", "La identidad de Google no fue aceptada");
    }

    @ExceptionHandler(GoogleTokenVerifier.NoDisponible.class)
    ResponseEntity<Error> googleNoDisponible() {
        return error(503, "GOOGLE_NO_DISPONIBLE", "El acceso con Google no está disponible");
    }

    @ExceptionHandler(GoogleCuentaService.VinculacionRequerida.class)
    ResponseEntity<Error> requiereVincular() {
        return error(409, "GOOGLE_VINCULACION_REQUERIDA", "Accede a tu cuenta local para vincular Google");
    }

    @ExceptionHandler({GoogleCuentaService.Conflicto.class, org.springframework.dao.DataIntegrityViolationException.class})
    ResponseEntity<Error> googleConflicto() {
        return error(409, "CUENTA_EN_CONFLICTO", "No se pudo asociar esta identidad con la cuenta");
    }
}
