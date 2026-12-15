package com.enterprise.tfx.common.security;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reusable test-only {@link JwtTokenVerifier} for non-auth {@code @WebMvcTest} slices.
 * Exercises the real {@link SecurityConfig}, {@link JwtAuthenticationFilter}, {@link SessionStatusChecker},
 * and {@code @PreAuthorize} gates without importing {@code auth.*} internals.
 */
public class StubJwtTokenVerifier implements JwtTokenVerifier {

    private final Map<String, AuthenticatedUser> tokens = new ConcurrentHashMap<>();

    public String register(String bearerToken, AuthenticatedUser principal) {
        tokens.put(bearerToken, principal);
        return bearerToken;
    }

    public void clear() {
        tokens.clear();
    }

    @Override
    public AuthenticatedUser verifyAccessToken(String token) {
        AuthenticatedUser principal = tokens.get(token);
        if (principal == null) {
            throw new DomainException(
                    DomainErrorCategory.UNAUTHORIZED,
                    CommonErrorCode.AUTH_TOKEN_EXPIRED,
                    "Synthetic test token is unrecognized or expired."
            );
        }
        return principal;
    }
}
