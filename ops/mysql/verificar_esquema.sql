-- Ejecutar tras seleccionar la base de la tienda. Solo lectura.
SELECT DATABASE() AS esquema, VERSION() AS motor;

SELECT installed_rank, version, script, checksum, success
FROM flyway_schema_history ORDER BY installed_rank;

-- En V007 se esperan 22 tablas InnoDB con utf8mb4_unicode_ci, sin contar Flyway.
SELECT engine, table_collation, COUNT(*) AS tablas
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'
GROUP BY engine, table_collation;

-- En V007 se esperan 22 PK, 29 FK, 21 UNIQUE y 40 CHECK.
SELECT constraint_type, COUNT(*) AS cantidad
FROM information_schema.table_constraints
WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'
GROUP BY constraint_type ORDER BY constraint_type;

-- Debe devolver cero filas.
SELECT k.table_name, k.column_name, c.column_type, k.referenced_table_name, p.column_type AS tipo_padre
FROM information_schema.key_column_usage k
JOIN information_schema.columns c
  ON c.table_schema = k.table_schema AND c.table_name = k.table_name AND c.column_name = k.column_name
JOIN information_schema.columns p
  ON p.table_schema = k.referenced_table_schema AND p.table_name = k.referenced_table_name
  AND p.column_name = k.referenced_column_name
WHERE k.table_schema = DATABASE() AND (c.column_type <> p.column_type OR c.column_type <> 'bigint');
