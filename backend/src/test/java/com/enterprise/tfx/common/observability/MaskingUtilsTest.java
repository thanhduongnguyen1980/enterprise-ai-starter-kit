package com.enterprise.tfx.common.observability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class MaskingUtilsTest {

    @Test
    void masksEmailsAndIdentifiersSafely() {
        assertThat(MaskingUtils.maskEmail("trader.nguyen@bank.vn")).isEqualTo("t***@bank.vn");
        assertThat(MaskingUtils.maskIdentifier("1234567890")).isEqualTo("****7890");
        assertThat(MaskingUtils.maskIdentifier("999")).isEqualTo("****");
    }

    @Test
    void redactsRestrictedKeysRecursively() {
        Map<String, Object> raw = Map.of(
                "username", "trader01",
                "email", "trader01@bank.vn",
                "oldEmail", "legacy.user@bank.vn",
                "target_email", "new.user@bank.vn",
                "password", "SuperSecret!2026",
                "nested", Map.of(
                        "refresh_token", "raw-token-value",
                        "dealRef", "TFX-20261214-000001"
                )
        );

        Map<String, Object> sanitized = MaskingUtils.redactMap(raw);

        assertThat(sanitized.get("username")).isEqualTo("trader01");
        assertThat(sanitized.get("email")).isEqualTo("t***@bank.vn");
        assertThat(sanitized.get("oldEmail")).isEqualTo("l***@bank.vn");
        assertThat(sanitized.get("target_email")).isEqualTo("n***@bank.vn");
        assertThat(sanitized.get("password")).isEqualTo("[REDACTED]");
        @SuppressWarnings("unchecked")
        Map<String, Object> nested = (Map<String, Object>) sanitized.get("nested");
        assertThat(nested.get("refresh_token")).isEqualTo("[REDACTED]");
        assertThat(nested.get("dealRef")).isEqualTo("TFX-20261214-000001");
    }
}
