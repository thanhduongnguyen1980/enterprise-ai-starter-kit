package com.enterprise.tfx.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "role_permissions")
public class RolePermissionEntity {

    @EmbeddedId
    private RolePermissionId id;

    @ManyToOne(fetch = jakarta.persistence.FetchType.LAZY)
    @JoinColumn(name = "role_id", insertable = false, updatable = false)
    private RoleEntity role;

    @ManyToOne(fetch = jakarta.persistence.FetchType.LAZY)
    @JoinColumn(name = "permission_id", insertable = false, updatable = false)
    private PermissionEntity permission;

    @Column(name = "granted_at_utc", nullable = false, updatable = false)
    private Instant grantedAtUtc;

    @Column(name = "granted_by")
    private UUID grantedBy;

    protected RolePermissionEntity() {}

    public RolePermissionEntity(RoleEntity role, PermissionEntity permission, UUID grantedBy, Instant now) {
        this.id = new RolePermissionId(role.getRoleId(), permission.getPermissionId());
        this.role = role;
        this.permission = permission;
        this.grantedAtUtc = now;
        this.grantedBy = grantedBy;
    }

    public RolePermissionId getId() {
        return id;
    }

    public UUID getRoleId() {
        return id != null ? id.getRoleId() : null;
    }

    public UUID getPermissionId() {
        return id != null ? id.getPermissionId() : null;
    }

    public Instant getGrantedAtUtc() {
        return grantedAtUtc;
    }

    public UUID getGrantedBy() {
        return grantedBy;
    }

    public PermissionEntity getPermission() {
        return permission;
    }

    @Embeddable
    public static class RolePermissionId implements java.io.Serializable {

        @Column(name = "role_id", nullable = false, updatable = false)
        private UUID roleId;

        @Column(name = "permission_id", nullable = false, updatable = false)
        private UUID permissionId;

        protected RolePermissionId() {}

        public RolePermissionId(UUID roleId, UUID permissionId) {
            this.roleId = roleId;
            this.permissionId = permissionId;
        }

        public UUID getRoleId() {
            return roleId;
        }

        public UUID getPermissionId() {
            return permissionId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof RolePermissionId that)) {
                return false;
            }
            return Objects.equals(roleId, that.roleId) && Objects.equals(permissionId, that.permissionId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(roleId, permissionId);
        }
    }
}