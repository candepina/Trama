# JSON Schema Común y Contrato de API — Proyecto Trama

> **Nota de contexto y privacidad:** Este documento define los contratos de integración y exposición HTTP del MVP de **Trama** (caso de estudio real **DisCor**, desarrollado junto al estudio **Eje Z**). No contiene PII ni datos comerciales reales: todos los CUIT, razones sociales, códigos, numeraciones y montos de ejemplo son redondos y estrictamente ficticios.

---

## 1. Propósito y separación de los dos contratos

Este documento actúa como especificación directa para implementar la integración con **Gemini API** y los controladores REST en **Java + Spring Boot (`BigDecimal`)**, manteniendo coherencia total con los documentos previos:

- Relevamiento inicial y patrones anonimizados: [`docs/00-discovery.md`](./00-discovery.md)
- Requerimientos de producto y alcance del MVP: [`docs/01-prd.md`](./01-prd.md)
- Reglas determinísticas, catálogo de hallazgos y veredictos: [`docs/02-domain-rules.md`](./02-domain-rules.md)

En Trama conviven **dos contratos complementarios con responsabilidades separadas**:

| Contrato | Dirección | Granularidad | Naturaleza de los datos |
| --- | --- | --- | --- |
| **Contrato interno (Extracción IA)** | Spring Boot ↔ Gemini API | **1 JSON (`DocumentoExtraido`) por cada PDF** subido | Datos **crudos literales** tal como figuran en el documento visual. |
| **Contrato público (API REST)** | Cliente ↔ Spring Boot (`/api/v1/auditorias`) | **1 respuesta JSON por lote auditado** (1 Factura A + 1..N OC + 0..N Remitos) | Datos **normalizados, canónicos** y resultado determinístico del motor en Java + `BigDecimal`. |

### Regla de formato numérico y fechas (crudo vs. canónico)
- **Salida de Gemini (capa de extracción cruda):** todos los importes, cantidades, alícuotas y fechas viajan como **`string` crudo literal del documento** (por ejemplo, `"12.500,50"` en una Factura A con formato argentino, `"12500.50"` en una OC del ERP, `"15/12/2026"` o `"9/12/26"`). Así se evita que el modelo intente convertir formatos numéricos locales donde podría confundir separadores `.` y `,`. **Java** realiza luego el parseo determinístico a `BigDecimal` y a fechas `ISO-8601` siguiendo la sección 3 de [`docs/02-domain-rules.md`](./02-domain-rules.md).
- **Salida de la API Spring Boot (capa pública normalizada):** todos los montos, cantidades, diferencias absolutas y diferencias porcentuales viajan como **`string` decimal canónico**, con punto decimal (`.`) y sin separador de miles ni símbolo `$` (por ejemplo, `"12500.50"`, `"-24.00"`), garantizando que ningún cliente JavaScript pierda precisión de centavos. Las fechas se expresan siempre en **ISO-8601**: `AAAA-MM-DD` para fechas documentales y `AAAA-MM-DDTHH:MM:SSZ` (UTC) para timestamps.

---

## 2. JSON Schema común de extracción (`DocumentoExtraido` para Gemini API)

Se utiliza un único JSON Schema base (`DocumentoExtraido`) para los tres roles documentales del MVP (`FACTURA_A`, `ORDEN_COMPRA`, `REMITO`). El esquema evita construcciones complejas (`oneOf`, `allOf`, referencias recursivas) para asegurar compatibilidad directa con el parámetro `responseJsonSchema` de Gemini API (en clientes que utilicen el campo clásico `responseSchema`, `["string", "null"]` se traduce directamente a `type: "STRING"` con `nullable: true`).

### 2.1 Esquema JSON (`DocumentoExtraido`)

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "title": "DocumentoExtraido",
  "type": "object",
  "additionalProperties": false,
  "required": [
    "rol_documento",
    "tipo_comprobante",
    "proveedor",
    "numero_documento",
    "punto_venta",
    "fecha_emision",
    "fecha_vencimiento_pago",
    "fecha_vencimiento_cae",
    "estado_cabecera",
    "moneda",
    "ocs_referenciadas",
    "remitos_referenciados",
    "items",
    "impuestos",
    "subtotal_neto",
    "total"
  ],
  "properties": {
    "rol_documento": {
      "type": "string",
      "enum": ["FACTURA_A", "ORDEN_COMPRA", "REMITO"]
    },
    "tipo_comprobante": {
      "type": "string",
      "enum": ["MERCADERIA_FACTURA_A"]
    },
    "proveedor": {
      "type": "object",
      "additionalProperties": false,
      "required": ["cuit", "razon_social"],
      "properties": {
        "cuit": { "type": ["string", "null"] },
        "razon_social": { "type": ["string", "null"] }
      }
    },
    "numero_documento": { "type": ["string", "null"] },
    "punto_venta": { "type": ["string", "null"] },
    "fecha_emision": { "type": ["string", "null"] },
    "fecha_vencimiento_pago": { "type": ["string", "null"] },
    "fecha_vencimiento_cae": { "type": ["string", "null"] },
    "estado_cabecera": { "type": ["string", "null"] },
    "moneda": { "type": ["string", "null"] },
    "ocs_referenciadas": {
      "type": "array",
      "items": { "type": "string" }
    },
    "remitos_referenciados": {
      "type": "array",
      "items": { "type": "string" }
    },
    "items": {
      "type": "array",
      "items": {
        "type": "object",
        "additionalProperties": false,
        "required": [
          "tipo_fila_extraida",
          "codigo_proveedor",
          "sku_interno",
          "descripcion",
          "unidad",
          "cantidad",
          "cantidad_recibida",
          "precio_unitario",
          "subtotal_linea"
        ],
        "properties": {
          "tipo_fila_extraida": {
            "type": "string",
            "enum": [
              "ITEM_REPUESTO",
              "FLETE",
              "SUBTOTAL_ARRASTRADO",
              "INFORMATIVA"
            ]
          },
          "codigo_proveedor": { "type": ["string", "null"] },
          "sku_interno": { "type": ["string", "null"] },
          "descripcion": { "type": ["string", "null"] },
          "unidad": { "type": ["string", "null"] },
          "cantidad": { "type": ["string", "null"] },
          "cantidad_recibida": { "type": ["string", "null"] },
          "precio_unitario": { "type": ["string", "null"] },
          "subtotal_linea": { "type": ["string", "null"] }
        }
      }
    },
    "impuestos": {
      "type": "array",
      "items": {
        "type": "object",
        "additionalProperties": false,
        "required": ["tipo", "alicuota", "importe"],
        "properties": {
          "tipo": { "type": ["string", "null"] },
          "alicuota": { "type": ["string", "null"] },
          "importe": { "type": ["string", "null"] }
        }
      }
    },
    "subtotal_neto": { "type": ["string", "null"] },
    "total": { "type": ["string", "null"] }
  }
}
```

### 2.2 Reglas semánticas clave sobre la extracción
- **Clasificación de filas (`tipo_fila_extraida`):** Gemini únicamente clasifica visualmente cada fila de la tabla como `ITEM_REPUESTO`, `FLETE`, `SUBTOTAL_ARRASTRADO` (ej. fila `Transporte` al inicio de la página 2+) o `INFORMATIVA` (ej. referencia interna a una OC). **Gemini no decide si un flete es simbólico**: el backend en Java + `BigDecimal` evalúa sobre las filas `FLETE` la regla `$ 0,00 < importe <= tope_flete_simbolico_ars` (`$ 1,00`) para clasificarlas como `FLETE_SIMBOLICO` o incorporarlas al cruce contra OC como línea facturable (`ITEM_SIN_OC` si no figura en la OC).
- **Códigos embebidos en descripción:** cuando el código del artículo aparece embebido en la descripción (por ejemplo, `[COD-01] Repuesto Ejemplo A`), Gemini puede extraerlo directamente en `codigo_proveedor`; de todos modos, la capa de normalización en Java ejecuta la limpieza y extracción como red de seguridad si `codigo_proveedor` llega vacío o sin normalizar.
- **Estado de cabecera (`estado_cabecera`):** se extrae solo a título informativo en `ORDEN_COMPRA` y nunca autoriza aprobar líneas ni asumir recepción.
- **Remitos logísticos de bultos (sin detalle de ítems):** cuando un `REMITO` solo declara cantidad de bultos, transporte o valor declarado (sin desglose de artículos), se respeta intacto el esquema `DocumentoExtraido` (`additionalProperties: false`, `subtotal_neto = null` y `total = null`) registrando esos datos logísticos dentro de `items[]` en una fila `tipo_fila_extraida: "INFORMATIVA"` (sin ninguna fila `ITEM_REPUESTO`). Al no contener líneas de repuestos, ese remito no participa del cotejo físico por SKU (no asume `0` recibidas ni hace fallback a `OC.cantidad_recibida`) y el motor evalúa el cruce de 2 vías (`OC.cantidad` ordenada y `precio_unitario` vs. Factura A; sección 5.5 de [`docs/02-domain-rules.md`](./02-domain-rules.md)).

### 2.3 Matriz de uso de campos por `rol_documento`

Como el backend conoce el rol de cada PDF al momento de invocar a Gemini, el prompt de extracción debe reforzar la siguiente matriz de obligatoriedad y nulabilidad:

| Campo | `FACTURA_A` | `ORDEN_COMPRA` | `REMITO` |
| --- | --- | --- | --- |
| `proveedor.cuit` | **Obligatorio** | Opcional *(respaldo por razón social si falta)* | Opcional |
| `proveedor.razon_social` | **Obligatorio** | **Obligatorio** | Opcional |
| `numero_documento` | **Obligatorio** | **Obligatorio** | **Obligatorio** |
| `punto_venta` | **Obligatorio** | Opcional / `null` | Opcional |
| `fecha_emision` | **Obligatorio** | **Obligatorio** | **Obligatorio** |
| `fecha_vencimiento_pago` | Opcional *(separada del CAE)* | Opcional / `null` | **Siempre `null`** |
| `fecha_vencimiento_cae` | **Obligatorio** *(separada del pago)* | **Siempre `null`** | **Siempre `null`** |
| `estado_cabecera` | **Siempre `null`** | Opcional *(solo informativo)* | **Siempre `null`** |
| `moneda` | Opcional *(crudo, ej. `$` o `ARS`)* | Opcional / `null` *(Java asume `ARS`)* | Opcional / `null` |
| `ocs_referenciadas` | Opcional (`[]` si no hay) | Opcional (`[]` si no hay) | Opcional (`[]` si no hay) |
| `remitos_referenciados` | Opcional (`[]` si no hay) | Opcional (`[]` si no hay) | Opcional (`[]` si no hay) |
| `items[].cantidad` | **Obligatorio** en filas facturables *(cantidad facturada)* | **Obligatorio** en `ITEM_REPUESTO` *(cantidad ordenada)* | **Siempre `null`** |
| `items[].cantidad_recibida` | **Siempre `null`** | Opcional *(solo informativo; ignorado al auditar)* | **Obligatorio** en `ITEM_REPUESTO` *(cantidad recibida)* |
| `items[].precio_unitario` | **Obligatorio** en filas facturables *(neto sin IVA)* | **Obligatorio** en `ITEM_REPUESTO` *(neto sin IVA)* | **Siempre `null`** |
| `items[].subtotal_linea` | **Obligatorio** en filas facturables y `SUBTOTAL_ARRASTRADO` | Opcional / `null` | **Siempre `null`** |
| `items[].sku_interno` | Opcional / `null` | Opcional | Opcional / `null` |
| `items[].unidad` | Opcional / `null` | Opcional / `null` | Opcional / `null` |
| `impuestos` | **Obligatorio** *(al menos IVA `21%`)* | Opcional *(habitualmente `[]`)* | **Siempre `[]`** |
| `subtotal_neto` | **Obligatorio** | Opcional / `null` *(ERP sin totales al pie)* | **Siempre `null`** |
| `total` | **Obligatorio** | Opcional / `null` *(ERP sin totales al pie)* | **Siempre `null`** |

---

## 3. Resumen de endpoints HTTP (`/api/v1/auditorias`)

El MVP expone únicamente **3 endpoints** bajo el prefijo `/api/v1/auditorias` (sin CRUDs independientes de proveedores ni de OC sueltas):

| Método | Ruta | Entrada | Comportamiento | Respuesta principal |
| --- | --- | --- | --- | --- |
| `POST` | `/api/v1/auditorias` | `multipart/form-data` con PDFs separados por rol | Extrae datos con Gemini, normaliza, ejecuta validación interna + motor determinístico en `BigDecimal` y persiste en PostgreSQL. | `201 Created` + header `Location: /api/v1/auditorias/{auditoria_id}` |
| `GET` | `/api/v1/auditorias/{id}` | Path param `id` (UUID) | Recupera de PostgreSQL una auditoría ya procesada **sin volver a invocar a Gemini**. | `200 OK` o `404 Not Found` |
| `GET` | `/api/v1/auditorias` | Query params `page`, `size` | Devuelve el listado histórico paginado ordenado de más reciente a más antigua. | `200 OK` |

---

## 4. Detalle de `POST /api/v1/auditorias`

### 4.1 Parámetros de entrada (`Content-Type: multipart/form-data`)

| Campo | Tipo | Obligatorio | Cardinalidad | Descripción |
| --- | --- | --- | --- | --- |
| `factura` | Archivo PDF (`application/pdf`) | **Sí** | Exactamente `1` | Factura A a auditar. |
| `ordenes_compra` | Archivo(s) PDF (`application/pdf`) | **Sí** | `1` o más | Una o varias OC del lote (soporta cruce N:M). |
| `remitos` | Archivo(s) PDF (`application/pdf`) | No | `0` o más | Remitos asociados al lote (opcionales). |
| `tipo_comprobante` | Texto (`string`) | No | `0..1` | Valor por defecto: `MERCADERIA_FACTURA_A`. Si se envía otro valor no soportado en el MVP → `400 Bad Request`. |

### 4.2 Estructura de respuesta (`201 Created` + header `Location`)

La respuesta incluye el header `Location: /api/v1/auditorias/{auditoria_id}` y un objeto JSON con cuatro bloques principales:

- **Cabecera de auditoría:**
  - `auditoria_id` (`string`, UUID)
  - `fecha_auditoria` (`string`, timestamp ISO-8601 UTC, ej. `"2026-12-26T19:30:00Z"`)
  - `tipo_comprobante` (`"MERCADERIA_FACTURA_A"`)
  - `veredicto_global` (`"APROBADO_SIN_DISCREPANCIAS"`, `"APROBADO_CON_TOLERANCIA"` o `"NO_APROBADO"`)
- **`metadatos_lote`:**
  - `proveedor_cuit` (`string | null`, 11 dígitos normalizados o `null` si no pudo obtenerse)
  - `proveedor_validado_por_respaldo` (`boolean`, `true` cuando alguna OC no trajo CUIT y el proveedor se validó por razón social normalizada)
  - `cantidad_ocs` (`integer`)
  - `cantidad_remitos` (`integer`)
  - `moneda` (`string`, `"ARS"` en el MVP)
- **`documentos_procesados[]`:** arreglo con un resumen por cada archivo procesado del lote:
  - `rol` (`"FACTURA_A"`, `"ORDEN_COMPRA"` o `"REMITO"`)
  - `archivo` (`string`, nombre original saneado del archivo subido)
  - `numero_documento` (`string | null`)
  - `ocs_referenciadas` (`string[]`)
  - `remitos_referenciados` (`string[]`)
- **`hallazgos[]`:** arreglo con cada hallazgo emitido por el motor. Cada objeto expone exactamente los **10 atributos** definidos en la sección 6.2 de [`docs/02-domain-rules.md`](./02-domain-rules.md):
  1. `codigo_hallazgo` (`string`, catálogo oficial de 13 códigos)
  2. `impacto_veredicto` (`"NO_APROBADO"`, `"APROBADO_CON_TOLERANCIA"` o `"INFORMATIVO"`)
  3. `codigo_proveedor` (`string | null`)
  4. `campo` (`string`)
  5. `valor_oc` (`string | null`, formato decimal canónico cuando es numérico)
  6. `valor_remito` (`string | null`, formato decimal canónico cuando es numérico)
  7. `valor_factura` (`string | null`, `"0"` cuando un ítem de OC está ausente en la factura, o `null` si no aplica/no pudo extraerse)
  8. `diferencia_absoluta` (`string | null`, decimal canónico con signo)
  9. `diferencia_porcentual` (`string | null`, decimal canónico a 2 decimales con signo)
  10. `mensaje_factual` (`string`)

### 4.3 Regla explícita de persistencia y códigos HTTP ante desvíos
- **Los resultados `NO_APROBADO` no son errores HTTP:** cuando el motor detecta desvíos de negocio (`DESVIO_PRECIO`, `CANTIDAD_EXCEDIDA`, `FACTURADO_SIN_RECEPCION`, `ITEM_SIN_OC`, `PRECIO_OC_AMBIGUO`) o bloqueos de compuerta/cabecera (`EXTRACCION_INCONSISTENTE`, `PROVEEDOR_DISTINTO`, `IMPUESTO_NO_SOPORTADO_MVP`), la API **persiste la auditoría en PostgreSQL** y responde **`201 Created`** (con header `Location`) y `"veredicto_global": "NO_APROBADO"`. Auditar y detectar el problema es el funcionamiento exitoso esperado del endpoint.
- **`FACTURA_DUPLICADA` (*Could have*):** cuando este control preventivo está habilitado y se recibe una factura cuya llave `cuit_normalizado + tipo_comprobante + punto_venta + numero` ya fue auditada, el endpoint **también persiste el intento** para trazabilidad y devuelve **`201 Created`** con `"veredicto_global": "NO_APROBADO"` y el hallazgo `FACTURA_DUPLICADA` (no se utiliza `409 Conflict`).

---

## 5. Detalle de `GET /api/v1/auditorias/{id}` y `GET /api/v1/auditorias`

### 5.1 `GET /api/v1/auditorias/{id}`
- **Propósito:** consultar el resultado y desglose completo de una auditoría ya persistida en PostgreSQL, sin volver a llamar a Gemini API.
- **Respuesta `200 OK`:** exactamente el mismo objeto JSON que devuelve `POST /api/v1/auditorias`.
- **Respuesta `404 Not Found`:** cuando el `id` no existe (con el contrato estándar de error de la sección 6).

### 5.2 `GET /api/v1/auditorias`
- **Propósito:** consultar el listado histórico liviano de auditorías procesadas.
- **Query params:**
  - `page`: entero `>= 0` (valor por defecto: `0`).
  - `size`: entero entre `1` y `100` (valor por defecto: `20`).
  - Valores fuera de rango o no numéricos devuelven `400 Bad Request`.
- **Orden por defecto:** fijo por `fecha_auditoria DESC` (auditorías más recientes primero).
- **Sobre de respuesta propio (`200 OK`):** se define un sobre explícito para no acoplar la API pública a la serialización interna de `Page<T>` de Spring Data:
  - `items[]`: arreglo de resúmenes con:
    - `auditoria_id` (`string`, UUID)
    - `fecha_auditoria` (`string`, ISO-8601 UTC)
    - `tipo_comprobante` (`string`)
    - `proveedor_cuit` (`string | null`)
    - `veredicto_global` (`string`)
    - `cantidad_hallazgos` (`integer`)
  - `page` (`integer`)
  - `size` (`integer`)
  - `total_elements` (`integer`)
  - `total_pages` (`integer`)

---

## 6. Códigos HTTP y contrato estándar de error

### 6.1 Matriz de códigos HTTP

| Código HTTP | Categoría | Cuándo se devuelve |
| --- | --- | --- |
| `200 OK` | Éxito | Consultas exitosas en `GET /api/v1/auditorias/{id}` y `GET /api/v1/auditorias`. |
| `201 Created` | Éxito / Resultado de negocio | Auditoría creada y persistida en `POST /api/v1/auditorias` (incluye `APROBADO_SIN_DISCREPANCIAS`, `APROBADO_CON_TOLERANCIA` y `NO_APROBADO`, incluso ante `EXTRACCION_INCONSISTENTE`, `PROVEEDOR_DISTINTO`, `IMPUESTO_NO_SOPORTADO_MVP` y `FACTURA_DUPLICADA`). Incluye header `Location`. |
| `400 Bad Request` | Error del cliente | Falta `factura` o `ordenes_compra`, se adjuntan múltiples `factura`, `tipo_comprobante` no válido, `id` con formato inválido o `page`/`size` fuera de rango. |
| `404 Not Found` | Error del cliente | El `auditoria_id` solicitado en `GET /api/v1/auditorias/{id}` no existe. |
| `413 Payload Too Large` | Error del cliente | Algún archivo o el total del `multipart/form-data` supera el límite configurable de tamaño en Spring Boot. |
| `415 Unsupported Media Type` | Error del cliente | Alguno de los archivos subidos no es un PDF válido (`application/pdf`) o el `Content-Type` del pedido no es `multipart/form-data`. |
| `422 Unprocessable Entity` | Error de contenido no soportado | Documento legible cuyo contenido queda fuera del soporte operativo antes de poder auditar (por ejemplo, moneda declarada distinta de `ARS`, como `USD`, o PDF vacío/corrupto sin páginas procesables). |
| `502 Bad Gateway` | Error de integración | Falló la llamada a Gemini API o la respuesta devuelta no respeta el esquema `DocumentoExtraido`. |
| `504 Gateway Timeout` | Error de integración | Tiempo de espera agotado al aguardar la extracción desde Gemini API. |

### 6.2 Formato único de error JSON

Toda respuesta `4xx` o `5xx` devuelve exactamente esta estructura:

- `codigo` (`string`, identificador técnico estable en `MAYUSCULAS_CON_GUIONES_BAJOS`, ej. `VALIDACION_ENTRADA`, `AUDITORIA_NO_ENCONTRADA`, `ARCHIVO_NO_SOPORTADO`, `MONEDA_NO_SOPORTADA`, `ERROR_EXTRACCION_IA`, `TIMEOUT_EXTRACCION_IA`)
- `mensaje` (`string`, descripción breve legible para el consumidor)
- `timestamp` (`string`, ISO-8601 UTC)
- `detalles` (`string[]`, lista de precisiones concretas; `[]` si no hay detalle adicional por campo)

---

## 7. Ejemplos anonimizados completos

Todos los valores a continuación son ficticios y están redondeados para ilustrar el formato exacto de entrada y salida.

### Ejemplo A — Salida cruda de Gemini (`DocumentoExtraido`) para una `FACTURA_A` ficticia

Incluye 1 fila `INFORMATIVA`, 1 `ITEM_REPUESTO` con formato argentino (`"10.000,00"`), 1 fila `SUBTOTAL_ARRASTRADO` (`Transporte` en página 2, que Java ignora) y 1 fila `FLETE` (`"0,01"`, que Java clasificará como `FLETE_SIMBOLICO`):

```json
{
  "rol_documento": "FACTURA_A",
  "tipo_comprobante": "MERCADERIA_FACTURA_A",
  "proveedor": {
    "cuit": "30-00000000-7",
    "razon_social": "Proveedor Ejemplo S.A."
  },
  "numero_documento": "00000050",
  "punto_venta": "0001",
  "fecha_emision": "15/12/2026",
  "fecha_vencimiento_pago": "14/01/2027",
  "fecha_vencimiento_cae": "25/12/2026",
  "estado_cabecera": null,
  "moneda": "$",
  "ocs_referenciadas": ["OC-0100"],
  "remitos_referenciados": ["REM-0001-00000020"],
  "items": [
    {
      "tipo_fila_extraida": "INFORMATIVA",
      "codigo_proveedor": null,
      "sku_interno": null,
      "descripcion": "Ref. Orden de Compra: OC-0100",
      "unidad": null,
      "cantidad": null,
      "cantidad_recibida": null,
      "precio_unitario": null,
      "subtotal_linea": null
    },
    {
      "tipo_fila_extraida": "ITEM_REPUESTO",
      "codigo_proveedor": "COD-01",
      "sku_interno": null,
      "descripcion": "[COD-01] Repuesto Ejemplo A",
      "unidad": "Unidades",
      "cantidad": "2",
      "cantidad_recibida": null,
      "precio_unitario": "5.000,00",
      "subtotal_linea": "10.000,00"
    },
    {
      "tipo_fila_extraida": "SUBTOTAL_ARRASTRADO",
      "codigo_proveedor": null,
      "sku_interno": null,
      "descripcion": "Transporte",
      "unidad": null,
      "cantidad": null,
      "cantidad_recibida": null,
      "precio_unitario": null,
      "subtotal_linea": "10.000,00"
    },
    {
      "tipo_fila_extraida": "FLETE",
      "codigo_proveedor": null,
      "sku_interno": null,
      "descripcion": "Flete y acarreo",
      "unidad": null,
      "cantidad": "1",
      "cantidad_recibida": null,
      "precio_unitario": "0,01",
      "subtotal_linea": "0,01"
    }
  ],
  "impuestos": [
    {
      "tipo": "IVA",
      "alicuota": "21%",
      "importe": "2.100,00"
    }
  ],
  "subtotal_neto": "10.000,01",
  "total": "12.100,01"
}
```

### Ejemplo B — `POST /api/v1/auditorias` y respuesta `201 Created` (`NO_APROBADO`)

**Request (`multipart/form-data`):**

```http
POST /api/v1/auditorias HTTP/1.1
Host: localhost:8080
Content-Type: multipart/form-data; boundary=----TramaBoundary

------TramaBoundary
Content-Disposition: form-data; name="tipo_comprobante"

MERCADERIA_FACTURA_A
------TramaBoundary
Content-Disposition: form-data; name="factura"; filename="FA-A-0001-00000050.pdf"
Content-Type: application/pdf

<binario PDF de Factura A ficticia>
------TramaBoundary
Content-Disposition: form-data; name="ordenes_compra"; filename="OC-0100.pdf"
Content-Type: application/pdf

<binario PDF de OC ficticia>
------TramaBoundary
Content-Disposition: form-data; name="remitos"; filename="REM-0001-00000020.pdf"
Content-Type: application/pdf

<binario PDF de Remito ficticio>
------TramaBoundary--
```

**Response (`201 Created`):**

```http
HTTP/1.1 201 Created
Location: /api/v1/auditorias/550e8400-e29b-41d4-a716-446655440000
Content-Type: application/json
```

```json
{
  "auditoria_id": "550e8400-e29b-41d4-a716-446655440000",
  "fecha_auditoria": "2026-12-26T19:30:00Z",
  "tipo_comprobante": "MERCADERIA_FACTURA_A",
  "veredicto_global": "NO_APROBADO",
  "metadatos_lote": {
    "proveedor_cuit": "30000000007",
    "proveedor_validado_por_respaldo": false,
    "cantidad_ocs": 1,
    "cantidad_remitos": 1,
    "moneda": "ARS"
  },
  "documentos_procesados": [
    {
      "rol": "FACTURA_A",
      "archivo": "FA-A-0001-00000050.pdf",
      "numero_documento": "FA-A-0001-00000050",
      "ocs_referenciadas": ["OC-0100"],
      "remitos_referenciados": ["REM-0001-00000020"]
    },
    {
      "rol": "ORDEN_COMPRA",
      "archivo": "OC-0100.pdf",
      "numero_documento": "OC-0100",
      "ocs_referenciadas": [],
      "remitos_referenciados": []
    },
    {
      "rol": "REMITO",
      "archivo": "REM-0001-00000020.pdf",
      "numero_documento": "REM-0001-00000020",
      "ocs_referenciadas": ["OC-0100"],
      "remitos_referenciados": []
    }
  ],
  "hallazgos": [
    {
      "codigo_hallazgo": "REDONDEO_TOLERADO",
      "impacto_veredicto": "APROBADO_CON_TOLERANCIA",
      "codigo_proveedor": "COD-01",
      "campo": "precio_unitario",
      "valor_oc": "2500.50",
      "valor_remito": null,
      "valor_factura": "2500.52",
      "diferencia_absoluta": "0.02",
      "diferencia_porcentual": null,
      "mensaje_factual": "Diferencia de precio unitario de 0.02 ARS para COD-01 dentro de la tolerancia configurada (0.05 ARS)."
    },
    {
      "codigo_hallazgo": "DESVIO_PRECIO",
      "impacto_veredicto": "NO_APROBADO",
      "codigo_proveedor": "COD-02",
      "campo": "precio_unitario",
      "valor_oc": "10000.00",
      "valor_remito": null,
      "valor_factura": "7600.00",
      "diferencia_absoluta": "-2400.00",
      "diferencia_porcentual": "-24.00",
      "mensaje_factual": "El precio unitario facturado (7600.00 ARS) difiere del precio de la OC (10000.00 ARS) en -2400.00 ARS (-24.00%), superando la tolerancia configurada (0.05 ARS)."
    }
  ]
}
```

### Ejemplo C — `GET /api/v1/auditorias?page=0&size=20` (`200 OK`)

```json
{
  "items": [
    {
      "auditoria_id": "550e8400-e29b-41d4-a716-446655440000",
      "fecha_auditoria": "2026-12-26T19:30:00Z",
      "tipo_comprobante": "MERCADERIA_FACTURA_A",
      "proveedor_cuit": "30000000007",
      "veredicto_global": "NO_APROBADO",
      "cantidad_hallazgos": 2
    },
    {
      "auditoria_id": "661f9511-f30c-42e5-b827-557766550001",
      "fecha_auditoria": "2026-12-26T18:10:00Z",
      "tipo_comprobante": "MERCADERIA_FACTURA_A",
      "proveedor_cuit": "30000000007",
      "veredicto_global": "APROBADO_SIN_DISCREPANCIAS",
      "cantidad_hallazgos": 0
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 2,
  "total_pages": 1
}
```

### Ejemplo D — Error `400 Bad Request` por falta de `ordenes_compra`

```json
{
  "codigo": "VALIDACION_ENTRADA",
  "mensaje": "La solicitud de auditoría no cumple con los documentos obligatorios.",
  "timestamp": "2026-12-26T19:35:00Z",
  "detalles": [
    "El campo 'ordenes_compra' es obligatorio y debe incluir al menos un archivo PDF."
  ]
}
```

---

## 8. Consideraciones de seguridad, versionado y evolución (Fase 2)

### Seguridad y privacidad
- **Gestión de secretos:** la clave de Gemini API y las credenciales de PostgreSQL se inyectan exclusivamente por variables de entorno (nunca hardcodeadas ni versionadas).
- **Logs sin datos sensibles:** queda prohibido registrar en logs el contenido binario o el texto crudo extraído de los PDFs, CUIT reales, CAE, precios reales o datos identificables de proveedores; los logs técnicos solo deben registrar `auditoria_id`, códigos HTTP, latencias, códigos de error y métricas agregadas.
- **Límites de carga:** configurar topes explícitos de tamaño por archivo y por request en Spring Boot (`413 Payload Too Large`) y validar el tipo MIME/cabecera PDF (`415 Unsupported Media Type`) antes de reenviar contenido a Gemini API.

### Versionado y evolución hacia Fase 2
- **Versionado por URL (`/api/v1`):** todos los endpoints del MVP viven bajo `/api/v1/auditorias`.
- **Evolución aditiva sin romper `/api/v1`:**
  - Nuevos valores en el enum `tipo_comprobante` (por ejemplo, servicios recurrentes, fletes independientes o comprobantes B/C).
  - Campos opcionales aditivos en la respuesta de auditoría o dentro de cada elemento de `hallazgos[]` (por ejemplo, `match_score`, `criticidad` y `resolucion_sugerida` previstos en Fase 2 en [`docs/01-prd.md`](./01-prd.md)).
- **Cambios incompatibles:** cualquier modificación que elimine campos, cambie tipos o altere la semántica base del contrato exigirá publicar una nueva versión (`/api/v2/auditorias`).
