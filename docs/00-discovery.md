# Relevamiento (Discovery) — Proyecto Trama

> **Aviso de privacidad y confidencialidad:** Este documento resume el relevamiento inicial (*Discovery*) para el caso de estudio real **DisCor** (distribuidora de autopartes), gestionado junto al estudio **Eje Z**. Está autorizado nombrar públicamente a **DisCor** y a **Eje Z**, pero queda estrictamente prohibido incluir PII o datos comerciales sensibles: aquí **no figuran** CUIT, CAE, direcciones, razones sociales de proveedores reales, números de factura u órdenes de compra reales, códigos de repuestos reales ni montos exactos. Todos los patrones técnicos están anonimizados y las muestras reales censuradas permanecen exclusivamente en local dentro de `datasets/private/` (excluida por `.gitignore`).

---

## 1. Objetivo, contexto y alcance

**Trama** es un sistema backend de conciliación y auditoría documental automática desarrollado a partir del caso de estudio real de **DisCor**, gestionado a través del estudio **Eje Z**. Su objetivo es automatizar el control de comprobantes de compra contra órdenes de compra (y remitos cuando correspondan), detectando desvíos aritméticos, de precios, de cantidades y de correspondencia entre documentos.

### Alcance del MVP (Fase 1)
- **Documentos incluidos:** únicamente **Facturas A de repuestos** (mercadería para reventa), clasificadas bajo el tipo conceptual `MERCADERIA_FACTURA_A`.
- **Cruce documental:** Facturas A de proveedores cruzadas contra **órdenes de compra (OC)** exportadas del ERP de DisCor, con **remitos opcionales**.
- **Enfoque de entrega:** *vertical slice* de punta a punta que valide el circuito completo (ingesta, extracción estructurada, conciliación determinística y reporte de hallazgos).

### Fuera de alcance (Fase 2 / Backlog)
- Auditoría de facturas de servicios recurrentes (por ejemplo, servidor o infraestructura).
- Fletes independientes.
- Comprobantes tipo B y C.
- **Criterio *YAGNI*:** dejar contemplado conceptualmente el tipo de comprobante en el modelo de dominio, sin programar ni sobre-diseñar casos de Fase 2 durante el MVP.

### Stack tecnológico definido
- **Backend:** Java + Spring Boot, utilizando `BigDecimal` para todos los cálculos monetarios.
- **Persistencia:** PostgreSQL.
- **Extracción documental:** Gemini API con salida estructurada (JSON Schema), enviando las páginas de forma visual.
- **Infraestructura y control de versiones:** Docker, Git y GitHub.

---

## 2. Respuestas a las 7 preguntas clave del relevamiento

> **Aclaración de circuito:** los documentos analizados corresponden a **compras a proveedores** (órdenes de compra emitidas por DisCor y Facturas A recibidas de sus proveedores).

En cada punto se distingue entre lo **Confirmado**, lo **Observado en muestras** y lo **Pendiente de validar** con DisCor:

1. **Volumen mensual y formatos**
   - **Observado en muestras:** PDFs exportados directamente desde ERPs (tanto Facturas A de proveedores como OC del ERP de DisCor).
   - **Pendiente de validar:** volumen mensual aproximado de comprobantes/lotes y si también ingresan documentos por otros formatos o canales (fotos, correo electrónico, WhatsApp).

2. **Flujo actual (As-Is), responsable y tiempo manual**
   - **Pendiente de validar:** cómo se ejecuta hoy el control de compras en DisCor, quién es la persona responsable de la auditoría y cuánto tiempo manual demanda cada lote.

3. **Relación entre documentos**
   - **Observado en muestras:** la relación **NO es 1:1:1**. Se observaron entregas parciales, una misma factura que combina ítems provenientes de distintas OC junto con repuestos que no figuran en ninguna OC cruzada y cantidades facturadas mayores a las pedidas, además de facturas que referencian múltiples remitos.
   - **Pendiente de validar:** frecuencia real de estos descalces y criterio operativo de aprobación.

4. **Comprobantes, alícuotas de IVA, percepciones, descuentos y monedas**
   - **Confirmado / Observado en muestras:** el MVP contempla solo Factura A (`MERCADERIA_FACTURA_A`), con alícuota de IVA del **21%** y moneda **ARS (`$`)**. El ERP actual de DisCor no registra de forma consistente descuentos comerciales o financieros otorgados por proveedores (por ejemplo, pago contado o pago anticipado) dentro de las OC.
   - **Pendiente de validar:** existencia de otras alícuotas de IVA, percepciones (por ejemplo, IIBB) y compras en USD u otras monedas.

5. **Coincidencia de códigos de pieza/OEM y descripciones**
   - **Observado en muestras:** las descripciones se repiten entre códigos distintos o aparecen truncadas en las OC; asimismo, las OC mezclan el SKU interno con el código del proveedor.
   - **Llave de cruce propuesta:** **CUIT normalizado** del proveedor (evitando variaciones de razón social) + **`codigo_proveedor` tratado como string** (para preservar formatos alfanuméricos, guiones o ceros a la izquierda).
   - **Pendiente de validar:** cómo coinciden estos códigos en los remitos.

6. **Errores reales frecuentes y plazos de pago**
   - **Observado en muestras:**
     - Desvíos de precio del orden de `~24%` por debajo del precio de la OC (compatibles con descuentos no reflejados en el ERP y distintos del 21% de IVA).
     - Estado de cabecera `Completada` engañoso en OC que registran `0` unidades recibidas.
     - Unidades extra facturadas por encima de lo pedido e ítems sin OC asociada.
     - Redondeos inevitables de centavos en cálculos por línea y de IVA.
     - Ítem simbólico de flete (`$ 0,01`) y fila de subtotal arrastrado en comprobantes multipágina.
     - Plazo de pago observado en las 3 facturas analizadas: **30 días** (separado e independiente de la fecha de vencimiento del CAE).
   - **Pendiente de validar:** ocurrencia de facturas duplicadas y otros plazos de pago habituales.

7. **Confidencialidad y uso de nombre / alias**
   - **Confirmado:** se puede nombrar públicamente a **DisCor** (y al estudio **Eje Z**) en el repositorio y en el portafolio. Queda prohibido subir comprobantes reales o cualquier dato identificable o sensible de proveedores y operaciones comerciales.

---

## 3. Patrones y trampas técnicas detectadas (anonimizado)

El análisis de las muestras iniciales expuso patrones recurrentes que condicionan tanto la extracción como el motor de conciliación:

- **Formatos numéricos invertidos y diferencias de estructura:**
  - Las Facturas A usan formato numérico argentino (`.` para miles y `,` para decimales).
  - Las OC exportadas del ERP usan `.` como separador decimal sin separador de miles, sin símbolo de moneda y sin totales ni IVA al pie (sus precios unitarios figuran sin IVA).
- **Redondeos inevitables de centavos en ERPs de proveedores:**
  - Se detectaron variaciones de `±$ 0,02` en el cálculo de importes por línea y de `-$ 0,01` en el IVA calculado y sumado línea por línea respecto del 21% calculado sobre el subtotal global.
- **Filas engañosas en tablas de ítems:**
  - Coexisten ítems reales de monto simbólico —como un concepto de flete de `$ 0,01`— con filas de control multipágina como `Transporte` al inicio de la página 2, que representan un subtotal arrastrado (*carry-forward*) de la página previa y **no deben sumarse** al total ni tratarse como un repuesto.
- **Filas informativas intercaladas y códigos embebidos:**
  - Algunas tablas intercalan filas puramente informativas (por ejemplo, referencias internas a una OC).
  - La ubicación del código de producto varía según el documento: en algunos aparece embebido dentro de la descripción (`[COD] Descripción...`) y en otros en una columna dedicada.
- **Capa de texto poco confiable en PDFs:**
  - Se observaron homóglifos no latinos en la capa de texto embebida y celdas de cantidad vacías que en ciertos casos solo pueden deducirse aritméticamente (`Total ÷ Precio`). Esto justifica diseñar la extracción enviando las páginas visualmente a **Gemini API** con **JSON Schema** estricto, evitando depender únicamente de parsers de texto plano.
- **Múltiples fechas de vencimiento, formatos mixtos y unidades opcionales:**
  - Coexisten dos fechas de vencimiento distintas (`fecha_vencimiento_pago` y `fecha_vencimiento_cae`) expresadas en formatos heterogéneos (`dd/mm/yy`, `d/m/yyyy`, `dd/mm/yyyy`), que deben normalizarse a **ISO-8601 (`YYYY-MM-DD`)**.
  - Las unidades de medida son opcionales y variables (`Unidades`, `Horas` o ausente).

---

## 4. Estado de las muestras recolectadas

- **Inventario actual:** **6 documentos reales censurados** (**3 Facturas A** + **3 Órdenes de Compra**).
- **Resguardo:** almacenados exclusivamente en entorno local dentro de `datasets/private/`, carpeta excluida del control de versiones en `.gitignore`.
- **Carácter parcial:** se trata de una recolección inicial parcial; resta incorporar **remitos sueltos** y ampliar el conjunto a **5–10 lotes completos** en cuanto exista disponibilidad operativa con DisCor.

---

## 5. Estrategia de avance sin bloqueos (datos sintéticos)

Para no bloquear la implementación mientras se validan las reglas de negocio pendientes con DisCor, el desarrollo del MVP avanzará sobre un **dataset sintético controlado** en `datasets/synthetic/` (a generar en una tarea posterior).

Este dataset replicará de forma 100% ficticia la estructura documental, los formatos numéricos invertidos y las trampas técnicas reales detectadas en las muestras (redondeos de centavos, fila `Transporte` arrastrada, flete simbólico, cruces N:M, homóglifos y celdas vacías), permitiendo validar reglas y hallazgos con DisCor directamente sobre un **MVP funcional**.

---

## 6. Supuestos de trabajo actuales

Hasta confirmar los puntos abiertos con DisCor, el diseño y la implementación se apoyarán en los siguientes supuestos operativos:

- **Motor determinístico en `BigDecimal`:** todos los cálculos financieros y validaciones aritméticas se ejecutarán en backend con `BigDecimal` y una **tolerancia configurable** para absorber redondeos inevitables de centavos.
- **Desvíos de precio como alerta informativa (`ALERTA_PRECIO`):** las diferencias entre el precio facturado y el precio de OC se reportarán inicialmente como `ALERTA_PRECIO` indicando el porcentaje exacto de desvío, sin hardcodear fórmulas de descuento que aún no fueron confirmadas por negocio.
- **Control línea por línea:** los estados de cabecera de las OC (como `Completada`) se considerarán únicamente información contextual; la conciliación y auditoría se ejecutará **línea por línea**.

---

## 7. Preguntas abiertas para validar con DisCor

1. **Volumen mensual y canales de ingreso:** ¿Cuál es el volumen mensual aproximado de facturas/lotes y por qué canales ingresan además de PDFs de ERP (correo electrónico, WhatsApp, fotos, papel)?
2. **Flujo actual (As-Is), responsable y tiempo manual:** ¿Cómo es hoy el proceso de revisión de compras, quién es responsable y cuánto tiempo promedio insume controlar cada lote?
3. **Alícuotas, percepciones, monedas, duplicados y plazos:** ¿Existen otras alícuotas de IVA, percepciones (ej. IIBB), compras en USD u otras monedas, casos frecuentes de facturas duplicadas u otros plazos de pago habituales además de 30 días?
4. **Política de descuentos por proveedor:** ¿Qué tipos de descuentos manejan con proveedores (contado, pronto pago, volumen, etc.) y cuáles deben considerarse válidos frente a cobros incorrectos?
5. **Estado `Completada` con `0` unidades recibidas:** ¿En qué situaciones operativas una OC figura como `Completada` en el ERP teniendo ítems con `0` unidades recibidas?
6. **Criterio ante descalces entre facturas y OC:** ¿Con qué frecuencia ocurren y bajo qué criterio se aprueban facturas que mezclan varias OC, agregan unidades extra o incluyen repuestos sin OC asociada?
7. **Exportación estructurada desde el ERP:** ¿El ERP de DisCor permite exportar las OC en formato `.csv` o `.xlsx` además de PDF?
8. **Columna de precio unitario descontado:** ¿Qué representa exactamente la columna de precio unitario ya descontado en las facturas de los proveedores que la incluyen?
