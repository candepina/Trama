# Registros de Decisiones de Arquitectura (ADRs) — Proyecto Trama

Un **ADR (*Architecture Decision Record*)** documenta una decisión técnica relevante junto con su contexto, las alternativas descartadas y las consecuencias aceptadas. Su objetivo es dejar trazabilidad explícita de *por qué* el sistema está diseñado de una determinada manera antes de escribir código.

### Política de inmutabilidad
Una vez que un ADR alcanza el estado **Aceptado**, **no se reescribe su historia**: si en el futuro una decisión cambia (por ejemplo, al incorporar Fase 2 o validar nuevas reglas con **DisCor**), el archivo original se actualiza únicamente en su metadato de estado a `Reemplazado por ADR-00Y` y se crea un nuevo ADR que documente la nueva decisión.

## Índice de ADRs

| ADR | Título | Estado | Fecha |
| --- | --- | --- | --- |
| [ADR-001](./001-stack-backend-y-bigdecimal.md) | Stack backend en Java + Spring Boot, PostgreSQL, Docker y aritmética con `BigDecimal` | Aceptado | 2026-12-26 |
| [ADR-002](./002-extraccion-visual-gemini-strings-crudos.md) | Extracción visual con Gemini API, esquema común y strings crudos | Aceptado | 2026-12-26 |
| [ADR-003](./003-frontera-ia-vs-motor-deterministico.md) | Frontera estricta entre extracción con IA y motor determinístico | Aceptado | 2026-12-26 |
| [ADR-004](./004-alcance-mvp-yagni-tipo-comprobante.md) | Alcance del MVP como *vertical slice*, criterio *YAGNI* y discriminador `tipo_comprobante` | Aceptado | 2026-12-26 |
| [ADR-005](./005-estrategia-datos-sinteticos-privacidad.md) | Estrategia de datos sintéticos controlados y protección de privacidad | Aceptado | 2026-12-26 |
