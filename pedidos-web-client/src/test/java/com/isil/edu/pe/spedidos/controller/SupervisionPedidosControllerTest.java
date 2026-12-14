package com.isil.edu.pe.spedidos.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.isil.edu.pe.spedidos.client.reportes.PedidoReporteClient;
import com.isil.edu.pe.spedidos.client.reportes.PedidoReporteNoDisponibleException;
import com.isil.edu.pe.spedidos.client.reportes.dto.EstadisticasRevisionesResponse;
import com.isil.edu.pe.spedidos.client.reportes.dto.PedidoRevisionResponse;
import com.isil.edu.pe.spedidos.controller.dto.RevisionRegistradaDto;
import com.isil.edu.pe.spedidos.exception.PedidoException;
import com.isil.edu.pe.spedidos.service.PedidoRemotoService;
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
class SupervisionPedidosControllerTest {

  private MockMvc mockMvc;

  @Autowired
  private WebApplicationContext context;

  @MockitoBean
  private PedidoRemotoService pedidoRemotoService;

  @MockitoBean
  private PedidoReporteClient pedidoReporteClient;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply(springSecurity())
        .build();
  }

  @Test
  @DisplayName("GET /supervision/pedidos permite rol CONSULTA y carga bandeja + estadísticas vía Gateway")
  void debePermitirConsultaEnVistaDeSupervision() throws Exception {
    PedidoRevisionResponse item = new PedidoRevisionResponse(
        1L, "Ana Torres", "LAP-001", "Laptop", new BigDecimal("2500.00"),
        LocalDateTime.of(2026, 12, 1, 10, 0), false, null, null);
    EstadisticasRevisionesResponse stats = new EstadisticasRevisionesResponse(1, 0, 1, 0.0);

    when(pedidoReporteClient.listarRevisiones(null)).thenReturn(List.of(item));
    when(pedidoReporteClient.obtenerEstadisticasRevisiones()).thenReturn(stats);

    mockMvc.perform(get("/supervision/pedidos")
            .with(user("consulta").roles("CONSULTA")))
        .andExpect(status().isOk())
        .andExpect(view().name("supervision-pedidos"))
        .andExpect(model().attribute("servicioDisponible", true))
        .andExpect(model().attributeExists("pedidos", "estadisticas"));
  }

  @Test
  @DisplayName("POST /supervision/pedidos/{id}/revisar rechaza rol CONSULTA con 403 y OPERADOR sin CSRF con 403")
  void debeAplicarSeguridadDeRolesYCsrfEnRevision() throws Exception {
    mockMvc.perform(post("/supervision/pedidos/1/revisar")
            .with(user("consulta").roles("CONSULTA"))
            .with(csrf())
            .param("observacion", "Conforme"))
        .andExpect(status().isForbidden());

    mockMvc.perform(post("/supervision/pedidos/1/revisar")
            .with(user("operador").roles("OPERADOR"))
            .param("observacion", "Conforme"))
        .andExpect(status().isForbidden());

    verifyNoInteractions(pedidoRemotoService);
  }

  @Test
  @DisplayName("POST /supervision/pedidos/{id}/revisar con OPERADOR y CSRF aplica PRG al registrar revisión")
  void debeRegistrarRevisionYRedirigirConPrg() throws Exception {
    when(pedidoRemotoService.registrarRevision(5L, "Conforme"))
        .thenReturn(new RevisionRegistradaDto(5L, true, "Conforme", LocalDateTime.now()));

    mockMvc.perform(post("/supervision/pedidos/5/revisar")
            .with(user("operador").roles("OPERADOR"))
            .with(csrf())
            .param("observacion", "Conforme"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/supervision/pedidos"))
        .andExpect(flash().attributeExists("mensajeExito"));

    verify(pedidoRemotoService).registrarRevision(5L, "Conforme");
  }

  @Test
  @DisplayName("Errores de negocio (409) e indisponibilidad (503) muestran mensajes comprensibles sin trazas")
  void debeManejarErroresDeNegocioEIndisponibilidad() throws Exception {
    when(pedidoRemotoService.registrarRevision(5L, "Duplicado"))
        .thenThrow(new PedidoException("El pedido #5 ya fue revisado anteriormente."));

    mockMvc.perform(post("/supervision/pedidos/5/revisar")
            .with(user("operador").roles("OPERADOR"))
            .with(csrf())
            .param("observacion", "Duplicado"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/supervision/pedidos"))
        .andExpect(flash().attribute("mensajeError", "El pedido #5 ya fue revisado anteriormente."));

    when(pedidoReporteClient.listarRevisiones(null))
        .thenThrow(new PedidoReporteNoDisponibleException("Servicio de reportes no disponible.", null));

    mockMvc.perform(get("/supervision/pedidos")
            .with(user("operador").roles("OPERADOR")))
        .andExpect(status().isServiceUnavailable())
        .andExpect(view().name("supervision-pedidos"))
        .andExpect(model().attribute("servicioDisponible", false))
        .andExpect(model().attributeExists("mensajeAdvertencia"));
  }
}
