package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.UserEntity;
import java.util.List;
import java.util.UUID;

public record UserProfileResponse(
        UUID userId,
        String username,
        String fullName,
        List<String> roles,
        List<String> authorities,
        List<DeskSummaryResponse> desks,
        boolean mustChangePassword
) {
    public UserProfileResponse(
            UUID userId,
            String username,
            String fullName,
            List<String> roles,
            List<String> authorities,
            List<DeskSummaryResponse> desks
    ) {
        this(userId, username, fullName, roles, authorities, desks, false);
    }

    public static UserProfileResponse from(UserEntity user) {
        List<DeskSummaryResponse> desks = user.getActiveDesksSorted().stream()
                .map(desk -> new DeskSummaryResponse(desk.getDeskId(), desk.getCode(), desk.getName()))
                .toList();
        return new UserProfileResponse(
                user.getUserId(),
                user.getUsername(),
                user.getFullName(),
                List.copyOf(user.resolveRoleCodes()),
                List.copyOf(user.resolveAuthorities()),
                desks,
                user.isMustChangePassword()
        );
    }
}
