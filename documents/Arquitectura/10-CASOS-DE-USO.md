# Diagramas de casos de uso

Actores y capacidades del sistema **IT-TEST-001** desde la perspectiva del negocio.

---

## 1. Diagrama general de casos de uso

```mermaid
flowchart TB
    subgraph Actores
        COM((Comercio / Cliente API))
        PROV((Proveedor de pago))
        WH((Webhook comercio))
        OPS((Operaciones))
    end

    subgraph Sistema["Sistema Saga de Transacciones"]
        UC1[UC-01 Crear transacción]
        UC2[UC-02 Consultar transacción]
        UC3[UC-03 Procesar pago]
        UC4[UC-04 Notificar webhook]
        UC5[UC-05 Compensar pago]
        UC6[UC-06 Consultar salud/métricas]
    end

    COM --> UC1
    COM --> UC2
    UC1 ..> UC3 : include
    UC3 ..> UC4 : include
    UC4 ..> UC5 : extend fallo webhook
    PROV -.-> UC3
    WH -.-> UC4
    OPS --> UC6
```

---

## 2. Casos de uso — detalle

### UC-01 Crear transacción

| Campo | Descripción |
|-------|-------------|
| **Actor principal** | Comercio (cliente API) |
| **Precondición** | API disponible |
| **Flujo principal** | 1. POST con datos pagador y pago → 2. Validación → 3. Persistencia → 4. Inicio Saga → 5. Respuesta `000` + `SENT_TO_PROVIDER` |
| **Postcondición** | Registro en `orchestrator_db`, mensaje en outbox |
| **Excepciones** | 001 validación, 002 duplicado, 003 método no soportado |

```mermaid
flowchart LR
    A[Comercio] -->|POST| B((UC-01))
    B --> C[Orquestador]
```

---

### UC-02 Consultar transacción

| Campo | Descripción |
|-------|-------------|
| **Actor** | Comercio |
| **Entrada** | `transaction_id` (UUID) |
| **Salida** | `000` + estado actual y `provider_reference` |
| **Excepción** | `005` si no existe |

---

### UC-03 Procesar pago (sistema)

| Campo | Descripción |
|-------|-------------|
| **Actor** | payment-service (automático) |
| **Disparador** | `ProcessPaymentCommand` en Kafka |
| **Flujo** | Seleccionar adaptador → simular pago → publicar `PaymentProcessedEvent` |
| **Resultado** | Aprobación o rechazo |

```mermaid
flowchart TB
    UC03[UC-03 Procesar pago]
    UC03 --> CARD[Adaptador CARD]
    UC03 --> PSE[Adaptador PSE]
    UC03 --> NEQUI[Adaptador NEQUI]
```

---

### UC-04 Notificar webhook (sistema)

| Campo | Descripción |
|-------|-------------|
| **Actor** | notification-service |
| **Disparador** | `NotifyWebhookCommand` |
| **Flujo** | HTTP POST al `webhook_url` con payload de resultado |
| **Postcondición** | `NotificationDeliveredEvent` |

---

### UC-05 Compensar pago (extensión)

| Campo | Descripción |
|-------|-------------|
| **Actor** | payment-service + orquestador |
| **Condición** | Webhook fallido con transacción `APPROVED` |
| **Flujo** | `COMPENSATING` → reverso → `COMPENSATED` |

```mermaid
flowchart TD
    UC04[UC-04 Notificar webhook]
    UC05[UC-05 Compensar]
    UC04 -->|webhook falla| UC05
```

---

### UC-06 Observabilidad (operaciones)

| Campo | Descripción |
|-------|-------------|
| **Actor** | Operaciones / SRE |
| **Acciones** | Health check, Prometheus scrape, Jaeger UI, logs correlados |

---

## 3. Matriz actor × caso de uso

|  | UC-01 | UC-02 | UC-03 | UC-04 | UC-05 | UC-06 |
|--|:-----:|:-----:|:-----:|:-----:|:-----:|:-----:|
| Comercio | ● | ● | | | | |
| payment-service | | | ● | | ● | |
| notification-service | | | | ● | | |
| Operaciones | | | | | | ● |

---

## 4. Casos de uso — nivel API (OpenAPI)

```mermaid
mindmap
  root((API v1))
    POST transactions
      Validar body
      Iniciar Saga
    GET transactions by id
      Consultar estado
    Actuator
      health
      prometheus
```

Swagger: `orchestrator-service` — único servicio con casos de uso expuestos al comercio.

---

## 5. Relación con requisitos IT-TEST-001

| Requisito PDF | Caso de uso |
|---------------|-------------|
| Registrar transacción | UC-01 |
| Consultar por identificador | UC-02 |
| Múltiples medios de pago | UC-03 |
| Webhook de resultado | UC-04 |
| Integridad y trazabilidad | UC-06 |
