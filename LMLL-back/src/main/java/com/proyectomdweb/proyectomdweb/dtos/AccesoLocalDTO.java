package com.proyectomdweb.proyectomdweb.dtos;

import jakarta.validation.constraints.*;

public record AccesoLocalDTO(
        @NotBlank @Email @Size(max = 150) String username,
        @NotBlank @Size(max = 72) String password) {
    public AccesoLocalDTO {
        username = com.proyectomdweb.proyectomdweb.model.Usuario.normalizar(username);
    }

    @Override
    public String toString() {
        return "AccesoLocalDTO";
    }

    @AssertTrue
    public boolean isPasswordDentroDelLimite() {
        return password == null || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72;
    }
}
