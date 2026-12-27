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
| C4 Nivel 2 — Contenedores | Pendiente |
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
