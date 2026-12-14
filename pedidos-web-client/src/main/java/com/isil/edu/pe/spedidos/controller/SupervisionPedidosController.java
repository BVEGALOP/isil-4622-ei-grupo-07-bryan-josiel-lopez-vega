package com.isil.edu.pe.spedidos.controller;

import com.isil.edu.pe.spedidos.client.reportes.PedidoReporteClient;
import com.isil.edu.pe.spedidos.client.reportes.PedidoReporteNoDisponibleException;
import com.isil.edu.pe.spedidos.client.reportes.dto.EstadisticasRevisionesResponse;
import com.isil.edu.pe.spedidos.client.reportes.dto.PedidoRevisionResponse;
import com.isil.edu.pe.spedidos.exception.PedidoException;
import com.isil.edu.pe.spedidos.exception.PedidosRemotoException;
import com.isil.edu.pe.spedidos.service.PedidoRemotoService;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Controlador web MVC para la bandeja de supervisión y revisión de pedidos.
 * Toda consulta y acción de negocio pasa exclusivamente por API Gateway (18080).
 */
@Controller
@RequestMapping("/supervision/pedidos")
public class SupervisionPedidosController {

  private static final Logger log = LoggerFactory.getLogger(SupervisionPedidosController.class);

  private final PedidoRemotoService pedidoRemotoService;
  private final PedidoReporteClient pedidoReporteClient;

  public SupervisionPedidosController(
      PedidoRemotoService pedidoRemotoService,
      PedidoReporteClient pedidoReporteClient) {
    this.pedidoRemotoService = pedidoRemotoService;
    this.pedidoReporteClient = pedidoReporteClient;
  }

  @GetMapping
  public String listarSupervision(
      @RequestParam(name = "estado", required = false) String estado,
      Model model,
      HttpServletResponse response) {

    String filtroNormalizado = (estado == null || estado.isBlank()) ? "" : estado.trim().toUpperCase();
    model.addAttribute("estadoFiltro", filtroNormalizado);

    try {
      List<PedidoRevisionResponse> pedidos = pedidoReporteClient.listarRevisiones(
          filtroNormalizado.isEmpty() ? null : filtroNormalizado);
      EstadisticasRevisionesResponse estadisticas = pedidoReporteClient.obtenerEstadisticasRevisiones();
      model.addAttribute("pedidos", pedidos);
      model.addAttribute("estadisticas", estadisticas);
      model.addAttribute("servicioDisponible", true);
    } catch (PedidoException e) {
      response.setStatus(HttpStatus.BAD_REQUEST.value());
      model.addAttribute("servicioDisponible", true);
      model.addAttribute("mensajeError", e.getMessage());
      model.addAttribute("pedidos", List.of());
      model.addAttribute("estadisticas", new EstadisticasRevisionesResponse(0, 0, 0, 0.0));
    } catch (PedidoReporteNoDisponibleException e) {
      response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
      model.addAttribute("servicioDisponible", false);
      model.addAttribute("mensajeAdvertencia", e.getMessage());
      model.addAttribute("pedidos", List.of());
      model.addAttribute("estadisticas", new EstadisticasRevisionesResponse(0, 0, 0, 0.0));
    } catch (RuntimeException e) {
      log.error("Error inesperado al cargar la bandeja de supervisión de pedidos.", e);
      response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
      model.addAttribute("servicioDisponible", false);
      model.addAttribute("mensajeAdvertencia",
          "Ocurrió un error interno al consultar la bandeja de supervisión.");
      model.addAttribute("pedidos", List.of());
      model.addAttribute("estadisticas", new EstadisticasRevisionesResponse(0, 0, 0, 0.0));
    }

    return "supervision-pedidos";
  }

  @PostMapping("/{id}/revisar")
  public String revisarPedido(
      @PathVariable("id") long id,
      @RequestParam(name = "observacion", defaultValue = "") String observacion,
      RedirectAttributes redirectAttributes) {
    try {
      pedidoRemotoService.registrarRevision(id, observacion);
      redirectAttributes.addFlashAttribute("mensajeExito",
          "Revisión del pedido #" + id + " registrada correctamente.");
    } catch (PedidoException | PedidosRemotoException e) {
      redirectAttributes.addFlashAttribute("mensajeError", e.getMessage());
    } catch (RuntimeException e) {
      log.error("Error inesperado al registrar revisión para pedido #{}", id, e);
      redirectAttributes.addFlashAttribute("mensajeError",
          "Ocurrió un error interno al procesar la revisión del pedido.");
    }
    return "redirect:/supervision/pedidos";
  }
}
