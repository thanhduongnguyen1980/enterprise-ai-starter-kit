package com.enterprise.tfx.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TemporaryPasswordGeneratorTest {

    @Test
    void generatesSixteenCharacterHighEntropyPasswordsSatisfyingBrAuth01() {
        TemporaryPasswordGenerator generator = new TemporaryPasswordGenerator();
        Set<String> generated = new HashSet<>();

        for (int i = 0; i < 50; i++) {
            String pwd = generator.generate();
            assertThat(pwd).hasSize(TemporaryPasswordGenerator.DEFAULT_LENGTH);
            assertThat(PasswordPolicyValidator.isValid(pwd)).isTrue();
            generated.add(pwd);
        }

        assertThat(generated).hasSize(50);
    }
}
