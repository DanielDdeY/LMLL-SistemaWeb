package com.proyectomdweb.proyectomdweb.controller;

import org.springframework.http.*;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.converter.HttpMessageNotReadableException;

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
}
