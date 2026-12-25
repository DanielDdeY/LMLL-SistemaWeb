CREATE TABLE alta_admin_control (
    id BIGINT PRIMARY KEY,
    administrador_id BIGINT,
    completada_en DATETIME(6),
    CONSTRAINT fk_alta_admin_usuario FOREIGN KEY (administrador_id) REFERENCES usuarios(id),
    CONSTRAINT ck_alta_admin_unica CHECK (id = 1),
    CONSTRAINT ck_alta_admin_estado CHECK (
        (administrador_id IS NULL AND completada_en IS NULL)
        OR (administrador_id IS NOT NULL AND completada_en IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
