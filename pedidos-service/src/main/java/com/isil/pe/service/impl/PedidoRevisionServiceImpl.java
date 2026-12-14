package com.isil.pe.service.impl;

import com.isil.pe.controller.dto.PedidoRevisionDto;
import com.isil.pe.controller.dto.RevisionRegistradaResponse;
import com.isil.pe.exception.PedidoException;
import com.isil.pe.exception.PedidoNoEncontradoException;
import com.isil.pe.exception.PedidoYaRevisadoException;
import com.isil.pe.repository.PedidoRevisionJdbcRepository;
import com.isil.pe.service.PedidoRevisionService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementación transaccional de la supervisión y revisión de pedidos.
 * Ejecuta el UPDATE condicional sobre pedido y el INSERT en pedido_revision
 * dentro de una única transacción local sin alterar el stock en inventario-service.
 */
@Service
public class PedidoRevisionServiceImpl implements PedidoRevisionService {

  private static final int MAX_OBSERVACION_LENGTH = 500;

  private final PedidoRevisionJdbcRepository revisionRepository;

  public PedidoRevisionServiceImpl(PedidoRevisionJdbcRepository revisionRepository) {
    this.revisionRepository = revisionRepository;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public RevisionRegistradaResponse registrarRevision(long pedidoId, String observacion) {
    String observacionLimpia = validarDatosRevision(pedidoId, observacion);

    if (!revisionRepository.existePedido(pedidoId)) {
      throw new PedidoNoEncontradoException(pedidoId);
    }

    if (revisionRepository.estaRevisado(pedidoId)) {
      throw new PedidoYaRevisadoException(pedidoId);
    }

    int filasPedido = revisionRepository.marcarComoRevisado(pedidoId);
    if (filasPedido != 1) {
      throw new PedidoYaRevisadoException(pedidoId);
    }

    LocalDateTime fechaRevision = LocalDateTime.now().withNano(0);
    int filasRevision = revisionRepository.insertarRevision(pedidoId, observacionLimpia, fechaRevision);
    if (filasRevision != 1) {
      throw new IllegalStateException("No fue posible insertar la revisión del pedido #" + pedidoId);
    }

    return new RevisionRegistradaResponse(pedidoId, true, observacionLimpia, fechaRevision);
  }

  @Override
  @Transactional(readOnly = true)
  public List<PedidoRevisionDto> listarRevisiones(String estado) {
    if (estado == null || estado.isBlank()) {
      return revisionRepository.listarRevisiones(null);
    }

    String normalizado = estado.trim().toUpperCase(Locale.ROOT);
    return switch (normalizado) {
      case "PENDIENTE" -> revisionRepository.listarRevisiones(false);
      case "REVISADO" -> revisionRepository.listarRevisiones(true);
      default -> throw new PedidoException(
          "Estado de filtro inválido: '" + estado + "'. Valores permitidos: PENDIENTE o REVISADO.");
    };
  }

  private String validarDatosRevision(long pedidoId, String observacion) {
    if (pedidoId <= 0) {
      throw new PedidoException("El ID del pedido debe ser mayor que cero.");
    }
    if (observacion == null || observacion.isBlank()) {
      throw new PedidoException("La observación es obligatoria y no puede estar vacía.");
    }
    String limpia = observacion.trim();
    if (limpia.length() > MAX_OBSERVACION_LENGTH) {
      throw new PedidoException("La observación no puede superar los " + MAX_OBSERVACION_LENGTH + " caracteres.");
    }
    return limpia;
  }
}
