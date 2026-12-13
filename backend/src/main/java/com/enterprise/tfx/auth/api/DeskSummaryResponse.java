package com.enterprise.tfx.auth.api;

import java.util.UUID;

public record DeskSummaryResponse(
        UUID deskId,
        String code,
        String name
) {
}
