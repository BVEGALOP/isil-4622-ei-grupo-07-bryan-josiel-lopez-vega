package com.isil.pe.controller;

import com.isil.pe.controller.dto.CrearPedidoRequest;
import com.isil.pe.controller.dto.PedidoDto;
import com.isil.pe.controller.dto.PedidoRevisionDto;
import com.isil.pe.controller.dto.RegistrarRevisionRequest;
import com.isil.pe.controller.dto.RevisionRegistradaResponse;
import com.isil.pe.exception.PedidoException;
import com.isil.pe.service.PedidoRevisionService;
import com.isil.pe.service.PedidoService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pedidos")
public class PedidoApiController {

  private final PedidoService service;
  private final PedidoRevisionService revisionService;

  public PedidoApiController(PedidoService service, PedidoRevisionService revisionService) {
    this.service = service;
    this.revisionService = revisionService;
  }

  @GetMapping
  public List<PedidoDto> listar() {
    return service.listarPedidos().stream().map(PedidoDto::from).toList();
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public PedidoDto crear(@RequestBody CrearPedidoRequest r) {
    return PedidoDto.from(service.registrarPedido(r.cliente(), r.productoCodigo(), r.cantidad()));
  }

  @PostMapping("/{id}/revisiones")
  @ResponseStatus(HttpStatus.CREATED)
  public RevisionRegistradaResponse registrarRevision(
      @PathVariable("id") long id,
      @RequestBody(required = false) RegistrarRevisionRequest request) {
    if (request == null) {
      throw new PedidoException("El cuerpo de la solicitud es obligatorio.");
    }
    return revisionService.registrarRevision(id, request.observacion());
  }

  @GetMapping("/revisiones")
  public List<PedidoRevisionDto> listarRevisiones(
      @RequestParam(name = "estado", required = false) String estado) {
    return revisionService.listarRevisiones(estado);
  }
}
