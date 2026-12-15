package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.RoleEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoleDetailResponse(
        UUID roleId,
        String code,
        String name,
        String description,
        boolean isSystem,
        String permissionPolicy,
        String status,
        long version,
        long assignedUserCount,
        long activeSessionCount,
        List<String> authorities,
        Instant createdAtUtc,
        Instant updatedAtUtc
) {
    public static RoleDetailResponse from(RoleEntity role, long assignedUserCount, long activeSessionCount) {
        List<String> sortedAuthorities = role.resolveActivePermissionCodes()
                .stream()
                .sorted()
                .toList();
        return new RoleDetailResponse(
                role.getRoleId(),
                role.getCode(),
                role.getName(),
                role.getDescription(),
                role.isSystem(),
                role.getPermissionPolicy().name(),
                role.getStatus().name(),
                role.getVersion() == null ? 0L : role.getVersion(),
                assignedUserCount,
                activeSessionCount,
                sortedAuthorities,
                role.getCreatedAtUtc(),
                role.getUpdatedAtUtc()
        );
    }
}
