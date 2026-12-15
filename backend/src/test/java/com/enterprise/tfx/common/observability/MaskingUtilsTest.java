package com.enterprise.tfx.common.observability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MaskingUtilsTest {

    @Test
    void masksEmailsPersonNamesAndIdentifiersSafely() {
        assertThat(MaskingUtils.maskEmail("trader.nguyen@bank.vn")).isEqualTo("t***@bank.vn");
        assertThat(MaskingUtils.maskEmail(null)).isEmpty();
        assertThat(MaskingUtils.maskEmail("   ")).isEmpty();

        assertThat(MaskingUtils.maskPersonName("Nguyen Minh An")).isEqualTo("N*** M*** A***");
        assertThat(MaskingUtils.maskPersonName("Nguyễn Văn B")).isEqualTo("N*** V*** *");
        assertThat(MaskingUtils.maskPersonName("Nam")).isEqualTo("N***");
        assertThat(MaskingUtils.maskPersonName("A")).isEqualTo("*");
        assertThat(MaskingUtils.maskPersonName(null)).isEmpty();
        assertThat(MaskingUtils.maskPersonName("   ")).isEmpty();

        assertThat(MaskingUtils.maskIdentifier("1234567890")).isEqualTo("****7890");
        assertThat(MaskingUtils.maskIdentifier("999")).isEqualTo("****");
        assertThat(MaskingUtils.maskIdentifier(null)).isEmpty();
    }

    @Test
    void redactsRestrictedAndConfidentialPiiKeysRecursivelyWithoutCorruptingAuditContext() {
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("fullName", "Nguyen Minh An");
        before.put("email", "trader01@bank.vn");
        before.put("deskCodes", List.of("FX_HCM"));
        before.put("nullName", null);

        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("username", "trader01");
        raw.put("roleName", "Front Office FX Trader");
        raw.put("deskName", "Ho Chi Minh FX Spot Desk");
        raw.put("email", "trader01@bank.vn");
        raw.put("oldEmail", "legacy.user@bank.vn");
        raw.put("target_email", "new.user@bank.vn");
        raw.put("fullName", "Tran Gia Bao");
        raw.put("customer_name", "Le Thu Ha");
        raw.put("phoneNumber", "0912345678");
        raw.put("national_id", "079090123456");
        raw.put("password", "SuperSecret!2026");
        raw.put("before", before);
        raw.put("nested", Map.of(
                "refresh_token", "raw-token-value",
                "dealRef", "TFX-20261214-000001",
                "full_name", ""
        ));
        raw.put("entries", List.of(Map.of("fullName", "Pham Quoc Huy", "status", "ACTIVE")));

        Map<String, Object> sanitized = MaskingUtils.redactMap(raw);

        // Non-PII operational context remains intact
        assertThat(sanitized.get("username")).isEqualTo("trader01");
        assertThat(sanitized.get("roleName")).isEqualTo("Front Office FX Trader");
        assertThat(sanitized.get("deskName")).isEqualTo("Ho Chi Minh FX Spot Desk");

        // Confidential PII is masked
        assertThat(sanitized.get("email")).isEqualTo("t***@bank.vn");
        assertThat(sanitized.get("oldEmail")).isEqualTo("l***@bank.vn");
        assertThat(sanitized.get("target_email")).isEqualTo("n***@bank.vn");
        assertThat(sanitized.get("fullName")).isEqualTo("T*** G*** B***");
        assertThat(sanitized.get("customer_name")).isEqualTo("L*** T*** H***");
        assertThat(sanitized.get("phoneNumber")).isEqualTo("****5678");
        assertThat(sanitized.get("national_id")).isEqualTo("****3456");
        assertThat(sanitized.get("password")).isEqualTo("[REDACTED]");

        @SuppressWarnings("unchecked")
        Map<String, Object> sanitizedBefore = (Map<String, Object>) sanitized.get("before");
        assertThat(sanitizedBefore.get("fullName")).isEqualTo("N*** M*** A***");
        assertThat(sanitizedBefore.get("email")).isEqualTo("t***@bank.vn");
        assertThat(sanitizedBefore.get("deskCodes")).isEqualTo(List.of("FX_HCM"));
        assertThat(sanitizedBefore.get("nullName")).isNull();

        @SuppressWarnings("unchecked")
        Map<String, Object> nested = (Map<String, Object>) sanitized.get("nested");
        assertThat(nested.get("refresh_token")).isEqualTo("[REDACTED]");
        assertThat(nested.get("dealRef")).isEqualTo("TFX-20261214-000001");
        assertThat(nested.get("full_name")).isEqualTo("");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> entries = (List<Map<String, Object>>) sanitized.get("entries");
        assertThat(entries.get(0).get("fullName")).isEqualTo("P*** Q*** H***");
        assertThat(entries.get(0).get("status")).isEqualTo("ACTIVE");

        assertThat(MaskingUtils.redactMap(null)).isEmpty();
        assertThat(MaskingUtils.redactMap(Map.of())).isEmpty();
    }
}
