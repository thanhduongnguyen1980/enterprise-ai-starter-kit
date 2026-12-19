package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.RoleStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoleRepository extends JpaRepository<RoleEntity, UUID> {

    @EntityGraph(attributePaths = {"rolePermissions"})
    Optional<RoleEntity> findByCode(String code);

    @EntityGraph(attributePaths = {"rolePermissions"})
    List<RoleEntity> findByCodeIn(Collection<String> codes);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"rolePermissions"})
    @Query("SELECT r FROM RoleEntity r WHERE r.code IN :codes ORDER BY r.code ASC")
    List<RoleEntity> findForUpdateByCodeIn(@Param("codes") Collection<String> codes);

    @EntityGraph(attributePaths = {"rolePermissions"})
    List<RoleEntity> findAllByOrderByCodeAsc();

    @EntityGraph(attributePaths = {"rolePermissions"})
    List<RoleEntity> findByStatusOrderByCodeAsc(RoleStatus status);

    @EntityGraph(attributePaths = {"rolePermissions"})
    Optional<RoleEntity> findWithPermissionsByRoleId(UUID roleId);

    boolean existsByCodeIgnoreCase(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RoleEntity r WHERE r.code = :code")
    Optional<RoleEntity> findForUpdateByCode(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"rolePermissions"})
    @Query("SELECT r FROM RoleEntity r WHERE r.roleId = :roleId")
    Optional<RoleEntity> findForUpdateByRoleId(@Param("roleId") UUID roleId);

    @Query("""
            SELECT r.roleId, COUNT(DISTINCT u.userId)
            FROM UserEntity u
            JOIN u.roles r
            GROUP BY r.roleId
            """)
    List<Object[]> countAssignedUsersGroupedByRoleId();
}
