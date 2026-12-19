package com.enterprise.tfx.common.observability;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Redacts Restricted fields and masks Confidential PII/financial identifiers before logging or auditing.
 */
public final class MaskingUtils {

    private static final String REDACTED = "[REDACTED]";
    private static final Set<String> RESTRICTED_KEY_FRAGMENTS = Set.of(
            "password", "passwd", "secret", "token", "authorization", "cookie", "apikey", "privatekey",
            "pin", "cvv", "otp", "totp", "bearer", "credential", "sessionid", "refresh", "jti", "salt"
    );
    private static final Set<String> PERSON_NAME_KEYS = Set.of(
            "fullname", "customername", "displayname", "firstname", "lastname", "givenname", "familyname", "surname"
    );
    private static final Set<String> CONFIDENTIAL_IDENTIFIER_FRAGMENTS = Set.of(
            "phone", "mobile", "nationalid", "passport", "taxid", "taxcode", "accountnumber", "iban"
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

    public static String maskPersonName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "";
        }
        String[] tokens = fullName.trim().split("\\s+");
        StringBuilder masked = new StringBuilder();
        for (int i = 0; i < tokens.length; i++) {
            if (i > 0) {
                masked.append(' ');
            }
            String token = tokens[i];
            if (token.codePointCount(0, token.length()) <= 1) {
                masked.append('*');
            } else {
                int firstCharEnd = token.offsetByCodePoints(0, 1);
                masked.append(token, 0, firstCharEnd).append("***");
            }
        }
        return masked.toString();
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
            sanitized.put(key, sanitizeEntryValue(key, value));
        }
        return sanitized;
    }

    private static Object sanitizeEntryValue(String key, Object value) {
        if (isRestrictedKey(key)) {
            return REDACTED;
        }
        if (value instanceof String strValue) {
            if (isEmailKey(key)) {
                return maskEmail(strValue);
            }
            if (isPersonNameKey(key)) {
                return maskPersonName(strValue);
            }
            if (isConfidentialIdentifierKey(key)) {
                return maskIdentifier(strValue);
            }
            return strValue;
        }
        if (value instanceof Map<?, ?> nested) {
            Map<String, Object> nestedStringMap = new LinkedHashMap<>();
            nested.forEach((k, v) -> nestedStringMap.put(String.valueOf(k), v));
            return redactMap(nestedStringMap);
        }
        if (value instanceof Collection<?> collection) {
            List<Object> sanitizedItems = new ArrayList<>(collection.size());
            for (Object item : collection) {
                if (item instanceof Map<?, ?> nestedMap) {
                    Map<String, Object> nestedStringMap = new LinkedHashMap<>();
                    nestedMap.forEach((k, v) -> nestedStringMap.put(String.valueOf(k), v));
                    sanitizedItems.add(redactMap(nestedStringMap));
                } else if (item instanceof String strItem) {
                    if (isEmailKey(key)) {
                        sanitizedItems.add(maskEmail(strItem));
                    } else if (isPersonNameKey(key)) {
                        sanitizedItems.add(maskPersonName(strItem));
                    } else if (isConfidentialIdentifierKey(key)) {
                        sanitizedItems.add(maskIdentifier(strItem));
                    } else {
                        sanitizedItems.add(strItem);
                    }
                } else {
                    sanitizedItems.add(item);
                }
            }
            return sanitizedItems;
        }
        return value;
    }

    private static String normalizeKey(String key) {
        return key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
    }

    private static boolean isRestrictedKey(String key) {
        if (key == null) {
            return false;
        }
        String normalized = normalizeKey(key);
        return RESTRICTED_KEY_FRAGMENTS.stream().anyMatch(normalized::contains);
    }

    private static boolean isEmailKey(String key) {
        if (key == null) {
            return false;
        }
        return normalizeKey(key).contains("email");
    }

    private static boolean isPersonNameKey(String key) {
        if (key == null) {
            return false;
        }
        String normalized = normalizeKey(key);
        return PERSON_NAME_KEYS.stream().anyMatch(
                fragment -> normalized.equals(fragment) || normalized.endsWith(fragment)
        );
    }

    private static boolean isConfidentialIdentifierKey(String key) {
        if (key == null) {
            return false;
        }
        String normalized = normalizeKey(key);
        return CONFIDENTIAL_IDENTIFIER_FRAGMENTS.stream().anyMatch(normalized::contains);
    }

    /**
     * Masks all strings in a collection using {@link #maskIdentifier(String)}.
     * Returns empty list if input is null or empty.
     */
    public static List<String> maskCollection(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        List<String> masked = new ArrayList<>(values.size());
        for (String value : values) {
            masked.add(maskIdentifier(value));
        }
        return masked;
    }
}
