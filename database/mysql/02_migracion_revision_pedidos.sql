-- ============================================================================
-- Script 02: Migración reproducible para módulo de revisión distribuida (EI)
-- Agrega la columna pedido.revisado (si no existe) y crea la tabla pedido_revision
-- con integridad referencial (FK) y restricción única (UNIQUE) por pedido_id.
-- ============================================================================

USE pedidosdb;

-- 1. Agregar columna revisado en tabla pedido de forma idempotente
SET @columna_existe := (
    SELECT COUNT(*)
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'pedido'
      AND COLUMN_NAME = 'revisado'
);

SET @sql_add_revisado := IF(
    @columna_existe = 0,
    'ALTER TABLE pedido ADD COLUMN revisado BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT ''Columna pedido.revisado ya existe'' AS estado_migracion'
);

PREPARE stmt_revisado FROM @sql_add_revisado;
EXECUTE stmt_revisado;
DEALLOCATE PREPARE stmt_revisado;

-- 2. Crear tabla pedido_revision para trazabilidad única por pedido
CREATE TABLE IF NOT EXISTS pedido_revision (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    pedido_id BIGINT NOT NULL,
    observacion VARCHAR(500) NOT NULL,
    fecha_revision DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pedido_revision_pedido
        FOREIGN KEY (pedido_id) REFERENCES pedido(id) ON DELETE RESTRICT,
    CONSTRAINT uk_pedido_revision_pedido
        UNIQUE (pedido_id)
);
