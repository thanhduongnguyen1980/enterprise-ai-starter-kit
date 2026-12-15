package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.PermissionEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PermissionRepository extends JpaRepository<PermissionEntity, UUID> {

    List<PermissionEntity> findAllByOrderByResourceAscCodeAsc();

    List<PermissionEntity> findByActiveTrueOrderByResourceAscCodeAsc();

    List<PermissionEntity> findByCodeInAndActiveTrue(Collection<String> codes);

    @Query("SELECT p.code FROM PermissionEntity p WHERE p.active = true")
    List<String> findAllActiveCodes();
}
