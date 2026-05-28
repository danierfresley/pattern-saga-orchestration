# Estrategia y alcance de pruebas

## 1. Pirámide de pruebas del proyecto

```mermaid
pyramid
    title Pirámide de pruebas
    "E2E Saga (1)" : 5
    "Integración REST (1)" : 15
    "Unitarias (~7)" : 80
```

| Nivel | Cantidad aprox. | Objetivo |
|-------|-----------------|----------|
| **Unitarias** | 7 clases | Lógica de aplicación aislada (dobles en memoria) |
| **Integración** | 1 clase | API + Postgres sin flujo Kafka completo |
| **E2E Saga** | 1 clase | Flujo orquestador → Kafka → simuladores → estado `APPROVED` |

## 2. Qué valida el E2E

El test E2E **sí valida**:

- `POST /api/v1/transactions` con respuesta `000` y estado inicial `SENT_TO_PROVIDER`
- Persistencia Flyway + JPA en Postgres real (contenedor)
- **Transactional Outbox** y relay hacia Kafka
- Consumo/publicación real en topics `saga.payment.*` y `saga.notification.*`
- Handlers del orquestador: `HandlePaymentProcessedService`, efecto vía GET hasta `APPROVED`
- Correlación `transaction_id` en el flujo asíncrono
- Polling con **Awaitility** hasta estado terminal

El test E2E **no valida** (fuera de alcance):

- Despliegue de `payment-service` y `notification-service` como procesos separados
- Adaptadores reales CARD/PSE/NEQUI (`CardPaymentProviderAdapter`, etc.)
- HTTP real al `webhook_url` (el simulador de notificación omite la red)
- Compensación Saga (`COMPENSATING` → `COMPENSATED`) — no hay test E2E automatizado aún
- OpenTelemetry / Jaeger en test
- Carga, concurrencia o chaos testing

## 3. Enfoque «E2E en proceso»

```mermaid
flowchart TB
    subgraph JVM["Un solo Spring Boot Test"]
        ORCH[orchestrator-service completo]
        SIM_PAY[PaymentCommandE2ESimulator]
        SIM_NOT[NotificationCommandE2ESimulator]
    end

    subgraph Testcontainers
        PG[(PostgreSQL)]
        KF[(Kafka)]
    end

    ORCH --> PG
    ORCH --> KF
    SIM_PAY --> KF
    SIM_NOT --> KF
    KF --> ORCH
```

**Ventajas:**

- Ejecución rápida en CI sin `docker compose` de 6 servicios
- Reproducible en cualquier máquina con Docker
- Cubre el **contrato Kafka** y la lógica del orquestador

**Limitaciones:**

- No detecta errores de serialización entre JVMs distintas (mitigado por `shared-kernel`)
- No prueba Flyway de `payment_db` / `notification_db`

## 4. Perfil `e2e-test`

Archivo: `orchestrator-service/src/test/resources/application-e2e-test.yml`

| Propiedad | Valor | Efecto |
|-----------|-------|--------|
| `saga.outbox.relay-delay-ms` | `300` | Relay más rápido que prod (1000 ms) |
| `spring.kafka.listener.auto-startup` | `true` | Listeners activos (incl. simuladores) |

Los simuladores usan `@Profile("e2e-test")` y **no** se cargan en tests normales ni en producción.

## 5. Comparación: E2E automatizado vs Docker manual

| Criterio | E2E Testcontainers | `docker compose` + curl |
|----------|-------------------|-------------------------|
| Automatizado en CI | Sí | No (manual) |
| Microservicios reales | No (simuladores) | Sí |
| Kafka | Contenedor dedicado | Broker Compose |
| Webhook HTTP | Simulado | URL real (ej. httpbin) |
| Tiempo setup | ~30–60 s | Minutos (build imágenes) |
| Uso recomendado | Regresión en cada PR | Demo / validación pre-entrega |

## 6. Cobertura futura sugerida

| Caso | Prioridad |
|------|-----------|
| E2E compensación (webhook `delivered=false`) | Alta |
| E2E pago rechazado → `REJECTED` | Media |
| E2E duplicado `client_transaction_id` → `002` | Media |
| Testcontainers con 3 servicios (verdadero E2E distribuido) | Baja (complejidad CI) |
