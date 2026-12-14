package com.isil.edu.pe.pedidos.reportes.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.isil.edu.pe.pedidos.reportes.client.PedidosRevisionClient;
import com.isil.edu.pe.pedidos.reportes.controller.dto.PedidoRevisionDto;
import com.isil.edu.pe.pedidos.reportes.exception.PedidosServicioNoDisponibleException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("test")
class PedidoReporteRevisionControllerTest {

  private MockMvc mockMvc;

  @Autowired
  private WebApplicationContext context;

  @MockitoBean
  private PedidosRevisionClient pedidosRevisionClient;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
  }

  @Test
  @DisplayName("GET /api/v1/pedidos/revisiones delega en PedidosRevisionClient y rechaza estado inválido con 400")
  void debeListarRevisionesYValidarEstado() throws Exception {
    PedidoRevisionDto pendiente = new PedidoRevisionDto(
        10L, "Ana Torres", "LAP-001", "Laptop", new BigDecimal("2500.00"),
        LocalDateTime.of(2026, 12, 1, 10, 0), false, null, null);
    when(pedidosRevisionClient.listarRevisiones("PENDIENTE")).thenReturn(List.of(pendiente));

    mockMvc.perform(get("/api/v1/pedidos/revisiones").param("estado", "PENDIENTE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].pedidoId").value(10))
        .andExpect(jsonPath("$[0].revisado").value(false))
        .andExpect(jsonPath("$[0].observacion").value(nullValue()));

    mockMvc.perform(get("/api/v1/pedidos/revisiones").param("estado", "INVALIDO"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));
  }

  @Test
  @DisplayName("GET /api/v1/pedidos/estadisticas/revisiones calcula totales y porcentaje en Service (incluyendo caso vacío)")
  void debeCalcularEstadisticasDesdeApiDePedidos() throws Exception {
    PedidoRevisionDto revisado = new PedidoRevisionDto(
        1L, "Ana", "LAP-001", "Laptop", new BigDecimal("2500.00"),
        LocalDateTime.of(2026, 12, 1, 10, 0), true, "Conforme",
        LocalDateTime.of(2026, 12, 1, 11, 0));
    PedidoRevisionDto pendiente = new PedidoRevisionDto(
        2L, "Luis", "MOU-001", "Mouse", new BigDecimal("80.00"),
        LocalDateTime.of(2026, 12, 1, 10, 30), false, null, null);
    when(pedidosRevisionClient.listarRevisiones(null)).thenReturn(List.of(revisado, pendiente));

    mockMvc.perform(get("/api/v1/pedidos/estadisticas/revisiones"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalPedidos").value(2))
        .andExpect(jsonPath("$.totalRevisados").value(1))
        .andExpect(jsonPath("$.totalPendientes").value(1))
        .andExpect(jsonPath("$.porcentajeRevisado").value(50.0));

    when(pedidosRevisionClient.listarRevisiones(null)).thenReturn(List.of());
    mockMvc.perform(get("/api/v1/pedidos/estadisticas/revisiones"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalPedidos").value(0))
        .andExpect(jsonPath("$.porcentajeRevisado").value(0.0));
  }

  @Test
  @DisplayName("Retorna 503 Service Unavailable cuando pedidos-service no está disponible")
  void debeRetornar503CuandoPedidosNoEstaDisponible() throws Exception {
    when(pedidosRevisionClient.listarRevisiones(null))
        .thenThrow(new PedidosServicioNoDisponibleException("Servicio pedidos-service caído", null));

    mockMvc.perform(get("/api/v1/pedidos/estadisticas/revisiones"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.status").value(503));
  }
}
