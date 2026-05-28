# Simuladores de participantes E2E

En el perfil `e2e-test`, los microservicios **payment** y **notification** no se levantan como procesos independientes. En su lugar, componentes Spring dentro del JVM de prueba consumen comandos Kafka y publican eventos de respuesta.

## 1. Motivación

| Alternativa | Pros | Contras |
|-------------|------|---------|
| Levantar 3 servicios en CI | Máximo realismo | Lento, frágil, complejo en GitHub Actions |
| **Simuladores in-process** | Rápido, estable, cubre orquestador + Kafka | No prueba código de payment/notification |
| Mocks sin Kafka | Muy rápido | No prueba outbox ni serialización |

La solución elegida equilibra **realismo del bus** con **velocidad de CI**.

## 2. PaymentCommandE2ESimulator

| Campo | Valor |
|-------|-------|
| **Clase** | `com.transaction.e2e.PaymentCommandE2ESimulator` |
| **Perfil** | `e2e-test` |
| **Topic entrada** | `saga.payment.commands` |
| **Consumer group** | `e2e-payment-simulator` |
| **Topic salida** | `saga.payment.events` |

### Comportamiento

```mermaid
flowchart LR
    A[Recibe ProcessPaymentCommand] --> B[Deserializa JSON]
    B --> C[Crea PaymentProcessedEvent]
    C --> D["approved = true"]
    C --> E["providerReference = E2E-REF"]
    E --> F[Publica a saga.payment.events]
```

```java
PaymentProcessedEvent event = new PaymentProcessedEvent(
    command.sagaId(),
    command.transactionId(),
    command.clientTransactionId(),
    true,           // siempre aprueba
    "E2E-REF",      // referencia fija
    null            // sin failureReason
);
```

| Aspecto | Valor |
|---------|-------|
| Idempotencia | No implementada en simulador (un solo mensaje por test) |
| Métodos de pago | Ignora `payment_method_id` — siempre aprueba |
| Compensación | No escucha `saga.payment.compensate.commands` |

## 3. NotificationCommandE2ESimulator

| Campo | Valor |
|-------|-------|
| **Clase** | `com.transaction.e2e.NotificationCommandE2ESimulator` |
| **Perfil** | `e2e-test` |
| **Topic entrada** | `saga.notification.commands` |
| **Consumer group** | `e2e-notification-simulator` |
| **Topic salida** | `saga.notification.events` |

### Comportamiento

```mermaid
flowchart LR
    A[Recibe NotifyWebhookCommand] --> B[Omite HTTP webhook]
    B --> C[NotificationDeliveredEvent]
    C --> D["delivered = true"]
    D --> E[Publica saga.notification.events]
```

```java
NotificationDeliveredEvent event = new NotificationDeliveredEvent(
    command.sagaId(),
    command.transactionId(),
    true,                      // webhook siempre exitoso
    "E2E webhook simulated"
);
```

**Importante:** no se ejecuta `DeliverWebhookService` ni `WebhookClientAdapter`. El E2E actual **no cubre** el escenario de compensación por webhook fallido.

## 4. Coexistencia con listeners del orquestador

En el mismo contexto Spring coexisten:

| Listener | groupId | Rol |
|----------|---------|-----|
| `PaymentProcessedEventListener` | `orchestrator-service-payment-events` | Actualiza transacción |
| `NotificationDeliveredEventListener` | `orchestrator-service-notification-events` | Cierra flujo / compensación |
| `PaymentCommandE2ESimulator` | `e2e-payment-simulator` | Simula payment-service |
| `NotificationCommandE2ESimulator` | `e2e-notification-simulator` | Simula notification-service |

Los `groupId` distintos evitan competencia por particiones entre simulador y orquestador en el **mismo** topic de comandos; cada uno consume su rol (simulador consume **commands**, orquestador consume **events**).

## 5. Serialización JSON

Los simuladores usan el `ObjectMapper` de Spring (Jackson 2 con `snake_case` en perfil de test).

El outbox del orquestador serializa comandos con las mismas convenciones → los simuladores deserializan correctamente `ProcessPaymentCommand` y `NotifyWebhookCommand`.

## 6. Extender simuladores para nuevos casos

### Simular pago rechazado

```java
// En PaymentCommandE2ESimulator — variante para test futuro
new PaymentProcessedEvent(..., false, null, "Simulated decline");
```

### Simular webhook fallido (compensación)

```java
// En NotificationCommandE2ESimulator
new NotificationDeliveredEvent(..., false, "Simulated timeout");
```

Requiere test E2E adicional que espere `COMPENSATED` y active `CompensatePaymentCommand` + simulador de compensación.

## 7. Diferencia con microservicios reales

| Capacidad | Simulador E2E | payment-service real |
|-----------|---------------|----------------------|
| Adaptadores CARD/PSE/NEQUI | No | Sí |
| Tabla `processed_payment_commands` | No | Sí |
| Outbox payment | No | Sí |
| Lógica `CompensatePaymentService` | No | Sí |

Por eso existen **tests unitarios** en `payment-service` (`ProcessPaymentServiceTest`, `CompensatePaymentServiceTest`).
