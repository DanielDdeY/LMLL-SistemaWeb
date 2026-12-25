package com.proyectomdweb.proyectomdweb;

import com.proyectomdweb.proyectomdweb.model.*;
import com.proyectomdweb.proyectomdweb.repository.UsuarioRepository;
import com.proyectomdweb.proyectomdweb.service.PresentacionDatosService;
import com.proyectomdweb.proyectomdweb.service.VentaPresentacionService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource("classpath:application-test.properties")
@Transactional
class PersistenciaTest {
    @Autowired EntityManager em;
    @Autowired UsuarioRepository usuarios;
    @Autowired VentaPresentacionService ventas;
    @Autowired PresentacionDatosService informes;

    private Usuario cliente() {
        Usuario cliente = new Usuario();
        cliente.setNombre("Prueba");
        cliente.setEmail("  Cliente@EXAMPLE.Test ");
        cliente.setGoogleId("identidad-de-prueba");
        return usuarios.saveAndFlush(cliente);
    }

    @Test
    void altaNormalizadaYVentaPendienteSinMedioNiAcreditacion() {
        Usuario cliente = cliente();
        Venta venta = ventas.crearVentaInicialPendiente(new BigDecimal("118.00"), "BOLETA", cliente);
        em.flush();
        em.clear();

        Usuario recuperado = usuarios.findByEmail("cliente@example.test").orElseThrow();
        assertThat(recuperado.getRol()).isEqualTo(Rol.CLIENTE);
        assertThat(recuperado.getFechaRegistro()).isNotNull();
        Venta guardada = em.find(Venta.class, venta.getId());
        assertThat(guardada.getPedido().getUsuario()).isSameAs(recuperado);
        assertThat(guardada.getPedido().getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(guardada.getPedido().getCodigoSeguimiento()).isNotBlank();
        assertThat(guardada.getPedido().getClaveOperacion()).isNotBlank();
        assertThat(guardada.getMetodoPago()).isNull();
        assertThat(guardada.getFechaAcreditacion()).isNull();
        assertThat(guardada.getSubtotal()).isEqualByComparingTo("100.00");
        assertThat(guardada.getIgv()).isEqualByComparingTo("18.00");
        assertThat(ventas.obtenerTotalIngresosReales()).isEqualByComparingTo("0");
    }

    @Test
    void elCorteDeLimaIncluyeElUltimoMicrosegundoYExcluyeElMesSiguiente() {
        Usuario comprador = cliente();
        Venta anterior = ventas.crearVentaInicialPendiente(new BigDecimal("118.00"), "BOLETA", comprador);
        Venta siguiente = ventas.crearVentaInicialPendiente(new BigDecimal("59.00"), "FACTURA", comprador);
        LocalDateTime medianocheEnUtc = LocalDateTime.of(2027, 1, 1, 5, 0);
        ventas.completarVentaExitosa(anterior, "efectivo");
        ventas.completarVentaExitosa(siguiente, "yape");
        anterior.setFechaAcreditacion(medianocheEnUtc.minusNanos(1000));
        siguiente.setFechaAcreditacion(medianocheEnUtc);
        em.flush();
        em.clear();

        assertThat(informes.obtenerIngresosMensuales(2026, 12).get(30).total()).isEqualByComparingTo("118");
        assertThat(informes.obtenerIngresosAnuales(2026).get(11).total()).isEqualByComparingTo("118");
        assertThat(informes.obtenerIngresosAnuales(2027).get(0).total()).isEqualByComparingTo("59");
    }

    @Test
    void soloElHistoricoPagadoPuedeUsarEmisionSinAcreditacion() {
        Usuario comprador = cliente();
        for (int i = 0; i < 3; i++) {
            Venta v = ventas.crearVentaInicialPendiente(new BigDecimal("118.00"), "BOLETA", comprador);
            if (i < 2) v.getPedido().setEstado(EstadoPedido.PAGADO);
            v.setFechaEmision(LocalDateTime.of(2026, 1, 1, 3, 0));
            em.flush();
            if (i != 1) {
                em.createNativeQuery("UPDATE ventas SET origen = 'V1' WHERE id = ?1")
                        .setParameter(1, v.getId()).executeUpdate();
            }
        }
        em.clear();
        assertThat(informes.obtenerIngresosMensuales(2025, 12).get(30).total()).isEqualByComparingTo("118");
        assertThat(informes.obtenerIngresosAnuales(2026).get(0).total()).isEqualByComparingTo("0");
        assertThat(em.createQuery("select count(v) from Venta v where v.fechaAcreditacion is not null", Long.class)
                .getSingleResult()).isZero();
    }
}
