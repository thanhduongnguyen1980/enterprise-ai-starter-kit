package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.AdminProtectionException;
import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.auth.domain.InvalidUserStatusTransitionException;
import com.enterprise.tfx.auth.domain.PermissionCatalog;
import com.enterprise.tfx.auth.domain.PermissionSodPolicy;
import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.RoleManagementException;
import com.enterprise.tfx.auth.domain.RoleSodViolationException;
import com.enterprise.tfx.auth.domain.TemporaryPasswordGenerator;
import com.enterprise.tfx.auth.domain.UserAlreadyExistsException;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserManagementErrorCode;
import com.enterprise.tfx.auth.domain.UserStatus;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administrative User Management command use cases (UC01-UC05):
 * enforces RBAC defense-in-depth, Role SoD, self-protection, pessimistic-locked last-admin protection,
 * immediate session revocation via {@link UserSessionService}, and immutable audit logging.
 */
@Service
public class UserManagementService {

    public static final Duration TEMP_PASSWORD_TTL = Duration.ofHours(24);

    private static final Logger log = LoggerFactory.getLogger(UserManagementService.class);
    private static final String AUDIT_RESOURCE_USER = UserAccessGuard.AUDIT_RESOURCE_USER;

    private final UserRepository userRepository;
    private final UserAccessGuard accessGuard;
    private final UserSessionService userSessionService;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator temporaryPasswordGenerator;
    private final AuthAuditLogger auditLogger;
    private final Clock clock;

    public UserManagementService(
            UserRepository userRepository,
            UserAccessGuard accessGuard,
            UserSessionService userSessionService,
            PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator temporaryPasswordGenerator,
            AuthAuditLogger auditLogger,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.accessGuard = accessGuard;
        this.userSessionService = userSessionService;
        this.passwordEncoder = passwordEncoder;
        this.temporaryPasswordGenerator = temporaryPasswordGenerator;
        this.auditLogger = auditLogger;
        this.clock = clock;
    }

    @Transactional
    public CreateUserResponse createUser(
            AuthenticatedUser currentUser,
            String rawUsername,
            String rawFullName,
            String rawEmail,
            Collection<String> rawRoleCodes,
            Collection<UUID> rawDeskIds,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.USER_CREATE);
        Instant now = Instant.now(clock);

        String username = rawUsername.trim().toLowerCase(Locale.ROOT);
        String fullName = rawFullName.trim();
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        Set<String> normalizedRoleCodes = accessGuard.normalizeRoleCodes(rawRoleCodes);

        if (normalizedRoleCodes.isEmpty()) {
            auditCreateDenied(currentUser, username, normalizedRoleCodes, "INVALID_ROLE_OR_DESK", now, clientContext);
            throw new RoleSodViolationException(
                    UserManagementErrorCode.INVALID_ROLE_OR_DESK,
                    "At least one valid role must be assigned."
            );
        }

        Set<RoleEntity> resolvedRoles = accessGuard.resolveRolesOrThrow(normalizedRoleCodes);
        Set<DeskEntity> resolvedDesks = accessGuard.resolveDesksOrThrow(rawDeskIds);
        validateUserEffectivePermissionsForCreate(
                currentUser, username, normalizedRoleCodes, resolvedRoles, resolvedDesks, now, clientContext
        );

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            auditCreateConflict(currentUser, username, "DUPLICATE_USERNAME", now, clientContext);
            throw new UserAlreadyExistsException("A user with username '" + username + "' already exists.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            auditCreateConflict(currentUser, username, "DUPLICATE_EMAIL", now, clientContext);
            throw new UserAlreadyExistsException("A user with the specified email already exists.");
        }

        String temporaryPassword = temporaryPasswordGenerator.generate();
        String encodedHash = passwordEncoder.encode(temporaryPassword);
        Instant tempPasswordExpiresAt = now.plus(TEMP_PASSWORD_TTL);

        UserEntity user = new UserEntity(
                UUID.randomUUID(),
                username,
                fullName,
                email,
                encodedHash,
                UserStatus.ACTIVE,
                now
        );
        user.initializeCreatedBy(currentUser.userId());
        user.applyTemporaryPassword(encodedHash, tempPasswordExpiresAt, currentUser.userId(), now);
        user.assignRoles(resolvedRoles);
        user.assignDesks(resolvedDesks);

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            auditCreateConflict(currentUser, username, "CONCURRENT_DUPLICATE_USER", now, clientContext);
            throw new UserAlreadyExistsException("A user with the same username or email already exists.");
        }

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("username", user.getUsername());
        auditMetadata.put("email", user.getEmail());
        auditMetadata.put("roles", List.copyOf(user.resolveRoleCodes()));
        auditMetadata.put("deskCodes", accessGuard.extractDeskCodes(resolvedDesks));
        auditMetadata.put("status", user.getStatus().name());
        auditMetadata.put("mustChangePassword", true);

        auditLogger.publish(
                now, currentUser, "USER_CREATED", AUDIT_RESOURCE_USER,
                user.getUserId().toString(), AuditOutcome.SUCCESS, clientContext, auditMetadata
        );
        log.info("userCreated actorId={} targetUserId={} traceId={}",
                currentUser.userId(), user.getUserId(), clientContext.traceId());

        return new CreateUserResponse(
                AdminUserDetailResponse.from(user, 0L, now),
                temporaryPassword,
                tempPasswordExpiresAt
        );
    }

    @Transactional
    public AdminUserDetailResponse updateUser(
            AuthenticatedUser currentUser,
            UUID targetUserId,
            String rawFullName,
            String rawEmail,
            Collection<UUID> rawDeskIds,
            long expectedVersion,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.USER_UPDATE);
        Instant now = Instant.now(clock);

        UserEntity user = accessGuard.loadUserOrThrow(targetUserId);
        accessGuard.verifyExpectedVersion(user, expectedVersion);
        if (user.isDisabled()) {
            throw new InvalidUserStatusTransitionException(
                    UserManagementErrorCode.INVALID_USER_STATUS_TRANSITION,
                    "Cannot update a disabled user account."
            );
        }

        String newFullName = rawFullName.trim();
        String newEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (!newEmail.equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmailIgnoreCaseAndUserIdNot(newEmail, targetUserId)) {
            throw new UserAlreadyExistsException("A user with the specified email already exists.");
        }

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("fullName", user.getFullName());
        before.put("email", user.getEmail());
        before.put("deskCodes", accessGuard.extractDeskCodes(user.getDesks()));

        boolean desksChanged = false;
        Set<DeskEntity> updatedDesks = user.getDesks();
        if (rawDeskIds != null) {
            Set<DeskEntity> resolvedDesks = accessGuard.resolveDesksOrThrow(rawDeskIds);
            PermissionSodPolicy.validateDeskScope(user.resolveAuthorities(), resolvedDesks);
            Set<UUID> existingDeskIds = user.getDesks().stream()
                    .map(DeskEntity::getDeskId)
                    .collect(Collectors.toSet());
            Set<UUID> requestedDeskIds = resolvedDesks.stream()
                    .map(DeskEntity::getDeskId)
                    .collect(Collectors.toSet());
            desksChanged = !existingDeskIds.equals(requestedDeskIds);
            user.assignDesks(resolvedDesks);
            updatedDesks = resolvedDesks;
        }

        user.updateProfile(newFullName, newEmail, currentUser.userId(), now);

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new UserAlreadyExistsException("A user with the specified email already exists.");
        }

        int revokedSessionsCount = 0;
        if (desksChanged) {
            revokedSessionsCount = userSessionService.revokeAllActiveSessions(
                    targetUserId, "ADMIN_DESK_SCOPE_CHANGED", now
            );
        }

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("fullName", user.getFullName());
        after.put("email", user.getEmail());
        after.put("deskCodes", accessGuard.extractDeskCodes(updatedDesks));

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("before", before);
        auditMetadata.put("after", after);
        auditMetadata.put("revokedSessionsCount", revokedSessionsCount);

        auditLogger.publish(
                now, currentUser, "USER_UPDATED", AUDIT_RESOURCE_USER,
                targetUserId.toString(), AuditOutcome.SUCCESS, clientContext, auditMetadata
        );

        long activeSessions = desksChanged ? 0L : userSessionService.countActiveSessions(targetUserId, now);
        return AdminUserDetailResponse.from(user, activeSessions, now);
    }

    @Transactional
    public AdminUserDetailResponse updateUserRoles(
            AuthenticatedUser currentUser,
            UUID targetUserId,
            Collection<String> rawRoleCodes,
            Collection<UUID> rawDeskIds,
            String reason,
            long expectedVersion,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.USER_ROLE_ASSIGN);
        Instant now = Instant.now(clock);

        UserEntity user = accessGuard.loadUserOrThrow(targetUserId);
        accessGuard.verifyExpectedVersion(user, expectedVersion);
        if (user.isDisabled()) {
            throw new InvalidUserStatusTransitionException(
                    UserManagementErrorCode.INVALID_USER_STATUS_TRANSITION,
                    "Cannot change roles for a disabled user account."
            );
        }

        Set<String> previousRoles = user.resolveRoleCodes();
        List<String> previousDeskCodes = accessGuard.extractDeskCodes(user.getDesks());
        Set<String> newRoleCodes = accessGuard.normalizeRoleCodes(rawRoleCodes);

        if (targetUserId.equals(currentUser.userId())
                && !newRoleCodes.contains(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN)) {
            auditRoleChangeDenied(
                    currentUser, targetUserId, newRoleCodes, "SELF_ROLE_DOWNGRADE_NOT_ALLOWED", now, clientContext
            );
            throw new AdminProtectionException(
                    DomainErrorCategory.FORBIDDEN,
                    UserManagementErrorCode.SELF_ROLE_DOWNGRADE_NOT_ALLOWED,
                    "Administrators cannot remove SYSTEM_ADMIN role from their own account."
            );
        }

        if (newRoleCodes.isEmpty()) {
            auditRoleChangeDenied(currentUser, targetUserId, newRoleCodes, "INVALID_ROLE_OR_DESK", now, clientContext);
            throw new RoleSodViolationException(
                    UserManagementErrorCode.INVALID_ROLE_OR_DESK,
                    "At least one valid role must be assigned."
            );
        }

        Set<RoleEntity> resolvedRoles = accessGuard.resolveRolesOrThrow(newRoleCodes);
        Set<DeskEntity> effectiveDesks = rawDeskIds != null ? accessGuard.resolveDesksOrThrow(rawDeskIds) : user.getDesks();
        Set<String> effectivePermissions = resolveUnionPermissions(resolvedRoles);
        try {
            PermissionSodPolicy.validateUserEffectivePermissions(newRoleCodes, effectivePermissions, effectiveDesks);
        } catch (RoleManagementException | RoleSodViolationException ex) {
            auditRoleChangeDenied(currentUser, targetUserId, newRoleCodes, ex.getErrorCode().code(), now, clientContext);
            throw ex;
        }

        boolean removingSystemAdmin = previousRoles.contains(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN)
                && !newRoleCodes.contains(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN);
        if (removingSystemAdmin && user.getStatus() == UserStatus.ACTIVE) {
            accessGuard.enforceLastActiveAdminProtection(
                    currentUser, targetUserId, "USER_ROLE_CHANGE_DENIED", newRoleCodes, now, clientContext
            );
        }

        user.assignRoles(resolvedRoles);
        if (rawDeskIds != null) {
            user.assignDesks(effectiveDesks);
        }
        user.touchUpdatedBy(currentUser.userId(), now);
        userRepository.saveAndFlush(user);

        int revokedSessionsCount = userSessionService.revokeAllActiveSessions(
                targetUserId, "ADMIN_ROLE_CHANGED", now
        );

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("beforeRoles", List.copyOf(previousRoles));
        auditMetadata.put("afterRoles", List.copyOf(user.resolveRoleCodes()));
        auditMetadata.put("beforeDeskCodes", previousDeskCodes);
        auditMetadata.put("afterDeskCodes", accessGuard.extractDeskCodes(effectiveDesks));
        auditMetadata.put("reason", reason.trim());
        auditMetadata.put("revokedSessionsCount", revokedSessionsCount);

        auditLogger.publish(
                now, currentUser, "USER_ROLE_CHANGED", AUDIT_RESOURCE_USER,
                targetUserId.toString(), AuditOutcome.SUCCESS, clientContext, auditMetadata
        );
        log.info("userRolesChanged actorId={} targetUserId={} revokedSessionsCount={} traceId={}",
                currentUser.userId(), targetUserId, revokedSessionsCount, clientContext.traceId());

        return AdminUserDetailResponse.from(user, 0L, now);
    }

    @Transactional
    public AdminUserDetailResponse lockUser(
            AuthenticatedUser currentUser,
            UUID targetUserId,
            String reason,
            long expectedVersion,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.USER_LOCK);
        Instant now = Instant.now(clock);

        if (targetUserId.equals(currentUser.userId())) {
            auditLogger.publishIndependent(
                    now, currentUser, "USER_LOCK_DENIED", AUDIT_RESOURCE_USER,
                    targetUserId.toString(), AuditOutcome.DENIED, clientContext,
                    Map.of("reason", "SELF_ACCOUNT_LOCK_NOT_ALLOWED")
            );
            throw new AdminProtectionException(
                    DomainErrorCategory.FORBIDDEN,
                    UserManagementErrorCode.SELF_ACCOUNT_LOCK_NOT_ALLOWED,
                    "Administrators cannot lock their own account."
            );
        }

        UserEntity user = accessGuard.loadUserOrThrow(targetUserId);
        accessGuard.verifyExpectedVersion(user, expectedVersion);

        if (user.isDisabled()) {
            throw new InvalidUserStatusTransitionException(
                    UserManagementErrorCode.INVALID_USER_STATUS_TRANSITION,
                    "Cannot lock a disabled user account."
            );
        }
        if (user.isPermanentlyLocked()) {
            throw new InvalidUserStatusTransitionException(
                    UserManagementErrorCode.USER_ALREADY_LOCKED,
                    "User account is already administratively locked."
            );
        }

        if (user.resolveRoleCodes().contains(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN)
                && user.getStatus() == UserStatus.ACTIVE) {
            accessGuard.enforceLastActiveAdminProtection(
                    currentUser, targetUserId, "USER_LOCK_DENIED", null, now, clientContext
            );
        }

        String previousStatus = user.getStatus().name();
        user.adminLock(currentUser.userId(), reason, now);
        userRepository.saveAndFlush(user);

        int revokedSessionsCount = userSessionService.revokeAllActiveSessions(
                targetUserId, "ADMIN_USER_LOCKED", now
        );

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("previousStatus", previousStatus);
        auditMetadata.put("newStatus", UserStatus.LOCKED.name());
        auditMetadata.put("reason", reason.trim());
        auditMetadata.put("revokedSessionsCount", revokedSessionsCount);

        auditLogger.publish(
                now, currentUser, "USER_LOCKED", AUDIT_RESOURCE_USER,
                targetUserId.toString(), AuditOutcome.SUCCESS, clientContext, auditMetadata
        );
        log.info("userLocked actorId={} targetUserId={} revokedSessionsCount={} traceId={}",
                currentUser.userId(), targetUserId, revokedSessionsCount, clientContext.traceId());

        return AdminUserDetailResponse.from(user, 0L, now);
    }

    @Transactional
    public AdminUserDetailResponse unlockUser(
            AuthenticatedUser currentUser,
            UUID targetUserId,
            String reason,
            long expectedVersion,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.USER_LOCK);
        Instant now = Instant.now(clock);

        UserEntity user = accessGuard.loadUserOrThrow(targetUserId);
        accessGuard.verifyExpectedVersion(user, expectedVersion);

        if (user.isDisabled()) {
            throw new InvalidUserStatusTransitionException(
                    UserManagementErrorCode.INVALID_USER_STATUS_TRANSITION,
                    "Cannot unlock a disabled user account."
            );
        }
        if (user.getStatus() == UserStatus.ACTIVE && user.getLockedUntilUtc() == null) {
            throw new InvalidUserStatusTransitionException(
                    UserManagementErrorCode.USER_NOT_LOCKED,
                    "User account is not locked."
            );
        }

        String previousStatus = user.getStatus().name();
        String previousLockType = user.resolveLockTypeAt(now).name();
        user.adminUnlock(currentUser.userId(), now);
        userRepository.saveAndFlush(user);

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("previousStatus", previousStatus);
        auditMetadata.put("previousLockType", previousLockType);
        auditMetadata.put("newStatus", UserStatus.ACTIVE.name());
        auditMetadata.put("reason", reason.trim());

        auditLogger.publish(
                now, currentUser, "USER_UNLOCKED", AUDIT_RESOURCE_USER,
                targetUserId.toString(), AuditOutcome.SUCCESS, clientContext, auditMetadata
        );
        log.info("userUnlocked actorId={} targetUserId={} traceId={}",
                currentUser.userId(), targetUserId, clientContext.traceId());

        long activeSessions = userSessionService.countActiveSessions(targetUserId, now);
        return AdminUserDetailResponse.from(user, activeSessions, now);
    }

    @Transactional
    public ResetUserPasswordResponse resetUserPassword(
            AuthenticatedUser currentUser,
            UUID targetUserId,
            String reason,
            long expectedVersion,
            ClientContext clientContext
    ) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.USER_PASSWORD_RESET);
        Instant now = Instant.now(clock);

        if (targetUserId.equals(currentUser.userId())) {
            auditLogger.publishIndependent(
                    now, currentUser, "USER_PASSWORD_RESET_DENIED", AUDIT_RESOURCE_USER,
                    targetUserId.toString(), AuditOutcome.DENIED, clientContext,
                    Map.of("reason", "SELF_PASSWORD_RESET_NOT_ALLOWED")
            );
            throw new AdminProtectionException(
                    DomainErrorCategory.FORBIDDEN,
                    UserManagementErrorCode.SELF_PASSWORD_RESET_NOT_ALLOWED,
                    "Administrators must use /api/v1/auth/change-password to change their own password."
            );
        }

        UserEntity user = accessGuard.loadUserOrThrow(targetUserId);
        accessGuard.verifyExpectedVersion(user, expectedVersion);

        if (user.isDisabled() || user.isPermanentlyLocked()) {
            auditLogger.publishIndependent(
                    now, currentUser, "USER_PASSWORD_RESET_DENIED", AUDIT_RESOURCE_USER,
                    targetUserId.toString(), AuditOutcome.DENIED, clientContext,
                    Map.of("reason", "INVALID_USER_STATUS", "currentStatus", user.getStatus().name())
            );
            throw new InvalidUserStatusTransitionException(
                    UserManagementErrorCode.INVALID_USER_STATUS_TRANSITION,
                    "Cannot reset password for a disabled or administratively locked user. Unlock the account first."
            );
        }

        String temporaryPassword = temporaryPasswordGenerator.generate();
        String encodedHash = passwordEncoder.encode(temporaryPassword);
        Instant expiresAt = now.plus(TEMP_PASSWORD_TTL);

        user.applyTemporaryPassword(encodedHash, expiresAt, currentUser.userId(), now);
        userRepository.saveAndFlush(user);

        int revokedSessionsCount = userSessionService.revokeAllActiveSessions(
                targetUserId, "ADMIN_PASSWORD_RESET", now
        );

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("mustChangePassword", true);
        auditMetadata.put("tempPasswordExpiresAtUtc", expiresAt.toString());
        auditMetadata.put("reason", reason.trim());
        auditMetadata.put("revokedSessionsCount", revokedSessionsCount);

        auditLogger.publish(
                now, currentUser, "USER_PASSWORD_RESET", AUDIT_RESOURCE_USER,
                targetUserId.toString(), AuditOutcome.SUCCESS, clientContext, auditMetadata
        );
        log.info("userPasswordReset actorId={} targetUserId={} revokedSessionsCount={} traceId={}",
                currentUser.userId(), targetUserId, revokedSessionsCount, clientContext.traceId());

        return new ResetUserPasswordResponse(
                targetUserId,
                temporaryPassword,
                expiresAt,
                true,
                revokedSessionsCount
        );
    }

    private void validateUserEffectivePermissionsForCreate(
            AuthenticatedUser currentUser,
            String username,
            Set<String> normalizedRoleCodes,
            Set<RoleEntity> resolvedRoles,
            Set<DeskEntity> resolvedDesks,
            Instant now,
            ClientContext clientContext
    ) {
        Set<String> effectivePermissions = resolveUnionPermissions(resolvedRoles);
        try {
            PermissionSodPolicy.validateUserEffectivePermissions(normalizedRoleCodes, effectivePermissions, resolvedDesks);
        } catch (RoleManagementException | RoleSodViolationException ex) {
            auditCreateDenied(currentUser, username, normalizedRoleCodes, ex.getErrorCode().code(), now, clientContext);
            throw ex;
        }
    }

    private void auditCreateDenied(
            AuthenticatedUser currentUser,
            String username,
            Set<String> attemptedRoles,
            String reason,
            Instant now,
            ClientContext clientContext
    ) {
        auditLogger.publishIndependent(
                now, currentUser, "USER_CREATE_DENIED", AUDIT_RESOURCE_USER,
                username, AuditOutcome.DENIED, clientContext,
                Map.of("reason", reason, "attemptedRoles", List.copyOf(attemptedRoles))
        );
    }

    private Set<String> resolveUnionPermissions(Collection<RoleEntity> roles) {
        Set<String> union = new LinkedHashSet<>();
        for (RoleEntity role : roles) {
            if (role.isActive()) {
                union.addAll(role.resolveActivePermissionCodes());
            }
        }
        return union;
    }

    private void auditCreateConflict(
            AuthenticatedUser currentUser,
            String username,
            String reason,
            Instant now,
            ClientContext clientContext
    ) {
        auditLogger.publishIndependent(
                now, currentUser, "USER_CREATE_FAILED", AUDIT_RESOURCE_USER,
                username, AuditOutcome.FAILED, clientContext,
                Map.of("reason", reason)
        );
    }

    private void auditRoleChangeDenied(
            AuthenticatedUser currentUser,
            UUID targetUserId,
            Set<String> attemptedRoles,
            String reason,
            Instant now,
            ClientContext clientContext
    ) {
        auditLogger.publishIndependent(
                now, currentUser, "USER_ROLE_CHANGE_DENIED", AUDIT_RESOURCE_USER,
                targetUserId.toString(), AuditOutcome.DENIED, clientContext,
                Map.of("reason", reason, "attemptedRoles", List.copyOf(attemptedRoles))
        );
    }
}
