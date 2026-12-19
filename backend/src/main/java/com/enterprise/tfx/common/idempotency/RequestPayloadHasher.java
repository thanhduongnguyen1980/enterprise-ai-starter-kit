package com.enterprise.tfx.common.idempotency;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import java.io.IOException;
import java.math.BigDecimal;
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
        SimpleModule canonicalBigDecimalModule = new SimpleModule("canonical-bigdecimal");
        canonicalBigDecimalModule.addSerializer(BigDecimal.class, new CanonicalBigDecimalSerializer());
        this.canonicalMapper = JsonMapper.builder()
                .findAndAddModules()
                .addModule(canonicalBigDecimalModule)
                .enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .enable(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN)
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

    private static final class CanonicalBigDecimalSerializer extends JsonSerializer<BigDecimal> {
        @Override
        public void serialize(BigDecimal value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
            if (value == null) {
                gen.writeNull();
                return;
            }
            BigDecimal normalized = value.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : value.stripTrailingZeros();
            if (normalized.scale() < 0) {
                normalized = normalized.setScale(0);
            }
            gen.writeString(normalized.toPlainString());
        }
    }
}
