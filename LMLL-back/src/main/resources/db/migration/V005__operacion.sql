CREATE TABLE notificaciones (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    pedido_id BIGINT,
    destinatario VARCHAR(150) NOT NULL,
    tipo VARCHAR(48) NOT NULL,
    clave_operacion VARCHAR(160) COLLATE utf8mb4_bin NOT NULL,
    estado VARCHAR(16) NOT NULL DEFAULT 'PENDIENTE',
    intentos INT NOT NULL DEFAULT 0,
    creada_en DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    siguiente_intento DATETIME(6),
    enviada_en DATETIME(6),
    CONSTRAINT fk_notificacion_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id),
    UNIQUE KEY uq_notificacion_operacion (clave_operacion),
    CONSTRAINT ck_notificacion_estado CHECK (estado IN ('PENDIENTE','EN_PROCESO','ENVIADA','FALLIDA')),
    CONSTRAINT ck_notificacion_intentos CHECK (intentos >= 0),
    INDEX ix_notificacion_pendiente (estado, siguiente_intento, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Referencias y códigos de operación. No registrar payloads ni credenciales.
CREATE TABLE auditoria (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT,
    accion VARCHAR(64) NOT NULL,
    entidad VARCHAR(64) NOT NULL,
    entidad_id BIGINT NOT NULL,
    motivo VARCHAR(255),
    fecha DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    CONSTRAINT fk_auditoria_actor FOREIGN KEY (actor_id) REFERENCES usuarios(id),
    INDEX ix_auditoria_entidad (entidad, entidad_id, fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX ix_pedidos_usuario_fecha ON pedidos (usuario_id, fecha_pedido, id);
CREATE INDEX ix_pedidos_estado_fecha ON pedidos (estado, fecha_pedido, id);
CREATE INDEX ix_pedidos_fecha ON pedidos (fecha_pedido, id);
CREATE INDEX ix_ventas_cobro ON ventas (fecha_acreditacion, id);
CREATE INDEX ix_reservas_activas ON reservas_stock (estado, vence_en, id);
CREATE INDEX ix_movimientos_variante ON movimientos_stock (producto_detalle_id, fecha, id);
CREATE INDEX ix_usos_estado ON usos_cupon (cupon_id, estado);
CREATE INDEX ix_reclamaciones_estado ON reclamaciones (estado, vence_en, id);
