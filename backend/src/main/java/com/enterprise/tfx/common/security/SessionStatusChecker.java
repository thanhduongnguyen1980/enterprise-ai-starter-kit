package com.enterprise.tfx.common.security;

import java.util.UUID;

/**
 * Verifies whether the session bound to an Access JWT {@code sid} claim is still active.
 */
public interface SessionStatusChecker {

    boolean isSessionActive(UUID sessionId);
}
