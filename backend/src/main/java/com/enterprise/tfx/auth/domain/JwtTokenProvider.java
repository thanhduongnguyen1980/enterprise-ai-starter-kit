package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.util.UUID;

/**
 * Domain/outbound port for issuing short-lived Access JWTs, keeping {@code auth.infrastructure}
 * free of upward dependencies on {@code auth.application}.
 */
public interface JwtTokenProvider {

    String issueAccessToken(AuthenticatedUser user, UUID sessionId);

    long accessTokenTtlSeconds();
}
