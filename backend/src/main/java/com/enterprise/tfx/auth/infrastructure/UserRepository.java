package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    @EntityGraph(attributePaths = {"roles", "roles.rolePermissions", "desks"})
    Optional<UserEntity> findByUsernameIgnoreCase(String username);

    @EntityGraph(attributePaths = {"roles", "roles.rolePermissions", "desks"})
    Optional<UserEntity> findWithRolesAndDesksByUserId(UUID userId);

    @EntityGraph(attributePaths = {"roles", "roles.rolePermissions", "desks"})
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT u FROM UserEntity u WHERE u.userId = :userId")
    Optional<UserEntity> findWithRolesAndDesksByUserIdPessimisticRead(@Param("userId") UUID userId);

    @EntityGraph(attributePaths = {"roles", "roles.rolePermissions", "desks"})
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserEntity u WHERE u.userId = :userId")
    Optional<UserEntity> findWithRolesAndDesksByUserIdPessimisticWrite(@Param("userId") UUID userId);

    @EntityGraph(attributePaths = {"roles", "roles.rolePermissions", "desks"})
    List<UserEntity> findWithRolesAndDesksByUserIdIn(Collection<UUID> userIds);

    @EntityGraph(attributePaths = {"roles", "roles.rolePermissions", "desks"})
    @Query("""
            SELECT DISTINCT u
            FROM UserEntity u
            JOIN u.roles r
            WHERE r.roleId = :roleId
            """)
    List<UserEntity> findAllWithRolesAndDesksByRoleId(@Param("roleId") UUID roleId);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndUserIdNot(String email, UUID userId);

    @Query("""
            SELECT COUNT(DISTINCT u.userId)
            FROM UserEntity u
            JOIN u.roles r
            WHERE r.code = :roleCode
              AND u.status = :status
            """)
    long countUsersByRoleCodeAndStatus(@Param("roleCode") String roleCode, @Param("status") UserStatus status);

    default long countActiveUsersByRoleCode(String roleCode) {
        return countUsersByRoleCodeAndStatus(roleCode, UserStatus.ACTIVE);
    }

    @Query("""
            SELECT COUNT(DISTINCT u.userId)
            FROM UserEntity u
            JOIN u.roles r
            WHERE r.roleId = :roleId
            """)
    long countAllUsersByRoleId(@Param("roleId") UUID roleId);
}
