# Evaluación Senior Software Engineer (Backend) — IT-TEST-001

Matriz de cumplimiento del repositorio frente a la prueba técnica y criterios típicos de nivel **Senior**.

> Documentación ampliada: [00-INDICE-DOCUMENTACION.md](00-INDICE-DOCUMENTACION.md) (criterio técnico, SOLID, API/Swagger, validaciones, mapa de código).

## Resumen ejecutivo

| Área | Nivel | Comentario |
|------|-------|------------|
| Prueba técnica IT-TEST-001 | **Alto** | API, validaciones, persistencia previa al proveedor, adaptadores, códigos de respuesta |
| Arquitectura / diseño | **Alto** | Hexagonal por servicio, Saga orquestada, desacoplamiento Kafka |
| Calidad de código | **Medio-Alto** | Código claro, puertos/adaptadores; faltan más tests E2E |
| Plataforma / operación | **Alto** | Docker, CI, métricas, compensación Saga, logs correlacionados y OTel |
| Documentación entregables | **Medio-Alto** | README ampliado; este documento cubre evaluación formal |

**Veredicto:** El proyecto **cumple criterios Senior Backend** para la prueba técnica y buenas prácticas de plataforma (Saga, Kafka, outbox, DLT, métricas, E2E, CI con calidad).

---

## 1. Requisitos de la prueba técnica (PDF IT-TEST-001)

| Requisito | Estado | Evidencia |
|-----------|--------|-----------|
| API REST con snake_case | ✅ | `CreateTransactionRequest`, Jackson `SNAKE_CASE` |
| Validación obligatoriedad y formatos | ✅ | Bean Validation (`@Email`, `@Pattern`, `@URL`, etc.) |
| Persistencia antes del proveedor | ✅ | `RECEIVED` → outbox → `SENT_TO_PROVIDER` |
| Múltiples adaptadores de pago | ✅ | `payment-service`: CARD, PSE, NEQUI |
| Consulta por identificador | ✅ | `GET /api/v1/transactions/{transaction_id}` |
| `response_code` + diccionario | ✅ | `ResponseCode` 000–005, 999 |
| Mensaje 000 = "Successful operation" | ✅ | `ResponseCode.messageFor(SUCCESS)` |
| Campo `data` variable | ✅ | `ApiResponse<T>` |
| Modelo relacional normalizado | ✅ | `customers` + `transactions`, UK `client_transaction_id` |
| Scripts SQL | ✅ | `scripts/sql/`, Flyway `V1__init.sql` |
| Arquitectura hexagonal | ✅ | `domain` / `application` / `infrastructure` |
| README decisiones / riesgos | ✅ | Sección en `README.md` |
| Diagrama de componente | ✅ | Mermaid en `README.md` |
| CI | ✅ | GitHub Actions `mvn verify` |

### Desviaciones documentadas (aceptables con Saga)

| Tema | Decisión |
|------|----------|
| Respuesta síncrona vs asíncrona | El PDF no exige Kafka; con Saga el POST devuelve `SENT_TO_PROVIDER` y el estado final se consulta por GET |
| Validación método de pago (003) | Fail-fast en orchestrator antes de iniciar la Saga |
| `redirect_url` / `expiration_time` | Persistidos; redirección y expiración fuera de alcance del flujo simulado |

---

## 2. Criterios Senior Backend (industria)

### 2.1 Diseño y arquitectura ✅

- **Hexagonal** en orchestrator, payment y notification.
- **Saga orquestación** centralizada con participantes desacoplados.
- **Shared kernel** solo para contratos de mensajería (evita acoplar dominios).
- **Outbox pattern** para consistencia BD ↔ Kafka.
- **Idempotencia** en consumidores de eventos/comandos.

### 2.2 Dominio y modelado ✅

- Entidades de dominio (`Transaction`, `Customer`) sin anotaciones JPA.
- Puertos de entrada/salida (`CreateTransactionUseCase`, `SagaCommandPublisherPort`).
- Estados de transacción explícitos (`TransactionStatus` enum).

### 2.3 API y contratos ✅

- Versionamiento `/api/v1/`.
- OpenAPI / Swagger (`springdoc`).
- Manejo centralizado de errores (`TransactionExceptionHandler`).
- Códigos HTTP alineados al diccionario de negocio.

### 2.4 Datos ✅

- Flyway para migraciones versionadas.
- Índices en `status` y UK en `client_transaction_id`.
- Manejo de duplicados: check previo + `DataIntegrityViolationException` → 002.

### 2.5 Mensajería y resiliencia ✅ 

| Práctica | Estado |
|----------|--------|
| Kafka desacoplado | ✅ |
| Outbox | ✅ |
| Reintentos listener (`DefaultErrorHandler`) | ✅ |
| Dead Letter Topic (DLT) | ✅ `{topic}.DLT` en los 3 servicios |
| Compensación Saga explícita | ✅ Webhook fallido tras `APPROVED` → `COMPENSATING` → `COMPENSATED` |

### 2.6 Calidad y pruebas 

| Tipo | Estado |
|------|--------|
| Unitarios orchestrator | ✅ `CreateTransactionServiceTest`, `HandlePaymentProcessedServiceTest` |
| Unitarios payment | ✅ `ProcessPaymentServiceTest` |
| Integración REST + Postgres | ✅ (Testcontainers, sin Kafka en test) |
| E2E Saga + Kafka | ✅ `TransactionSagaE2EIntegrationTest` |
| Cobertura / Sonar en CI | ✅ JaCoCo aggregate + SpotBugs (`-Pquality`, JDK 21 en CI) |

### 2.7 Observabilidad ✅

| Capacidad | Estado |
|-----------|--------|
| Actuator health | ✅ |
| Prometheus / métricas de negocio | ✅ `transactions.*`, `saga.duration` |
| Trazas distribuidas (OpenTelemetry) | ✅ OTLP → Jaeger (`docker-compose`) |
| Logs estructurados correlación `saga_id` | ✅ MDC (`saga_id`, `transaction_id`) + Logback |

### 2.8 Seguridad ⚠️

| Tema | Estado |
|------|--------|
| Autenticación / autorización API | ❌ (típico en prueba técnica) |
| Validación de URLs webhook (SSRF) | ✅ `@SafeWebhookUrl` |
| Secrets en variables de entorno | ✅ Docker Compose |

### 2.9 DevOps ✅ / ⚠️

| Tema | Estado |
|------|--------|
| `docker-compose` multi-servicio | ✅ |
| CI build + test | ✅ |
| CD / despliegue K8s | ❌ Fuera de alcance |

---

## 3. Patrones de diseño aplicados

| Patrón | Uso |
|--------|-----|
| Hexagonal (Ports & Adapters) | Cada microservicio |
| Saga (orquestación) | Flujo transacción → pago → webhook |
| Outbox | Publicación fiable a Kafka |
| Adapter | Proveedores CARD/PSE/NEQUI, webhook HTTP |
| Repository | Persistencia JPA detrás de puertos |
| DTO / Anti-corruption | REST DTOs vs dominio |

---

## 4. Riesgos identificados

1. **Condición de carrera en duplicados:** dos POST simultáneos con el mismo `client_transaction_id`.
2. **Transacciones atascadas:** si Kafka o payment-service caen tras `SENT_TO_PROVIDER`.
3. **Webhook SSRF:** URLs arbitrarias en `webhook_url`.
4. **Consistencia eventual:** el cliente debe hacer polling en GET hasta estado final.
5. **Duplicación de reglas de métodos de pago** entre orchestrator y payment-service (mitigado con validación fail-fast).

---

## 5. Mejoras implementadas (cierre de brechas)

1. **E2E Saga:** `TransactionSagaE2EIntegrationTest` con Testcontainers Kafka + Postgres.
2. **DLT:** `DeadLetterPublishingRecoverer` → topics `*.DLT`.
3. **Métricas:** `transactions.created`, `transactions.approved`, `transactions.rejected`, `saga.duration` + endpoint `/actuator/prometheus`.
4. **OpenAPI:** ejemplos `response_000` … `response_999` y anotaciones en el controller.
5. **CI:** `mvn verify -Pquality` con JaCoCo (umbral 40% agregado) y SpotBugs.
6. **Validaciones:** `@FutureInstant` en `expiration_time`, `@SafeWebhookUrl` anti-SSRF.
7. **Compensación Saga:** topics `saga.payment.compensate.commands` / `compensated.events`, `HandleNotificationDeliveredService`, `CompensatePaymentService`.
8. **Observabilidad:** `SagaCorrelation` (MDC), `logback-spring.xml` con `trace_id`/`span_id`, Micrometer Tracing + export OTLP, Jaeger en Compose.

## 6. Pendientes opcionales (producción)

- Alertas sobre topics DLT (Datadog/Prometheus alert rules).
- Autenticación OAuth2 en la API.

---
V1
