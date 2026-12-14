<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>

<!doctype html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Supervisión de Pedidos - ISIL</title>
    <c:url var="cssUrl" value="/assets/css/app.css"/>
    <link rel="stylesheet" href="${cssUrl}">
    <style>
        .badge {
            display: inline-block;
            padding: 4px 10px;
            border-radius: 12px;
            font-size: 0.78rem;
            font-weight: 700;
            text-transform: uppercase;
        }
        .badge-pendiente {
            background: #fff3cd;
            color: #856404;
            border: 1px solid #ffeeba;
        }
        .badge-revisado {
            background: #d4edda;
            color: #155724;
            border: 1px solid #c3e6cb;
        }
        .badge-lectura {
            background: #e2e8f0;
            color: #475569;
            border: 1px solid #cbd5e1;
        }
        .filtros-estado {
            display: flex;
            flex-wrap: wrap;
            gap: 10px;
            margin-top: 10px;
            margin-bottom: 16px;
            align-items: center;
        }
        .form-revision-inline {
            display: flex;
            gap: 8px;
            align-items: center;
            margin: 0;
        }
        .form-revision-inline input[type="text"] {
            min-height: 36px;
            padding: 4px 8px;
            font-size: 0.85rem;
            width: 220px;
        }
        .form-revision-inline button {
            min-height: 36px;
            padding: 0 12px;
            font-size: 0.82rem;
            background: #184c78;
        }
        .form-revision-inline button:hover {
            background: #123656;
        }
        .resumen-kpi-grid {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
            gap: 16px;
            margin-bottom: 12px;
        }
        .kpi-card {
            background: #f8fafc;
            border: 1px solid #e2e8f0;
            border-radius: 8px;
            padding: 16px;
            text-align: center;
        }
        .kpi-card .kpi-label {
            font-size: 0.82rem;
            font-weight: 600;
            color: #64748b;
            text-transform: uppercase;
            letter-spacing: .05em;
            margin-bottom: 4px;
        }
        .kpi-card .kpi-valor {
            font-size: 1.6rem;
            font-weight: 800;
            color: #1e293b;
        }
        .alerta.aviso {
            background: #fff8e1;
            border: 1px solid #ffe082;
            color: #6d4c41;
        }
    </style>
</head>
<body>
<div class="contenedor">
    <header class="cabecera">
        <div>
            <p class="eyebrow">Evaluación Integral · Microservicios · Supervisión Distribuida</p>
            <h1>Supervisión y Revisión de Pedidos</h1>
            <p class="subtitulo">
                Web (8081) → API Gateway (18080) → pedidos-reportes-service (8083) / pedidos-service (8085) con transacción local en MySQL.
            </p>
        </div>

        <div class="acciones-cabecera">
            <c:url var="pedidosUrl" value="/pedidos"/>
            <a href="${pedidosUrl}" class="boton-link boton-link-secundario">
                <span aria-hidden="true">←</span>
                Registrar pedidos
            </a>

            <c:url var="reportesUrl" value="/reportes/pedidos"/>
            <a href="${reportesUrl}" class="boton-link boton-link-secundario">
                Reportes
            </a>

            <c:url var="logoutUrl" value="/logout"/>
            <form method="post" action="${logoutUrl}">
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
                <button type="submit">Cerrar sesión</button>
            </form>
        </div>
    </header>

    <c:if test="${not empty mensajeExito}">
        <div class="alerta exito">
            <c:out value="${mensajeExito}"/>
        </div>
    </c:if>

    <c:if test="${not empty mensajeError}">
        <div class="alerta error">
            <c:out value="${mensajeError}"/>
        </div>
    </c:if>

    <c:if test="${not servicioDisponible}">
        <div class="alerta aviso">
            <strong>Servicio temporalmente no disponible:</strong>
            <c:out value="${mensajeAdvertencia}"/>
        </div>
    </c:if>

    <section class="tarjeta">
        <h2>Resumen de supervisión</h2>
        <div class="resumen-kpi-grid">
            <div class="kpi-card">
                <div class="kpi-label">Total Pedidos</div>
                <div class="kpi-valor"><c:out value="${estadisticas.totalPedidos}"/></div>
            </div>
            <div class="kpi-card">
                <div class="kpi-label">Total Revisados</div>
                <div class="kpi-valor" style="color: #155724;"><c:out value="${estadisticas.totalRevisados}"/></div>
            </div>
            <div class="kpi-card">
                <div class="kpi-label">Total Pendientes</div>
                <div class="kpi-valor" style="color: #b45309;"><c:out value="${estadisticas.totalPendientes}"/></div>
            </div>
            <div class="kpi-card">
                <div class="kpi-label">% Revisado</div>
                <div class="kpi-valor" style="color: #1e40af;">
                    <fmt:formatNumber value="${estadisticas.porcentajeRevisado}" minFractionDigits="1" maxFractionDigits="2"/>%
                </div>
            </div>
        </div>
    </section>

    <section class="tarjeta">
        <div class="titulo-tabla-acciones">
            <div>
                <h2>Bandeja de pedidos para supervisión</h2>
                <div class="filtros-estado">
                    <span>Filtrar por estado:</span>
                    <c:url var="urlTodos" value="/supervision/pedidos"/>
                    <c:url var="urlPendientes" value="/supervision/pedidos?estado=PENDIENTE"/>
                    <c:url var="urlRevisados" value="/supervision/pedidos?estado=REVISADO"/>
                    <a href="${urlTodos}"
                       class="boton-link ${empty estadoFiltro ? 'boton-link-primario' : 'boton-link-secundario'}"
                       style="min-height: 32px; padding: 0 10px; font-size: 0.8rem;">Todos</a>
                    <a href="${urlPendientes}"
                       class="boton-link ${estadoFiltro eq 'PENDIENTE' ? 'boton-link-primario' : 'boton-link-secundario'}"
                       style="min-height: 32px; padding: 0 10px; font-size: 0.8rem;">Pendientes</a>
                    <a href="${urlRevisados}"
                       class="boton-link ${estadoFiltro eq 'REVISADO' ? 'boton-link-primario' : 'boton-link-secundario'}"
                       style="min-height: 32px; padding: 0 10px; font-size: 0.8rem;">Revisados</a>
                </div>
            </div>
        </div>

        <div class="tabla-scroll">
            <table>
                <thead>
                <tr>
                    <th>ID</th>
                    <th>Cliente</th>
                    <th>Producto</th>
                    <th>Total</th>
                    <th>Estado</th>
                    <th>Observación</th>
                    <th>Fecha Revisión</th>
                    <th>Acción</th>
                </tr>
                </thead>
                <tbody>
                <c:choose>
                    <c:when test="${empty pedidos}">
                        <tr>
                            <td colspan="8" class="sin-datos">No se encontraron pedidos con el criterio seleccionado.</td>
                        </tr>
                    </c:when>
                    <c:otherwise>
                        <c:forEach var="p" items="${pedidos}">
                            <tr>
                                <td><strong>#<c:out value="${p.pedidoId}"/></strong></td>
                                <td><c:out value="${p.cliente}"/></td>
                                <td>
                                    <c:out value="${empty p.productoNombre ? p.productoCodigo : p.productoNombre}"/>
                                    <br>
                                    <small style="color: #64748b;">Código: <c:out value="${p.productoCodigo}"/></small>
                                </td>
                                <td>
                                    S/ <fmt:formatNumber value="${p.total}" minFractionDigits="2" maxFractionDigits="2"/>
                                </td>
                                <td>
                                    <c:choose>
                                        <c:when test="${p.revisado}">
                                            <span class="badge badge-revisado">Revisado</span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge badge-pendiente">Pendiente</span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td>
                                    <c:choose>
                                        <c:when test="${not empty p.observacion}">
                                            <c:out value="${p.observacion}"/>
                                        </c:when>
                                        <c:otherwise>
                                            <span style="color: #94a3b8;">-</span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td>
                                    <c:choose>
                                        <c:when test="${not empty p.fechaRevision}">
                                            <c:out value="${fn:replace(p.fechaRevision, 'T', ' ')}"/>
                                        </c:when>
                                        <c:otherwise>
                                            <span style="color: #94a3b8;">-</span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td>
                                    <c:choose>
                                        <c:when test="${p.revisado}">
                                            <span style="color: #155724; font-weight: 700; font-size: 0.85rem;">Revisado</span>
                                        </c:when>
                                        <c:when test="${pageContext.request.isUserInRole('OPERADOR')}">
                                            <c:url var="revisarUrl" value="/supervision/pedidos/${p.pedidoId}/revisar"/>
                                            <form method="post" action="${revisarUrl}" class="form-revision-inline">
                                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
                                                <input type="text"
                                                       name="observacion"
                                                       placeholder="Ej. Conforme"
                                                       maxlength="500"
                                                       required>
                                                <button type="submit">Revisar</button>
                                            </form>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge badge-lectura">Solo consulta</span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                            </tr>
                        </c:forEach>
                    </c:otherwise>
                </c:choose>
                </tbody>
            </table>
        </div>
    </section>
</div>
</body>
</html>
