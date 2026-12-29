package com.ejez.trama.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.Hibernate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "documentos_procesados")
@Getter
@Setter
@NoArgsConstructor
public class DocumentoProcesadoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auditoria_id", nullable = false)
    private AuditoriaEntity auditoria;

    @Enumerated(EnumType.STRING)
    @Column(name = "rol", nullable = false, length = 20)
    private RolDocumento rol;

    @Column(name = "archivo", nullable = false, length = 255)
    private String archivo;

    @Column(name = "punto_venta", length = 10)
    private String puntoVenta;

    @Column(name = "numero_documento", length = 50)
    private String numeroDocumento;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ocs_referenciadas", nullable = false, columnDefinition = "jsonb")
    private List<String> ocsReferenciadas = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "remitos_referenciados", nullable = false, columnDefinition = "jsonb")
    private List<String> remitosReferenciados = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_extraido", columnDefinition = "jsonb")
    private Map<String, Object> payloadExtraido;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) {
            return false;
        }
        DocumentoProcesadoEntity that = (DocumentoProcesadoEntity) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "DocumentoProcesadoEntity{"
                + "id=" + id
                + ", rol=" + rol
                + ", archivo='" + archivo + '\''
                + ", puntoVenta='" + puntoVenta + '\''
                + ", numeroDocumento='" + numeroDocumento + '\''
                + '}';
    }
}
