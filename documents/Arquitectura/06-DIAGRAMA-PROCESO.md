# Diagrama de proceso

Modelo del **proceso de negocio** de extremo a extremo: desde la solicitud del comercio hasta el cierre (éxito, rechazo o compensación).

---

## 1. Proceso principal (BPMN simplificado)

```mermaid
flowchart TB
    Start([Inicio: Comercio inicia pago]) --> A[Recibir solicitud REST]
    A --> B{Validar datos}
    B -->|Inválido| E1[Responder 001]
    E1 --> End1([Fin error])

    B -->|Válido| C{client_transaction_id único?}
    C -->|No| E2[Responder 002]
    E2 --> End1

    C -->|Sí| D{Método pago soportado?}
    D -->|No| E3[Responder 003]
    E3 --> End1

    D -->|Sí| F[Persistir transacción RECEIVED]
    F --> G[Encolar comando pago - outbox]
    G --> H[Estado SENT_TO_PROVIDER]
    H --> I[Responder 000 al cliente]

    I --> J[Publicar a Kafka]
    J --> K[Procesar pago - payment-service]

    K --> L{Pago aprobado?}
    L -->|No| M[Estado REJECTED]
    M --> End2([Fin: rechazado])

    L -->|Sí| N[Estado APPROVED]
    N --> O[Encolar notificación webhook]
    O --> P[POST webhook - notification-service]
    P --> Q{Webhook OK?}

    Q -->|Sí| End3([Fin: APPROVED])
    Q -->|No| R[Estado COMPENSATING]
    R --> S[Compensar pago]
    S --> T[Estado COMPENSATED]
    T --> End4([Fin: compensado])
```

---

## 2. Subproceso: publicación Outbox

```mermaid
flowchart LR
    A[Commit TX BD] --> B{outbox sin publicar?}
    B -->|Sí| C[Scheduler relay]
    C --> D[Produce Kafka]
    D --> E[Marcar published_at]
    B -->|No| F[Esperar siguiente ciclo]
    F --> C
```

| Paso | Responsable | SLA típico |
|------|-------------|------------|
| Commit | Servicio aplicación | < 100 ms |
| Relay | `OutboxRelayScheduler` | ~1 s (`relay-delay-ms`) |
| Produce | Kafka producer | < 50 ms |

---

## 3. Subproceso: consumo Kafka con resiliencia

```mermaid
flowchart TD
    A[Mensaje recibido] --> B[Deserializar JSON]
    B --> C{Idempotencia OK?}
    C -->|Ya procesado| Z[Ack sin efecto]
    C -->|Nuevo| D[Ejecutar lógica]
    D --> E{Éxito?}
    E -->|Sí| F[Commit offset]
    E -->|No| G[Reintento 1..3]
    G --> H{Agotados?}
    H -->|No| D
    H -->|Sí| I[Publicar a DLT]
    I --> F
```

---

## 4. Proceso de consulta (cliente)

```mermaid
flowchart LR
    A[GET /transactions/id] --> B{Existe?}
    B -->|No| C[005 404]
    B -->|Sí| D[000 + data.status]
    D --> E{Estado terminal?}
    E -->|No| F[Cliente reintenta polling]
    F --> A
    E -->|Sí| G[Fin integración]
```

**Estados terminales:** `APPROVED`, `REJECTED`, `COMPENSATED`, `FAILED`.

---

## 5. Roles del proceso (swimlanes)

```mermaid
flowchart TB
    subgraph Comercio
        M1[Solicitar pago]
        M2[Consultar estado]
    end

    subgraph Orquestador
        O1[Validar y persistir]
        O2[Coordinar Saga]
    end

    subgraph Payment
        P1[Ejecutar proveedor]
        P2[Compensar si aplica]
    end

    subgraph Notification
        N1[Entregar webhook]
    end

  M1 --> O1 --> O2 --> P1 --> O2 --> N1 --> M2
  O2 --> P2
```

---

## 6. Descripción narrativa del proceso

1. **Inicio:** el comercio envía los datos del pagador y del medio de pago.
2. **Validación:** reglas de formato y negocio en el orquestador (fail-fast).
3. **Registro:** la transacción queda almacenada **antes** de contactar al proveedor.
4. **Desacople:** el comando de pago viaja por Kafka; la API responde de inmediato.
5. **Ejecución:** payment-service selecciona adaptador por `payment_method_id`.
6. **Consolidación:** el orquestador actualiza el estado según el evento de pago.
7. **Notificación:** si hubo aprobación, se intenta el webhook del comercio.
8. **Cierre o compensación:** éxito mantiene `APPROVED`; fallo de webhook dispara reverso simulado.
9. **Consulta:** el comercio usa GET hasta observar un estado terminal.
