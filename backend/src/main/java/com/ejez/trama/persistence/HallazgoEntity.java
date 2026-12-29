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
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.Hibernate;

@Entity
@Table(name = "hallazgos")
@Getter
@Setter
@NoArgsConstructor
public class HallazgoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "auditoria_id", nullable = false)
    private AuditoriaEntity auditoria;

    @Enumerated(EnumType.STRING)
    @Column(name = "codigo_hallazgo", nullable = false, length = 40)
    private CodigoHallazgo codigoHallazgo;

    @Enumerated(EnumType.STRING)
    @Column(name = "impacto_veredicto", nullable = false, length = 30)
    private ImpactoVeredicto impactoVeredicto;

    @Column(name = "codigo_proveedor", length = 64)
    private String codigoProveedor;

    @Column(name = "campo", nullable = false, length = 50)
    private String campo;

    @Column(name = "valor_oc", length = 100)
    private String valorOc;

    @Column(name = "valor_remito", length = 100)
    private String valorRemito;

    @Column(name = "valor_factura", length = 100)
    private String valorFactura;

    @Column(name = "diferencia_absoluta", precision = 19, scale = 6)
    private BigDecimal diferenciaAbsoluta;

    @Column(name = "diferencia_porcentual", precision = 10, scale = 2)
    private BigDecimal diferenciaPorcentual;

    @Column(name = "mensaje_factual", nullable = false, columnDefinition = "TEXT")
    private String mensajeFactual;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) {
            return false;
        }
        HallazgoEntity that = (HallazgoEntity) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "HallazgoEntity{"
                + "id=" + id
                + ", codigoHallazgo=" + codigoHallazgo
                + ", impactoVeredicto=" + impactoVeredicto
                + ", codigoProveedor='" + codigoProveedor + '\''
                + ", campo='" + campo + '\''
                + '}';
    }
}
