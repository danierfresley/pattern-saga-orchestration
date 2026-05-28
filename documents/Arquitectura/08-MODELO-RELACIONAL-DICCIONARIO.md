# Modelo relacional y diccionario de datos

Tres esquemas PostgreSQL independientes (uno por microservicio).

---

## 1. Diagrama entidad-relación global

```mermaid
erDiagram
    CUSTOMERS ||--o{ TRANSACTIONS : "tiene"
    TRANSACTIONS {
        uuid id PK
        varchar client_transaction_id UK
        uuid customer_id FK
        bigint amount_cents
        varchar status
    }
    CUSTOMERS {
        uuid id PK
        varchar document_number
        varchar email
    }

    OUTBOX_ORCH {
        uuid id PK
        varchar topic
        text payload
        timestamptz published_at
    }

    PROCESSED_SAGA_EVENTS {
        varchar event_id PK
        uuid saga_id
    }

    PROCESSED_PAYMENT {
        uuid transaction_id PK
    }

    PROCESSED_NOTIF {
        uuid transaction_id PK
    }

    OUTBOX_PAY {
        uuid id PK
    }

    OUTBOX_NOT {
        uuid id PK
    }
```

---

## 2. orchestrator_db

### 2.1 Diagrama ER

```mermaid
erDiagram
    CUSTOMERS ||--o{ TRANSACTIONS : customer_id
    CUSTOMERS {
        uuid id PK
        varchar document_type
        varchar document_number
        varchar email
        timestamptz created_at
    }
    TRANSACTIONS {
        uuid id PK
        varchar client_transaction_id UK
        uuid customer_id FK
        bigint amount_cents
        varchar currency_code
        varchar country_code
        varchar payment_method_id
        text webhook_url
        text redirect_url
        varchar status
        varchar provider_reference
        timestamptz processing_date
        timestamptz created_at
        timestamptz updated_at
    }
    OUTBOX_MESSAGES {
        uuid id PK
        varchar topic
        varchar message_key
        text payload
        timestamptz created_at
        timestamptz published_at
    }
    PROCESSED_SAGA_EVENTS {
        varchar event_id PK
        uuid saga_id
        varchar event_type
        timestamptz processed_at
    }
```

### 2.2 Diccionario — `customers`

| Columna | Tipo | Nulo | Descripción |
|---------|------|------|-------------|
| `id` | UUID | NO | PK surrogate |
| `document_type` | VARCHAR(16) | NO | CC, CE, etc. |
| `document_number` | VARCHAR(64) | NO | Solo dígitos (validado en API) |
| `country_calling_code` | VARCHAR(8) | NO | Ej. +57 |
| `phone_number` | VARCHAR(32) | NO | Sin indicativo país |
| `email` | VARCHAR(255) | NO | Email pagador |
| `first_name` | VARCHAR(128) | NO | Primer nombre |
| `second_name` | VARCHAR(128) | SÍ | Segundo nombre |
| `first_surname` | VARCHAR(128) | NO | Primer apellido |
| `second_surname` | VARCHAR(128) | SÍ | Segundo apellido |
| `created_at` | TIMESTAMPTZ | NO | Auditoría alta |

### 2.3 Diccionario — `transactions`

| Columna | Tipo | Nulo | Descripción |
|---------|------|------|-------------|
| `id` | UUID | NO | PK; coincide con `saga_id` / `transaction_id` Kafka |
| `client_transaction_id` | VARCHAR(128) | NO | ID externo del comercio (**UK**) |
| `customer_id` | UUID | NO | FK → `customers.id` |
| `amount_cents` | BIGINT | NO | Monto en centavos |
| `currency_code` | VARCHAR(3) | NO | ISO 4217 (COP, USD) |
| `country_code` | VARCHAR(2) | NO | ISO 3166-1 alpha-2 |
| `payment_method_id` | VARCHAR(64) | NO | CARD, PSE, NEQUI |
| `webhook_url` | TEXT | NO | Callback HTTPS |
| `redirect_url` | TEXT | NO | URL retorno (persistida) |
| `description` | TEXT | SÍ | Descripción opcional |
| `expiration_time` | TIMESTAMPTZ | SÍ | Expiración opcional |
| `status` | VARCHAR(32) | NO | `TransactionStatus` enum |
| `provider_reference` | VARCHAR(128) | SÍ | Referencia del proveedor |
| `processing_date` | TIMESTAMPTZ | NO | Fecha procesamiento negocio |
| `created_at` | TIMESTAMPTZ | NO | Creación registro |
| `updated_at` | TIMESTAMPTZ | NO | Última actualización |

**Índices:** `idx_transactions_status`, `idx_transactions_processing_date`, UK `client_transaction_id`.

### 2.4 Diccionario — `outbox_messages`

| Columna | Tipo | Descripción |
|---------|------|-------------|
| `id` | UUID | PK mensaje outbox |
| `topic` | VARCHAR(128) | Topic Kafka destino |
| `message_key` | VARCHAR(128) | Clave (típ. `transaction_id`) |
| `payload` | TEXT | JSON del comando |
| `created_at` | TIMESTAMPTZ | Alta |
| `published_at` | TIMESTAMPTZ | NULL = pendiente de relay |

**Índice parcial:** `idx_outbox_unpublished` WHERE `published_at IS NULL`.

### 2.5 Diccionario — `processed_saga_events`

| Columna | Tipo | Descripción |
|---------|------|-------------|
| `event_id` | VARCHAR(128) | PK compuesto lógico del evento |
| `saga_id` | UUID | Correlación Saga |
| `event_type` | VARCHAR(64) | Tipo evento consumido |
| `processed_at` | TIMESTAMPTZ | Marca idempotencia |

---

## 3. payment_db

### 3.1 Diagrama ER

```mermaid
erDiagram
    PROCESSED_PAYMENT_COMMANDS {
        uuid transaction_id PK
        timestamptz processed_at
    }
    PROCESSED_COMPENSATION_COMMANDS {
        uuid transaction_id PK
        timestamptz processed_at
    }
    OUTBOX_MESSAGES {
        uuid id PK
        varchar topic
        text payload
    }
```

### 3.2 Diccionario

| Tabla | Propósito |
|-------|-----------|
| `processed_payment_commands` | Evita reprocesar `ProcessPaymentCommand` |
| `processed_compensation_commands` | Evita reprocesar `CompensatePaymentCommand` |
| `outbox_messages` | Publicación fiable de `PaymentProcessedEvent` / `PaymentCompensatedEvent` |

---

## 4. notification_db

| Tabla | Propósito |
|-------|-----------|
| `processed_notification_commands` | Idempotencia de `NotifyWebhookCommand` |
| `outbox_messages` | Publicación de `NotificationDeliveredEvent` |

---

## 5. Estados permitidos (`transactions.status`)

| Valor | Significado |
|-------|-------------|
| `RECEIVED` | Persistida, comando aún no enviado al proveedor |
| `SENT_TO_PROVIDER` | Comando de pago encolado/publicado |
| `APPROVED` | Pago exitoso |
| `REJECTED` | Pago rechazado |
| `COMPENSATING` | Compensación en curso |
| `COMPENSATED` | Reverso completado |
| `FAILED` | Error irrecuperable en orquestación |

---

## 6. Scripts de referencia

| Archivo | Uso |
|---------|-----|
| `orchestrator-service/.../V1__init.sql` | customers + transactions |
| `orchestrator-service/.../V2__saga_outbox.sql` | outbox + processed_saga_events |
| `scripts/sql/transaction_orchestrator_schema.sql` | DDL documentación completo |
| `payment-service/.../V1__init.sql`, `V2__compensation.sql` | payment |
| `notification-service/.../V1__init.sql` | notification |
