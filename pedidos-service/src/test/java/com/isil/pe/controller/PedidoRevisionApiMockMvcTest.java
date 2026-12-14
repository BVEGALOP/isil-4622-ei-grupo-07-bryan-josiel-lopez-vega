package com.isil.pe.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.isil.pe.entity.Pedido;
import com.isil.pe.repository.PedidoRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("test")
class PedidoRevisionApiMockMvcTest {

  private MockMvc mockMvc;

  @Autowired
  private WebApplicationContext context;

  @Autowired
  private PedidoRepository pedidoRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context).build();

    jdbcTemplate.execute("""
        CREATE TABLE IF NOT EXISTS pedido_revision (
            id BIGINT AUTO_INCREMENT PRIMARY KEY,
            pedido_id BIGINT NOT NULL,
            observacion VARCHAR(500) NOT NULL,
            fecha_revision TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            CONSTRAINT fk_pedido_revision_pedido FOREIGN KEY (pedido_id) REFERENCES pedido(id),
            CONSTRAINT uk_pedido_revision_pedido UNIQUE (pedido_id)
        )
        """);
    jdbcTemplate.execute("ALTER TABLE pedido_revision DROP CONSTRAINT IF EXISTS chk_forzar_fallo_insert");
    jdbcTemplate.execute("DELETE FROM pedido_revision");
    pedidoRepository.deleteAll();
  }

  @Test
  @DisplayName("Contrato HTTP: POST revisión válida (201) y repetición duplicada retorna 409 Conflict")
  void debeRetornar201EnRevisionValidaY409EnDuplicado() throws Exception {
    Pedido pedido = pedidoRepository.saveAndFlush(new Pedido(
        "Elena Salas", "LAP-001", "Laptop", new BigDecimal("2500.00"), 1, new BigDecimal("2500.00")));

    mockMvc.perform(post("/api/v1/pedidos/{id}/revisiones", pedido.getId())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"observacion":"Conforme"}
                """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.pedidoId").value(pedido.getId()))
        .andExpect(jsonPath("$.revisado").value(true))
        .andExpect(jsonPath("$.observacion").value("Conforme"))
        .andExpect(jsonPath("$.fechaRevision").isNotEmpty());

    mockMvc.perform(post("/api/v1/pedidos/{id}/revisiones", pedido.getId())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"observacion":"Segundo intento"}
                """))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  @DisplayName("Contrato HTTP: validación de observación vacía (400) e ID inexistente (404)")
  void debeRetornar400PorObservacionVaciaY404PorIdInexistente() throws Exception {
    Pedido pedido = pedidoRepository.saveAndFlush(new Pedido(
        "Mario Casas", "MOU-001", "Mouse", new BigDecimal("80.00"), 1, new BigDecimal("80.00")));

    mockMvc.perform(post("/api/v1/pedidos/{id}/revisiones", pedido.getId())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"observacion":"   "}
                """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    mockMvc.perform(post("/api/v1/pedidos/{id}/revisiones", 999999L)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"observacion":"Conforme"}
                """))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  @DisplayName("Contrato HTTP: GET /api/v1/pedidos/revisiones filtra PENDIENTE/REVISADO y rechaza estado inválido (400)")
  void debeListarRevisionesFiltradasYRechazarEstadoInvalido() throws Exception {
    Pedido p1 = pedidoRepository.saveAndFlush(new Pedido(
        "Cliente Pendiente", "TEC-001", "Teclado", new BigDecimal("120.00"), 1, new BigDecimal("120.00")));
    Pedido p2 = pedidoRepository.saveAndFlush(new Pedido(
        "Cliente Revisado", "MON-001", "Monitor", new BigDecimal("900.00"), 1, new BigDecimal("900.00")));

    mockMvc.perform(post("/api/v1/pedidos/{id}/revisiones", p2.getId())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"observacion":"Aprobado"}
                """))
        .andExpect(status().isCreated());

    mockMvc.perform(get("/api/v1/pedidos/revisiones").param("estado", "PENDIENTE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].pedidoId").value(p1.getId()))
        .andExpect(jsonPath("$[0].revisado").value(false))
        .andExpect(jsonPath("$[0].observacion").value(nullValue()))
        .andExpect(jsonPath("$[0].fechaRevision").value(nullValue()));

    mockMvc.perform(get("/api/v1/pedidos/revisiones").param("estado", "REVISADO"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].pedidoId").value(p2.getId()))
        .andExpect(jsonPath("$[0].revisado").value(true))
        .andExpect(jsonPath("$[0].observacion").value("Aprobado"));

    mockMvc.perform(get("/api/v1/pedidos/revisiones").param("estado", "DESCONOCIDO"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));
  }
}
