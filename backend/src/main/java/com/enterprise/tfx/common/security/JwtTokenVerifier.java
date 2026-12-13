package com.enterprise.tfx.common.security;

/**
 * Verifies inbound Bearer Access JWTs and maps verified claims to an {@link AuthenticatedUser}.
 */
public interface JwtTokenVerifier {

    AuthenticatedUser verifyAccessToken(String token);
}
