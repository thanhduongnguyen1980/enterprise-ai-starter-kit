package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.util.UUID;

public interface JwtTokenProvider {

    String issueAccessToken(AuthenticatedUser user, UUID sessionId);

    long accessTokenTtlSeconds();
}
