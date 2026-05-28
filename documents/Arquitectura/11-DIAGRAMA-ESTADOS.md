# Diagramas de estado

Estados del agregado **Transaction** y estados auxiliares de mensajería/outbox.

---

## 1. Estado de la transacción (dominio)

**Descripción:** Máquina de estados del agregado `Transaction` en el orquestador. Las transiciones son disparadas por casos de uso o handlers de eventos Kafka.

```mermaid
stateDiagram-v2
    [*] --> RECEIVED : POST /transactions\n(persistir)

    RECEIVED --> SENT_TO_PROVIDER : outbox pago encolado\nCreateTransactionService

    SENT_TO_PROVIDER --> APPROVED : PaymentProcessedEvent\napproved=true
    SENT_TO_PROVIDER --> REJECTED : PaymentProcessedEvent\napproved=false

    APPROVED --> COMPENSATING : NotificationDeliveredEvent\ndelivered=false

    COMPENSATING --> COMPENSATED : PaymentCompensatedEvent\ncompensated=true

    SENT_TO_PROVIDER --> FAILED : error irrecuperable\n(orquestación)
    APPROVED --> FAILED : error irrecuperable

    APPROVED --> [*] : consulta GET\n(estado terminal OK)
    REJECTED --> [*] : consulta GET\n(estado terminal)
    COMPENSATED --> [*] : consulta GET\n(estado terminal)
    FAILED --> [*]
```

### Tabla de transiciones

| Desde | Hacia | Evento / acción |
|-------|-------|-----------------|
| `—` | `RECEIVED` | `CreateTransactionService` primer save |
| `RECEIVED` | `SENT_TO_PROVIDER` | Tras encolar comando pago |
| `SENT_TO_PROVIDER` | `APPROVED` | Pago exitoso |
| `SENT_TO_PROVIDER` | `REJECTED` | Pago rechazado |
| `APPROVED` | `COMPENSATING` | Webhook fallido |
| `COMPENSATING` | `COMPENSATED` | Compensación OK |
| `*` | `FAILED` | Excepción no recuperable (reservado) |

### Estados terminales

| Estado | Significado para el comercio |
|--------|----------------------------|
| `APPROVED` | Pago OK y webhook entregado |
| `REJECTED` | Pago no exitoso |
| `COMPENSATED` | Pago revertido tras fallo de notificación |
| `FAILED` | Error de plataforma |

---

## 2. Estado de mensaje Outbox

```mermaid
stateDiagram-v2
    [*] --> Pendiente : INSERT outbox\npublished_at NULL

    Pendiente --> Publicado : OutboxRelayScheduler\nkafka send OK

    Pendiente --> Pendiente : fallo envío\nreintento scheduler

    Publicado --> [*]
```

---

## 3. Estado de procesamiento Kafka (idempotencia)

```mermaid
stateDiagram-v2
    [*] --> Recibido : poll Kafka

    Recibido --> Ignorado : ya en processed_*\n tabla

    Recibido --> Procesando : listener ejecuta

    Procesando --> Completado : éxito + commit offset

    Procesando --> Reintentando : excepción\nDefaultErrorHandler

    Reintentando --> Procesando : retry 1..3

    Reintentando --> DLT : agotados reintentos\n*.DLT topic

    Completado --> [*]
    Ignorado --> [*]
    DLT --> [*]
```

---

## 4. Estado compuesto — vista cliente (polling)

```mermaid
stateDiagram-v2
    [*] --> EnProceso : POST 000\nSENT_TO_PROVIDER

    EnProceso --> EnProceso : GET aún no terminal

    EnProceso --> Exitoso : GET APPROVED

    EnProceso --> Rechazado : GET REJECTED

    EnProceso --> Compensado : GET COMPENSATED

    Exitoso --> [*]
    Rechazado --> [*]
    Compensado --> [*]
```

**Recomendación integración:** polling GET cada 1–2 s con timeout 30–60 s.

---

## 5. Estados del participante payment (lógico)

No persiste `Transaction`; estado derivado del último comando:

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> ProcessingPayment : ProcessPaymentCommand
    ProcessingPayment --> Idle : PaymentProcessedEvent publicado
    Idle --> Compensating : CompensatePaymentCommand
    Compensating --> Idle : PaymentCompensatedEvent publicado
```

---

## 6. Diagrama de estados — compensación (detalle)

```mermaid
stateDiagram-v2
    state "Transacción APPROVED" as A
    state "Webhook delivery" as W {
        [*] --> Intentando
        Intentando --> OK : HTTP 2xx
        Intentando --> Fallo : timeout / 4xx / 5xx
        OK --> [*]
        Fallo --> [*]
    }

    [*] --> A
    A --> W : NotifyWebhookCommand
    W --> A : OK (sin cambio estado)
    W --> COMPENSATING : Fallo
    COMPENSATING --> COMPENSATED : PaymentCompensatedEvent
    COMPENSATED --> [*]
```

---

## 7. Correspondencia enum código

```java
// domain/model/TransactionStatus.java
RECEIVED | SENT_TO_PROVIDER | APPROVED | REJECTED
COMPENSATING | COMPENSATED | FAILED
```

Persistido en columna `transactions.status` como `VARCHAR(32)`.
