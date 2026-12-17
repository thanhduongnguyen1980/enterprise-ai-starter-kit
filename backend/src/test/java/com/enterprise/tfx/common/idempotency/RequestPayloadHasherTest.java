package com.enterprise.tfx.common.idempotency;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RequestPayloadHasherTest {

    private final RequestPayloadHasher hasher = new RequestPayloadHasher();

    @Test
    void producesIdenticalSha256RegardlessOfKeyInsertionOrder() {
        Map<String, Object> first = new LinkedHashMap<>();
        first.put("currencyPair", "USD/VND");
        first.put("baseAmount", "1000000.00");
        first.put("direction", "BUY");

        Map<String, Object> second = new LinkedHashMap<>();
        second.put("direction", "BUY");
        second.put("baseAmount", "1000000.00");
        second.put("currencyPair", "USD/VND");

        String h1 = hasher.sha256Hex(first);
        String h2 = hasher.sha256Hex(second);

        assertThat(h1).hasSize(64).matches("^[0-9a-f]{64}$");
        assertThat(h1).isEqualTo(h2);
    }

    @Test
    void producesDifferentHashWhenPayloadChanges() {
        Map<String, Object> a = Map.of("baseAmount", "1000000.00", "direction", "BUY");
        Map<String, Object> b = Map.of("baseAmount", "1000000.01", "direction", "BUY");

        assertThat(hasher.sha256Hex(a)).isNotEqualTo(hasher.sha256Hex(b));
    }
}
