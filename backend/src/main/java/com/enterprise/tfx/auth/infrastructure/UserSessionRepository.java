package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.UserSessionEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserSessionRepository extends JpaRepository<UserSessionEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM UserSessionEntity s WHERE s.refreshTokenHash = :tokenHash")
    Optional<UserSessionEntity> findForUpdateByRefreshTokenHash(@Param("tokenHash") String tokenHash);

    Optional<UserSessionEntity> findByRefreshTokenHash(String refreshTokenHash);

    List<UserSessionEntity> findByUserIdAndStatusOrderByIssuedAtUtcDesc(UUID userId, SessionStatus status);

    List<UserSessionEntity> findByFamilyId(UUID familyId);

    @Query("""
            SELECT COUNT(s) > 0
            FROM UserSessionEntity s
            JOIN UserEntity u ON u.userId = s.userId
            WHERE s.sessionId = :sessionId
              AND s.status = com.enterprise.tfx.auth.domain.SessionStatus.ACTIVE
              AND s.expiresAtUtc > :now
              AND u.status = com.enterprise.tfx.auth.domain.UserStatus.ACTIVE
            """)
    boolean existsActiveSessionForActiveUser(@Param("sessionId") UUID sessionId, @Param("now") Instant now);

    @Query("""
            SELECT COUNT(s)
            FROM UserSessionEntity s
            WHERE s.userId = :userId
              AND s.status = com.enterprise.tfx.auth.domain.SessionStatus.ACTIVE
              AND s.expiresAtUtc > :now
            """)
    long countActiveSessionsByUserId(@Param("userId") UUID userId, @Param("now") Instant now);
}
