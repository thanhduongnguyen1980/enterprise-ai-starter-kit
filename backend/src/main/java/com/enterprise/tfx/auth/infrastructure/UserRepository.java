package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    @EntityGraph(attributePaths = {"roles", "desks"})
    Optional<UserEntity> findByUsernameIgnoreCase(String username);

    @EntityGraph(attributePaths = {"roles", "desks"})
    Optional<UserEntity> findWithRolesAndDesksByUserId(UUID userId);

    @EntityGraph(attributePaths = {"roles", "desks"})
    List<UserEntity> findWithRolesAndDesksByUserIdIn(Collection<UUID> userIds);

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
}
