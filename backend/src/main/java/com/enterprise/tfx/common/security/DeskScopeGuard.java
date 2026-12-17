package com.enterprise.tfx.common.security;

import com.enterprise.tfx.common.api.ForbiddenScopeException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Centralized Desk-level Anti-IDOR policy guard (BR-IDOR-01, ADR-0003, ADR-0008).
 * Enforces strict same-desk isolation for Front Office writers and desk-scoped readers
 * while allowing explicit global-read/admin authorities to access cross-desk views.
 */
@Component
public class DeskScopeGuard {

    public boolean hasGlobalScope(AuthenticatedUser user, String... globalAuthorities) {
        if (user == null || globalAuthorities == null) {
            return false;
        }
        for (String authority : globalAuthorities) {
            if (authority != null && user.hasAuthority(authority)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Enforces strict same-desk ownership (never bypassed by global read authorities).
     * Used for all Desk-scoped mutations (create, update, submit, approve, reject, cancel).
     */
    public void requireDeskAccess(AuthenticatedUser user, UUID deskId) {
        if (user == null || deskId == null || !user.hasDesk(deskId)) {
            throw new ForbiddenScopeException(
                    "Access denied: requested resource is outside your assigned Desk scope."
            );
        }
    }

    /**
     * Enforces Desk isolation on single-resource reads unless caller holds one of the
     * explicitly permitted global oversight/admin authorities.
     */
    public void requireDeskReadAccess(
            AuthenticatedUser user,
            UUID deskId,
            String... globalReadAuthorities
    ) {
        if (hasGlobalScope(user, globalReadAuthorities)) {
            return;
        }
        requireDeskAccess(user, deskId);
    }

    /**
     * Resolves desk filter set for collection queries.
     *
     * @return {@code Optional.empty()} when caller has unrestricted global read access,
     *         or {@code Optional.of(deskIds)} restricting queries strictly to caller's desks.
     */
    public Optional<Set<UUID>> resolveReadDeskFilter(
            AuthenticatedUser user,
            String... globalReadAuthorities
    ) {
        if (hasGlobalScope(user, globalReadAuthorities)) {
            return Optional.empty();
        }
        if (user == null) {
            return Optional.of(Set.of());
        }
        return Optional.of(user.deskIds());
    }
}
