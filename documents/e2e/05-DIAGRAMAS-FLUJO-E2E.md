# Diagramas del flujo E2E

## 1. Arquitectura del entorno de prueba

```mermaid
flowchart TB
    subgraph TestRunner["JUnit 5 Test Runner"]
        T[TransactionSagaE2EIntegrationTest]
        MVC[MockMvc]
    end

    subgraph SpringContext["Spring Boot Test Context"]
        direction TB
        CTRL[TransactionController]
        SVC[Application Services]
        OUT[Outbox + Relay]
        L1[PaymentProcessedEventListener]
        L2[NotificationDeliveredEventListener]
        SP[PaymentCommandE2ESimulator]
        SN[NotificationCommandE2ESimulator]
    end

    subgraph TC["Testcontainers"]
        PG[(PostgreSQL 16)]
        KF[(Kafka 3.9 native)]
    end

    T --> MVC
    MVC --> CTRL
    CTRL --> SVC
    SVC --> PG
    SVC --> OUT
    OUT --> KF
    KF --> SP
    KF --> SN
    SP --> KF
    SN --> KF
    KF --> L1
    KF --> L2
    L1 --> SVC
    L2 --> SVC
```

## 2. Secuencia E2E (nivel test)

```mermaid
sequenceDiagram
    autonumber
    box rgb(240,248,255) Test
        participant T as TransactionSagaE2EIntegrationTest
        participant M as MockMvc
    end
    box rgb(255,250,240) Orquestador
        participant C as Controller
        participant CR as CreateTransactionService
        participant R as OutboxRelay
        participant HP as HandlePaymentProcessed
        participant HN as HandleNotificationDelivered
    end
    box rgb(240,255,240) Simuladores
        participant SP as PaymentSimulator
        participant SN as NotificationSimulator
    end
    participant DB as Postgres TC
    participant K as Kafka TC

    T->>M: POST /transactions
    M->>C: create
    C->>CR: execute
    CR->>DB: INSERT transaction + outbox
    CR-->>M: SENT_TO_PROVIDER
    M-->>T: assert 000

    loop relay ~300ms
        R->>DB: unpublished outbox
        R->>K: payment command
    end

    K->>SP: command
    SP->>K: PaymentProcessedEvent
    K->>HP: event
    HP->>DB: APPROVED + outbox notify

    R->>K: notification command
    K->>SN: command
    SN->>K: NotificationDeliveredEvent
    K->>HN: event

    loop Awaitility max 45s
        T->>M: GET /transactions/id
        M->>DB: read status
        M-->>T: APPROVED + provider_reference
    end
```

## 3. Actividad del test (flujo de control)

```mermaid
flowchart TD
    Start((Inicio test)) --> CheckDocker{Docker OK?}
    CheckDocker -->|No| Skip[Test skipped]
    CheckDocker -->|Sí| StartTC[Levantar Postgres + Kafka TC]
    StartTC --> Boot[SpringBootTest context]
    Boot --> POST[POST /transactions]
    POST --> A1{response 000?}
    A1 -->|No| Fail[Test FAIL]
    A1 -->|Sí| A2{SENT_TO_PROVIDER?}
    A2 -->|No| Fail
    A2 -->|Sí| Poll[Loop Awaitility GET]
    Poll --> A3{APPROVED?}
    A3 -->|No, timeout 45s| Fail
    A3 -->|Sí| A4{provider_reference?}
    A4 -->|No| Fail
    A4 -->|Sí| Pass[Test PASS]
    Pass --> StopTC[Detener contenedores]
    StopTC --> End((Fin))
    Skip --> End
```

## 4. Matriz de assertions

| # | Fase | Assertion | Tipo |
|---|------|-----------|------|
| 1 | POST | `status().isOk()` | HTTP |
| 2 | POST | `response_code == 000` | JSON Path |
| 3 | POST | `data.status == SENT_TO_PROVIDER` | JSON Path |
| 4 | GET (poll) | `status().isOk()` | HTTP |
| 5 | GET (poll) | `data.status == APPROVED` | JSON Path |
| 6 | GET (poll) | `data.provider_reference` exists | JSON Path |

## 5. Cobertura del flujo vs producción

```mermaid
quadrantChart
    title Realismo vs Automatización
    x Automatización baja --> Automatización alta
    y Realismo bajo --> Realismo alto
    quadrant-1 Ideal futuro
    quadrant-2 E2E Testcontainers
    quadrant-3 Tests unitarios
    quadrant-4 Manual docker compose
    E2E Testcontainers: [0.85, 0.55]
    Manual docker compose: [0.20, 0.90]
    Tests unitarios: [0.95, 0.25]
    E2E 3 servicios CI: [0.60, 0.85]
```

## 6. Inventario de archivos E2E

| Archivo | Rol |
|---------|-----|
| `TransactionSagaE2EIntegrationTest.java` | Test principal |
| `PaymentCommandE2ESimulator.java` | Stub payment-service |
| `NotificationCommandE2ESimulator.java` | Stub notification-service |
| `application-e2e-test.yml` | Config relay rápido |

Ruta base: `orchestrator-service/src/test/`
