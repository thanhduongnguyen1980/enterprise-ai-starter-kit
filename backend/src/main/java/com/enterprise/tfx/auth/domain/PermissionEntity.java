package com.enterprise.tfx.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "permissions")
public class PermissionEntity {

    @Id
    @Column(name = "permission_id", nullable = false, updatable = false)
    private UUID permissionId;

    @Column(name = "code", nullable = false, unique = true, length = 64, updatable = false)
    private String code;

    @Column(name = "resource", nullable = false, length = 32, updatable = false)
    private String resource;

    @Column(name = "action", nullable = false, length = 32, updatable = false)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 16, updatable = false)
    private PermissionScope scope;

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Column(name = "is_sensitive", nullable = false)
    private boolean sensitive;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    protected PermissionEntity() {
    }

    public PermissionEntity(
            UUID permissionId,
            String code,
            String resource,
            String action,
            PermissionScope scope,
            String description,
            boolean sensitive,
            boolean active,
            Instant createdAtUtc
    ) {
        this.permissionId = permissionId;
        this.code = code;
        this.resource = resource;
        this.action = action;
        this.scope = scope;
        this.description = description;
        this.sensitive = sensitive;
        this.active = active;
        this.createdAtUtc = createdAtUtc;
    }

    public UUID getPermissionId() {
        return permissionId;
    }

    public String getCode() {
        return code;
    }

    public String getResource() {
        return resource;
    }

    public String getAction() {
        return action;
    }

    public PermissionScope getScope() {
        return scope;
    }

    public String getDescription() {
        return description;
    }

    public boolean isSensitive() {
        return sensitive;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAtUtc() {
        return createdAtUtc;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PermissionEntity that)) {
            return false;
        }
        return Objects.equals(permissionId, that.permissionId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(permissionId);
    }
}
