package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserLockType;
import com.enterprise.tfx.auth.domain.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminUserDetailResponse(
        UUID userId,
        String username,
        String fullName,
        String email,
        UserStatus status,
        UserLockType lockType,
        int failedLoginAttempts,
        Instant lockedUntilUtc,
        Instant lockedAtUtc,
        UUID lockedBy,
        String lockedReason,
        boolean mustChangePassword,
        Instant tempPasswordExpiresAtUtc,
        Instant passwordChangedAtUtc,
        Instant lastLoginAtUtc,
        List<String> roles,
        List<String> authorities,
        List<DeskSummaryResponse> desks,
        long activeSessionCount,
        UUID createdBy,
        Instant createdAtUtc,
        UUID updatedBy,
        Instant updatedAtUtc,
        long version
) {
    public static AdminUserDetailResponse from(UserEntity user, long activeSessionCount, Instant now) {
        List<DeskSummaryResponse> desks = user.getActiveDesksSorted().stream()
                .map(desk -> new DeskSummaryResponse(desk.getDeskId(), desk.getCode(), desk.getName()))
                .toList();
        return new AdminUserDetailResponse(
                user.getUserId(),
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.getStatus(),
                user.resolveLockTypeAt(now),
                user.getFailedLoginAttempts(),
                user.getLockedUntilUtc(),
                user.getLockedAtUtc(),
                user.getLockedBy(),
                user.getLockedReason(),
                user.isMustChangePassword(),
                user.getTempPasswordExpiresAtUtc(),
                user.getPasswordChangedAtUtc(),
                user.getLastLoginAtUtc(),
                List.copyOf(user.resolveRoleCodes()),
                user.resolveAuthorities().stream().sorted().toList(),
                desks,
                activeSessionCount,
                user.getCreatedBy(),
                user.getCreatedAtUtc(),
                user.getUpdatedBy(),
                user.getUpdatedAtUtc(),
                user.getVersion() == null ? 0L : user.getVersion()
        );
    }
}
