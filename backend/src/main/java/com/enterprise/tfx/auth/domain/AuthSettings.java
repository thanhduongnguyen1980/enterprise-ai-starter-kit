package com.enterprise.tfx.auth.domain;

import java.time.Duration;
import java.util.List;

/**
 * Pure policy/configuration view implemented by {@code auth.infrastructure.AuthProperties},
 * decoupling {@code auth.api} and {@code auth.application} from infrastructure configuration bindings.
 */
public interface AuthSettings {

    Duration accessTokenTtl();

    Duration refreshTokenTtl();

    int maxFailedLoginAttempts();

    Duration lockoutDuration();

    String cookieName();

    boolean cookieSecure();

    String cookieSameSite();

    String cookiePath();

    List<String> allowedOrigins();
}
