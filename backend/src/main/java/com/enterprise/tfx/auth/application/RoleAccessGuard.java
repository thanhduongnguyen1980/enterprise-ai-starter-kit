package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.RoleManagementErrorCode;
import com.enterprise.tfx.auth.domain.RoleManagementException;
import com.enterprise.tfx.auth.infrastructure.RoleRepository;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * Shared guard, lookup, optimistic-lock, and denied-audit helper for Dynamic RBAC Role Management.
 */
@Component
public class RoleAccessGuard {

    static final String AUDIT_RESOURCE_ROLE = "ROLE";

    private final RoleRepository roleRepository;
    private final AuthAuditLogger auditLogger;

    public RoleAccessGuard(RoleRepository roleRepository, AuthAuditLogger auditLogger) {
        this.roleRepository = roleRepository;
        this.auditLogger = auditLogger;
    }

    public void requireAuthority(AuthenticatedUser currentUser, String authority) {
        if (currentUser == null || !currentUser.hasAuthority(authority)) {
            throw new AccessDeniedException("Missing required authority: " + authority);
        }
    }

    public RoleEntity loadRoleWithPermissionsOrThrow(UUID roleId) {
        return roleRepository.findWithPermissionsByRoleId(roleId)
                .orElseThrow(() -> new RoleManagementException(
                        DomainErrorCategory.NOT_FOUND,
                        RoleManagementErrorCode.ROLE_NOT_FOUND,
                        "Role not found: " + roleId
                ));
    }

    public RoleEntity loadRoleForUpdateOrThrow(UUID roleId) {
        return roleRepository.findForUpdateByRoleId(roleId)
                .orElseThrow(() -> new RoleManagementException(
                        DomainErrorCategory.NOT_FOUND,
                        RoleManagementErrorCode.ROLE_NOT_FOUND,
                        "Role not found: " + roleId
                ));
    }

    public void verifyExpectedVersion(RoleEntity role, long expectedVersion) {
        long actualVersion = role.getVersion() == null ? 0L : role.getVersion();
        if (!Objects.equals(actualVersion, expectedVersion)) {
            throw new ObjectOptimisticLockingFailureException(RoleEntity.class, role.getRoleId());
        }
    }

    public void auditMutationDenied(
            Instant now,
            AuthenticatedUser currentUser,
            String resourceId,
            String roleCode,
            String attemptedAction,
            String denialCode,
            Set<String> attemptedPermissions,
            ClientContext clientContext
    ) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("roleCode", roleCode);
        metadata.put("attemptedAction", attemptedAction);
        metadata.put("denialCode", denialCode);
        if (attemptedPermissions != null) {
            metadata.put("attemptedPermissions", attemptedPermissions.stream().sorted().toList());
        }
        auditLogger.publishIndependent(
                now,
                currentUser,
                "ROLE_MUTATION_DENIED",
                AUDIT_RESOURCE_ROLE,
                resourceId,
                AuditOutcome.DENIED,
                clientContext,
                metadata
        );
    }

    public Map<UUID, Long> loadAssignedUserCountsByRoleId() {
        List<Object[]> rows = roleRepository.countAssignedUsersGroupedByRoleId();
        Map<UUID, Long> counts = new LinkedHashMap<>();
        for (Object[] row : rows) {
            if (row != null && row.length >= 2 && row[0] instanceof UUID roleId && row[1] instanceof Number count) {
                counts.put(roleId, count.longValue());
            }
        }
        return counts;
    }
}
