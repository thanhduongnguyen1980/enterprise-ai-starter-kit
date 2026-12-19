package com.enterprise.tfx.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Entity
@Table(name = "roles")
public class RoleEntity {

    @Id
    @Column(name = "role_id", nullable = false, updatable = false)
    private UUID roleId;

    @Column(name = "code", nullable = false, unique = true, length = 32, updatable = false)
    private String code;

    @Column(name = "name", nullable = false, length = 64)
    private String name;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "is_system", nullable = false, updatable = false)
    private boolean system;

    @Enumerated(EnumType.STRING)
    @Column(name = "permission_policy", nullable = false, length = 32)
    private PermissionPolicy permissionPolicy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private RoleStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    @OneToMany(mappedBy = "role", fetch = FetchType.LAZY)
    private Set<RolePermissionEntity> rolePermissions = new LinkedHashSet<>();

    protected RoleEntity() {
    }

    public RoleEntity(UUID roleId, String code, String name) {
        this(
                roleId,
                code,
                name,
                null,
                false,
                PermissionPolicy.CUSTOM,
                RoleStatus.ACTIVE,
                null,
                Instant.EPOCH
        );
    }

    public RoleEntity(
            UUID roleId,
            String code,
            String name,
            String description,
            boolean system,
            PermissionPolicy permissionPolicy,
            RoleStatus status,
            UUID actorId,
            Instant now
    ) {
        this.roleId = roleId;
        this.code = code.trim().toUpperCase(Locale.ROOT);
        this.name = name.trim();
        this.description = normalizeDescription(description);
        this.system = system;
        this.permissionPolicy = permissionPolicy;
        this.status = status;
        this.version = null;
        this.createdBy = actorId;
        this.updatedBy = actorId;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public static RoleEntity createCustom(
            UUID roleId,
            String code,
            String name,
            String description,
            UUID actorId,
            Instant now
    ) {
        return new RoleEntity(
                roleId,
                code,
                name,
                description,
                false,
                PermissionPolicy.CUSTOM,
                RoleStatus.ACTIVE,
                actorId,
                now
        );
    }

    public void updateMetadata(String newName, String newDescription, RoleStatus newStatus, UUID actorId, Instant now) {
        this.name = newName.trim();
        this.description = normalizeDescription(newDescription);
        this.status = newStatus;
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public void replacePermissions(Collection<PermissionEntity> newPermissions, UUID actorId, Instant now) {
        this.rolePermissions.clear();
        if (newPermissions != null) {
            for (PermissionEntity perm : newPermissions) {
                this.rolePermissions.add(new RolePermissionEntity(this, perm, actorId, now));
            }
        }
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public boolean isActive() {
        return status == RoleStatus.ACTIVE;
    }

    public Set<String> resolveActivePermissionCodes() {
        if (!isActive()) {
            return Set.of();
        }
        return rolePermissions.stream()
                .map(RolePermissionEntity::getPermission)
                .filter(PermissionEntity::isActive)
                .map(PermissionEntity::getCode)
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static String normalizeDescription(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public UUID getRoleId() {
        return roleId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean isSystem() {
        return system;
    }

    public PermissionPolicy getPermissionPolicy() {
        return permissionPolicy;
    }

    public RoleStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public Instant getCreatedAtUtc() {
        return createdAtUtc;
    }

    public Instant getUpdatedAtUtc() {
        return updatedAtUtc;
    }

    public Set<PermissionEntity> getPermissions() {
        return rolePermissions.stream()
                .map(RolePermissionEntity::getPermission)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public void setRolePermissions(Set<RolePermissionEntity> rolePermissions) {
        this.rolePermissions = rolePermissions != null ? rolePermissions : new LinkedHashSet<>();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RoleEntity that)) {
            return false;
        }
        return Objects.equals(roleId, that.roleId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(roleId);
    }
}
