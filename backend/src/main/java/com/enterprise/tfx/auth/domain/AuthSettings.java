package com.enterprise.tfx.auth.domain;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Pure policy/configuration view implemented by {@code auth.infrastructure.AuthProperties},
 * decoupling {@code auth.api} and {@code auth.application} from infrastructure configuration bindings.
 */
public interface AuthSettings {

    Duration accessTokenTtl();

    Duration refreshTokenTtl();

    Duration absoluteSessionTtl();

    int maxFailedLoginAttempts();

    Duration lockoutDuration();

    String cookieName();

    boolean cookieSecure();

    String cookieSameSite();

    String cookiePath();

    List<String> allowedOrigins();

    /**
     * Normalizes an HTTP origin value (trims whitespace, strips matching surrounding quotes from
     * {@code .properties} env imports, strips trailing slashes, and lowercases per RFC 6454).
     */
    static String normalizeOrigin(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            value = value.substring(1, value.length() - 1).trim();
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value.toLowerCase(Locale.ROOT);
    }

    /**
     * Expands comma-separated origin entries and normalizes every entry consistently across
     * CORS and refresh-origin checks.
     */
    static List<String> normalizeAllowedOrigins(List<String> rawOrigins) {
        if (rawOrigins == null || rawOrigins.isEmpty()) {
            return List.of();
        }
        return rawOrigins.stream()
                .filter(item -> item != null && !item.isBlank())
                .flatMap(item -> Arrays.stream(item.split(",")))
                .map(AuthSettings::normalizeOrigin)
                .filter(item -> !item.isEmpty())
                .distinct()
                .toList();
    }
}
