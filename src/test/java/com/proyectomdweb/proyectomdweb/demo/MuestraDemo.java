package com.proyectomdweb.proyectomdweb.demo;

import com.proyectomdweb.proyectomdweb.model.EstadoPedido;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import static com.proyectomdweb.proyectomdweb.model.EstadoPedido.*;

@Component
@Profile("demo")
@RequiredArgsConstructor
public class MuestraDemo implements ApplicationRunner {
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    private final Environment env;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (db.queryForObject("select count(*) from auditoria where accion='DEMO_V2_CARGADA'", Integer.class) > 0) {
            return;
        }
        for (String tabla : List.of("usuarios", "categorias", "zonas_envio", "cupones", "reclamaciones",
                "notificaciones", "auditoria")) {
            if (db.queryForObject("select count(*) from " + tabla, Integer.class) != 0) {
                throw new IllegalStateException("La muestra requiere una base vacía");
            }
        }

        var ahora = LocalDateTime.now(ZoneOffset.UTC);
        var inicio = ahora.minusDays(30);
        cuentas(inicio);
        var sql = new ResourceDatabasePopulator(new ClassPathResource("db/demo/catalogo.sql"));
        sql.setSqlScriptEncoding(StandardCharsets.UTF_8.name());
        sql.execute(db.getDataSource());
        db.update("""
                insert into movimientos_stock (producto_detalle_id, usuario_id, clave_evento, tipo, cantidad, fecha)
                select id, 2, 'DEMO-INICIO', 'REPOSICION', stock, ? from producto_detalles where stock > 0
                """, inicio);
        db.update("""
                insert into tarifas_envio (id,zona_id,vigente_desde,costo,gratis_desde)
                values (1,1,?,12,299),(2,2,?,15,299),(3,3,?,25,299)
                """, inicio, inicio, inicio);
        db.update("""
                insert into cupones (codigo,tipo,valor,minimo,inicio,fin,cupos,activo) values
                ('DEMO10','PORCENTAJE',10,40,?,?,10,true),('EXPIRADO','FIJO',5,40,?,?,5,true)
                """, inicio, ahora.plusDays(30), inicio, ahora.minusDays(1));

        pedido(1, 4, PENDIENTE, ahora, null);
        pedido(2, 5, PAGADO, ahora.minusHours(3), "EFECTIVO");
        pedido(3, 9, ENVIADO, ahora.minusDays(2), "TARJETA_CREDITO");
        pedido(4, 11, ENTREGADO, ahora.minusDays(7), "YAPE");
        pedido(5, 6, CANCELADO, ahora.minusDays(9), null);

        db.update("insert into favoritos (usuario_id,producto_id,fecha) values (3,1,?)", ahora);
        db.update("""
                insert into resenas (usuario_id,producto_id,calificacion,comentario,fecha)
                values (3,6,5,'La talla coincide con la descripción.',?)
                """, ahora.minusDays(1));
        db.update("""
                insert into reclamaciones (codigo,usuario_id,nombre,email,tipo,contenido,estado,creada_en,vence_en)
                values ('DEMO-R1',3,'Cliente demo','cliente@example.test','RECLAMO',
                        'Solicito revisar el empaque del envío de prueba.','PENDIENTE',?,?)
                """, ahora, ahora.plusDays(15));
        db.update("insert into auditoria (accion,entidad,entidad_id,fecha) values ('DEMO_V2_CARGADA','MUESTRA',1,?)",
                ahora);
    }

    private void cuentas(LocalDateTime fecha) {
        var usadas = new HashSet<String>();
        int id = 0;
        for (String rol : List.of("ADMIN", "ALMACENERO", "CLIENTE")) {
            String clave = env.getProperty("DEMO_" + rol + "_PASSWORD", "");
            if (clave.strip().length() < 12 || clave.getBytes(StandardCharsets.UTF_8).length > 72 || !usadas.add(clave)) {
                throw new IllegalStateException("Usa tres claves de prueba distintas de 12 caracteres a 72 bytes");
            }
            db.update("""
                    insert into usuarios (id,nombre,email,password,rol,activo,fecha_registro) values (?,?,?,?,?,true,?)
                    """, ++id, rol + " demo", rol.toLowerCase(Locale.ROOT) + "@example.test",
                    encoder.encode(clave), rol, fecha);
        }
    }

    private void pedido(int id, int variante, EstadoPedido estado, LocalDateTime fecha, String medio) {
        boolean pagado = medio != null;
        var cierre = estado == PENDIENTE ? null : fecha.plusMinutes(5);
        var cobro = pagado ? cierre : null;
        var envio = estado == ENVIADO || estado == ENTREGADO ? fecha.plusDays(1) : null;
        var entrega = estado == ENTREGADO ? fecha.plusDays(3) : null;
        var vence = fecha.plusDays(1);
        var precio = db.queryForObject("select precio_base + precio_adicional from producto_detalles where id=?",
                BigDecimal.class, variante);
        var costo = db.queryForObject("select costo from tarifas_envio where id=1", BigDecimal.class);
        var total = precio.add(costo);
        db.update("""
                insert into pedidos (id,usuario_id,estado,codigo_seguimiento,clave_operacion,fecha_pedido,origen_fecha,
                    fecha_envio,fecha_entrega,fecha_cancelacion,direccion_envio,distrito,provincia,departamento,
                    tarifa_id,subtotal,descuento,costo_envio,total,historico_incompleto)
                values (?,3,?,?,?,?,'TIENDA',?,?,?,'Dirección ficticia','Lima','Lima','Lima',1,?,0,?,?,false)
                """, id, estado.name(), "DEMO-P" + id, "DEMO-OP" + id, fecha, envio, entrega,
                estado == CANCELADO ? cierre : null, precio, costo, total);
        db.update("""
                insert into pedido_items (pedido_id,producto_detalle_id,sku,nombre,talla,color,cantidad,
                    precio_unitario,subtotal,fecha_pedido,origen)
                select ?,id,codigo,nombre_completo,talla,color,1,?,?,?,'TIENDA' from producto_detalles where id=?
                """, id, precio, precio, fecha, variante);

        var base = sinIgv(total);
        db.update("""
                insert into ventas (id,pedido_id,tipo_comprobante,serie_correlativo,metodo_pago,fecha_emision,
                    fecha_acreditacion,subtotal,igv,total,origen) values (?,?,'BOLETA',?,?,?,?,?,?,?,'TIENDA')
                """, id, id, "DEMO-B" + id, medio, cobro, cobro, base, total.subtract(base), total);
        db.update("""
                insert into ventas_detalles (venta_id,producto_detalle_id,cantidad,precio_unitario,subtotal,origen)
                values (?,?,1,?,?,'TIENDA')
                """, id, variante, precio, sinIgv(precio));
        db.update("""
                insert into intentos_pago (id,pedido_id,referencia,ambiente,estado,moneda,importe,creado_en,vence_en,cerrado_en)
                values (?,?,?,'SANDBOX',?,'PEN',?,?,?,?)
                """, id, id, "DEMO-REF" + id, pagado ? "APROBADO" : estado.name(), total, fecha, vence, cierre);
        if (pagado) {
            db.update("""
                    insert into eventos_pago (intento_id,clave_evento,transaccion_payu,estado,importe,moneda,
                        recibido_en,procesado_en,pedido_acreditado_id) values (?,?,?,'APROBADO',?,'PEN',?,?,?)
                    """, id, "DEMO-E" + id, "DEMO-T" + id, total, cierre, cierre, id);
        }

        db.update("""
                insert into reservas_stock (pedido_id,producto_detalle_id,cantidad,estado,creada_en,vence_en,cerrada_en)
                values (?,?,1,?,?,?,?)
                """, id, variante, pagado ? "CONSUMIDA" : cierre == null ? "ACTIVA" : "LIBERADA", fecha, vence, cierre);
        movimiento(id, variante, "RESERVA", fecha);
        if (cierre != null) {
            movimiento(id, variante, pagado ? "CONSUMO" : "LIBERACION", cierre);
        }
        db.update("update producto_detalles set stock=stock-?, reservado=?, version=version+1 where id=?",
                pagado ? 1 : 0, cierre == null ? 1 : 0, variante);
    }

    private void movimiento(int pedido, int variante, String tipo, LocalDateTime fecha) {
        db.update("""
                insert into movimientos_stock (producto_detalle_id,pedido_id,clave_evento,tipo,cantidad,fecha)
                values (?,?,?,?,1,?)
                """, variante, pedido, "DEMO-M" + pedido, tipo, fecha);
    }

    private static BigDecimal sinIgv(BigDecimal importe) {
        return importe.divide(new BigDecimal("1.18"), 2, RoundingMode.HALF_UP);
    }
}
