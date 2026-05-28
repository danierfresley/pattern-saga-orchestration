# Ejecución local y CI

## 1. Requisitos previos

| Requisito | Versión / nota |
|-----------|----------------|
| **JDK** | 21 |
| **Maven** | 3.9+ |
| **Docker** | En ejecución (daemon activo) |
| **RAM libre** | ~2 GB para Postgres + Kafka Testcontainers |

Sin Docker, el test se **omite** (`@Testcontainers(disabledWithoutDocker = true)`).

## 2. Ejecutar solo el E2E

```bash
cd /ruta/pattern-saga-orchestration

# Solo la clase E2E del orquestador
mvn -pl orchestrator-service -am test \
  -Dtest=TransactionSagaE2EIntegrationTest

# Con logs del relay/outbox
mvn -pl orchestrator-service -am test \
  -Dtest=TransactionSagaE2EIntegrationTest \
  -Dspring-boot.run.profiles=e2e-test
```

### Ejecutar desde el IDE

1. Abrir `TransactionSagaE2EIntegrationTest.java`
2. Run test con **Docker activo**
3. Perfil `e2e-test` se activa por `@ActiveProfiles`

IntelliJ / VS Code: asegurar que el runner use Maven o delegue a Spring Boot con Testcontainers.

## 3. Ejecutar suite completa (recomendado)

```bash
mvn clean verify
```

Incluye:

- Tests unitarios (todos los módulos)
- `TransactionControllerIntegrationTest` (Postgres TC)
- `TransactionSagaE2EIntegrationTest` (Postgres + Kafka TC)

### Con calidad (CI local)

```bash
mvn clean verify -Pquality
```

Añade SpotBugs y umbral JaCoCo ≥ 40% agregado.

## 4. Integración continua (GitHub Actions)

Archivo: `.github/workflows/ci.yml`

```yaml
run: mvn -B clean verify -Pquality
```

| Paso | Acción |
|------|--------|
| Runner | `ubuntu-latest` |
| JDK | 21 Temurin |
| Docker | Disponible en runner → E2E **sí ejecuta** |
| Comando | `mvn -B clean verify -Pquality` |

El E2E forma parte del gate de cada PR/push a `main`/`master`.

## 5. Tiempos esperados

| Fase | Duración típica |
|------|-----------------|
| Pull imágenes TC (primera vez) | 1–3 min |
| Arranque Postgres + Kafka | 10–30 s |
| Test `createTransaction_completesSagaToApproved` | 5–20 s |
| `mvn verify` completo monorepo | 1–3 min |

## 6. Salida exitosa

```
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
--- in com.transaction.e2e.TransactionSagaE2EIntegrationTest
```

Si aparece `Skipped: 1` → Docker no disponible.

## 7. E2E manual con Docker Compose (complementario)

No sustituye el test automatizado; valida los **3 microservicios reales**.

```bash
mvn clean package -DskipTests
docker compose up -d --build

CLIENT_ID="manual-$(date +%s)"
curl -s -X POST http://localhost:8090/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d "{\"client_transaction_id\":\"${CLIENT_ID}\",\"amount_cents\":50000,\"currency\":\"COP\",\"country\":\"CO\",\"payment_method_id\":\"CARD\",\"webhook_url\":\"https://httpbin.org/post\",\"redirect_url\":\"https://example.com/return\",\"customer\":{\"document_type\":\"CC\",\"document_number\":\"1098765432\",\"country_calling_code\":\"+57\",\"phone_number\":\"3015558899\",\"email\":\"test@example.com\",\"first_name\":\"Juan\",\"first_surname\":\"Perez\"}}"

# Polling manual
curl -s http://localhost:8090/api/v1/transactions/{transaction_id}
```

Ver también: [../Arquitectura/07-DIAGRAMA-DESPLIEGUE.md](../Arquitectura/07-DIAGRAMA-DESPLIEGUE.md).

## 8. Variables y perfiles

| Perfil / archivo | Cuándo |
|------------------|--------|
| `application.yml` | Desarrollo local |
| `application-docker.yml` | `SPRING_PROFILES_ACTIVE=docker` en Compose |
| `application-e2e-test.yml` | Solo tests `@ActiveProfiles("e2e-test")` |

Propiedades E2E relevantes:

```yaml
saga:
  outbox:
    relay-delay-ms: 300   # más rápido que prod (1000)
```

## 9. Depuración

```bash
# Ver contenedores Testcontainers huérfanos
docker ps -a | grep testcontainers

# Limpiar
docker rm -f $(docker ps -aq --filter label=org.testcontainers=1) 2>/dev/null

# Test con debug remoto (IDE)
mvn -pl orchestrator-service test -Dtest=TransactionSagaE2EIntegrationTest \
  -Dmaven.surefire.debug
```

Logs útiles en fallo:

- `OutboxRelayScheduler` — publicación a Kafka
- `PaymentProcessedEventListener` — transición a APPROVED
- Excepciones de deserialización en simuladores
