package com.proyectomdweb.proyectomdweb.auth;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.test.context.*;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

abstract class ContratoInterfaz extends ContratoAccesoLocal {
    @Test
    void rutasAngularYVistasDeRespaldoCoexisten() throws Exception {
        for (String ruta : new String[]{"/", "/auth/login", "/auth/registro", "/auth/logout",
                "/auth/google/vincular", "/admin/dashboard", "/mis-pedidos"}) {
            mvc.perform(get(ruta).accept("text/html")).andExpect(status().isOk())
                    .andExpect(forwardedUrl("/ui/index.html"));
        }
        mvc.perform(get("/ui/index.html")).andExpect(status().isOk())
                .andExpect(content().string(containsString("<app-root>")))
                .andExpect(content().string(not(containsString("cdn.jsdelivr.net"))))
                .andExpect(content().string(not(containsString("fonts.googleapis.com"))));
        mvc.perform(get("/productos")).andExpect(status().isOk()).andExpect(view().name("productos"));
        mvc.perform(get("/carrito")).andExpect(status().isOk()).andExpect(view().name("carrito"));
        mvc.perform(get("/legacy/auth/login")).andExpect(status().isOk()).andExpect(view().name("login"));
    }

    @Test
    void recursosAusentesNoSeConviertenEnLaAplicacion() throws Exception {
        for (String ruta : new String[]{"/ui/inexistente.js", "/ui/inexistente.css", "/img/inexistente.png"}) {
            mvc.perform(get(ruta)).andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith("application/json"))
                    .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"))
                    .andExpect(content().string(not(containsString("<app-root>"))));
        }
    }

    @Test
    void apiAusenteConservaJsonYNoRevelaDatosDeConsulta() throws Exception {
        var cliente = new Navegador();
        cliente.ingresar();
        String privado = UUID.randomUUID().toString();
        mvc.perform(get("/api/no-existe").cookie(cliente.sesion).param("password", privado))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"))
                .andExpect(content().string(not(containsString(privado))))
                .andExpect(content().string(not(containsString("<html"))));
        mvc.perform(cliente.enviar(post("/api/interfaz/inicio"))).andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.codigo").value("METODO_NO_PERMITIDO"));
    }

    @Test
    void inicioEsPublicoYSoloIncluyeDatosDelCatalogo() throws Exception {
        mvc.perform(get("/api/interfaz/inicio")).andExpect(status().isOk())
                .andExpect(jsonPath("$.productos").isArray()).andExpect(jsonPath("$.categorias").isArray())
                .andExpect(jsonPath("$.usuarios").doesNotExist()).andExpect(jsonPath("$.sesiones").doesNotExist());
        mvc.perform(get("/api/interfaz/panel")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void clienteNoAccedeAlResumenOperativo() throws Exception {
        var cliente = new Navegador();
        cliente.ingresar();
        mvc.perform(get("/api/interfaz/panel").cookie(cliente.sesion)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
    }

    @Test
    void almaceneroNoRecibeTotalesFinancierosPeroAdminSi() throws Exception {
        var navegador = new Navegador();
        navegador.ingresar();
        db.update("update usuarios set rol='ALMACENERO' where id=?", usuario.getId());
        mvc.perform(get("/api/interfaz/panel").cookie(navegador.sesion)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProductos").isNumber()).andExpect(jsonPath("$.pedidosPendientes").isNumber())
                .andExpect(jsonPath("$.totalIngresos").doesNotExist()).andExpect(jsonPath("$.totalClientes").doesNotExist());
        db.update("update usuarios set rol='ADMIN' where id=?", usuario.getId());
        mvc.perform(get("/api/interfaz/panel").cookie(navegador.sesion)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIngresos").isNumber()).andExpect(jsonPath("$.totalClientes").isNumber());
    }
    @Test
    void fechaTecnicaUtcConservaLaHoraAlConsultarPorJdbcYJpa() throws Exception {
        var cliente = new Navegador();
        cliente.ingresar();
        String clave = UUID.randomUUID().toString();
        db.update("""
                insert into pedidos (usuario_id,estado,codigo_seguimiento,clave_operacion,fecha_pedido,origen_fecha,
                    subtotal,descuento,costo_envio,total,historico_incompleto)
                values (?,'PENDIENTE',?,?,?,'TIENDA',40,0,0,40,false)
                """, usuario.getId(), clave, clave, java.time.LocalDateTime.of(2026, 12, 23, 12, 0));
        Long id = db.queryForObject("select id from pedidos where clave_operacion=?", Long.class, clave);
        try {
            mvc.perform(get("/api/pedidos/" + id).cookie(cliente.sesion)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.fechaPedido").value("2026-12-23T12:00:00"));
        } finally {
            db.update("delete from pedidos where id=?", id);
        }
    }
}
