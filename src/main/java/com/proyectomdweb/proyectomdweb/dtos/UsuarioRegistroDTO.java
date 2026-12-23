package com.proyectomdweb.proyectomdweb.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@lombok.ToString(onlyExplicitlyIncluded = true)
public class UsuarioRegistroDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 120)
    private String nombre;

    @NotBlank(message = "El correo es obligatorio")
    @Email   (message = "Formato de correo inválido")
    @Size(max = 150)
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres")
    private String password;

    // Opcionales (no llevan @NotBlank)
    @Size(max = 20)
    private String telefono;
    @Size(max = 255)
    private String direccion;

    public void setEmail(String email) {
        this.email = com.proyectomdweb.proyectomdweb.model.Usuario.normalizar(email);
    }

    @jakarta.validation.constraints.AssertTrue(message = "La contraseña supera el límite de 72 bytes")
    public boolean isPasswordDentroDelLimite() {
        return password == null || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72;
    }
}
