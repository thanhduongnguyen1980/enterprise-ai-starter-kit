package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.PermissionCatalog;
import com.enterprise.tfx.auth.domain.PermissionEntity;
import com.enterprise.tfx.auth.domain.PermissionSodPolicy;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.RoleManagementErrorCode;
import com.enterprise.tfx.auth.domain.RoleManagementException;
import com.enterprise.tfx.auth.domain.RoleSodViolationException;
import com.enterprise.tfx.auth.domain.RoleStatus;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.infrastructure.PermissionRepository;
import com.enterprise.tfx.auth.infrastructure.RoleRepository;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Clock;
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
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dynamic RBAC Role Lifecycle & Permission Management commands (ADR-0007 Model 1):
 * enforces protected system-role boundaries, Permission-Level SoD across both single roles
 * and every affected user's multi-role union, optimistic locking, atomic bulk session revocation,
 * and immutable before/after audit diffs.
 */
@Service
public class RoleManagementService {

    private static final Logger log = LoggerFactory.getLogger(RoleManagementService.class);
    private static final String AUDIT_RESOURCE_ROLE = RoleAccessGuard.AUDIT_RESOURCE_ROLE;
    private static final Pattern ROLE_CODE_PATTERN = Pattern.compile("^[A-Z][A-Z0-9_]{2,31}$");

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;
    private final UserSessionService userSessionService;
    private final RoleAccessGuard accessGuard;
    private final AuthAuditLogger auditLogger;
    private final Clock clock;

    public RoleManagementService(
            RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            UserRepository userRepository,
            UserSessionService userSessionService,
            RoleAccessGuard accessGuard,
            AuthAuditLogger auditLogger,
            Clock clock
    ) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userRepository = userRepository;
        this.userSessionService = userSessionService;
        this.accessGuard = accessGuard;
        this.auditLogger = auditLogger;
        this.clock = clock;
    }

    @Transactional
    public RoleDetailResponse createRole(
            AuthenticatedUser currentUser,
            String rawCode,
            String rawName,
            String rawDescription,
            String reason,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.ROLE_CREATE);
        Instant now = Instant.now(clock);

        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        if (!ROLE_CODE_PATTERN.matcher(code).matches() || code.startsWith("SYSTEM_")) {
            accessGuard.auditMutationDenied(
                    now, currentUser, code, code, "ROLE_CREATE", "SYSTEM_ROLE_PROTECTED", null, clientContext
            );
            throw new RoleManagementException(
                    DomainErrorCategory.FORBIDDEN,
                    RoleManagementErrorCode.SYSTEM_ROLE_PROTECTED,
                    "Role code must match ^[A-Z][A-Z0-9_]{2,31}$ and must not use the reserved SYSTEM_ prefix."
            );
        }

        if (roleRepository.existsByCodeIgnoreCase(code)) {
            accessGuard.auditMutationDenied(
                    now, currentUser, code, code, "ROLE_CREATE", "ROLE_ALREADY_EXISTS", null, clientContext
            );
            throw new RoleManagementException(
                    DomainErrorCategory.CONFLICT,
                    RoleManagementErrorCode.ROLE_ALREADY_EXISTS,
                    "A role with code '" + code + "' already exists."
            );
        }

        RoleEntity role = RoleEntity.createCustom(
                UUID.randomUUID(),
                code,
                rawName,
                rawDescription,
                currentUser.userId(),
                now
        );

        try {
            roleRepository.saveAndFlush(role);
        } catch (DataIntegrityViolationException ex) {
            accessGuard.auditMutationDenied(
                    now, currentUser, code, code, "ROLE_CREATE", "ROLE_ALREADY_EXISTS", null, clientContext
            );
            throw new RoleManagementException(
                    DomainErrorCategory.CONFLICT,
                    RoleManagementErrorCode.ROLE_ALREADY_EXISTS,
                    "A role with code '" + code + "' already exists."
            );
        }

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("roleCode", role.getCode());
        metadata.put("name", role.getName());
        metadata.put("isSystem", false);
        metadata.put("reason", reason.trim());

        auditLogger.publish(
                now, currentUser, "ROLE_CREATED", AUDIT_RESOURCE_ROLE,
                role.getRoleId().toString(), AuditOutcome.SUCCESS, clientContext, metadata
        );
        log.info("roleCreated actorId={} roleId={} roleCode={} traceId={}",
                currentUser.userId(), role.getRoleId(), role.getCode(), clientContext.traceId());

        return RoleDetailResponse.from(role, 0L, 0L);
    }

    @Transactional
    public RoleDetailResponse updateRole(
            AuthenticatedUser currentUser,
            UUID roleId,
            String rawName,
            String rawDescription,
            RoleStatus newStatus,
            String reason,
            long expectedVersion,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.ROLE_UPDATE);
        Instant now = Instant.now(clock);

        RoleEntity role = accessGuard.loadRoleForUpdateOrThrow(roleId);
        accessGuard.verifyExpectedVersion(role, expectedVersion);

        if (role.isSystem() && newStatus == RoleStatus.INACTIVE) {
            accessGuard.auditMutationDenied(
                    now, currentUser, roleId.toString(), role.getCode(),
                    "ROLE_UPDATE", "SYSTEM_ROLE_PROTECTED", null, clientContext
            );
            throw new RoleManagementException(
                    DomainErrorCategory.FORBIDDEN,
                    RoleManagementErrorCode.SYSTEM_ROLE_PROTECTED,
                    "System roles cannot be deactivated."
            );
        }

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("name", role.getName());
        before.put("description", role.getDescription());
        before.put("status", role.getStatus().name());

        boolean deactivated = role.getStatus() == RoleStatus.ACTIVE && newStatus == RoleStatus.INACTIVE;
        role.updateMetadata(rawName, rawDescription, newStatus, currentUser.userId(), now);
        roleRepository.saveAndFlush(role);

        int revokedSessionsCount = 0;
        if (deactivated) {
            revokedSessionsCount = userSessionService.revokeAllActiveSessionsByRoleId(
                    roleId, "ROLE_DEACTIVATED", now
            );
        }

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("name", role.getName());
        after.put("description", role.getDescription());
        after.put("status", role.getStatus().name());

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("roleCode", role.getCode());
        metadata.put("before", before);
        metadata.put("after", after);
        metadata.put("reason", reason.trim());
        metadata.put("revokedSessionsCount", revokedSessionsCount);

        auditLogger.publish(
                now, currentUser, "ROLE_UPDATED", AUDIT_RESOURCE_ROLE,
                roleId.toString(), AuditOutcome.SUCCESS, clientContext, metadata
        );
        log.info("roleUpdated actorId={} roleId={} revokedSessionsCount={} traceId={}",
                currentUser.userId(), roleId, revokedSessionsCount, clientContext.traceId());

        long assignedUsers = userRepository.countAllUsersByRoleId(roleId);
        long activeSessions = deactivated ? 0L : userSessionService.countActiveSessionsByRoleId(roleId, now);
        return RoleDetailResponse.from(role, assignedUsers, activeSessions);
    }

    @Transactional
    public UpdateRolePermissionsResponse updateRolePermissions(
            AuthenticatedUser currentUser,
            UUID roleId,
            Collection<String> rawPermissionCodes,
            String reason,
            long expectedVersion,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.ROLE_PERMISSION_UPDATE);
        Instant now = Instant.now(clock);

        RoleEntity role = accessGuard.loadRoleForUpdateOrThrow(roleId);
        accessGuard.verifyExpectedVersion(role, expectedVersion);

        Set<String> normalizedCodes = normalizeCodes(rawPermissionCodes);
        List<PermissionEntity> resolvedPermissions = resolveActivePermissionsOrThrow(
                now, currentUser, role, normalizedCodes, clientContext
        );

        try {
            PermissionSodPolicy.validateRolePermissionChange(role, normalizedCodes);
        } catch (RoleManagementException ex) {
            accessGuard.auditMutationDenied(
                    now, currentUser, roleId.toString(), role.getCode(),
                    "ROLE_PERMISSION_UPDATE", ex.getErrorCode().code(), normalizedCodes, clientContext
            );
            throw ex;
        }

        // Validate multi-role union SoD & Desk scope across every user currently holding this role.
        List<UserEntity> affectedUsers = userRepository.findAllWithRolesAndDesksByRoleId(roleId);
        for (UserEntity affectedUser : affectedUsers) {
            Set<String> unionPermissions = computeProposedUnionPermissions(affectedUser, roleId, normalizedCodes);
            try {
                PermissionSodPolicy.validateUserEffectivePermissions(
                        affectedUser.resolveRoleCodes(),
                        unionPermissions,
                        affectedUser.getDesks()
                );
            } catch (RoleManagementException | RoleSodViolationException ex) {
                accessGuard.auditMutationDenied(
                        now, currentUser, roleId.toString(), role.getCode(),
                        "ROLE_PERMISSION_UPDATE", ex.getErrorCode().code(), normalizedCodes, clientContext
                );
                throw ex;
            }
        }

        Set<String> beforePermissions = role.resolveActivePermissionCodes();
        role.replacePermissions(resolvedPermissions, currentUser.userId(), now);
        roleRepository.saveAndFlush(role);

        int revokedSessionsCount = userSessionService.revokeAllActiveSessionsByRoleId(
                roleId, "ROLE_PERMISSIONS_CHANGED", now
        );

        Set<String> afterPermissions = role.resolveActivePermissionCodes();
        List<String> added = afterPermissions.stream().filter(p -> !beforePermissions.contains(p)).sorted().toList();
        List<String> removed = beforePermissions.stream().filter(p -> !afterPermissions.contains(p)).sorted().toList();

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("roleCode", role.getCode());
        metadata.put("beforePermissions", beforePermissions.stream().sorted().toList());
        metadata.put("afterPermissions", afterPermissions.stream().sorted().toList());
        metadata.put("addedPermissions", added);
        metadata.put("removedPermissions", removed);
        metadata.put("reason", reason.trim());
        metadata.put("affectedUsersCount", affectedUsers.size());
        metadata.put("revokedSessionsCount", revokedSessionsCount);

        auditLogger.publish(
                now, currentUser, "ROLE_PERMISSIONS_UPDATED", AUDIT_RESOURCE_ROLE,
                roleId.toString(), AuditOutcome.SUCCESS, clientContext, metadata
        );
        log.info("rolePermissionsUpdated actorId={} roleId={} affectedUsers={} revokedSessions={} traceId={}",
                currentUser.userId(), roleId, affectedUsers.size(), revokedSessionsCount, clientContext.traceId());

        RoleDetailResponse detail = RoleDetailResponse.from(role, affectedUsers.size(), 0L);
        return new UpdateRolePermissionsResponse(detail, affectedUsers.size(), revokedSessionsCount);
    }

    @Transactional
    public void deleteRole(
            AuthenticatedUser currentUser,
            UUID roleId,
            long expectedVersion,
            String reason,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.ROLE_DELETE);
        Instant now = Instant.now(clock);

        RoleEntity role = accessGuard.loadRoleForUpdateOrThrow(roleId);
        accessGuard.verifyExpectedVersion(role, expectedVersion);

        if (role.isSystem()) {
            accessGuard.auditMutationDenied(
                    now, currentUser, roleId.toString(), role.getCode(),
                    "ROLE_DELETE", "SYSTEM_ROLE_PROTECTED", null, clientContext
            );
            throw new RoleManagementException(
                    DomainErrorCategory.FORBIDDEN,
                    RoleManagementErrorCode.SYSTEM_ROLE_PROTECTED,
                    "System roles cannot be deleted."
            );
        }

        long assignedUserCount = userRepository.countAllUsersByRoleId(roleId);
        if (assignedUserCount > 0) {
            accessGuard.auditMutationDenied(
                    now, currentUser, roleId.toString(), role.getCode(),
                    "ROLE_DELETE", "ROLE_IN_USE", null, clientContext
            );
            throw new RoleManagementException(
                    DomainErrorCategory.CONFLICT,
                    RoleManagementErrorCode.ROLE_IN_USE,
                    "Cannot delete role '" + role.getCode() + "' because it is currently assigned to "
                            + assignedUserCount + " user(s)."
            );
        }

        List<String> deletedPermissions = role.resolveActivePermissionCodes().stream().sorted().toList();
        String roleCode = role.getCode();
        roleRepository.delete(role);
        roleRepository.flush();

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("roleCode", roleCode);
        metadata.put("deletedPermissions", deletedPermissions);
        metadata.put("reason", reason.trim());

        auditLogger.publish(
                now, currentUser, "ROLE_DELETED", AUDIT_RESOURCE_ROLE,
                roleId.toString(), AuditOutcome.SUCCESS, clientContext, metadata
        );
        log.info("roleDeleted actorId={} roleId={} roleCode={} traceId={}",
                currentUser.userId(), roleId, roleCode, clientContext.traceId());
    }

    private Set<String> normalizeCodes(Collection<String> rawCodes) {
        if (rawCodes == null || rawCodes.isEmpty()) {
            return Set.of();
        }
        return rawCodes.stream()
                .filter(Objects::nonNull)
                .map(code -> code.trim().toUpperCase(Locale.ROOT))
                .filter(code -> !code.isEmpty())
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private List<PermissionEntity> resolveActivePermissionsOrThrow(
            Instant now,
            AuthenticatedUser currentUser,
            RoleEntity role,
            Set<String> requestedCodes,
            ClientContext clientContext
    ) {
        if (requestedCodes.isEmpty()) {
            return List.of();
        }
        List<PermissionEntity> found = permissionRepository.findByCodeInAndActiveTrue(new java.util.ArrayList<>(requestedCodes));
        if (found.size() != requestedCodes.size()) {
            Set<String> foundCodes = found.stream().map(PermissionEntity::getCode).collect(Collectors.toSet());
            List<String> missing = requestedCodes.stream().filter(c -> !foundCodes.contains(c)).toList();
            accessGuard.auditMutationDenied(
                    now, currentUser, role.getRoleId().toString(), role.getCode(),
                    "ROLE_PERMISSION_UPDATE", "UNKNOWN_PERMISSION_CODE", requestedCodes, clientContext
            );
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.UNKNOWN_PERMISSION_CODE,
                    "Unknown or inactive permission code(s): " + String.join(", ", missing)
            );
        }
        return found;
    }

    private Set<String> computeProposedUnionPermissions(
            UserEntity user,
            UUID editedRoleId,
            Set<String> proposedRolePermissions
    ) {
        Set<String> union = new LinkedHashSet<>();
        for (RoleEntity assignedRole : user.getRoles()) {
            if (!assignedRole.isActive()) {
                continue;
            }
            if (assignedRole.getRoleId().equals(editedRoleId)) {
                union.addAll(proposedRolePermissions);
            } else {
                union.addAll(assignedRole.resolveActivePermissionCodes());
            }
        }
        return union;
    }
}
