# Catálogo de pruebas relacionadas

Inventario de tests del monorepo y su relación con el flujo E2E.

## 1. Resumen por módulo

| Módulo | Tests | E2E | Integración | Unitario |
|--------|:-----:|:---:|:-------------:|:--------:|
| orchestrator-service | 6 | 1 | 1 | 4 |
| payment-service | 2 | 0 | 0 | 2 |
| notification-service | 1 | 0 | 0 | 1 |
| shared-kernel | 0 | 0 | 0 | 0 |

## 2. orchestrator-service

| Clase | Tipo | Descripción |
|-------|------|-------------|
| `TransactionSagaE2EIntegrationTest` | **E2E** | Saga completa hasta `APPROVED` |
| `TransactionControllerIntegrationTest` | Integración | POST con Postgres; Kafka deshabilitado |
| `CreateTransactionServiceTest` | Unitario | Creación, duplicados, outbox mock |
| `HandlePaymentProcessedServiceTest` | Unitario | Transición APPROVED/REJECTED |
| `HandleNotificationDeliveredServiceTest` | Unitario | Compensación por webhook fallido |
| `SafeWebhookUrlValidatorTest` | Unitario | Validación anti-SSRF |

### TransactionControllerIntegrationTest (no E2E)

| Aspecto | Configuración |
|---------|---------------|
| Postgres | Testcontainers sí |
| Kafka | `localhost:9092` (no usado) |
| Listeners | `spring.kafka.listener.auto-startup=false` |
| Assert | Solo `SENT_TO_PROVIDER` en POST |

Útil para validar REST + JPA **sin** depender de Kafka.

## 3. payment-service

| Clase | Tipo | Cubre |
|-------|------|-------|
| `ProcessPaymentServiceTest` | Unitario | Selección adaptador, idempotencia, evento |
| `CompensatePaymentServiceTest` | Unitario | Compensación y publicación evento |

La lógica de pago en producción **no** participa del E2E automatizado; se valida unitariamente.

## 4. notification-service

| Clase | Tipo | Cubre |
|-------|------|-------|
| `DeliverWebhookServiceTest` | Unitario | Entrega webhook y evento |

## 5. Trazabilidad requisito → test

| Requisito IT-TEST-001 | Test que lo cubre |
|-----------------------|-------------------|
| POST transacción | E2E, Integration, `CreateTransactionServiceTest` |
| GET por id | E2E (polling), `GetTransactionService` vía integración indirecta |
| Persistencia antes proveedor | E2E, `CreateTransactionServiceTest` |
| Código 000 / 002 / 003 | Unitarios + Integration (parcial) |
| Saga asíncrona Kafka | **Solo E2E** |
| Múltiples métodos pago | `ProcessPaymentServiceTest` (no E2E) |
| Compensación | `HandleNotificationDeliveredServiceTest`, `CompensatePaymentServiceTest` (no E2E) |
| Webhook SSRF | `SafeWebhookUrlValidatorTest` |

## 6. Gaps de cobertura E2E

| Escenario | Cobertura actual | Test sugerido |
|-----------|------------------|---------------|
| Happy path APPROVED | E2E | `createTransaction_completesSagaToApproved` |
| Pago rechazado | No E2E | `createTransaction_completesToRejected` |
| Webhook fallido → COMPENSATED | No E2E | `createTransaction_compensatesOnWebhookFailure` |
| Duplicado 002 | No E2E | `createTransaction_duplicateClientId` |
| Método pago 003 | No E2E | Integration POST |
| DLT / reintentos Kafka | No | Test de integración con mensaje inválido |

## 7. Dependencias Maven (test)

```xml
<!-- orchestrator-service/pom.xml (extracto) -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-testcontainers</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>postgresql</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>kafka</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.awaitility</groupId>
    <artifactId>awaitility</artifactId>
    <scope>test</scope>
</dependency>
```
