package com.proyectomdweb.proyectomdweb.auth;

import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.repository.UsuarioRepository;
import com.proyectomdweb.proyectomdweb.service.*;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

abstract class ContratoAccesoLocal {
    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate db;
    @Autowired JwtService jwt;
    String email;
    String clave;
    Usuario usuario;
    final Set<String> limpiar = new HashSet<>();

    @BeforeEach
    void cuentaTemporal() {
        email = "prueba-" + UUID.randomUUID() + "@example.test";
        clave = UUID.randomUUID().toString();
        usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setNombre("Cuenta de prueba");
        usuario.setPassword(encoder.encode(clave));
        usuario = usuarios.saveAndFlush(usuario);
        limpiar.add(email);
    }

    @AfterEach
    void limpiar() {
        for (var correo : limpiar) {
            usuarios.findByEmail(correo).ifPresent(u -> {
                db.update("delete from sesiones_usuario where usuario_id=?", u.getId());
                usuarios.deleteById(u.getId());
            });
        }
        limpiar.clear();
    }

    private Cookie ultimaCookie(org.springframework.mock.web.MockHttpServletResponse res, String nombre) {
        return Arrays.stream(res.getCookies()).filter(c -> c.getName().equals(nombre))
                .reduce((anterior, ultima) -> ultima).orElseThrow();
    }

    class Navegador {
        Cookie csrf;
        Cookie sesion;

        Navegador() throws Exception {
            var respuesta = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                    .andExpect(cookie().secure("XSRF-TOKEN", true))
                    .andExpect(cookie().httpOnly("XSRF-TOKEN", false))
                    .andExpect(cookie().doesNotExist("JSESSIONID"))
                    .andExpect(header().string("Cache-Control", containsString("no-store"))).andReturn().getResponse();
            csrf = ultimaCookie(respuesta, "XSRF-TOKEN");
            assertThat(csrf).isNotNull();
        }

        MockHttpServletRequestBuilder enviar(MockHttpServletRequestBuilder req) {
            if (sesion != null) req.cookie(sesion);
            return req.cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue());
        }

        ResultActions login(String correo, String password) throws Exception {
            return mvc.perform(enviar(post("/api/auth/login").contentType("application/json")
                    .content("{\"username\":\"" + correo + "\",\"password\":\"" + password + "\"}")));
        }

        void ingresar() throws Exception {
            var res = login("  " + email.toUpperCase(Locale.ROOT) + "  ", clave).andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.rol").value("ROLE_CLIENTE"))
                    .andExpect(jsonPath("$.roles").value(contains("ROLE_CLIENTE", "ROLE_USER")))
                    .andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.token").doesNotExist())
                    .andExpect(jsonPath("$.jwt_token").doesNotExist())
                    .andExpect(cookie().httpOnly("jwt_token", true)).andExpect(cookie().secure("jwt_token", true))
                    .andExpect(cookie().path("jwt_token", "/")).andExpect(cookie().attribute("jwt_token", "SameSite", "Lax"))
                    .andExpect(cookie().maxAge("jwt_token", jwt.vigenciaSegundos()))
                    .andExpect(cookie().doesNotExist("JSESSIONID")).andReturn().getResponse();
            String anterior = csrf.getValue();
            csrf = ultimaCookie(res, "XSRF-TOKEN");
            sesion = res.getCookie("jwt_token");
            assertThat(csrf.getValue().equals(anterior)).isFalse();
        }
    }

    @Test
    void sesionCookieYConsultaDeUsuarioActual() throws Exception {
        var cliente = new Navegador();
        cliente.ingresar();
        mvc.perform(get("/api/auth/me").cookie(cliente.sesion)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(usuario.getId()))
                .andExpect(jsonPath("$.nombre").value("Cuenta de prueba"))
                .andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.googleId").doesNotExist())
                .andExpect(jsonPath("$.expiraEn").exists())
                .andExpect(header().string("Cache-Control", containsString("no-store")));
        var claims = jwt.leer(cliente.sesion.getValue());
        assertThat(claims.getId()).isNotBlank();
        assertThat(claims.getExpiration().toInstant().getEpochSecond() - claims.getIssuedAt().toInstant().getEpochSecond())
                .isEqualTo(jwt.vigenciaSegundos());
    }

    @Test
    void apiDistingueVisitanteYRolSinPermiso() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"))
                .andExpect(header().doesNotExist("Location"));
        var cliente = new Navegador();
        cliente.ingresar();
        mvc.perform(get("/api/admin/no-existe").cookie(cliente.sesion)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        mvc.perform(get("/productos")).andExpect(status().isOk());
    }

    @Test
    void loginRegistroYSalidaExigenCsrf() throws Exception {
        for (var ruta : List.of("/api/auth/login", "/api/auth/registro", "/api/auth/logout")) {
            mvc.perform(post(ruta).contentType("application/json").content("{}")).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("CSRF_INVALIDO"));
        }
        var cliente = new Navegador();
        mvc.perform(post("/api/auth/logout").cookie(cliente.csrf).header("X-XSRF-TOKEN", "incorrecto"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("CSRF_INVALIDO"));
        mvc.perform(post("/auth/logout")).andExpect(status().isForbidden());
    }

    @Test
    void registroNormalizaCorreoAsignaClienteYGuardaBcrypt() throws Exception {
        String correo = "alta-" + UUID.randomUUID() + "@example.test";
        limpiar.add(correo);
        var cliente = new Navegador();
        String datos = "{\"nombre\":\"Alta\",\"email\":\"  " + correo.toUpperCase(Locale.ROOT)
                + "  \",\"password\":\"" + clave + "\",\"rol\":\"ADMIN\",\"activo\":false}";
        var respuesta = mvc.perform(cliente.enviar(post("/api/auth/registro").contentType("application/json").content(datos)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value(correo))
                .andExpect(jsonPath("$.rol").value("ROLE_CLIENTE")).andExpect(jsonPath("$.token").doesNotExist())
                .andReturn().getResponse();
        var alta = usuarios.findByEmail(correo).orElseThrow();
        assertThat(alta.getRol()).isEqualTo(Rol.CLIENTE);
        assertThat(alta.isEnabled()).isTrue();
        assertThat(encoder.matches(clave, alta.getPassword())).isTrue();
        mvc.perform(get("/api/auth/me").cookie(respuesta.getCookie("jwt_token"))).andExpect(status().isOk());
        mvc.perform(cliente.enviar(post("/api/auth/registro").contentType("application/json").content(datos)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("CORREO_REGISTRADO"));
    }

    @Test
    void datosInvalidosNoSeReflejanEnErrores() throws Exception {
        var cliente = new Navegador();
        for (var datos : List.of("{}", "{", "{\"nombre\":\"Alta\",\"email\":\"x\",\"password\":\"abc\"}",
                "{\"nombre\":\"Alta\",\"email\":\"x@example.test\",\"password\":\"" + "á".repeat(37) + "\"}")) {
            mvc.perform(cliente.enviar(post("/api/auth/registro").contentType("application/json").content(datos)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                    .andExpect(jsonPath("$.trace").doesNotExist()).andExpect(jsonPath("$.password").doesNotExist());
        }
    }

    @Test
    void credencialesIncorrectasInexistentesYCuentaInactiva() throws Exception {
        var cliente = new Navegador();
        cliente.login(email, "incorrecta").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIALES_INVALIDAS"))
                .andExpect(cookie().doesNotExist("jwt_token"));
        cliente.login("no-" + email, clave).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIALES_INVALIDAS"));
        db.update("update usuarios set activo=false where id=?", usuario.getId());
        cliente.login(email, clave).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIALES_INVALIDAS"));
    }

    @Test
    void logoutRevocaSoloLaSesionActualYEvitaSuReutilizacion() throws Exception {
        var uno = new Navegador();
        var dos = new Navegador();
        uno.ingresar();
        dos.ingresar();
        Cookie antigua = uno.sesion;
        mvc.perform(get("/legacy/auth/logout").cookie(antigua)).andExpect(status().isOk())
                .andExpect(view().name("logout")).andExpect(cookie().doesNotExist("jwt_token"));
        mvc.perform(get("/api/auth/me").cookie(antigua)).andExpect(status().isOk());
        var respuesta = mvc.perform(uno.enviar(post("/api/auth/logout"))).andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("jwt_token", 0)).andExpect(cookie().path("jwt_token", "/"))
                .andExpect(cookie().secure("jwt_token", true)).andReturn().getResponse();
        assertThat(ultimaCookie(respuesta, "XSRF-TOKEN").getValue().equals(uno.csrf.getValue())).isFalse();
        mvc.perform(get("/api/auth/me").cookie(antigua)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").cookie(dos.sesion)).andExpect(status().isOk());
        uno.csrf = ultimaCookie(respuesta, "XSRF-TOKEN");
        mvc.perform(uno.enviar(post("/api/auth/logout"))).andExpect(status().isNoContent());
    }

    @Test
    void cuentaYPermisosSeRevisanEnCadaSolicitud() throws Exception {
        var cliente = new Navegador();
        cliente.ingresar();
        db.update("update usuarios set rol='ADMIN' where id=?", usuario.getId());
        mvc.perform(get("/api/auth/me").cookie(cliente.sesion)).andExpect(jsonPath("$.rol").value("ROLE_ADMIN"));
        db.update("update usuarios set activo=false where id=?", usuario.getId());
        mvc.perform(get("/api/auth/me").cookie(cliente.sesion)).andExpect(status().isUnauthorized());
    }

    @Test
    void caducidadServidorYTokenSeAplican() throws Exception {
        var cliente = new Navegador();
        cliente.ingresar();
        var claims = jwt.leer(cliente.sesion.getValue());
        db.update("update sesiones_usuario set creada_en=?, vence_en=? where id=?",
                LocalDateTime.now(ZoneOffset.UTC).minusHours(2), LocalDateTime.now(ZoneOffset.UTC).minusHours(1), claims.getId());
        mvc.perform(get("/api/auth/me").cookie(cliente.sesion)).andExpect(status().isUnauthorized())
                .andExpect(cookie().maxAge("jwt_token", 0));
        String vencido = jwt.generarToken(email, claims.getId(), Instant.now().minusSeconds(3600), Instant.now().minusSeconds(1));
        mvc.perform(get("/api/auth/me").cookie(new Cookie("jwt_token", vencido))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").cookie(new Cookie("jwt_token", "invalida"))).andExpect(status().isUnauthorized());
        mvc.perform(get("/productos").cookie(new Cookie("jwt_token", "invalida"))).andExpect(status().isOk());
    }

    @Test
    void formulariosV1UsanTokenOcultoYConservanAcceso() throws Exception {
        var pagina = mvc.perform(get("/legacy/auth/login")).andExpect(status().isOk()).andReturn().getResponse();
        var campo = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(pagina.getContentAsString());
        assertThat(campo.find()).isTrue();
        var respuesta = mvc.perform(post("/auth/login").cookie(pagina.getCookie("XSRF-TOKEN"))
                .param("_csrf", campo.group(1)).param("username", email).param("password", clave))
                .andExpect(redirectedUrl("/")).andReturn().getResponse();
        mvc.perform(get("/api/auth/me").cookie(respuesta.getCookie("jwt_token"))).andExpect(status().isOk());
        var registro = mvc.perform(get("/legacy/auth/registro")).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(registro.getContentAsString()).contains("name=\"_csrf\"");
    }

    @Test
    void corsNoAutorizaUnOrigenExterno() throws Exception {
        mvc.perform(options("/api/auth/me").header("Origin", "https://externo.example.test")
                .header("Access-Control-Request-Method", "GET"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
