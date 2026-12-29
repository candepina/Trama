package com.ejez.trama.persistence;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditoriaRepository extends JpaRepository<AuditoriaEntity, UUID> {

    Page<AuditoriaEntity> findAllByOrderByFechaAuditoriaDesc(Pageable pageable);

    @Query("""
            SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
            FROM AuditoriaEntity a
            JOIN a.documentosProcesados d
            WHERE a.proveedorCuit = :proveedorCuit
              AND a.tipoComprobante = :tipoComprobante
              AND d.rol = :rol
              AND d.puntoVenta = :puntoVenta
              AND d.numeroDocumento = :numeroDocumento
            """)
    boolean existsFacturaRegistrada(
            @Param("proveedorCuit") String proveedorCuit,
            @Param("tipoComprobante") TipoComprobante tipoComprobante,
            @Param("rol") RolDocumento rol,
            @Param("puntoVenta") String puntoVenta,
            @Param("numeroDocumento") String numeroDocumento);
}
