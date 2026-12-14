package com.isil.edu.pe.pedidos.reportes.client;

import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionDto;
import java.util.List;

public interface PedidosRevisionClient {

  List<PedidoRevisionDto> listarRevisiones(String estado);
}
