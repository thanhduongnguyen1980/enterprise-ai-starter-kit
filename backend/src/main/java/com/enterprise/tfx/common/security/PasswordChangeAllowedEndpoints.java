package com.enterprise.tfx.common.security;

import java.util.List;

/**
 * Allows feature modules to register endpoints permitted while {@link AuthenticatedUser#mustChangePassword()} is true
 * (e.g., change-password, profile read, logout) without hardcoding module paths inside {@code common/security/}.
 */
public record PasswordChangeAllowedEndpoints(List<PublicEndpoint> endpoints) {

    public PasswordChangeAllowedEndpoints {
        endpoints = endpoints == null ? List.of() : List.copyOf(endpoints);
    }
}
