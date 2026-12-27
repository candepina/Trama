# ADR-001: Stack backend en Java + Spring Boot, PostgreSQL, Docker y aritmética con BigDecimal

- **Estado:** Aceptado
- **Fecha:** 2026-12-26
- **Contexto relacionado:** [`docs/00-discovery.md`](../00-discovery.md), [`docs/01-prd.md`](../01-prd.md), [`docs/02-domain-rules.md`](../02-domain-rules.md)

## Contexto

**Trama** audita comprobantes comerciales de compra para el caso de estudio real **DisCor** (junto al estudio **Eje Z**), evaluando precios unitarios, subtotales, IVA (`21%`) y totales donde redondeos de centavos (por ejemplo, `±$ 0,02` o `-$ 0,01`) separan un lote tolerable de una inconsistencia real. Además, cada auditoría debe persistirse con su veredicto global, documentos procesados y hallazgos estructurados para consulta posterior, ejecutándose de forma reproducible en entorno local.

## Decisión

Adoptar como stack principal del backend:
- **Java + Spring Boot** para exponer la API REST (`/api/v1/auditorias`), orquestar la extracción y ejecutar el motor de conciliación.
- **PostgreSQL** como base de datos relacional principal para persistir auditorías, metadatos de lote, documentos procesados y hallazgos.
- **Docker** para levantar de forma reproducible el entorno local (aplicación y base de datos).
- **`BigDecimal`** de manera obligatoria y exclusiva para toda aritmética monetaria y de cantidades: escala `2` con `RoundingMode.HALF_UP` para importes totales y subtotales finales, preservando hasta `6` decimales en cantidades o precios unitarios durante cálculos intermedios. Queda **prohibido** usar `float` o `double` en lógica financiera o de conciliación.

## Alternativas descartadas

- **Usar `float` o `double`:** descartado por errores inherentes de representación binaria en punto flotante, incompatibles con tolerancias exactas de centavos (`±$ 0,05`) y controles fiscales.
- **Scripts sueltos sin tipado fuerte ni persistencia relacional:** descartado porque dificultan sostener un contrato HTTP versionado, trazabilidad histórica y una suite de pruebas robusta.
- **Base de datos no relacional como almacenamiento principal:** descartada porque las auditorías de Trama presentan una estructura estable y relacional (lote → documentos procesados → hallazgos y control de duplicados) bien servida por PostgreSQL.

## Consecuencias

### Positivas
- Precisión monetaria exacta y cero errores por punto flotante en validaciones internas y cruces N:M.
- Trazabilidad relacional clara, migraciones ordenadas y consultas paginadas simples sobre histórico de auditorías.
- Entorno local reproducible con Docker y alineado con el stack definido para el proyecto.

### Costos / compromisos (*trade-offs*)
- Mayor estructura inicial y verbosidad de código en comparación con un prototipo en script.
- Exige disciplina explícita al definir escalas y `RoundingMode.HALF_UP` en divisiones y redondeos con `BigDecimal` (por ejemplo, al calcular variaciones porcentuales) para evitar excepciones aritméticas.
