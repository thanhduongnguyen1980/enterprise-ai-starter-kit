package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.PermissionEntity;
import java.util.UUID;

public record PermissionResponse(
        UUID permissionId,
        String code,
        String resource,
        String action,
        String scope,
        String description,
        boolean sensitive,
        boolean active
) {
    public static PermissionResponse from(PermissionEntity entity) {
        return new PermissionResponse(
                entity.getPermissionId(),
                entity.getCode(),
                entity.getResource(),
                entity.getAction(),
                entity.getScope().name(),
                entity.getDescription(),
                entity.isSensitive(),
                entity.isActive()
        );
    }
}
