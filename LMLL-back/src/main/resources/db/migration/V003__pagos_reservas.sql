-- Una referencia identifica el intento de compra. La pasarela puede informar
-- varias transacciones, o varios estados de una transacción, para esa referencia.
CREATE TABLE intentos_pago (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    pedido_id BIGINT NOT NULL,
    referencia VARCHAR(100) COLLATE utf8mb4_bin NOT NULL,
    ambiente VARCHAR(12) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    moneda VARCHAR(3) NOT NULL DEFAULT 'PEN',
    importe DECIMAL(12,2) NOT NULL,
    creado_en DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    vence_en DATETIME(6) NOT NULL,
    cerrado_en DATETIME(6),
    CONSTRAINT fk_intento_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id),
    UNIQUE KEY uq_intento_referencia (referencia),
    UNIQUE KEY uq_intento_pedido (id, pedido_id),
    CONSTRAINT ck_intento_ambiente CHECK (ambiente IN ('SANDBOX','PRODUCCION')),
    CONSTRAINT ck_intento_estado CHECK (estado IN ('PENDIENTE','APROBADO','RECHAZADO','VENCIDO','CANCELADO','EN_REVISION')),
    CONSTRAINT ck_intento_importe CHECK (moneda = 'PEN' AND importe > 0),
    CONSTRAINT ck_intento_vence CHECK (vence_en > creado_en),
    INDEX ix_intento_vence (estado, vence_en)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE eventos_pago (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    intento_id BIGINT NOT NULL,
    clave_evento VARCHAR(160) COLLATE utf8mb4_bin NOT NULL,
    transaccion_payu VARCHAR(100) COLLATE utf8mb4_bin,
    estado VARCHAR(20) NOT NULL,
    importe DECIMAL(12,2) NOT NULL,
    moneda VARCHAR(3) NOT NULL,
    recibido_en DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    procesado_en DATETIME(6),
    pedido_acreditado_id BIGINT,
    CONSTRAINT fk_evento_intento FOREIGN KEY (intento_id) REFERENCES intentos_pago(id),
    UNIQUE KEY uq_evento_clave (clave_evento),
    -- NULL para los eventos informativos o en conciliación. Solo un evento acredita cada venta.
    UNIQUE KEY uq_evento_acreditacion (pedido_acreditado_id),
    CONSTRAINT fk_evento_venta FOREIGN KEY (pedido_acreditado_id) REFERENCES ventas(pedido_id),
    CONSTRAINT fk_evento_pedido FOREIGN KEY (intento_id, pedido_acreditado_id) REFERENCES intentos_pago(id, pedido_id),
    CONSTRAINT ck_evento_importe CHECK (importe >= 0),
    CONSTRAINT ck_evento_acreditado CHECK (pedido_acreditado_id IS NULL OR
        (estado = 'APROBADO' AND procesado_en IS NOT NULL AND transaccion_payu IS NOT NULL AND moneda = 'PEN')),
    INDEX ix_evento_transaccion (transaccion_payu)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE reservas_stock (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    pedido_id BIGINT NOT NULL,
    producto_detalle_id BIGINT NOT NULL,
    cantidad INT NOT NULL,
    estado VARCHAR(12) NOT NULL DEFAULT 'ACTIVA',
    creada_en DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    vence_en DATETIME(6) NOT NULL,
    cerrada_en DATETIME(6),
    CONSTRAINT fk_reserva_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id),
    CONSTRAINT fk_reserva_variante FOREIGN KEY (producto_detalle_id) REFERENCES producto_detalles(id),
    UNIQUE KEY uq_reserva_pedido_variante (pedido_id, producto_detalle_id),
    CONSTRAINT ck_reserva_cantidad CHECK (cantidad > 0 AND vence_en > creada_en),
    CONSTRAINT ck_reserva_cierre CHECK ((estado = 'ACTIVA' AND cerrada_en IS NULL)
        OR (estado IN ('LIBERADA','CONSUMIDA') AND cerrada_en IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE movimientos_stock (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    producto_detalle_id BIGINT NOT NULL,
    pedido_id BIGINT,
    usuario_id BIGINT,
    clave_evento VARCHAR(160) COLLATE utf8mb4_bin NOT NULL,
    tipo VARCHAR(16) NOT NULL,
    cantidad INT NOT NULL,
    fecha DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    CONSTRAINT fk_movimiento_variante FOREIGN KEY (producto_detalle_id) REFERENCES producto_detalles(id),
    CONSTRAINT fk_movimiento_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id),
    CONSTRAINT fk_movimiento_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
    UNIQUE KEY uq_movimiento_evento (clave_evento, producto_detalle_id, tipo),
    CONSTRAINT ck_movimiento_tipo CHECK (tipo IN ('RESERVA','LIBERACION','CONSUMO','REPOSICION')),
    CONSTRAINT ck_movimiento_cantidad CHECK (cantidad > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
