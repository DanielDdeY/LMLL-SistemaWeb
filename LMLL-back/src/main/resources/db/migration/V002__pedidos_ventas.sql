-- Las líneas preservan lo vendido aunque cambien el catálogo o las tarifas.
CREATE TABLE pedidos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    estado VARCHAR(16) NOT NULL DEFAULT 'PENDIENTE',
    codigo_seguimiento VARCHAR(48) NOT NULL,
    clave_operacion VARCHAR(100) COLLATE utf8mb4_bin NOT NULL,
    fecha_pedido DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    fecha_envio DATETIME(6),
    fecha_entrega DATETIME(6),
    fecha_cancelacion DATETIME(6),
    direccion_envio VARCHAR(255),
    distrito VARCHAR(80),
    provincia VARCHAR(80),
    departamento VARCHAR(80),
    referencia_envio VARCHAR(160),
    telefono_contacto VARCHAR(20),
    pin_hash VARCHAR(255),
    cupon_codigo VARCHAR(40),
    tarifa_id BIGINT,
    subtotal DECIMAL(12,2) NOT NULL,
    descuento DECIMAL(12,2) NOT NULL DEFAULT 0,
    costo_envio DECIMAL(12,2) NOT NULL DEFAULT 0,
    total DECIMAL(12,2) NOT NULL,
    tipo_cambio DECIMAL(12,6),
    historico_incompleto BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_pedido_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
    UNIQUE KEY uq_pedido_seguimiento (codigo_seguimiento),
    UNIQUE KEY uq_pedido_operacion (usuario_id, clave_operacion),
    CONSTRAINT ck_pedido_estado CHECK (estado IN ('PENDIENTE','PAGADO','ENVIADO','ENTREGADO','CANCELADO')),
    CONSTRAINT ck_pedido_total CHECK (subtotal >= 0 AND descuento BETWEEN 0 AND subtotal
        AND costo_envio >= 0 AND total = subtotal - descuento + costo_envio),
    CONSTRAINT ck_pedido_cambio CHECK (tipo_cambio IS NULL OR tipo_cambio > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE pedido_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    pedido_id BIGINT NOT NULL,
    producto_detalle_id BIGINT,
    sku VARCHAR(80) NOT NULL,
    nombre VARCHAR(200) NOT NULL,
    talla VARCHAR(20) NOT NULL,
    color VARCHAR(60) NOT NULL,
    cantidad INT NOT NULL,
    precio_unitario DECIMAL(12,2) NOT NULL,
    subtotal DECIMAL(12,2) NOT NULL,
    fecha_pedido DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    origen VARCHAR(40) NOT NULL DEFAULT 'TIENDA',
    CONSTRAINT fk_item_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id),
    CONSTRAINT fk_item_variante FOREIGN KEY (producto_detalle_id) REFERENCES producto_detalles(id) ON DELETE SET NULL,
    CONSTRAINT ck_item_cantidad CHECK (cantidad > 0 AND precio_unitario >= 0 AND subtotal = cantidad * precio_unitario)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ventas (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    pedido_id BIGINT NOT NULL,
    tipo_comprobante VARCHAR(12) NOT NULL,
    serie_correlativo VARCHAR(32) NOT NULL,
    ruc VARCHAR(11),
    razon_social VARCHAR(200),
    metodo_pago VARCHAR(24),
    fecha_emision DATETIME(6),
    fecha_acreditacion DATETIME(6),
    subtotal DECIMAL(12,2) NOT NULL,
    igv DECIMAL(12,2) NOT NULL,
    total DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_venta_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id),
    UNIQUE KEY uq_venta_pedido (pedido_id),
    UNIQUE KEY uq_venta_serie (serie_correlativo),
    CONSTRAINT ck_comprobante CHECK (tipo_comprobante IN ('BOLETA','FACTURA')),
    CONSTRAINT ck_venta_medio CHECK (metodo_pago IN ('EFECTIVO','TARJETA_DEBITO','TARJETA_CREDITO','YAPE','PLIN','PAYPAL')),
    CONSTRAINT ck_venta_total CHECK (subtotal >= 0 AND igv >= 0 AND total = subtotal + igv)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- La contabilidad heredada puede contener diferencias de redondeo frente al precio unitario.
CREATE TABLE ventas_detalles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    venta_id BIGINT NOT NULL,
    producto_detalle_id BIGINT,
    cantidad INT NOT NULL,
    precio_unitario DECIMAL(12,2) NOT NULL,
    subtotal DECIMAL(12,2) NOT NULL,
    origen VARCHAR(40) NOT NULL DEFAULT 'TIENDA',
    CONSTRAINT fk_detalle_venta FOREIGN KEY (venta_id) REFERENCES ventas(id),
    CONSTRAINT fk_venta_variante FOREIGN KEY (producto_detalle_id) REFERENCES producto_detalles(id) ON DELETE SET NULL,
    CONSTRAINT ck_detalle_venta CHECK (cantidad > 0 AND precio_unitario >= 0 AND subtotal >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
