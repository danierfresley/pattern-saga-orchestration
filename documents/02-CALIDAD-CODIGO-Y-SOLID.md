# Calidad de código y principios SOLID

## 1. Estrategia de calidad

| Práctica | Herramienta / ubicación |
|----------|-------------------------|
| Compilación y tests | `mvn clean verify` |
| Análisis estático | SpotBugs (`mvn verify -Pquality`) |
| Cobertura mínima | JaCoCo agregado ≥ 40% líneas (`pom.xml` profile `quality`) |
| CI | `.github/workflows/ci.yml` — JDK 21, `mvn -B clean verify -Pquality` |
| Estilo | Convenciones Spring + paquetes hexagonales consistentes |
| Contratos API | springdoc + ejemplos por `response_code` |

### 1.1 Pirámide de pruebas

| Nivel | Ejemplos | Alcance |
|-------|----------|---------|
| **Unitario** | `CreateTransactionServiceTest`, `HandlePaymentProcessedServiceTest`, `CompensatePaymentServiceTest` | Lógica de aplicación con dobles en memoria |
| **Integración** | Tests con `@SpringBootTest` + Testcontainers Postgres | REST + JPA + Flyway |
| **E2E Saga** | `TransactionSagaE2EIntegrationTest` | Postgres + Kafka (Testcontainers), simuladores — ver [e2e/00-INDICE.md](e2e/00-INDICE.md) |

## 2. Convenciones de código

- **Java 21:** records para DTOs, comandos y eventos; `switch` expressions en `ResponseCode`.
- **Inmutabilidad en dominio:** `Transaction`, `Customer` como records o objetos sin setters públicos en dominio.
- **Sin lógica de negocio en controllers:** el controller delega al caso de uso y mapea DTOs.
- **Nombres explícitos:** `HandlePaymentProcessedService`, `OutboxSagaCommandPublisherAdapter`.
- **Configuración externalizada:** `application.yml` + `application-docker.yml` (perfil `docker` en Compose).

## 3. Principios SOLID en la solución

### 3.1 S — Single Responsibility Principle

Cada clase tiene una razón de cambio acotada:

| Clase | Responsabilidad única |
|-------|----------------------|
| `CreateTransactionService` | Crear transacción e iniciar Saga de pago |
| `HandlePaymentProcessedService` | Reaccionar al evento de pago procesado |
| `HandleNotificationDeliveredService` | Decidir compensación tras webhook |
| `CardPaymentProviderAdapter` | Simular proveedor CARD |
| `OutboxRelayScheduler` | Publicar mensajes pendientes del outbox |
| `TransactionExceptionHandler` | Traducir excepciones a `ApiResponse` HTTP |

### 3.2 O — Open/Closed Principle

**Extensión sin modificar código existente:**

- Nuevos métodos de pago: implementar `PaymentProviderPort` y registrar bean Spring (`CardPaymentProviderAdapter`, `PsePaymentProviderAdapter`, `NequiPaymentProviderAdapter`).
- `ProcessPaymentService` selecciona el proveedor con `stream().filter(PaymentProviderPort::supports)`.

```java
// payment-service — extensión por nuevo adaptador, sin cambiar ProcessPaymentService
paymentProviders.stream()
    .filter(p -> p.supports(command.paymentMethodId()))
    .findFirst()
    .map(p -> p.process(request));
```

- Validaciones REST: anotaciones Bean Validation + validadores custom (`@SafeWebhookUrl`, `@FutureInstant`).

### 3.3 L — Liskov Substitution Principle

- Implementaciones de puertos son intercambiables en tiempo de ejecución vía inyección:
  - `TransactionRepository` ← `TransactionRepositoryAdapter`
  - `SagaCommandPublisherPort` ← `OutboxSagaCommandPublisherAdapter`
  - `PaymentProviderPort` ← adaptadores CARD/PSE/NEQUI
- Los adaptadores respetan el contrato del puerto (mismos tipos de retorno, sin efectos inesperados).

### 3.4 I — Interface Segregation Principle

Puertos **pequeños y específicos** en lugar de un “repositorio gigante”:

| Puerto | Métodos orientados a un caso de uso |
|--------|-------------------------------------|
| `CreateTransactionUseCase` | `execute(CreateTransactionCommand)` |
| `GetTransactionUseCase` | `findById(UUID)` |
| `SagaCommandPublisherPort` | `enqueueProcessPayment`, `enqueueNotifyWebhook`, `enqueueCompensatePayment` |
| `PaymentProviderPort` | `supports`, `process` |
| `ProcessedPaymentCommandRepositoryPort` | `existsByTransactionId` |

El dominio no depende de JPA, Kafka ni HTTP.

### 3.5 D — Dependency Inversion Principle

- **Capas altas** (`application`) dependen de **abstracciones** (`domain.port.*`).
- **Capas bajas** (`infrastructure`) implementan esas abstracciones.
- Spring inyecta adaptadores en servicios de aplicación por constructor.

```text
CreateTransactionService
    → TransactionRepository (puerto)
    → SagaCommandPublisherPort (puerto)
    → SupportedPaymentMethodPort (puerto)

TransactionRepositoryAdapter implements TransactionRepository
OutboxSagaCommandPublisherAdapter implements SagaCommandPublisherPort
```

## 4. Diseño de servicios (DDD táctico ligero)

| Concepto | Implementación |
|--------|----------------|
| **Agregado principal** | `Transaction` + `Customer` (orquestador) |
| **Estados** | `TransactionStatus` enum explícito |
| **Servicios de dominio/aplicación** | `*Service` en `application` |
| **Eventos de integración** | Records en `shared-kernel` (`PaymentProcessedEvent`, etc.) |
| **Anti-corruption** | Mappers `TransactionPersistenceMapper`, DTOs REST |

No se usa anémico puro: el enum de estados y las reglas de transición viven en servicios de aplicación con conocimiento del flujo Saga.

## 5. Métricas de mantenibilidad

### 5.1 Acoplamiento controlado

- Comunicación **solo por contratos** Kafka (`shared-kernel`) entre servicios.
- Bases de datos **por servicio** (`orchestrator_db`, `payment_db`, `notification_db`).

### 5.2 Complejidad ciclomática

- Flujos largos divididos en handlers por evento: `HandlePaymentProcessedService`, `HandleNotificationDeliveredService`, `HandlePaymentCompensatedService`.
- Evita un único “god service” para toda la Saga.

### 5.3 Deuda técnica documentada

| Ítem | Estado |
|------|--------|
| Autenticación API | Pendiente (producción) |
| Visor Kafka UI | No incluido |
| Export OTLP → Jaeger | Configurado; validar en runtime |
| Particiones Kafka > 1 en producción | Requiere `concurrency` o groupId por topic |

## 6. Checklist de revisión de código (PR)

- [ ] Lógica de negocio en `application` / `domain`, no en controllers o entities JPA
- [ ] Nuevo endpoint documentado en OpenAPI
- [ ] Migración Flyway si cambia esquema
- [ ] Test unitario del caso de uso
- [ ] Contrato Kafka en `shared-kernel` si hay mensaje nuevo
- [ ] Idempotencia en consumidor Kafka
- [ ] `mvn verify -Pquality` en verde
