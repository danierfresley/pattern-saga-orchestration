# Índice de documentación técnica

Documentación del proyecto **pattern-saga-orchestration** (prueba técnica IT-TEST-001).

| Documento | Contenido |
|-----------|-----------|
| [01-CRITERIO-TECNICO-Y-ESTRUCTURA.md](01-CRITERIO-TECNICO-Y-ESTRUCTURA.md) | Criterio técnico, arquitectura, estructura del monorepo, decisiones y patrones |
| [02-CALIDAD-CODIGO-Y-SOLID.md](02-CALIDAD-CODIGO-Y-SOLID.md) | Calidad de código, pruebas, CI, principios SOLID y diseño de servicios |
| [03-API-SWAGGER-Y-CONTRATOS.md](03-API-SWAGGER-Y-CONTRATOS.md) | API REST, OpenAPI/Swagger, códigos de respuesta y contratos Kafka |
| [04-VALIDACIONES-ERRORES-NO-FUNCIONALES.md](04-VALIDACIONES-ERRORES-NO-FUNCIONALES.md) | Validaciones, manejo de errores, seguridad, observabilidad y NFR |
| [05-MAPA-CODIGO-BASE.md](05-MAPA-CODIGO-BASE.md) | Mapa del código fuente por módulo, paquetes y archivos clave |
| [Arquitectura/00-INDICE.md](Arquitectura/00-INDICE.md) | **Diagramas:** C4, secuencia, clases, objetos, despliegue, ER, actividades, casos de uso, estados |
| [e2e/00-INDICE.md](e2e/00-INDICE.md) | **Pruebas E2E:** estrategia, `TransactionSagaE2EIntegrationTest`, simuladores, CI |
| [EVALUACION-SENIOR-BACKEND.md](EVALUACION-SENIOR-BACKEND.md) | Matriz de evaluación frente a criterios Senior Backend |

## Lectura recomendada

1. **Revisores / evaluadores:** 01 → 03 → [EVALUACION-SENIOR-BACKEND.md](EVALUACION-SENIOR-BACKEND.md)
2. **Desarrolladores nuevos:** 05 → 01 → 02
3. **Integración API:** 03 → 04

## Stack resumido

- Java 21 · Spring Boot 4.0.6 · Maven (monorepo)
- PostgreSQL 16 · Flyway
- Apache Kafka 3.9 · Saga orquestada · Outbox · DLT
- Micrometer · Prometheus · OpenTelemetry (OTLP) · Jaeger
- Docker Compose · GitHub Actions
