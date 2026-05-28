# Criterio técnico y estructura de la solución

## 1. Objetivo del sistema

Implementar el orquestador de transacciones de pago **IT-TEST-001** con:

- API REST versionada (`/api/v1`) y contrato `snake_case`
- Persistencia relacional **antes** de invocar proveedores de pago
- Múltiples métodos de pago (CARD, PSE, NEQUI) vía adaptadores
- Coordinación **Saga orquestada** entre microservicios mediante Kafka
- Compensación cuando el webhook falla tras un pago aprobado

## 2. Criterio técnico de evaluación

| Dimensión | Criterio | Cómo se cumple |
|-----------|----------|----------------|
| **Funcional** | API CRUD transacciones, códigos de negocio, adaptadores | `orchestrator-service` REST + `payment-service` providers |
| **Arquitectura** | Hexagonal, desacoplamiento, escalabilidad | Puertos/adaptadores por servicio; Kafka como bus |
| **Datos** | Modelo normalizado, migraciones, integridad | `customers` + `transactions`; Flyway; UK `client_transaction_id` |
| **Mensajería** | Entrega fiable, idempotencia, resiliencia | Outbox, reintentos, DLT `{topic}.DLT` |
| **Calidad** | Tests, cobertura, análisis estático | JUnit 5, Testcontainers, JaCoCo ≥40%, SpotBugs |
| **Operación** | Contenedorización, health, métricas | Docker Compose, Actuator, Prometheus |
| **Documentación** | Decisiones explícitas, diagramas, contratos | Este directorio + OpenAPI + README |

## 3. Estructura del monorepo

```
pattern-saga-orchestration/
├── pom.xml                    # Parent Maven (módulos, JaCoCo, profile quality)
├── shared-kernel/             # Contratos Kafka + observabilidad compartida
├── orchestrator-service/      # API REST, Saga orchestrator, BD principal
├── payment-service/           # Participante: proveedores de pago
├── notification-service/      # Participante: webhooks
├── docker-compose.yml         # Postgres, Kafka, Jaeger, 3 servicios
├── scripts/sql/               # Esquema SQL de referencia
└── documents/                 # Documentación técnica
```

### 3.1 Capas por microservicio (hexagonal)

Cada servicio sigue la misma convención de paquetes:

```
com.transaction[.<servicio>]
├── domain/           # Entidades, excepciones, puertos (sin frameworks)
├── application/      # Casos de uso / servicios de aplicación
└── infrastructure/   # REST, Kafka, JPA, HTTP, configuración
```

| Capa | Responsabilidad | Ejemplo orchestrator |
|------|-----------------|----------------------|
| **domain** | Reglas y modelo puro | `Transaction`, `TransactionStatus`, `CreateTransactionUseCase` |
| **application** | Orquestación de casos de uso | `CreateTransactionService`, `HandlePaymentProcessedService` |
| **infrastructure** | Adaptadores entrantes/salientes | `TransactionController`, `OutboxSagaCommandPublisherAdapter` |

### 3.2 `shared-kernel`

Módulo **sin Spring**: solo dependencias ligeras (Jackson annotations, Kafka clients, SLF4J).

| Paquete | Contenido |
|---------|-----------|
| `com.transaction.saga` | Records de comandos/eventos, `SagaTopics`, `KafkaDlt` |
| `com.transaction.observability` | `SagaCorrelation`, headers Kafka, helpers de listeners |

**Decisión:** el kernel compartido limita el acoplamiento al **contrato de mensajería**, no al dominio de cada servicio.

## 4. Diagrama de componentes

```mermaid
flowchart TB
    subgraph Cliente
        C[Cliente HTTP]
    end

    subgraph Orquestador["orchestrator-service :8090"]
        API[REST API]
        APP[Casos de uso Saga]
        DB1[(orchestrator_db)]
        OUT1[Outbox Relay]
    end

    subgraph Kafka
        T1[saga.payment.commands]
        T2[saga.payment.events]
        T3[saga.notification.commands]
        T4[saga.notification.events]
        T5[compensate.commands / events]
    end

    subgraph Pago["payment-service"]
        PAY[Adaptadores CARD/PSE/NEQUI]
        DB2[(payment_db)]
        OUT2[Outbox Relay]
    end

    subgraph Notif["notification-service"]
        WH[Webhook HTTP Client]
        DB3[(notification_db)]
        OUT3[Outbox Relay]
    end

    C --> API
    API --> APP --> DB1
    APP --> OUT1 --> T1
    T1 --> PAY --> T2
    T2 --> APP
    APP --> OUT1 --> T3
    T3 --> WH --> T4
    T4 --> APP
    APP -.compensación.-> T5 --> PAY
```

## 5. Flujo Saga (happy path y compensación)

### 5.1 Camino feliz

1. `POST /transactions` → persistir `RECEIVED` → encolar `ProcessPaymentCommand` (outbox) → `SENT_TO_PROVIDER` → respuesta HTTP.
2. Relay publica en `saga.payment.commands`.
3. `payment-service` procesa, publica `PaymentProcessedEvent` en `saga.payment.events`.
4. Orquestador actualiza `APPROVED` / `REJECTED` y encola `NotifyWebhookCommand`.
5. `notification-service` hace POST al `webhook_url` y publica `NotificationDeliveredEvent`.
6. Cliente consulta estado final con `GET /transactions/{id}`.

### 5.2 Compensación

Si `NotificationDeliveredEvent.delivered == false` y la transacción está `APPROVED`:

1. Estado → `COMPENSATING`
2. Comando `CompensatePaymentCommand` → `payment-service`
3. Reverso simulado → `PaymentCompensatedEvent`
4. Estado → `COMPENSATED`

## 6. Decisiones técnicas clave

| # | Decisión | Alternativas consideradas | Motivo |
|---|----------|---------------------------|--------|
| 1 | **Saga orquestada** (estado en orquestador) | Coreografía pura | Trazabilidad central, alineado a IT-TEST-001 (orquestador dueño del flujo) |
| 2 | **Kafka asíncrono** | REST síncrono entre servicios | Desacoplamiento, resiliencia, escalado independiente |
| 3 | **Respuesta POST no bloqueante** | Esperar pago en el POST | Cumple persistencia previa; cliente hace polling GET (consistencia eventual documentada) |
| 4 | **Transactional Outbox** | Publicar directo a Kafka en `@Transactional` | Evita mensajes huérfanos si falla el broker tras el commit |
| 5 | **Microservicios por capacidad** | Monolito modular | Separación pago / notificación / coordinación |
| 6 | **Idempotencia en consumidores** | Solo deduplicación en BD | Reentregas Kafka no duplican efectos (`processed_*` tables) |
| 7 | **DLT tras 3 reintentos** | Descartar mensaje | Operaciones puede alertar y reprocesar desde `*.DLT` |
| 8 | **Jackson 2 explícito** (`spring-boot-jackson2`) | Solo Jackson 3 (Boot 4 default) | Compatibilidad con `ObjectMapper` en outbox/listeners |
| 9 | **Topics con 1 partición** (dev) | Multi-partición | Evita asignación incorrecta con varios `@KafkaListener` en el mismo grupo |
| 10 | **groupId por tipo de listener** | Un solo `groupId` por servicio | Cada consumer group consume todas las particiones de su topic |
| 11 | **Sin visor Kafka en Compose** | Kafka UI / AKHQ | Alcance prueba técnica; inspección vía CLI (`kafka-console-consumer`) |
| 12 | **Proveedores simulados** | Integración real CARD/PSE/NEQUI | Enfoque en arquitectura, no en certificaciones de pasarelas |

## 7. Patrones de diseño aplicados

| Patrón | Ubicación |
|--------|-----------|
| Hexagonal (Ports & Adapters) | Los 3 microservicios |
| Saga (orquestación + compensación) | `orchestrator-service` |
| Transactional Outbox | Outbox + `OutboxRelayScheduler` en cada servicio |
| Adapter | `CardPaymentProviderAdapter`, `PsePaymentProviderAdapter`, `NequiPaymentProviderAdapter`, `WebhookClientAdapter` |
| Repository | `TransactionRepositoryAdapter`, repositorios JPA detrás de puertos |
| Anti-corruption layer | DTOs REST (`CreateTransactionRequest`) vs dominio (`CreateTransactionCommand`) |
| Shared kernel | Contratos `com.transaction.saga.*` |

## 8. Stack y versiones

| Componente | Versión |
|------------|---------|
| Java | 21 |
| Spring Boot | 4.0.6 |
| PostgreSQL | 16 |
| Apache Kafka | 3.9.0 |
| Flyway | (gestionado por Boot) |
| springdoc-openapi | 3.0.2 |
| Testcontainers | 1.21.0 |

## 9. Suposiciones y límites conocidos

- No hay autenticación OAuth2 en la API (entorno de evaluación).
- `redirect_url` y `expiration_time` se persisten; no hay job de expiración ni redirección activa.
- Trazas OTLP configuradas; exportación a Jaeger puede requerir ajuste fino del exporter en Boot 4.
- Duplicados concurrentes con el mismo `client_transaction_id`: mitigado con UK + check previo, pero existe ventana de carrera.
- No hay visor gráfico de Kafka en Docker (solo broker + CLI).

## 10. Ejecución de referencia

```bash
mvn clean verify
mvn clean package -DskipTests
docker compose up -d --build
```

- API: http://localhost:8090/swagger-ui/index.html
- Prometheus: http://localhost:8090/actuator/prometheus
- Jaeger: http://localhost:16686
