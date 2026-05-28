# API REST, Swagger y contratos de integración

## 1. Visión general

| Atributo | Valor |
|----------|-------|
| Base URL | `http://localhost:8090` (Docker) |
| Versión | `/api/v1` |
| Formato | JSON `snake_case` |
| Documentación interactiva | Swagger UI |
| Especificación OpenAPI | springdoc 3.x |

### URLs

| Recurso | URL |
|---------|-----|
| Swagger UI | http://localhost:8090/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8090/v3/api-docs |

## 2. Endpoints

### 2.1 Crear transacción (inicia Saga)

```http
POST /api/v1/transactions
Content-Type: application/json
```

**Cuerpo de ejemplo:**

```json
{
  "client_transaction_id": "demo-001",
  "amount_cents": 50000,
  "currency": "COP",
  "country": "CO",
  "payment_method_id": "CARD",
  "webhook_url": "https://httpbin.org/post",
  "redirect_url": "https://example.com/return",
  "description": "Pago de prueba",
  "expiration_time": "2026-12-31T23:59:59Z",
  "customer": {
    "document_type": "CC",
    "document_number": "1098765432",
    "country_calling_code": "+57",
    "phone_number": "3015558899",
    "email": "cliente@example.com",
    "first_name": "Juan",
    "second_name": null,
    "first_surname": "Perez",
    "second_surname": null
  }
}
```

**Respuesta exitosa (`response_code` = `000`):**

```json
{
  "response_code": "000",
  "message": "Successful operation",
  "data": {
    "transaction_id": "uuid-interno",
    "client_transaction_id": "demo-001",
    "amount_cents": 50000,
    "currency": "COP",
    "country": "CO",
    "payment_method_id": "CARD",
    "status": "SENT_TO_PROVIDER",
    "provider_reference": null,
    "processing_date": "2026-05-27T12:00:00Z",
    "description": "Pago de prueba"
  }
}
```

> El estado final (`APPROVED`, `REJECTED`, `COMPENSATED`) se obtiene por **GET** tras unos segundos (consistencia eventual).

### 2.2 Consultar transacción

```http
GET /api/v1/transactions/{transaction_id}
```

`transaction_id` = UUID generado por el orquestador (no confundir con `client_transaction_id`).

## 3. Envelope de respuesta (`ApiResponse`)

Todas las respuestas siguen el contrato IT-TEST-001:

| Campo | Tipo | Descripción |
|-------|------|-------------|
| `response_code` | string | Código de negocio (3 dígitos) |
| `message` | string | Mensaje asociado al código |
| `data` | object \| null | Payload variable según operación |

Implementación: `orchestrator-service/.../dto/ApiResponse.java`

## 4. Diccionario `response_code`

| Código | HTTP típico | Mensaje | Cuándo |
|--------|-------------|---------|--------|
| `000` | 200 | Successful operation | Operación correcta |
| `001` | 400 | Validation error | Bean Validation (`@Valid`) |
| `002` | 409 | Duplicate client transaction id | `client_transaction_id` duplicado |
| `003` | 400 | Payment method not supported | Método no registrado (fail-fast) |
| `004` | — | Payment provider processing error | Reservado / proveedor |
| `005` | 404 | Transaction not found | GET con UUID inexistente |
| `999` | 500 | Internal server error | Excepción no controlada |

Fuente: `application/ResponseCode.java`  
Mensajes: `ResponseCode.messageFor(code)`

## 5. Configuración OpenAPI / Swagger

### 5.1 Clase de configuración

`infrastructure/config/OpenApiConfig.java`:

- Título: **Transaction Orchestrator API**
- Descripción con referencia IT-TEST-001 y tabla de `response_code`
- **Ejemplos reutilizables** en components: `response_000` … `response_999`

### 5.2 Anotaciones en el controller

`TransactionController` usa:

- `@Tag`, `@Operation`, `@ApiResponses`
- `@ExampleObject(ref = "#/components/examples/response_000")` por código HTTP

Esto permite en Swagger UI ver respuestas de error **documentadas** sin ejecutar la API.

### 5.3 Serialización JSON

```yaml
# application.yml (orchestrator)
spring:
  jackson:
    property-naming-strategy: SNAKE_CASE
  jackson2:
    property-naming-strategy: SNAKE_CASE
  http:
    converters:
      preferred-json-mapper: jackson2
```

DTOs REST además usan `@JsonNaming(SnakeCaseStrategy.class)` en `CreateTransactionRequest`.

## 6. Validaciones en el contrato REST

| Campo | Reglas |
|-------|--------|
| `client_transaction_id` | `@NotBlank`, max 128 |
| `amount_cents` | `@Positive` |
| `currency` | `@Pattern [A-Z]{3}` |
| `country` | `@Pattern [A-Z]{2}` |
| `payment_method_id` | `@NotBlank` |
| `webhook_url` | `@URL`, `@SafeWebhookUrl` (anti-SSRF) |
| `redirect_url` | `@URL` |
| `expiration_time` | `@FutureInstant` (opcional) |
| `customer.*` | documento numérico, email, teléfono, nombres |

## 7. Contratos Kafka (mensajería)

Definidos en `shared-kernel` — serialización **snake_case** vía Jackson 2.

### 7.1 Topics

| Topic | Productor | Consumidor | Payload |
|-------|-----------|------------|---------|
| `saga.payment.commands` | orchestrator | payment | `ProcessPaymentCommand` |
| `saga.payment.events` | payment | orchestrator | `PaymentProcessedEvent` |
| `saga.notification.commands` | orchestrator | notification | `NotifyWebhookCommand` |
| `saga.notification.events` | notification | orchestrator | `NotificationDeliveredEvent` |
| `saga.payment.compensate.commands` | orchestrator | payment | `CompensatePaymentCommand` |
| `saga.payment.compensated.events` | payment | orchestrator | `PaymentCompensatedEvent` |

### 7.2 Dead Letter Topics

Patrón: `{topic}.DLT` — constante `KafkaDlt.dltTopic(topic)`.

### 7.3 Headers de correlación

| Header | Uso |
|--------|-----|
| `saga-id` | Correlación Saga (`SagaKafkaHeaders.SAGA_ID`) |
| `transaction-id` | ID de transacción |

Publicación: `SagaKafkaPublishHelper`  
Consumo: `SagaKafkaListenerSupport` + `SagaCorrelation` (MDC en logs)

### 7.4 Ejemplo `ProcessPaymentCommand` (snake_case)

```json
{
  "saga_id": "uuid",
  "transaction_id": "uuid",
  "client_transaction_id": "demo-001",
  "amount_cents": 50000,
  "currency_code": "COP",
  "country_code": "CO",
  "payment_method_id": "CARD",
  "customer": {
    "document_type": "CC",
    "document_number": "1098765432",
    "country_calling_code": "+57",
    "phone_number": "3015558899",
    "email": "cliente@example.com",
    "first_name": "Juan",
    "first_surname": "Perez"
  }
}
```

## 8. Métodos de pago soportados

| `payment_method_id` | Adaptador |
|---------------------|-----------|
| `CARD` | `CardPaymentProviderAdapter` |
| `PSE` | `PsePaymentProviderAdapter` |
| `NEQUI` | `NequiPaymentProviderAdapter` |

Validación temprana en orquestador (`SupportedPaymentMethodPort`) → código `003` antes de encolar Kafka.

## 9. curl de referencia

```bash
# Crear
curl -s -X POST http://localhost:8090/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d @payload.json

# Consultar (reemplazar UUID)
curl -s http://localhost:8090/api/v1/transactions/{transaction_id}
```
