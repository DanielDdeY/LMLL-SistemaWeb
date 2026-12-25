package com.proyectomdweb.proyectomdweb.auth;

import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.service.GoogleTokenVerifier;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

abstract class ContratoGoogleAcceso extends ContratoAccesoLocal {
    @MockitoBean GoogleTokenVerifier google;

    @Test
    void googleCreaClienteSinClaveLocalYNuncaPromuevePorCorreo() throws Exception {
        String correo = "google-" + UUID.randomUUID() + "@example.test";
        limpiar.add(correo);
        var identidad = new GoogleTokenVerifier.Identidad("sub-" + UUID.randomUUID(), correo, "Google prueba");
        when(google.verificar("identidad-prueba")).thenReturn(identidad);
        var cliente = new Navegador();
        var res = mvc.perform(cliente.enviar(post("/api/auth/google").contentType("application/json")
                .content("{\"credential\":\"identidad-prueba\"}"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ROLE_CLIENTE")).andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(cookie().httpOnly("jwt_token", true)).andReturn().getResponse();
        var nuevo = usuarios.findByEmail(correo).orElseThrow();
        assertThat(nuevo.getPassword()).isNull();
        assertThat(nuevo.getGoogleId()).isEqualTo(identidad.subject());
        mvc.perform(get("/api/auth/me").cookie(res.getCookie("jwt_token"))).andExpect(status().isOk());
        when(google.verificar("correo-existente")).thenReturn(
                new GoogleTokenVerifier.Identidad("otro-sub", email, "Otra identidad"));
        mvc.perform(cliente.enviar(post("/api/auth/google").contentType("application/json")
                .content("{\"credential\":\"correo-existente\"}"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("GOOGLE_VINCULACION_REQUERIDA"));
        assertThat(usuarios.findById(usuario.getId()).orElseThrow().getGoogleId()).isNull();
    }

    @Test
    void vincularExigeSesionCorreoCoincidenteYSinIdentidadAjena() throws Exception {
        var cliente = new Navegador();
        cliente.ingresar();
        var identidad = new GoogleTokenVerifier.Identidad("sub-" + UUID.randomUUID(), email, "Vinculada");
        when(google.verificar("vincular")).thenReturn(identidad);
        mvc.perform(cliente.enviar(post("/api/auth/google/vincular").contentType("application/json")
                .content("{\"credential\":\"vincular\"}"))).andExpect(status().isNoContent());
        assertThat(usuarios.findById(usuario.getId()).orElseThrow().getRol()).isEqualTo(Rol.CLIENTE);
        when(google.verificar("otra")).thenReturn(new GoogleTokenVerifier.Identidad("otro", "otra@example.test", "Otra"));
        mvc.perform(cliente.enviar(post("/api/auth/google/vincular").contentType("application/json")
                .content("{\"credential\":\"otra\"}"))).andExpect(status().isConflict());
        var anonimo = new Navegador();
        mvc.perform(anonimo.enviar(post("/api/auth/google/vincular").contentType("application/json")
                .content("{\"credential\":\"vincular\"}"))).andExpect(status().isUnauthorized());
        verify(google, times(1)).verificar("vincular");
    }

    @Test
    void identidadVinculadaReutilizaCuentaYRespetaInactividad() throws Exception {
        String sub = "google-" + UUID.randomUUID();
        db.update("update usuarios set google_id=?,rol='ALMACENERO' where id=?", sub, usuario.getId());
        when(google.verificar("retorno")).thenReturn(new GoogleTokenVerifier.Identidad(sub, email, "Google"));
        var cliente = new Navegador();
        mvc.perform(cliente.enviar(post("/api/auth/google").contentType("application/json")
                .content("{\"credential\":\"retorno\"}"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(usuario.getId())).andExpect(jsonPath("$.rol").value("ROLE_ALMACENERO"));
        db.update("update usuarios set activo=false where id=?", usuario.getId());
        mvc.perform(cliente.enviar(post("/api/auth/google").contentType("application/json")
                .content("{\"credential\":\"retorno\"}"))).andExpect(status().isUnauthorized());
    }

    @Test
    void googleExigeCsrfYExponeErroresControlados() throws Exception {
        mvc.perform(post("/api/auth/google").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("CSRF_INVALIDO"));
        var cliente = new Navegador();
        when(google.verificar("invalida")).thenThrow(new GoogleTokenVerifier.CredencialInvalida());
        mvc.perform(cliente.enviar(post("/api/auth/google").contentType("application/json")
                .content("{\"credential\":\"invalida\"}"))).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("GOOGLE_CREDENCIAL_INVALIDA"));
        when(google.verificar("sin-servicio")).thenThrow(new GoogleTokenVerifier.NoDisponible());
        mvc.perform(cliente.enviar(post("/api/auth/google").contentType("application/json")
                .content("{\"credential\":\"sin-servicio\"}"))).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("GOOGLE_NO_DISPONIBLE"));
    }
}
