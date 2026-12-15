package com.enterprise.tfx.auth.application;

public record UpdateRolePermissionsResponse(
        RoleDetailResponse role,
        long affectedUsersCount,
        long revokedSessionsCount
) {
}
