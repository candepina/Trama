package com.ejez.trama.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentoProcesadoRepository extends JpaRepository<DocumentoProcesadoEntity, UUID> {

    List<DocumentoProcesadoEntity> findByAuditoriaId(UUID auditoriaId);
}
