package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.AdminProtectionException;
import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.RoleManagementErrorCode;
import com.enterprise.tfx.auth.domain.RoleManagementException;
import com.enterprise.tfx.auth.domain.RoleSodViolationException;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserManagementErrorCode;
import com.enterprise.tfx.auth.domain.UserNotFoundException;
import com.enterprise.tfx.auth.infrastructure.DeskRepository;
import com.enterprise.tfx.auth.infrastructure.RoleRepository;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * Shared guard, lookup, and invariant enforcement helper for User Management query and command services.
 */
@Component
public class UserAccessGuard {

    static final String AUDIT_RESOURCE_USER = "USER";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DeskRepository deskRepository;
    private final AuthAuditLogger auditLogger;

    public UserAccessGuard(
            UserRepository userRepository,
            RoleRepository roleRepository,
            DeskRepository deskRepository,
            AuthAuditLogger auditLogger
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.deskRepository = deskRepository;
        this.auditLogger = auditLogger;
    }

    public void requireAuthority(AuthenticatedUser currentUser, String authority) {
        if (currentUser == null || !currentUser.hasAuthority(authority)) {
            throw new AccessDeniedException("Missing required authority: " + authority);
        }
    }

    public UserEntity loadUserOrThrow(UUID userId) {
        return userRepository.findWithRolesAndDesksByUserId(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + userId));
    }

    public void verifyExpectedVersion(UserEntity user, long expectedVersion) {
        long actualVersion = user.getVersion() == null ? 0L : user.getVersion();
        if (!Objects.equals(actualVersion, expectedVersion)) {
            throw new ObjectOptimisticLockingFailureException(UserEntity.class, user.getUserId());
        }
    }

    public Set<String> normalizeRoleCodes(Collection<String> rawRoleCodes) {
        if (rawRoleCodes == null) {
            return Set.of();
        }
        return rawRoleCodes.stream()
                .filter(Objects::nonNull)
                .map(code -> code.trim().toUpperCase(Locale.ROOT))
                .filter(code -> !code.isEmpty())
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public Set<RoleEntity> resolveRolesOrThrow(Set<String> roleCodes) {
        List<RoleEntity> found = roleRepository.findForUpdateByCodeIn(roleCodes);
        if (found.size() != roleCodes.size()) {
            Set<String> foundCodes = found.stream().map(RoleEntity::getCode).collect(Collectors.toSet());
            List<String> missing = roleCodes.stream().filter(c -> !foundCodes.contains(c)).toList();
            throw new RoleSodViolationException(
                    UserManagementErrorCode.INVALID_ROLE_OR_DESK,
                    "Unknown role code(s): " + String.join(", ", missing)
            );
        }
        List<String> inactive = found.stream()
                .filter(role -> !role.isActive())
                .map(RoleEntity::getCode)
                .sorted()
                .toList();
        if (!inactive.isEmpty()) {
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.ROLE_INACTIVE,
                    "Inactive role(s) cannot be assigned: " + String.join(", ", inactive)
            );
        }
        return new LinkedHashSet<>(found);
    }

    public Set<DeskEntity> resolveDesksOrThrow(Collection<UUID> rawDeskIds) {
        if (rawDeskIds == null || rawDeskIds.isEmpty()) {
            return Set.of();
        }
        Set<UUID> uniqueIds = rawDeskIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<DeskEntity> found = deskRepository.findAllById(uniqueIds);
        if (found.size() != uniqueIds.size()) {
            throw new RoleSodViolationException(
                    UserManagementErrorCode.INVALID_ROLE_OR_DESK,
                    "One or more specified deskIds do not exist."
            );
        }
        return new LinkedHashSet<>(found);
    }

    public List<String> extractDeskCodes(Collection<DeskEntity> desks) {
        if (desks == null || desks.isEmpty()) {
            return List.of();
        }
        return desks.stream().map(DeskEntity::getCode).sorted().toList();
    }

    public void enforceLastActiveAdminProtection(
            AuthenticatedUser currentUser,
            UUID targetUserId,
            String auditAction,
            Set<String> attemptedRoles,
            Instant now,
            ClientContext clientContext
    ) {
        // Serialize concurrent lock/demotion operations on SYSTEM_ADMIN accounts via row-level FOR UPDATE lock.
        roleRepository.findForUpdateByCode(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN);
        long activeAdminCount = userRepository.countActiveUsersByRoleCode(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN);
        if (activeAdminCount <= 1) {
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("reason", "LAST_ADMIN_PROTECTION");
            metadata.put("activeAdminCount", activeAdminCount);
            if (attemptedRoles != null) {
                metadata.put("attemptedRoles", List.copyOf(attemptedRoles));
            }
            auditLogger.publishIndependent(
                    now,
                    currentUser,
                    auditAction,
                    AUDIT_RESOURCE_USER,
                    targetUserId.toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    metadata
            );
            throw new AdminProtectionException(
                    DomainErrorCategory.CONFLICT,
                    UserManagementErrorCode.LAST_ADMIN_PROTECTION,
                    "Operation blocked: at least one ACTIVE SYSTEM_ADMIN account must remain in the system."
            );
        }
    }
}
