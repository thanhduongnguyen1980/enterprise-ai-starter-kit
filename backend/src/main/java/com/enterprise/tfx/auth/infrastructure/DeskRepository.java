package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.DeskEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeskRepository extends JpaRepository<DeskEntity, UUID> {

    Optional<DeskEntity> findByCode(String code);

    List<DeskEntity> findAllByOrderByCodeAsc();
}
