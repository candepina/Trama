-- Migración inicial del esquema MVP de Trama (PostgreSQL 16)
-- Fuente de verdad: docs/04-architecture.md (sección 3 — DER)

CREATE TABLE auditorias (
    id                              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    fecha_auditoria                 TIMESTAMPTZ NOT NULL,
    tipo_comprobante                VARCHAR(40) NOT NULL,
    veredicto_global                VARCHAR(40) NOT NULL,
    proveedor_cuit                  VARCHAR(11),
    proveedor_validado_por_respaldo BOOLEAN     NOT NULL DEFAULT FALSE,
    moneda                          VARCHAR(3)  NOT NULL,
    cantidad_ocs                    INTEGER     NOT NULL,
    cantidad_remitos                INTEGER     NOT NULL,
    cantidad_hallazgos              INTEGER     NOT NULL,

    CONSTRAINT chk_auditorias_tipo_comprobante
        CHECK (tipo_comprobante IN ('MERCADERIA_FACTURA_A')),
    CONSTRAINT chk_auditorias_veredicto_global
        CHECK (veredicto_global IN (
            'APROBADO_SIN_DISCREPANCIAS',
            'APROBADO_CON_TOLERANCIA',
            'NO_APROBADO'
        )),
    CONSTRAINT chk_auditorias_cantidad_ocs
        CHECK (cantidad_ocs >= 1),
    CONSTRAINT chk_auditorias_cantidad_remitos
        CHECK (cantidad_remitos >= 0),
    CONSTRAINT chk_auditorias_cantidad_hallazgos
        CHECK (cantidad_hallazgos >= 0)
);

CREATE TABLE documentos_procesados (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    auditoria_id          UUID         NOT NULL
        REFERENCES auditorias (id) ON DELETE CASCADE,
    rol                   VARCHAR(20)  NOT NULL,
    archivo               VARCHAR(255) NOT NULL,
    punto_venta           VARCHAR(10),
    numero_documento      VARCHAR(50),
    ocs_referenciadas     JSONB        NOT NULL DEFAULT '[]'::jsonb,
    remitos_referenciados JSONB        NOT NULL DEFAULT '[]'::jsonb,
    payload_extraido      JSONB,

    CONSTRAINT chk_documentos_rol
        CHECK (rol IN ('FACTURA_A', 'ORDEN_COMPRA', 'REMITO'))
);

CREATE TABLE hallazgos (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    auditoria_id          UUID          NOT NULL
        REFERENCES auditorias (id) ON DELETE CASCADE,
    codigo_hallazgo       VARCHAR(40)   NOT NULL,
    impacto_veredicto     VARCHAR(30)   NOT NULL,
    codigo_proveedor      VARCHAR(64),
    campo                 VARCHAR(50)   NOT NULL,
    valor_oc              VARCHAR(100),
    valor_remito          VARCHAR(100),
    valor_factura         VARCHAR(100),
    diferencia_absoluta   NUMERIC(19,6),
    diferencia_porcentual NUMERIC(10,2),
    mensaje_factual       TEXT          NOT NULL,

    CONSTRAINT chk_hallazgos_codigo
        CHECK (codigo_hallazgo IN (
            'REDONDEO_TOLERADO',
            'FLETE_SIMBOLICO',
            'FACTURACION_PARCIAL',
            'SIN_DATO_RECEPCION',
            'DESVIO_PRECIO',
            'CANTIDAD_EXCEDIDA',
            'FACTURADO_SIN_RECEPCION',
            'ITEM_SIN_OC',
            'PRECIO_OC_AMBIGUO',
            'EXTRACCION_INCONSISTENTE',
            'PROVEEDOR_DISTINTO',
            'IMPUESTO_NO_SOPORTADO_MVP',
            'FACTURA_DUPLICADA'
        )),
    CONSTRAINT chk_hallazgos_impacto
        CHECK (impacto_veredicto IN (
            'NO_APROBADO',
            'APROBADO_CON_TOLERANCIA',
            'INFORMATIVO'
        ))
);

-- Índices documentados en docs/04-architecture.md
CREATE INDEX idx_auditorias_fecha_desc
    ON auditorias (fecha_auditoria DESC);

CREATE INDEX idx_auditorias_proveedor_tipo
    ON auditorias (proveedor_cuit, tipo_comprobante);

CREATE INDEX idx_docs_factura_dup
    ON documentos_procesados (punto_venta, numero_documento)
    WHERE rol = 'FACTURA_A';

CREATE INDEX idx_documentos_auditoria_id
    ON documentos_procesados (auditoria_id);

CREATE INDEX idx_hallazgos_auditoria_id
    ON hallazgos (auditoria_id);

CREATE INDEX idx_hallazgos_codigo
    ON hallazgos (codigo_hallazgo);
