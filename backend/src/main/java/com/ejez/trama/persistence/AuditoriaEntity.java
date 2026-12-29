package com.ejez.trama.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.Hibernate;

@Entity
@Table(name = "auditorias")
@Getter
@Setter
@NoArgsConstructor
public class AuditoriaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "fecha_auditoria", nullable = false)
    private Instant fechaAuditoria;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_comprobante", nullable = false, length = 40)
    private TipoComprobante tipoComprobante;

    @Enumerated(EnumType.STRING)
    @Column(name = "veredicto_global", nullable = false, length = 40)
    private VeredictoGlobal veredictoGlobal;

    @Column(name = "proveedor_cuit", length = 11)
    private String proveedorCuit;

    @Column(name = "proveedor_validado_por_respaldo", nullable = false)
    private boolean proveedorValidadoPorRespaldo;

    @Column(name = "moneda", nullable = false, length = 3)
    private String moneda;

    @Column(name = "cantidad_ocs", nullable = false)
    private int cantidadOcs;

    @Column(name = "cantidad_remitos", nullable = false)
    private int cantidadRemitos;

    @Column(name = "cantidad_hallazgos", nullable = false)
    private int cantidadHallazgos;

    @OneToMany(
            mappedBy = "auditoria",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL,
            orphanRemoval = true)
    private List<DocumentoProcesadoEntity> documentosProcesados = new ArrayList<>();

    @OneToMany(
            mappedBy = "auditoria",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL,
            orphanRemoval = true)
    private List<HallazgoEntity> hallazgos = new ArrayList<>();

    public void agregarDocumento(DocumentoProcesadoEntity documento) {
        documentosProcesados.add(documento);
        documento.setAuditoria(this);
    }

    public void agregarHallazgo(HallazgoEntity hallazgo) {
        hallazgos.add(hallazgo);
        hallazgo.setAuditoria(this);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) {
            return false;
        }
        AuditoriaEntity that = (AuditoriaEntity) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "AuditoriaEntity{"
                + "id=" + id
                + ", fechaAuditoria=" + fechaAuditoria
                + ", tipoComprobante=" + tipoComprobante
                + ", veredictoGlobal=" + veredictoGlobal
                + ", moneda='" + moneda + '\''
                + ", cantidadOcs=" + cantidadOcs
                + ", cantidadRemitos=" + cantidadRemitos
                + ", cantidadHallazgos=" + cantidadHallazgos
                + '}';
    }
}
