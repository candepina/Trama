# Reglas de Dominio y Casos Borde — Proyecto Trama

> **Nota de contexto y privacidad:** Este documento especifica las reglas de negocio, validaciones aritméticas, códigos de hallazgo y casos borde para el motor de conciliación del MVP de **Trama** (caso de estudio real **DisCor**, desarrollado junto al estudio **Eje Z**). No contiene PII ni datos comerciales reales; todos los ejemplos y escenarios son genéricos o anonimizados.

---

## 1. Propósito, principios y enlace con otros documentos

El propósito de este documento es eliminar ambigüedades antes de implementar el motor en **Java + Spring Boot (`BigDecimal`)** y definir el contrato de API y esquemas de extracción.

- **Documentos previos de referencia:**
  - Relevamiento inicial y patrones anonimizados: [`docs/00-discovery.md`](./00-discovery.md)
  - Alcance de producto, historias y requerimientos: [`docs/01-prd.md`](./01-prd.md)
- **Especificación siguiente:** los contratos HTTP y esquemas JSON exactos se definirán en `docs/03-api-contract.md` (Issue #4) tomando como base los conceptos, estados y códigos aquí establecidos.

### Principios rectores
1. **Determinismo estricto:** ante los mismos datos estructurados de entrada y la misma configuración de parámetros, el motor debe producir siempre el **mismo veredicto y exactamente los mismos hallazgos**.
2. **Separación de responsabilidades (IA vs. Motor):** la API de Gemini cumple exclusivamente el rol de extracción visual estructurada; **Java + `BigDecimal` calcula, valida y decide siempre** (prohibido el uso de `float` o `double` en lógica monetaria o de cantidades).
3. **Extensibilidad con criterio *YAGNI*:** cada lote queda asociado al campo conceptual `tipo_comprobante = MERCADERIA_FACTURA_A`. El diseño contempla ese discriminador para futuros comprobantes (servicios, fletes independientes, facturas B/C) sin implementar lógica de Fase 2 en el MVP.
4. **Reporte puramente factual en el MVP:** el motor informa **hechos y diferencias exactas** (valores de cada documento, diferencia absoluta y variación porcentual cuando aplica). No calcula nivel de criticidad, resolución sugerida ni porcentaje de coincidencia (*match score*), que corresponden a Fase 2.

---

## 2. Parámetros configurables iniciales (no hardcodeados)

Los umbrales y constantes operativas deben externalizarse en configuración (por ejemplo, `application.yml`) para ajustarlos junto a DisCor sin modificar código ni recompilar lógica de dominio:

| Parámetro | Valor inicial | Interpretación operativa | Notas de uso |
| --- | --- | --- | --- |
| `tolerancia_redondeo_ars` | `0.05` | `±$ 0,05` | Absorbe redondeos inevitables de centavos en líneas, subtotales, IVA, totales y comparación de precio unitario. |
| `tope_flete_simbolico_ars` | `1.00` | `<= $ 1,00` | Monto máximo para clasificar un concepto de flete en factura como `FLETE_SIMBOLICO`. |
| `alicuota_iva_soportada` | `0.21` | `21%` | Única alícuota de IVA soportada en el MVP (`MERCADERIA_FACTURA_A`). |
| `escala_monetaria` | `2` | `2` decimales (`RoundingMode.HALF_UP`) | Redondeo para importes totales y subtotales. Durante cálculos intermedios se deben preservar hasta `6` decimales si aparecen en cantidades o precios unitarios. |
| `moneda_default` | `ARS` | Peso argentino (`$`) | Moneda asumida cuando una OC exportada del ERP no incluye símbolo ni código de moneda explícito. |

---

## 3. Reglas de normalización previa al cruce

Antes de ejecutar cualquier validación aritmética o cruce entre documentos, todos los datos extraídos deben pasar por una capa determinística de normalización:

### Números e importes
- **Facturas A (formato argentino):** punto (`.`) como separador de miles y coma (`,`) como separador decimal → convertir a `BigDecimal` eliminando separadores de miles y símbolos de moneda (`$`, espacios).
- **Órdenes de Compra del ERP:** punto (`.`) como separador decimal, sin separador de miles ni símbolo de moneda → convertir directamente a `BigDecimal`.
- **Base imponible en OC:** los precios unitarios provenientes de las OC se tratan siempre como **importes netos sin IVA** (compatibles con los precios unitarios netos de Factura A).
- **Precisión:** conservar la escala original (hasta `6` decimales) en `cantidad` y `precio_unitario` para multiplicaciones y comparaciones intermedias; aplicar escala `2` con `RoundingMode.HALF_UP` al redondear subtotales, IVA y totales.

### Fechas
- Unificar cualquier formato de entrada observado (`dd/mm/yy`, `d/m/yyyy`, `dd/mm/yyyy`) al estándar **ISO-8601 (`AAAA-MM-DD`)**.
- Mantener **siempre separados** los campos `fecha_vencimiento_pago` y `fecha_vencimiento_cae`; nunca sobreescribir ni inferir uno a partir del otro.

### Proveedor y código de ítem
- **`cuit` normalizado:** extraer únicamente dígitos (eliminar guiones, puntos y espacios; 11 dígitos en formato argentino).
- **`codigo_proveedor`:** tratarlo siempre como **string** (nunca numérico, para preservar ceros a la izquierda, guiones y caracteres alfanuméricos), aplicando `trim`, colapso de espacios redundantes y conversión a **mayúsculas**.
  - Si el documento embebe el código dentro de la descripción (por ejemplo, `[COD-01] Descripción...`), extraer el identificador limpio (`COD-01`) al campo `codigo_proveedor`.
- **Prohibición de cruce por descripción:** nunca cruzar ítems usando la descripción textual, ya que puede truncarse en las OC o repetirse entre códigos distintos.
- **Respaldo y limitaciones conocidas:**
  - Si una OC exportada no incluye CUIT, aplicar respaldo mediante **nombre de proveedor normalizado** (mayúsculas, sin tildes, sin signos de puntuación ni espacios múltiples) dejando traza informativa de que el cruce de proveedor se realizó por respaldo.
  - Si una OC contiene únicamente SKU interno de DisCor sin `codigo_proveedor`, queda contemplado como limitación conocida para validar y mapear con DisCor (en el MVP no se inventa correspondencia por texto).

### Unidades y moneda
- **Unidad de medida:** campo textual opcional (`Unidades`, `Horas` o ausente/`null`). Su ausencia o variación de etiqueta no bloquea cálculos ni cruces.
- **Moneda:** campo explícito en el modelo normalizado, asignando `moneda_default` (`ARS`) cuando la OC no la declara. En el MVP solo se opera en `ARS`; otras monedas (por ejemplo, `USD`) quedan fuera de alcance hasta validarse con DisCor.

---

## 4. Clasificación de filas y control aritmético interno ("aduana" previa)

Antes de cruzar una Factura A contra OC o remitos, el motor clasifica sus filas y verifica su coherencia aritmética interna para detectar errores de extracción visual.

### 4.1 Clasificación de filas detectadas en Factura A

| Tipo de fila | Criterio de identificación | ¿Suma en control interno? | ¿Cruza contra OC / Remito? | Observaciones |
| --- | --- | --- | --- | --- |
| `SUBTOTAL_ARRASTRADO` | Fila de arrastre multipágina (ej. `Transporte` al inicio de la página 2 o posteriores). | **No** | **No** | Se ignora por completo en sumas y cruces. |
| `INFORMATIVA` | Fila intercalada en la tabla sin importe facturable real (ej. referencia interna a una OC o texto aclaratorio). | **No** | **No** | No es ítem facturable; los datos útiles (como referencias a OC o múltiples remitos) pueden guardarse como metadatos del comprobante. |
| `FLETE_SIMBOLICO` | Concepto identificable como flete con importe neto positivo y hasta el tope ($ 0,00 < importe neto <= tope_flete_simbolico_ars, es decir, <= $ 1,00). | **Sí** | **No** | Suma al subtotal para que cierre la factura y registra el hallazgo tolerado `FLETE_SIMBOLICO`, sin exigir línea equivalente en OC. Si supera `tope_flete_simbolico_ars`, no se considera simbólico y entra como línea facturable sujeta a cruce (generando `ITEM_SIN_OC` si no figura en la OC). |
| `ITEM_REPUESTO` | Fila facturable normal de mercadería/repuesto. | **Sí** | **Sí** | Entra tanto en validación aritmética interna como en el cruce contra OC y remitos. |

### 4.2 Validación aritmética interna (compuerta previa al cruce)

Se evalúan las siguientes reglas sobre la Factura A normalizada (usando `tol = tolerancia_redondeo_ars = 0.05`):

1. **Verificación de impuestos soportados en el MVP:**
   - Si la factura declara una alícuota de IVA distinta de `alicuota_iva_soportada` (`21%`) o incluye percepciones / impuestos adicionales (`> 0`, ej. IIBB) no contemplados en el MVP → emitir **`IMPUESTO_NO_SOPORTADO_MVP`** (`NO_APROBADO`).
2. **Consistencia de cada línea facturable (`ITEM_REPUESTO` y `FLETE_SIMBOLICO`):**
   - Calcular `subtotal_esperado_linea = round_half_up_2(cantidad × precio_unitario)` (preservando precisión intermedia antes del redondeo final).
   - Condición válida: `|subtotal_linea - subtotal_esperado_linea| <= tol` (absorbe redondeos como `±$ 0,02`).
   - Si falta un operando indispensable y no puede verificarse la ecuación aritmética de la línea → falla la validación.
3. **Consistencia del subtotal neto:**
   - Calcular `suma_lineas = sum(subtotal_linea)` considerando **únicamente** filas `ITEM_REPUESTO` y `FLETE_SIMBOLICO` (excluyendo `SUBTOTAL_ARRASTRADO` e `INFORMATIVA`).
   - Condición válida: `|subtotal_neto - suma_lineas| <= tol`.
4. **Consistencia del IVA `21%`:**
   - Calcular dos referencias válidas de IVA:
     - **IVA global:** `iva_global = round_half_up_2(subtotal_neto × alicuota_iva_soportada)`
     - **IVA por línea:** `iva_por_linea = sum(round_half_up_2(subtotal_linea × alicuota_iva_soportada))` sobre filas `ITEM_REPUESTO` y `FLETE_SIMBOLICO`.
   - Condición válida: `|iva_declarado - iva_global| <= tol` **o** `|iva_declarado - iva_por_linea| <= tol` (absorbe diferencias como `-$ 0,01` entre ambos métodos).
5. **Consistencia del total final:**
   - Condición válida: `|(subtotal_neto + impuestos) - total| <= tol`.

### Reglas de salida de la compuerta interna
- **Fallo fuera de tolerancia:** si cualquiera de las validaciones aritméticas (reglas 2 a 5) falla por encima de `tolerancia_redondeo_ars`, el motor emite **`EXTRACCION_INCONSISTENTE`** (`NO_APROBADO`) y **detiene la ejecución sin cruzar contra OC ni remitos** (evita auditar sobre datos mal leídos).
- **Impuesto no soportado:** si se detecta `IMPUESTO_NO_SOPORTADO_MVP` (`NO_APROBADO`), también se detiene antes del cruce de totales para no producir conclusiones impositivas erróneas.
- **Trazabilidad de redondeos tolerados:** si cualquier validación aritmética interna pasa con una diferencia estrictamente mayor a cero y dentro de tolerancia (`$ 0,00 < |diferencia| <= $ 0,05` —incluyendo el caso en que el IVA declarado coincide con `iva_por_linea` pero difiere de `iva_global` en, por ejemplo, `-$ 0,01`—), el motor registra el hallazgo **`REDONDEO_TOLERADO`**.

---

## 5. Reglas de cruce entre documentos (OC + Remito opcional + Factura A)

Superada la compuerta interna, el motor ejecuta el cruce documental determinístico.

### 5.1 Entradas del MVP
- **Roles declarados explícitamente al cargar el lote:**
  - `1` **Factura A** (obligatoria)
  - `>= 1` **Órdenes de Compra (OC)** (obligatorias)
  - `>= 0` **Remitos** (opcionales)

### 5.2 Validación de proveedor
- El `cuit` normalizado de la Factura A debe coincidir con el `cuit` normalizado de **cada OC** del lote (usando nombre de proveedor normalizado como respaldo únicamente si alguna OC carece de CUIT).
- Si se cargaron Remitos con CUIT declarado, también deben coincidir con el proveedor de la Factura A.
- Si existe discordancia de proveedor → emitir **`PROVEEDOR_DISTINTO`** (`NO_APROBADO`) y **no ejecutar** el cruce de ítems contra documentos de otro proveedor.

### 5.3 Agrupación N:M de OC sin adivinar
- Todas las líneas de todas las OC del lote se agrupan por **`codigo_proveedor`** normalizado:
  - Si el mismo `codigo_proveedor` aparece en varias OC (o en múltiples líneas) con el **mismo** `precio_unitario_oc` → **sumar** `cantidad_ordenada` (`OC.cantidad_recibida` se ignora para las validaciones).
  - Si el mismo `codigo_proveedor` aparece con **distinto** `precio_unitario_oc` → **no elegir uno al azar ni promediar**; emitir **`PRECIO_OC_AMBIGUO`** (`NO_APROBADO`) para ese código y omitir comparaciones de precio ambiguas sobre él.
- Si el mismo `codigo_proveedor` aparece repetido en varias líneas `ITEM_REPUESTO` de la misma Factura A con el mismo precio unitario, sumar `cant_facturada` para las validaciones de cantidad; si figura con distintos precios unitarios en la factura, validar el precio de cada línea y sumar la cantidad facturada total del código para las validaciones de cantidad.

### 5.4 Momento operativo en DisCor: estado de cabecera y `OC.cantidad_recibida` ignorados
- En la operación real de **DisCor**, Trama se ejecuta **antes** de realizar el recuento físico en depósito y actualizar el ERP. Por ello, es habitual que una OC recién exportada figure en estado `Enviada` con `cantidad_recibida = 0` en todos sus ítems, aun cuando el pedido y la Factura A sean completamente válidos.
- En consecuencia, tanto el **estado de cabecera** de la OC (`Enviada`, `Parcialmente Recibida`, `Completada`) como el campo **`OC.cantidad_recibida`** son estrictamente informativos y **se ignoran para decidir el veredicto global y emitir hallazgos** (no disparan `FACTURADO_SIN_RECEPCION` ni diferencias de cantidad). El motor compara siempre **lo pedido en la OC (`cantidad` ordenada y `precio_unitario`) contra lo cobrado en la Factura A**, y contra el **Remito detallado** únicamente cuando existe uno.

### 5.5 Orden de verdad para recepción y cruce de 2 vías vs. 3 vías
La mayoría de los proveedores no adjunta remito con detalle de ítems. El motor aplica el control de recepción siguiendo estrictamente estas dos reglas:
1. **Cruce de 3 vías — Remito(s) con detalle de ítems (`ITEM_REPUESTO`):** únicamente si se adjuntó al menos un Remito que contiene filas `ITEM_REPUESTO`, se suma `cantidad_recibida` desde esos Remitos para cada `codigo_proveedor` (si un código facturado no figura en esos Remitos, su `cantidad_recibida` es `0` y `valor_remito = "0"`) y se evalúa la regla `FACTURADO_SIN_RECEPCION`.
2. **Cruce de 2 vías — Sin Remito o con Remito logístico de bultos (sin filas `ITEM_REPUESTO`):**
   - Si no se adjuntaron Remitos (`cantidad_remitos = 0`), **o** si los Remitos adjuntos no contienen ninguna fila `ITEM_REPUESTO` (por ejemplo, un remito logístico que solo declara bultos, transporte y valor declarado en filas `INFORMATIVA`), el motor **NO** asume `cantidad_recibida = 0` ni hace fallback a `OC.cantidad_recibida`.
   - En ambos casos, se omite el cotejo físico por SKU (`FACTURADO_SIN_RECEPCION`) y se evalúa el cruce limpio de **2 vías (`OC.cantidad` ordenada y `precio_unitario` vs. Factura A)**. Cuando OC y Factura coinciden, el veredicto esperado es **`APROBADO_SIN_DISCREPANCIAS`** (`cantidad_hallazgos = 0`, `hallazgos = []`), sin emitir alertas amarillas ni `SIN_DATO_RECEPCION`; la distinción entre 2 vías y 3 vías queda trazada mediante `metadatos_lote.cantidad_remitos`.
   - *Nota operativa pendiente con DisCor:* en muestras reales, este tipo de remito logístico de bultos puede venir emitido por el ERP del comprador (devolución o despacho interno); queda pendiente validar el circuito exacto con DisCor.

### 5.6 Comparaciones por ítem de Factura A (`ITEM_REPUESTO`)
Para cada `codigo_proveedor` presente en las filas `ITEM_REPUESTO` de la Factura A:

1. **Existencia en OC:**
   - Si `codigo_proveedor` no existe en ninguna OC del lote → emitir **`ITEM_SIN_OC`** (`NO_APROBADO`) y pasar al siguiente ítem.
2. **Comparación de precio unitario** (solo si no hubo `PRECIO_OC_AMBIGUO`):
   - `diff_precio = precio_factura - precio_oc`
   - Si `|diff_precio| > tolerancia_redondeo_ars`:
     - Emitir **`DESVIO_PRECIO`** (`NO_APROBADO`), formalizando la alerta de desvío de precio mencionada en [`docs/00-discovery.md`](./00-discovery.md). Se reporta en **ambos sentidos** (también cuando el precio facturado es menor que el de la OC: en Factura A entre Responsables Inscriptos ambos se asumen netos sin IVA, por lo que una diferencia constante puede indicar un descuento comercial no cargado en la OC o una lista desactualizada en el ERP).
     - Informar `diferencia_absoluta = diff_precio` (en `$`) y `diferencia_porcentual = round_half_up_2(((precio_factura - precio_oc) / precio_oc) × 100)` (si `precio_oc == 0`, dejar `diferencia_porcentual = null`).
     - No hardcodear ni descontar porcentajes comerciales no confirmados por DisCor.
   - Si `$ 0,00 < |diff_precio| <= tolerancia_redondeo_ars`:
     - Emitir **`REDONDEO_TOLERADO`** (`APROBADO_CON_TOLERANCIA`).
3. **Comparación contra cantidad ordenada:**
   - Si `cant_facturada > cant_ordenada` → emitir **`CANTIDAD_EXCEDIDA`** (`NO_APROBADO`), con `diferencia_absoluta = cant_facturada - cant_ordenada`.
4. **Comparación contra cantidad recibida en Remito detallado** (únicamente cuando el lote incluye al menos un Remito con filas `ITEM_REPUESTO`, según la sección 5.5):
   - Si `cant_facturada > cant_recibida_remito` → emitir **`FACTURADO_SIN_RECEPCION`** (`NO_APROBADO`), con `diferencia_absoluta = cant_facturada - cant_recibida_remito`.
5. **Facturación parcial de ítem:**
   - Si `cant_facturada < cant_ordenada`, el precio coincide dentro de tolerancia (`|diff_precio| <= tolerancia_redondeo_ars`) y no excede la recepción (cuando hay Remito detallado: `cant_facturada <= cant_recibida_remito`) → emitir **`FACTURACION_PARCIAL`** (`APROBADO_CON_TOLERANCIA`), con `diferencia_absoluta = cant_facturada - cant_ordenada`.

### 5.7 Ítems de OC no incluidos en la Factura A
- Si un `codigo_proveedor` presente en las OC del lote no figura en ninguna fila `ITEM_REPUESTO` de la Factura A, se registra como **`FACTURACION_PARCIAL`** (`valor_factura = 0`, pendiente o facturable en otro comprobante), sin bloquear ni rechazar el lote por ese solo hecho.

---

## 6. Catálogo de códigos de hallazgo y datos que reporta cada uno

### 6.1 Catálogo completo de hallazgos

| Código | Condición | Impacto en veredicto | Notas / ejemplo conceptual |
| --- | --- | --- | --- |
| `REDONDEO_TOLERADO` | Diferencia numérica `> $ 0,00` y `<= tolerancia_redondeo_ars` (`$ 0,05`) en línea, subtotal, IVA, total o precio unitario. | `APROBADO_CON_TOLERANCIA` | Ej.: línea con `+$ 0,02` o IVA calculado por línea con `-$ 0,01` frente al `21%` global. |
| `FLETE_SIMBOLICO` | Fila de flete en Factura A con importe neto positivo y dentro del tope ($ 0,00 < importe neto <= tope_flete_simbolico_ars, es decir, <= $ 1,00). | `APROBADO_CON_TOLERANCIA` | Ej.: cargo simbólico de flete por `$ 0,01`; suma al subtotal interno pero no exige ítem en OC. |
| `FACTURACION_PARCIAL` | `cant_facturada < cant_ordenada` (con precio válido y sin exceder recepción) o ítem de OC ausente en la factura del lote. | `APROBADO_CON_TOLERANCIA` | Ej.: OC pide `5`, se entregan y facturan `3` al precio pactado; o una OC trae un segundo ítem que se facturará aparte. |
| `SIN_DATO_RECEPCION` | Código informativo reservado en esquema/catálogo cuando falta dato de recepción. | `INFORMATIVO` | **No se emite automáticamente en el flujo MVP de 2 vías** (un cruce limpio `OC + Factura` sin remito detallado devuelve `APROBADO_SIN_DISCREPANCIAS` con `hallazgos = []` y queda trazado en `cantidad_remitos = 0`). |
| `DESVIO_PRECIO` | `abs(precio_factura - precio_oc) > tolerancia_redondeo_ars`. | `NO_APROBADO` | Ej.: factura cobra `-24.00%` respecto de la OC (ambos netos sin IVA; posible descuento no cargado en OC o lista desactualizada en ERP); reporta diferencia en `$` y `%` exacto. |
| `CANTIDAD_EXCEDIDA` | `cant_facturada > cant_ordenada` para un `codigo_proveedor`. | `NO_APROBADO` | Ej.: OC pide `2` unidades y la factura cobra `3`. |
| `FACTURADO_SIN_RECEPCION` | Se adjuntó Remito detallado (`ITEM_REPUESTO`) y `cant_facturada > cant_recibida_remito`. | `NO_APROBADO` | Ej.: OC pide `5`, el Remito detallado registra `4` unidades recibidas y la factura cobra `5`. Nunca se dispara a partir de `OC.cantidad_recibida`. |
| `ITEM_SIN_OC` | Fila `ITEM_REPUESTO` (o flete no simbólico) cuyo `codigo_proveedor` no existe en ninguna OC del lote. | `NO_APROBADO` | Ej.: repuesto agregado por el proveedor sin orden de compra previa en el lote. |
| `PRECIO_OC_AMBIGUO` | Mismo `codigo_proveedor` aparece en varias OC (o líneas de OC) del lote con distinto `precio_unitario_oc`. | `NO_APROBADO` | Evita elegir un precio arbitrario; requiere resolución humana antes de aprobar. |
| `EXTRACCION_INCONSISTENTE` | Fallo aritmético interno de la Factura A por encima de `tolerancia_redondeo_ars` (línea, subtotal, IVA o total) o dato numérico indispensable faltante. | `NO_APROBADO` | Detiene la auditoría antes del cruce contra OC por desconfianza sobre la lectura extraída. |
| `PROVEEDOR_DISTINTO` | El CUIT normalizado (o nombre normalizado de respaldo) de una OC o Remito no coincide con el de la Factura A. | `NO_APROBADO` | Detiene el cruce para impedir mezclar documentos de proveedores distintos. |
| `IMPUESTO_NO_SOPORTADO_MVP` | Alícuota de IVA distinta de `21%` o presencia de percepciones/impuestos no contemplados en el MVP. | `NO_APROBADO` | Se marca fuera de soporte del MVP sin forzar cálculos incorrectos. |
| `FACTURA_DUPLICADA` *(Could have)* | Ya existe una auditoría previa con la misma llave `cuit_normalizado + tipo_comprobante + punto_venta + numero`. | `NO_APROBADO` | Control preventivo opcional del MVP (*Could have*, RF-10 en [`docs/01-prd.md`](./01-prd.md)). |

### 6.2 Información factual mínima que expone cada hallazgo

Todo hallazgo emitido por el motor debe incluir el siguiente conjunto conceptual de atributos (su representación JSON exacta se especificará en `docs/03-api-contract.md`):

- `codigo_hallazgo`: uno de los códigos del catálogo anterior.
- `impacto_veredicto`: efecto determinístico de este hallazgo sobre el resultado global (`NO_APROBADO`, `APROBADO_CON_TOLERANCIA` o `INFORMATIVO`). No representa criticidad de negocio ni resolución sugerida (Fase 2); facilita evaluar el `veredicto_global` (si existe al menos un hallazgo `NO_APROBADO`, se rechaza la comparación completa) y distinguir qué ítems bloquean o se toleran.
- `codigo_proveedor`: código normalizado del ítem afectado (`null` si el hallazgo es a nivel cabecera o totales).
- `campo`: nombre del campo o dimensión evaluada (por ejemplo, `precio_unitario`, `cantidad`, `subtotal_linea`, `iva`, `total`, `cuit_proveedor`).
- `valor_oc`: valor registrado en la OC (`null` si no aplica o el ítem no existe en OC).
- `valor_remito`: valor registrado en el/los Remito(s) (`null` si no se cargó remito o no aplica).
- `valor_factura`: valor registrado en la Factura A (`0` si es un ítem de OC ausente en la factura del lote, o `null` si no aplica o no pudo extraerse, ej. hallazgos a nivel lote como `SIN_DATO_RECEPCION` o dato faltante en `EXTRACCION_INCONSISTENTE`).
- `diferencia_absoluta`: diferencia numérica exacta calculada con `BigDecimal` (`null` si no corresponde, ej. `PROVEEDOR_DISTINTO`).
- `diferencia_porcentual`: variación porcentual redondeada a 2 decimales cuando corresponde (principalmente en `DESVIO_PRECIO`; `null` en caso contrario).
- `mensaje_factual`: descripción clara, objetiva y verificable del hallazgo sin suponer causas no confirmadas.

---

## 7. Tabla de decisión del veredicto global

El veredicto global del lote se evalúa de manera determinística siguiendo un **orden estricto de prioridad** (de mayor a menor severidad):

| Prioridad | Condición sobre los hallazgos del lote | Veredicto global |
| --- | --- | --- |
| **1** | Existe **al menos 1** hallazgo con impacto `NO_APROBADO`. | **`NO_APROBADO`** |
| **2** | Existen **0** hallazgos `NO_APROBADO` y **al menos 1** hallazgo con impacto `APROBADO_CON_TOLERANCIA` (en el MVP: `REDONDEO_TOLERADO`, `FLETE_SIMBOLICO` o `FACTURACION_PARCIAL`). | **`APROBADO_CON_TOLERANCIA`** |
| **3** | Existen **0** hallazgos `NO_APROBADO` y **0** hallazgos con impacto `APROBADO_CON_TOLERANCIA` (incluye el happy path real de 2 vías `OC + Factura` con `cantidad_remitos = 0`, remitos únicamente logísticos de bultos y cruces limpios de 3 vías). | **`APROBADO_SIN_DISCREPANCIAS`** |

> **Regla clave de no compensación:** basta **un único desvío fuera de tolerancia** para emitir `NO_APROBADO` (por ejemplo, pedir `5` unidades en OC, recibir `4` en Remito y facturar `5` dispara `FACTURADO_SIN_RECEPCION` → `NO_APROBADO`, aunque el resto de los ítems del lote coincida exactamente).

---

## 8. Casos borde y escenarios de prueba (plano para `datasets/synthetic/`)

La siguiente matriz define los **12 escenarios sintéticos controlados** (con datos 100% ficticios en `datasets/synthetic/`) para validar el motor de punta a punta en pruebas automatizadas y en la demo con DisCor:

| # | Escenario sintético | Configuración de entrada (ficticia) | Hallazgos esperados | Veredicto esperado |
| --- | --- | --- | --- | --- |
| **1** | **Match limpio de 3 vías con formato invertido** | 1 OC (`.` decimal sin `$`, `D/M/YYYY`, doble `sku_interno`/`codigo_proveedor`, `Completada`) ↔ 1 Factura A (`.` miles, `,` decimal, `DD/MM/YYYY`, IVA `21%`) + 1 Remito detallado completo. | *(ninguno; `cantidad_remitos = 1`)* | `APROBADO_SIN_DISCREPANCIAS` |
| **2** | **Redondeos aceptables + flete simbólico** | 1 OC ↔ 1 Factura A con cantidades de 6 decimales (`2,000000`), `[COD]` embebido en descripción, desvío de `+$ 0,02` en cálculo de una línea, IVA por línea con `-$ 0,01` frente al `21%` global e ítem real de flete por `$ 0,01` (`Horas`). | `REDONDEO_TOLERADO` (x2), `FLETE_SIMBOLICO` | `APROBADO_CON_TOLERANCIA` |
| **3** | **Desvío porcentual tipo descuento** | 1 OC ↔ 1 Factura A donde varios repuestos se facturan `-24.00%` por debajo del precio de OC (ambos netos sin IVA; posible descuento no cargado en OC o lista desactualizada en ERP). | `DESVIO_PRECIO` (con diferencia en `$` y `%` exacto en cada ítem afectado) | `NO_APROBADO` |
| **4** | **Cruce N:M complejo y flete real `> $ 1,00`** | 2 OC del mismo proveedor (`oc-01` `Completada` con `OC.cantidad_recibida = 0` ignorado y `oc-02` `Parcialmente Recibida`) ↔ 1 Factura A (sin remitos) que mezcla ambas OC, factura `+1` unidad extra sobre `OC.cantidad` ordenada, agrega `1` repuesto sin OC y suma un cargo `FLETE` mayor a `$ 1,00` (no simbólico). | `CANTIDAD_EXCEDIDA`, `ITEM_SIN_OC` (repuesto sin OC y `FLETE` `> $ 1,00`) | `NO_APROBADO` |
| **5** | **Factura multipágina compleja y respaldo sin CUIT** | 1 OC sin CUIT (validada por razón social normalizada) ↔ 1 Factura A de 2 páginas sin símbolo `$`, número separado por espacio, fila `INFORMATIVA` de OC intercalada en la tabla, `2` remitos referenciados y fila `Transporte` (subtotal arrastrado) al inicio de la página 2; ítems reales coinciden exactamente. | *(ninguno; filas `INFORMATIVA` y `SUBTOTAL_ARRASTRADO` ignoradas; `proveedor_validado_por_respaldo = true`)* | `APROBADO_SIN_DISCREPANCIAS` |
| **6** | **Remito detallado con faltante** | 1 OC (`Parcialmente Recibida`) pide `5` unidades, 1 Remito detallado registra `4` unidades recibidas y 1 Factura A cobra `5` unidades al precio pactado. | `FACTURADO_SIN_RECEPCION` (con `valor_oc = 5`, `valor_remito = 4`, `valor_factura = 5`) | `NO_APROBADO` |
| **7** | **Facturación parcial válida** | 1 OC (`Parcialmente Recibida`) pide `5` unidades, Remito detallado registra `3` recibidas y 1 Factura A cobra `3` unidades al precio pactado. | `FACTURACION_PARCIAL` (`diferencia_absoluta = -2`) | `APROBADO_CON_TOLERANCIA` |
| **8** | **Inconsistencia aritmética interna** | 1 Factura A donde una línea presenta un desvío aritmético fuera de `±$ 0,05` (simulando error de lectura visual de la IA). | `EXTRACCION_INCONSISTENTE` *(sin ejecutar cruce contra OC)* | `NO_APROBADO` |
| **9** | **Precio de OC ambiguo en cruce N:M** | 2 OC del mismo proveedor contienen el mismo `codigo_proveedor` con precios unitarios distintos ↔ 1 Factura A que factura ese código. | `PRECIO_OC_AMBIGUO` | `NO_APROBADO` |
| **10** | **Remito logístico de bultos sin detalle de ítems** | 1 OC (`Enviada`, `cantidad_recibida = 0` ignorado) + 1 Remito logístico solo con bultos, transporte y valor declarado en fila `INFORMATIVA` (sin filas `ITEM_REPUESTO`) ↔ 1 Factura A coincidente con la OC. El remito se omite del cotejo físico por SKU y se valida 2 vías (`OC vs. Factura`). | *(ninguno; `cantidad_remitos = 1`, fila `INFORMATIVA` preservada en payload)* | `APROBADO_SIN_DISCREPANCIAS` |
| **11** | **Proveedor distinto por CUIT** | 1 OC y 1 Factura A emitidas con CUITs de proveedores diferentes (compuerta aritmética interna de la factura válida). | `PROVEEDOR_DISTINTO` *(detiene el cruce de ítems)* | `NO_APROBADO` |
| **12** | **Match limpio de 2 vías (happy path real de DisCor)** | 1 OC en estado `Enviada` (con `cantidad_recibida = 0` en todos sus ítems, ignorado por el motor) ↔ 1 Factura A coincidente en códigos, cantidades ordenadas y precios unitarios, con `0` remitos. | *(ninguno; `cantidad_remitos = 0`)* | `APROBADO_SIN_DISCREPANCIAS` |

### Dependencias pendientes con DisCor
Estas reglas conforman la base ejecutable del MVP y deberán refinarse o extenderse una vez confirmadas con DisCor las preguntas abiertas documentadas en [`docs/00-discovery.md`](./00-discovery.md):
- Políticas exactas de descuentos comerciales/financieros por proveedor (para definir si algún desvío porcentual debe tratarse como válido en fases futuras).
- Existencia y tratamiento de otras alícuotas de IVA o percepciones (ej. IIBB).
- Operaciones en `USD` u otras monedas extranjeras.
- Estrategia definitiva de mapeo entre SKU interno del ERP de DisCor y `codigo_proveedor` (incluyendo su correspondencia en remitos).
