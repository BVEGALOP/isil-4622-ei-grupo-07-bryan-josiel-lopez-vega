package com.isil.pe.repository;

import com.isil.pe.controller.dto.PedidoRevisionDto;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JDBC parametrizado para el flujo transaccional de revisión de pedidos
 * y consultas de trazabilidad sobre pedido y pedido_revision.
 */
@Repository
public class PedidoRevisionJdbcRepository {

  private static final String SELECT_BASE = """
      SELECT
          p.id AS pedido_id,
          p.cliente,
          p.producto_codigo,
          p.producto_nombre,
          p.total,
          p.fecha,
          p.revisado,
          r.observacion,
          r.fecha_revision
      FROM pedido p
      LEFT JOIN pedido_revision r ON r.pedido_id = p.id
      """;

  private static final RowMapper<PedidoRevisionDto> PEDIDO_REVISION_ROW_MAPPER = (rs, rowNum) -> {
    Timestamp fechaPedido = rs.getTimestamp("fecha");
    Timestamp fechaRevision = rs.getTimestamp("fecha_revision");
    return new PedidoRevisionDto(
        rs.getLong("pedido_id"),
        rs.getString("cliente"),
        rs.getString("producto_codigo"),
        rs.getString("producto_nombre"),
        rs.getBigDecimal("total"),
        fechaPedido != null ? fechaPedido.toLocalDateTime() : null,
        rs.getBoolean("revisado"),
        rs.getString("observacion"),
        fechaRevision != null ? fechaRevision.toLocalDateTime() : null
    );
  };

  private final JdbcTemplate jdbcTemplate;

  public PedidoRevisionJdbcRepository(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  public boolean existePedido(long pedidoId) {
    String sql = "SELECT COUNT(*) FROM pedido WHERE id = ?";
    Integer count = jdbcTemplate.queryForObject(sql, Integer.class, pedidoId);
    return count != null && count > 0;
  }

  public boolean estaRevisado(long pedidoId) {
    String sql = "SELECT revisado FROM pedido WHERE id = ?";
    try {
      Boolean revisado = jdbcTemplate.queryForObject(sql, Boolean.class, pedidoId);
      return Boolean.TRUE.equals(revisado);
    } catch (EmptyResultDataAccessException e) {
      return false;
    }
  }

  /**
   * Actualización condicional atómica que protege contra revisiones duplicadas concurrentes.
   */
  public int marcarComoRevisado(long pedidoId) {
    String sql = "UPDATE pedido SET revisado = true WHERE id = ? AND revisado = false";
    return jdbcTemplate.update(sql, pedidoId);
  }

  public int insertarRevision(long pedidoId, String observacion, LocalDateTime fechaRevision) {
    String sql = "INSERT INTO pedido_revision (pedido_id, observacion, fecha_revision) VALUES (?, ?, ?)";
    return jdbcTemplate.update(sql, pedidoId, observacion, Timestamp.valueOf(fechaRevision));
  }

  public List<PedidoRevisionDto> listarRevisiones(Boolean revisado) {
    if (revisado == null) {
      String sql = SELECT_BASE + " ORDER BY p.id DESC";
      return jdbcTemplate.query(sql, PEDIDO_REVISION_ROW_MAPPER);
    }
    String sql = SELECT_BASE + " WHERE p.revisado = ? ORDER BY p.id DESC";
    return jdbcTemplate.query(sql, PEDIDO_REVISION_ROW_MAPPER, revisado);
  }
}
