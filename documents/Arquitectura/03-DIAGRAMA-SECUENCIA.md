# Diagramas de secuencia

Descripción detallada del intercambio de mensajes entre actores, servicios, base de datos y Kafka.

---

## 1. Crear transacción (camino feliz hasta pago)

**Descripción:** El cliente invoca `POST /transactions`. El orquestador persiste en `RECEIVED`, encola el comando de pago en outbox (misma transacción JPA), actualiza a `SENT_TO_PROVIDER` y responde. Un scheduler publica el mensaje a Kafka. El payment-service procesa y emite el evento de resultado.

```mermaid
sequenceDiagram
    autonumber
    actor Cliente
    participant API as TransactionController
    participant Create as CreateTransactionService
    participant Repo as TransactionRepository
    participant Outbox as OutboxSagaCommandPublisher
    participant DB as orchestrator_db
    participant Relay as OutboxRelayScheduler
    participant K as Kafka
    participant PayL as ProcessPaymentCommandListener
    participant PayS as ProcessPaymentService
    participant Prov as PaymentProviderAdapter
    participant PayOut as OutboxPaymentEventPublisher
    participant PayDB as payment_db

    Cliente->>API: POST /api/v1/transactions
    API->>Create: execute(command)
    Create->>Repo: existsByClientTransactionId?
    Create->>Repo: save(RECEIVED)
    Repo->>DB: INSERT customers + transactions
    Create->>Outbox: enqueueProcessPayment(cmd)
    Outbox->>DB: INSERT outbox_messages
    Create->>Repo: save(SENT_TO_PROVIDER)
    Create-->>API: Transaction
    API-->>Cliente: 200 response_code 000

    Note over Relay,K: Asíncrono (~1s)
    Relay->>DB: SELECT unpublished outbox
    Relay->>K: publish saga.payment.commands
    Relay->>DB: UPDATE published_at

    K->>PayL: ProcessPaymentCommand
    PayL->>PayS: execute(command)
    PayS->>PayDB: exists processed?
    PayS->>Prov: process(request)
    Prov-->>PayS: approved + providerReference
    PayS->>PayOut: publish PaymentProcessedEvent
    PayOut->>PayDB: INSERT outbox_messages
    PayS->>PayDB: INSERT processed_payment_commands
```

| Paso | Detalle técnico |
|------|-----------------|
| 1–4 | Validación Bean Validation + duplicado + método de pago |
| 5–7 | **Persistencia antes del proveedor** (requisito IT-TEST-001) |
| 8–10 | Outbox en la misma `@Transactional` que el save |
| 11 | Respuesta no espera al proveedor (`SENT_TO_PROVIDER`) |
| 14–16 | Relay garantiza publicación tras commit |
| 18–22 | Idempotencia en payment por `transaction_id` |

---

## 2. Completar Saga: evento pago → webhook

**Descripción:** El orquestador consume `PaymentProcessedEvent`, actualiza a `APPROVED` o `REJECTED`, y si fue aprobado encola `NotifyWebhookCommand`. Notification-service hace POST al webhook y publica `NotificationDeliveredEvent`.

```mermaid
sequenceDiagram
    autonumber
    participant K as Kafka
    participant OrchL as PaymentProcessedEventListener
    participant Handle as HandlePaymentProcessedService
    participant Repo as TransactionRepository
    participant Outbox as OutboxSagaCommandPublisher
    participant DB as orchestrator_db
    participant Relay as OutboxRelayScheduler
    participant NotL as NotifyWebhookCommandListener
    participant Deliv as DeliverWebhookService
    participant HTTP as Webhook externo
    participant NotOut as OutboxNotificationPublisher
    actor Cliente

    K->>OrchL: PaymentProcessedEvent
    OrchL->>Handle: handle(event)
    Handle->>Repo: findById + update APPROVED
    Repo->>DB: UPDATE transactions
    Handle->>Outbox: enqueueNotifyWebhook(cmd)
    Outbox->>DB: INSERT outbox_messages

    Relay->>K: saga.notification.commands
    K->>NotL: NotifyWebhookCommand
    NotL->>Deliv: execute(command)
    Deliv->>HTTP: POST webhook_url (JSON payload)
    HTTP-->>Deliv: 2xx / error
    Deliv->>NotOut: NotificationDeliveredEvent
    NotOut->>DB: outbox (notification_db)

    Note over Cliente,DB: Cliente consulta estado final
    Cliente->>Repo: GET /transactions/{id}
    Repo-->>Cliente: status APPROVED
```

---

## 3. Compensación (webhook fallido)

**Descripción:** Si `NotificationDeliveredEvent.delivered == false` y la transacción está `APPROVED`, el orquestador pasa a `COMPENSATING`, publica `CompensatePaymentCommand`, payment ejecuta reverso simulado y confirma con `PaymentCompensatedEvent`.

```mermaid
sequenceDiagram
    autonumber
    participant K as Kafka
    participant NotifL as NotificationDeliveredEventListener
    participant Comp as HandleNotificationDeliveredService
    participant Repo as TransactionRepository
    participant Outbox as OutboxSagaCommandPublisher
    participant PayL as CompensatePaymentCommandListener
    participant PayC as CompensatePaymentService
    participant CompL as PaymentCompensatedEventListener
    participant Done as HandlePaymentCompensatedService

    K->>NotifL: NotificationDeliveredEvent (delivered=false)
    NotifL->>Comp: handle(event)
    Comp->>Repo: status APPROVED?
    Comp->>Repo: update COMPENSATING
    Comp->>Outbox: enqueueCompensatePayment(cmd)

    K->>PayL: CompensatePaymentCommand
    PayL->>PayC: execute(command)
    PayC-->>K: PaymentCompensatedEvent (outbox)

    K->>CompL: PaymentCompensatedEvent
    CompL->>Done: handle(event)
    Done->>Repo: update COMPENSATED
```

| Condición | Acción |
|-----------|--------|
| Webhook OK + APPROVED | Sin compensación; permanece `APPROVED` |
| Webhook falla + APPROVED | Inicia compensación |
| Pago ya `REJECTED` | No aplica compensación de webhook |

---

## 4. Secuencia de correlación y observabilidad

```mermaid
sequenceDiagram
    participant Cliente
    participant Filter as SagaCorrelationFilter
    participant MDC as MDC saga_id
    participant Logs as Logback
    participant OTel as Micrometer Tracing

    Cliente->>Filter: GET /transactions/{id}
    Filter->>MDC: set(transaction_id)
    Filter->>Logs: saga_id=... transaction_id=...
    Filter->>OTel: span HTTP (si export activo)
    Note over MDC,Logs: Kafka listeners usan SagaKafkaListenerSupport
```

---

## 5. Leyenda de mensajes Kafka

| Mensaje | Topic | Productor → Consumidor |
|---------|-------|------------------------|
| `ProcessPaymentCommand` | `saga.payment.commands` | orchestrator → payment |
| `PaymentProcessedEvent` | `saga.payment.events` | payment → orchestrator |
| `NotifyWebhookCommand` | `saga.notification.commands` | orchestrator → notification |
| `NotificationDeliveredEvent` | `saga.notification.events` | notification → orchestrator |
| `CompensatePaymentCommand` | `saga.payment.compensate.commands` | orchestrator → payment |
| `PaymentCompensatedEvent` | `saga.payment.compensated.events` | payment → orchestrator |
