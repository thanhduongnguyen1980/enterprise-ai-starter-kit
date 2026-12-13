package com.enterprise.tfx.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordPolicyValidatorTest {

    @Test
    void acceptsStrongPasswordMeetingBrAuth01() {
        assertThat(PasswordPolicyValidator.isValid("Synthetic#2026Fx")).isTrue();
    }

    @Test
    void rejectsShortOrWeakPasswords() {
        assertThat(PasswordPolicyValidator.isValid("Short#1a")).isFalse();
        assertThat(PasswordPolicyValidator.isValid("alllowercase123!")).isFalse();
        assertThat(PasswordPolicyValidator.isValid("ALLUPPERCASE123!")).isFalse();
        assertThat(PasswordPolicyValidator.isValid("NoDigitsHere!!Aa")).isFalse();
        assertThat(PasswordPolicyValidator.isValid("NoSpecialChar123")).isFalse();
    }
}
