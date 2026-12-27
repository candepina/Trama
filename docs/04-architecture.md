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
| DER — Base de datos PostgreSQL | Pendiente |
| Secuencia — POST y GET `/api/v1/auditorias` | Pendiente |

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
