package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.RoleEntity;
import java.util.List;
import java.util.UUID;

public record RoleSummaryResponse(
        UUID roleId,
        String code,
        String name,
        String description,
        boolean isSystem,
        String permissionPolicy,
        String status,
        long version,
        long assignedUserCount,
        List<String> authorities
) {
    public static RoleSummaryResponse from(RoleEntity role) {
        return from(role, 0L);
    }

    public static RoleSummaryResponse from(RoleEntity role, long assignedUserCount) {
        List<String> sortedAuthorities = role.resolveActivePermissionCodes()
                .stream()
                .sorted()
                .toList();
        return new RoleSummaryResponse(
                role.getRoleId(),
                role.getCode(),
                role.getName(),
                role.getDescription(),
                role.isSystem(),
                role.getPermissionPolicy().name(),
                role.getStatus().name(),
                role.getVersion() == null ? 0L : role.getVersion(),
                assignedUserCount,
                sortedAuthorities
        );
    }
}
