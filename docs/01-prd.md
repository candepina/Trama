# Documento de Requerimientos de Producto (PRD) — Proyecto Trama

> **Nota de contexto y privacidad:** Este documento define los requerimientos de producto para el MVP de **Trama**, construido sobre el caso de estudio real **DisCor** (distribuidora de autopartes) junto al estudio **Eje Z**. No contiene PII ni datos comerciales reales; el relevamiento base y los patrones técnicos anonimizados se encuentran en [`docs/00-discovery.md`](./00-discovery.md).

---

## 1. Resumen ejecutivo y problema

**Trama** es un sistema de conciliación y auditoría documental automática desarrollado para el caso de estudio real de **DisCor** (distribuidora de autopartes), junto al estudio **Eje Z**.

En el circuito de compras a proveedores, la revisión manual de facturas contra órdenes de compra (y remitos) consume tiempo operativo y resulta propensa a pasar por alto desvíos relevantes: diferencias de precio originadas por descuentos no cargados en el ERP de DisCor, cantidades facturadas por encima de lo pedido, repuestos incluidos sin orden de compra previa o recepciones incompletas que quedan ocultas tras estados administrativos engañosos.

Trama automatiza esa auditoría comparando los documentos de cada lote línea por línea, devolviendo un veredicto claro y un desglose verificable de cada diferencia detectada. El relevamiento completo y los hallazgos observados sobre muestras reales censuradas están documentados en [`docs/00-discovery.md`](./00-discovery.md).

---

## 2. Usuarios objetivo (Personas)

- **Usuario operativo / administrativo de DisCor:** carga los documentos que integran un lote de compra y revisa el veredicto global junto con el desglose de desvíos para decidir si aprueba la factura para pago o inicia un reclamo al proveedor.
- **Soporte técnico / Eje Z:** configura parámetros operativos (como las tolerancias permitidas), supervisa el funcionamiento general y mantiene la plataforma.

> **Alcance de acceso en el MVP:** la primera versión **no incluye autenticación multiusuario ni gestión compleja de roles**.

---

## 3. Alcance: MVP (Fase 1) vs. Fuera de alcance (Fase 2 / Backlog)

### En alcance — MVP (Fase 1)
- **Tipo de comprobante:** únicamente comprobantes `MERCADERIA_FACTURA_A` (Facturas A por compras de repuestos / mercadería para reventa a proveedores).
- **Carga separada y explícita por documento:** **Orden de Compra (OC)** y **Factura A** como entradas obligatorias, más **Remito** como entrada opcional.
- **Relaciones documentales reales (N:M):** soporte para casos no lineales donde una misma factura agrupa ítems de varias OC, referencia múltiples remitos o refleja entregas parciales y líneas adicionales.
- **Veredicto global en 3 estados:**
  - `APROBADO_SIN_DISCREPANCIAS`: coincidencia exacta entre los documentos auditados.
  - `APROBADO_CON_TOLERANCIA`: solo existen diferencias menores cubiertas por la tolerancia configurada (por ejemplo, redondeos de centavos).
  - `NO_APROBADO`: existen desvíos fuera de tolerancia que requieren revisión humana o reclamo.
- **Desglose factual por campo e ítem:** detalle comparativo con los valores presentes en cada documento del lote y la diferencia exacta calculada.

### Fuera de alcance del MVP — Fase 2 / Backlog
- **Evaluación de criticidad por desvío y resolución detallada sugerida:** diferenciar el impacto económico y operativo según el tipo de discrepancia. A modo conceptual, recibir 6 unidades habiendo pedido y pagado 5 representaría una discrepancia de baja criticidad (favorable en costo, aunque relevante para control de stock), mientras que recibir 4 unidades habiendo pedido y pagado 5 sería una discrepancia crítica por perjuicio económico directo.
- **Porcentaje de coincidencia (*match score*):** indicador porcentual global de cuán de acuerdo están los documentos entre sí.
- **Otros tipos de comprobantes y gastos:** facturas de servicios recurrentes (por ejemplo, servidor o infraestructura, sin OC ni remito), fletes independientes y comprobantes tipo B o C.
- **Clasificación automática de documentos:** identificar automáticamente qué tipo de comprobante es cada archivo si se subieran mezclados sin etiquetar.
- **Canales externos, integraciones y frontend avanzado:** ingesta automática desde correo electrónico o WhatsApp, integración directa con el ERP de DisCor, gestión de pagos y una vista web avanzada (si más adelante se incorpora una vista mínima de apoyo, se hará con HTML/CSS/SASS y JavaScript básico).

> **Criterio *YAGNI*:** el diseño contemplará conceptualmente el atributo `tipo_comprobante` para facilitar la evolución futura, sin programar ninguna funcionalidad de Fase 2 durante el MVP.

---

## 4. Historias de usuario del MVP

### HU-01 — Carga explícita de documentos de un lote
- **Como** usuario administrativo de DisCor, **quiero** cargar por separado las órdenes de compra, la Factura A y, cuando corresponda, los remitos de un lote, **para** que el sistema identifique sin ambigüedad el rol de cada documento.
- **Criterios de aceptación:**
  - El sistema requiere al menos una OC y una Factura A para procesar un lote y acepta uno o más remitos de forma opcional.
  - Permite asociar múltiples OC a una misma Factura A dentro del mismo lote (relación N:M).
  - Si falta un documento obligatorio, la solicitud se rechaza indicando claramente qué falta.

### HU-02 — Veredicto global accionable en 3 estados
- **Como** usuario administrativo de DisCor, **quiero** obtener un veredicto global claro sobre el lote auditado, **para** saber de inmediato si la factura puede aprobarse o si requiere revisión/reclamo.
- **Criterios de aceptación:**
  - Emite `APROBADO_SIN_DISCREPANCIAS` cuando todos los campos e ítems coinciden exactamente.
  - Emite `APROBADO_CON_TOLERANCIA` cuando las únicas diferencias detectadas caen dentro de las tolerancias configuradas.
  - Emite `NO_APROBADO` cuando existe al menos un desvío fuera de tolerancia (en precio, cantidad, correspondencia de ítems o consistencia documental).

### HU-03 — Desglose factual por campo e ítem
- **Como** usuario administrativo de DisCor, **quiero** visualizar el desglose campo por campo e ítem por ítem con los valores de cada documento y sus diferencias, **para** verificar con precisión qué falló antes de aprobar o reclamar.
- **Criterios de aceptación:**
  - Expone, para cada línea comparada, el valor en la OC, el valor en el remito (si fue cargado), el valor en la Factura A y la diferencia exacta.
  - Identifica de forma explícita desvíos de precio (informando el desvío porcentual), diferencias de cantidad e ítems facturados sin OC asociada.
  - Evalúa cada ítem de forma individual sin dar por válida una recepción solo por el estado de cabecera de la OC.

### HU-04 — Tolerancia a redondeos y facturas multipágina sin falsas alarmas
- **Como** usuario administrativo de DisCor (y soporte técnico de Eje Z), **quiero** que el sistema tolere redondeos menores de centavos e ignore filas de control o informativas en facturas multipágina, **para** evitar falsos rechazos que ralenticen la operación.
- **Criterios de aceptación:**
  - Los redondeos de centavos dentro del margen configurado no provocan `NO_APROBADO` y quedan reflejados bajo `APROBADO_CON_TOLERANCIA`.
  - Las filas de subtotal arrastrado entre páginas y las filas meramente informativas no se suman al total ni se reportan como ítems sin OC.
  - Los conceptos reales de monto simbólico incluidos en la factura se distinguen de los subtotales arrastrados.

### HU-05 — Consulta de histórico básico y trazabilidad
- **Como** usuario administrativo de DisCor o soporte técnico de Eje Z, **quiero** consultar los resultados guardados de auditorías previas, **para** contar con trazabilidad ante dudas internas o reclamos a proveedores.
- **Criterios de aceptación:**
  - Cada auditoría procesada queda registrada con su identificador, marca temporal, veredicto global y desglose completo.
  - Es posible recuperar posteriormente una auditoría por su identificador obteniendo el mismo veredicto y detalle emitido originalmente.

---

## 5. Flujo principal de uso (punta a punta)

1. **Carga separada del lote:** el usuario sube la(s) Orden(es) de Compra y la Factura A (obligatorios), más los Remitos asociados si los hubiera (opcionales), declarando el tipo de cada documento.
2. **Extracción visual estructurada:** el sistema procesa visualmente cada página mediante la API de Gemini con salida estructurada, obteniendo los datos de cabecera, fechas, importes e ítems.
3. **Normalización de formatos:** se unifican formatos numéricos invertidos entre facturas y OC, se estandarizan las fechas (separando vencimiento de pago y vencimiento de CAE) y se normalizan los identificadores de proveedor y producto.
4. **Cruce línea por línea y auditoría determinística:** el backend ejecuta con `BigDecimal` la validación aritmética interna, el cruce N:M ítem por ítem entre los documentos del lote y la evaluación frente a tolerancias configurables.
5. **Entrega y resguardo del resultado:** el sistema persiste la auditoría y devuelve el veredicto global junto con el desglose factual de campos, ítems y diferencias encontradas.

---

## 6. Requerimientos funcionales (RF)

### Must have (obligatorios para el MVP)
- **RF-01 — Carga explícita por rol documental:** recibir por separado OC (obligatorio), Factura A (obligatorio) y Remito (opcional), asociando el lote al tipo `MERCADERIA_FACTURA_A`.
- **RF-02 — Procesamiento multipágina y filtrado de filas de control:** leer facturas de una o más páginas ignorando subtotales arrastrados entre páginas y filas puramente informativas intercaladas en las tablas de ítems.
- **RF-03 — Normalización de formatos numéricos y fechas:** interpretar correctamente formatos numéricos invertidos entre Facturas A y OC del ERP, y normalizar fechas heterogéneas diferenciando la fecha de vencimiento de pago de la fecha de vencimiento de CAE.
- **RF-04 — Validación aritmética interna previa:** comprobar la consistencia básica de importes, subtotales, impuestos y totales antes de aceptar como confiable la extracción generada por la IA.
- **RF-05 — Cruce robusto N:M línea por línea:** vincular documentos mediante CUIT normalizado del proveedor y código de proveedor tratado como texto, soportando múltiples OC y remitos por factura, sin confiar únicamente en el estado de cabecera de la OC.
- **RF-06 — Tolerancias configurables de redondeo:** aplicar tolerancias parametrizables para absorber redondeos inevitables de centavos sin disparar falsas alarmas.
- **RF-07 — Veredicto global en 3 estados:** emitir exclusivamente uno de los tres veredictos definidos (`APROBADO_SIN_DISCREPANCIAS`, `APROBADO_CON_TOLERANCIA`, `NO_APROBADO`).
- **RF-08 — Desglose factual por campo e ítem:** informar para cada campo e ítem evaluado el valor en OC, el valor en remito (cuando aplique), el valor en Factura A y la diferencia calculada.
- **RF-09 — Persistencia y consulta básica:** almacenar el resultado y desglose de cada conciliación para permitir su consulta posterior.

### Could have (deseables, no bloqueantes)
- **RF-10 — Detección básica de posibles facturas duplicadas:** advertir si ya se procesó previamente una factura con el mismo proveedor y numeración.
- **RF-11 — Vista web mínima de operación y prueba:** interfaz liviana en HTML/CSS/SASS y JavaScript básico para cargar documentos y leer el veredicto y desglose sin necesidad de usar un cliente API.

> **Referencia a especificaciones técnicas:** las reglas numéricas, umbrales exactos y casos borde se definirán en `docs/02-domain-rules.md` (Issue #5), y los contratos de endpoints y esquemas de datos en `docs/03-api-contract.md` (Issue #4).

---

## 7. Requerimientos no funcionales (RNF)

- **RNF-01 — Exactitud monetaria determinística:** la IA se utiliza únicamente para extraer información visual de los documentos; todo cálculo monetario, comparación y decisión de veredicto se ejecuta en backend Java con `BigDecimal`, garantizando resultados exactos y reproducibles.
- **RNF-02 — Privacidad y seguridad:** no se almacenan documentos reales ni PII en el repositorio público (las muestras reales censuradas permanecen exclusivamente en local dentro de `datasets/private/`, excluida en `.gitignore`). Las credenciales y claves de API se gestionan solo mediante variables de entorno, y los logs no deben exponer datos sensibles.
- **RNF-03 — Reproducibilidad y facilidad de prueba:** entorno local reproducible mediante Docker y PostgreSQL, con pruebas automatizadas ejecutadas sobre un dataset sintético controlado y respuestas simuladas (*mocks*) para no depender de llamadas reales a Gemini API en cada ejecución de tests.
- **RNF-04 — Extensibilidad:** arquitectura preparada para sumar nuevos valores de `tipo_comprobante` y un módulo futuro de evaluación de criticidad, resolución sugerida y *match score* sin reescribir el motor central de conciliación.

---

## 8. Criterios de éxito del MVP

El MVP se considerará exitoso cuando cumpla los siguientes indicadores observables:

- **Validación completa sobre dataset sintético controlado:** ejecutar satisfactoriamente un conjunto sintético que replique las trampas reales documentadas en [`docs/00-discovery.md`](./00-discovery.md), obteniendo los veredictos y desgloses esperados en cada escenario:
  1. Lote con coincidencia exacta (`APROBADO_SIN_DISCREPANCIAS`).
  2. Lote con redondeos inevitables de centavos e ítem real de flete simbólico (`APROBADO_CON_TOLERANCIA`).
  3. Lote con desvío porcentual de precio compatible con descuento no registrado en el ERP (`NO_APROBADO` con desvío factual reportado).
  4. Cruce N:M con ítems faltantes/sin OC, cantidades extra y estado de cabecera de OC engañoso (`NO_APROBADO` con desglose línea por línea).
  5. Factura multipágina con fila de subtotal arrastrado y filas informativas ignoradas correctamente.
  6. Lote con remito opcional incluido en el cruce.
- **Cero errores de cálculo por punto flotante** en toda la suite automatizada.
- **Demo funcional reproducible** disponible en entorno local para presentar a DisCor y validar reglas finas de negocio sobre casos concretos.

> **Métrica pendiente:** el ahorro de tiempo real respecto del proceso manual actual (*As-Is*) queda pendiente de medición una vez relevado el tiempo promedio actual con DisCor.

---

## 9. Riesgos, supuestos y dependencias

### Riesgos principales y mitigaciones
- **Errores de lectura visual de la IA:** una extracción incompleta o mal leída podría inducir falsos desvíos o falsas aprobaciones. *Mitigación:* ejecutar una validación aritmética interna de subtotales, impuestos y totales antes de aceptar la extracción como confiable.
- **Falsas alarmas por descuentos comerciales no registrados en el ERP de DisCor:** diferencias habituales de precio por acuerdos comerciales podrían marcarse como error si se interpretan rígidamente. *Mitigación:* en el MVP se reporta el desvío de manera factual (incluyendo el porcentaje exacto) sin hardcodear fórmulas de descuento no confirmadas, hasta validar las reglas por proveedor con DisCor.
- **Costos, límites de cuota o latencia en pruebas con Gemini API:** depender de llamadas en vivo dificultaría el desarrollo y CI. *Mitigación:* utilizar respuestas guardadas / *mocks* en las pruebas automatizadas y reservar las llamadas reales para validaciones de integración acotadas.

### Supuestos
- El alcance inicial se centra en compras de mercadería con Factura A (`MERCADERIA_FACTURA_A`), moneda ARS e IVA 21%, sujeto a confirmación de excepciones con DisCor.
- Los estados de cabecera de las OC aportan contexto, pero la conciliación se decide siempre línea por línea.
- En el MVP, la decisión final de aprobar o reclamar ante un `NO_APROBADO` corresponde al equipo operativo de DisCor a partir del desglose factual de Trama.

### Dependencias
- Validación de las preguntas abiertas registradas en [`docs/00-discovery.md`](./00-discovery.md) junto con DisCor (volumen mensual, flujo actual *As-Is*, esquema de descuentos por proveedor, otras alícuotas/percepciones/monedas, manejo de remitos y exportación desde el ERP).
- Definición posterior de reglas de negocio detalladas (`docs/02-domain-rules.md`, Issue #5), contratos de API y JSON Schema (`docs/03-api-contract.md`, Issue #4) y creación del dataset sintético controlado (`datasets/synthetic/`).
