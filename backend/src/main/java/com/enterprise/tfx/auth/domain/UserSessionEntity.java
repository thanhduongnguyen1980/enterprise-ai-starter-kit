package com.enterprise.tfx.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "user_sessions")
public class UserSessionEntity implements Persistable<UUID> {

    @Id
    @Column(name = "session_id", nullable = false, updatable = false)
    private UUID sessionId;

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "refresh_token_hash", nullable = false, unique = true, length = 64, columnDefinition = "char(64)")
    private String refreshTokenHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private SessionStatus status;

    @Column(name = "issued_at_utc", nullable = false, updatable = false)
    private Instant issuedAtUtc;

    @Column(name = "expires_at_utc", nullable = false, updatable = false)
    private Instant expiresAtUtc;

    @Column(name = "revoked_at_utc")
    private Instant revokedAtUtc;

    @Column(name = "revoke_reason", length = 64)
    private String revokeReason;

    @Column(name = "client_ip_masked", length = 64)
    private String clientIpMasked;

    @Column(name = "user_agent_summary", length = 160)
    private String userAgentSummary;

    @Transient
    private boolean newEntity = true;

    protected UserSessionEntity() {
        this.newEntity = false;
    }

    public UserSessionEntity(
            UUID sessionId,
            UUID familyId,
            UUID userId,
            String refreshTokenHash,
            Instant issuedAtUtc,
            Instant expiresAtUtc,
            String clientIpMasked,
            String userAgentSummary
    ) {
        this.sessionId = sessionId;
        this.familyId = familyId;
        this.userId = userId;
        this.refreshTokenHash = refreshTokenHash;
        this.status = SessionStatus.ACTIVE;
        this.issuedAtUtc = issuedAtUtc;
        this.expiresAtUtc = expiresAtUtc;
        this.clientIpMasked = clientIpMasked;
        this.userAgentSummary = userAgentSummary;
    }

    public boolean isExpiredAt(Instant now) {
        return !now.isBefore(expiresAtUtc);
    }

    public boolean isActiveAt(Instant now) {
        return status == SessionStatus.ACTIVE && !isExpiredAt(now);
    }

    public void markRotated(Instant now) {
        this.status = SessionStatus.ROTATED;
        this.revokedAtUtc = now;
        this.revokeReason = "TOKEN_ROTATED";
    }

    public void markRevoked(Instant now, String reason) {
        this.status = SessionStatus.REVOKED;
        this.revokedAtUtc = now;
        this.revokeReason = reason;
    }

    public void markCompromised(Instant now, String reason) {
        this.status = SessionStatus.COMPROMISED;
        this.revokedAtUtc = now;
        this.revokeReason = reason;
    }

    public void markExpired(Instant now) {
        this.status = SessionStatus.EXPIRED;
        this.revokedAtUtc = now;
        this.revokeReason = "TOKEN_EXPIRED";
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    @Override
    public UUID getId() {
        return sessionId;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getRefreshTokenHash() {
        return refreshTokenHash;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public Instant getIssuedAtUtc() {
        return issuedAtUtc;
    }

    public Instant getExpiresAtUtc() {
        return expiresAtUtc;
    }

    public Instant getRevokedAtUtc() {
        return revokedAtUtc;
    }

    public String getRevokeReason() {
        return revokeReason;
    }

    public String getClientIpMasked() {
        return clientIpMasked;
    }

    public String getUserAgentSummary() {
        return userAgentSummary;
    }

    @Override
    public String toString() {
        return "UserSessionEntity[sessionId=" + sessionId + ", familyId=" + familyId + ", status=" + status + "]";
    }
}
