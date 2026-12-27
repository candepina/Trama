# ADR-004: Alcance del MVP como vertical slice, criterio YAGNI y discriminador tipo_comprobante

- **Estado:** Aceptado
- **Fecha:** 2026-12-26
- **Contexto relacionado:** [`docs/00-discovery.md`](../00-discovery.md), [`docs/01-prd.md`](../01-prd.md), [`docs/02-domain-rules.md`](../02-domain-rules.md), [`docs/03-api-contract.md`](../03-api-contract.md)

## Contexto

En la operación de **DisCor** existen distintos comprobantes (mercadería, servicios recurrentes, fletes independientes) y varias preguntas de negocio aún abiertas (políticas de descuento por proveedor, percepciones, compras en USD, criterios de aprobación ante descalces). Intentar resolver todas esas variantes desde el inicio retrasaría la entrega de una primera versión verificable y aumentaría el riesgo de diseñar sobre supuestos no confirmados.

## Decisión

Encarar el MVP (Fase 1) como un ***vertical slice* de punta a punta** bajo el criterio **YAGNI**:
- Soportar únicamente el circuito **`MERCADERIA_FACTURA_A`** (compras de repuestos a proveedores en `ARS` con IVA `21%`), con carga explícita y separada por rol (`factura`, `ordenes_compra`, `remitos` opcionales) sobre `/api/v1/auditorias`.
- Emitir un reporte puramente factual con 3 veredictos globales (`APROBADO_SIN_DISCREPANCIAS`, `APROBADO_CON_TOLERANCIA`, `NO_APROBADO`) y el desglose de los 10 atributos por hallazgo.
- Incluir desde el diseño inicial el discriminador conceptual `tipo_comprobante = MERCADERIA_FACTURA_A` para habilitar evolución futura sin implementar lógica de Fase 2 ahora.
- Dejar explícitamente en **Fase 2 / Backlog**: facturas de servicios recurrentes (ej. servidor/infraestructura), fletes independientes, comprobantes B/C, clasificación automática de archivos mezclados, evaluación de nivel de criticidad, resolución sugerida y *match score*.

## Alternativas descartadas

- **Construir desde el día 1 un motor genérico multi-comprobante y multi-impuesto:** descartado por multiplicar la complejidad sin evidencia ni muestras reales para esos otros flujos.
- **Inventar puntajes de criticidad, *match score* o fórmulas de descuento antes de validar con DisCor:** descartado porque introduciría juicios de negocio arbitrarios que podrían contradecir los criterios reales de aprobación.

## Consecuencias

### Positivas
- Reduce el riesgo de *scope creep* y acelera la llegada a una demo funcional punta a punta para validar reglas finas con DisCor.
- Mantiene el contrato `/api/v1` limpio y preparado para evolucionar de forma aditiva (sumando valores a `tipo_comprobante` o campos opcionales en `hallazgos[]` sin romper clientes existentes).

### Costos / compromisos (*trade-offs*)
- En la primera etapa cubre únicamente compras de repuestos con Factura A (`ARS`, IVA `21%`).
- Requiere que el usuario separe explícitamente los archivos por rol al subir un lote y tome la decisión operativa final a partir del desglose factual.
