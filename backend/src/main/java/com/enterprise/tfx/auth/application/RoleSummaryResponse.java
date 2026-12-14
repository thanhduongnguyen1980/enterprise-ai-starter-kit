package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.RoleEntity;
import java.util.List;
import java.util.UUID;

public record RoleSummaryResponse(
        UUID roleId,
        String code,
        String name,
        List<String> authorities
) {
    public static RoleSummaryResponse from(RoleEntity role) {
        List<String> sortedAuthorities = RoleAuthorityRegistry.resolveAuthorities(role.getCode())
                .stream()
                .sorted()
                .toList();
        return new RoleSummaryResponse(role.getRoleId(), role.getCode(), role.getName(), sortedAuthorities);
    }
}
