package com.enterprise.tfx.auth.application;

import java.util.UUID;

public record DeskSummaryView(
        UUID deskId,
        String code,
        String name
) {
}
