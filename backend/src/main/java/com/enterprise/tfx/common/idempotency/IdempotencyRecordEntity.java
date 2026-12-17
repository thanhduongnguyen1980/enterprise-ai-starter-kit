package com.enterprise.tfx.common.idempotency;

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
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "idempotency_records")
public class IdempotencyRecordEntity implements Persistable<UUID> {

    @Id
    @Column(name = "idempotency_id", nullable = false, updatable = false)
    private UUID idempotencyId;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "endpoint", nullable = false, updatable = false, length = 160)
    private String endpoint;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private UUID actorId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "request_sha256", nullable = false, updatable = false, length = 64, columnDefinition = "char(64)")
    private String requestSha256;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private IdempotencyStatus status;

    @Column(name = "status_code")
    private Integer statusCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "response_body", columnDefinition = "jsonb")
    private Map<String, Object> responseBody;

    @Column(name = "location_header", length = 255)
    private String locationHeader;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "expires_at_utc", nullable = false, updatable = false)
    private Instant expiresAtUtc;

    @Transient
    private boolean newEntity = true;

    protected IdempotencyRecordEntity() {
        this.newEntity = false;
    }

    public IdempotencyRecordEntity(
            UUID idempotencyId,
            String idempotencyKey,
            String endpoint,
            UUID actorId,
            String requestSha256,
            IdempotencyStatus status,
            Integer statusCode,
            Map<String, Object> responseBody,
            String locationHeader,
            Instant createdAtUtc,
            Instant expiresAtUtc
    ) {
        this.idempotencyId = idempotencyId;
        this.idempotencyKey = idempotencyKey;
        this.endpoint = endpoint;
        this.actorId = actorId;
        this.requestSha256 = requestSha256;
        this.status = status;
        this.statusCode = statusCode;
        this.responseBody = responseBody;
        this.locationHeader = locationHeader;
        this.createdAtUtc = createdAtUtc;
        this.expiresAtUtc = expiresAtUtc;
        this.newEntity = true;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    @Override
    public UUID getId() {
        return idempotencyId;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public void markCompleted(int statusCode, Map<String, Object> responseBody, String locationHeader) {
        this.status = IdempotencyStatus.COMPLETED;
        this.statusCode = statusCode;
        this.responseBody = responseBody;
        this.locationHeader = locationHeader;
    }

    public boolean isExpiredAt(Instant now) {
        return !expiresAtUtc.isAfter(now);
    }

    public UUID getIdempotencyId() {
        return idempotencyId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getRequestSha256() {
        return requestSha256;
    }

    public IdempotencyStatus getStatus() {
        return status;
    }

    public Integer getStatusCode() {
        return statusCode;
    }

    public Map<String, Object> getResponseBody() {
        return responseBody;
    }

    public String getLocationHeader() {
        return locationHeader;
    }

    public Instant getCreatedAtUtc() {
        return createdAtUtc;
    }

    public Instant getExpiresAtUtc() {
        return expiresAtUtc;
    }
}
