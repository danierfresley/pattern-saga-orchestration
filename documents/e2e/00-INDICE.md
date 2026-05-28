# Documentación de pruebas E2E

Guía de pruebas de extremo a extremo del flujo **Saga orquestada** (IT-TEST-001).

| Documento | Contenido |
|-----------|-----------|
| [01-ESTRATEGIA-Y-ALCANCE.md](01-ESTRATEGIA-Y-ALCANCE.md) | Pirámide de pruebas, alcance E2E vs integración vs unitarias |
| [02-TRANSACTION-SAGA-E2E.md](02-TRANSACTION-SAGA-E2E.md) | `TransactionSagaE2EIntegrationTest` — flujo, assertions, configuración |
| [03-SIMULADORES-PARTICIPANTES.md](03-SIMULADORES-PARTICIPANTES.md) | `PaymentCommandE2ESimulator`, `NotificationCommandE2ESimulator` |
| [04-EJECUCION-Y-CI.md](04-EJECUCION-Y-CI.md) | Cómo ejecutar localmente, requisitos Docker, CI |
| [05-DIAGRAMAS-FLUJO-E2E.md](05-DIAGRAMAS-FLUJO-E2E.md) | Secuencia y arquitectura del entorno de prueba |

## Resumen ejecutivo

| Aspecto | Valor |
|---------|-------|
| **Clase principal** | `TransactionSagaE2EIntegrationTest` |
| **Módulo** | `orchestrator-service` |
| **Infraestructura** | Testcontainers: PostgreSQL 16 + Kafka 3.9 |
| **Participantes** | Simulados **en el mismo JVM** (perfil `e2e-test`) |
| **Duración típica** | &lt; 60 s (timeout Awaitility 45 s) |
| **Requisito** | Docker en ejecución (`disabledWithoutDocker = true`) |

## Relación con otras pruebas

| Tipo | Clase | Kafka real | Saga completa |
|------|-------|:----------:|:-------------:|
| Unitaria | `*ServiceTest` | No | No |
| Integración REST | `TransactionControllerIntegrationTest` | No (listeners off) | Parcial |
| **E2E Saga** | `TransactionSagaE2EIntegrationTest` | **Sí** | **Sí** |
| Manual Docker | `docker compose` + curl | Sí | Sí (3 microservicios reales) |

## Documentación relacionada

- [../Arquitectura/03-DIAGRAMA-SECUENCIA.md](../Arquitectura/03-DIAGRAMA-SECUENCIA.md)
- [../02-CALIDAD-CODIGO-Y-SOLID.md](../02-CALIDAD-CODIGO-Y-SOLID.md)
