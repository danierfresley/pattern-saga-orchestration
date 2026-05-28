# TransactionSagaE2EIntegrationTest

Documentación de la prueba E2E principal del flujo Saga.

## 1. Ubicación y metadatos

| Campo | Valor |
|-------|-------|
| **Paquete** | `com.transaction.e2e` |
| **Clase** | `TransactionSagaE2EIntegrationTest` |
| **Ruta** | `orchestrator-service/src/test/java/com/transaction/e2e/TransactionSagaE2EIntegrationTest.java` |
| **Perfil** | `e2e-test` |
| **Framework** | JUnit 5 + Spring Boot Test + MockMvc |

## 2. Anotaciones y configuración

```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("e2e-test")
@Testcontainers(disabledWithoutDocker = true)
```

| Anotación | Propósito |
|-----------|-----------|
| `@SpringBootTest` | Contexto completo del orquestador |
| `@AutoConfigureMockMvc` | Cliente HTTP simulado |
| `@ActiveProfiles("e2e-test")` | Activa simuladores + `application-e2e-test.yml` |
| `@Testcontainers(disabledWithoutDocker = true)` | **Omite** el test si Docker no está disponible |

### Contenedores

```java
@Container
static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
    .withDatabaseName("orchestrator_db")
    .withUsername("app")
    .withPassword("app");

@Container
static KafkaContainer kafka = new KafkaContainer("apache/kafka-native:3.9.0");
```

Propiedades inyectadas vía `@DynamicPropertySource`:

- `spring.datasource.url` ← JDBC del contenedor Postgres
- `spring.kafka.bootstrap-servers` ← bootstrap Kafka del contenedor

## 3. Caso de prueba: `createTransaction_completesSagaToApproved`

### 3.1 Objetivo

Verificar que una transacción creada por API completa el flujo Saga hasta estado **`APPROVED`** con **`provider_reference`** presente.

### 3.2 Datos de entrada

| Campo | Valor en test |
|-------|---------------|
| `client_transaction_id` | `e2e-{timestamp}` (único por ejecución) |
| `amount_cents` | `50000` |
| `currency` | `COP` |
| `country` | `CO` |
| `payment_method_id` | `CARD` |
| `webhook_url` | `https://example.com/hooks/payment` |
| `customer` | Documento CC, Juan Perez |

### 3.3 Fase 1 — POST (síncrona)

```http
POST /api/v1/transactions
Content-Type: application/json
```

**Assertions:**

| Assertion | Valor esperado |
|-----------|----------------|
| HTTP status | `200 OK` |
| `$.response_code` | `"000"` |
| `$.data.status` | `"SENT_TO_PROVIDER"` |

### 3.4 Fase 2 — Polling GET (asíncrona)

Extrae `transaction_id` del JSON de respuesta y ejecuta:

```java
await().atMost(Duration.ofSeconds(45))
    .pollInterval(Duration.ofMillis(500))
    .untilAsserted(() -> mockMvc.perform(get("/api/v1/transactions/" + transactionId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status", is("APPROVED")))
        .andExpect(jsonPath("$.data.provider_reference").exists()));
```

| Parámetro | Valor | Motivo |
|-----------|-------|--------|
| `atMost` | 45 s | Margen para outbox relay + 2 saltos Kafka |
| `pollInterval` | 500 ms | Balance velocidad / carga |

**Assertions finales:**

| Campo | Esperado |
|-------|----------|
| `data.status` | `APPROVED` |
| `data.provider_reference` | Existe (simulador usa `"E2E-REF"`) |

## 4. Secuencia interna durante el test

```mermaid
sequenceDiagram
    participant Test as TransactionSagaE2EIntegrationTest
    participant API as MockMvc
    participant Orch as orchestrator-service
    participant Outbox as Outbox Relay
    participant K as Kafka TC
    participant SimP as PaymentCommandE2ESimulator
    participant SimN as NotificationCommandE2ESimulator

    Test->>API: POST /transactions
    API->>Orch: CreateTransactionService
    Orch->>Outbox: ProcessPaymentCommand
    Outbox->>K: publish commands
    API-->>Test: 000 SENT_TO_PROVIDER

    K->>SimP: command
    SimP->>K: PaymentProcessedEvent approved
    K->>Orch: HandlePaymentProcessedService
    Orch->>Outbox: NotifyWebhookCommand
    Outbox->>K: publish notification

    K->>SimN: command
    SimN->>K: NotificationDeliveredEvent delivered=true
    K->>Orch: HandleNotificationDeliveredService

    loop Awaitility 500ms
        Test->>API: GET /transactions/id
        API-->>Test: status APPROVED
    end
```

## 5. Estados visitados

```mermaid
stateDiagram-v2
    [*] --> SENT_TO_PROVIDER : POST assert
    SENT_TO_PROVIDER --> APPROVED : GET polling assert
    APPROVED --> [*]
```

## 6. Topics Kafka involucrados

| Topic | Mensaje | Productor en test |
|-------|---------|-------------------|
| `saga.payment.commands` | `ProcessPaymentCommand` | Outbox orquestador |
| `saga.payment.events` | `PaymentProcessedEvent` | PaymentCommandE2ESimulator |
| `saga.notification.commands` | `NotifyWebhookCommand` | Outbox orquestador |
| `saga.notification.events` | `NotificationDeliveredEvent` | NotificationCommandE2ESimulator |

## 7. Troubleshooting

| Síntoma | Causa probable | Acción |
|---------|----------------|--------|
| Test skipped | Sin Docker | Iniciar Docker Desktop |
| Timeout 45 s | Kafka/Postgres lento en CI | Aumentar `atMost` o recursos runner |
| `APPROVED` nunca llega | Listeners no arrancan | Verificar perfil `e2e-test` activo |
| Puerto en uso | Contenedor previo | `docker ps`, limpiar contenedores Testcontainers |
| Fallo deserialización | Jackson snake_case | Verificar `ObjectMapper` en simuladores |

## 8. Código de referencia

Clase completa: 100 líneas — ver repositorio en la ruta indicada en §1.
