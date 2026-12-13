package com.enterprise.tfx.auth.api;

import java.util.List;
import java.util.UUID;

public record UserProfileResponse(
        UUID userId,
        String username,
        String fullName,
        List<String> roles,
        List<String> authorities,
        List<DeskSummaryResponse> desks
) {
}
