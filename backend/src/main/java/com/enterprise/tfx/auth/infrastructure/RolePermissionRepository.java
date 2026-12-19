package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.RolePermissionEntity;
import com.enterprise.tfx.auth.domain.RolePermissionEntity.RolePermissionId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolePermissionRepository extends JpaRepository<RolePermissionEntity, RolePermissionEntity.RolePermissionId> {

    @Query("""
            SELECT rp
            FROM RolePermissionEntity rp
            WHERE rp.role.roleId = :roleId
            """)
    List<RolePermissionEntity> findByRoleId(@Param("roleId") UUID roleId);

    @Query("""
            SELECT rp
            FROM RolePermissionEntity rp
            WHERE rp.permission.permissionId = :permissionId
            """)
    List<RolePermissionEntity> findByPermissionId(@Param("permissionId") UUID permissionId);

    @Query("""
            DELETE FROM RolePermissionEntity rp
            WHERE rp.role.roleId = :roleId
            """)
    void deleteByRoleId(@Param("roleId") UUID roleId);

    Optional<RolePermissionEntity> findById(RolePermissionEntity.RolePermissionId id);

    @Query("""
            SELECT rp
            FROM RolePermissionEntity rp
            WHERE rp.id.roleId IN :roleIds
            """)
    List<RolePermissionEntity> findByRoleIds(@Param("roleIds") Set<UUID> roleIds);

    @Query("""
            SELECT rp
            FROM RolePermissionEntity rp
            WHERE rp.id.permissionId = :permissionId
              AND rp.id.roleId IN :roleIds
            """)
    List<RolePermissionEntity> findByPermissionIdAndRoleIds(
            @Param("permissionId") UUID permissionId,
            @Param("roleIds") Set<UUID> roleIds
    );
}