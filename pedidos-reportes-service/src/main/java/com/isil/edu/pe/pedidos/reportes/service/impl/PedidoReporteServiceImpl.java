package com.isil.edu.pe.pedidos.reportes.service.impl;

import com.isil.edu.pe.pedidos.reportes.client.PedidosRevisionClient;
import com.isil.edu.pe.pedidos.reportes.controller.dto.EstadisticasRevisionesDto;
import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionDto;
import com.isil.edu.pe.pedidos.reportes.exception.EstadoRevisionInvalidoException;
import com.isil.edu.pe.pedidos.reportes.exception.PedidoNoEncontradoException;
import com.isil.edu.pe.pedidos.reportes.repository.PedidoReporteJdbcRepository;
import com.isil.edu.pe.pedidos.reportes.repository.projection.ResumenPedidosProjection;
import com.isil.edu.pe.pedidos.reportes.service.PedidoReporteService;
import com.isil.edu.pe.pedidos.reportes.service.domain.Pedido;
import com.isil.edu.pe.pedidos.reportes.service.domain.ProductoVendido;
import com.isil.edu.pe.pedidos.reportes.service.domain.ResumenPedidos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

/**
 * Implementación del servicio de reporte de pedidos.
 * Conserva las consultas históricas JDBC y desacopla las consultas de revisión
 * delegando en PedidosRevisionClient vía HTTP/JSON hacia pedidos-service.
 */
@Service
public class PedidoReporteServiceImpl implements PedidoReporteService {

  private final PedidoReporteJdbcRepository jdbcRepository;
  private final PedidosRevisionClient pedidosRevisionClient;

  public PedidoReporteServiceImpl(
      PedidoReporteJdbcRepository jdbcRepository,
      PedidosRevisionClient pedidosRevisionClient) {
    this.jdbcRepository = jdbcRepository;
    this.pedidosRevisionClient = pedidosRevisionClient;
  }

  @Override
  public Pedido obtenerPorId(long id) {
    return jdbcRepository.buscarPorId(id).orElseThrow(() -> new PedidoNoEncontradoException(id));
  }

  @Override
  public List<Pedido> listarTodos() {
    return jdbcRepository.listarTodos();
  }

  @Override
  public ResumenPedidos obtenerResumen() {
    ResumenPedidosProjection resumenPedidos = jdbcRepository.obtenerResumen();
    return new ResumenPedidos(resumenPedidos.totalPedidos(), resumenPedidos.totalUnidades(),
        resumenPedidos.importeAcumulado(), resumenPedidos.ticketPromedio());
  }

  @Override
  public List<Pedido> buscarPorCliente(String cliente) {
    if (cliente == null || cliente.isBlank()) {
      return List.of();
    }

    return jdbcRepository.buscarPorCliente(cliente);
  }

  @Override
  public List<ProductoVendido> listarProductosMasVendidos() {
    return jdbcRepository.listarProductosMasVendidos()
        .stream()
        .map(item ->
            new ProductoVendido(
                item.productoCodigo(),
                item.productoNombre(),
                item.totalPedidos(),
                item.totalUnidades(),
                item.importeAcumulado()
            )
        )
        .toList();
  }

  @Override
  public List<PedidoRevisionDto> listarRevisiones(String estado) {
    String estadoNormalizado = validarYNormalizarEstado(estado);
    return pedidosRevisionClient.listarRevisiones(estadoNormalizado);
  }

  @Override
  public EstadisticasRevisionesDto obtenerEstadisticasRevisiones() {
    List<PedidoRevisionDto> revisiones = pedidosRevisionClient.listarRevisiones(null);
    long totalPedidos = revisiones.size();
    long totalRevisados = revisiones.stream().filter(PedidoRevisionDto::revisado).count();
    long totalPendientes = totalPedidos - totalRevisados;
    double porcentajeRevisado = totalPedidos == 0
        ? 0.0
        : BigDecimal.valueOf(totalRevisados * 100.0 / totalPedidos)
            .setScale(2, RoundingMode.HALF_UP)
            .doubleValue();

    return new EstadisticasRevisionesDto(
        totalPedidos,
        totalRevisados,
        totalPendientes,
        porcentajeRevisado
    );
  }

  private String validarYNormalizarEstado(String estado) {
    if (estado == null || estado.isBlank()) {
      return null;
    }
    String normalizado = estado.trim().toUpperCase(Locale.ROOT);
    if (!"PENDIENTE".equals(normalizado) && !"REVISADO".equals(normalizado)) {
      throw new EstadoRevisionInvalidoException(
          "Estado de filtro inválido: '" + estado + "'. Valores permitidos: PENDIENTE o REVISADO.");
    }
    return normalizado;
  }
}
