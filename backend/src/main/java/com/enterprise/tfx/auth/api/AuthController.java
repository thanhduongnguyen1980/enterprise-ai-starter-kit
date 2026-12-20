package com.enterprise.tfx.auth.api;

import com.enterprise.tfx.auth.application.AuthService;
import com.enterprise.tfx.auth.application.AuthTokenResult;
import com.enterprise.tfx.auth.application.ClientContext;
import com.enterprise.tfx.auth.application.UserProfileResponse;
import com.enterprise.tfx.auth.application.UserSessionResponse;
import com.enterprise.tfx.auth.application.UserSessionService;
import com.enterprise.tfx.auth.domain.InvalidTokenException;
import com.enterprise.tfx.auth.domain.TokenReuseDetectedException;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.CurrentUserProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final AuthService authService;
    private final UserSessionService userSessionService;
    private final CurrentUserProvider currentUserProvider;
    private final RefreshTokenCookieHelper cookieHelper;
    private final ClientMetadataSanitizer clientMetadataSanitizer;

    public AuthController(
            AuthService authService,
            UserSessionService userSessionService,
            CurrentUserProvider currentUserProvider,
            RefreshTokenCookieHelper cookieHelper,
            ClientMetadataSanitizer clientMetadataSanitizer
    ) {
        this.authService = authService;
        this.userSessionService = userSessionService;
        this.currentUserProvider = currentUserProvider;
        this.cookieHelper = cookieHelper;
        this.clientMetadataSanitizer = clientMetadataSanitizer;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {
        AuthTokenResult result = authService.login(
                request.username(),
                request.password(),
                buildClientContext(servletRequest)
        );
        cookieHelper.attachRefreshCookie(servletResponse, result.rawRefreshToken());
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CACHE_CONTROL, "no-store")
                .header(org.springframework.http.HttpHeaders.PRAGMA, "no-cache")
                .body(LoginResponse.from(result));
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {
        if (!cookieHelper.isAllowedRefreshOrigin(servletRequest)) {
            String rawOrigin = servletRequest.getHeader(HttpHeaders.ORIGIN);
            String safeOrigin = rawOrigin == null ? "<none>" : rawOrigin.replaceAll("[\\r\\n]", "_");
            log.warn(
                    "authRefreshOriginRejected origin={} allowedOrigins={}",
                    safeOrigin,
                    cookieHelper.describeAllowedOrigins()
            );
            cookieHelper.clearRefreshCookie(servletResponse);
            throw new InvalidTokenException("Refresh origin is not permitted.");
        }

        String rawRefreshToken = cookieHelper.extractRefreshToken(servletRequest)
                .orElseThrow(() -> {
                    log.warn("authRefreshCookieMissing hasOriginHeader={}",
                            servletRequest.getHeader(HttpHeaders.ORIGIN) != null);
                    return new InvalidTokenException("Refresh token cookie is missing.");
                });

        try {
            AuthTokenResult result = authService.refresh(rawRefreshToken, buildClientContext(servletRequest));
            cookieHelper.attachRefreshCookie(servletResponse, result.rawRefreshToken());
            return ResponseEntity.ok()
                    .header(org.springframework.http.HttpHeaders.CACHE_CONTROL, "no-store")
                    .header(org.springframework.http.HttpHeaders.PRAGMA, "no-cache")
                    .body(LoginResponse.from(result));
        } catch (TokenReuseDetectedException | InvalidTokenException ex) {
            cookieHelper.clearRefreshCookie(servletResponse);
            throw ex;
        }
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> logout(
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        String rawRefreshToken = cookieHelper.extractRefreshToken(servletRequest).orElse(null);
        authService.logout(currentUser, rawRefreshToken, buildClientContext(servletRequest));
        cookieHelper.clearRefreshCookie(servletResponse);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-all")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> logoutAll(
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        authService.logoutAll(currentUser, buildClientContext(servletRequest));
        cookieHelper.clearRefreshCookie(servletResponse);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserProfileResponse> getCurrentUser() {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(userSessionService.getCurrentUserProfile(currentUser));
    }

    @GetMapping("/sessions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<UserSessionResponse>> listUserSessions() {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(userSessionService.listActiveSessions(currentUser));
    }

    @DeleteMapping("/sessions/{sessionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> revokeUserSession(
            @PathVariable UUID sessionId,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        boolean revokedCurrentSession = userSessionService.revokeSession(
                currentUser,
                sessionId,
                buildClientContext(servletRequest)
        );
        if (revokedCurrentSession) {
            cookieHelper.clearRefreshCookie(servletResponse);
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        authService.changePassword(
                currentUser,
                request.currentPassword(),
                request.newPassword(),
                buildClientContext(servletRequest)
        );
        cookieHelper.clearRefreshCookie(servletResponse);
        return ResponseEntity.noContent().build();
    }

    private ClientContext buildClientContext(HttpServletRequest request) {
        return ClientContextResolver.resolve(request, clientMetadataSanitizer);
    }
}
