-- Pares de claves verificables. El ID de venta puede diferir del ID del pedido.
SELECT 'usuarios' tabla_v1, a.id id_v1, 'usuarios' tabla_destino, b.id id_destino
FROM v1_ensayo.usuarios a JOIN usuarios b ON b.id=a.id
UNION ALL SELECT 'categorias',a.id,'categorias',b.id FROM v1_ensayo.categorias a JOIN categorias b ON b.id=a.id
UNION ALL SELECT 'productos',a.id,'productos',b.id FROM v1_ensayo.productos a JOIN productos b ON b.id=a.id
UNION ALL SELECT 'producto_detalles',a.id,'producto_detalles',b.id FROM v1_ensayo.producto_detalles a JOIN producto_detalles b ON b.id=a.id
UNION ALL SELECT 'pedidos',a.id,'pedidos',b.id FROM v1_ensayo.pedidos a JOIN pedidos b ON b.id=a.id
UNION ALL SELECT 'pedido_detalles',a.id,'pedido_items',b.id FROM v1_ensayo.pedido_detalles a JOIN pedido_items b ON b.id=a.id AND b.pedido_id=a.pedido_id
UNION ALL SELECT 'ventas',a.id,'ventas',b.id FROM v1_ensayo.ventas a JOIN ventas b ON b.id=a.id AND b.pedido_id=a.pedido_id
UNION ALL SELECT 'ventas_detalles',a.id,'ventas_detalles',b.id FROM v1_ensayo.ventas_detalles a JOIN ventas_detalles b ON b.id=a.id AND b.venta_id=a.venta_id
ORDER BY tabla_v1,id_v1;
