package com.enterprise.tfx.auth.application;

import java.util.UUID;

public record DeskSummaryResponse(
        UUID deskId,
        String code,
        String name
) {
}
