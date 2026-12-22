-- Solo lectura. Seleccionar previamente la base que se quiere identificar.
-- Los PREPARE evitan consultar tablas de V1 en una instalación vacía o distinta.
SELECT VERSION() AS version_mysql, DATABASE() AS base_actual, @@session.time_zone AS zona_sesion,
       @@session.sql_mode AS modo_sql;
SELECT table_name, engine, table_collation
FROM information_schema.tables WHERE table_schema = DATABASE() ORDER BY table_name;
SELECT table_name, constraint_name, column_name, referenced_table_name, referenced_column_name
FROM information_schema.key_column_usage WHERE table_schema = DATABASE()
ORDER BY table_name, constraint_name, ordinal_position;

SELECT COUNT(*), COUNT(IF(table_name = 'flyway_schema_history', 1, NULL)),
       SUM(table_name IN ('usuarios','categorias','productos','producto_detalles',
                          'pedidos','pedido_detalles','ventas','ventas_detalles') AND engine='InnoDB')
INTO @tablas, @flyway, @tablas_v1
FROM information_schema.tables WHERE table_schema = DATABASE();

SELECT COUNT(*) INTO @columnas_v1
FROM information_schema.columns WHERE table_schema = DATABASE() AND (
    (table_name='usuarios' AND column_name IN ('id','nombre','email','password','telefono','direccion','fecha_registro'))
 OR (table_name='categorias' AND column_name IN ('id','nombre'))
 OR (table_name='productos' AND column_name IN ('id','categoria_id','nombre','genero','imagen_url','precio_base','disponibilidad'))
 OR (table_name='producto_detalles' AND column_name IN ('id','producto_id','nombre_completo','codigo','imagen_url','marca','talla','color','descripcion','stock','precio_base','precio_adicional'))
 OR (table_name='pedidos' AND column_name IN ('id','usuario_id','total','estado'))
 OR (table_name='pedido_detalles' AND column_name IN ('id','pedido_id','producto_detalle_id','cantidad','precio_unitario','fecha_pedido'))
 OR (table_name='ventas' AND column_name IN ('id','pedido_id','tipo_comprobante','serie_correlativo','metodo_pago','fecha_emision','subtotal','igv','total'))
 OR (table_name='ventas_detalles' AND column_name IN ('id','venta_id','producto_detalle_id','cantidad','precio_unitario','subtotal'))
);
SET @tipo_base = CASE
    WHEN DATABASE() IS NULL THEN 'SIN_SELECCION'
    WHEN @tablas=0 THEN 'VACIA'
    WHEN @flyway>0 THEN 'CON_FLYWAY'
    WHEN @tablas=8 AND @tablas_v1=8 AND @columnas_v1=53 THEN 'V1_CANDIDATA'
    ELSE 'REVISAR_ESTRUCTURA' END;
SELECT @tipo_base AS tipo_base, @tablas AS tablas, @columnas_v1 AS columnas_reconocidas;

SET @informe = IF(@tipo_base = 'V1_CANDIDATA',
'SELECT
 (SELECT COUNT(*) FROM usuarios) AS usuarios,
 (SELECT COUNT(*) FROM pedidos) AS pedidos,
 (SELECT COUNT(*) FROM ventas) AS ventas,
 (SELECT COUNT(*) FROM (SELECT LOWER(TRIM(email)) COLLATE utf8mb4_unicode_ci FROM usuarios GROUP BY 1 HAVING COUNT(*)>1) d) AS correos_duplicados,
 (SELECT COUNT(*) FROM (SELECT TRIM(serie_correlativo) COLLATE utf8mb4_unicode_ci FROM ventas GROUP BY 1 HAVING COUNT(*)>1) s) AS series_duplicadas,
 (SELECT COUNT(*) FROM productos WHERE categoria_id IS NULL) AS sin_categoria,
 (SELECT COUNT(*) FROM producto_detalles WHERE stock IS NULL OR stock<0) AS stock_invalido,
 (SELECT COUNT(*) FROM pedidos p LEFT JOIN usuarios u ON u.id=p.usuario_id WHERE u.id IS NULL) AS pedidos_huerfanos,
 (SELECT COUNT(*) FROM ventas v LEFT JOIN pedidos p ON p.id=v.pedido_id WHERE p.id IS NULL) AS ventas_huerfanas,
 (SELECT COUNT(*) FROM pedidos p WHERE NOT EXISTS (SELECT 1 FROM pedido_detalles d WHERE d.pedido_id=p.id)) AS pedidos_sin_lineas,
 (SELECT COUNT(*) FROM pedido_detalles WHERE fecha_pedido IS NULL) AS lineas_sin_fecha,
 (SELECT COUNT(*) FROM ventas WHERE fecha_emision IS NULL) AS ventas_sin_fecha,
 (SELECT MIN(fecha_pedido) FROM pedido_detalles) AS primera_linea,
 (SELECT MAX(fecha_pedido) FROM pedido_detalles) AS ultima_linea,
 (SELECT MIN(fecha_emision) FROM ventas) AS primera_emision,
 (SELECT MAX(fecha_emision) FROM ventas) AS ultima_emision',
'SELECT @tipo_base AS sin_lectura_de_datos_v1');
PREPARE diagnostico FROM @informe;
EXECUTE diagnostico;
DEALLOCATE PREPARE diagnostico;
