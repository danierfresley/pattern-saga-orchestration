# Diagramas de objetos por microservicio

Instantáneas de objetos en runtime durante una transacción de ejemplo (`transaction_id = tx-001`, `client_transaction_id = demo-001`).

---

## 1. orchestrator-service — tras POST exitoso

**Descripción:** Objetos en memoria y filas persistidas justo después de `CreateTransactionService.execute()` y antes del relay Kafka.

```mermaid
classDiagram
    class tx001_Transaction {
        id = "tx-001"
        clientTransactionId = "demo-001"
        status = SENT_TO_PROVIDER
        amountCents = 50000
        paymentMethodId = "CARD"
        providerReference = null
    }

    class cust001_Customer {
        id = "cust-001"
        documentType = "CC"
        documentNumber = "1098765432"
        email = "cliente@example.com"
    }

    class outbox001_OutboxMessage {
        id = "out-001"
        topic = "saga.payment.commands"
        messageKey = "tx-001"
        publishedAt = null
    }

    class cmd001_ProcessPaymentCommand {
        sagaId = "tx-001"
        transactionId = "tx-001"
        paymentMethodId = "CARD"
    }

    tx001_Transaction *-- cust001_Customer
    outbox001_OutboxMessage ..> cmd001_ProcessPaymentCommand : payload JSON
    CreateTransactionService_obj : CreateTransactionService
    CreateTransactionService_obj --> tx001_Transaction : retorna
    CreateTransactionService_obj --> outbox001_OutboxMessage : creó vía port
```

| Objeto | Rol en escenario |
|--------|------------------|
| `tx001_Transaction` | Agregado principal devuelto al cliente |
| `outbox001_OutboxMessage` | Comando pendiente de publicación |
| `cmd001_ProcessPaymentCommand` | Serializado en `payload` del outbox |

---

## 2. orchestrator-service — tras pago aprobado

```mermaid
classDiagram
    class tx001b_Transaction {
        status = APPROVED
        providerReference = "CARD-f8937736-..."
    }

    class evt001_PaymentProcessedEvent {
        sagaId = "tx-001"
        approved = true
        providerReference = "CARD-f8937736-..."
    }

    class outbox002_OutboxMessage {
        topic = "saga.notification.commands"
        messageKey = "tx-001"
    }

    HandlePaymentProcessedService_obj : HandlePaymentProcessedService
    evt001_PaymentProcessedEvent --> HandlePaymentProcessedService_obj : handle()
    HandlePaymentProcessedService_obj --> tx001b_Transaction : actualiza
    HandlePaymentProcessedService_obj --> outbox002_OutboxMessage : enqueue notify
```

---

## 3. payment-service — procesamiento del comando

```mermaid
classDiagram
    class cmd_in_ProcessPaymentCommand {
        transactionId = "tx-001"
        amountCents = 50000
    }

    class req001_PaymentRequest {
        transactionId = "tx-001"
        paymentMethodId = "CARD"
    }

    class cardAdapter_CardPaymentProviderAdapter {
        instance = singleton Spring bean
    }

    class result_ProviderResult {
        approved = true
        providerReference = "CARD-f8937736-..."
    }

    class proc001_processed_payment_commands {
        transaction_id = "tx-001"
        processed_at = 2026-05-27T17:51:22Z
    }

    class evt_out_PaymentProcessedEvent {
        approved = true
    }

    ProcessPaymentService_obj : ProcessPaymentService
    cmd_in_ProcessPaymentCommand --> ProcessPaymentService_obj
    ProcessPaymentService_obj --> cardAdapter_CardPaymentProviderAdapter
    cardAdapter_CardPaymentProviderAdapter --> result_ProviderResult
    ProcessPaymentService_obj --> proc001_processed_payment_commands : insert idempotencia
    ProcessPaymentService_obj --> evt_out_PaymentProcessedEvent
```

---

## 4. notification-service — entrega webhook

```mermaid
classDiagram
    class cmd_notify_NotifyWebhookCommand {
        transactionId = "tx-001"
        webhookUrl = "https://httpbin.org/post"
    }

    class httpResp_WebhookResult {
        success = true
        httpStatus = 200
    }

    class evt_notif_NotificationDeliveredEvent {
        delivered = true
        detail = "HTTP 200"
    }

    DeliverWebhookService_obj : DeliverWebhookService
    WebhookClientAdapter_obj : WebhookClientAdapter
    cmd_notify_NotifyWebhookCommand --> DeliverWebhookService_obj
    DeliverWebhookService_obj --> WebhookClientAdapter_obj : POST
    WebhookClientAdapter_obj --> httpResp_WebhookResult
    DeliverWebhookService_obj --> evt_notif_NotificationDeliveredEvent
```

---

## 5. Escenario compensación — objetos clave

```mermaid
classDiagram
    class tx_comp_Transaction {
        status = COMPENSATING
        providerReference = "CARD-f8937736-..."
    }

    class evt_fail_NotificationDeliveredEvent {
        delivered = false
        detail = "timeout"
    }

    class cmd_comp_CompensatePaymentCommand {
        providerReference = "CARD-f8937736-..."
    }

    class tx_done_Transaction {
        status = COMPENSATED
    }

    evt_fail_NotificationDeliveredEvent --> HandleNotificationDeliveredService : trigger
    HandleNotificationDeliveredService --> tx_comp_Transaction
    HandleNotificationDeliveredService --> cmd_comp_CompensatePaymentCommand
    cmd_comp_CompensatePaymentCommand --> CompensatePaymentService
    CompensatePaymentService --> tx_done_Transaction : vía evento compensado
```

---

## 6. Mapa de instancias en contenedores Docker

```mermaid
flowchart LR
    subgraph orchestrator JVM
        O1[TransactionController instance]
        O2[CreateTransactionService singleton]
        O3[EntityManager / HikariPool]
    end

    subgraph payment JVM
        P1[ProcessPaymentCommandListener]
        P2[CardPaymentProviderAdapter]
    end

    subgraph notification JVM
        N1[DeliverWebhookService]
        N2[RestClient webhook]
    end

    O2 --> O3
    P1 --> P2
    N1 --> N2
```

> Los diagramas de objetos ilustran **una ejecución concreta**; en producción coexisten miles de transacciones con el mismo esquema de objetos.
