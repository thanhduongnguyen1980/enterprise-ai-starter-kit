package com.enterprise.tfx.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JpaSessionStatusCheckerTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-15T04:00:00Z");

    @Test
    void verifiesBothActiveSessionAndActiveUserInSingleRepositoryCheck() {
        UserSessionRepository repository = mock(UserSessionRepository.class);
        JpaSessionStatusChecker checker = new JpaSessionStatusChecker(
                repository,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );

        assertThat(checker.isSessionActive(null)).isFalse();
        verifyNoInteractions(repository);

        UUID activeSessionId = UUID.randomUUID();
        UUID lockedUserSessionId = UUID.randomUUID();
        when(repository.existsActiveSessionForActiveUser(activeSessionId, FIXED_NOW)).thenReturn(true);
        when(repository.existsActiveSessionForActiveUser(lockedUserSessionId, FIXED_NOW)).thenReturn(false);

        assertThat(checker.isSessionActive(activeSessionId)).isTrue();
        assertThat(checker.isSessionActive(lockedUserSessionId)).isFalse();
        verify(repository).existsActiveSessionForActiveUser(activeSessionId, FIXED_NOW);
        verify(repository).existsActiveSessionForActiveUser(lockedUserSessionId, FIXED_NOW);
    }
}
