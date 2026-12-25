CREATE TABLE zonas_envio (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    activa BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uq_zona_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Cada nueva fecha de efecto sustituye la tarifa anterior de esa zona.
CREATE TABLE tarifas_envio (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    zona_id BIGINT NOT NULL,
    vigente_desde DATETIME(6) NOT NULL,
    costo DECIMAL(12,2) NOT NULL,
    gratis_desde DECIMAL(12,2),
    CONSTRAINT fk_tarifa_zona FOREIGN KEY (zona_id) REFERENCES zonas_envio(id),
    UNIQUE KEY uq_tarifa_vigencia (zona_id, vigente_desde),
    CONSTRAINT ck_tarifa_costos CHECK (costo >= 0 AND (gratis_desde IS NULL OR gratis_desde >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE pedidos ADD CONSTRAINT fk_pedido_tarifa FOREIGN KEY (tarifa_id) REFERENCES tarifas_envio(id);

CREATE TABLE cupones (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    codigo VARCHAR(40) NOT NULL,
    tipo VARCHAR(12) NOT NULL,
    valor DECIMAL(12,2) NOT NULL,
    minimo DECIMAL(12,2) NOT NULL DEFAULT 0,
    inicio DATETIME(6) NOT NULL,
    fin DATETIME(6) NOT NULL,
    cupos INT NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uq_cupon_codigo (codigo),
    CONSTRAINT ck_cupon_valor CHECK (valor > 0 AND (tipo = 'FIJO' OR (tipo = 'PORCENTAJE' AND valor <= 100))),
    CONSTRAINT ck_cupon_vigencia CHECK (inicio < fin AND minimo >= 0 AND cupos > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE usos_cupon (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cupon_id BIGINT NOT NULL,
    pedido_id BIGINT NOT NULL,
    estado VARCHAR(12) NOT NULL DEFAULT 'RESERVADO',
    descuento DECIMAL(12,2) NOT NULL,
    fecha DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    CONSTRAINT fk_uso_cupon FOREIGN KEY (cupon_id) REFERENCES cupones(id),
    CONSTRAINT fk_uso_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id),
    UNIQUE KEY uq_cupon_pedido (cupon_id, pedido_id),
    CONSTRAINT ck_uso_estado CHECK (estado IN ('RESERVADO','APLICADO','LIBERADO') AND descuento >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE favoritos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    producto_id BIGINT NOT NULL,
    fecha DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    CONSTRAINT fk_favorito_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
    CONSTRAINT fk_favorito_producto FOREIGN KEY (producto_id) REFERENCES productos(id),
    UNIQUE KEY uq_favorito (usuario_id, producto_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE resenas (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    producto_id BIGINT NOT NULL,
    calificacion INT NOT NULL,
    comentario VARCHAR(1500),
    fecha DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    CONSTRAINT fk_resena_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
    CONSTRAINT fk_resena_producto FOREIGN KEY (producto_id) REFERENCES productos(id),
    CONSTRAINT ck_resena_calificacion CHECK (calificacion BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE reclamaciones (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    codigo VARCHAR(48) NOT NULL,
    usuario_id BIGINT,
    nombre VARCHAR(120) NOT NULL,
    email VARCHAR(150) NOT NULL,
    tipo VARCHAR(12) NOT NULL,
    contenido TEXT NOT NULL,
    estado VARCHAR(16) NOT NULL DEFAULT 'PENDIENTE',
    respuesta TEXT,
    creada_en DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    vence_en DATETIME(6) NOT NULL,
    respondida_en DATETIME(6),
    UNIQUE KEY uq_reclamacion_codigo (codigo),
    CONSTRAINT fk_reclamacion_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
    CONSTRAINT ck_reclamo_tipo CHECK (tipo IN ('QUEJA','RECLAMO')),
    CONSTRAINT ck_reclamo_estado CHECK (estado IN ('PENDIENTE','EN_PROCESO','RESPONDIDA','CERRADA')),
    CONSTRAINT ck_reclamo_vence CHECK (vence_en > creada_en)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
