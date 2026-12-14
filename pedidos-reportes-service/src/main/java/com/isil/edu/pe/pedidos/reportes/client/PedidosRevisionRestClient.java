package com.isil.edu.pe.pedidos.reportes.client;

import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionDto;
import com.isil.edu.pe.pedidos.reportes.exception.EstadoRevisionInvalidoException;
import com.isil.edu.pe.pedidos.reportes.exception.PedidosServicioNoDisponibleException;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class PedidosRevisionRestClient implements PedidosRevisionClient {

  private static final ParameterizedTypeReference<List<PedidoRevisionDto>> LISTA_REVISIONES_TYPE =
      new ParameterizedTypeReference<>() { };

  private final RestClient restClient;

  public PedidosRevisionRestClient(@Qualifier("pedidosApiRestClient") RestClient restClient) {
    this.restClient = restClient;
  }

  @Override
  public List<PedidoRevisionDto> listarRevisiones(String estado) {
    try {
      RestClient.RequestHeadersUriSpec<?> requestSpec = restClient.get();
      RestClient.RequestHeadersSpec<?> headersSpec = (estado == null || estado.isBlank())
          ? requestSpec.uri("/api/v1/pedidos/revisiones")
          : requestSpec.uri(uriBuilder -> uriBuilder
              .path("/api/v1/pedidos/revisiones")
              .queryParam("estado", estado.trim())
              .build());

      List<PedidoRevisionDto> resultado = headersSpec
          .accept(MediaType.APPLICATION_JSON)
          .retrieve()
          .body(LISTA_REVISIONES_TYPE);

      return resultado != null ? resultado : List.of();
    } catch (RestClientResponseException e) {
      if (e.getStatusCode().value() == 400) {
        throw new EstadoRevisionInvalidoException(
            "Estado de filtro inválido. Valores permitidos: PENDIENTE o REVISADO.");
      }
      throw new PedidosServicioNoDisponibleException(
          "El servicio pedidos-service respondió con error HTTP " + e.getStatusCode().value() + ".",
          e);
    } catch (RestClientException | IllegalStateException e) {
      throw new PedidosServicioNoDisponibleException(
          "No fue posible comunicarse con pedidos-service para consultar las revisiones.",
          e);
    }
  }
}
