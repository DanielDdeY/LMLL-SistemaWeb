package com.proyectomdweb.proyectomdweb.demo;

import com.proyectomdweb.proyectomdweb.model.EstadoPedido;
import com.proyectomdweb.proyectomdweb.model.Pedido;
import com.proyectomdweb.proyectomdweb.repository.PedidoRepository;
import com.proyectomdweb.proyectomdweb.repository.ProductoDetalleRepository;
import com.proyectomdweb.proyectomdweb.repository.UsuarioRepository;
import java.sql.SQLException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.*;

// Solo mediante ops/mysql/probar_demo.py. No se permite sustituir MySQL por H2.
@SpringBootTest(properties = {
        "spring.datasource.url=${DEMO_MYSQL_URL}",
        "spring.datasource.hikari.jdbc-url=${DEMO_MYSQL_URL}",
        "spring.datasource.hikari.connection-init-sql=SET time_zone = '+00:00'",
        "spring.datasource.username=app",
        "spring.datasource.password=${DEMO_MYSQL_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@ActiveProfiles("demo")
class MysqlDemoIT {
    @Autowired JdbcTemplate db;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired PedidoRepository pedidos;
    @Autowired ProductoDetalleRepository variantes;
    @Autowired PlatformTransactionManager tx;

    private int numero(String sql) {
        return db.queryForObject(sql, Integer.class);
    }

    @Test
    void muestraCompletaConUnPedidoPorEstado() {
        assertThat(db.queryForObject("select version()", String.class)).startsWith("8.4.");
        assertThat(db.queryForObject("select database()", String.class)).isEqualTo("lmll_demo");
        assertThat(usuarios.count()).isEqualTo(3);
        assertThat(numero("select count(distinct rol) from usuarios")).isEqualTo(3);
        assertThat(numero("select count(*) from categorias")).isEqualTo(3);
        assertThat(numero("select count(*) from productos")).isEqualTo(6);
        assertThat(numero("select count(*) from productos where not disponibilidad")).isOne();
        assertThat(variantes.count()).isEqualTo(12);
        assertThat(numero("select count(*) from producto_detalles where stock=0")).isOne();
        assertThat(numero("select count(*) from producto_detalles where stock=1")).isOne();
        assertThat(numero("select count(*) from producto_detalles where stock between 2 and 25")).isOne();
        assertThat(pedidos.count()).isEqualTo(5);
        for (var estado : EstadoPedido.values()) {
            assertThat(pedidos.countByEstado(estado)).isOne();
        }
        assertThat(numero("select count(*) from cupones where utc_timestamp() between inicio and fin and activo")).isOne();
        assertThat(numero("select count(*) from cupones where fin < utc_timestamp()")).isOne();
        assertThat(numero("select count(*) from zonas_envio z join tarifas_envio t on t.zona_id=z.id")).isEqualTo(3);
        for (var tabla : Set.of("resenas", "favoritos", "reclamaciones", "auditoria")) {
            assertThat(numero("select count(*) from " + tabla)).isOne();
        }
    }

    @Test
    void ventasReservasYMovimientosCuadran() {
        assertThat(numero("""
                select count(*) from pedidos p join ventas v on v.pedido_id=p.id
                join intentos_pago i on i.pedido_id=p.id join pedido_items l on l.pedido_id=p.id
                join ventas_detalles d on d.venta_id=v.id and d.producto_detalle_id=l.producto_detalle_id
                join reservas_stock r on r.pedido_id=p.id and r.producto_detalle_id=l.producto_detalle_id
                left join eventos_pago e on e.pedido_acreditado_id=p.id and e.intento_id=i.id
                where p.total=v.total and p.total=i.importe and p.subtotal=l.subtotal
                and d.precio_unitario=l.precio_unitario and r.cantidad=l.cantidad and
                ((p.estado in ('PENDIENTE','CANCELADO') and v.metodo_pago is null and v.fecha_acreditacion is null
                  and e.id is null and i.estado=p.estado and r.estado=if(p.estado='PENDIENTE','ACTIVA','LIBERADA'))
                or (p.estado in ('PAGADO','ENVIADO','ENTREGADO') and v.metodo_pago is not null
                  and v.fecha_acreditacion is not null and r.estado='CONSUMIDA' and i.estado='APROBADO'
                  and e.importe=v.total and e.estado='APROBADO'))
                """)).isEqualTo(5);
        assertThat(numero("select count(*) from ventas where metodo_pago='EFECTIVO'")).isOne();
        assertThat(numero("""
                select count(*) from producto_detalles d where
                d.stock <> (select coalesce(sum(case tipo when 'REPOSICION' then cantidad
                    when 'CONSUMO' then -cantidad else 0 end),0) from movimientos_stock where producto_detalle_id=d.id)
                or d.reservado <> (select coalesce(sum(if(tipo='RESERVA',cantidad,-cantidad)),0)
                    from movimientos_stock where producto_detalle_id=d.id and tipo<>'REPOSICION')
                or d.reservado <> (select coalesce(sum(cantidad),0) from reservas_stock
                    where producto_detalle_id=d.id and estado='ACTIVA')
                """)).isZero();
    }

    @Test
    @Transactional
    void pedidosSoloDelTitularConPaginacion() {
        db.update("""
                insert into usuarios (nombre,email,password,rol,activo)
                values ('Temporal','otro@example.test',?,'CLIENTE',true)
                """, encoder.encode(UUID.randomUUID().toString()));
        long otro = usuarios.findByEmail("otro@example.test").orElseThrow().getId();
        assertThat(pedidos.findByIdAndUsuarioId(1L, otro)).isEmpty();
        assertThat(pedidos.findByIdAndUsuarioId(1L, 3L)).isPresent();
        var pagina = PageRequest.of(0, 2);
        assertThat(pedidos.findByUsuarioIdOrderByFechaPedidoDescIdDesc(otro, pagina)).isEmpty();
        var primera = pedidos.findByUsuarioIdOrderByFechaPedidoDescIdDesc(3L, pagina);
        assertThat(primera.getTotalElements()).isEqualTo(5);
        assertThat(primera.getContent()).extracting(Pedido::getId).containsExactly(1L, 2L);
    }

    @Test
    @Transactional
    void rechazaCantidadesInvalidasYAgotados() {
        assertThat(variantes.incrementarReservado(1L, 1)).isZero();
        assertThat(variantes.incrementarReservado(2L, 0)).isZero();
        assertThat(variantes.incrementarReservado(2L, -1)).isZero();
        assertThat(variantes.incrementarReservado(2L, 2)).isZero();
        assertThat(variantes.incrementarReservado(4L, 31)).isZero();
        assertThat(variantes.incrementarReservado(4L, 30)).isOne();
    }

    @Test
    void dosTransaccionesCompitenPorLaUltimaUnidad() throws Exception {
        var barrera = new CyclicBarrier(2);
        var conexiones = ConcurrentHashMap.<Integer>newKeySet();
        Callable<Integer> competidor = () -> new TransactionTemplate(tx).execute(status -> {
            conexiones.add(numero("select connection_id()"));
            try {
                barrera.await(10, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            return variantes.incrementarReservado(2L, 1);
        });
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(competidor);
            var b = pool.submit(competidor);
            assertThat(new int[]{a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(1, 0);
            assertThat(conexiones).hasSize(2);
            var finalizado = variantes.findById(2L).orElseThrow();
            assertThat(finalizado.getStock()).isOne();
            assertThat(finalizado.getReservado()).isOne();
            assertThat(finalizado.getVersion()).isOne();
        } finally {
            db.update("update producto_detalles set reservado=0, version=0 where id=2");
        }
    }

    @Test
    @Transactional
    void restriccionesRealesDeMysql() {
        rechaza(3819, "update producto_detalles set reservado=stock+1 where id=2");
        rechaza(3819, "update pedidos set total=total+1 where id=1");
        rechaza(3819, "update reservas_stock set estado='CONSUMIDA' where pedido_id=1");
        rechaza(1452, "update favoritos set usuario_id=999999");
        rechaza(1062, "update producto_detalles set codigo='SUD-CAP-S' where id=2");
        rechaza(1062, "update pedidos set clave_operacion='DEMO-OP1' where id=2");
        rechaza(1062, "update ventas set pedido_id=1 where pedido_id=5");
        rechaza(1062, "insert into favoritos (usuario_id,producto_id) values (3,1)");
        rechaza(1062, "update eventos_pago set clave_evento='DEMO-E2' where intento_id=3");
        rechaza(1062, """
                insert into eventos_pago (intento_id,clave_evento,transaccion_payu,estado,importe,moneda,
                    procesado_en,pedido_acreditado_id)
                select intento_id,'OTRO',transaccion_payu,estado,importe,moneda,procesado_en,pedido_acreditado_id
                from eventos_pago where intento_id=2
                """);
    }

    private void rechaza(int codigo, String sql) {
        assertThatThrownBy(() -> db.update(sql)).isInstanceOfSatisfying(DataAccessException.class, ex ->
                assertThat(((SQLException) ex.getMostSpecificCause()).getErrorCode()).isEqualTo(codigo));
    }
}
