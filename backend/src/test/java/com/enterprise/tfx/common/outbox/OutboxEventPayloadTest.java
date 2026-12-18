package com.enterprise.tfx.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OutboxEventPayloadTest {

    @Test
    void preservesNullableValuesInUnmodifiablePayload() {
        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("stpEnabled", false);
        raw.put("stpMaxAmountVnd", null);

        OutboxEventPayload event = OutboxEventPayload.v1(
                "BOOK_STP_CONFIG",
                UUID.randomUUID(),
                "BookStpConfigUpdated",
                raw
        );

        assertThat(event.payload())
                .containsEntry("stpEnabled", false)
                .containsEntry("stpMaxAmountVnd", null);
        assertThatThrownBy(() -> event.payload().put("extra", "x"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
