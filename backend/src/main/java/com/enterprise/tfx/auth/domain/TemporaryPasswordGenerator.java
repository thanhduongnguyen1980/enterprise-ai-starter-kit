package com.enterprise.tfx.auth.domain;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Generates cryptographically strong 16-character temporary passwords guaranteed to satisfy BR-AUTH-01.
 */
@Component
public class TemporaryPasswordGenerator {

    public static final int DEFAULT_LENGTH = 16;

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SPECIAL = "!@#$%^&*-_=+";
    private static final String ALL = UPPER + LOWER + DIGITS + SPECIAL;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        char[] chars = new char[DEFAULT_LENGTH];
        chars[0] = pick(UPPER);
        chars[1] = pick(LOWER);
        chars[2] = pick(DIGITS);
        chars[3] = pick(SPECIAL);
        for (int i = 4; i < DEFAULT_LENGTH; i++) {
            chars[i] = pick(ALL);
        }
        // Unbiased Fisher-Yates shuffle
        for (int i = chars.length - 1; i > 0; i--) {
            int j = secureRandom.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        String generated = new String(chars);
        if (!PasswordPolicyValidator.isValid(generated)) {
            throw new IllegalStateException("Generated temporary password failed BR-AUTH-01 validation.");
        }
        return generated;
    }

    private char pick(String alphabet) {
        return alphabet.charAt(secureRandom.nextInt(alphabet.length()));
    }
}
