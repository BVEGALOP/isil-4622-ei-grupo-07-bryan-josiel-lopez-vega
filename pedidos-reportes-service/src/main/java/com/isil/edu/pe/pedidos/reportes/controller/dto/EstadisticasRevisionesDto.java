package com.isil.edu.pe.pedidos.reportes.controller.dto;

public record EstadisticasRevisionesDto(
    long totalPedidos,
    long totalRevisados,
    long totalPendientes,
    double porcentajeRevisado
) {
}
