-- ============================================================================
-- Script 03: Reinicio de datos controlados de prueba para matriz C1-C7 y Postman
-- Usar exclusivamente en entorno de laboratorio (nunca en producción).
-- ============================================================================

USE pedidosdb;

DELETE FROM pedido_revision;
DELETE FROM pedido;

ALTER TABLE pedido_revision AUTO_INCREMENT = 1;
ALTER TABLE pedido AUTO_INCREMENT = 1;

-- Pedido #1: pendiente de revisión (base controlada para C5 y vista JSP)
INSERT INTO pedido (cliente, producto_codigo, producto_nombre, precio_unitario, cantidad, total, fecha, revisado)
VALUES ('Ana Torres', 'LAP-001', 'Laptop Empresarial', 2500.00, 1, 2500.00, NOW(), FALSE);

-- Pedido #2: ya revisado con trazabilidad en pedido_revision (base controlada para C5)
INSERT INTO pedido (cliente, producto_codigo, producto_nombre, precio_unitario, cantidad, total, fecha, revisado)
VALUES ('Carlos Ramirez', 'MOU-001', 'Mouse Inalambrico', 80.00, 2, 160.00, NOW(), TRUE);

INSERT INTO pedido_revision (pedido_id, observacion, fecha_revision)
VALUES (2, 'Pedido de prueba revisado inicialmente', NOW());
