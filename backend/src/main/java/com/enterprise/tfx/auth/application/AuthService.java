package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.AccountLockedException;
import com.enterprise.tfx.auth.domain.InvalidCredentialsException;
import com.enterprise.tfx.auth.domain.InvalidTokenException;
import com.enterprise.tfx.auth.domain.PasswordPolicyValidator;
import com.enterprise.tfx.auth.domain.PasswordPolicyViolationException;
import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.TempPasswordExpiredException;
import com.enterprise.tfx.auth.domain.TokenReuseDetectedException;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserSessionEntity;
import com.enterprise.tfx.auth.infrastructure.AuthProperties;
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
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final AuditEventPublisher auditEventPublisher;
    private final AuthProperties authProperties;
    private final Clock clock;

    public AuthService(
            UserRepository userRepository,
            UserSessionRepository userSessionRepository,
            UserSessionService userSessionService,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            OpaqueTokenGenerator opaqueTokenGenerator,
            AuditEventPublisher auditEventPublisher,
            AuthProperties authProperties,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
        this.userSessionService = userSessionService;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.opaqueTokenGenerator = opaqueTokenGenerator;
        this.auditEventPublisher = auditEventPublisher;
        this.authProperties = authProperties;
        this.clock = clock;
    }

    @Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
    public AuthTokenResult login(String rawUsername, String rawPassword, ClientContext clientContext) {
        Instant now = Instant.now(clock);
        String normalizedUsername = rawUsername == null ? "" : rawUsername.trim().toLowerCase(Locale.ROOT);
        Optional<UserEntity> userOpt = userRepository.findByUsernameIgnoreCase(normalizedUsername);

        if (userOpt.isEmpty()) {
            // Equalize BCrypt verification work to prevent username enumeration via timing differences.
            passwordEncoder.matches(rawPassword == null ? "" : rawPassword, TIMING_GUARD_HASH);
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    "ANONYMOUS",
                    "ANONYMOUS",
                    "LOGIN_FAILED",
                    "AUTH_USER",
                    "UNKNOWN",
                    AuditOutcome.FAILED,
                    clientContext,
                    Map.of("reason", "INVALID_CREDENTIALS", "usernameMasked", MaskingUtils.maskIdentifier(normalizedUsername))
            ));
            throw new InvalidCredentialsException(GENERIC_INVALID_CREDENTIALS_MSG);
        }

        UserEntity user = userOpt.get();
        if (user.isDisabled()) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    user.getUserId().toString(),
                    user.primaryRoleOrDefault(),
                    "LOGIN_FAILED",
                    "AUTH_USER",
                    user.getUserId().toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "ACCOUNT_DISABLED")
            ));
            throw new InvalidCredentialsException(GENERIC_INVALID_CREDENTIALS_MSG);
        }

        if (user.isPermanentlyLocked()) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    user.getUserId().toString(),
                    user.primaryRoleOrDefault(),
                    "LOGIN_LOCKED",
                    "AUTH_USER",
                    user.getUserId().toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "ACCOUNT_ADMIN_LOCKED")
            ));
            throw new AccountLockedException(ACCOUNT_ADMIN_LOCKED_MSG);
        }

        if (user.isLockedAt(now)) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    user.getUserId().toString(),
                    user.primaryRoleOrDefault(),
                    "LOGIN_LOCKED",
                    "AUTH_USER",
                    user.getUserId().toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "ACCOUNT_ALREADY_LOCKED")
            ));
            throw new AccountLockedException(ACCOUNT_LOCKED_MSG);
        }

        if (rawPassword == null || !passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            boolean newlyLocked = user.recordFailedLogin(
                    now,
                    authProperties.maxFailedLoginAttempts(),
                    authProperties.lockoutDuration()
            );
            userRepository.save(user);

            if (newlyLocked) {
                auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                        now,
                        user.getUserId().toString(),
                        user.primaryRoleOrDefault(),
                        "LOGIN_LOCKED",
                        "AUTH_USER",
                        user.getUserId().toString(),
                        AuditOutcome.DENIED,
                        clientContext,
                        Map.of(
                                "reason", "MAX_FAILED_ATTEMPTS_EXCEEDED",
                                "failedAttempts", user.getFailedLoginAttempts()
                        )
                ));
                throw new AccountLockedException(ACCOUNT_LOCKED_MSG);
            }

            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    user.getUserId().toString(),
                    user.primaryRoleOrDefault(),
                    "LOGIN_FAILED",
                    "AUTH_USER",
                    user.getUserId().toString(),
                    AuditOutcome.FAILED,
                    clientContext,
                    Map.of(
                            "reason", "INVALID_CREDENTIALS",
                            "failedAttempts", user.getFailedLoginAttempts()
                    )
            ));
            throw new InvalidCredentialsException(GENERIC_INVALID_CREDENTIALS_MSG);
        }

        if (user.isTemporaryPasswordExpiredAt(now)) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    user.getUserId().toString(),
                    user.primaryRoleOrDefault(),
                    "LOGIN_FAILED",
                    "AUTH_USER",
                    user.getUserId().toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "TEMP_PASSWORD_EXPIRED")
            ));
            throw new TempPasswordExpiredException(
                    "Temporary password has expired. Please contact an administrator to reset your password."
            );
        }

        user.recordSuccessfulLogin(now);
        userRepository.save(user);

        UUID familyId = UUID.randomUUID();
        AuthTokenResult result = issueSessionAndTokens(user, familyId, now, clientContext);

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                user.getUserId().toString(),
                user.primaryRoleOrDefault(),
                "LOGIN_SUCCESS",
                "AUTH_SESSION",
                user.getUserId().toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                Map.of("familyId", familyId.toString())
        ));
        log.info("authLoginSuccess userId={} traceId={}", user.getUserId(), clientContext.traceId());
        return result;
    }

    @Transactional(noRollbackFor = {InvalidTokenException.class, TokenReuseDetectedException.class})
    public AuthTokenResult refresh(String rawRefreshToken, ClientContext clientContext) {
        Instant now = Instant.now(clock);
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new InvalidTokenException("Refresh token cookie is missing.");
        }

        String tokenHash = opaqueTokenGenerator.sha256Hex(rawRefreshToken);
        UserSessionEntity session = userSessionRepository.findForUpdateByRefreshTokenHash(tokenHash)
                .orElseThrow(() -> {
                    auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                            now,
                            "ANONYMOUS",
                            "ANONYMOUS",
                            "TOKEN_REFRESH_FAILED",
                            "AUTH_SESSION",
                            "UNKNOWN",
                            AuditOutcome.FAILED,
                            clientContext,
                            Map.of("reason", "SESSION_NOT_FOUND")
                    ));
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
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    session.getUserId().toString(),
                    "AUTHENTICATED",
                    "TOKEN_REFRESH_FAILED",
                    "AUTH_SESSION",
                    session.getSessionId().toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "SESSION_" + session.getStatus().name())
            ));
            throw new InvalidTokenException("Refresh session is no longer active.");
        }

        if (session.isExpiredAt(now)) {
            session.markExpired(now);
            userSessionRepository.save(session);
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    session.getUserId().toString(),
                    "AUTHENTICATED",
                    "TOKEN_REFRESH_FAILED",
                    "AUTH_SESSION",
                    session.getSessionId().toString(),
                    AuditOutcome.FAILED,
                    clientContext,
                    Map.of("reason", "SESSION_EXPIRED")
            ));
            throw new InvalidTokenException("Refresh session has expired. Please sign in again.");
        }

        UserEntity user = userRepository.findWithRolesAndDesksByUserId(session.getUserId())
                .orElseThrow(() -> new InvalidTokenException("Session owner no longer exists."));

        if (user.isDisabled() || user.isLockedAt(now)) {
            session.markRevoked(now, "ACCOUNT_INACTIVE");
            userSessionRepository.save(session);
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    user.getUserId().toString(),
                    user.primaryRoleOrDefault(),
                    "TOKEN_REFRESH_FAILED",
                    "AUTH_SESSION",
                    session.getSessionId().toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "ACCOUNT_INACTIVE")
            ));
            throw new InvalidTokenException("Account is locked or disabled.");
        }

        session.markRotated(now);
        userSessionRepository.save(session);

        AuthTokenResult result = issueSessionAndTokens(user, session.getFamilyId(), now, clientContext);
        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                user.getUserId().toString(),
                user.primaryRoleOrDefault(),
                "TOKEN_REFRESHED",
                "AUTH_SESSION",
                session.getFamilyId().toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                Map.of("previousSessionId", session.getSessionId().toString())
        ));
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

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "LOGOUT",
                "AUTH_SESSION",
                revokedSessionId != null ? revokedSessionId.toString() : currentUser.userId().toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                Map.of("reason", "USER_LOGOUT")
        ));
    }

    @Transactional
    public void logoutAll(AuthenticatedUser currentUser, ClientContext clientContext) {
        Instant now = Instant.now(clock);
        int revokedCount = userSessionService.revokeAllActiveSessions(currentUser.userId(), "LOGOUT_ALL", now);

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "LOGOUT_ALL",
                "AUTH_USER",
                currentUser.userId().toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                Map.of("revokedCount", revokedCount)
        ));
    }

    @Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
    public void changePassword(
            AuthenticatedUser currentUser,
            String currentPassword,
            String newPassword,
            ClientContext clientContext
    ) {
        Instant now = Instant.now(clock);
        UserEntity user = userRepository.findWithRolesAndDesksByUserId(currentUser.userId())
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated user not found."));

        if (user.isDisabled() || user.isLockedAt(now)) {
            throw new InvalidCredentialsException("Account is not active.");
        }

        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            boolean newlyLocked = user.recordFailedLogin(
                    now,
                    authProperties.maxFailedLoginAttempts(),
                    authProperties.lockoutDuration()
            );
            userRepository.save(user);
            if (newlyLocked) {
                userSessionService.revokeAllActiveSessions(user.getUserId(), "MAX_FAILED_ATTEMPTS_EXCEEDED", now);
                auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                        now,
                        user.getUserId().toString(),
                        AuthAuditHelper.primaryRole(currentUser),
                        "PASSWORD_CHANGE_LOCKED",
                        "USER",
                        user.getUserId().toString(),
                        AuditOutcome.DENIED,
                        clientContext,
                        Map.of(
                                "reason", "MAX_FAILED_ATTEMPTS_EXCEEDED",
                                "failedAttempts", user.getFailedLoginAttempts()
                        )
                ));
                throw new AccountLockedException(ACCOUNT_LOCKED_MSG);
            }
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    user.getUserId().toString(),
                    AuthAuditHelper.primaryRole(currentUser),
                    "PASSWORD_CHANGE_FAILED",
                    "USER",
                    user.getUserId().toString(),
                    AuditOutcome.FAILED,
                    clientContext,
                    Map.of("reason", "INVALID_CURRENT_PASSWORD")
            ));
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
                user.getUserId(),
                "PASSWORD_CHANGED",
                now
        );

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                user.getUserId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "PASSWORD_CHANGED",
                "USER",
                user.getUserId().toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                Map.of(
                        "forcedChange", forcedChange,
                        "revokedSessionsCount", revokedSessionsCount
                )
        ));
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
            ClientContext clientContext
    ) {
        UUID sessionId = UUID.randomUUID();
        String rawRefreshToken = opaqueTokenGenerator.generateToken();
        String refreshTokenHash = opaqueTokenGenerator.sha256Hex(rawRefreshToken);

        UserSessionEntity session = new UserSessionEntity(
                sessionId,
                familyId,
                user.getUserId(),
                refreshTokenHash,
                now,
                now.plus(authProperties.refreshTokenTtl()),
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

        auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                now,
                reusedSession.getUserId().toString(),
                "AUTHENTICATED",
                "TOKEN_REUSE_DETECTED",
                "AUTH_SESSION_FAMILY",
                reusedSession.getFamilyId().toString(),
                AuditOutcome.DENIED,
                clientContext,
                Map.of(
                        "reusedSessionId", reusedSession.getSessionId().toString(),
                        "familySize", familySessions.size()
                )
        ));
        log.warn(
                "authRefreshTokenReuseDetected familyId={} userId={} traceId={}",
                reusedSession.getFamilyId(),
                reusedSession.getUserId(),
                clientContext.traceId()
        );
    }
}
