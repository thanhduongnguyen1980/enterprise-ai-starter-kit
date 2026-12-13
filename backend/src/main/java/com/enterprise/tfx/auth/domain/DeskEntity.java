package com.enterprise.tfx.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "desks")
public class DeskEntity {

    @Id
    @Column(name = "desk_id", nullable = false, updatable = false)
    private UUID deskId;

    @Column(name = "code", nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "legal_entity_code", nullable = false, length = 32)
    private String legalEntityCode;

    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    protected DeskEntity() {
    }

    public DeskEntity(
            UUID deskId,
            String code,
            String name,
            String legalEntityCode,
            String status,
            Instant now
    ) {
        this.deskId = deskId;
        this.code = code;
        this.name = name;
        this.legalEntityCode = legalEntityCode;
        this.status = status;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public UUID getDeskId() {
        return deskId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getLegalEntityCode() {
        return legalEntityCode;
    }

    public String getStatus() {
        return status;
    }

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }
}
