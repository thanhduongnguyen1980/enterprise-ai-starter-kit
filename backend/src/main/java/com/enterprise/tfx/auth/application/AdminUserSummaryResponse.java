package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserLockType;
import com.enterprise.tfx.auth.domain.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminUserSummaryResponse(
        UUID userId,
        String username,
        String fullName,
        String email,
        UserStatus status,
        UserLockType lockType,
        boolean mustChangePassword,
        List<String> roles,
        List<DeskSummaryResponse> desks,
        Instant lastLoginAtUtc,
        Instant createdAtUtc,
        Instant updatedAtUtc,
        long version
) {
    public static AdminUserSummaryResponse from(UserEntity user, Instant now) {
        List<DeskSummaryResponse> desks = user.getActiveDesksSorted().stream()
                .map(desk -> new DeskSummaryResponse(desk.getDeskId(), desk.getCode(), desk.getName()))
                .toList();
        return new AdminUserSummaryResponse(
                user.getUserId(),
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.getStatus(),
                user.resolveLockTypeAt(now),
                user.isMustChangePassword(),
                List.copyOf(user.resolveRoleCodes()),
                desks,
                user.getLastLoginAtUtc(),
                user.getCreatedAtUtc(),
                user.getUpdatedAtUtc(),
                user.getVersion() == null ? 0L : user.getVersion()
        );
    }
}
