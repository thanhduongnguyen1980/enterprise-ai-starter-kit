package com.enterprise.tfx.common.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Computes deterministic SHA-256 hashes over canonical JSON request payloads for Idempotency-Key verification (ADR-0005).
 */
@Component
public class RequestPayloadHasher {

    private final ObjectMapper canonicalMapper;

    public RequestPayloadHasher() {
        this.canonicalMapper = JsonMapper.builder()
                .findAndAddModules()
                .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build();
    }

    public String sha256Hex(Object payload) {
        try {
            Object normalized = payload == null ? Map.of() : payload;
            byte[] jsonBytes = canonicalMapper.writeValueAsBytes(normalized);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return toHex(digest.digest(jsonBytes));
        } catch (JsonProcessingException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Failed to compute canonical SHA-256 request digest.", ex);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
