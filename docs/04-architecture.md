# Arquitectura Base y Diagramas — Proyecto Trama

> **Nota de contexto y privacidad:** Este documento reúne los diagramas de arquitectura del MVP de **Trama** (caso de estudio real **DisCor**, desarrollado junto al estudio **Eje Z**). No contiene PII ni datos comerciales reales.

---

## 1. Mapa de referencias y estado de diagramas

Este documento se apoya directamente en las definiciones y decisiones ya documentadas del proyecto:

- Relevamiento inicial y patrones anonimizados: [`docs/00-discovery.md`](./00-discovery.md)
- Requerimientos de producto y alcance del MVP: [`docs/01-prd.md`](./01-prd.md)
- Reglas de dominio, catálogo de hallazgos y casos borde: [`docs/02-domain-rules.md`](./02-domain-rules.md)
- JSON Schema común y contrato de API REST: [`docs/03-api-contract.md`](./03-api-contract.md)
- Registros de Decisiones de Arquitectura (ADRs): [`docs/adrs/README.md`](./adrs/README.md)

### Estado de diagramas planificados (Issue #3)

| Diagrama | Estado |
| --- | --- |
| C4 Nivel 1 — Contexto del sistema | Listo |
| C4 Nivel 2 — Contenedores | Listo |
| DER — Base de datos PostgreSQL | Listo |
| Secuencia — POST y GET `/api/v1/auditorias` | Listo |

---

## 2. Diagramas C4

### 2.1 Nivel 1 — Contexto del sistema (Trama MVP)

```mermaid
flowchart LR
    Usuario["Usuario operativo de DisCor<br/>[Persona]<br/>Carga comprobantes de compra<br/>y revisa resultados de auditoría."]
    Trama["Trama (MVP)<br/>[Sistema de software]<br/>Concilia Facturas A contra Órdenes<br/>de Compra y Remitos, detectando<br/>desvíos de precio y cantidad."]
    Gemini["Gemini API<br/>[Sistema de software externo]<br/>Lee páginas de documentos en formato<br/>visual y extrae datos estructurados."]

    Usuario -->|"Sube lotes de PDFs y consulta<br/>veredictos y hallazgos"| Trama
    Trama -->|"Envía páginas de comprobantes<br/>para extraer datos estructurados"| Gemini
```

#### Leyenda y alcance
- **`[Persona]`:** rol humano que opera Trama (sin detallar todavía si entra por Postman o por una vista web).
- **`[Sistema de software]`:** alcance del MVP (**Trama**); su arquitectura interna y base de datos propia se detallarán en el Nivel 2.
- **`[Sistema de software externo]`:** servicio de terceros consumido directamente por Trama (**Gemini API**). El ERP de DisCor no figura conectado porque en el MVP la exportación y carga de PDFs es manual.

### 2.2 Nivel 2 — Contenedores (Trama MVP)

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 45, "rankSpacing": 55}}}%%
flowchart LR
    Usuario["<b>Usuario operativo de DisCor</b><br/>[Persona]<br/>Carga lotes de PDFs y<br/>revisa resultados."]

    subgraph Trama["Sistema Trama (MVP) — Entorno Docker"]
        Web["<b>Vista web mínima</b><br/>[Contenedor: HTML/CSS/SASS + JS]<br/>Interfaz liviana para subir PDFs<br/>y consultar auditorías."]
        Api["<b>API Trama</b><br/>[Contenedor: Java + Spring Boot]<br/>Expone /api/v1/auditorias, normaliza,<br/>valida aritmética y cruza en N:M<br/>con BigDecimal."]
        Db[("<b>Base de datos Trama</b><br/>[Contenedor: PostgreSQL]<br/>Persiste auditorías, documentos<br/>y hallazgos (sin PDFs binarios).")]
    end

    Gemini["<b>Gemini API</b><br/>[Sistema de software externo]<br/>Lee páginas de PDFs visualmente<br/>y devuelve JSON crudo."]

    Usuario -->|"Opera desde<br/>el navegador"| Web
    Web -->|"Sube PDFs y consulta<br/>[HTTP/REST · multipart y JSON]"| Api
    Api -->|"Lee y persiste resultados<br/>[JDBC / SQL]"| Db
    Api -->|"Envía páginas y recibe<br/>DocumentoExtraido crudo<br/>[HTTPS / JSON Schema]"| Gemini

    classDef persona fill:#08427B,stroke:#052E56,color:#FFFFFF,stroke-width:1.5px
    classDef contenedor fill:#438DD5,stroke:#2E6295,color:#FFFFFF,stroke-width:1.5px
    classDef externo fill:#5C6773,stroke:#3D454D,color:#FFFFFF,stroke-width:1.5px

    class Usuario persona
    class Web,Api,Db contenedor
    class Gemini externo
    style Trama fill:none,stroke:#64748B,stroke-width:1.5px,stroke-dasharray: 6 4
```

#### Resumen de contenedores y responsabilidades

| Elemento | Tecnología | Responsabilidad principal | Rol en el MVP |
| --- | --- | --- | --- |
| **Vista web mínima** | HTML/CSS/SASS + JS básico | Interfaz liviana en el navegador para cargar PDFs por rol y leer el veredicto y los hallazgos (RF-11 en [`docs/01-prd.md`](./01-prd.md)). | Contenedor de presentación |
| **API Trama** | Java + Spring Boot (`BigDecimal`) | Expone `/api/v1/auditorias`, orquesta la extracción con Gemini, normaliza formatos, valida aritmética interna y ejecuta el cruce N:M determinístico ([ADR-001](./adrs/001-stack-backend-y-bigdecimal.md), [ADR-003](./adrs/003-frontera-ia-vs-motor-deterministico.md)). | Contenedor backend principal |
| **Base de datos Trama** | PostgreSQL | Persiste auditorías, metadatos de lote, documentos procesados y hallazgos para trazabilidad y consultas `GET` sin almacenar PDFs binarios. | Contenedor de persistencia |
| **Gemini API** *(externo)* | API REST multimodal (`responseJsonSchema`) | Lee páginas de PDFs visualmente y devuelve `DocumentoExtraido` con valores crudos; nunca calcula ni decide ([ADR-002](./adrs/002-extraccion-visual-gemini-strings-crudos.md)). | Dependencia externa |

#### Leyenda visual
- **Azul oscuro:** persona que opera el sistema.
- **Azul medio:** contenedores propios de **Trama** (desplegados en entorno reproducible con **Docker**). Durante desarrollo y pruebas técnicas, `API Trama` también puede invocarse directamente mediante clientes HTTP como Postman o `curl`.
- **Gris:** sistema externo consumido por la API.

#### Contenedor vs. Módulo vs. Clase (nivel de zoom C4)
Este diagrama corresponde estrictamente a **C4 Nivel 2 (Contenedores)**, por lo que **no dibuja módulos internos ni clases**:
- **Contenedor (Nivel 2 — lo que aparece aquí):** unidad ejecutable o almacén de datos independiente (`Vista web mínima`, `API Trama` y `Base de datos Trama`).
- **Módulo / Componente (Nivel 3 — vive *dentro* de un contenedor):** agrupación lógica dentro de `API Trama` (por ejemplo: controlador REST, cliente de extracción Gemini, normalizador, compuerta aritmética / motor determinístico y repositorio).
- **Clase (Nivel 4 — vive *dentro* de cada módulo):** unidad individual de código Java (por ejemplo: `AuditoriaController`, `NormalizadorImportes`, `MotorConciliacionService` o `Hallazgo`).

---

## 3. Modelo de datos (DER — PostgreSQL)

El esquema relacional del MVP se diseña con **3 tablas normalizadas hasta 3FN** (con desnormalizaciones controladas y explícitas para PostgreSQL en metadatos `JSONB` y contadores inmutables) que cubren de forma exacta los 3 endpoints de [`docs/03-api-contract.md`](./03-api-contract.md), los 10 atributos de cada hallazgo de [`docs/02-domain-rules.md`](./02-domain-rules.md) y el control opcional de duplicados (*Could have*), sin almacenar PDFs binarios ni tablas prematuras fuera del MVP.

```mermaid
erDiagram
    AUDITORIAS ||--|{ DOCUMENTOS_PROCESADOS : "contiene (1..N)"
    AUDITORIAS ||--o{ HALLAZGOS : "registra (0..N)"

    AUDITORIAS {
        uuid id PK "Identificador único (auditoria_id)"
        timestamptz fecha_auditoria "NOT NULL, UTC ISO-8601"
        varchar tipo_comprobante "NOT NULL, MERCADERIA_FACTURA_A"
        varchar veredicto_global "NOT NULL, 3 estados oficiales"
        varchar proveedor_cuit "NULL, 11 dígitos normalizados"
        boolean proveedor_validado_por_respaldo "NOT NULL, default false"
        varchar moneda "NOT NULL, ARS en MVP"
        integer cantidad_ocs "NOT NULL, mínimo 1"
        integer cantidad_remitos "NOT NULL, mínimo 0"
        integer cantidad_hallazgos "NOT NULL, mínimo 0"
    }

    DOCUMENTOS_PROCESADOS {
        uuid id PK "Identificador único"
        uuid auditoria_id FK "NOT NULL, ON DELETE CASCADE"
        varchar rol "NOT NULL, FACTURA_A / ORDEN_COMPRA / REMITO"
        varchar archivo "NOT NULL, nombre saneado sin binario"
        varchar punto_venta "NULL"
        varchar numero_documento "NULL"
        jsonb ocs_referenciadas "NOT NULL, array JSON de strings"
        jsonb remitos_referenciados "NOT NULL, array JSON de strings"
        jsonb payload_extraido "NULL, DocumentoExtraido crudo interno"
    }

    HALLAZGOS {
        uuid id PK "Identificador único"
        uuid auditoria_id FK "NOT NULL, ON DELETE CASCADE"
        varchar codigo_hallazgo "NOT NULL, catálogo de 13 códigos"
        varchar impacto_veredicto "NOT NULL, 3 niveles de impacto"
        varchar codigo_proveedor "NULL, texto normalizado en mayúsculas"
        varchar campo "NOT NULL, campo o dimensión evaluada"
        varchar valor_oc "NULL, decimal canónico o texto"
        varchar valor_remito "NULL, decimal canónico o texto"
        varchar valor_factura "NULL, decimal canónico, 0 o texto"
        numeric diferencia_absoluta "NULL, NUMERIC(19,6)"
        numeric diferencia_porcentual "NULL, NUMERIC(10,2)"
        text mensaje_factual "NOT NULL, descripción objetiva"
    }
```

### Decisiones de modelado y tipos exactos en PostgreSQL

- **Normalización hasta 3FN y desnormalizaciones controladas:**
  - **1FN / 2FN / 3FN base:** todas las entidades usan PK simple (`uuid`), eliminando dependencias parciales (2FN); `punto_venta` y `numero_documento` viven únicamente en `documentos_procesados` y no se guardan atributos transitivos de maestro (como `razon_social` junto a `proveedor_cuit` en `auditorias`). Además, `veredicto_global` e `impacto_veredicto` se persisten como *snapshots* históricos inmutables del criterio vigente al momento de auditar (no dependen del catálogo futuro si DisCor ajusta reglas).
  - **Concesiones pragmáticas explícitas (PostgreSQL + *YAGNI*):** `ocs_referenciadas` y `remitos_referenciados` usan `JSONB` (listas planas de lectura sin consultas relacionales propias, evitando una cuarta tabla puente) y los contadores `cantidad_ocs`, `cantidad_remitos` y `cantidad_hallazgos` en `auditorias` son agregados derivados inmutables para servir `GET /api/v1/auditorias` sin *joins* ni `COUNT(*)`. No se crean tablas de `usuarios`, `roles` ni maestros de `proveedores` en el MVP ([`docs/01-prd.md`](./01-prd.md), [ADR-004](./adrs/004-alcance-mvp-yagni-tipo-comprobante.md)).
- **Sin PDFs binarios + trazabilidad interna con `payload_extraido`:** `documentos_procesados` nunca guarda los PDFs binarios ([ADR-005](./adrs/005-estrategia-datos-sinteticos-privacidad.md)), pero conserva de forma opcional (`NULL`able) `payload_extraido` (`JSONB`) con el objeto `DocumentoExtraido` crudo devuelto por Gemini. Esto permite depurar casos de `EXTRACCION_INCONSISTENTE` o `DESVIO_PRECIO` y re-ejecutar el motor determinístico ([ADR-003](./adrs/003-frontera-ia-vs-motor-deterministico.md)) sin volver a invocar la API externa. Es una columna **estrictamente interna**: no se expone en `/api/v1/auditorias`, no se registra en logs y puede purgarse por retención si DisCor lo requiere.
- **Precisión exacta con `BigDecimal`:**
  - `hallazgos.diferencia_absoluta` usa `NUMERIC(19,6)` (preserva hasta 6 decimales de cantidades y precios unitarios) y `hallazgos.diferencia_porcentual` usa `NUMERIC(10,2)`, sin punto flotante ([ADR-001](./adrs/001-stack-backend-y-bigdecimal.md)).
  - `valor_oc`, `valor_remito` y `valor_factura` usan `VARCHAR(100)` porque almacenan tanto importes/cantidades en formato decimal canónico (`"10000.00"`, `"0"`) como valores textuales factuales (por ejemplo, CUIT en `PROVEEDOR_DISTINTO` o tipo de tributo en `IMPUESTO_NO_SOPORTADO_MVP`).
- **`hallazgos` relacional vs. `JSONB`:** cada hallazgo se persiste como fila independiente con los **10 atributos exactos** de [`docs/02-domain-rules.md`](./02-domain-rules.md), habilitando consultas SQL directas por código de desvío o proveedor. `JSONB` se reserva únicamente para los dos arrays planos de referencias (`ocs_referenciadas`, `remitos_referenciados`, default `'[]'`) y para `payload_extraido`.
- **Transaccionalidad atómica:** `POST /api/v1/auditorias` persiste `auditorias`, `documentos_procesados` y `hallazgos` en una única transacción (`@Transactional`), incluyendo los lotes `NO_APROBADO` (`EXTRACCION_INCONSISTENTE`, `PROVEEDOR_DISTINTO`, `IMPUESTO_NO_SOPORTADO_MVP` y `FACTURA_DUPLICADA`).

### Índices y restricciones clave

| Índice / Restricción | Tabla y columnas | Propósito |
| --- | --- | --- |
| `idx_auditorias_fecha_desc` | `auditorias (fecha_auditoria DESC)` | Acelera el listado paginado de `GET /api/v1/auditorias` (resuelto sin *joins* gracias a `cantidad_hallazgos`). |
| `idx_auditorias_proveedor_tipo` | `auditorias (proveedor_cuit, tipo_comprobante)` | Complementa el `JOIN` para detección de `FACTURA_DUPLICADA` y futuras consultas filtradas por proveedor. |
| `idx_docs_factura_dup` *(índice parcial no único)* | `documentos_procesados (punto_venta, numero_documento) WHERE rol = 'FACTURA_A'` | Resuelve `FACTURA_DUPLICADA` (*Could have*, RF-10) mediante un `JOIN` simple con `auditorias` sin duplicar columnas y **sin impedir persistir el intento rechazado** (`201 Created` en [`docs/03-api-contract.md`](./03-api-contract.md)). |
| `idx_documentos_auditoria_id` | `documentos_procesados (auditoria_id)` | Acelera la carga de documentos del lote en `GET /api/v1/auditorias/{id}`. |
| `idx_hallazgos_auditoria_id` | `hallazgos (auditoria_id)` | Acelera la lectura del detalle de hallazgos por auditoría. |
| `idx_hallazgos_codigo` | `hallazgos (codigo_hallazgo)` | Prepara consultas analíticas y métricas por tipo de hallazgo. |
| `FK` con `ON DELETE CASCADE` + `CHECK` | `documentos_procesados` y `hallazgos` | Garantizan integridad referencial hacia `auditorias(id)` y validación de valores permitidos para enums cerrados (`tipo_comprobante`, `veredicto_global`, `rol`, `impacto_veredicto`). |

---

## 4. Diagramas de secuencia

Los siguientes diagramas muestran el comportamiento dinámico de **Trama** paso a paso para los dos grandes tipos de operación del MVP: **creación/auditoría de un lote** (`POST`) y **consultas históricas** (`GET`), siguiendo la convención UML / Mermaid con numeración secuencial (`autonumber`), bloques de control (`loop`, `alt`, `opt`) y separación explícita entre errores HTTP y resultados de negocio ([`docs/03-api-contract.md`](./03-api-contract.md)).

### 4.1 Creación y auditoría de lote (`POST /api/v1/auditorias`)

```mermaid
sequenceDiagram
    autonumber
    actor Usuario as Usuario operativo<br/>(DisCor)
    participant Web as Vista web mínima<br/>(HTML/CSS/JS)
    participant API as API Trama<br/>(Spring Boot)
    participant Gemini as Gemini API<br/>(Externo)
    participant DB as Base de datos<br/>(PostgreSQL)

    Usuario ->> Web: Selecciona PDFs por rol (1 Factura A, 1..N OC, 0..N Remitos)
    Web ->> API: POST /api/v1/auditorias (multipart/form-data)
    API ->> API: Valida PDFs obligatorios, tipo MIME, tamaño y tipo_comprobante

    alt Error de entrada o archivo inválido
        API -->> Web: 400 / 413 / 415 + JSON de error estándar
        Web -->> Usuario: Muestra error de validación de carga
    else Entrada válida
        loop Por cada PDF del lote (Factura A, OC y Remitos)
            API ->> Gemini: Envía páginas visuales + responseJsonSchema (DocumentoExtraido)
            Gemini -->> API: Devuelve JSON DocumentoExtraido (strings crudos literales)
        end
        Note over API,Gemini: Fallo de red, timeout o JSON fuera de esquema -> corta con 502 / 504 (sin persistir)

        API ->> API: Normaliza a BigDecimal, ISO-8601, CUIT y codigo_proveedor
        Note over API: Moneda distinta de ARS o PDF vacío/corrupto -> corta con 422 (sin persistir)

        opt Control preventivo de duplicados (Could have, RF-10)
            API ->> DB: SELECT EXISTS (JOIN auditorias + documentos_procesados con idx_docs_factura_dup)
            DB -->> API: Resultado de existencia previa
            Note over API: Si ya existe -> registra hallazgo FACTURA_DUPLICADA (NO_APROBADO)
        end

        API ->> API: Ejecuta compuerta aritmética interna (±0.05 ARS, IVA 21%, FLETE_SIMBOLICO)

        alt Falla compuerta interna o proveedor distinto
            API ->> API: Emite hallazgo bloqueante (EXTRACCION_INCONSISTENTE / IMPUESTO_NO_SOPORTADO_MVP / PROVEEDOR_DISTINTO) y detiene cruce
        else Compuerta y proveedor válidos
            API ->> API: Ejecuta cruce N:M línea por línea en BigDecimal y determina hallazgos[] + veredicto_global
        end

        Note over API,DB: Transacción atómica (@Transactional) — persiste también NO_APROBADO, sin PDFs binarios
        API ->> DB: INSERT auditorias, documentos_procesados (con payload_extraido) y hallazgos
        DB -->> API: Commit OK (auditoria_id)
        API -->> Web: 201 Created + Location + JSON (veredicto_global y hallazgos[])
        Web -->> Usuario: Muestra veredicto global y desglose factual
    end
```

### 4.2 Consulta de detalle e histórico (`GET /api/v1/auditorias/{id}` y `GET /api/v1/auditorias`)

```mermaid
sequenceDiagram
    autonumber
    actor Usuario as Usuario operativo<br/>(DisCor)
    participant Web as Vista web mínima<br/>(HTML/CSS/JS)
    participant API as API Trama<br/>(Spring Boot)
    participant DB as Base de datos<br/>(PostgreSQL)

    Note over API,DB: Todas las consultas GET leen directo de PostgreSQL (sin invocar a Gemini API)

    alt Consulta de detalle por ID — GET /api/v1/auditorias/{id}
        Usuario ->> Web: Selecciona una auditoría guardada
        Web ->> API: GET /api/v1/auditorias/{id}
        API ->> DB: SELECT auditorias + documentos_procesados + hallazgos por auditoria_id

        alt Auditoría encontrada
            DB -->> API: Registro completo del lote (sin exponer payload_extraido)
            API -->> Web: 200 OK + JSON completo de auditoría
            Web -->> Usuario: Muestra veredicto y hallazgos históricos
        else ID inexistente
            DB -->> API: Sin resultados
            API -->> Web: 404 Not Found + JSON de error estándar
            Web -->> Usuario: Informa auditoría no encontrada
        end
    else Listado histórico paginado — GET /api/v1/auditorias?page&size
        Usuario ->> Web: Abre historial de auditorías
        Web ->> API: GET /api/v1/auditorias?page=0&size=20

        alt Parámetros page / size fuera de rango
            API -->> Web: 400 Bad Request + JSON de error estándar
            Web -->> Usuario: Informa error de paginación
        else Parámetros válidos
            API ->> DB: SELECT paginado en auditorias (ORDER BY fecha_auditoria DESC, sin JOIN)
            DB -->> API: Página de resúmenes + total_elements
            API -->> Web: 200 OK + sobre paginado (items[], page, size, total_elements, total_pages)
            Web -->> Usuario: Renderiza tabla histórica paginada
        end
    end
```

### Especificaciones y garantías del flujo

| Aspecto | Regla operativa reflejada en la secuencia | Referencia |
| --- | --- | --- |
| **Fallo rápido antes de gastar IA** | Los errores de solicitud (`400`, `413`, `415`) cortan antes del `loop` de Gemini API, evitando latencia y consumo innecesario de cuota. | [`docs/03-api-contract.md`](./03-api-contract.md) |
| **Errores técnicos vs. desvíos de negocio** | Solo `4xx`/`5xx` abortan sin persistir (`400`, `413`, `415`, `422`, `502`, `504`). Todo lote auditable —incluso `NO_APROBADO` por `EXTRACCION_INCONSISTENTE`, `PROVEEDOR_DISTINTO`, `IMPUESTO_NO_SOPORTADO_MVP` o `FACTURA_DUPLICADA`— se persiste en `@Transactional` y responde `201 Created` + header `Location`. | [`docs/03-api-contract.md`](./03-api-contract.md), [ADR-003](./adrs/003-frontera-ia-vs-motor-deterministico.md) |
| **Compuerta previa ("aduana")** | Si la aritmética interna de la Factura A no cierra dentro de `±$ 0,05` o hay impuestos no soportados, el flujo frena **sin ejecutar el cruce contra OC**, evitando falsos hallazgos sobre una lectura defectuosa. | [`docs/02-domain-rules.md`](./02-domain-rules.md), [ADR-003](./adrs/003-frontera-ia-vs-motor-deterministico.md) |
| **Lecturas determinísticas sin IA** | `GET /api/v1/auditorias/{id}` y `GET /api/v1/auditorias` nunca invocan a Gemini API ni exponen `payload_extraido`, garantizando respuestas rápidas, consistentes y sin costo adicional. | [`docs/03-api-contract.md`](./03-api-contract.md), [ADR-002](./adrs/002-extraccion-visual-gemini-strings-crudos.md) |
| **Trazabilidad sin PDFs binarios** | PostgreSQL guarda el resultado estructurado y `payload_extraido` interno en una única transacción; los archivos PDF binarios se descartan al finalizar el request. | [ADR-005](./adrs/005-estrategia-datos-sinteticos-privacidad.md) |
