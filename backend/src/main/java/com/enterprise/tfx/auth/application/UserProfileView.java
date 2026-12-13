package com.enterprise.tfx.auth.application;

import java.util.List;
import java.util.UUID;

public record UserProfileView(
        UUID userId,
        String username,
        String fullName,
        List<String> roles,
        List<String> authorities,
        List<DeskSummaryView> desks
) {
}
