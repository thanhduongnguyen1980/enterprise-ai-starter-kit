package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.AccountLockedException;
import com.enterprise.tfx.auth.domain.AuthSettings;
import com.enterprise.tfx.auth.domain.InvalidCredentialsException;
import com.enterprise.tfx.auth.domain.InvalidTokenException;
import com.enterprise.tfx.auth.domain.JwtTokenProvider;
import com.enterprise.tfx.auth.domain.PasswordPolicyValidator;
import com.enterprise.tfx.auth.domain.PasswordPolicyViolationException;
import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.TempPasswordExpiredException;
import com.enterprise.tfx.auth.domain.TokenReuseDetectedException;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserSessionEntity;
import com.enterprise.tfx.auth.infrastructure.OpaqueTokenGenerator;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.auth.infrastructure.UserSessionRepository;
import com.enterprise.tfx.common.api.FieldValidationError;
import com.enterprise.tfx.common.observability.MaskingUtils;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Built-in Authentication Option A token & session lifecycle use cases (ADR-0002):
 * BCrypt login + lockout, RS256 Access JWT issuance, rotating refresh sessions with reuse detection, and logout.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String GENERIC_INVALID_CREDENTIALS_MSG = "Invalid username or password.";
    private static final String ACCOUNT_LOCKED_MSG =
            "Account is temporarily locked due to repeated failed login attempts. Please try again later.";
    private static final String ACCOUNT_ADMIN_LOCKED_MSG =
            "Account is locked by an administrator. Please contact system administration.";
    private static final String TIMING_GUARD_HASH =
            "$2a$12$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final UserSessionService userSessionService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final OpaqueTokenGenerator opaqueTokenGenerator;
    private final AuthAuditLogger auditLogger;
    private final AuthSettings authSettings;
    private final Clock clock;
    private final TransactionTemplate loginTxTemplate;

    public AuthService(
            UserRepository userRepository,
            UserSessionRepository userSessionRepository,
            UserSessionService userSessionService,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            OpaqueTokenGenerator opaqueTokenGenerator,
            AuthAuditLogger auditLogger,
            AuthSettings authSettings,
            Clock clock,
            PlatformTransactionManager transactionManager
    ) {
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
        this.userSessionService = userSessionService;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.opaqueTokenGenerator = opaqueTokenGenerator;
        this.auditLogger = auditLogger;
        this.authSettings = authSettings;
        this.clock = clock;
        this.loginTxTemplate = new TransactionTemplate(transactionManager);
    }

    public AuthTokenResult login(String rawUsername, String rawPassword, ClientContext clientContext) {
        Instant now = Instant.now(clock);
        String normalizedUsername = rawUsername == null ? "" : rawUsername.trim().toLowerCase(Locale.ROOT);
        Optional<UserEntity> userOpt = userRepository.findByUsernameIgnoreCase(normalizedUsername);

        if (userOpt.isEmpty()) {
            // Equalize BCrypt verification work outside any DB lock or transaction.
            passwordEncoder.matches(rawPassword == null ? "" : rawPassword, TIMING_GUARD_HASH);
            auditLogger.publishIndependent(
                    now, "ANONYMOUS", "ANONYMOUS", "LOGIN_FAILED", "AUTH_USER", "UNKNOWN",
                    AuditOutcome.FAILED, clientContext,
                    Map.of("reason", "INVALID_CREDENTIALS", "usernameMasked", MaskingUtils.maskIdentifier(normalizedUsername))
            );
            throw new InvalidCredentialsException(GENERIC_INVALID_CREDENTIALS_MSG);
        }

        UserEntity candidate = userOpt.get();
        UUID candidateUserId = candidate.getUserId();
        String candidatePasswordHash = candidate.getPasswordHash();
        boolean checkPasswordOutsideLock =
                !candidate.isDisabled() && !candidate.isPermanentlyLocked() && !candidate.isLockedAt(now);
        boolean passwordMatches = checkPasswordOutsideLock
                && rawPassword != null
                && passwordEncoder.matches(rawPassword, candidatePasswordHash);

        // Hold PESSIMISTIC_WRITE only for the short state transition; emit independent audits after tx release
        // so HikariCP never holds two connections simultaneously (prevents pool exhaustion under concurrent failures).
        LoginAttemptOutcome outcome = loginTxTemplate.execute(status -> {
            Optional<UserEntity> lockedOpt = userRepository.findWithRolesAndDesksByUserIdPessimisticWrite(candidateUserId);
            if (lockedOpt.isEmpty()) {
                return LoginAttemptOutcome.failure(
                        "ANONYMOUS", "ANONYMOUS", "LOGIN_FAILED", "UNKNOWN",
                        AuditOutcome.FAILED, Map.of("reason", "INVALID_CREDENTIALS",
                                "usernameMasked", MaskingUtils.maskIdentifier(normalizedUsername)),
                        new InvalidCredentialsException(GENERIC_INVALID_CREDENTIALS_MSG)
                );
            }

            UserEntity user = lockedOpt.get();
            String userIdStr = user.getUserId().toString();
            String primaryRole = user.primaryRoleOrDefault();

            if (user.isDisabled()) {
                return LoginAttemptOutcome.failure(
                        userIdStr, primaryRole, "LOGIN_FAILED", userIdStr,
                        AuditOutcome.DENIED, Map.of("reason", "ACCOUNT_DISABLED"),
                        new InvalidCredentialsException(GENERIC_INVALID_CREDENTIALS_MSG)
                );
            }

            if (user.isPermanentlyLocked()) {
                return LoginAttemptOutcome.failure(
                        userIdStr, primaryRole, "LOGIN_LOCKED", userIdStr,
                        AuditOutcome.DENIED, Map.of("reason", "ACCOUNT_ADMIN_LOCKED"),
                        new AccountLockedException(ACCOUNT_ADMIN_LOCKED_MSG)
                );
            }

            if (user.isLockedAt(now)) {
                return LoginAttemptOutcome.failure(
                        userIdStr, primaryRole, "LOGIN_LOCKED", userIdStr,
                        AuditOutcome.DENIED, Map.of("reason", "ACCOUNT_ALREADY_LOCKED"),
                        new AccountLockedException(ACCOUNT_LOCKED_MSG)
                );
            }

            boolean hashUnchanged = Objects.equals(candidatePasswordHash, user.getPasswordHash());
            if (!checkPasswordOutsideLock || !hashUnchanged || !passwordMatches) {
                boolean newlyLocked = user.recordFailedLogin(
                        now, authSettings.maxFailedLoginAttempts(), authSettings.lockoutDuration()
                );
                userRepository.save(user);

                if (newlyLocked) {
                    return LoginAttemptOutcome.failure(
                            userIdStr, primaryRole, "LOGIN_LOCKED", userIdStr,
                            AuditOutcome.DENIED,
                            Map.of("reason", "MAX_FAILED_ATTEMPTS_EXCEEDED", "failedAttempts", user.getFailedLoginAttempts()),
                            new AccountLockedException(ACCOUNT_LOCKED_MSG)
                    );
                }

                return LoginAttemptOutcome.failure(
                        userIdStr, primaryRole, "LOGIN_FAILED", userIdStr,
                        AuditOutcome.FAILED,
                        Map.of("reason", "INVALID_CREDENTIALS", "failedAttempts", user.getFailedLoginAttempts()),
                        new InvalidCredentialsException(GENERIC_INVALID_CREDENTIALS_MSG)
                );
            }

            if (user.isTemporaryPasswordExpiredAt(now)) {
                return LoginAttemptOutcome.failure(
                        userIdStr, primaryRole, "LOGIN_FAILED", userIdStr,
                        AuditOutcome.DENIED, Map.of("reason", "TEMP_PASSWORD_EXPIRED"),
                        new TempPasswordExpiredException(
                                "Temporary password has expired. Please contact an administrator to reset your password."
                        )
                );
            }

            user.recordSuccessfulLogin(now);
            userRepository.save(user);

            UUID familyId = UUID.randomUUID();
            Instant absoluteExpiresAt = now.plus(authSettings.absoluteSessionTtl());
            AuthTokenResult result = issueSessionAndTokens(user, familyId, now, absoluteExpiresAt, clientContext);

            auditLogger.publish(
                    now, user, "LOGIN_SUCCESS", "AUTH_SESSION", userIdStr,
                    AuditOutcome.SUCCESS, clientContext, Map.of("familyId", familyId.toString())
            );
            log.info("authLoginSuccess userId={} traceId={}", user.getUserId(), clientContext.traceId());
            return LoginAttemptOutcome.success(result);
        });

        if (outcome == null) {
            throw new IllegalStateException("Login transaction returned no outcome.");
        }
        if (outcome.exception() != null) {
            auditLogger.publishIndependent(
                    now, outcome.actorId(), outcome.actorRole(), outcome.auditAction(),
                    "AUTH_USER", outcome.resourceId(), outcome.auditOutcome(),
                    clientContext, outcome.auditMetadata()
            );
            throw outcome.exception();
        }
        return outcome.tokenResult();
    }

    private record LoginAttemptOutcome(
            AuthTokenResult tokenResult,
            String actorId,
            String actorRole,
            String auditAction,
            String resourceId,
            AuditOutcome auditOutcome,
            Map<String, Object> auditMetadata,
            RuntimeException exception
    ) {
        static LoginAttemptOutcome success(AuthTokenResult result) {
            return new LoginAttemptOutcome(result, null, null, null, null, null, null, null);
        }

        static LoginAttemptOutcome failure(
                String actorId,
                String actorRole,
                String auditAction,
                String resourceId,
                AuditOutcome auditOutcome,
                Map<String, Object> auditMetadata,
                RuntimeException exception
        ) {
            return new LoginAttemptOutcome(null, actorId, actorRole, auditAction, resourceId, auditOutcome, auditMetadata, exception);
        }
    }

    @Transactional(noRollbackFor = {InvalidTokenException.class, TokenReuseDetectedException.class, AccountLockedException.class})
    public AuthTokenResult refresh(String rawRefreshToken, ClientContext clientContext) {
        Instant now = Instant.now(clock);
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new InvalidTokenException("Refresh token cookie is missing.");
        }

        String tokenHash = opaqueTokenGenerator.sha256Hex(rawRefreshToken);
        UserSessionEntity session = userSessionRepository.findForUpdateByRefreshTokenHash(tokenHash)
                .orElseThrow(() -> {
                    auditLogger.publishIndependent(
                            now, "ANONYMOUS", "ANONYMOUS", "TOKEN_REFRESH_FAILED", "AUTH_SESSION", "UNKNOWN",
                            AuditOutcome.FAILED, clientContext, Map.of("reason", "SESSION_NOT_FOUND")
                    );
                    return new InvalidTokenException("Refresh session is invalid or expired.");
                });

        // BR-AUTH-03 / AC-AUTH-03: Reuse detection revokes the entire session family.
        if (session.getStatus() == SessionStatus.ROTATED || session.getStatus() == SessionStatus.COMPROMISED) {
            revokeCompromisedFamily(session, now, clientContext);
            throw new TokenReuseDetectedException(
                    "Refresh token reuse detected. All sessions in this family have been revoked."
            );
        }

        if (session.getStatus() != SessionStatus.ACTIVE) {
            auditLogger.publishIndependent(
                    now, session.getUserId().toString(), "AUTHENTICATED", "TOKEN_REFRESH_FAILED",
                    "AUTH_SESSION", session.getSessionId().toString(),
                    AuditOutcome.DENIED, clientContext, Map.of("reason", "SESSION_" + session.getStatus().name())
            );
            throw new InvalidTokenException("Refresh session is no longer active.");
        }

        if (session.isExpiredAt(now)) {
            session.markExpired(now);
            userSessionRepository.save(session);
            auditLogger.publishIndependent(
                    now, session.getUserId().toString(), "AUTHENTICATED", "TOKEN_REFRESH_FAILED",
                    "AUTH_SESSION", session.getSessionId().toString(),
                    AuditOutcome.FAILED, clientContext, Map.of("reason", "SESSION_EXPIRED")
            );
            throw new InvalidTokenException("Refresh session has expired. Please sign in again.");
        }

        // Hard cap absolute session lifetime by family_id origin (prevents infinite sliding refresh).
        Instant familyOrigin = userSessionRepository.findFamilyOriginIssuedAtUtc(session.getFamilyId())
                .orElse(session.getIssuedAtUtc());
        Instant absoluteExpiresAt = familyOrigin.plus(authSettings.absoluteSessionTtl());
        if (!now.isBefore(absoluteExpiresAt)) {
            session.markExpired(now);
            userSessionRepository.save(session);
            auditLogger.publishIndependent(
                    now, session.getUserId().toString(), "AUTHENTICATED", "TOKEN_REFRESH_FAILED",
                    "AUTH_SESSION", session.getSessionId().toString(),
                    AuditOutcome.FAILED, clientContext, Map.of("reason", "SESSION_ABSOLUTE_EXPIRED")
            );
            throw new InvalidTokenException("Session has reached its maximum lifetime. Please sign in again.");
        }

        UserEntity user = userRepository.findWithRolesAndDesksByUserIdPessimisticRead(session.getUserId())
                .orElseThrow(() -> new InvalidTokenException("Session owner no longer exists."));

        if (user.isDisabled()) {
            session.markRevoked(now, "ACCOUNT_DISABLED");
            userSessionRepository.save(session);
            auditLogger.publishIndependent(
                    now, user, "TOKEN_REFRESH_FAILED", "AUTH_SESSION", session.getSessionId().toString(),
                    AuditOutcome.DENIED, clientContext, Map.of("reason", "ACCOUNT_DISABLED")
            );
            throw new InvalidTokenException("Account is disabled.");
        }

        if (user.isLockedAt(now)) {
            // Revoke ALL sessions for this user to prevent refresh loop
            userSessionService.revokeAllActiveSessions(user.getUserId(), "ACCOUNT_LOCKED", now);
            auditLogger.publishIndependent(
                    now, user, "TOKEN_REFRESH_FAILED", "AUTH_SESSION", session.getSessionId().toString(),
                    AuditOutcome.DENIED, clientContext, Map.of("reason", "ACCOUNT_LOCKED")
            );
            throw new AccountLockedException(
                    user.isPermanentlyLocked() ? ACCOUNT_ADMIN_LOCKED_MSG : ACCOUNT_LOCKED_MSG
            );
        }

        session.markRotated(now);
        userSessionRepository.save(session);

        AuthTokenResult result = issueSessionAndTokens(user, session.getFamilyId(), now, absoluteExpiresAt, clientContext);
        auditLogger.publish(
                now, user, "TOKEN_REFRESHED", "AUTH_SESSION", session.getFamilyId().toString(),
                AuditOutcome.SUCCESS, clientContext, Map.of("previousSessionId", session.getSessionId().toString())
        );
        return result;
    }

    @Transactional
    public void logout(AuthenticatedUser currentUser, String rawRefreshToken, ClientContext clientContext) {
        Instant now = Instant.now(clock);
        UUID revokedSessionId = null;

        if (currentUser.sessionId() != null) {
            Optional<UserSessionEntity> byId = userSessionRepository.findById(currentUser.sessionId());
            if (byId.isPresent()
                    && byId.get().getUserId().equals(currentUser.userId())
                    && byId.get().getStatus() == SessionStatus.ACTIVE) {
                UserSessionEntity session = byId.get();
                session.markRevoked(now, "USER_LOGOUT");
                userSessionRepository.save(session);
                revokedSessionId = session.getSessionId();
            }
        }

        if (revokedSessionId == null && rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            String tokenHash = opaqueTokenGenerator.sha256Hex(rawRefreshToken);
            Optional<UserSessionEntity> byHash = userSessionRepository.findByRefreshTokenHash(tokenHash);
            if (byHash.isPresent()
                    && byHash.get().getUserId().equals(currentUser.userId())
                    && byHash.get().getStatus() == SessionStatus.ACTIVE) {
                UserSessionEntity session = byHash.get();
                session.markRevoked(now, "USER_LOGOUT");
                userSessionRepository.save(session);
                revokedSessionId = session.getSessionId();
            }
        }

        auditLogger.publish(
                now, currentUser, "LOGOUT", "AUTH_SESSION",
                revokedSessionId != null ? revokedSessionId.toString() : currentUser.userId().toString(),
                AuditOutcome.SUCCESS, clientContext, Map.of("reason", "USER_LOGOUT")
        );
    }

    @Transactional
    public void logoutAll(AuthenticatedUser currentUser, ClientContext clientContext) {
        Instant now = Instant.now(clock);
        int revokedCount = userSessionService.revokeAllActiveSessions(currentUser.userId(), "LOGOUT_ALL", now);

        auditLogger.publish(
                now, currentUser, "LOGOUT_ALL", "AUTH_USER", currentUser.userId().toString(),
                AuditOutcome.SUCCESS, clientContext, Map.of("revokedCount", revokedCount)
        );
    }

    @Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
    public void changePassword(
            AuthenticatedUser currentUser,
            String currentPassword,
            String newPassword,
            ClientContext clientContext
    ) {
        Instant now = Instant.now(clock);
        UserEntity user = userRepository.findWithRolesAndDesksByUserIdPessimisticRead(currentUser.userId())
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated user not found."));

        if (user.isDisabled() || user.isLockedAt(now)) {
            throw new InvalidCredentialsException("Account is not active.");
        }

        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            boolean newlyLocked = user.recordFailedLogin(
                    now, authSettings.maxFailedLoginAttempts(), authSettings.lockoutDuration()
            );
            userRepository.save(user);
            if (newlyLocked) {
                userSessionService.revokeAllActiveSessions(user.getUserId(), "MAX_FAILED_ATTEMPTS_EXCEEDED", now);
                auditLogger.publishIndependent(
                        now, currentUser, "PASSWORD_CHANGE_LOCKED", "USER", user.getUserId().toString(),
                        AuditOutcome.DENIED, clientContext,
                        Map.of("reason", "MAX_FAILED_ATTEMPTS_EXCEEDED", "failedAttempts", user.getFailedLoginAttempts())
                );
                throw new AccountLockedException(ACCOUNT_LOCKED_MSG);
            }
            auditLogger.publishIndependent(
                    now, currentUser, "PASSWORD_CHANGE_FAILED", "USER", user.getUserId().toString(),
                    AuditOutcome.FAILED, clientContext, Map.of("reason", "INVALID_CURRENT_PASSWORD")
            );
            throw new InvalidCredentialsException("Current password is incorrect.");
        }

        List<String> policyViolations = PasswordPolicyValidator.validate(newPassword);
        if (!policyViolations.isEmpty()) {
            List<FieldValidationError> errors = policyViolations.stream()
                    .map(msg -> new FieldValidationError("newPassword", msg))
                    .toList();
            throw new PasswordPolicyViolationException("New password does not meet security policy.", errors);
        }

        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new PasswordPolicyViolationException(
                    "New password must be different from your current password.",
                    List.of(new FieldValidationError("newPassword", "must be different from current password"))
            );
        }

        boolean forcedChange = user.isMustChangePassword();
        user.changePassword(passwordEncoder.encode(newPassword), now);
        userRepository.save(user);

        int revokedSessionsCount = userSessionService.revokeAllActiveSessions(
                user.getUserId(), "PASSWORD_CHANGED", now
        );

        auditLogger.publish(
                now, currentUser, "PASSWORD_CHANGED", "USER", user.getUserId().toString(),
                AuditOutcome.SUCCESS, clientContext,
                Map.of("forcedChange", forcedChange, "revokedSessionsCount", revokedSessionsCount)
        );
        log.info(
                "authPasswordChanged userId={} forcedChange={} revokedSessionsCount={} traceId={}",
                user.getUserId(),
                forcedChange,
                revokedSessionsCount,
                clientContext.traceId()
        );
    }

    private AuthTokenResult issueSessionAndTokens(
            UserEntity user,
            UUID familyId,
            Instant now,
            Instant absoluteExpiresAt,
            ClientContext clientContext
    ) {
        UUID sessionId = UUID.randomUUID();
        String rawRefreshToken = opaqueTokenGenerator.generateToken();
        String refreshTokenHash = opaqueTokenGenerator.sha256Hex(rawRefreshToken);

        Instant idleExpiresAt = now.plus(authSettings.refreshTokenTtl());
        Instant sessionExpiresAt = idleExpiresAt.isBefore(absoluteExpiresAt) ? idleExpiresAt : absoluteExpiresAt;

        UserSessionEntity session = new UserSessionEntity(
                sessionId,
                familyId,
                user.getUserId(),
                refreshTokenHash,
                now,
                sessionExpiresAt,
                clientContext.clientIpMasked(),
                clientContext.userAgentSummary()
        );
        userSessionRepository.save(session);

        AuthenticatedUser principal = new AuthenticatedUser(
                user.getUserId(),
                user.getUsername(),
                user.resolveRoleCodes(),
                user.resolveAuthorities(),
                user.resolveDeskIds(),
                sessionId,
                user.isMustChangePassword()
        );

        String accessToken = jwtTokenProvider.issueAccessToken(principal, sessionId);
        return new AuthTokenResult(
                accessToken,
                jwtTokenProvider.accessTokenTtlSeconds(),
                rawRefreshToken,
                UserProfileResponse.from(user)
        );
    }

    private void revokeCompromisedFamily(
            UserSessionEntity reusedSession,
            Instant now,
            ClientContext clientContext
    ) {
        List<UserSessionEntity> familySessions = userSessionRepository.findByFamilyId(reusedSession.getFamilyId());
        for (UserSessionEntity member : familySessions) {
            if (member.getSessionId().equals(reusedSession.getSessionId())) {
                member.markCompromised(now, "TOKEN_REUSE");
            } else if (member.getStatus() == SessionStatus.ACTIVE) {
                member.markRevoked(now, "TOKEN_REUSE");
            }
        }
        userSessionRepository.saveAll(familySessions);

        auditLogger.publishIndependent(
                now, reusedSession.getUserId().toString(), "AUTHENTICATED",
                "TOKEN_REUSE_DETECTED", "AUTH_SESSION_FAMILY", reusedSession.getFamilyId().toString(),
                AuditOutcome.DENIED, clientContext,
                Map.of("reusedSessionId", reusedSession.getSessionId().toString(), "familySize", familySessions.size())
        );
        log.warn(
                "authRefreshTokenReuseDetected familyId={} userId={} traceId={}",
                reusedSession.getFamilyId(),
                reusedSession.getUserId(),
                clientContext.traceId()
        );
    }
}
