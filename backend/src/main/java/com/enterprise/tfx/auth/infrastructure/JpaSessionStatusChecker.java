package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.common.security.SessionStatusChecker;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class JpaSessionStatusChecker implements SessionStatusChecker {

    private final UserSessionRepository userSessionRepository;
    private final Clock clock;

    public JpaSessionStatusChecker(UserSessionRepository userSessionRepository, Clock clock) {
        this.userSessionRepository = userSessionRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSessionActive(UUID sessionId) {
        if (sessionId == null) {
            return false;
        }
        Instant now = Instant.now(clock);
        return userSessionRepository.findById(sessionId)
                .map(session -> session.isActiveAt(now))
                .orElse(false);
    }
}
