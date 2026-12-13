package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.UserEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    @EntityGraph(attributePaths = {"roles", "desks"})
    Optional<UserEntity> findByUsernameIgnoreCase(String username);

    @EntityGraph(attributePaths = {"roles", "desks"})
    Optional<UserEntity> findWithRolesAndDesksByUserId(UUID userId);

    boolean existsByUsernameIgnoreCase(String username);
}
