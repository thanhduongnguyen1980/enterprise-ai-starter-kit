package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.AdminProtectionException;
import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.auth.domain.InvalidUserStatusTransitionException;
import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.RoleSodPolicy;
import com.enterprise.tfx.auth.domain.RoleSodViolationException;
import com.enterprise.tfx.auth.domain.TemporaryPasswordGenerator;
import com.enterprise.tfx.auth.domain.UserAlreadyExistsException;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserManagementErrorCode;
import com.enterprise.tfx.auth.domain.UserNotFoundException;
import com.enterprise.tfx.auth.domain.UserSortField;
import com.enterprise.tfx.auth.domain.UserStatus;
import com.enterprise.tfx.auth.infrastructure.DeskRepository;
import com.enterprise.tfx.auth.infrastructure.RoleRepository;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.auth.infrastructure.UserSearchRepository;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import com.enterprise.tfx.common.api.PageResponse;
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
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administrative User Management use cases (UC01-UC05 + read-only reference lookups):
 * enforces RBAC defense-in-depth, Role SoD, self-protection, pessimistic-locked last-admin protection,
 * immediate session revocation via {@link UserSessionService}, and immutable audit logging.
 */
@Service
public class UserManagementService {

    public static final Duration TEMP_PASSWORD_TTL = Duration.ofHours(24);

    private static final Logger log = LoggerFactory.getLogger(UserManagementService.class);
    private static final int MAX_PAGE_SIZE = 100;
    private static final String AUDIT_RESOURCE_USER = "USER";

    private final UserRepository userRepository;
    private final UserSearchRepository userSearchRepository;
    private final RoleRepository roleRepository;
    private final DeskRepository deskRepository;
    private final UserSessionService userSessionService;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator temporaryPasswordGenerator;
    private final AuditEventPublisher auditEventPublisher;
    private final Clock clock;

    public UserManagementService(
            UserRepository userRepository,
            UserSearchRepository userSearchRepository,
            RoleRepository roleRepository,
            DeskRepository deskRepository,
            UserSessionService userSessionService,
            PasswordEncoder passwordEncoder,
            TemporaryPasswordGenerator temporaryPasswordGenerator,
            AuditEventPublisher auditEventPublisher,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.userSearchRepository = userSearchRepository;
        this.roleRepository = roleRepository;
        this.deskRepository = deskRepository;
        this.userSessionService = userSessionService;
        this.passwordEncoder = passwordEncoder;
        this.temporaryPasswordGenerator = temporaryPasswordGenerator;
        this.auditEventPublisher = auditEventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserSummaryResponse> listUsers(
            AuthenticatedUser currentUser,
            UserSearchCriteria criteria
    ) {
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        if (criteria.page() < 0 || criteria.size() < 1 || criteria.size() > MAX_PAGE_SIZE) {
            throw new DomainException(
                    HttpStatus.BAD_REQUEST,
                    CommonErrorCode.VALIDATION_ERROR,
                    "Invalid pagination parameters.",
                    List.of(new FieldValidationError("size", "size must be between 1 and " + MAX_PAGE_SIZE))
            );
        }

        Instant now = Instant.now(clock);
        UserSortField sortBy = criteria.sortBy() == null ? UserSortField.CREATED_AT_UTC : criteria.sortBy();
        Page<AdminUserSummaryResponse> page = userSearchRepository.search(
                criteria.query(),
                criteria.username(),
                criteria.email(),
                criteria.status(),
                criteria.roleCode(),
                criteria.deskId(),
                sortBy,
                criteria.ascending(),
                PageRequest.of(criteria.page(), criteria.size())
        ).map(user -> AdminUserSummaryResponse.from(user, now));

        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public AdminUserDetailResponse getUser(AuthenticatedUser currentUser, UUID targetUserId) {
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        Instant now = Instant.now(clock);
        UserEntity user = loadUserOrThrow(targetUserId);
        long activeSessionCount = userSessionService.countActiveSessions(targetUserId, now);
        return AdminUserDetailResponse.from(user, activeSessionCount, now);
    }

    @Transactional(readOnly = true)
    public List<RoleSummaryResponse> listRoles(AuthenticatedUser currentUser) {
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        return roleRepository.findAllByOrderByCodeAsc().stream()
                .map(RoleSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DeskDetailResponse> listDesks(AuthenticatedUser currentUser) {
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        return deskRepository.findAllByOrderByCodeAsc().stream()
                .map(DeskDetailResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserSessionResponse> listTargetUserSessions(AuthenticatedUser currentUser, UUID targetUserId) {
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        return userSessionService.listActiveSessionsForUser(currentUser, targetUserId);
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
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_ADMIN);
        Instant now = Instant.now(clock);

        String username = rawUsername.trim().toLowerCase(Locale.ROOT);
        String fullName = rawFullName.trim();
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        Set<String> normalizedRoleCodes = normalizeRoleCodes(rawRoleCodes);

        try {
            RoleSodPolicy.validateRoleCombination(normalizedRoleCodes);
        } catch (RoleSodViolationException ex) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    currentUser.userId().toString(),
                    AuthAuditHelper.primaryRole(currentUser),
                    "USER_CREATE_DENIED",
                    AUDIT_RESOURCE_USER,
                    username,
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", ex.getErrorCode().code(), "attemptedRoles", List.copyOf(normalizedRoleCodes))
            ));
            throw ex;
        }

        Set<RoleEntity> resolvedRoles = resolveRolesOrThrow(normalizedRoleCodes);
        Set<DeskEntity> resolvedDesks = resolveDesksOrThrow(rawDeskIds);
        try {
            RoleSodPolicy.validateDeskAssignment(normalizedRoleCodes, resolvedDesks);
        } catch (RoleSodViolationException ex) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    currentUser.userId().toString(),
                    AuthAuditHelper.primaryRole(currentUser),
                    "USER_CREATE_DENIED",
                    AUDIT_RESOURCE_USER,
                    username,
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", ex.getErrorCode().code(), "attemptedRoles", List.copyOf(normalizedRoleCodes))
            ));
            throw ex;
        }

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

        UUID newUserId = UUID.randomUUID();
        UserEntity user = new UserEntity(
                newUserId,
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
        auditMetadata.put("deskCodes", extractDeskCodes(resolvedDesks));
        auditMetadata.put("status", user.getStatus().name());
        auditMetadata.put("mustChangePassword", true);

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "USER_CREATED",
                AUDIT_RESOURCE_USER,
                user.getUserId().toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                auditMetadata
        ));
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
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_ADMIN);
        Instant now = Instant.now(clock);

        UserEntity user = loadUserOrThrow(targetUserId);
        verifyExpectedVersion(user, expectedVersion);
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
        before.put("deskCodes", extractDeskCodes(user.getDesks()));

        boolean desksChanged = false;
        Set<DeskEntity> updatedDesks = user.getDesks();
        if (rawDeskIds != null) {
            Set<DeskEntity> resolvedDesks = resolveDesksOrThrow(rawDeskIds);
            RoleSodPolicy.validateDeskAssignment(user.resolveRoleCodes(), resolvedDesks);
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
                    targetUserId,
                    "ADMIN_DESK_SCOPE_CHANGED",
                    now
            );
        }

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("fullName", user.getFullName());
        after.put("email", user.getEmail());
        after.put("deskCodes", extractDeskCodes(updatedDesks));

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("before", before);
        auditMetadata.put("after", after);
        auditMetadata.put("revokedSessionsCount", revokedSessionsCount);

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "USER_UPDATED",
                AUDIT_RESOURCE_USER,
                targetUserId.toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                auditMetadata
        ));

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
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_ADMIN);
        Instant now = Instant.now(clock);

        UserEntity user = loadUserOrThrow(targetUserId);
        verifyExpectedVersion(user, expectedVersion);
        if (user.isDisabled()) {
            throw new InvalidUserStatusTransitionException(
                    UserManagementErrorCode.INVALID_USER_STATUS_TRANSITION,
                    "Cannot change roles for a disabled user account."
            );
        }

        Set<String> previousRoles = user.resolveRoleCodes();
        List<String> previousDeskCodes = extractDeskCodes(user.getDesks());
        Set<String> newRoleCodes = normalizeRoleCodes(rawRoleCodes);

        if (targetUserId.equals(currentUser.userId())
                && !newRoleCodes.contains(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN)) {
            auditRoleChangeDenied(
                    currentUser, targetUserId, newRoleCodes, "SELF_ROLE_DOWNGRADE_NOT_ALLOWED", now, clientContext
            );
            throw new AdminProtectionException(
                    HttpStatus.FORBIDDEN,
                    UserManagementErrorCode.SELF_ROLE_DOWNGRADE_NOT_ALLOWED,
                    "Administrators cannot remove SYSTEM_ADMIN role from their own account."
            );
        }

        try {
            RoleSodPolicy.validateRoleCombination(newRoleCodes);
        } catch (RoleSodViolationException ex) {
            auditRoleChangeDenied(currentUser, targetUserId, newRoleCodes, ex.getErrorCode().code(), now, clientContext);
            throw ex;
        }

        Set<RoleEntity> resolvedRoles = resolveRolesOrThrow(newRoleCodes);
        Set<DeskEntity> effectiveDesks = rawDeskIds != null ? resolveDesksOrThrow(rawDeskIds) : user.getDesks();
        try {
            RoleSodPolicy.validateDeskAssignment(newRoleCodes, effectiveDesks);
        } catch (RoleSodViolationException ex) {
            auditRoleChangeDenied(currentUser, targetUserId, newRoleCodes, ex.getErrorCode().code(), now, clientContext);
            throw ex;
        }

        boolean removingSystemAdmin = previousRoles.contains(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN)
                && !newRoleCodes.contains(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN);
        if (removingSystemAdmin && user.getStatus() == UserStatus.ACTIVE) {
            enforceLastActiveAdminProtection(
                    currentUser, targetUserId, "USER_ROLE_CHANGE_DENIED", newRoleCodes, now, clientContext
            );
        }

        user.assignRoles(resolvedRoles);
        if (rawDeskIds != null) {
            user.assignDesks(effectiveDesks);
        }
        user.touchUpdatedBy(currentUser.userId(), now);
        userRepository.save(user);

        int revokedSessionsCount = userSessionService.revokeAllActiveSessions(
                targetUserId,
                "ADMIN_ROLE_CHANGED",
                now
        );

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("beforeRoles", List.copyOf(previousRoles));
        auditMetadata.put("afterRoles", List.copyOf(user.resolveRoleCodes()));
        auditMetadata.put("beforeDeskCodes", previousDeskCodes);
        auditMetadata.put("afterDeskCodes", extractDeskCodes(effectiveDesks));
        auditMetadata.put("reason", reason.trim());
        auditMetadata.put("revokedSessionsCount", revokedSessionsCount);

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "USER_ROLE_CHANGED",
                AUDIT_RESOURCE_USER,
                targetUserId.toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                auditMetadata
        ));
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
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_ADMIN);
        Instant now = Instant.now(clock);

        if (targetUserId.equals(currentUser.userId())) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    currentUser.userId().toString(),
                    AuthAuditHelper.primaryRole(currentUser),
                    "USER_LOCK_DENIED",
                    AUDIT_RESOURCE_USER,
                    targetUserId.toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "SELF_ACCOUNT_LOCK_NOT_ALLOWED")
            ));
            throw new AdminProtectionException(
                    HttpStatus.FORBIDDEN,
                    UserManagementErrorCode.SELF_ACCOUNT_LOCK_NOT_ALLOWED,
                    "Administrators cannot lock their own account."
            );
        }

        UserEntity user = loadUserOrThrow(targetUserId);
        verifyExpectedVersion(user, expectedVersion);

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
            enforceLastActiveAdminProtection(
                    currentUser, targetUserId, "USER_LOCK_DENIED", null, now, clientContext
            );
        }

        String previousStatus = user.getStatus().name();
        user.adminLock(currentUser.userId(), reason, now);
        userRepository.save(user);

        int revokedSessionsCount = userSessionService.revokeAllActiveSessions(
                targetUserId,
                "ADMIN_USER_LOCKED",
                now
        );

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("previousStatus", previousStatus);
        auditMetadata.put("newStatus", UserStatus.LOCKED.name());
        auditMetadata.put("reason", reason.trim());
        auditMetadata.put("revokedSessionsCount", revokedSessionsCount);

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "USER_LOCKED",
                AUDIT_RESOURCE_USER,
                targetUserId.toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                auditMetadata
        ));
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
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_ADMIN);
        Instant now = Instant.now(clock);

        UserEntity user = loadUserOrThrow(targetUserId);
        verifyExpectedVersion(user, expectedVersion);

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
        userRepository.save(user);

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("previousStatus", previousStatus);
        auditMetadata.put("previousLockType", previousLockType);
        auditMetadata.put("newStatus", UserStatus.ACTIVE.name());
        auditMetadata.put("reason", reason.trim());

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "USER_UNLOCKED",
                AUDIT_RESOURCE_USER,
                targetUserId.toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                auditMetadata
        ));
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
        requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_ADMIN);
        Instant now = Instant.now(clock);

        if (targetUserId.equals(currentUser.userId())) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    currentUser.userId().toString(),
                    AuthAuditHelper.primaryRole(currentUser),
                    "USER_PASSWORD_RESET_DENIED",
                    AUDIT_RESOURCE_USER,
                    targetUserId.toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "SELF_PASSWORD_RESET_NOT_ALLOWED")
            ));
            throw new AdminProtectionException(
                    HttpStatus.FORBIDDEN,
                    UserManagementErrorCode.SELF_PASSWORD_RESET_NOT_ALLOWED,
                    "Administrators must use /api/v1/auth/change-password to change their own password."
            );
        }

        UserEntity user = loadUserOrThrow(targetUserId);
        verifyExpectedVersion(user, expectedVersion);

        if (user.isDisabled() || user.isPermanentlyLocked()) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    currentUser.userId().toString(),
                    AuthAuditHelper.primaryRole(currentUser),
                    "USER_PASSWORD_RESET_DENIED",
                    AUDIT_RESOURCE_USER,
                    targetUserId.toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "INVALID_USER_STATUS", "currentStatus", user.getStatus().name())
            ));
            throw new InvalidUserStatusTransitionException(
                    UserManagementErrorCode.INVALID_USER_STATUS_TRANSITION,
                    "Cannot reset password for a disabled or administratively locked user. Unlock the account first."
            );
        }

        String temporaryPassword = temporaryPasswordGenerator.generate();
        String encodedHash = passwordEncoder.encode(temporaryPassword);
        Instant expiresAt = now.plus(TEMP_PASSWORD_TTL);

        user.applyTemporaryPassword(encodedHash, expiresAt, currentUser.userId(), now);
        userRepository.save(user);

        int revokedSessionsCount = userSessionService.revokeAllActiveSessions(
                targetUserId,
                "ADMIN_PASSWORD_RESET",
                now
        );

        Map<String, Object> auditMetadata = new LinkedHashMap<>();
        auditMetadata.put("mustChangePassword", true);
        auditMetadata.put("tempPasswordExpiresAtUtc", expiresAt.toString());
        auditMetadata.put("reason", reason.trim());
        auditMetadata.put("revokedSessionsCount", revokedSessionsCount);

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "USER_PASSWORD_RESET",
                AUDIT_RESOURCE_USER,
                targetUserId.toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                auditMetadata
        ));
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

    private void enforceLastActiveAdminProtection(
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
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    currentUser.userId().toString(),
                    AuthAuditHelper.primaryRole(currentUser),
                    auditAction,
                    AUDIT_RESOURCE_USER,
                    targetUserId.toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    metadata
            ));
            throw new AdminProtectionException(
                    HttpStatus.CONFLICT,
                    UserManagementErrorCode.LAST_ADMIN_PROTECTION,
                    "Operation blocked: at least one ACTIVE SYSTEM_ADMIN account must remain in the system."
            );
        }
    }

    private void requireAuthority(AuthenticatedUser currentUser, String authority) {
        if (currentUser == null || !currentUser.hasAuthority(authority)) {
            throw new AccessDeniedException("Missing required authority: " + authority);
        }
    }

    private UserEntity loadUserOrThrow(UUID userId) {
        return userRepository.findWithRolesAndDesksByUserId(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + userId));
    }

    private void verifyExpectedVersion(UserEntity user, long expectedVersion) {
        long actualVersion = user.getVersion() == null ? 0L : user.getVersion();
        if (!Objects.equals(actualVersion, expectedVersion)) {
            throw new ObjectOptimisticLockingFailureException(UserEntity.class, user.getUserId());
        }
    }

    private Set<String> normalizeRoleCodes(Collection<String> rawRoleCodes) {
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

    private Set<RoleEntity> resolveRolesOrThrow(Set<String> roleCodes) {
        List<RoleEntity> found = roleRepository.findByCodeIn(roleCodes);
        if (found.size() != roleCodes.size()) {
            Set<String> foundCodes = found.stream().map(RoleEntity::getCode).collect(Collectors.toSet());
            List<String> missing = roleCodes.stream().filter(c -> !foundCodes.contains(c)).toList();
            throw new RoleSodViolationException(
                    UserManagementErrorCode.INVALID_ROLE_OR_DESK,
                    "Unknown role code(s): " + String.join(", ", missing)
            );
        }
        return new LinkedHashSet<>(found);
    }

    private Set<DeskEntity> resolveDesksOrThrow(Collection<UUID> rawDeskIds) {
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

    private List<String> extractDeskCodes(Collection<DeskEntity> desks) {
        if (desks == null || desks.isEmpty()) {
            return List.of();
        }
        return desks.stream().map(DeskEntity::getCode).sorted().toList();
    }

    private void auditCreateConflict(
            AuthenticatedUser currentUser,
            String username,
            String reason,
            Instant now,
            ClientContext clientContext
    ) {
        auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "USER_CREATE_FAILED",
                AUDIT_RESOURCE_USER,
                username,
                AuditOutcome.FAILED,
                clientContext,
                Map.of("reason", reason)
        ));
    }

    private void auditRoleChangeDenied(
            AuthenticatedUser currentUser,
            UUID targetUserId,
            Set<String> attemptedRoles,
            String reason,
            Instant now,
            ClientContext clientContext
    ) {
        auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "USER_ROLE_CHANGE_DENIED",
                AUDIT_RESOURCE_USER,
                targetUserId.toString(),
                AuditOutcome.DENIED,
                clientContext,
                Map.of("reason", reason, "attemptedRoles", List.copyOf(attemptedRoles))
        ));
    }
}
