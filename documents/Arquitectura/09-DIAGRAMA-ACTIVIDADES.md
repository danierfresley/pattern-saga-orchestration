# Diagramas de actividades

Representan el **flujo de control** dentro de cada servicio y del sistema completo.

---

## 1. Actividad global — ciclo de vida de una transacción

```mermaid
flowchart TD
    Start((●)) --> A[Recibir POST]
    A --> B[Validar request]
    B --> C[Persistir RECEIVED]
    C --> D[Encolar pago outbox]
    D --> E[Actualizar SENT_TO_PROVIDER]
    E --> F[Responder HTTP 000]

    F --> G[[Fork asíncrono]]
    G --> H[Relay publica Kafka]
    H --> I[Payment procesa]
    I --> J{¿Aprobado?}

    J -->|No| K[Actualizar REJECTED]
    K --> End1((◉))

    J -->|Sí| L[Actualizar APPROVED]
    L --> M[Encolar webhook]
    M --> N[Notification POST]
    N --> O{¿Entregado?}

    O -->|Sí| End2((◉ APPROVED))
    O -->|No| P[COMPENSATING]
    P --> Q[Compensar pago]
    Q --> R[COMPENSATED]
    R --> End3((◉))
```

---

## 2. orchestrator-service — CreateTransactionService

```mermaid
flowchart TD
    Start((●)) --> V1{¿Duplicado client_transaction_id?}
    V1 -->|Sí| X1[Lanzar 002]
    V1 -->|No| V2{¿Método pago OK?}
    V2 -->|No| X2[Lanzar 003]
    V2 -->|Sí| A[Generar UUID transacción]
    A --> B[Mapear Customer]
    C[Crear Transaction RECEIVED]
    B --> C
    C --> D[save repository]
    D --> E[enqueueProcessPayment outbox]
    E --> F[save SENT_TO_PROVIDER]
    F --> G[recordCreated métrica]
    G --> End((◉ return))
    X1 --> EndErr((◉ error))
    X2 --> EndErr
```

---

## 3. orchestrator-service — HandlePaymentProcessedService

```mermaid
flowchart TD
    Start((●)) --> I{¿Evento ya procesado?}
    I -->|Sí| EndSkip((◉ fin))
    I -->|No| L[load Transaction]
    L --> M{¿Existe?}
    M -->|No| EndSkip
    M -->|Sí| N{¿approved?}
    N -->|Sí| O[status APPROVED]
    N -->|No| P[status REJECTED]
    O --> Q[enqueue NotifyWebhook]
    P --> R[record métrica rejected]
    O --> S[record métrica approved]
    Q --> T[mark event processed]
    R --> T
    S --> T
    T --> End((◉))
```

---

## 4. payment-service — ProcessPaymentService

```mermaid
flowchart TD
    Start((●)) --> A{¿transaction_id procesado?}
    A -->|Sí| End1((◉ idempotente))
    A -->|No| B[PaymentRequest.from command]
    B --> C[Buscar provider supports]
    C --> D{¿Encontrado?}
    D -->|No| E[Result rejected]
    D -->|Sí| F[provider.process]
    F --> G[Construir PaymentProcessedEvent]
    E --> G
    G --> H[Publicar outbox evento]
    H --> I[Registrar processed_command]
    I --> End2((◉))
```

---

## 5. notification-service — DeliverWebhookService

```mermaid
flowchart TD
    Start((●)) --> A{¿Comando ya procesado?}
    A -->|Sí| End1((◉))
    A -->|No| B[Construir payload webhook]
    B --> C[HTTP POST webhook_url]
    C --> D{¿2xx?}
    D -->|Sí| E[delivered=true]
    D -->|No| F[delivered=false + detail]
    E --> G[Publicar NotificationDeliveredEvent]
    F --> G
    G --> H[Marcar procesado]
    H --> End2((◉))
```

---

## 6. OutboxRelayScheduler (común a los 3 servicios)

```mermaid
flowchart TD
    Start((●)) --> A[@Scheduled tick]
    A --> B[SELECT outbox WHERE published_at IS NULL]
    B --> C{¿Hay mensajes?}
    C -->|No| End((◉))
    C -->|Sí| D[Para cada mensaje]
    D --> E[kafkaTemplate.send]
    E --> F[UPDATE published_at]
    F --> D
```

---

## 7. Actividad paralela — consumidores Kafka (payment)

```mermaid
flowchart LR
    subgraph Listener1
        L1[compensate.commands]
    end
    subgraph Listener2
        L2[payment.commands]
    end
    K[Kafka broker] --> L1
    K --> L2
```

Cada listener ejecuta su actividad en un hilo del contenedor Spring Kafka.

---

## 8. Descripción de actividades críticas

| Actividad | Entrada | Salida | Transaccional |
|-----------|---------|--------|---------------|
| Persistir transacción | `CreateTransactionCommand` | `Transaction` | Sí (JPA) |
| Relay outbox | Filas pendientes | Mensajes Kafka | Sí por mensaje |
| Procesar pago | `ProcessPaymentCommand` | `PaymentProcessedEvent` | Sí |
| Entregar webhook | `NotifyWebhookCommand` | `NotificationDeliveredEvent` | Sí |
| Compensar | `CompensatePaymentCommand` | `PaymentCompensatedEvent` | Sí |
