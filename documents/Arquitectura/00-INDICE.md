# Diagramas de arquitectura — IT-TEST-001

Índice de diagramas y modelos del sistema **pattern-saga-orchestration**.

| # | Documento | Diagramas incluidos |
|---|-----------|---------------------|
| 01 | [01-DIAGRAMAS-C4.md](01-DIAGRAMAS-C4.md) | Contexto, contenedores, componentes (orquestador) |
| 02 | [02-ARQUITECTURA-ALTO-NIVEL.md](02-ARQUITECTURA-ALTO-NIVEL.md) | Vista de alto nivel + descripción detallada |
| 03 | [03-DIAGRAMA-SECUENCIA.md](03-DIAGRAMA-SECUENCIA.md) | Saga completa (happy path + compensación) |
| 04 | [04-DIAGRAMA-CLASES.md](04-DIAGRAMA-CLASES.md) | Clases por microservicio |
| 05 | [05-DIAGRAMA-OBJETOS.md](05-DIAGRAMA-OBJETOS.md) | Objetos de ejemplo por microservicio |
| 06 | [06-DIAGRAMA-PROCESO.md](06-DIAGRAMA-PROCESO.md) | Proceso de negocio end-to-end |
| 07 | [07-DIAGRAMA-DESPLIEGUE.md](07-DIAGRAMA-DESPLIEGUE.md) | Despliegue Docker Compose |
| 08 | [08-MODELO-RELACIONAL-DICCIONARIO.md](08-MODELO-RELACIONAL-DICCIONARIO.md) | ER + diccionario de datos |
| 09 | [09-DIAGRAMA-ACTIVIDADES.md](09-DIAGRAMA-ACTIVIDADES.md) | Actividades por servicio |
| 10 | [10-CASOS-DE-USO.md](10-CASOS-DE-USO.md) | Casos de uso del sistema |
| 11 | [11-DIAGRAMA-ESTADOS.md](11-DIAGRAMA-ESTADOS.md) | Estados de transacción y mensajes |

## Convenciones

- Diagramas en **Mermaid** (renderizables en GitHub, GitLab, VS Code, Cursor).
- `saga_id` = `transaction_id` en el flujo actual (orquestación 1:1).
- Los participantes **payment** y **notification** no exponen API REST al cliente; solo consumen/producen Kafka.

## Documentación relacionada

- [../00-INDICE-DOCUMENTACION.md](../00-INDICE-DOCUMENTACION.md)
- [../01-CRITERIO-TECNICO-Y-ESTRUCTURA.md](../01-CRITERIO-TECNICO-Y-ESTRUCTURA.md)
