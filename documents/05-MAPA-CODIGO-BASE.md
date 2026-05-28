# Mapa del código base

Referencia rápida del repositorio para navegación y onboarding.

## 1. Módulos Maven

| Módulo | Artefacto | Descripción |
|--------|-----------|-------------|
| Parent | `transaction-saga` | BOM, JaCoCo, profile `quality`, SpotBugs |
| `shared-kernel` | `shared-kernel` | Contratos saga + observabilidad |
| `orchestrator-service` | `orchestrator-service` | API REST + orquestación |
| `payment-service` | `payment-service` | Participante pago |
| `notification-service` | `notification-service` | Participante webhook |

## 2. `shared-kernel`

```
shared-kernel/src/main/java/com/transaction/
├── saga/
│   ├── SagaTopics.java
│   ├── KafkaDlt.java
│   ├── ProcessPaymentCommand.java
│   ├── PaymentProcessedEvent.java
│   ├── NotifyWebhookCommand.java
│   ├── NotificationDeliveredEvent.java
│   ├── CompensatePaymentCommand.java
│   ├── PaymentCompensatedEvent.java
│   └── CustomerPayload.java
└── observability/
    ├── SagaCorrelation.java          # MDC saga_id / transaction_id
    ├── SagaKafkaHeaders.java
    ├── SagaPayloadHeaders.java
    ├── SagaKafkaPublishHelper.java
    └── SagaKafkaListenerSupport.java
```

## 3. `orchestrator-service`

### 3.1 Domain

| Archivo | Rol |
|---------|-----|
| `domain/model/Transaction.java` | Agregado principal |
| `domain/model/Customer.java` | Cliente embebido en transacción |
| `domain/model/TransactionStatus.java` | Estados del ciclo de vida |
| `domain/model/CreateTransactionCommand.java` | Comando de creación |
| `domain/port/in/CreateTransactionUseCase.java` | Puerto entrada crear |
| `domain/port/in/GetTransactionUseCase.java` | Puerto entrada consultar |
| `domain/port/out/TransactionRepository.java` | Puerto salida persistencia |
| `domain/port/out/SagaCommandPublisherPort.java` | Puerto salida comandos Saga |
| `domain/port/out/SupportedPaymentMethodPort.java` | Métodos de pago permitidos |
| `domain/port/out/ProcessedSagaEventRepositoryPort.java` | Idempotencia eventos |
| `domain/exception/TransactionDomainException.java` | Excepción con `response_code` |

### 3.2 Application

| Archivo | Rol |
|---------|-----|
| `application/service/CreateTransactionService.java` | POST → persistir → outbox pago |
| `application/service/GetTransactionService.java` | GET por UUID |
| `application/service/HandlePaymentProcessedService.java` | Evento pago → APPROVED/REJECTED → webhook |
| `application/service/HandleNotificationDeliveredService.java` | Webhook fallido → compensación |
| `application/service/HandlePaymentCompensatedService.java` | Evento compensado → COMPENSATED |
| `application/ResponseCode.java` | Diccionario 000–999 |
| `application/metrics/TransactionMetrics.java` | Métricas Micrometer |

### 3.3 Infrastructure — REST

| Archivo | Rol |
|---------|-----|
| `infrastructure/adapter/in/rest/TransactionController.java` | Endpoints REST |
| `infrastructure/adapter/in/rest/TransactionExceptionHandler.java` | Errores HTTP |
| `infrastructure/adapter/in/rest/dto/CreateTransactionRequest.java` | DTO entrada |
| `infrastructure/adapter/in/rest/dto/ApiResponse.java` | Envelope respuesta |
| `infrastructure/adapter/in/rest/dto/TransactionResponseData.java` | DTO salida |
| `infrastructure/config/OpenApiConfig.java` | Swagger / ejemplos |
| `infrastructure/validation/SafeWebhookUrl*.java` | Validador SSRF |
| `infrastructure/validation/FutureInstant*.java` | Fecha futura |

### 3.4 Infrastructure — Kafka y persistencia

| Archivo | Rol |
|---------|-----|
| `infrastructure/adapter/out/kafka/OutboxSagaCommandPublisherAdapter.java` | Encolar outbox |
| `infrastructure/adapter/out/kafka/OutboxRelayScheduler.java` | Job publicación |
| `infrastructure/adapter/in/kafka/PaymentProcessedEventListener.java` | Consumir pago |
| `infrastructure/adapter/in/kafka/NotificationDeliveredEventListener.java` | Consumir notificación |
| `infrastructure/adapter/in/kafka/PaymentCompensatedEventListener.java` | Consumir compensación |
| `infrastructure/config/KafkaConfig.java` | Topics, DLT, factory |
| `infrastructure/adapter/out/persistence/TransactionRepositoryAdapter.java` | JPA transacciones |
| `infrastructure/observability/SagaCorrelationFilter.java` | MDC en REST GET |

### 3.5 Recursos

| Ruta | Rol |
|------|-----|
| `resources/db/migration/V1__init.sql` | customers + transactions |
| `resources/db/migration/V2__saga_outbox.sql` | outbox + processed events |
| `resources/application.yml` | Config local |
| `resources/application-docker.yml` | Config Docker |
| `resources/logback-spring.xml` | Patrón de logs |

### 3.6 Tests

| Archivo | Tipo |
|---------|------|
| `test/.../CreateTransactionServiceTest.java` | Unitario |
| `test/.../HandlePaymentProcessedServiceTest.java` | Unitario |
| `test/.../HandleNotificationDeliveredServiceTest.java` | Unitario |
| `test/.../TransactionSagaE2EIntegrationTest.java` | E2E Kafka+Postgres |
| `test/.../PaymentCommandE2ESimulator.java` | Simulador E2E |

## 4. `payment-service`

### 4.1 Domain / Application

| Archivo | Rol |
|---------|-----|
| `domain/port/out/PaymentProviderPort.java` | Contrato proveedor |
| `domain/port/out/PaymentEventPublisherPort.java` | Publicar evento pago |
| `domain/port/out/ProcessedPaymentCommandRepositoryPort.java` | Idempotencia |
| `application/service/ProcessPaymentService.java` | Ejecutar pago |
| `application/service/CompensatePaymentService.java` | Ejecutar compensación |

### 4.2 Infrastructure

| Archivo | Rol |
|---------|-----|
| `infrastructure/adapter/out/provider/CardPaymentProviderAdapter.java` | Simulador CARD |
| `infrastructure/adapter/out/provider/PsePaymentProviderAdapter.java` | Simulador PSE |
| `infrastructure/adapter/out/provider/NequiPaymentProviderAdapter.java` | Simulador NEQUI |
| `infrastructure/adapter/in/kafka/ProcessPaymentCommandListener.java` | Consumer comando |
| `infrastructure/adapter/in/kafka/CompensatePaymentCommandListener.java` | Consumer compensación |
| `infrastructure/adapter/out/kafka/OutboxPaymentEventPublisherAdapter.java` | Outbox eventos |
| `resources/db/migration/V2__compensation.sql` | Tabla idempotencia compensación |

## 5. `notification-service`

| Archivo | Rol |
|---------|-----|
| `application/service/DeliverWebhookService.java` | POST webhook + evento |
| `infrastructure/adapter/out/http/WebhookClientAdapter.java` | Cliente HTTP |
| `infrastructure/adapter/in/kafka/NotifyWebhookCommandListener.java` | Consumer comando |
| `infrastructure/adapter/out/kafka/OutboxNotificationEventPublisherAdapter.java` | Outbox eventos |

## 6. Infraestructura y CI

| Ruta | Rol |
|------|-----|
| `docker-compose.yml` | Postgres, Kafka, Jaeger, 3 servicios |
| `docker/postgres/init-databases.sql` | Creación de 3 BDs |
| `scripts/sql/transaction_orchestrator_schema.sql` | DDL referencia |
| `.github/workflows/ci.yml` | Pipeline CI |
| `orchestrator-service/Dockerfile` | Imagen JRE 21 |

## 7. Flujo código → runtime

```text
POST TransactionController
  → CreateTransactionService
      → TransactionRepositoryAdapter.save()
      → OutboxSagaCommandPublisherAdapter.enqueueProcessPayment()
  → OutboxRelayScheduler → Kafka saga.payment.commands
  → ProcessPaymentCommandListener (payment)
      → ProcessPaymentService
      → OutboxPaymentEventPublisherAdapter
  → PaymentProcessedEventListener (orchestrator)
      → HandlePaymentProcessedService
      → Outbox → saga.notification.commands
  → NotifyWebhookCommandListener (notification)
      → DeliverWebhookService → HTTP webhook
      → NotificationDeliveredEventListener (orchestrator)
      → HandleNotificationDeliveredService [compensación si aplica]
```

## 8. Comandos útiles

```bash
# Compilar todo
mvn clean verify

# Calidad (SpotBugs + cobertura)
mvn verify -Pquality

# Solo orquestador
mvn -pl orchestrator-service -am package

# Logs Docker
docker logs transaction-orchestrator -f
```
