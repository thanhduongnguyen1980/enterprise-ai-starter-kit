package com.enterprise.tfx.common.security;

import java.util.Set;
import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        String username,
        Set<String> roles,
        Set<String> authorities,
        Set<UUID> deskIds,
        UUID sessionId,
        boolean mustChangePassword
) {
    public AuthenticatedUser(
            UUID userId,
            String username,
            Set<String> roles,
            Set<String> authorities,
            Set<UUID> deskIds
    ) {
        this(userId, username, roles, authorities, deskIds, null, false);
    }

    public AuthenticatedUser(
            UUID userId,
            String username,
            Set<String> roles,
            Set<String> authorities,
            Set<UUID> deskIds,
            UUID sessionId
    ) {
        this(userId, username, roles, authorities, deskIds, sessionId, false);
    }

    public AuthenticatedUser {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        authorities = authorities == null ? Set.of() : Set.copyOf(authorities);
        deskIds = deskIds == null ? Set.of() : Set.copyOf(deskIds);
    }

    public boolean hasAuthority(String authority) {
        return authorities.contains(authority);
    }

    public boolean hasDesk(UUID deskId) {
        return deskId != null && deskIds.contains(deskId);
    }
}
