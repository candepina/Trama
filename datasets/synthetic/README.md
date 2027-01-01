# Dataset Sintético de Pruebas — Proyecto Trama

> **Aviso de privacidad:** Todos los documentos, CUITs, razones sociales, códigos de repuestos, SKUs internos, numeraciones, fechas y montos de esta carpeta son **100% ficticios e inventados desde cero**. No guardan relación con información privada ni comprobantes reales de **DisCor** ni con el directorio local `datasets/private/` (excluido por `.gitignore`).

---

## Propósito y relación con el roadmap

Este dataset controlado actúa como contrato ejecutable de pruebas para el MVP de **Trama** (caso de estudio **DisCor**, desarrollado junto al estudio **Eje Z**):

- **Issue #15 (este dataset):** 12 lotes JSON sintéticos que simulan la salida cruda de Gemini API (`DocumentoExtraido`) junto con su veredicto y hallazgos esperados (`expected.json`).
- **Issue #16 (motor determinístico):** alimentará directamente las pruebas unitarias e integrales de normalización, compuerta aritmética y cruce N:M en Java + `BigDecimal` sin depender de llamadas en vivo a Gemini API.
- **Issue #17 (PDFs sintéticos):** cada carpeta servirá como fuente exacta para renderizar los PDFs sintéticos equivalentes y validar el circuito visual de punta a punta.

---

## Estructura de carpetas

Cada escenario vive en su propia subcarpeta `datasets/synthetic/escenario-XX-.../` con:

- **Entradas crudas (`DocumentoExtraido`):** `factura.json`, `oc-01.json` (y `oc-02.json` en cruces N:M), más `remito-01.json` cuando corresponde. Cumplen al 100% el JSON Schema de [`docs/03-api-contract.md`](../../docs/03-api-contract.md) (`additionalProperties: false`).
- **Salida esperada (`expected.json`):** `veredicto_global`, `tipo_comprobante`, `metadatos_lote`, `cantidad_hallazgos` y `hallazgos[]` con los **10 atributos exactos** definidos en [`docs/02-domain-rules.md`](../../docs/02-domain-rules.md) y [`docs/04-architecture.md`](../../docs/04-architecture.md).

---

## Matriz de los 12 escenarios sintéticos

| # | Carpeta | Documentos incluidos | Rasgos estructurales y reglas que ejercita | `veredicto_global` esperado | Códigos de `hallazgos` esperados |
| --- | --- | --- | --- | --- | --- |
| **01** | `escenario-01-match-exacto` | `factura.json`, `oc-01.json`, `remito-01.json` | **Caso ideal de 3 vías:** formatos numéricos invertidos (AR `12.500,00` vs. ERP `12500.00`), fechas `DD/MM/YYYY` vs. `D/M/YYYY`, doble código (`sku_interno` ≠ `codigo_proveedor`), OC `Completada`, remito detallado `0001-00000051` completo. | `APROBADO_SIN_DISCREPANCIAS` | *(ninguno; `cantidad_remitos: 1`)* |
| **02** | `escenario-02-redondeo-y-flete-simbolico` | `factura.json`, `oc-01.json` | Cantidades con 6 decimales (`2,000000`), `[ART-201]` embebido en descripción (`codigo_proveedor: null`), redondeo de línea (`+0.02`), IVA por línea vs. global (`-0.01`), flete simbólico `0,01` ARS con unidad `Horas`. | `APROBADO_CON_TOLERANCIA` | `REDONDEO_TOLERADO` (x2), `FLETE_SIMBOLICO` |
| **03** | `escenario-03-desvio-precio-descuento` | `factura.json`, `oc-01.json` | Desvío porcentual consistente de `-24.00%` en 2 ítems (factura menor a OC; ambos netos sin IVA en Factura A entre Responsables Inscriptos, compatible con descuento comercial no cargado en OC o lista ERP desactualizada). | `NO_APROBADO` | `DESVIO_PRECIO` (x2) |
| **04** | `escenario-04-cruce-nm-complejo-y-flete-real` | `factura.json`, `oc-01.json`, `oc-02.json` | Cruce N:M de 2 vías contra 2 OCs del mismo proveedor: `oc-01` (`Completada` con `OC.cantidad_recibida = 0` ignorado por el motor), `oc-02` (`Parcialmente Recibida`) con `+1` unidad excedida contra `OC.cantidad` ordenada, `1` repuesto sin OC (`ART-499`) y cargo `FLETE` real `2500.00 > 1.00` ARS (no simbólico). | `NO_APROBADO` | `CANTIDAD_EXCEDIDA`, `ITEM_SIN_OC` (x2) |
| **05** | `escenario-05-multipagina-transporte-multiremito` | `factura.json`, `oc-01.json` | Factura de 2 hojas sin símbolo `$`, número separado por espacio (`0002 00000501`), fila `INFORMATIVA` de OC incrustada en tabla, arrastre `Transporte` (`SUBTOTAL_ARRASTRADO`) en pág. 2, 2 remitos referenciados y OC sin CUIT (`proveedor_validado_por_respaldo = true`). | `APROBADO_SIN_DISCREPANCIAS` | *(ninguno)* |
| **06** | `escenario-06-remito-faltante` | `factura.json`, `oc-01.json`, `remito-01.json` | Cruce de 3 vías: OC `Parcialmente Recibida` pide `5`, remito detallado registra `4` recibidas y factura cobra `5` al precio pactado. | `NO_APROBADO` | `FACTURADO_SIN_RECEPCION` |
| **07** | `escenario-07-facturacion-parcial-valida` | `factura.json`, `oc-01.json`, `remito-01.json` | Cruce de 3 vías: OC `Parcialmente Recibida` pide `5`, remito detallado entrega `3` y factura cobra `3` al precio pactado. | `APROBADO_CON_TOLERANCIA` | `FACTURACION_PARCIAL` |
| **08** | `escenario-08-inconsistencia-aritmetica-interna` | `factura.json`, `oc-01.json` | Error aritmético interno de línea (`+500.00` fuera de `±0.05` ARS); compuerta interna detiene el cruce contra OC. | `NO_APROBADO` | `EXTRACCION_INCONSISTENTE` |
| **09** | `escenario-09-precio-oc-ambiguo` | `factura.json`, `oc-01.json`, `oc-02.json` | 2 OCs del mismo proveedor con el mismo `codigo_proveedor` (`ART-901`) y distinto `precio_unitario` (`3000.00` vs. `3500.00`). | `NO_APROBADO` | `PRECIO_OC_AMBIGUO` |
| **10** | `escenario-10-remito-bultos-sin-detalle` | `factura.json`, `oc-01.json`, `remito-01.json` | Remito logístico solo con bultos, transporte y `Valor Declarado` en fila `INFORMATIVA` (sin `ITEM_REPUESTO`, `total = null`) + OC `Enviada` (`cantidad_recibida = 0` ignorado) + Factura coincidente. El remito no participa del cotejo físico por SKU y se valida 2 vías (`OC vs. Factura`). | `APROBADO_SIN_DISCREPANCIAS` | *(ninguno; `cantidad_remitos: 1`)* |
| **11** | `escenario-11-proveedor-distinto` | `factura.json`, `oc-01.json` | Factura A y OC con CUITs de proveedores diferentes; la validación de proveedor detiene el cruce de ítems. | `NO_APROBADO` | `PROVEEDOR_DISTINTO` |
| **12** | `escenario-12-match-exacto-2-vias` | `factura.json`, `oc-01.json` | **Happy path real de DisCor (2 vías):** OC en estado `Enviada` con `cantidad_recibida = "0"` en todos sus ítems (ignorado al auditar) + Factura A coincidente en códigos, cantidades ordenadas y precios unitarios, con `0` remitos. | `APROBADO_SIN_DISCREPANCIAS` | *(ninguno; `cantidad_remitos: 0`)* |

---

## Reglas operativas, formato y notas para el Issue #17

1. **Happy path real de 2 vías (`escenario-12`):** en DisCor, Trama se utiliza **antes** del recuento físico y de actualizar el ERP, y la mayoría de los proveedores no envía remito. Por eso, `OC.cantidad_recibida` se ignora al auditar: cuando una OC `Enviada` (con `cantidad_recibida = 0`) y una Factura A coinciden en ítems, cantidades ordenadas y precios unitarios sin remitos (`cantidad_remitos: 0`), el veredicto es **`APROBADO_SIN_DISCREPANCIAS`** (`cantidad_hallazgos: 0`, `hallazgos: []`). La distinción entre 2 vías y 3 vías queda trazada por `metadatos_lote.cantidad_remitos`.
2. **Remito logístico de bultos (`escenario-10`):** el esquema `DocumentoExtraido` se mantiene intacto (`additionalProperties: false`, `subtotal_neto = null`, `total = null`), preservando bultos, transporte y valor declarado en una fila `INFORMATIVA` sin filas `ITEM_REPUESTO`. Al no traer detalle por SKU, no asume `0` recibidas ni hace fallback a `OC.cantidad_recibida`; el motor evalúa 2 vías (`OC vs. Factura`) y, si coinciden, devuelve `APROBADO_SIN_DISCREPANCIAS` con `cantidad_remitos: 1` (sección 5.5 de [`docs/02-domain-rules.md`](../../docs/02-domain-rules.md)).
3. **Strings crudos (entrada) vs. decimales canónicos (`expected.json`):** siguiendo [`docs/03-api-contract.md`](../../docs/03-api-contract.md), todos los archivos de entrada (`factura.json`, `oc-*.json`, `remito-*.json`) conservan los valores como **`string` crudo literal del documento** (formato argentino en Factura A, punto decimal en OC, fechas mixtas `DD/MM/YYYY` y `D/M/YYYY`). En cambio, `expected.json` usa **strings decimales canónicos** con punto decimal y sin separador de miles ni `$`, respetando escala de hasta 6 decimales en `diferencia_absoluta` (`NUMERIC(19,6)`) y 2 decimales en `diferencia_porcentual` (`NUMERIC(10,2)`).
4. **Etiquetas de cabecera para PDFs sintéticos (Issue #17):** etiquetas visuales del ERP como `CTA_CTE_30_DIAS` o `RESPONSABLE_INSCRIPTO` **no** se incluyen en los JSON de entrada porque no forman parte de `DocumentoExtraido` ni se auditan en el motor; quedan reservadas para el layout visual de las plantillas PDF en el **Issue #17**.
5. **Formato de entrada en el MVP:** el MVP acepta **solo archivos PDF**; el soporte para hojas de cálculo `.xlsx` en OCs queda como mejora de Fase 2.
