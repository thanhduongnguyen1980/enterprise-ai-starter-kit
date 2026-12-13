package com.enterprise.tfx.common.security;

import java.util.Optional;

/**
 * Decouples business modules from the authentication mechanism (Option A JWT in MVP vs Enterprise OIDC later).
 */
public interface CurrentUserProvider {

    Optional<AuthenticatedUser> findCurrentUser();

    default AuthenticatedUser requireCurrentUser() {
        return findCurrentUser()
                .orElseThrow(() -> new IllegalStateException("No authenticated user present in security context"));
    }
}
