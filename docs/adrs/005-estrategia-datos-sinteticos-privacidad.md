# ADR-005: Estrategia de datos sintéticos controlados y protección de privacidad

- **Estado:** Aceptado
- **Fecha:** 2026-12-26
- **Contexto relacionado:** [`docs/00-discovery.md`](../00-discovery.md), [`docs/01-prd.md`](../01-prd.md), [`docs/02-domain-rules.md`](../02-domain-rules.md), [`docs/03-api-contract.md`](../03-api-contract.md)

## Contexto

Actualmente existe una recolección inicial parcial de 6 documentos reales censurados (3 Facturas A + 3 OC) correspondientes a compras de **DisCor**, que contienen estructura comercial real y están pendientes de ampliarse a 5–10 lotes completos (sumando remitos) junto con respuestas a preguntas abiertas de negocio. Al mismo tiempo, **Trama** se desarrolla en un repositorio público con fines de portafolio y documentación técnica, donde está autorizada la mención pública de **DisCor** y **Eje Z**, pero prohibida la exposición de PII o datos comerciales sensibles de proveedores y operaciones.

## Decisión

Adoptar una política estricta de aislamiento de datos reales y desarrollo guiado por datos sintéticos:
- Mantener toda muestra real censurada **exclusivamente en entorno local** dentro de `datasets/private/`, excluida en `.gitignore`, nunca versionada ni leída por procesos automatizados o pipelines.
- Avanzar la implementación y pruebas del MVP con un **dataset sintético controlado** en `datasets/synthetic/` (a generar una vez cerrado Sprint 0), diseñado con valores 100% ficticios que repliquen fielmente los **9 escenarios y trampas reales** de [`docs/02-domain-rules.md`](../02-domain-rules.md) (formatos numéricos invertidos, redondeos de centavos, flete simbólico, desvío porcentual tipo descuento, cruce N:M con estado engañoso, multipágina con `Transporte`, remito con faltante, facturación parcial, inconsistencia aritmética interna y precio ambiguo en OC).
- Prohibir PII y datos comerciales reales (CUIT, CAE, direcciones, razones sociales de proveedores reales, números de comprobante, códigos de repuestos y montos exactos) en documentación, ejemplos de API, tests y logs técnicos.

## Alternativas descartadas

- **Subir muestras "anonimizadas" derivadas de comprobantes reales al repositorio:** descartado por el riesgo residual de fuga de información comercial, precios de lista reales o metadatos ocultos en los PDFs.
- **Frenar el desarrollo hasta recibir todos los lotes reales y validar todas las reglas finas con DisCor:** descartado porque bloquearía el avance técnico cuando las trampas estructurales principales ya fueron identificadas.

## Consecuencias

### Positivas
- Protege la confidencialidad comercial de **DisCor** y sus proveedores desde el primer commit.
- Desbloquea el desarrollo de Sprint 1+ con casos de prueba reproducibles, controlados y versionables en Git.
- Permite llegar a la validación con **DisCor** mostrando un MVP funcional sobre casos concretos.

### Costos / compromisos (*trade-offs*)
- Exige dedicar tiempo a fabricar fixtures sintéticos realistas (por ejemplo, plantillas HTML/CSS exportadas a PDF que repliquen las trampas visuales reales).
- El MVP no validará aún políticas finas de descuentos comerciales por proveedor ni otras alícuotas/monedas hasta contrastarlo con el equipo de DisCor.
