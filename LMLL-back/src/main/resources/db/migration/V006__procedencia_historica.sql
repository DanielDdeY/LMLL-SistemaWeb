-- V1 guardaba la fecha del pedido en las líneas y podía no tener ninguna.
ALTER TABLE pedidos
    MODIFY fecha_pedido DATETIME(6) NULL DEFAULT (UTC_TIMESTAMP(6)),
    ADD origen_fecha VARCHAR(20) NOT NULL DEFAULT 'TIENDA',
    ADD CONSTRAINT ck_pedido_origen_fecha CHECK (
        (origen_fecha IN ('TIENDA','V1_PRIMERA_LINEA') AND fecha_pedido IS NOT NULL)
        OR (origen_fecha = 'V1_SIN_FECHA' AND fecha_pedido IS NULL AND historico_incompleto = TRUE)
    );

-- V1 no disponía de una fecha de acreditación independiente de la emisión.
ALTER TABLE ventas
    ADD origen VARCHAR(12) NOT NULL DEFAULT 'TIENDA',
    ADD CONSTRAINT ck_venta_origen CHECK (origen IN ('TIENDA','V1')),
    ADD INDEX ix_venta_origen_emision (origen, fecha_emision, id);
