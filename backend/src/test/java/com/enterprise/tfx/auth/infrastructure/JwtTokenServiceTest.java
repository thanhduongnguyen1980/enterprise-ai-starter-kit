package com.enterprise.tfx.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.enterprise.tfx.auth.domain.InvalidTokenException;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtTokenServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Instant fixedNow = Instant.parse("2026-12-14T08:00:00Z");

    @Test
    void issuesAndVerifiesRs256AccessTokenWithAllClaims() {
        Clock clock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        JwtTokenService tokenService = new JwtTokenService(AuthProperties.ephemeralForTesting(), objectMapper, clock);

        UUID userId = UUID.randomUUID();
        UUID deskId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        AuthenticatedUser original = new AuthenticatedUser(
                userId,
                "trader_hcm01",
                Set.of("FO_TRADER"),
                Set.of("FX_DEAL_CREATE", "FX_DEAL_READ"),
                Set.of(deskId),
                sessionId
        );

        String jwt = tokenService.issueAccessToken(original, sessionId);
        AuthenticatedUser verified = tokenService.verifyAccessToken(jwt);

        assertThat(verified.userId()).isEqualTo(userId);
        assertThat(verified.username()).isEqualTo("trader_hcm01");
        assertThat(verified.roles()).containsExactly("FO_TRADER");
        assertThat(verified.authorities()).containsExactlyInAnyOrder("FX_DEAL_CREATE", "FX_DEAL_READ");
        assertThat(verified.deskIds()).containsExactly(deskId);
        assertThat(verified.sessionId()).isEqualTo(sessionId);
        assertThat(verified.mustChangePassword()).isFalse();

        AuthenticatedUser forcedChange = new AuthenticatedUser(
                userId,
                "trader_hcm01",
                Set.of("FO_TRADER"),
                Set.of("FX_DEAL_READ"),
                Set.of(deskId),
                sessionId,
                true
        );
        AuthenticatedUser verifiedForced = tokenService.verifyAccessToken(
                tokenService.issueAccessToken(forcedChange, sessionId)
        );
        assertThat(verifiedForced.mustChangePassword()).isTrue();
    }

    @Test
    void rejectsExpiredTokenTamperedPayloadAndAlgNoneAttack() throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        KeyPair pair = keyGen.generateKeyPair();
        String privatePem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----";
        String publicPem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getEncoder().encodeToString(pair.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";

        AuthProperties props = new AuthProperties(
                "tfx-backend",
                "tfx-api",
                Duration.ofMinutes(15),
                Duration.ofHours(2),
                Duration.ofHours(8),
                5,
                Duration.ofMinutes(15),
                privatePem,
                publicPem,
                null,
                false,
                "tfx_rt",
                true,
                "Strict",
                "/api/v1/auth",
                List.of("http://localhost:5173"),
                new AuthProperties.DevSeedProperties(false, "")
        );

        JwtTokenService issuer = new JwtTokenService(props, objectMapper, Clock.fixed(fixedNow, ZoneOffset.UTC));
        JwtTokenService expiredVerifier = new JwtTokenService(
                props,
                objectMapper,
                Clock.fixed(fixedNow.plus(Duration.ofMinutes(16)), ZoneOffset.UTC)
        );

        UUID sessionId = UUID.randomUUID();
        AuthenticatedUser user = new AuthenticatedUser(
                UUID.randomUUID(), "trader_hcm01", Set.of("FO_TRADER"), Set.of("FX_DEAL_READ"), Set.of(), sessionId
        );

        String validToken = issuer.issueAccessToken(user, sessionId);

        // Expired token rejected
        assertThatThrownBy(() -> expiredVerifier.verifyAccessToken(validToken))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired");

        // Tampered payload rejected
        String[] parts = validToken.split("\\.");
        String tamperedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"tampered\"}".getBytes(StandardCharsets.UTF_8));
        String tamperedToken = parts[0] + "." + tamperedPayload + "." + parts[2];
        assertThatThrownBy(() -> issuer.verifyAccessToken(tamperedToken))
                .isInstanceOf(InvalidTokenException.class);

        // alg=none downgrade attack rejected
        String algNoneHeader = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String algNoneToken = algNoneHeader + "." + parts[1] + "." + parts[2];
        assertThatThrownBy(() -> issuer.verifyAccessToken(algNoneToken))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void failsStartupWhenEphemeralKeysDisallowedAndPemKeysMissing() {
        Clock clock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        assertThatThrownBy(() -> new JwtTokenService(AuthProperties.defaults(), objectMapper, clock))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("allow-ephemeral-keys is false");
    }
}
