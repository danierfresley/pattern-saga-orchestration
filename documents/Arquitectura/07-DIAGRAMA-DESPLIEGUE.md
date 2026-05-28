# Diagrama de despliegue

Vista de **infraestructura** según `docker-compose.yml` (entorno local / demo).

---

## 1. Diagrama de despliegue (UML / Mermaid)

```mermaid
flowchart TB
    subgraph Host["Máquina desarrollador / servidor"]
        subgraph DockerNetwork["red: pattern-saga-orchestration_default"]
            subgraph Infra
                PG[(postgres:16-alpine<br/>transaction-postgres<br/>:5433→5432)]
                KF[(apache/kafka:3.9<br/>transaction-kafka<br/>:9092)]
                JG[jaeger all-in-one<br/>transaction-jaeger<br/>:16686, :4318]
            end

            subgraph Apps
                ORCH[orchestrator-service<br/>JAR Java 21<br/>:8090]
                PAY[payment-service<br/>JAR Java 21<br/>:8082]
                NOT[notification-service<br/>JAR Java 21<br/>:8083]
            end

            ORCH --> PG
            PAY --> PG
            NOT --> PG
            ORCH --> KF
            PAY --> KF
            NOT --> KF
            ORCH -.OTLP.-> JG
            PAY -.OTLP.-> JG
            NOT -.OTLP.-> JG
        end

        DEV[Navegador / curl<br/>localhost]
        DEV --> ORCH
        DEV --> JG
    end

    EXT[Webhook externo<br/>Internet]
    NOT --> EXT
```

---

## 2. Tabla de nodos

| Nodo / contenedor | Imagen / artefacto | Puertos host | Variables clave |
|-------------------|-------------------|--------------|-----------------|
| `transaction-postgres` | `postgres:16-alpine` | 5433 | `POSTGRES_USER=app` |
| `transaction-kafka` | `apache/kafka:3.9.0` | 9092 | KRaft single node |
| `transaction-jaeger` | `jaegertracing/all-in-one` | 16686, 4318 | — |
| `transaction-orchestrator` | Build `orchestrator-service/Dockerfile` | 8090 | `DB_NAME=orchestrator_db`, `KAFKA_BOOTSTRAP=kafka:9092` |
| `transaction-payment` | Build `payment-service/Dockerfile` | 8082 | `DB_NAME=payment_db` |
| `transaction-notification` | Build `notification-service/Dockerfile` | 8083 | `DB_NAME=notification_db` |

---

## 3. Bases de datos lógicas

```mermaid
erDiagram
    POSTGRES_INSTANCE ||--o{ orchestrator_db : contiene
    POSTGRES_INSTANCE ||--o{ payment_db : contiene
    POSTGRES_INSTANCE ||--o{ notification_db : contiene

    POSTGRES_INSTANCE {
        string host postgres
        int port 5432
    }
```

Inicialización: `docker/postgres/init-databases.sql` crea las tres bases al primer arranque.

---

## 4. Dependencias de arranque

```mermaid
flowchart LR
    PG[postgres healthy] --> ORCH
    PG --> PAY
    PG --> NOT
    KF[kafka healthy] --> ORCH
    KF --> PAY
    KF --> NOT
    JG[jaeger] -.opcional.-> ORCH
```

`depends_on` con `condition: service_healthy` para Postgres y Kafka.

---

## 5. Despliegue de artefactos

```mermaid
flowchart LR
    subgraph Build
        MVN[mvn package] --> JAR1[orchestrator-service.jar]
        MVN --> JAR2[payment-service.jar]
        MVN --> JAR3[notification-service.jar]
    end

    subgraph Docker
        JAR1 --> IMG1[Imagen orchestrator]
        JAR2 --> IMG2[Imagen payment]
        JAR3 --> IMG3[Imagen notification]
    end

    IMG1 --> RUN[docker compose up]
    IMG2 --> RUN
    IMG3 --> RUN
```

**Dockerfile:** `eclipse-temurin:21-jre` + `java -jar app.jar`.

---

## 6. Producción (referencia — no implementado)

| Componente | Sugerencia producción |
|------------|----------------------|
| Apps | Kubernetes Deployment (3 replicas orquestador) |
| Kafka | Cluster gestionado (MSK, Confluent) |
| Postgres | RDS / Cloud SQL por servicio |
| Ingress | API Gateway + TLS |
| Secrets | Vault / K8s Secrets |
| Observabilidad | Grafana + Tempo + Loki |

---

## 7. Comandos de despliegue

```bash
mvn clean package -DskipTests
docker compose up -d --build
docker compose ps
```
