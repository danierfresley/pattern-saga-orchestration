# Diagramas de clases por microservicio

Vista estática de tipos principales (dominio, aplicación, infraestructura). Relaciones: implementación `..|>`, dependencia `-->` , composición `*--`.

---

## 1. shared-kernel (contratos)

```mermaid
classDiagram
    class SagaTopics {
        +String PAYMENT_COMMANDS
        +String PAYMENT_EVENTS
        +String NOTIFICATION_COMMANDS
        +String NOTIFICATION_EVENTS
        +String COMPENSATE_PAYMENT_COMMANDS
        +String PAYMENT_COMPENSATED_EVENTS
    }

    class ProcessPaymentCommand {
        +UUID sagaId
        +UUID transactionId
        +String clientTransactionId
        +long amountCents
        +CustomerPayload customer
    }

    class PaymentProcessedEvent {
        +UUID sagaId
        +UUID transactionId
        +boolean approved
        +String providerReference
    }

    class NotifyWebhookCommand {
        +UUID sagaId
        +UUID transactionId
        +String webhookUrl
    }

    class NotificationDeliveredEvent {
        +UUID sagaId
        +UUID transactionId
        +boolean delivered
        +String detail
    }

    class CompensatePaymentCommand {
        +UUID sagaId
        +UUID transactionId
        +String providerReference
    }

    class PaymentCompensatedEvent {
        +UUID sagaId
        +UUID transactionId
        +boolean compensated
    }

    class SagaCorrelation {
        +set(sagaId, transactionId)$
        +runWith(sagaId, transactionId, Runnable)$
        +clear()$
    }

    ProcessPaymentCommand --> CustomerPayload
```

---

## 2. orchestrator-service

```mermaid
classDiagram
    direction TB

  class CreateTransactionUseCase {
    <<interface>>
    +execute(CreateTransactionCommand) Transaction
  }

  class TransactionRepository {
    <<interface>>
    +save(Transaction) Transaction
    +findById(UUID) Optional
    +existsByClientTransactionId(String) boolean
  }

  class SagaCommandPublisherPort {
    <<interface>>
    +enqueueProcessPayment(ProcessPaymentCommand)
    +enqueueNotifyWebhook(NotifyWebhookCommand)
    +enqueueCompensatePayment(CompensatePaymentCommand)
  }

  class CreateTransactionService {
    -TransactionRepository repo
    -SagaCommandPublisherPort publisher
    +execute(CreateTransactionCommand) Transaction
  }

  class HandlePaymentProcessedService {
    +handle(PaymentProcessedEvent)
  }

  class HandleNotificationDeliveredService {
    +handle(NotificationDeliveredEvent)
  }

  class HandlePaymentCompensatedService {
    +handle(PaymentCompensatedEvent)
  }

  class Transaction {
    <<record>>
    +UUID id
    +TransactionStatus status
    +Customer customer
    +withStatus(status, ref, instant) Transaction
  }

  class Customer {
    <<record>>
    +UUID id
    +String documentNumber
  }

  class TransactionStatus {
    <<enumeration>>
    RECEIVED
    SENT_TO_PROVIDER
    APPROVED
    REJECTED
    COMPENSATING
    COMPENSATED
    FAILED
  }

  class TransactionController {
    -CreateTransactionUseCase create
    -GetTransactionUseCase get
    +create(CreateTransactionRequest) ResponseEntity
    +get(UUID) ResponseEntity
  }

  class TransactionRepositoryAdapter {
    +save(Transaction) Transaction
  }

  class OutboxSagaCommandPublisherAdapter {
    +enqueueProcessPayment(ProcessPaymentCommand)
  }

  class TransactionEntity {
    +UUID id
    +CustomerEntity customer
  }

  CreateTransactionService ..|> CreateTransactionUseCase
  CreateTransactionService --> TransactionRepository
  CreateTransactionService --> SagaCommandPublisherPort
  TransactionRepositoryAdapter ..|> TransactionRepository
  OutboxSagaCommandPublisherAdapter ..|> SagaCommandPublisherPort
  TransactionController --> CreateTransactionUseCase
  TransactionRepositoryAdapter --> TransactionEntity
  Transaction --> Customer
  Transaction --> TransactionStatus
```

### Capas hexagonales (orquestador)

```mermaid
flowchart TB
    subgraph infrastructure
        TC[TransactionController]
        KL[Kafka Listeners]
        JPA[TransactionRepositoryAdapter]
        OB[Outbox Adapter]
    end
    subgraph application
        CTS[CreateTransactionService]
        HPP[HandlePaymentProcessedService]
    end
    subgraph domain
        T[Transaction]
        P[Ports]
    end
    TC --> CTS
    KL --> HPP
    CTS --> P
    JPA ..|> P
```

---

## 3. payment-service

```mermaid
classDiagram
    class PaymentProviderPort {
        <<interface>>
        +supports(String paymentMethodId) boolean
        +process(PaymentRequest) ProviderResult
    }

    class ProcessPaymentService {
        -List~PaymentProviderPort~ providers
        -ProcessedPaymentCommandRepositoryPort processed
        -PaymentEventPublisherPort publisher
        +execute(ProcessPaymentCommand)
    }

    class CompensatePaymentService {
        +execute(CompensatePaymentCommand)
    }

    class CardPaymentProviderAdapter {
        +supports("CARD") boolean
        +process(PaymentRequest) ProviderResult
    }

    class PsePaymentProviderAdapter {
        +supports("PSE") boolean
    }

    class NequiPaymentProviderAdapter {
        +supports("NEQUI") boolean
    }

    class PaymentRequest {
        <<record>>
        +UUID transactionId
        +long amountCents
    }

    class ProcessPaymentCommandListener {
        -ObjectMapper mapper
        -ProcessPaymentService service
        +onMessage(String payload)
    }

    class OutboxPaymentEventPublisherAdapter {
        +publish(PaymentProcessedEvent)
    }

    CardPaymentProviderAdapter ..|> PaymentProviderPort
    PsePaymentProviderAdapter ..|> PaymentProviderPort
    NequiPaymentProviderAdapter ..|> PaymentProviderPort
    ProcessPaymentService --> PaymentProviderPort
    ProcessPaymentCommandListener --> ProcessPaymentService
    ProcessPaymentService --> OutboxPaymentEventPublisherAdapter
```

---

## 4. notification-service

```mermaid
classDiagram
    class DeliverWebhookService {
        -WebhookClientPort webhookClient
        -NotificationEventPublisherPort publisher
        +execute(NotifyWebhookCommand)
    }

    class WebhookClientAdapter {
        +post(String url, Object body) WebhookResult
    }

    class NotifyWebhookCommandListener {
        +onMessage(String payload)
    }

    class OutboxNotificationEventPublisherAdapter {
        +publish(NotificationDeliveredEvent)
    }

    class WebhookClientPort {
        <<interface>>
        +deliver(url, payload) WebhookResult
    }

    DeliverWebhookService --> WebhookClientPort
    WebhookClientAdapter ..|> WebhookClientPort
    NotifyWebhookCommandListener --> DeliverWebhookService
    DeliverWebhookService --> OutboxNotificationEventPublisherAdapter
```

---

## 5. Relación entre microservicios (tipos compartidos)

```mermaid
classDiagram
    class shared_kernel {
        ProcessPaymentCommand
        PaymentProcessedEvent
        NotifyWebhookCommand
        NotificationDeliveredEvent
    }

    class orchestrator_service
    class payment_service
    class notification_service

    orchestrator_service ..> shared_kernel : depende
    payment_service ..> shared_kernel : depende
    notification_service ..> shared_kernel : depende

    orchestrator_service ..> payment_service : solo Kafka
    orchestrator_service ..> notification_service : solo Kafka
```

> No hay dependencias Maven entre microservicios de negocio; solo `shared-kernel` y mensajes Kafka.
