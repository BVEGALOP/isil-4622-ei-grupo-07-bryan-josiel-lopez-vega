package com.isil.edu.pe.spedidos.controller.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RevisionRegistradaDto {

  private Long pedidoId;
  private boolean revisado;
  private String observacion;
  private LocalDateTime fechaRevision;
}
