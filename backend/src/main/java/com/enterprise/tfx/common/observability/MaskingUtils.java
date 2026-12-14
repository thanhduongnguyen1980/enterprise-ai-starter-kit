package com.enterprise.tfx.common.observability;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Redacts Restricted fields and masks Confidential PII/financial identifiers before logging or auditing.
 */
public final class MaskingUtils {

    private static final String REDACTED = "[REDACTED]";
    private static final Set<String> RESTRICTED_KEY_FRAGMENTS = Set.of(
            "password", "passwd", "secret", "token", "authorization", "cookie", "apikey", "privatekey"
    );

    private MaskingUtils() {
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "";
        }
        int atIndex = email.indexOf('@');
        if (atIndex <= 1) {
            return "***" + (atIndex >= 0 ? email.substring(atIndex) : "");
        }
        return email.charAt(0) + "***" + email.substring(atIndex);
    }

    public static String maskIdentifier(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        if (value.length() <= 4) {
            return "****";
        }
        return "****" + value.substring(value.length() - 4);
    }

    public static Map<String, Object> redactMap(Map<String, Object> input) {
        if (input == null || input.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> sanitized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (isRestrictedKey(key)) {
                sanitized.put(key, REDACTED);
            } else if (isEmailKey(key) && value instanceof String emailValue) {
                sanitized.put(key, maskEmail(emailValue));
            } else if (value instanceof Map<?, ?> nested) {
                Map<String, Object> nestedStringMap = new LinkedHashMap<>();
                nested.forEach((k, v) -> nestedStringMap.put(String.valueOf(k), v));
                sanitized.put(key, redactMap(nestedStringMap));
            } else {
                sanitized.put(key, value);
            }
        }
        return sanitized;
    }

    private static boolean isRestrictedKey(String key) {
        if (key == null) {
            return false;
        }
        String normalized = key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return RESTRICTED_KEY_FRAGMENTS.stream().anyMatch(normalized::contains);
    }

    private static boolean isEmailKey(String key) {
        if (key == null) {
            return false;
        }
        String normalized = key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return normalized.contains("email");
    }
}
