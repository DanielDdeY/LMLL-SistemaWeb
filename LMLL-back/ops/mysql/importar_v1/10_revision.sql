-- Ejecutar sobre la copia restaurada en v1_ensayo. Solo se exponen claves internas.
WITH
personas AS (
    SELECT id, COUNT(*) OVER (PARTITION BY LOWER(TRIM(email)) COLLATE utf8mb4_unicode_ci) AS n
    FROM usuarios
),
series AS (
    SELECT id, COUNT(*) OVER (PARTITION BY TRIM(serie_correlativo) COLLATE utf8mb4_unicode_ci) AS n
    FROM ventas
),
lineas AS (
    SELECT pedido_id, SUM(cantidad * precio_unitario) AS bruto FROM pedido_detalles GROUP BY pedido_id
),
contabilidad AS (
    SELECT venta_id, SUM(subtotal) AS base FROM ventas_detalles GROUP BY venta_id
),
unidades AS (
    SELECT pedido_id, producto_detalle_id, SUM(cantidad) AS cantidad FROM (
        SELECT pedido_id, producto_detalle_id, cantidad FROM pedido_detalles
        UNION ALL
        SELECT v.pedido_id, d.producto_detalle_id, -d.cantidad
        FROM ventas_detalles d JOIN ventas v ON v.id=d.venta_id
    ) u GROUP BY pedido_id, producto_detalle_id
)
SELECT 'BLOQUEO' AS clase,'usuarios' AS entidad,id AS id_v1,'CORREO_DUPLICADO' AS motivo
FROM personas WHERE n>1
UNION ALL SELECT 'BLOQUEO','usuarios',id,'DATOS_INVALIDOS' FROM usuarios
WHERE TRIM(email)='' OR fecha_registro IS NULL OR CHAR_LENGTH(direccion)>255
UNION ALL SELECT 'BLOQUEO','categorias',id,'NOMBRE_DUPLICADO' FROM categorias
WHERE nombre IN (SELECT nombre FROM categorias GROUP BY nombre HAVING COUNT(*)>1)
UNION ALL SELECT 'BLOQUEO','productos',p.id,'CATALOGO_INVALIDO'
FROM productos p LEFT JOIN categorias c ON c.id=p.categoria_id
WHERE c.id IS NULL OR p.precio_base<=0 OR p.disponibilidad IS NULL OR p.disponibilidad NOT IN (0,1)
UNION ALL SELECT 'REVISAR','productos',p.id,'SIN_VARIANTE' FROM productos p
WHERE NOT EXISTS (SELECT 1 FROM producto_detalles d WHERE d.producto_id=p.id)
UNION ALL SELECT 'BLOQUEO','producto_detalles',d.id,'VARIANTE_INVALIDA'
FROM producto_detalles d LEFT JOIN productos p ON p.id=d.producto_id
WHERE p.id IS NULL OR d.stock IS NULL OR d.stock<0 OR d.precio_base<=0
   OR d.precio_adicional IS NULL OR d.precio_adicional<0 OR TRIM(d.codigo)=''
UNION ALL SELECT 'BLOQUEO','producto_detalles',id,'SKU_DUPLICADO' FROM producto_detalles
WHERE codigo IN (SELECT codigo FROM producto_detalles GROUP BY codigo HAVING COUNT(*)>1)
UNION ALL SELECT 'BLOQUEO','pedidos',p.id,'CABECERA_INVALIDA'
FROM pedidos p LEFT JOIN usuarios u ON u.id=p.usuario_id
WHERE u.id IS NULL OR p.total<0 OR p.estado IS NULL OR p.estado NOT IN ('PENDIENTE','PAGADO','ENVIADO','CANCELADO')
UNION ALL SELECT 'REVISAR','pedidos',p.id,'SIN_LINEAS_NI_FECHA'
FROM pedidos p LEFT JOIN lineas l ON l.pedido_id=p.id WHERE l.pedido_id IS NULL
UNION ALL SELECT 'REVISAR','pedidos',p.id,'SIN_VENTA'
FROM pedidos p LEFT JOIN ventas v ON v.pedido_id=p.id WHERE v.id IS NULL
UNION ALL SELECT 'BLOQUEO','pedidos',p.id,'BRUTO_NO_CUADRA'
FROM pedidos p JOIN lineas l ON l.pedido_id=p.id WHERE p.total<>l.bruto
UNION ALL SELECT 'BLOQUEO','pedido_detalles',d.id,'LINEA_INVALIDA'
FROM pedido_detalles d LEFT JOIN pedidos p ON p.id=d.pedido_id
LEFT JOIN producto_detalles x ON x.id=d.producto_detalle_id
WHERE p.id IS NULL OR x.id IS NULL OR d.cantidad<=0 OR d.precio_unitario<0 OR d.fecha_pedido IS NULL
UNION ALL SELECT 'BLOQUEO','ventas',id,'SERIE_DUPLICADA' FROM series WHERE n>1
UNION ALL SELECT 'BLOQUEO','ventas',v.id,'VENTA_INVALIDA'
FROM ventas v LEFT JOIN pedidos p ON p.id=v.pedido_id
WHERE p.id IS NULL OR v.total<>p.total OR v.total<>v.subtotal+v.igv OR v.subtotal<0 OR v.igv<0
   OR TRIM(v.serie_correlativo)='' OR v.tipo_comprobante NOT IN ('BOLETA','FACTURA')
UNION ALL SELECT 'BLOQUEO','ventas',id,'VENTA_REPETIDA'
FROM ventas WHERE pedido_id IN (SELECT pedido_id FROM ventas GROUP BY pedido_id HAVING COUNT(*)>1)
UNION ALL SELECT 'REVISAR','ventas',v.id,'SIN_DETALLE_CONTABLE'
FROM ventas v LEFT JOIN contabilidad c ON c.venta_id=v.id WHERE c.venta_id IS NULL
UNION ALL SELECT 'REVISAR','ventas',id,'FACTURA_SIN_DATOS_FISCALES_V1'
FROM ventas WHERE tipo_comprobante='FACTURA'
UNION ALL SELECT 'REVISAR','ventas',id,'SIN_EMISION' FROM ventas WHERE fecha_emision IS NULL
UNION ALL SELECT 'REVISAR','ventas',v.id,'MEDIO_PROVISIONAL_OMITIDO'
FROM ventas v JOIN pedidos p ON p.id=v.pedido_id WHERE p.estado IN ('PENDIENTE','CANCELADO')
UNION ALL SELECT 'BLOQUEO','ventas',v.id,'BASE_NO_CUADRA'
FROM ventas v JOIN contabilidad c ON c.venta_id=v.id WHERE c.base<>v.subtotal
UNION ALL SELECT 'BLOQUEO','ventas_detalles',d.id,'DETALLE_INVALIDO'
FROM ventas_detalles d LEFT JOIN ventas v ON v.id=d.venta_id
LEFT JOIN producto_detalles x ON x.id=d.producto_detalle_id
WHERE v.id IS NULL OR x.id IS NULL OR d.cantidad<=0 OR d.precio_unitario<0 OR d.subtotal<0
UNION ALL SELECT 'BLOQUEO','pedidos',u.pedido_id,'UNIDADES_NO_CUADRAN'
FROM unidades u JOIN lineas l ON l.pedido_id=u.pedido_id
JOIN ventas v ON v.pedido_id=u.pedido_id JOIN contabilidad c ON c.venta_id=v.id
WHERE u.cantidad<>0 GROUP BY u.pedido_id
UNION ALL SELECT 'CONSERVAR','ventas_detalles',id,'REDONDEO_V1'
FROM ventas_detalles WHERE cantidad*precio_unitario<>subtotal
ORDER BY clase,entidad,id_v1,motivo;
