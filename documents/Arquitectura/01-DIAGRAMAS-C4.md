# Diagramas C4

Modelo C4 ([c4model.com](https://c4model.com)): Contexto → Contenedores → Componentes.

---

## Nivel 1 — Diagrama de contexto

**Descripción:** Muestra el sistema de orquestación de transacciones y sus actores externos. El cliente consume la API REST; los proveedores de pago y el webhook del comercio son externos simulados o reales.

```mermaid
C4Context
    title Diagrama de contexto — Orquestador de transacciones

    Person(cliente, "Cliente / Comercio", "Integra pagos vía API REST")
    System(saga, "Sistema Saga de Transacciones", "Orquesta pago y notificación asíncronos (IT-TEST-001)")

    System_Ext(proveedores, "Proveedores de pago", "CARD, PSE, NEQUI (simulados)")
    System_Ext(webhook, "Webhook del comercio", "URL callback HTTPS del cliente")
    System_Ext(obs, "Observabilidad", "Prometheus / Jaeger (opcional)")

    Rel(cliente, saga, "Crea y consulta transacciones", "HTTPS/JSON")
    Rel(saga, proveedores, "Procesa / compensa pago", "Adaptadores internos")
    Rel(saga, webhook, "Notifica resultado", "HTTP POST")
    Rel(saga, obs, "Métricas y trazas", "OTLP / Prometheus")
```

| Elemento | Responsabilidad |
|----------|-----------------|
| **Cliente** | `POST` transacción, `GET` estado (polling) |
| **Sistema Saga** | Persistencia, coordinación, mensajería |
| **Proveedores** | Ejecutados por `payment-service` |
| **Webhook** | Invocado por `notification-service` |

---

## Nivel 2 — Diagrama de contenedores

**Descripción:** Descomposición en ejecutables desplegables, broker de mensajes y bases de datos. Cada microservicio tiene su propia BD (patrón *database per service*).

```mermaid
C4Container
    title Diagrama de contenedores

    Person(cliente, "Cliente")

    Container_Boundary(sistema, "Sistema Saga") {
        Container(api, "orchestrator-service", "Spring Boot", "API REST, coordinación Saga, outbox")
        Container(pay, "payment-service", "Spring Boot", "Adaptadores CARD/PSE/NEQUI")
        Container(notif, "notification-service", "Spring Boot", "Entrega HTTP webhook")
        Container(kafka, "Apache Kafka", "Broker", "Comandos y eventos Saga")
        ContainerDb(db1, "orchestrator_db", "PostgreSQL", "Transacciones, clientes, outbox")
        ContainerDb(db2, "payment_db", "PostgreSQL", "Idempotencia, outbox pago")
        ContainerDb(db3, "notification_db", "PostgreSQL", "Idempotencia, outbox notif")
        Container(kernel, "shared-kernel", "JAR librería", "Contratos Kafka + correlación")
    }

    System_Ext(webhook, "Webhook externo")

    Rel(cliente, api, "REST", "HTTPS :8090")
    Rel(api, db1, "JPA/Flyway")
    Rel(api, kafka, "Produce/Consume")
    Rel(pay, kafka, "Consume/Produce")
    Rel(pay, db2, "JPA")
    Rel(notif, kafka, "Consume/Produce")
    Rel(notif, db3, "JPA")
    Rel(notif, webhook, "POST")
    Rel(api, kernel, "Dependencia Maven")
    Rel(pay, kernel, "Dependencia Maven")
    Rel(notif, kernel, "Dependencia Maven")
```

---

## Nivel 3 — Componentes del orquestador

**Descripción:** Vista interna de `orchestrator-service` siguiendo arquitectura hexagonal.

```mermaid
C4Component
    title Componentes — orchestrator-service

    Container_Boundary(api, "orchestrator-service") {
        Component(ctrl, "TransactionController", "REST Adapter", "POST/GET transacciones")
        Component(create, "CreateTransactionService", "Use Case", "Inicia Saga")
        Component(handlePay, "HandlePaymentProcessedService", "Use Case", "Actualiza por pago")
        Component(handleNotif, "HandleNotificationDeliveredService", "Use Case", "Compensación")
        Component(repo, "TransactionRepositoryAdapter", "Persistence", "JPA")
        Component(outbox, "OutboxSagaCommandPublisherAdapter", "Messaging", "Encola comandos")
        Component(relay, "OutboxRelayScheduler", "Scheduler", "Publica a Kafka")
        Component(kIn, "PaymentProcessedEventListener", "Kafka In", "Consume eventos")
        Component(kOut, "Kafka Producer", "Kafka", "Via relay")
    }

    ContainerDb(db, "orchestrator_db")
    Container(kafka, "Kafka")

    Rel(ctrl, create, "execute()")
    Rel(create, repo, "save")
    Rel(create, outbox, "enqueueProcessPayment")
    Rel(relay, outbox, "lee pendientes")
    Rel(relay, kOut, "send")
    Rel(kOut, kafka, "topics saga.*")
    Rel(kIn, kafka, "saga.payment.events")
    Rel(kIn, handlePay, "handle()")
    Rel(handlePay, repo, "update")
    Rel(handlePay, outbox, "enqueueNotifyWebhook")
    Rel(repo, db, "SQL")
```

---

## Nivel 3 — Componentes del payment-service (resumen)

```mermaid
C4Component
    title Componentes — payment-service

    Container_Boundary(pay, "payment-service") {
        Component(listener, "ProcessPaymentCommandListener", "Kafka In")
        Component(svc, "ProcessPaymentService", "Application")
        Component(card, "CardPaymentProviderAdapter", "Adapter")
        Component(pse, "PsePaymentProviderAdapter", "Adapter")
        Component(nequi, "NequiPaymentProviderAdapter", "Adapter")
        Component(pub, "OutboxPaymentEventPublisherAdapter", "Outbox")
    }

    Rel(listener, svc, "execute(command)")
    Rel(svc, card, "supports(CARD)")
    Rel(svc, pse, "supports(PSE)")
    Rel(svc, nequi, "supports(NEQUI)")
    Rel(svc, pub, "PaymentProcessedEvent")
```

---

## Relación entre niveles C4

```mermaid
flowchart LR
    C1[Nivel 1 Contexto] --> C2[Nivel 2 Contenedores]
    C2 --> C3A[Nivel 3 Orquestador]
    C2 --> C3B[Nivel 3 Payment]
    C2 --> C3C[Nivel 3 Notification]
```

> **Nota:** El nivel 4 (código) se documenta en [04-DIAGRAMA-CLASES.md](04-DIAGRAMA-CLASES.md) y [05-DIAGRAMA-OBJETOS.md](05-DIAGRAMA-OBJETOS.md).
