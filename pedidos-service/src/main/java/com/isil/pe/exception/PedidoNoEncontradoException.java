package com.isil.pe.exception;

public class PedidoNoEncontradoException extends RuntimeException {

  public PedidoNoEncontradoException(long pedidoId) {
    super("No se encontró el pedido con ID: " + pedidoId);
  }
}
