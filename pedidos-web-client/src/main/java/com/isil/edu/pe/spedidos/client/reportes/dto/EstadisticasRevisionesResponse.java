package com.isil.edu.pe.spedidos.client.reportes.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EstadisticasRevisionesResponse {

  private long totalPedidos;
  private long totalRevisados;
  private long totalPendientes;
  private double porcentajeRevisado;
}
