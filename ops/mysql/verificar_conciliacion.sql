-- Solo lectura. Seleccionar el destino o su restauración en el servidor de ensayo.
-- El origen es la copia restaurada v1_ensayo. Se comparan claves y valores por fila,
-- además de cardinalidad para detectar filas nuevas y omisiones compensadas.
WITH diferencias AS (
    SELECT 'usuarios' entidad, a.id FROM v1_ensayo.usuarios a LEFT JOIN usuarios b ON b.id=a.id
    WHERE b.id IS NULL OR NOT ((BINARY a.nombre,BINARY LOWER(TRIM(a.email)),a.telefono,a.direccion,
        CONVERT_TZ(a.fecha_registro,'-05:00','+00:00')) <=>
        (BINARY b.nombre,BINARY b.email,b.telefono,b.direccion,b.fecha_registro))
        OR b.activo<>0 OR b.rol<>'CLIENTE' OR b.google_id IS NOT NULL
        OR NOT (b.password <=> 'CUENTA_DESHABILITADA')
    UNION ALL SELECT 'categorias',a.id FROM v1_ensayo.categorias a LEFT JOIN categorias b ON b.id=a.id
    WHERE b.id IS NULL OR BINARY a.nombre<>BINARY b.nombre
    UNION ALL SELECT 'productos',a.id FROM v1_ensayo.productos a LEFT JOIN productos b ON b.id=a.id
    WHERE b.id IS NULL OR NOT ((a.categoria_id,BINARY a.nombre,a.genero,BINARY a.imagen_url,a.precio_base,a.disponibilidad)
        <=> (b.categoria_id,BINARY b.nombre,b.genero,BINARY b.imagen_url,b.precio_base,b.disponibilidad))
    UNION ALL SELECT 'variantes',a.id FROM v1_ensayo.producto_detalles a LEFT JOIN producto_detalles b ON b.id=a.id
    WHERE b.id IS NULL OR b.reservado<>0 OR b.version<>0 OR NOT (
        (a.producto_id,BINARY a.codigo,BINARY a.nombre_completo,a.talla,a.color,a.marca,a.descripcion,BINARY a.imagen_url,a.stock,a.precio_base,a.precio_adicional)
        <=> (b.producto_id,BINARY b.codigo,BINARY b.nombre_completo,b.talla,b.color,b.marca,b.descripcion,BINARY b.imagen_url,b.stock,b.precio_base,b.precio_adicional))
    UNION ALL SELECT 'pedidos',a.id FROM v1_ensayo.pedidos a LEFT JOIN pedidos b ON b.id=a.id
    LEFT JOIN (SELECT pedido_id,MIN(fecha_pedido) fecha FROM v1_ensayo.pedido_detalles GROUP BY pedido_id) l ON l.pedido_id=a.id
    LEFT JOIN v1_ensayo.ventas v ON v.pedido_id=a.id
    WHERE b.id IS NULL OR b.usuario_id<>a.usuario_id OR b.estado<>a.estado OR b.total<>a.total
        OR b.subtotal<>a.total OR b.descuento<>0 OR b.costo_envio<>0
        OR NOT (b.fecha_pedido <=> CONVERT_TZ(l.fecha,'-05:00','+00:00'))
        OR b.origen_fecha<>IF(l.fecha IS NULL,'V1_SIN_FECHA','V1_PRIMERA_LINEA')
        OR b.historico_incompleto<>(l.fecha IS NULL OR v.id IS NULL OR v.fecha_emision IS NULL
           OR NOT EXISTS(SELECT 1 FROM v1_ensayo.ventas_detalles d WHERE d.venta_id=v.id))
    UNION ALL SELECT 'pedido_items',a.id FROM v1_ensayo.pedido_detalles a
    LEFT JOIN pedido_items b ON b.id=a.id JOIN v1_ensayo.producto_detalles x ON x.id=a.producto_detalle_id
    WHERE b.id IS NULL OR b.origen<>'V1_LINEA_Y_CATALOGO' OR NOT (
        (a.pedido_id,a.producto_detalle_id,a.cantidad,a.precio_unitario,a.cantidad*a.precio_unitario,
         CONVERT_TZ(a.fecha_pedido,'-05:00','+00:00'),BINARY x.codigo,x.nombre_completo,x.talla,x.color)
        <=> (b.pedido_id,b.producto_detalle_id,b.cantidad,b.precio_unitario,b.subtotal,
             b.fecha_pedido,BINARY b.sku,b.nombre,b.talla,b.color))
    UNION ALL SELECT 'ventas',a.id FROM v1_ensayo.ventas a LEFT JOIN ventas b ON b.id=a.id
    JOIN v1_ensayo.pedidos p ON p.id=a.pedido_id
    WHERE b.id IS NULL OR b.origen<>'V1' OR b.fecha_acreditacion IS NOT NULL OR NOT (
        (a.pedido_id,a.tipo_comprobante,BINARY a.serie_correlativo,a.subtotal,a.igv,a.total,
         CONVERT_TZ(a.fecha_emision,'-05:00','+00:00'),IF(p.estado IN ('PAGADO','ENVIADO'),a.metodo_pago,NULL))
        <=> (b.pedido_id,b.tipo_comprobante,BINARY b.serie_correlativo,b.subtotal,b.igv,b.total,b.fecha_emision,b.metodo_pago))
    UNION ALL SELECT 'ventas_detalles',a.id FROM v1_ensayo.ventas_detalles a LEFT JOIN ventas_detalles b ON b.id=a.id
    WHERE b.id IS NULL OR b.origen<>'V1_DETALLE_CONTABLE' OR NOT (
        (a.venta_id,a.producto_detalle_id,a.cantidad,a.precio_unitario,a.subtotal)
        <=> (b.venta_id,b.producto_detalle_id,b.cantidad,b.precio_unitario,b.subtotal))
)
SELECT COUNT(*) INTO @filas_distintas FROM diferencias;

SET @diferencias = @filas_distintas
    + ABS(CAST((SELECT COUNT(*) FROM v1_ensayo.usuarios) AS SIGNED)-(SELECT COUNT(*) FROM usuarios))
    + ABS(CAST((SELECT COUNT(*) FROM v1_ensayo.categorias) AS SIGNED)-(SELECT COUNT(*) FROM categorias))
    + ABS(CAST((SELECT COUNT(*) FROM v1_ensayo.productos) AS SIGNED)-(SELECT COUNT(*) FROM productos))
    + ABS(CAST((SELECT COUNT(*) FROM v1_ensayo.producto_detalles) AS SIGNED)-(SELECT COUNT(*) FROM producto_detalles))
    + ABS(CAST((SELECT COUNT(*) FROM v1_ensayo.pedidos) AS SIGNED)-(SELECT COUNT(*) FROM pedidos))
    + ABS(CAST((SELECT COUNT(*) FROM v1_ensayo.pedido_detalles) AS SIGNED)-(SELECT COUNT(*) FROM pedido_items))
    + ABS(CAST((SELECT COUNT(*) FROM v1_ensayo.ventas) AS SIGNED)-(SELECT COUNT(*) FROM ventas))
    + ABS(CAST((SELECT COUNT(*) FROM v1_ensayo.ventas_detalles) AS SIGNED)-(SELECT COUNT(*) FROM ventas_detalles));
SELECT @diferencias AS diferencias;

-- Período de emisión en hora peruana. No sumar dos veces las unidades.
SELECT fuente, estado, periodo, 'PEN' moneda, COUNT(*) pedidos, COUNT(venta_id) ventas,
       SUM(total_pedido) bruto, SUM(base) base, SUM(igv) igv, SUM(total_venta) total_venta
FROM (
    SELECT 'V1' fuente,p.estado,IFNULL(DATE_FORMAT(v.fecha_emision,'%Y-%m'),'SIN_FECHA') periodo,
           v.id venta_id,p.total total_pedido,v.subtotal base,v.igv,v.total total_venta
    FROM v1_ensayo.pedidos p LEFT JOIN v1_ensayo.ventas v ON v.pedido_id=p.id
    UNION ALL
    SELECT 'DESTINO',p.estado,IFNULL(DATE_FORMAT(CONVERT_TZ(v.fecha_emision,'+00:00','-05:00'),'%Y-%m'),'SIN_FECHA'),
           v.id,p.total,v.subtotal,v.igv,v.total
    FROM pedidos p LEFT JOIN ventas v ON v.pedido_id=p.id
) detalle GROUP BY fuente,estado,periodo ORDER BY estado,periodo,fuente;
