# Orquestador de transacciones — Saga + Kafka

Implementación **IT-TEST-001** (Desarrollador Senior Java) con **Saga orquestada**, **arquitectura hexagonal** y **Apache Kafka**.

**Documentación técnica:** [documents/00-INDICE-DOCUMENTACION.md](documents/00-INDICE-DOCUMENTACION.md)  
**Diagramas de arquitectura:** [documents/Arquitectura/00-INDICE.md](documents/Arquitectura/00-INDICE.md)  
**Evaluación Senior Backend:** [documents/EVALUACION-SENIOR-BACKEND.md](documents/EVALUACION-SENIOR-BACKEND.md)

## Microservicios

| Servicio | Puerto | Rol |
|----------|--------|-----|
| `orchestrator-service` | 8090 | API REST, coordinación Saga, persistencia |
| `payment-service` | 8082 | Adaptadores CARD / PSE / NEQUI |
| `notification-service` | 8083 | Webhooks |
| `shared-kernel` | — | Contratos Kafka |

## Flujo Saga

```mermaid
sequenceDiagram
    participant API as orchestrator-service
    participant K as Kafka
    participant PAY as payment-service
    participant NOT as notification-service

    API->>API: RECEIVED (persistir)
    API->>K: ProcessPaymentCommand
    API->>API: SENT_TO_PROVIDER
    K->>PAY: procesar pago
    PAY->>K: PaymentProcessedEvent
    K->>API: actualizar APPROVED/REJECTED
    API->>K: NotifyWebhookCommand
    K->>NOT: POST webhook
    alt webhook fallido tras APPROVED
        API->>API: COMPENSATING
        API->>K: CompensatePaymentCommand
        K->>PAY: reverso simulado
        PAY->>K: PaymentCompensatedEvent
        API->>API: COMPENSATED
    end
```

## API (`/api/v1/transactions`)

| Método | Descripción |
|--------|-------------|
| `POST` | Crear transacción (inicia Saga) |
| `GET /{transaction_id}` | Consultar por UUID interno |

**Códigos `response_code`:** `000` éxito · `001` validación · `002` duplicado · `003` método no soportado · `005` no encontrado · `999` interno

Swagger: http://localhost:8090/swagger-ui/index.html

## Topics Kafka

| Topic | Dirección |
|-------|-----------|
| `saga.payment.commands` | orchestrator → payment |
| `saga.payment.events` | payment → orchestrator |
| `saga.notification.commands` | orchestrator → notification |
| `saga.notification.events` | notification → orchestrator |
| `saga.payment.compensate.commands` | orchestrator → payment (compensación) |
| `saga.payment.compensated.events` | payment → orchestrator |

## Compensación Saga

Si el webhook falla tras un pago `APPROVED`, el orquestador inicia compensación: `COMPENSATING` → reverso simulado del pago → `COMPENSATED`.

## Observabilidad

| Recurso | URL |
|---------|-----|
| Prometheus | http://localhost:8090/actuator/prometheus |
| Jaeger UI | http://localhost:16686 |

Logs estructurados con `saga_id`, `transaction_id`, `trace_id` y `span_id` en cada línea (Logback + MDC).

## Patrones de diseño

- Hexagonal (Ports & Adapters)
- Saga orquestación centralizada + **compensación**
- Transactional Outbox
- Adapter (proveedores de pago, HTTP webhook)
- Idempotencia en consumidores Kafka
- **OpenTelemetry** (OTLP) + correlación en logs

## Decisiones arquitectónicas

1. **Saga asíncrona:** el POST responde con la transacción en `SENT_TO_PROVIDER`; el estado final se obtiene por GET (adecuado para desacoplamiento Kafka).
2. **Persistencia antes del proveedor:** cumple el requisito de almacenar en BD antes de enviar al adaptador de pago.
3. **Microservicios por capacidad:** pago y notificación separados del orquestador.
4. **Outbox:** garantiza que comandos/eventos no se pierdan si Kafka no está disponible en el momento del commit.

## Suposiciones

- Proveedores de pago **simulados** (sin APIs externas reales).
- `redirect_url` se persiste pero no se invoca en el flujo demo.
- `expiration_time` se almacena sin job de expiración.
- No hay autenticación en la API (entorno de prueba técnica).

## Riesgos

- Duplicados concurrentes con el mismo `client_transaction_id`.
- Transacciones en `SENT_TO_PROVIDER` si falla Kafka o payment-service.
- Webhooks a URLs arbitrarias (riesgo SSRF en producción).
- Consistencia eventual: el cliente debe consultar GET para el estado final.

## Calidad de código

| Práctica | Herramienta |
|----------|-------------|
| Build y tests | `mvn clean verify` |
| Calidad estática | `mvn verify -Pquality` (SpotBugs + JaCoCo ≥40%) |
| CI | GitHub Actions (JDK 21) |
| Tests unitarios | JUnit 5 |
| Tests integración | Testcontainers (PostgreSQL) |
| Test E2E Saga | `TransactionSagaE2EIntegrationTest` (Kafka + Postgres) — [docs](documents/e2e/00-INDICE.md) |
| Migraciones | Flyway |
| Contrato API | springdoc con ejemplos por `response_code` |
| Métricas | Prometheus `/actuator/prometheus` |
| Resiliencia Kafka | DLT `{topic}.DLT` tras 3 reintentos |

## Integración continua

```bash
mvn -B clean verify -Pquality
```

Pipeline: `.github/workflows/ci.yml`

## Ejecución

```bash
mvn clean verify
mvn clean package -DskipTests
docker compose up -d --build
```

```bash
curl -s -X POST http://localhost:8090/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d '{"client_transaction_id":"demo-001","amount_cents":50000,"currency":"COP","country":"CO","payment_method_id":"CARD","webhook_url":"https://webhook.site/xxx","redirect_url":"https://example.com/return","customer":{"document_type":"CC","document_number":"1098765432","country_calling_code":"+57","phone_number":"3015558899","email":"test@example.com","first_name":"Juan","first_surname":"Perez"}}'
```

## Scripts SQL

- Modelo completo orchestrator: `scripts/sql/transaction_orchestrator_schema.sql`
- Flyway por servicio en `*/src/main/resources/db/migration/`
