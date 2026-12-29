package com.ejez.trama.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HallazgoRepository extends JpaRepository<HallazgoEntity, UUID> {

    List<HallazgoEntity> findByAuditoriaId(UUID auditoriaId);
}
