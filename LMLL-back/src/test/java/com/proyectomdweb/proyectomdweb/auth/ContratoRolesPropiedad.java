package com.proyectomdweb.proyectomdweb.auth;

import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.service.PedidoAccesoService;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.*;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

abstract class ContratoRolesPropiedad extends ContratoAccesoLocal {
    @Autowired PedidoAccesoService propiedad;
    Long pedido;
    Long otroUsuario;
    Long categoria;
    Long producto;

    @BeforeEach
    void recursosDePrueba() {
        String otroCorreo = "otro-" + UUID.randomUUID() + "@example.test";
        limpiar.add(otroCorreo);
        var otro = new Usuario();
        otro.setEmail(otroCorreo);
        otro.setNombre("Otro cliente");
        otro.setPassword(encoder.encode(UUID.randomUUID().toString()));
        otroUsuario = usuarios.saveAndFlush(otro).getId();
        db.update("""
                insert into pedidos (usuario_id,estado,codigo_seguimiento,clave_operacion,origen_fecha,
                    subtotal,descuento,costo_envio,total,historico_incompleto)
                values (?,'PENDIENTE',?,?,'TIENDA',40,0,0,40,false)
                """, otroUsuario, UUID.randomUUID().toString(), UUID.randomUUID().toString());
        pedido = db.queryForObject("select id from pedidos where usuario_id=?", Long.class, otroUsuario);
        db.update("insert into categorias(nombre) values (?)", "Prueba-" + UUID.randomUUID());
        categoria = db.queryForObject("select max(id) from categorias", Long.class);
        db.update("""
                insert into productos (categoria_id,nombre,genero,imagen_url,precio_base,disponibilidad)
                values (?,'Prenda de prueba','Unisex','/img/prueba.jpg',40,true)
                """, categoria);
        producto = db.queryForObject("select max(id) from productos", Long.class);
    }

    @AfterEach
    void retirarRecursos() {
        if (pedido != null) db.update("delete from pedidos where id=?", pedido);
        if (producto != null) db.update("delete from productos where id=?", producto);
        if (categoria != null) db.update("delete from categorias where id=?", categoria);
        SecurityContextHolder.clearContext();
    }

    private void rol(Rol rol) {
        db.update("update usuarios set rol=? where id=?", rol.name(), usuario.getId());
    }

    @Test
    void clienteSoloConsultaSusPedidosYNoAceptaOtroTitular() throws Exception {
        var cliente = new Navegador();
        cliente.ingresar();
        mvc.perform(get("/api/pedidos/" + pedido).cookie(cliente.sesion)).andExpect(status().isNotFound());
        mvc.perform(get("/api/pedidos").cookie(cliente.sesion).param("usuarioId", otroUsuario.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get("/api/admin/pedidos/" + pedido).cookie(cliente.sesion)).andExpect(status().isForbidden());
        mvc.perform(get("/api/pedidos").cookie(cliente.sesion).param("cantidad", "500")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/pedidos").cookie(cliente.sesion).param("pagina", "2147483647").param("cantidad", "50"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/pedidos").cookie(cliente.sesion).param("pagina", "texto")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/pedidos/no-numerico").cookie(cliente.sesion)).andExpect(status().isBadRequest());
        db.update("update pedidos set usuario_id=? where id=?", usuario.getId(), pedido);
        mvc.perform(get("/api/pedidos/" + pedido).cookie(cliente.sesion)).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE")).andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.pinHash").doesNotExist());
    }

    @Test
    void permisoOperativoPermiteLecturaPeroNuncaFinanzas() throws Exception {
        rol(Rol.ALMACENERO);
        var almacen = new Navegador();
        var respuesta = almacen.login(email, clave).andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ROLE_ALMACENERO"))
                .andExpect(jsonPath("$.permisos").value(org.hamcrest.Matchers.hasItem("productos.editar")))
                .andReturn().getResponse();
        var cookie = respuesta.getCookie("jwt_token");
        mvc.perform(get("/api/admin/pedidos/" + pedido).cookie(cookie)).andExpect(status().isOk());
        mvc.perform(get("/api/pedidos/" + pedido).cookie(cookie)).andExpect(status().isNotFound());
        mvc.perform(get("/legacy/admin/dashboard").cookie(cookie)).andExpect(status().isOk())
                .andExpect(model().attributeDoesNotExist("totalIngresos", "totalClientes"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Ventas e Ingresos"))));
        mvc.perform(get("/admin/productos").cookie(cookie)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("/admin/productos/eliminar/"))));
        mvc.perform(get("/admin/estadisticas/exportar").cookie(cookie)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/ingresos/mes").cookie(cookie)).andExpect(status().isForbidden());
    }

    @Test
    void almaceneroEditaPeroNoPuedeDarDeBajaNiEliminar() throws Exception {
        rol(Rol.ALMACENERO);
        var almacen = new Navegador();
        var res = almacen.login(email, clave).andExpect(status().isOk()).andReturn().getResponse();
        almacen.sesion = res.getCookie("jwt_token");
        mvc.perform(almacen.enviar(post("/admin/productos/guardar")).param("id", producto.toString())
                .param("nombre", "Prenda editada").param("genero", "Unisex").param("imagenUrl", "/img/prueba.jpg")
                .param("precioBase", "41").param("disponibilidad", "true").param("categoriaId", categoria.toString()))
                .andExpect(redirectedUrl("/admin/productos"));
        assertThat(db.queryForObject("select nombre from productos where id=?", String.class, producto)).isEqualTo("Prenda editada");
        mvc.perform(almacen.enviar(post("/admin/productos/guardar")).param("id", producto.toString())
                .param("nombre", "Prenda editada").param("genero", "Unisex").param("imagenUrl", "/img/prueba.jpg")
                .param("precioBase", "41").param("disponibilidad", "false").param("categoriaId", categoria.toString()))
                .andExpect(status().isForbidden());
        mvc.perform(almacen.enviar(post("/admin/productos/eliminar/" + producto))).andExpect(status().isForbidden());
        assertThat(db.queryForObject("select disponibilidad from productos where id=?", Boolean.class, producto)).isTrue();
    }

    @Test
    void administradorConservaEliminacionProtegidaPorPost() throws Exception {
        rol(Rol.ADMIN);
        var admin = new Navegador();
        var res = admin.login(email, clave).andExpect(status().isOk()).andReturn().getResponse();
        admin.sesion = res.getCookie("jwt_token");
        mvc.perform(get("/admin/productos/eliminar/" + producto).cookie(admin.sesion)).andExpect(status().isMethodNotAllowed());
        assertThat(db.queryForObject("select count(*) from productos where id=?", Integer.class, producto)).isOne();
        mvc.perform(admin.enviar(post("/admin/productos/eliminar/" + producto))).andExpect(redirectedUrl("/admin/productos"));
        assertThat(db.queryForObject("select count(*) from productos where id=?", Integer.class, producto)).isZero();
    }

    @Test
    void servicioTambienRechazaLaSuplantacionDelTitular() {
        var auth = new UsernamePasswordAuthenticationToken(usuario, null, usuario.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
        assertThatThrownBy(() -> propiedad.propio(pedido, otroUsuario))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }
}
