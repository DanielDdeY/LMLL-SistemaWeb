-- Solo ensayar.py, tras el control del origen y con un destino temporal vacío.
-- La transacción incluye el cotejo final. Sin confirmación explícita se revierte al cerrar.
START TRANSACTION WITH CONSISTENT SNAPSHOT;
CREATE TEMPORARY TABLE control_conversion (
    control VARCHAR(50) PRIMARY KEY,
    fallos BIGINT NOT NULL CHECK (fallos=0)
);
INSERT INTO control_conversion VALUES
('destino de ensayo', IF(DATABASE() IN ('h12_destino','h12_casos') AND @ensayo_v1=1,0,1)),
('migraciones', IF((SELECT COUNT(*) FROM flyway_schema_history WHERE success=1
    AND version IN ('001','002','003','004','005','006'))=6,0,1)),
('sin datos', (SELECT COUNT(*) FROM usuarios)+(SELECT COUNT(*) FROM categorias)
    +(SELECT COUNT(*) FROM productos)+(SELECT COUNT(*) FROM producto_detalles)
    +(SELECT COUNT(*) FROM pedidos)+(SELECT COUNT(*) FROM pedido_items)
    +(SELECT COUNT(*) FROM ventas)+(SELECT COUNT(*) FROM ventas_detalles));

-- No se transfieren contraseñas ni permisos. Las cuentas del ensayo no pueden iniciar sesión.
INSERT INTO usuarios (id,nombre,email,password,telefono,direccion,fecha_registro,rol,activo)
SELECT id,nombre,LOWER(TRIM(email)),'CUENTA_DESHABILITADA',telefono,direccion,
       CONVERT_TZ(fecha_registro,'-05:00','+00:00'),'CLIENTE',FALSE
FROM v1_ensayo.usuarios;

INSERT INTO categorias (id,nombre) SELECT id,nombre FROM v1_ensayo.categorias;
INSERT INTO productos (id,categoria_id,nombre,genero,imagen_url,precio_base,disponibilidad)
SELECT id,categoria_id,nombre,genero,imagen_url,precio_base,disponibilidad FROM v1_ensayo.productos;
INSERT INTO producto_detalles
    (id,producto_id,nombre_completo,codigo,imagen_url,marca,talla,color,descripcion,
     stock,precio_base,precio_adicional,reservado,version)
SELECT id,producto_id,nombre_completo,codigo,imagen_url,marca,talla,color,descripcion,
       stock,precio_base,precio_adicional,0,0
FROM v1_ensayo.producto_detalles;

-- V1 solo conoce el total. El subtotal comercial se conserva por el mismo importe,
-- sin imputar descuentos, transporte ni movimientos de almacén retrospectivos.
INSERT INTO pedidos
    (id,usuario_id,estado,codigo_seguimiento,clave_operacion,fecha_pedido,origen_fecha,
     subtotal,descuento,costo_envio,total,historico_incompleto)
SELECT p.id,p.usuario_id,p.estado,UUID(),CONCAT('V1-PEDIDO-',p.id),
       CONVERT_TZ(l.inicio,'-05:00','+00:00'),
       IF(l.inicio IS NULL,'V1_SIN_FECHA','V1_PRIMERA_LINEA'),p.total,0,0,p.total,
       (l.inicio IS NULL OR v.id IS NULL OR v.fecha_emision IS NULL
        OR NOT EXISTS (SELECT 1 FROM v1_ensayo.ventas_detalles d WHERE d.venta_id=v.id))
FROM v1_ensayo.pedidos p
LEFT JOIN (SELECT pedido_id, MIN(fecha_pedido) inicio FROM v1_ensayo.pedido_detalles GROUP BY pedido_id) l
       ON l.pedido_id=p.id
LEFT JOIN v1_ensayo.ventas v ON v.pedido_id=p.id;

-- El texto de variante se toma de la copia de catálogo de V1. Solo la línea acredita
-- su cantidad, precio unitario y fecha. El subtotal bruto se deriva de esa línea.
INSERT INTO pedido_items
    (id,pedido_id,producto_detalle_id,sku,nombre,talla,color,cantidad,precio_unitario,subtotal,fecha_pedido,origen)
SELECT l.id,l.pedido_id,l.producto_detalle_id,d.codigo,d.nombre_completo,d.talla,d.color,
       l.cantidad,l.precio_unitario,l.cantidad*l.precio_unitario,
       CONVERT_TZ(l.fecha_pedido,'-05:00','+00:00'),'V1_LINEA_Y_CATALOGO'
FROM v1_ensayo.pedido_detalles l JOIN v1_ensayo.producto_detalles d ON d.id=l.producto_detalle_id;

INSERT INTO ventas
    (id,pedido_id,tipo_comprobante,serie_correlativo,metodo_pago,
     fecha_emision,fecha_acreditacion,subtotal,igv,total,origen)
SELECT v.id,v.pedido_id,v.tipo_comprobante,v.serie_correlativo,
       IF(p.estado IN ('PAGADO','ENVIADO'),v.metodo_pago,NULL),
       CONVERT_TZ(v.fecha_emision,'-05:00','+00:00'),NULL,v.subtotal,v.igv,v.total,'V1'
FROM v1_ensayo.ventas v JOIN v1_ensayo.pedidos p ON p.id=v.pedido_id;

-- No recalcular la base de IGV desde el precio unitario redondeado.
INSERT INTO ventas_detalles (id,venta_id,producto_detalle_id,cantidad,precio_unitario,subtotal,origen)
SELECT id,venta_id,producto_detalle_id,cantidad,precio_unitario,subtotal,'V1_DETALLE_CONTABLE'
FROM v1_ensayo.ventas_detalles;
