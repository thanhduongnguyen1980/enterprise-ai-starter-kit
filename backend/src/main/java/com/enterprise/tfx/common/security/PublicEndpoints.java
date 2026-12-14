package com.enterprise.tfx.common.security;

import java.util.List;

/**
 * Allows each feature module to register its own unauthenticated endpoints without hardcoding
 * module URLs inside {@code common/security/}.
 */
public record PublicEndpoints(List<PublicEndpoint> endpoints) {

    public PublicEndpoints {
        endpoints = endpoints == null ? List.of() : List.copyOf(endpoints);
    }
}
