# Validaciones, manejo de errores y consideraciones no funcionales

## 1. Validaciones

### 1.1 Capa REST (Bean Validation)

Punto de entrada: `@Valid @RequestBody CreateTransactionRequest` en `TransactionController`.

| Validación | Implementación | Archivo |
|------------|----------------|---------|
| Campos obligatorios | `@NotBlank`, `@NotNull` | `CreateTransactionRequest.java` |
| Email | `@Email` | `CustomerRequest` |
| URL webhook/redirección | `@URL` | request DTO |
| ISO moneda / país | `@Pattern` | request DTO |
| Fecha futura | `@FutureInstant` | `FutureInstantValidator.java` |
| Webhook seguro | `@SafeWebhookUrl` | `SafeWebhookUrlValidator.java` |

### 1.2 Validación anti-SSRF (`@SafeWebhookUrl`)

`SafeWebhookUrlValidator` rechaza:

- Esquemas distintos de `http` / `https`
- Hosts `localhost`, `*.localhost`, `*.local`
- IPs loopback, site-local, link-local, any-local (resolución DNS)

**Objetivo NFR:** reducir riesgo de Server-Side Request Forgery en entornos que acepten URLs arbitrarias.

### 1.3 Validación de negocio (dominio / aplicación)

| Regla | Dónde | Código |
|-------|-------|--------|
| `client_transaction_id` duplicado | `CreateTransactionService` + UK BD | `002` |
| Método de pago no soportado | `SupportedPaymentMethodPort` | `003` |
| Transacción no encontrada | `GetTransactionService` | `005` |
| Compensación solo si `APPROVED` + webhook fallido | `HandleNotificationDeliveredService` | — |

### 1.4 Validación de esquema (persistencia)

- **Flyway** versiona el DDL.
- **Hibernate `ddl-auto: validate`** — no genera esquema en runtime; detecta drift contra migraciones.
- UK en `client_transaction_id` como red de seguridad ante condiciones de carrera.

## 2. Manejo de errores

### 2.1 Jerarquía

```mermaid
flowchart TD
    A[Request HTTP] --> B{@Valid?}
    B -->|No| C[MethodArgumentNotValidException]
    C --> D[001 + 400]
    B -->|Sí| E[CreateTransactionUseCase]
    E --> F{TransactionDomainException?}
    F -->|002| G[409 Conflict]
    F -->|003| H[400 Bad Request]
    E --> I{DataIntegrityViolation?}
    I -->|UK violada| J[002 + 409]
    E --> K{Otra excepción}
    K --> L[999 + 500]
```

### 2.2 `TransactionExceptionHandler`

| Excepción | `response_code` | HTTP |
|-----------|-----------------|------|
| `TransactionDomainException` | según `ex.responseCode()` | mapeo en `mapStatus()` |
| `MethodArgumentNotValidException` | `001` | 400 (detalle por campo) |
| `DataIntegrityViolationException` | `002` | 409 |
| `Exception` (genérica) | `999` | 500 |

**Nota:** `DataIntegrityViolationException` se mapea a `002` incluso si la causa es otra restricción FK; en producción conviene inspeccionar `ex.getCause()` para mensajes más precisos.

### 2.3 Errores en Kafka

| Mecanismo | Comportamiento |
|-----------|----------------|
| `DefaultErrorHandler` | 3 reintentos, backoff 1s |
| `DeadLetterPublishingRecoverer` | Mensaje a `{topic}.DLT` |
| Idempotencia | Tablas `processed_saga_events`, `processed_payment_commands`, etc. |

Los errores de deserialización o lógica en consumidores **no tumbar** el broker: quedan en DLT para análisis.

### 2.4 Estados de error de transacción

| Estado | Significado |
|--------|-------------|
| `REJECTED` | Pago rechazado por proveedor |
| `FAILED` | Fallo no recuperado en orquestación |
| `COMPENSATED` | Compensación completada tras fallo de webhook |

## 3. Consideraciones no funcionales (NFR)

### 3.1 Disponibilidad y resiliencia

| NFR | Implementación |
|-----|----------------|
| Health checks | Spring Actuator `/actuator/health` |
| Reintentos Kafka | `DefaultErrorHandler` + backoff |
| Tolerancia a fallo del broker | Transactional Outbox |
| Despliegue local reproducible | Docker Compose con healthchecks Postgres/Kafka |

### 3.2 Rendimiento y escalabilidad

| NFR | Estado actual | Producción sugerida |
|-----|---------------|---------------------|
| Respuesta POST rápida | No espera pago (async) | Mantener |
| Escalado horizontal | 3 servicios independientes | Réplicas + particiones Kafka |
| Pool de conexiones | HikariCP (default Boot) | Tuning por carga |

### 3.3 Observabilidad

| NFR | Implementación |
|-----|----------------|
| Logs estructurados | `logback-spring.xml` — `saga_id`, `transaction_id`, `trace_id`, `span_id` |
| Correlación MDC | `SagaCorrelation`, `SagaCorrelationFilter` (REST GET) |
| Métricas negocio | `TransactionMetrics` → Prometheus |
| Trazas distribuidas | Micrometer Tracing + OTLP → Jaeger (Compose) |
| Kafka observation | `spring.kafka.listener/template.observation-enabled: true` |

**Métricas expuestas (ejemplos):**

- `transactions.created`
- `transactions.approved` / `transactions.rejected`
- `saga.compensation.started` / `completed` / `failed`
- `saga.duration`

Endpoint: `GET /actuator/prometheus` (orchestrator).

### 3.4 Seguridad

| NFR | Estado |
|-----|--------|
| Autenticación / autorización API | No implementada (alcance prueba) |
| Validación SSRF webhook | Implementada |
| Secrets en configuración | Variables de entorno en Docker |
| TLS Kafka/HTTP | No (entorno dev) |

### 3.5 Mantenibilidad

| NFR | Implementación |
|-----|----------------|
| Migraciones versionadas | Flyway por servicio |
| Contratos compartidos | `shared-kernel` |
| Documentación API | OpenAPI + este directorio |
| CI automatizado | GitHub Actions |

### 3.6 Consistencia de datos

| NFR | Patrón |
|-----|--------|
| Consistencia orquestador ↔ Kafka | Transactional Outbox |
| Consistencia entre servicios | Saga + consistencia eventual |
| Duplicados | Idempotencia + UK |
| Orden de mensajes | No garantizado globalmente; diseño idempotente |

### 3.7 Auditabilidad

- Timestamps `created_at`, `updated_at`, `processing_date` en transacciones.
- Outbox conserva payload publicado.
- Logs con `saga_id` / `transaction_id` para trazabilidad de una operación.

## 4. Matriz NFR vs evidencia en código

| ID | Requisito | Evidencia |
|----|-----------|-----------|
| NFR-01 | Validar entrada API | `CreateTransactionRequest`, `@Valid` |
| NFR-02 | Códigos de error de negocio | `ResponseCode`, `TransactionExceptionHandler` |
| NFR-03 | Persistencia antes del proveedor | `CreateTransactionService` orden RECEIVED → outbox |
| NFR-04 | Mensajería fiable | `outbox_messages`, `OutboxRelayScheduler` |
| NFR-05 | Recuperación de fallos Kafka | DLT + reintentos |
| NFR-06 | Métricas operativas | Actuator + Micrometer |
| NFR-07 | Correlación distribuida | `SagaCorrelation`, headers Kafka |
| NFR-08 | Pruebas automatizadas | `mvn verify`, E2E Testcontainers |

## 5. Riesgos residuales

1. **Carrera en duplicados:** dos POST simultáneos con el mismo `client_transaction_id`.
2. **Estado `SENT_TO_PROVIDER` persistente** si Kafka o participantes caen.
3. **Polling obligatorio** por parte del cliente para estado final.
4. **Mapeo genérico 002** en cualquier `DataIntegrityViolationException`.
5. **Trazas en Jaeger** pueden requerir afinación del exporter OTLP en Spring Boot 4.
