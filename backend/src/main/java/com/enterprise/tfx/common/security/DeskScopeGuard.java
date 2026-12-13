package com.enterprise.tfx.common.security;

import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.api.MakerCheckerViolationException;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Enforces object-level Desk Anti-IDOR isolation and 4-eyes Maker-Checker segregation of duties.
 */
@Component
public class DeskScopeGuard {

    public static final String AUTHORITY_GLOBAL_READ = "FX_DEAL_GLOBAL_READ";

    public void assertCanReadDesk(AuthenticatedUser user, UUID targetDeskId) {
        if (user.hasAuthority(AUTHORITY_GLOBAL_READ)) {
            return;
        }
        assertDeskMember(user, targetDeskId);
    }

    public void assertCanMutateDesk(AuthenticatedUser user, UUID targetDeskId) {
        assertDeskMember(user, targetDeskId);
    }

    public void assertMakerCheckerDifferent(UUID creatorUserId, AuthenticatedUser approver) {
        if (creatorUserId != null && creatorUserId.equals(approver.userId())) {
            throw new MakerCheckerViolationException(
                    "The deal creator is not permitted to approve or reject their own FX deal."
            );
        }
    }

    private void assertDeskMember(AuthenticatedUser user, UUID targetDeskId) {
        if (targetDeskId == null || !user.hasDesk(targetDeskId)) {
            throw new ForbiddenScopeException("Access denied: resource is outside your assigned desk scope.");
        }
    }
}
