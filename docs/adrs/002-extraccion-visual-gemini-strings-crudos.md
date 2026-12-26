# ADR-002: Extracción visual con Gemini API, esquema común y strings crudos

- **Estado:** Aceptado
- **Fecha:** 2026-12-26
- **Contexto relacionado:** [`docs/00-discovery.md`](../00-discovery.md), [`docs/02-domain-rules.md`](../02-domain-rules.md), [`docs/03-api-contract.md`](../03-api-contract.md)

## Contexto

El relevamiento de muestras reales censuradas en [`docs/00-discovery.md`](../00-discovery.md) reveló que la capa de texto embebida en PDFs de proveedores no es confiable: aparecen homóglifos no latinos, celdas de cantidad visualmente vacías, tablas multipágina con subtotales arrastrados (`Transporte`), filas informativas intercaladas y formatos numéricos invertidos entre Facturas A (`.` miles, `,` decimal) y OC exportadas del ERP (`.` decimal sin miles ni símbolo `$`). Además, conviven dos fechas de vencimiento distintas (`fecha_vencimiento_pago` y `fecha_vencimiento_cae`) en formatos mixtos.

## Decisión

Implementar la capa de extracción documental enviando las páginas de los PDFs de forma **visual** a **Gemini API** con salida estructurada compatible con `responseJsonSchema`, bajo estas reglas definidas en [`docs/03-api-contract.md`](../03-api-contract.md):
- Utilizar un **único JSON Schema base** (`DocumentoExtraido`) sin construcciones complejas (`oneOf`, `allOf` ni recursividad), parametrizado por `rol_documento` (`FACTURA_A`, `ORDEN_COMPRA`, `REMITO`) y apoyado en la matriz de nulabilidad por rol.
- Clasificar visualmente cada fila de tabla mediante el enum cerrado `tipo_fila_extraida` (`ITEM_REPUESTO`, `FLETE`, `SUBTOTAL_ARRASTRADO`, `INFORMATIVA`).
- Exigir que **importes, cantidades, alícuotas y fechas viajen como `string` crudo literal del documento** en la salida de Gemini, delegando a Java el parseo determinístico de separadores `.`/`,` a `BigDecimal` y de fechas mixtas a `ISO-8601`.

## Alternativas descartadas

- **Extracción de texto crudo del PDF (parsers de texto plano):** descartada porque falla ante homóglifos no latinos, pierde contexto visual de tablas multipágina y no distingue con fiabilidad filas informativas o de arrastre.
- **Pedirle a la IA que convierta formatos argentinos a número decimal JSON o a `ISO-8601`:** descartada por el riesgo de que el modelo confunda separadores de miles con decimales o invierta día y mes en fechas cortas (`dd/mm/yy`).
- **Mantener tres JSON Schemas totalmente separados en el MVP:** descartada en esta fase para evitar duplicar definiciones y DTOs cuando los tres roles comparten cabecera, proveedor e ítems.

## Consecuencias

### Positivas
- Lectura resiliente frente a capas de texto corruptas y heterogeneidad visual entre ERPs de distintos proveedores.
- Contrato interno único, predecible y sin conversiones numéricas implícitas hechas por el modelo.
- Limpieza posterior centralizada y testeable en Java (separadores decimales, extracción de códigos embebidos en descripciones y fechas ISO-8601).

### Costos / compromisos (*trade-offs*)
- Introduce costo por uso y latencia de una API externa, lo que obliga a utilizar respuestas simuladas (*mocks*) en la suite de pruebas automatizadas y definir timeouts/errores de integración (`502`/`504`).
- Genera dependencia de un proveedor de IA, mitigada mediante el contrato estable `DocumentoExtraido` y la compuerta aritmética previa definida en [ADR-003](./003-frontera-ia-vs-motor-deterministico.md).
