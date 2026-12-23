package com.proyectomdweb.proyectomdweb.controller;

import com.proyectomdweb.proyectomdweb.dtos.UsuarioRegistroDTO;
import com.proyectomdweb.proyectomdweb.service.AccesoWebService;
import com.proyectomdweb.proyectomdweb.service.UsuarioService;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AccesoWebService acceso;
    private final UsuarioService usuarios;

    @GetMapping("/login")
    public String mostrarLogin() {
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String username, @RequestParam String password,
                        HttpServletRequest req, HttpServletResponse res) {
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            return "redirect:/auth/login?error=true";
        }
        try {
            var sesion = acceso.ingresar(username, password, req, res);
            return sesion.usuario().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))
                    ? "redirect:/admin/dashboard" : "redirect:/";
        } catch (AuthenticationException ex) {
            return "redirect:/auth/login?error=true";
        }
    }

    @GetMapping("/logout")
    public String confirmarSalida() {
        return "logout";
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest req, HttpServletResponse res) {
        acceso.salir(req, res);
        return "redirect:/";
    }

    @GetMapping("/registro")
    public String mostrarRegistro() {
        return "registro";
    }

    @PostMapping("/registro")
    public String registro(@Valid @ModelAttribute UsuarioRegistroDTO datos, BindingResult errores) {
        if (errores.hasErrors()) return "redirect:/auth/registro?error=datos";
        if (usuarios.existePorEmail(datos.getEmail())) return "redirect:/auth/registro?error=email";
        try {
            usuarios.registrarNuevoUsuario(datos);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            if (usuarios.existePorEmail(datos.getEmail())) return "redirect:/auth/registro?error=email";
            throw ex;
        }
        return "redirect:/auth/login?exito=registro";
    }
}
