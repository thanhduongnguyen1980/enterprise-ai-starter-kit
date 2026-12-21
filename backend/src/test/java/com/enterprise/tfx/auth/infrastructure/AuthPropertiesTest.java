package com.enterprise.tfx.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class AuthPropertiesTest {

    @Test
    void defaultsFailClosedWithEmptyAllowedOriginsAndSafeFiniteTtls() {
        AuthProperties defaults = AuthProperties.defaults();
        assertThat(defaults.allowedOrigins()).isEmpty();
        assertThat(defaults.accessTokenTtl()).isEqualTo(Duration.ofMinutes(15));
        assertThat(defaults.refreshTokenTtl()).isEqualTo(Duration.ofHours(2));
        assertThat(defaults.absoluteSessionTtl()).isEqualTo(Duration.ofHours(8));
        assertThat(defaults.lockoutDuration()).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void rejectsZeroOrNegativeDurationsAndClampsIdleToAbsolute() {
        assertThatThrownBy(() -> build(Duration.ZERO, Duration.ofHours(2), Duration.ofHours(8), Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("accessTokenTtl");
        assertThatThrownBy(() -> build(Duration.ofMinutes(15), Duration.ofMinutes(-1), Duration.ofHours(8), Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("refreshTokenTtl");
        assertThatThrownBy(() -> build(Duration.ofMinutes(15), Duration.ofHours(2), Duration.ZERO, Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("absoluteSessionTtl");
        assertThatThrownBy(() -> build(Duration.ofMinutes(15), Duration.ofHours(2), Duration.ofHours(8), Duration.ofSeconds(-5)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lockoutDuration");

        AuthProperties clamped = build(
                Duration.ofMinutes(15),
                Duration.ofHours(12),
                Duration.ofHours(8),
                Duration.ofMinutes(15)
        );
        assertThat(clamped.refreshTokenTtl()).isEqualTo(Duration.ofHours(8));
    }

    private static AuthProperties build(
            Duration accessTtl,
            Duration refreshTtl,
            Duration absoluteTtl,
            Duration lockoutDuration
    ) {
        return new AuthProperties(
                "tfx-backend",
                "tfx-api",
                accessTtl,
                refreshTtl,
                absoluteTtl,
                5,
                lockoutDuration,
                null,
                null,
                null,
                false,
                "tfx_rt",
                true,
                "Strict",
                "/api/v1/auth",
                List.of(),
                new AuthProperties.DevSeedProperties(false, "")
        );
    }
}
