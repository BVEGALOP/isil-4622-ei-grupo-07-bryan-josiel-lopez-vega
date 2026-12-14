package com.isil.pe.controller;

import com.isil.pe.exception.PedidoException;
import com.isil.pe.exception.PedidoNoEncontradoException;
import com.isil.pe.exception.PedidoYaRevisadoException;
import com.isil.pe.inventario.InventarioNoDisponibleException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class PedidoApiAdvice {

  @ExceptionHandler(PedidoException.class)
  ProblemDetail negocio(PedidoException e) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    problem.setTitle("Solicitud inválida");
    return problem;
  }

  @ExceptionHandler(PedidoNoEncontradoException.class)
  ProblemDetail noEncontrado(PedidoNoEncontradoException e) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    problem.setTitle("Pedido no encontrado");
    return problem;
  }

  @ExceptionHandler(PedidoYaRevisadoException.class)
  ProblemDetail duplicado(PedidoYaRevisadoException e) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    problem.setTitle("Revisión duplicada");
    return problem;
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ProblemDetail integridad(DataIntegrityViolationException e) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(
        HttpStatus.CONFLICT,
        "No se pudo completar la operación por conflicto de integridad o revisión duplicada.");
    problem.setTitle("Conflicto de integridad");
    return problem;
  }

  @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
  ProblemDetail formatoInvalido(Exception e) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(
        HttpStatus.BAD_REQUEST,
        "Los datos enviados tienen un formato inválido.");
    problem.setTitle("Formato de solicitud inválido");
    return problem;
  }

  @ExceptionHandler(InventarioNoDisponibleException.class)
  ProblemDetail inventario(InventarioNoDisponibleException e) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
        "Inventario no disponible; si se inició una reserva, comprobar su resultado antes de repetir.");
  }
}
