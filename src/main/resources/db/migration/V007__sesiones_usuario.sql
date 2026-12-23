-- Permitir revocación individual y persistente al cerrar sesión.
CREATE TABLE sesiones_usuario (
    id VARCHAR(36) COLLATE utf8mb4_bin PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    creada_en DATETIME(6) NOT NULL,
    vence_en DATETIME(6) NOT NULL,
    CONSTRAINT fk_sesion_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
    CONSTRAINT ck_sesion_plazo CHECK (vence_en > creada_en),
    INDEX ix_sesion_vencimiento (vence_en),
    INDEX ix_sesion_usuario (usuario_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
