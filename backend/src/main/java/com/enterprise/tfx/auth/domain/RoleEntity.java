package com.enterprise.tfx.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "roles")
public class RoleEntity {

    @Id
    @Column(name = "role_id", nullable = false, updatable = false)
    private UUID roleId;

    @Column(name = "code", nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "name", nullable = false, length = 64)
    private String name;

    protected RoleEntity() {
    }

    public RoleEntity(UUID roleId, String code, String name) {
        this.roleId = roleId;
        this.code = code;
        this.name = name;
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
}
