package com.proyectomdweb.proyectomdweb.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaController {
    @GetMapping(value = {"/", "/auth/login", "/auth/registro", "/auth/logout", "/auth/google/vincular",
            "/admin", "/admin/dashboard", "/mis-pedidos", "/mis-pedidos/{id}",
            "/acceso-denegado"}, produces = "text/html")
    public String interfaz() {
        return "forward:/ui/index.html";
    }

    @GetMapping({"/legacy", "/legacy/"})
    public String portadaAnterior() {
        return "index";
    }

    @GetMapping("/legacy/auth/login")
    public String loginAnterior() { return "login"; }

    @GetMapping("/legacy/auth/registro")
    public String registroAnterior() { return "registro"; }

    @GetMapping("/legacy/auth/logout")
    public String salidaAnterior() { return "logout"; }

    @GetMapping("/legacy/auth/google/vincular")
    public String googleAnterior() { return "google-vincular"; }
}
