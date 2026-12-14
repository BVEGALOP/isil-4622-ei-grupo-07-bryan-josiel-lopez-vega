package com.isil.pe.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.isil.pe.controller.dto.PedidoRevisionDto;
import com.isil.pe.controller.dto.RevisionRegistradaResponse;
import com.isil.pe.entity.Pedido;
import com.isil.pe.exception.PedidoException;
import com.isil.pe.exception.PedidoNoEncontradoException;
import com.isil.pe.exception.PedidoYaRevisadoException;
import com.isil.pe.repository.PedidoRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class PedidoRevisionTransactionalTest {

  @Autowired
  private PedidoRevisionService pedidoRevisionService;

  @Autowired
  private PedidoRepository pedidoRepository;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void setUp() {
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
  @DisplayName("Commit real: revisión válida actualiza pedido.revisado e inserta fila única en pedido_revision")
  void debeConfirmarCommitRealAlRegistrarRevisionValida() {
    Pedido pedido = crearPedido("Ana Torres", "LAP-001", "Laptop Pro", new BigDecimal("2500.00"), 1);

    RevisionRegistradaResponse respuesta =
        pedidoRevisionService.registrarRevision(pedido.getId(), "  Conforme con despacho  ");

    assertEquals(pedido.getId(), respuesta.pedidoId());
    assertTrue(respuesta.revisado());
    assertEquals("Conforme con despacho", respuesta.observacion());
    assertNotNull(respuesta.fechaRevision());

    Pedido pedidoActualizado = pedidoRepository.findById(pedido.getId()).orElseThrow();
    assertTrue(pedidoActualizado.isRevisado());

    Map<String, Object> fila = jdbcTemplate.queryForMap(
        "SELECT pedido_id, observacion, fecha_revision FROM pedido_revision WHERE pedido_id = ?",
        pedido.getId());
    assertEquals(pedido.getId(), ((Number) fila.get("pedido_id")).longValue());
    assertEquals("Conforme con despacho", fila.get("observacion"));
    assertNotNull(fila.get("fecha_revision"));
  }

  @Test
  @DisplayName("C6 Rollback real: fallo forzado en INSERT de revisión revierte el UPDATE sobre pedido sin crear filas")
  void debeRevertirUpdateCuandoFallaInsertDeRevision() {
    Pedido pedido = crearPedido("Carlos Ruiz", "MOU-001", "Mouse Optico", new BigDecimal("60.00"), 2);
    jdbcTemplate.execute(
        "ALTER TABLE pedido_revision ADD CONSTRAINT chk_forzar_fallo_insert CHECK (observacion <> 'FORZAR_ERROR_INSERT')");

    assertThrows(DataIntegrityViolationException.class, () ->
        pedidoRevisionService.registrarRevision(pedido.getId(), "FORZAR_ERROR_INSERT"));

    Pedido pedidoTrasRollback = pedidoRepository.findById(pedido.getId()).orElseThrow();
    assertFalse(pedidoTrasRollback.isRevisado(), "El estado revisado debe revertirse a false");

    Integer conteoRevisiones = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM pedido_revision WHERE pedido_id = ?",
        Integer.class,
        pedido.getId());
    assertEquals(0, conteoRevisiones, "No debe existir ninguna fila nueva en pedido_revision");
  }

  @Test
  @DisplayName("C3 Duplicado: rechaza segunda revisión sin alterar observación ni cantidad de filas")
  void debeRechazarRevisionDuplicadaSinAlterarDatos() {
    Pedido pedido = crearPedido("Lucia Perez", "TEC-001", "Teclado", new BigDecimal("150.00"), 1);
    pedidoRevisionService.registrarRevision(pedido.getId(), "Primera revision conforme");

    assertThrows(PedidoYaRevisadoException.class, () ->
        pedidoRevisionService.registrarRevision(pedido.getId(), "Intento duplicado"));

    Integer conteo = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM pedido_revision WHERE pedido_id = ?",
        Integer.class,
        pedido.getId());
    assertEquals(1, conteo);

    String observacionPersistida = jdbcTemplate.queryForObject(
        "SELECT observacion FROM pedido_revision WHERE pedido_id = ?",
        String.class,
        pedido.getId());
    assertEquals("Primera revision conforme", observacionPersistida);
  }

  @Test
  @DisplayName("C4 y C5: validaciones de entrada y consultas filtradas PENDIENTE / REVISADO / todos")
  void debeValidarEntradasYFiltrarRevisionesCorrectamente() {
    Pedido pendiente = crearPedido("Pedro Diaz", "MON-001", "Monitor", new BigDecimal("850.00"), 1);
    Pedido revisado = crearPedido("Rosa Vega", "LAP-001", "Laptop", new BigDecimal("2500.00"), 1);
    pedidoRevisionService.registrarRevision(revisado.getId(), "Verificado");

    assertThrows(PedidoException.class, () -> pedidoRevisionService.registrarRevision(0, "Obs"));
    assertThrows(PedidoException.class, () -> pedidoRevisionService.registrarRevision(pendiente.getId(), "   "));
    assertThrows(PedidoNoEncontradoException.class, () -> pedidoRevisionService.registrarRevision(999999L, "Obs"));
    assertThrows(PedidoException.class, () -> pedidoRevisionService.listarRevisiones("INVALIDO"));

    List<PedidoRevisionDto> todos = pedidoRevisionService.listarRevisiones(null);
    assertEquals(2, todos.size());

    List<PedidoRevisionDto> soloPendientes = pedidoRevisionService.listarRevisiones("PENDIENTE");
    assertEquals(1, soloPendientes.size());
    assertEquals(pendiente.getId(), soloPendientes.getFirst().pedidoId());
    assertFalse(soloPendientes.getFirst().revisado());
    assertNull(soloPendientes.getFirst().observacion());
    assertNull(soloPendientes.getFirst().fechaRevision());

    List<PedidoRevisionDto> soloRevisados = pedidoRevisionService.listarRevisiones("REVISADO");
    assertEquals(1, soloRevisados.size());
    assertEquals(revisado.getId(), soloRevisados.getFirst().pedidoId());
    assertTrue(soloRevisados.getFirst().revisado());
    assertEquals("Verificado", soloRevisados.getFirst().observacion());
    assertNotNull(soloRevisados.getFirst().fechaRevision());
  }

  private Pedido crearPedido(String cliente, String codigo, String nombre, BigDecimal precio, int cantidad) {
    Pedido pedido = new Pedido(
        cliente,
        codigo,
        nombre,
        precio,
        cantidad,
        precio.multiply(BigDecimal.valueOf(cantidad)));
    return pedidoRepository.saveAndFlush(pedido);
  }
}
