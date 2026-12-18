package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.PermissionEntity;
import com.enterprise.tfx.auth.domain.PermissionScope;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PermissionRepository extends JpaRepository<PermissionEntity, UUID> {

    Optional<PermissionEntity> findByCode(String code);

    List<PermissionEntity> findByCodeInAndActiveTrue(@Param("codes") List<String> codes);

    List<PermissionEntity> findByActiveTrueOrderByResourceAscCodeAsc();

    @Query("SELECT p.code FROM PermissionEntity p WHERE p.active = true")
    List<String> findAllActiveCodes();

    @Query("""
            SELECT p
            FROM PermissionEntity p
            WHERE p.isActive = TRUE
            ORDER BY p.resource ASC, p.action ASC
            """)
    List<PermissionEntity> findAllActiveOrderByResourceAndAction();

    @Query("""
            SELECT p
            FROM PermissionEntity p
            WHERE p.resource = :resource
              AND p.isActive = TRUE
            ORDER BY p.action ASC
            """)
    List<PermissionEntity> findActiveByResource(@Param("resource") String resource);

    @Query("""
            SELECT p
            FROM PermissionEntity p
            WHERE p.scope = :scope
              AND p.isActive = TRUE
            ORDER BY p.resource ASC, p.action ASC
            """)
    List<PermissionEntity> findActiveByScope(@Param("scope") PermissionScope scope);
}
