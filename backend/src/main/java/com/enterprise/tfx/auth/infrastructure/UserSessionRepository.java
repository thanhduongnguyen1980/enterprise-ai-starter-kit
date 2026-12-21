package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.UserSessionEntity;
import com.enterprise.tfx.auth.domain.UserStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserSessionRepository extends JpaRepository<UserSessionEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM UserSessionEntity s WHERE s.refreshTokenHash = :tokenHash")
    Optional<UserSessionEntity> findForUpdateByRefreshTokenHash(@Param("tokenHash") String tokenHash);

    Optional<UserSessionEntity> findByRefreshTokenHash(String refreshTokenHash);

    List<UserSessionEntity> findByUserIdAndStatusOrderByIssuedAtUtcDesc(UUID userId, SessionStatus status);

    List<UserSessionEntity> findByFamilyId(UUID familyId);

    @Query("SELECT MIN(s.issuedAtUtc) FROM UserSessionEntity s WHERE s.familyId = :familyId")
    Optional<Instant> findFamilyOriginIssuedAtUtc(@Param("familyId") UUID familyId);

    @Query("""
            SELECT COUNT(s) > 0
            FROM UserSessionEntity s
            JOIN UserEntity u ON u.userId = s.userId
            WHERE s.sessionId = :sessionId
              AND s.status = :sessionStatus
              AND s.expiresAtUtc > :now
              AND u.status = :userStatus
            """)
    boolean existsSessionForUserWithStatus(
            @Param("sessionId") UUID sessionId,
            @Param("sessionStatus") SessionStatus sessionStatus,
            @Param("userStatus") UserStatus userStatus,
            @Param("now") Instant now
    );

    default boolean existsActiveSessionForActiveUser(UUID sessionId, Instant now) {
        return existsSessionForUserWithStatus(sessionId, SessionStatus.ACTIVE, UserStatus.ACTIVE, now);
    }

    @Query("""
            SELECT COUNT(s)
            FROM UserSessionEntity s
            WHERE s.userId = :userId
              AND s.status = :sessionStatus
              AND s.expiresAtUtc > :now
            """)
    long countSessionsByUserIdAndStatus(
            @Param("userId") UUID userId,
            @Param("sessionStatus") SessionStatus sessionStatus,
            @Param("now") Instant now
    );

    default long countActiveSessionsByUserId(UUID userId, Instant now) {
        return countSessionsByUserIdAndStatus(userId, SessionStatus.ACTIVE, now);
    }

    @Query("""
            SELECT COUNT(s)
            FROM UserSessionEntity s
            WHERE s.status = :sessionStatus
              AND s.expiresAtUtc > :now
              AND s.userId IN (
                  SELECT u.userId
                  FROM UserEntity u
                  JOIN u.roles r
                  WHERE r.roleId = :roleId
              )
            """)
    long countSessionsByRoleIdAndStatus(
            @Param("roleId") UUID roleId,
            @Param("sessionStatus") SessionStatus sessionStatus,
            @Param("now") Instant now
    );

    default long countActiveSessionsByRoleId(UUID roleId, Instant now) {
        return countSessionsByRoleIdAndStatus(roleId, SessionStatus.ACTIVE, now);
    }

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE UserSessionEntity s
            SET s.status = :revokedStatus,
                s.revokedAtUtc = :now,
                s.revokeReason = :reason
            WHERE s.status = :activeStatus
              AND s.userId IN (
                  SELECT u.userId
                  FROM UserEntity u
                  JOIN u.roles r
                  WHERE r.roleId = :roleId
              )
            """)
    int revokeSessionsByRoleId(
            @Param("roleId") UUID roleId,
            @Param("activeStatus") SessionStatus activeStatus,
            @Param("revokedStatus") SessionStatus revokedStatus,
            @Param("now") Instant now,
            @Param("reason") String reason
    );

    default int revokeActiveSessionsByRoleId(UUID roleId, String reason, Instant now) {
        return revokeSessionsByRoleId(roleId, SessionStatus.ACTIVE, SessionStatus.REVOKED, now, reason);
    }
}
