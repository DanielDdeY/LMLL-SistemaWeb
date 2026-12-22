-- Las claves PK y FK son BIGINT con signo en todo el esquema.
CREATE TABLE usuarios (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(120) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password VARCHAR(255),
    google_id VARCHAR(255) COLLATE utf8mb4_bin,
    rol VARCHAR(16) NOT NULL DEFAULT 'CLIENTE',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    telefono VARCHAR(20),
    direccion VARCHAR(255),
    dni VARCHAR(8),
    fecha_registro DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),
    UNIQUE KEY uq_usuario_email (email),
    UNIQUE KEY uq_usuario_google (google_id),
    CONSTRAINT ck_email_normalizado CHECK (CHAR_LENGTH(email) > 0 AND
        CAST(email AS BINARY) = CAST(LOWER(TRIM(email)) AS BINARY)),
    CONSTRAINT ck_identidad CHECK (CHAR_LENGTH(TRIM(COALESCE(password, ''))) > 0
        OR CHAR_LENGTH(TRIM(COALESCE(google_id, ''))) > 0),
    CONSTRAINT ck_rol CHECK (rol IN ('CLIENTE','ADMIN','ALMACENERO')),
    CONSTRAINT ck_activo CHECK (activo IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE categorias (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL,
    UNIQUE KEY uq_categoria_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE productos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    categoria_id BIGINT NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    genero VARCHAR(10) NOT NULL,
    imagen_url VARCHAR(512) NOT NULL,
    precio_base DECIMAL(12,2) NOT NULL,
    disponibilidad BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_producto_categoria FOREIGN KEY (categoria_id) REFERENCES categorias(id),
    CONSTRAINT ck_producto_precio CHECK (precio_base > 0),
    CONSTRAINT ck_disponible CHECK (disponibilidad IN (0,1)),
    INDEX ix_categoria_catalogo (categoria_id, disponibilidad, genero, precio_base, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE producto_detalles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    producto_id BIGINT NOT NULL,
    nombre_completo VARCHAR(200) NOT NULL,
    codigo VARCHAR(80) NOT NULL,
    imagen_url VARCHAR(512) NOT NULL,
    marca VARCHAR(80) NOT NULL,
    talla VARCHAR(20) NOT NULL,
    color VARCHAR(60) NOT NULL,
    descripcion VARCHAR(1000) NOT NULL,
    stock INT NOT NULL DEFAULT 0,
    reservado INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    precio_base DECIMAL(12,2) NOT NULL,
    precio_adicional DECIMAL(12,2) NOT NULL DEFAULT 0,
    CONSTRAINT fk_variante_producto FOREIGN KEY (producto_id) REFERENCES productos(id),
    UNIQUE KEY uq_variante_sku (codigo),
    CONSTRAINT ck_sku CHECK (CHAR_LENGTH(TRIM(codigo)) > 0),
    CONSTRAINT ck_stock CHECK (reservado >= 0 AND stock >= reservado),
    CONSTRAINT ck_variante_precio CHECK (precio_base > 0 AND precio_adicional >= 0),
    INDEX ix_variante_stock (stock, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
