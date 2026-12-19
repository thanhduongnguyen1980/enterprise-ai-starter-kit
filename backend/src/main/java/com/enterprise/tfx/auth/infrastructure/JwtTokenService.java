package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.InvalidTokenException;
import com.enterprise.tfx.auth.domain.JwtTokenProvider;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.JwtTokenVerifier;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Issues and verifies RS256 Access JWTs (RFC 7519 / ADR-0002) using JDK 17 JCA ({@code SHA256withRSA})
 * and Jackson so no extra third-party JWT dependency is required in MVP.
 */
@Component
public class JwtTokenService implements JwtTokenProvider, JwtTokenVerifier {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenService.class);
    private static final String ALGORITHM_HEADER = "RS256";
    private static final String TYPE_HEADER = "JWT";
    private static final String JCA_SIGNATURE_ALGORITHM = "SHA256withRSA";
    private static final int MAX_TOKEN_LENGTH = 8192;
    private static final long MAX_CLOCK_SKEW_SECONDS = 30L;

    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final AuthProperties authProperties;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    private final boolean usingEphemeralKeys;
    private final String keyId;

    public JwtTokenService(AuthProperties authProperties, ObjectMapper objectMapper, Clock clock) {
        this.authProperties = authProperties;
        this.objectMapper = objectMapper;
        this.clock = clock;

        KeyPair keyPair = loadOrGenerateKeyPair(authProperties);
        this.privateKey = keyPair.getPrivate();
        this.publicKey = keyPair.getPublic();
        this.usingEphemeralKeys = authProperties.rsaPrivateKeyPem() == null || authProperties.rsaPrivateKeyPem().isBlank();
        this.keyId = authProperties.rsaKeyId();
    }

    public boolean isUsingEphemeralKeys() {
        return usingEphemeralKeys;
    }

    public String getKeyId() {
        return keyId;
    }

    @Override
    public String issueAccessToken(AuthenticatedUser user, UUID sessionId) {
        Instant now = Instant.now(clock);
        long iat = now.getEpochSecond();
        long exp = now.plus(authProperties.accessTokenTtl()).getEpochSecond();

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", ALGORITHM_HEADER);
        header.put("typ", TYPE_HEADER);
        if (keyId != null && !keyId.isBlank()) {
            header.put("kid", keyId);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("iss", authProperties.issuer());
        payload.put("aud", authProperties.audience());
        payload.put("sub", user.userId().toString());
        payload.put("username", user.username());
        payload.put("roles", user.roles().stream().sorted().toList());
        payload.put("authorities", user.authorities().stream().sorted().toList());
        payload.put("deskIds", user.deskIds().stream().map(UUID::toString).sorted().toList());
        payload.put("sid", sessionId.toString());
        payload.put("pwdChangeRequired", user.mustChangePassword());
        payload.put("jti", UUID.randomUUID().toString());
        payload.put("iat", iat);
        payload.put("nbf", iat);
        payload.put("exp", exp);

        try {
            String encodedHeader = URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(header));
            String encodedPayload = URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(payload));
            String signingInput = encodedHeader + "." + encodedPayload;
            byte[] signatureBytes = sign(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signingInput + "." + URL_ENCODER.encodeToString(signatureBytes);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign RS256 access token", ex);
        }
    }

    @Override
    public long accessTokenTtlSeconds() {
        return authProperties.accessTokenTtl().toSeconds();
    }

    @Override
    public AuthenticatedUser verifyAccessToken(String token) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            throw new InvalidTokenException("Access token is missing or malformed.");
        }

        String[] parts = token.split("\\.", -1);
        if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty() || parts[2].isEmpty()) {
            throw new InvalidTokenException("Access token format is invalid.");
        }

        try {
            JsonNode headerNode = objectMapper.readTree(URL_DECODER.decode(parts[0]));
            if (!ALGORITHM_HEADER.equals(headerNode.path("alg").asText())
                    || !TYPE_HEADER.equals(headerNode.path("typ").asText())) {
                throw new InvalidTokenException("Access token algorithm or type is unsupported.");
            }
            if (keyId != null && !keyId.isBlank()) {
                String tokenKid = headerNode.path("kid").asText("");
                if (tokenKid.isBlank() || !keyId.equals(tokenKid)) {
                    throw new InvalidTokenException("Access token key id is missing or invalid.");
                }
            }

            String signingInput = parts[0] + "." + parts[1];
            byte[] signatureBytes = URL_DECODER.decode(parts[2]);
            if (!verifySignature(signingInput.getBytes(StandardCharsets.US_ASCII), signatureBytes)) {
                throw new InvalidTokenException("Access token signature is invalid.");
            }

            JsonNode claims = objectMapper.readTree(URL_DECODER.decode(parts[1]));
            validateStandardClaims(claims);

            UUID userId = parseRequiredUuid(claims, "sub");
            UUID sessionId = parseRequiredUuid(claims, "sid");
            String username = claims.path("username").asText("");
            if (username.isBlank()) {
                throw new InvalidTokenException("Access token is missing subject username.");
            }

            Set<String> roles = readStringSet(claims.path("roles"));
            Set<String> authorities = readStringSet(claims.path("authorities"));
            Set<UUID> deskIds = readUuidSet(claims.path("deskIds"));
            boolean mustChangePassword = claims.path("pwdChangeRequired").asBoolean(false);

            return new AuthenticatedUser(userId, username, roles, authorities, deskIds, sessionId, mustChangePassword);
        } catch (InvalidTokenException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new InvalidTokenException("Access token could not be verified.");
        }
    }

    private void validateStandardClaims(JsonNode claims) {
        if (!authProperties.issuer().equals(claims.path("iss").asText())) {
            throw new InvalidTokenException("Access token issuer is invalid.");
        }
        if (!authProperties.audience().equals(claims.path("aud").asText())) {
            throw new InvalidTokenException("Access token audience is invalid.");
        }

        long nowEpochSeconds = Instant.now(clock).getEpochSecond();
        JsonNode expNode = claims.get("exp");
        if (expNode == null || !expNode.isNumber() || nowEpochSeconds >= expNode.asLong()) {
            throw new InvalidTokenException("Access token has expired.");
        }

        JsonNode nbfNode = claims.get("nbf");
        if (nbfNode != null && nbfNode.isNumber() && nbfNode.asLong() > nowEpochSeconds + MAX_CLOCK_SKEW_SECONDS) {
            throw new InvalidTokenException("Access token is not yet valid.");
        }
    }

    private UUID parseRequiredUuid(JsonNode claims, String field) {
        String value = claims.path(field).asText("");
        if (value.isBlank()) {
            throw new InvalidTokenException("Access token is missing required claim: " + field);
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            throw new InvalidTokenException("Access token claim is invalid: " + field);
        }
    }

    private Set<String> readStringSet(JsonNode node) {
        if (node == null || !node.isArray()) {
            return Set.of();
        }
        Set<String> values = new LinkedHashSet<>();
        for (JsonNode element : node) {
            if (element.isTextual() && !element.asText().isBlank()) {
                values.add(element.asText());
            }
        }
        return values;
    }

    private Set<UUID> readUuidSet(JsonNode node) {
        if (node == null || !node.isArray()) {
            return Set.of();
        }
        Set<UUID> values = new LinkedHashSet<>();
        for (JsonNode element : node) {
            if (element.isTextual() && !element.asText().isBlank()) {
                values.add(UUID.fromString(element.asText()));
            }
        }
        return values;
    }

    private byte[] sign(byte[] signingInput) throws GeneralSecurityException {
        Signature signature = Signature.getInstance(JCA_SIGNATURE_ALGORITHM);
        signature.initSign(privateKey);
        signature.update(signingInput);
        return signature.sign();
    }

    private boolean verifySignature(byte[] signingInput, byte[] signatureBytes) throws GeneralSecurityException {
        Signature signature = Signature.getInstance(JCA_SIGNATURE_ALGORITHM);
        signature.initVerify(publicKey);
        signature.update(signingInput);
        return signature.verify(signatureBytes);
    }

    private KeyPair loadOrGenerateKeyPair(AuthProperties properties) {
        boolean hasPrivate = properties.rsaPrivateKeyPem() != null && !properties.rsaPrivateKeyPem().isBlank();
        boolean hasPublic = properties.rsaPublicKeyPem() != null && !properties.rsaPublicKeyPem().isBlank();
        if (hasPrivate && hasPublic) {
            KeyPair keyPair = parsePemKeyPair(properties.rsaPrivateKeyPem(), properties.rsaPublicKeyPem());
            verifyKeyPairMatch(keyPair);
            return keyPair;
        }
        if (hasPrivate || hasPublic) {
            throw new IllegalStateException(
                    "Both tfx.auth.rsa-private-key-pem and tfx.auth.rsa-public-key-pem must be configured together."
            );
        }
        if (!properties.allowEphemeralKeys()) {
            throw new IllegalStateException(
                    "Static RSA signing keys (TFX_JWT_PRIVATE_KEY_PEM and TFX_JWT_PUBLIC_KEY_PEM) are required "
                            + "when tfx.auth.allow-ephemeral-keys is false."
            );
        }
        // shortcut: ephemeral RSA-2048 keypair generated in memory only when allow-ephemeral-keys=true (local/test).
        log.warn("No static RSA signing keys configured; generating ephemeral RSA-2048 keypair for local/test runtime.");
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to generate RSA-2048 signing keypair", ex);
        }
    }

    private void verifyKeyPairMatch(KeyPair keyPair) {
        try {
            byte[] challenge = "tfx-rsa-keypair-self-check".getBytes(StandardCharsets.UTF_8);
            Signature signer = Signature.getInstance(JCA_SIGNATURE_ALGORITHM);
            signer.initSign(keyPair.getPrivate());
            signer.update(challenge);
            byte[] sig = signer.sign();

            Signature verifier = Signature.getInstance(JCA_SIGNATURE_ALGORITHM);
            verifier.initVerify(keyPair.getPublic());
            verifier.update(challenge);
            if (!verifier.verify(sig)) {
                throw new IllegalStateException("Configured RSA private and public keys do not form a matching pair.");
            }
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to verify configured RSA keypair consistency.", ex);
        }
    }

    private KeyPair parsePemKeyPair(String privatePem, String publicPem) {
        try {
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            byte[] privateDer = decodePem(privatePem);
            byte[] publicDer = decodePem(publicPem);
            PrivateKey priv = keyFactory.generatePrivate(new PKCS8EncodedKeySpec(privateDer));
            PublicKey pub = keyFactory.generatePublic(new X509EncodedKeySpec(publicDer));
            return new KeyPair(pub, priv);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse configured RSA PEM keys", ex);
        }
    }

    private byte[] decodePem(String pem) {
        String normalized = pem.replace("\\n", "\n")
                .replaceAll("-----BEGIN [A-Z0-9 ]+-----", "")
                .replaceAll("-----END [A-Z0-9 ]+-----", "")
                .replaceAll("\\s+", "");
        return Base64.getDecoder().decode(normalized);
    }
}
