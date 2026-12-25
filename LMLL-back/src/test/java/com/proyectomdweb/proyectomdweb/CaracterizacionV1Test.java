package com.proyectomdweb.proyectomdweb;

import com.proyectomdweb.proyectomdweb.dtos.ProductoDTO;
import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.repository.*;
import jakarta.servlet.http.Cookie;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import java.util.Map;
import java.util.HashMap;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Referencia de V1. Solo los repositorios se sustituyen. MockMvc no envía el formulario a PayU. */
@ActiveProfiles("test")
@TestPropertySource("classpath:application-test.properties")
@SpringBootTest(properties = {
        "spring.docker.compose.enabled=false",
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "spring.jpa.hibernate.ddl-auto=none"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class CaracterizacionV1Test {
    private static final String CORREO = "cliente@example.test";
    private static final String CLAVE = "prueba-local";
    private static final String EXCEL = "/admin/estadisticas/exportar";

    @Autowired MockMvc mvc;
    @Autowired PasswordEncoder encoder;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean ProductoRepository productos;
    @MockitoBean CategoriaRepository categorias;
    @MockitoBean PedidoRepository pedidos;
    @MockitoBean VentaRepository ventas;
    @MockitoBean SesionUsuarioRepository sesiones;
    @MockitoBean ControlAltaAdminRepository controlAlta;
    @MockitoBean AuditoriaRepository auditoria;

    @BeforeEach
    void almacenamientoDeSesiones() {
        Map<String, SesionUsuario> datos = new HashMap<>();
        when(sesiones.save(any())).thenAnswer(i -> {
            SesionUsuario s = i.getArgument(0);
            datos.put(s.getId(), s);
            return s;
        });
        when(sesiones.findById(anyString())).thenAnswer(i -> Optional.ofNullable(datos.get(i.getArgument(0))));
        doAnswer(i -> datos.remove(i.getArgument(0))).when(sesiones).deleteById(anyString());
    }

    private Usuario cliente() {
        Usuario usuario = new Usuario();
        usuario.setId(17L);
        usuario.setEmail(CORREO);
        usuario.setNombre("Ana");
        return usuario;
    }

    private MockHttpServletRequestBuilder registro() {
        return post("/auth/registro").with(csrf()).param("nombre", "Ana").param("email", CORREO)
                .param("password", CLAVE).param("telefono", "900000000").param("direccion", "Calle 1");
    }

    @Test
    void altaGuardaDatosYProtegeLaClave() throws Exception {
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        mvc.perform(registro()).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/auth/login?exito=registro"));

        var alta = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(alta.capture());
        Usuario creado = alta.getValue();
        assertThat(creado.getEmail()).isEqualTo(CORREO);
        assertThat(creado.getNombre()).isEqualTo("Ana");
        assertThat(creado.getTelefono()).isEqualTo("900000000");
        assertThat(creado.getDireccion()).isEqualTo("Calle 1");
        assertThat(creado.getPassword()).isNotEqualTo(CLAVE);
        assertThat(encoder.matches(CLAVE, creado.getPassword())).isTrue();
    }

    @Test
    void altaRepetidaNoGuardaOtroUsuario() throws Exception {
        when(usuarios.findByEmail(CORREO)).thenReturn(Optional.of(cliente()));
        mvc.perform(registro()).andExpect(redirectedUrl("/auth/registro?error=email"));
        verify(usuarios, never()).save(any());
    }

    private Cookie iniciarSesion(String email, String destino) throws Exception {
        return iniciarSesion(email, destino, Rol.CLIENTE);
    }

    private Cookie iniciarSesion(String email, String destino, Rol rol) throws Exception {
        Usuario usuario = cliente();
        usuario.setEmail(email);
        usuario.setRol(rol);
        usuario.setPassword(encoder.encode(CLAVE));
        when(usuarios.findByEmail(email)).thenReturn(Optional.of(usuario));
        when(usuarios.findById(17L)).thenReturn(Optional.of(usuario));
        Cookie cookie = mvc.perform(post("/auth/login").with(csrf()).param("username", email).param("password", CLAVE))
                .andExpect(redirectedUrl(destino)).andExpect(cookie().httpOnly("jwt_token", true))
                .andExpect(cookie().maxAge("jwt_token", 1800))
                .andExpect(cookie().attribute("jwt_token", "SameSite", "Lax"))
                .andExpect(cookie().path("jwt_token", "/")).andReturn().getResponse().getCookie("jwt_token");
        assertThat(cookie.getValue()).isNotBlank();
        return cookie;
    }

    @Test
    void accesoAdministradorYSalida() throws Exception {
        Cookie sesion = iniciarSesion("interno@example.test", "/admin/dashboard", Rol.ADMIN);
        mvc.perform(get("/admin/productos").cookie(sesion))
                .andExpect(status().isOk()).andExpect(view().name("admin/lista-productos"));
        mvc.perform(post("/auth/logout").with(csrf()).cookie(sesion)).andExpect(redirectedUrl("/"))
                .andExpect(cookie().maxAge("jwt_token", 0)).andExpect(cookie().path("jwt_token", "/"));
    }

    @Test
    void cookieInvalidaPermiteVisitaPublicaSinDarAccesoAlPanel() throws Exception {
        Cookie invalida = new Cookie("jwt_token", "sesion-invalida");
        mvc.perform(get("/productos").cookie(invalida)).andExpect(status().isOk())
                .andExpect(view().name("productos"));
        mvc.perform(get(EXCEL).cookie(invalida)).andExpect(redirectedUrl("/auth/login"));
        verify(ventas, never()).findAll();
    }

    @Test
    void elCorreoHistoricoNoConcedePermisos() throws Exception {
        Cookie sesion = iniciarSesion("admin@email.com", "/");
        mvc.perform(get(EXCEL).cookie(sesion)).andExpect(status().isForbidden());
    }

    @Test
    void claveIncorrectaNoEmiteCookie() throws Exception {
        Usuario usuario = cliente();
        usuario.setPassword(encoder.encode(CLAVE));
        when(usuarios.findByEmail(CORREO)).thenReturn(Optional.of(usuario));
        mvc.perform(post("/auth/login").with(csrf()).param("username", CORREO).param("password", "incorrecta"))
                .andExpect(redirectedUrl("/auth/login?error=true")).andExpect(cookie().doesNotExist("jwt_token"));
    }

    private final Categoria categoria = Categoria.builder().id(8L).nombre("Abrigos").build();
    private final Producto prenda = Producto.builder().id(42L).nombre("Saco azul").categoria(categoria)
            .genero("Unisex").precioBase(new BigDecimal("59.00")).disponibilidad(true).imagenUrl("/img/azul.jpg").build();

    @Test
    void catalogoPublicoYFiltroPorCategoria() throws Exception {
        when(categorias.findAll()).thenReturn(List.of(categoria));
        when(productos.findAllConCategoria()).thenReturn(List.of(prenda));
        when(productos.filtrarPorGeneroYCategoria("Mujer", 8L)).thenReturn(List.of(prenda));
        var esperado = new ProductoDTO(42L, "Saco azul", "Unisex", "/img/azul.jpg",
                new BigDecimal("59.00"), true, 8L, "Abrigos");

        mvc.perform(get("/productos")).andExpect(status().isOk()).andExpect(view().name("productos"))
                .andExpect(model().attribute("productos", List.of(esperado)))
                .andExpect(content().string(containsString("Abrigos")))
                .andExpect(content().string(containsString("Saco azul")));
        mvc.perform(get("/productos/ajax").param("genero", "Mujer").param("categoriaId", "8"))
                .andExpect(view().name("productos :: lista-productos"))
                .andExpect(content().string(containsString("Saco azul")));
        mvc.perform(get("/productos/ajax").param("categoriaId", "0"))
                .andExpect(model().attribute("productos", List.of()));
        verify(productos).filtrarPorGeneroYCategoria("Unisex", null);
    }

    private MockHttpServletRequestBuilder guardar(String precio) {
        return post("/admin/productos/guardar").with(csrf()).param("nombre", "Saco verde").param("genero", "Unisex")
                .param("imagenUrl", "/img/verde.jpg").param("precioBase", precio)
                .param("disponibilidad", "true").param("categoriaId", "8");
    }

    @Test
    void administradorCreaYEditaLaMismaPrenda() throws Exception {
        when(categorias.findById(8L)).thenReturn(Optional.of(categoria));
        when(productos.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));
        mvc.perform(guardar("60.00").with(user("admin").roles("ADMIN")))
                .andExpect(redirectedUrl("/admin/productos")).andExpect(flash().attributeExists("exito"));
        var alta = ArgumentCaptor.forClass(Producto.class);
        verify(productos).save(alta.capture());
        Producto creado = alta.getValue();
        assertThat(creado.getId()).isNull();
        assertThat(creado.getNombre()).isEqualTo("Saco verde");
        assertThat(creado.getCategoria()).isSameAs(categoria);
        assertThat(creado.getPrecioBase()).isEqualByComparingTo("60.00");

        creado.setId(42L);
        when(productos.findById(42L)).thenReturn(Optional.of(creado));
        mvc.perform(guardar("75.50").param("id", "42").with(user("admin").roles("ADMIN")))
                .andExpect(redirectedUrl("/admin/productos"));
        verify(productos, times(2)).save(same(creado));
        assertThat(creado.getPrecioBase()).isEqualByComparingTo("75.50");
        assertThat(creado.getId()).isEqualTo(42L);
    }

    @Test
    void precioCeroNoSeGuarda() throws Exception {
        mvc.perform(guardar("0").with(user("admin").roles("ADMIN")))
                .andExpect(redirectedUrl("/admin/productos/nuevo")).andExpect(flash().attributeExists("error"));
        verify(productos, never()).save(any());
    }

    @Test
    void clienteSinPermisoParaCambiarPreciosNiDescargarVentas() throws Exception {
        Cookie sesion = iniciarSesion(CORREO, "/");
        mvc.perform(guardar("10").cookie(sesion)).andExpect(status().isForbidden());
        mvc.perform(get(EXCEL).cookie(sesion)).andExpect(status().isForbidden());
        verify(productos, never()).save(any());
        verify(ventas, never()).findAll();
    }

    @ParameterizedTest
    @CsvSource({"BOLETA,B001", "FACTURA,F001"})
    void pedidoPendienteAntesDePayU(TipoComprobante tipo, String serie) throws Exception {
        Cookie sesion = iniciarSesion(CORREO, "/");
        when(pedidos.save(any(Pedido.class))).thenAnswer(i -> {
            Pedido pedido = i.getArgument(0);
            assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
            pedido.setId(31L);
            return pedido;
        });
        when(ventas.save(any(Venta.class))).thenAnswer(i -> {
            Venta venta = i.getArgument(0);
            assertThat(venta.getPedido().getId()).isEqualTo(31L);
            venta.setId(93L);
            return venta;
        });

        mvc.perform(post("/pago/procesar-local").with(csrf()).cookie(sesion)
                        .param("total", "99.90").param("tipoComprobante", tipo.name()))
                .andExpect(status().isOk()).andExpect(view().name("payu-redirect"))
                .andExpect(content().string(not(containsString("name=\"_csrf\""))))
                .andExpect(model().attribute("referenceCode", "LMLL-VENTA-93"))
                .andExpect(model().attribute("currency", "PEN"))
                .andExpect(model().attribute("buyerEmail", CORREO))
                .andExpect(model().attribute("test", "1"))
                .andExpect(model().attribute("merchantId", "100"))
                .andExpect(model().attribute("accountId", "200"))
                .andExpect(model().attribute("responseUrl", "http://localhost:8080/pago/respuesta"))
                .andExpect(content().string(containsString("https://sandbox.checkout.payulatam.com/")))
                .andExpect(content().string(containsString("LMLL-VENTA-93")))
                .andExpect(content().string(containsString("99.90")));

        var pedido = ArgumentCaptor.forClass(Pedido.class);
        var venta = ArgumentCaptor.forClass(Venta.class);
        var orden = inOrder(pedidos, ventas);
        orden.verify(pedidos).save(pedido.capture());
        orden.verify(ventas).save(venta.capture());
        verifyNoMoreInteractions(pedidos, ventas);
        assertThat(pedido.getValue().getUsuarioId()).isEqualTo(17L);
        assertThat(pedido.getValue().getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(pedido.getValue().getTotal()).isEqualByComparingTo("99.90");
        Venta registrada = venta.getValue();
        assertThat(registrada.getPedido()).isSameAs(pedido.getValue());
        assertThat(registrada.getTipoComprobante()).isEqualTo(tipo);
        assertThat(registrada.getSerieCorrelativo()).matches(serie + "-[0-9]{6}");
        assertThat(registrada.getSubtotal()).isEqualByComparingTo("84.66");
        assertThat(registrada.getIgv()).isEqualByComparingTo("15.24");
        assertThat(registrada.getTotal()).isEqualByComparingTo("99.90");
        assertThat(registrada.getMetodoPago()).isNull();
        assertThat(registrada.getFechaAcreditacion()).isNull();
    }

    @Test
    void retornoSinAprobacionMantienePendientePeroLaVistaIndicaRechazo() throws Exception {
        Venta pendiente = venta(81, EstadoPedido.PENDIENTE, null);
        when(ventas.findById(81L)).thenReturn(Optional.of(pendiente));

        // Solo se caracteriza el retorno local de V1. La pasarela no interviene.
        mvc.perform(get("/pago/respuesta").param("referenceCode", "LMLL-VENTA-81")
                        .param("transactionState", "7").param("lapPaymentMethod", "EFECTIVO"))
                .andExpect(view().name("pago-resultado"))
                .andExpect(model().attribute("status", "RECHAZADO"))
                .andExpect(content().string(containsString("rechazada o se encuentra pendiente")));
        assertThat(pendiente.getPedido().getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
        verify(pedidos, never()).save(any());
        verify(ventas, never()).save(any());
    }

    @Test
    void panelCuentaPendientesYSumaSoloPagados() throws Exception {
        when(pedidos.countByEstado(EstadoPedido.PENDIENTE)).thenReturn(2L);
        when(ventas.sumarTotalIngresosPorEstado(EstadoPedido.PAGADO)).thenReturn(new BigDecimal("118.00"));
        mvc.perform(get("/legacy/admin/dashboard").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(view().name("admin/dashboard"))
                .andExpect(model().attribute("pedidosPendientes", 2L))
                .andExpect(model().attribute("totalIngresos", new BigDecimal("118.00")));
        verify(pedidos).countByEstado(EstadoPedido.PENDIENTE);
        verify(ventas).sumarTotalIngresosPorEstado(EstadoPedido.PAGADO);
        verifyNoMoreInteractions(pedidos, ventas);
    }

    private Venta venta(long id, EstadoPedido estado, MetodoPago medio) {
        Pedido pedido = new Pedido();
        pedido.setEstado(estado);
        Venta venta = new Venta();
        venta.setPedido(pedido);
        venta.setId(id);
        venta.setTipoComprobante(TipoComprobante.BOLETA);
        venta.setSerieCorrelativo("B001-0000" + id);
        venta.setMetodoPago(medio);
        venta.setSubtotal(new BigDecimal("100.00"));
        venta.setIgv(new BigDecimal("18.00"));
        venta.setTotal(new BigDecimal("118.00"));
        return venta;
    }

    @Test
    void excelIncluyeVentasPendientesYPagadasSinColumnaEstado() throws Exception {
        Venta pendiente = venta(81, EstadoPedido.PENDIENTE, null);
        Venta pagada = venta(82, EstadoPedido.PAGADO, MetodoPago.EFECTIVO);
        pagada.setFechaEmision(LocalDateTime.of(2026, 5, 8, 21, 7));
        when(ventas.findAll()).thenReturn(List.of(pendiente, pagada));

        byte[] contenido = mvc.perform(get(EXCEL).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=Reporte_Ventas_LMLL.xlsx"))
                .andReturn().getResponse().getContentAsByteArray();

        try (var libro = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
            var hoja = libro.getSheet("Reporte de Ventas LMLL");
            assertThat(hoja.getPhysicalNumberOfRows()).isEqualTo(3);
            assertThat(hoja.getRow(0).cellIterator()).toIterable().extracting(celda -> celda.getStringCellValue())
                    .containsExactly("ID Venta", "Fecha de Emisión", "Comprobante", "Serie/Correlativo",
                            "Método Pago", "Subtotal", "IGV", "Total");
            var primera = hoja.getRow(1);
            assertThat(primera.getCell(0).getNumericCellValue()).isEqualTo(81);
            assertThat(primera.getCell(1).getStringCellValue()).isEqualTo("N/A");
            assertThat(primera.getCell(4).getStringCellValue()).isEqualTo("N/A");
            var segunda = hoja.getRow(2);
            assertThat(segunda.getCell(0).getNumericCellValue()).isEqualTo(82);
            assertThat(segunda.getCell(1).getStringCellValue()).isEqualTo("08/05/2026 16:07");
            assertThat(segunda.getCell(2).getStringCellValue()).isEqualTo("BOLETA");
            assertThat(segunda.getCell(3).getStringCellValue()).isEqualTo("B001-000082");
            assertThat(segunda.getCell(4).getStringCellValue()).isEqualTo("EFECTIVO");
            assertThat(segunda.getCell(5).getNumericCellValue()).isEqualTo(100);
            assertThat(segunda.getCell(6).getNumericCellValue()).isEqualTo(18);
            assertThat(segunda.getCell(7).getNumericCellValue()).isEqualTo(118);
        }
    }
}
