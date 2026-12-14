# Evaluación Integral — Sistema de Pedidos Distribuido (NRC 4622 · Grupo 07)

Solución distribuida de **supervisión y revisión de pedidos** evolucionada a partir del código base de Semana 15 (`feature/sistema-pedidos-microservicios`) e integrando el núcleo transaccional de PA4 en una arquitectura de microservicios con interoperabilidad **Spring Boot ↔ Jakarta EE (WildFly)**, **MySQL** y **SQL Server**.

- **Curso:** Desarrollo de Aplicaciones Empresariales Avanzado (NRC 4622)
- **Periodo:** 2026-20
- **Grupo:** Grupo 07
- **Rama de trabajo:** `feature/ei-grupo-07`

---

## 1. Requisitos y Versiones

| Componente / Herramienta | Versión |
| :--- | :--- |
| Java (JDK) | 21 (compatible con JDK 21+) |
| Apache Maven | 3.9+ |
| Spring Boot | 4.1.1 |
| Spring Cloud | 2025.1.5 |
| Jakarta EE / WildFly | Jakarta EE 11.0.0 / WildFly 41.0.0.Final |
| MySQL | 8.x (`pedidosdb`, puerto `3306`) |
| Microsoft SQL Server | 2019/2022 (`InventarioDB`, puerto `1433`) |

---

## 2. Arquitectura y Límites de los Seis Proyectos

| Proyecto | Tecnología | Puerto / Context Path | Registro Eureka | Propiedad de Datos / Responsabilidad |
| :--- | :--- | :--- | :---: | :--- |
| `discovery-server` | Spring Cloud Netflix Eureka Server | `8761` | Servidor | Registro y descubrimiento de servicios (`/actuator/health`). |
| `api-gateway` | Spring Cloud Gateway Server WebMVC | `18080` | Sí (`UP`) | Punto único de entrada REST público; balanceo `lb://`, rewrite de Reportes y solo `GET` de Inventario. |
| `inventario-service` | Jakarta EE 11 / JAX-RS / EJB / JPA | `8082` `/inventario-service` | No | Dueño exclusivo de **SQL Server (`InventarioDB`)**: catálogo, consulta de stock y reserva de stock. |
| `pedidos-service` | Spring Boot 4.1.1 REST + JPA + JDBC | `8085` | Sí (`UP`) | Dueño exclusivo de escritura en **MySQL (`pedidosdb`)**: creación de pedidos (reserva HTTP directa a Jakarta) y revisión transaccional (`@Transactional` sobre `pedido` + `pedido_revision`). |
| `pedidos-reportes-service` | Spring Boot 4.1.1 REST + RestClient | `8083` `/pedidos-reportes-service` | Sí (`UP`) | Reportes históricos (deuda documentada JDBC) y consultas desacopladas de revisiones/estadísticas vía `RestClient` hacia `pedidos-service`. |
| `pedidos-web-client` | Spring Boot 4.1.1 MVC / JSP + Security | `8081` `/sistema-pedidos` | No | Interfaz web JSP con sesión, roles (`OPERADOR`, `CONSULTA`) y CSRF. Todas sus llamadas de negocio pasan por Gateway (`18080`). |

```text
[Navegador / JSP] ──(Sesión + Roles + CSRF)──► [pedidos-web-client :8081]
                                                         │
                                              (RestClient HTTP/JSON)
                                                         ▼
[Postman / Cliente] ────────────────────────► [api-gateway :18080] ◄──► [discovery-server :8761]
                                                │      │       │
            ┌───────────────────────────────────┘      │       └────────────────────────┐
            │ lb://pedidos-service                     │ lb://pedidos-reportes-service  │ HTTP directo (solo GET)
            ▼                                          ▼                                ▼
 [pedidos-service :8085] ◄──(RestClient)── [pedidos-reportes-service :8083]    [inventario-service :8082]
     │              │                             │ (solo reportes                    (Jakarta EE / WildFly)
     ▼              │ (POST reserva HTTP          │  históricos JDBC)                          │
[MySQL pedidosdb]   │  directo configurable)      ▼                                            ▼
                    └────────────────────────────────────────────────────────────────► [SQL Server InventarioDB]
```

### Trazabilidad de Reutilización de PA04
Del proyecto previo PA04 (`PROYECTO PA04`) se adaptó el diseño de esquema SQL (`pedido.revisado` y `pedido_revision`), el repositorio parametrizado JDBC de revisión, la vista `supervision-pedidos.jsp` y los escenarios de pruebas transaccionales. Para la Evaluación Integral se realizaron los siguientes cambios arquitectónicos obligatorios:
1. Migración de la escritura transaccional de revisión a `pedidos-service` con contratos REST y códigos HTTP `201/400/404/409`.
2. Desacoplamiento total de `pedidos-reportes-service`: las consultas y estadísticas de revisión consumen `pedidos-service` vía `RestClient` (sin consultar `pedido_revision` en MySQL).
3. Eliminación de acceso local a BD en `pedidos-web-client`: `GET /supervision/pedidos` y `POST /supervision/pedidos/{id}/revisar` consumen exclusivamente el API Gateway (`18080`).

---

## 3. Preparación de Bases de Datos

### MySQL (`pedidosdb`)
Ejecutar en orden los scripts de [database/mysql/](database/mysql/):
1. `database/mysql/01_schema_y_usuarios_pedidosdb.sql` — Crea BD, usuarios de laboratorio y tabla `pedido`.
2. `database/mysql/02_migracion_revision_pedidos.sql` — Migración idempotente: añade `pedido.revisado` (si no existe) y crea `pedido_revision` con `FK` y `UNIQUE(pedido_id)`.
3. `database/mysql/03_reset_datos_prueba_ei.sql` — *(Opcional para laboratorio/Postman)* Reinicia datos controlados (1 pedido pendiente y 1 revisado).

### SQL Server (`InventarioDB`)
Ejecutar los scripts incluidos en `inventario-service/database/`:
1. `01_crear_inventario.sql`
2. `03_agregar_precio_catalogo.sql`
3. `02_reset_stock_demo.sql` (para reiniciar stock antes de las pruebas).

---

## 4. Variables de Entorno Configurables

No se publican secretos de producción. Todas las credenciales y URLs admiten sobrescritura por variables de entorno:

| Variable | Servicio(s) | Valor por defecto (laboratorio) |
| :--- | :--- | :--- |
| `EUREKA_URL` | `api-gateway`, `pedidos-service`, `pedidos-reportes-service` | `http://localhost:8761/eureka/` |
| `DB_URL` | `pedidos-service`, `pedidos-reportes-service` | `jdbc:mysql://localhost:3306/pedidosdb?serverTimezone=America/Lima` |
| `DB_USERNAME` / `DB_PASSWORD` | `pedidos-service`, `pedidos-reportes-service` | Usuarios de laboratorio configurados en `01_schema_y_usuarios_pedidosdb.sql` |
| `INVENTARIO_ORIGIN` | `api-gateway` | `http://localhost:8082` |
| `INVENTARIO_URL` | `pedidos-service` | `http://localhost:8082/inventario-service/api/inventario` |
| `PEDIDOS_API_URL` | `pedidos-reportes-service` | `http://pedidos-service` *(vía Eureka/LoadBalancer; acepta `http://localhost:8085` para diagnóstico directo)* |
| `GATEWAY_URL` | `pedidos-web-client` | `http://localhost:18080` |
| `PEDIDOS_OPERADOR_PASSWORD` | `pedidos-web-client` | `OperadorDemo2026!` |
| `PEDIDOS_CONSULTA_PASSWORD` | `pedidos-web-client` | `ConsultaDemo2026!` |

---

## 5. Orden de Arranque

1. **Bases de datos:** Iniciar MySQL (`3306`) y SQL Server (`1433`).
2. **Inventario (Jakarta EE / WildFly - `8082`):**
   ```bash
   cd inventario-service
   mvn clean wildfly:run
   ```
3. **Discovery Server (Eureka - `8761`):**
   ```bash
   cd discovery-server
   mvn spring-boot:run
   ```
4. **Pedidos Service (`8085`):**
   ```bash
   cd pedidos-service
   mvn spring-boot:run
   ```
5. **Pedidos Reportes Service (`8083`):**
   ```bash
   cd pedidos-reportes-service
   mvn spring-boot:run
   ```
6. **API Gateway (`18080`):**
   ```bash
   cd api-gateway
   mvn spring-boot:run
   ```
7. **Pedidos Web Client (`8081`):**
   ```bash
   cd pedidos-web-client
   mvn spring-boot:run
   ```

### Verificación de Salud (Actuator & Eureka)
- Dashboard Eureka: `http://localhost:8761` (verificar `API-GATEWAY`, `PEDIDOS-SERVICE` y `PEDIDOS-REPORTES-SERVICE` en estado `UP`).
- Health checks de las 5 apps Spring:
  - `GET http://localhost:8761/actuator/health`
  - `GET http://localhost:18080/actuator/health`
  - `GET http://localhost:8085/actuator/health`
  - `GET http://localhost:8083/pedidos-reportes-service/actuator/health`
  - `GET http://localhost:8081/sistema-pedidos/actuator/health` *(requiere login con `operador` o `consulta`)*

### Acceso Web y Credenciales de Laboratorio
- URL Pedidos: `http://localhost:8081/sistema-pedidos/pedidos`
- URL Reportes: `http://localhost:8081/sistema-pedidos/reportes/pedidos`
- URL Supervisión: `http://localhost:8081/sistema-pedidos/supervision/pedidos`
- Usuarios:
  - `operador` / `OperadorDemo2026!` (`ROLE_OPERADOR`: registra pedidos y revisa pedidos)
  - `consulta` / `ConsultaDemo2026!` (`ROLE_CONSULTA`: solo lectura en pedidos, reportes y supervisión)

---

## 6. Rutas Públicas del API Gateway (`http://localhost:18080`) y Contratos JSON

| Método | Ruta Gateway | Destino | Estado / Notas |
| :--- | :--- | :--- | :--- |
| `GET` / `POST` | `/api/v1/pedidos` | `lb://pedidos-service` | Listar / registrar pedido (`200` / `201`) |
| `POST` | `/api/v1/pedidos/{id}/revisiones` | `lb://pedidos-service` | Registrar revisión transaccional (`201`, `400`, `404`, `409`) |
| `GET` | `/api/v1/reportes/revisiones?estado=PENDIENTE` | `lb://pedidos-reportes-service` (rewrite a `/pedidos-reportes-service/api/v1/pedidos/revisiones`) | Listado desacoplado vía `RestClient` (`200`, `400`, `503`) |
| `GET` | `/api/v1/reportes/estadisticas/revisiones` | `lb://pedidos-reportes-service` (rewrite a `/pedidos-reportes-service/api/v1/pedidos/estadisticas/revisiones`) | Resumen calculado en Service (`200`, `503`) |
| `GET` | `/api/v1/inventario/productos` | `http://localhost:8082/inventario-service/api/inventario/productos` | Catálogo público (`200`) |
| `GET` | `/api/v1/inventario/productos/codigo/{codigo}/stock` | `http://localhost:8082/inventario-service/api/inventario/productos/codigo/{codigo}/stock` | Stock público (`200`) |
| **Privada** | `GET /api/v1/pedidos/revisiones` (puerto `8085`) | Solo consumo interno desde `pedidos-reportes-service` | **No publicada** por Gateway |
| **Bloqueada** | `POST /api/v1/inventario/.../reservas` | Solo consumo directo desde `pedidos-service` | **No publicada** por Gateway (`404/405`) |

### Ejemplos JSON

**POST `/api/v1/pedidos/{id}/revisiones`**
```json
// Request
{ "observacion": "Conforme" }

// Response 201 Created
{
  "pedidoId": 1,
  "revisado": true,
  "observacion": "Conforme",
  "fechaRevision": "2026-12-14T01:45:00"
}
```

**GET `/api/v1/reportes/revisiones?estado=PENDIENTE`**
```json
[
  {
    "pedidoId": 1,
    "cliente": "Ana Torres",
    "productoCodigo": "LAP-001",
    "productoNombre": "Laptop Empresarial",
    "total": 2500.00,
    "fecha": "2026-12-14T01:40:00",
    "revisado": false,
    "observacion": null,
    "fechaRevision": null
  }
]
```

**GET `/api/v1/reportes/estadisticas/revisiones`**
```json
{
  "totalPedidos": 2,
  "totalRevisados": 1,
  "totalPendientes": 1,
  "porcentajeRevisado": 50.0
}
```

---

## 7. Pruebas Automatizadas (JUnit + Postman)

### Pruebas Java (`mvn test`)
Ejecutar en cada proyecto Spring modificado (utilizan H2 en memoria en perfil `test`, sin depender de MySQL ni Eureka):
```bash
mvn -f pedidos-service/pom.xml test
mvn -f pedidos-reportes-service/pom.xml test
mvn -f pedidos-web-client/pom.xml test
mvn -f api-gateway/pom.xml test
mvn -f discovery-server/pom.xml test
mvn -f inventario-service/pom.xml test
```
Pruebas destacadas implementadas:
- `pedidos-service`:
  - `PedidoRevisionTransactionalTest`: commit real, **rollback real C6** (fallo SQL forzado en `INSERT` tras el `UPDATE`, verificando `revisado = false` y `0` filas en `pedido_revision`), duplicado y filtros.
  - `PedidoRevisionApiMockMvcTest`: contratos HTTP `201`, `409` duplicado, `400` observación vacía, `404` ID inexistente y `GET /revisiones` (`200`/`400`).
- `pedidos-reportes-service`:
  - `PedidoReporteRevisionControllerTest`: delegación vía `PedidosRevisionClient`, estado inválido `400`, cálculo de estadísticas (incluyendo caso vacío `0.0`) y `503` ante caída de `pedidos-service`.
- `pedidos-web-client`:
  - `SupervisionPedidosControllerTest`: autorización por roles (`OPERADOR`/`CONSULTA`), protección CSRF, patrón PRG y degradación controlada `503`.

### Pruebas REST en Postman (Collection Runner)
1. Importar `postman/EI_NRC4622_Sistema_Pedidos.postman_collection.json` y `postman/EI_NRC4622_Local.postman_environment.json`.
2. Seleccionar el entorno **EI NRC 4622 - Local (Grupo 07)** (`baseGateway=http://localhost:18080`).
3. Ejecutar `03_reset_datos_prueba_ei.sql` en MySQL y `02_reset_stock_demo.sql` en SQL Server si se desea estado inicial limpio.
4. Ejecutar **Run Collection** (12 solicitudes automatizadas que cubren C1, C2, C3, C4, C5 y C7).

---

## 8. Análisis de Consistencia y Limitaciones (MySQL ↔ SQL Server)

1. **Límite de `@Transactional` entre microservicios:**
   - Al registrar un pedido (`POST /api/v1/pedidos`), `pedidos-service` reserva stock en `inventario-service` (SQL Server, transacción JTA remota) y luego guarda el pedido en MySQL dentro de `@Transactional`.
   - Si la reserva HTTP en Jakarta EE se confirma y posteriormente falla el commit local en MySQL, **`@Transactional` local NO revierte la llamada HTTP ya confirmada en SQL Server**. En ese escenario el stock quedaría descontado sin pedido registrado (inconsistencia distribuida).
2. **Política de no reintento automático en operaciones no idempotentes (`POST`):**
   - `spring.cloud.loadbalancer.retry.enabled=false` está configurado explícitamente.
   - Ni `POST` de reserva de stock ni `POST` de revisión se reintentan automáticamente tras un timeout o error 5xx; el cliente informa que el resultado no está confirmado e indica consultar el estado antes de reintentar, evitando descuentos dobles de inventario.
3. **Mitigaciones fuera del alcance obligatorio (evolución futura):**
   - Para garantizar consistencia eventual fuerte entre MySQL y SQL Server se requeriría un patrón **Saga** (con endpoint de compensación/liberación de stock), **Outbox transaccional** con broker de mensajería (Kafka/RabbitMQ) y claves de idempotencia (`Idempotency-Key`).
4. **Deuda técnica documentada:**
   - Las consultas históricas previas de `pedidos-reportes-service` (`/{id}`, `?cliente=`, `/estadisticas/resumen`, `/estadisticas/productos`) mantienen lectura JDBC de solo lectura sobre MySQL conforme al alcance de la EI, mientras que todo el módulo nuevo de revisiones y sus estadísticas está completamente desacoplado vía HTTP/JSON (`RestClient`).
