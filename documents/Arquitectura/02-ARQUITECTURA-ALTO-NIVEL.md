# Arquitectura de alto nivel

## 1. Vista general

El sistema implementa un **orquestador de transacciones de pago** desacoplado mediante **Saga orquestada** y **Apache Kafka**. La API REST vive en un único punto de entrada (`orchestrator-service`); el procesamiento de pago y la notificación webhook son pasos asíncronos ejecutados por microservicios especializados.

```mermaid
flowchart TB
    subgraph Externos
        C[Cliente HTTP]
        WH[Webhook comercio]
    end

    subgraph Plataforma
        ORCH[orchestrator-service<br/>:8090]
        K[(Kafka)]
        PAY[payment-service]
        NOT[notification-service]
        PG[(PostgreSQL x3)]
        J[Jaeger / Prometheus]
    end

    C -->|POST GET| ORCH
    ORCH <--> PG
    ORCH <-->|comandos eventos| K
    K <--> PAY
    K <--> NOT
    PAY --> PG
    NOT --> PG
    NOT -->|HTTP POST| WH
    ORCH -.-> J
    PAY -.-> J
    NOT -.-> J
```

## 2. Descripción detallada por capa

### 2.1 Capa de exposición (API)

| Aspecto | Detalle |
|---------|---------|
| **Protocolo** | HTTPS/HTTP, JSON `snake_case` |
| **Versión** | `/api/v1/transactions` |
| **Operaciones** | Crear transacción, consultar por `transaction_id` |
| **Contrato de respuesta** | `response_code`, `message`, `data` (IT-TEST-001) |
| **Documentación** | Swagger UI en `:8090/swagger-ui` |

El cliente **no** invoca directamente a payment ni notification. Toda interacción síncrona es con el orquestador.

### 2.2 Capa de orquestación (Saga)

El orquestador es el **único coordinador** del flujo:

1. Valida y persiste la transacción (**antes** del proveedor de pago).
2. Publica comandos (`ProcessPaymentCommand`, `NotifyWebhookCommand`, `CompensatePaymentCommand`).
3. Consume eventos (`PaymentProcessedEvent`, `NotificationDeliveredEvent`, `PaymentCompensatedEvent`).
4. Actualiza el estado agregado `Transaction` y métricas de negocio.

**Patrón:** Saga orquestada (no coreografía pura), porque el estado autoritativo y las transiciones residen en `orchestrator_db`.

### 2.3 Capa de mensajería (Kafka)

| Rol | Descripción |
|-----|-------------|
| **Bus de integración** | Desacopla tiempos de respuesta entre servicios |
| **Contratos** | Records en `shared-kernel` (comandos/eventos) |
| **Resiliencia** | Reintentos + DLT `{topic}.DLT` |
| **Correlación** | Headers `saga-id`, `transaction-id` + MDC en logs |

Topics principales: `saga.payment.*`, `saga.notification.*`, `saga.payment.compensate.*`.

### 2.4 Capa de participantes

| Servicio | Responsabilidad | Persistencia |
|----------|-----------------|--------------|
| **payment-service** | Ejecutar adaptador CARD/PSE/NEQUI; compensar pago | `payment_db`: outbox, idempotencia |
| **notification-service** | POST al `webhook_url`; reportar entrega | `notification_db`: outbox, idempotencia |

Ambos son **stateless** respecto al negocio de la transacción: no almacenan el agregado completo, solo evidencia de procesamiento e outbox.

### 2.5 Capa de datos

- **Tres bases PostgreSQL** aisladas (una por microservicio).
- **Flyway** para migraciones versionadas.
- **Outbox table** en cada servicio que publica a Kafka (consistencia con transacción local).
- **Tablas de idempotencia** (`processed_*`) para consumidores.

### 2.6 Capa transversal (observabilidad)

| Capacidad | Implementación |
|-----------|----------------|
| Health | Spring Actuator |
| Métricas | Micrometer → `/actuator/prometheus` |
| Logs | Logback con `saga_id`, `transaction_id`, `trace_id` |
| Trazas | OpenTelemetry OTLP → Jaeger |

## 3. Principios arquitectónicos

```mermaid
mindmap
  root((Arquitectura))
    Desacoplamiento
      Kafka async
      DB per service
    Consistencia
      Outbox pattern
      Saga compensación
    Calidad
      Hexagonal
      Tests E2E
    Seguridad
      Validación SSRF webhook
      Sin auth en demo
```

| Principio | Aplicación |
|-----------|------------|
| **Single writer** | Solo el orquestador muta el estado de negocio de la transacción |
| **Fail-fast** | Método de pago inválido → `003` antes de Kafka |
| **Idempotencia** | Reentregas Kafka no duplican efectos |
| **Consistencia eventual** | Cliente hace polling GET hasta estado terminal |

## 4. Flujos de datos (resumen)

```mermaid
flowchart LR
    subgraph Síncrono
        A[POST /transactions] --> B[(orchestrator_db)]
        B --> C[Respuesta SENT_TO_PROVIDER]
    end

    subgraph Asíncrono
        B --> D[outbox]
        D --> E[Kafka]
        E --> F[payment]
        F --> G[evento pago]
        G --> B
        B --> H[notificación]
        H --> I[webhook]
    end
```

## 5. Límites del sistema

| Dentro del alcance | Fuera del alcance |
|--------------------|-------------------|
| Orquestación Saga + compensación webhook | Autenticación OAuth2 |
| Simulación proveedores | Pasarelas reales certificadas |
| Docker Compose local | Kubernetes / CD |
| Inspección Kafka vía CLI | Kafka UI embebido |
| Expiración persistida | Job de expiración automática |

## 6. Calidad y evolución

- **Evolución de contratos:** cambios en `shared-kernel` + versionado de topics si fuera necesario.
- **Escalado:** réplicas horizontales de consumidores Kafka con `groupId` por tipo de listener.
- **Referencia de código:** [../05-MAPA-CODIGO-BASE.md](../05-MAPA-CODIGO-BASE.md)
