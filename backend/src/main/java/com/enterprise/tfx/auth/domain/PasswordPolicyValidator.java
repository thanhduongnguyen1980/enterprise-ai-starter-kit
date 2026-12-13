package com.enterprise.tfx.auth.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Enforces BR-AUTH-01 password policy (>= 12 chars with uppercase, lowercase, digit, and special character).
 */
public final class PasswordPolicyValidator {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    private PasswordPolicyValidator() {
    }

    public static List<String> validate(String rawPassword) {
        List<String> violations = new ArrayList<>();
        if (rawPassword == null || rawPassword.length() < MIN_LENGTH) {
            violations.add("Password must be at least " + MIN_LENGTH + " characters long.");
            return violations;
        }
        if (rawPassword.length() > MAX_LENGTH) {
            violations.add("Password must not exceed " + MAX_LENGTH + " characters.");
        }
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        boolean hasSpecial = false;
        for (int i = 0; i < rawPassword.length(); i++) {
            char ch = rawPassword.charAt(i);
            if (Character.isUpperCase(ch)) {
                hasUpper = true;
            } else if (Character.isLowerCase(ch)) {
                hasLower = true;
            } else if (Character.isDigit(ch)) {
                hasDigit = true;
            } else if (!Character.isWhitespace(ch)) {
                hasSpecial = true;
            }
        }
        if (!hasUpper) {
            violations.add("Password must contain at least one uppercase letter.");
        }
        if (!hasLower) {
            violations.add("Password must contain at least one lowercase letter.");
        }
        if (!hasDigit) {
            violations.add("Password must contain at least one digit.");
        }
        if (!hasSpecial) {
            violations.add("Password must contain at least one special character.");
        }
        return violations;
    }

    public static boolean isValid(String rawPassword) {
        return validate(rawPassword).isEmpty();
    }
}
