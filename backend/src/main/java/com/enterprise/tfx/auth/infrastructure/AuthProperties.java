package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.AuthSettings;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tfx.auth")
public record AuthProperties(
        String issuer,
        String audience,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        Duration absoluteSessionTtl,
        int maxFailedLoginAttempts,
        Duration lockoutDuration,
        String rsaPrivateKeyPem,
        String rsaPublicKeyPem,
        String rsaKeyId,
        boolean allowEphemeralKeys,
        String cookieName,
        boolean cookieSecure,
        String cookieSameSite,
        String cookiePath,
        List<String> allowedOrigins,
        DevSeedProperties devSeed
) implements AuthSettings {
    public AuthProperties {
        issuer = (issuer == null || issuer.isBlank()) ? "tfx-backend" : issuer;
        audience = (audience == null || audience.isBlank()) ? "tfx-api" : audience;
        accessTokenTtl = requirePositive("accessTokenTtl", accessTokenTtl == null ? Duration.ofMinutes(15) : accessTokenTtl);
        refreshTokenTtl = requirePositive("refreshTokenTtl", refreshTokenTtl == null ? Duration.ofHours(2) : refreshTokenTtl);
        absoluteSessionTtl = requirePositive("absoluteSessionTtl", absoluteSessionTtl == null ? Duration.ofHours(8) : absoluteSessionTtl);
        if (refreshTokenTtl.compareTo(absoluteSessionTtl) > 0) {
            refreshTokenTtl = absoluteSessionTtl;
        }
        maxFailedLoginAttempts = maxFailedLoginAttempts <= 0 ? 5 : maxFailedLoginAttempts;
        lockoutDuration = requirePositive("lockoutDuration", lockoutDuration == null ? Duration.ofMinutes(15) : lockoutDuration);
        cookieName = (cookieName == null || cookieName.isBlank()) ? "tfx_rt" : cookieName;
        cookieSameSite = (cookieSameSite == null || cookieSameSite.isBlank()) ? "Strict" : cookieSameSite;
        cookiePath = (cookiePath == null || cookiePath.isBlank()) ? "/api/v1/auth" : cookiePath;
        // Fail-closed: never silently fall back to localhost in shared/production code.
        allowedOrigins = AuthSettings.normalizeAllowedOrigins(allowedOrigins);
        devSeed = devSeed == null ? new DevSeedProperties(false, "") : devSeed;
    }

    private static Duration requirePositive(String field, Duration value) {
        if (value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(
                    "tfx.auth." + field + " must be strictly positive (got " + value + ")."
            );
        }
        return value;
    }

    public static AuthProperties defaults() {
        return new AuthProperties(
                "tfx-backend",
                "tfx-api",
                Duration.ofMinutes(15),
                Duration.ofHours(2),
                Duration.ofHours(8),
                5,
                Duration.ofMinutes(15),
                null,
                null,
                null,
                false,
                "tfx_rt",
                true,
                "Strict",
                "/api/v1/auth",
                List.of(),
                new DevSeedProperties(false, "")
        );
    }

    public static AuthProperties ephemeralForTesting() {
        return new AuthProperties(
                "tfx-backend",
                "tfx-api",
                Duration.ofMinutes(15),
                Duration.ofHours(2),
                Duration.ofHours(8),
                5,
                Duration.ofMinutes(15),
                null,
                null,
                null,
                true,
                "tfx_rt",
                true,
                "Strict",
                "/api/v1/auth",
                List.of("http://localhost:5173"),
                new DevSeedProperties(false, "")
        );
    }

    public record DevSeedProperties(boolean enabled, String password) {
        @Override
        public String toString() {
            return "DevSeedProperties[enabled=" + enabled + ", password=[REDACTED]]";
        }
    }

    @Override
    public String toString() {
        return "AuthProperties[issuer=" + issuer + ", audience=" + audience
                + ", accessTokenTtl=" + accessTokenTtl + ", refreshTokenTtl=" + refreshTokenTtl
                + ", absoluteSessionTtl=" + absoluteSessionTtl
                + ", cookieName=" + cookieName + ", cookieSecure=" + cookieSecure + "]";
    }
}
