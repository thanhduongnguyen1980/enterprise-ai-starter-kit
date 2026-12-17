package com.enterprise.tfx.common.security;

import java.util.UUID;

/**
 * Immutable read-only projection of a trading desk exposed across module boundaries (ADR-0008).
 */
public record DeskReference(
        UUID deskId,
        String code,
        String name,
        String legalEntityCode,
        String status
) {
    public boolean isActive() {
        return "ACTIVE".equals(status);
    }
}
