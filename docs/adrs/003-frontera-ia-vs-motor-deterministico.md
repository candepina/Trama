# ADR-003: Frontera estricta entre extracción con IA y motor determinístico

- **Estado:** Aceptado
- **Fecha:** 2026-12-26
- **Contexto relacionado:** [`docs/01-prd.md`](../01-prd.md), [`docs/02-domain-rules.md`](../02-domain-rules.md), [`docs/03-api-contract.md`](../03-api-contract.md), [ADR-001](./001-stack-backend-y-bigdecimal.md), [ADR-002](./002-extraccion-visual-gemini-strings-crudos.md)

## Contexto

La auditoría de facturas de compra impacta directamente en decisiones de pago y reclamos a proveedores. Aunque un modelo multimodal es adecuado para leer visualmente documentos heterogéneos, los modelos de lenguaje no garantizan exactitud aritmética ni reproducibilidad absoluta al aplicar reglas de negocio, tolerancias de centavos (`±$ 0,05`), relaciones N:M entre múltiples OC y remitos o estados de cabecera engañosos.

## Decisión

Establecer una **frontera estricta e infranqueable** entre la capa de IA y el motor de dominio:
- **Responsabilidad única de Gemini API:** extraer datos visuales estructurados en `DocumentoExtraido` (incluyendo la etiqueta cruda `tipo_fila_extraida`). La IA nunca calcula subtotales, nunca evalúa tolerancias y nunca decide si un flete es simbólico ni emite veredictos.
- **Responsabilidad exclusiva de Java + `BigDecimal`:**
  1. Normalizar números, fechas, CUIT y `codigo_proveedor`.
  2. Ejecutar la compuerta aritmética interna ("aduana" previa) con parámetros externalizados (`tolerancia_redondeo_ars = 0.05`, `tope_flete_simbolico_ars = 1.00`, `alicuota_iva_soportada = 0.21`), clasificando `FLETE_SIMBOLICO` cuando `$ 0,00 < importe <= $ 1,00` e ignorando `SUBTOTAL_ARRASTRADO` e `INFORMATIVA`.
  3. Ejecutar el cruce N:M línea por línea (sin confiar en `estado_cabecera` de la OC) y emitir `hallazgos[]` junto con `veredicto_global`.
- **Freno ante extracción inconsistente:** si cualquier validación aritmética interna falla por encima de `±$ 0,05`, el motor emite `EXTRACCION_INCONSISTENTE`, **detiene el cruce contra OC/remitos** y persiste la auditoría devolviendo `201 Created` con `veredicto_global: NO_APROBADO`.

## Alternativas descartadas

- **Delegar la conciliación o el veredicto global a un prompt de LLM:** descartado por ser no determinístico, difícil de auditar ante un reclamo comercial y propenso a errores matemáticos o falsos positivos/negativos.
- **Rechazar `EXTRACCION_INCONSISTENTE` con un error HTTP sin persistir:** descartado porque quita trazabilidad histórica de qué comprobantes fallaron la compuerta interna.

## Consecuencias

### Positivas
- Determinismo estricto: ante los mismos datos extraídos y la misma configuración, el motor produce siempre el mismo veredicto y los mismos hallazgos.
- Cero alucinaciones matemáticas y defensa explícita contra errores de lectura visual antes de cruzar documentos.
- Alta testabilidad unitaria del motor de reglas sin invocar a Gemini API.

### Costos / compromisos (*trade-offs*)
- Exige diseñar, codificar y mantener explícitamente en Java cada regla de negocio, tolerancia y caso borde, en lugar de intentar cubrir variaciones de forma rápida mediante instrucciones en texto libre al LLM.
