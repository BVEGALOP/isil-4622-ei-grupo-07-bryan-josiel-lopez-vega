package com.isil.edu.pe.spedidos.client.reportes.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PedidoRevisionResponse {

  private Long pedidoId;
  private String cliente;
  private String productoCodigo;
  private String productoNombre;
  private BigDecimal total;
  private LocalDateTime fecha;
  private boolean revisado;
  private String observacion;
  private LocalDateTime fechaRevision;
}
