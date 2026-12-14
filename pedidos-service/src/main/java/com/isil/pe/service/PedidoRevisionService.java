package com.isil.pe.service;

import com.isil.pe.controller.dto.PedidoRevisionDto;
import com.isil.pe.controller.dto.RevisionRegistradaResponse;
import java.util.List;

public interface PedidoRevisionService {

  RevisionRegistradaResponse registrarRevision(long pedidoId, String observacion);

  List<PedidoRevisionDto> listarRevisiones(String estado);
}
