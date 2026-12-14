package com.isil.edu.pe.pedidos.reportes.controller.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PedidoRevisionDto(
    Long pedidoId,
    String cliente,
    String productoCodigo,
    String productoNombre,
    BigDecimal total,
    LocalDateTime fecha,
    boolean revisado,
    String observacion,
    LocalDateTime fechaRevision
) {
}
