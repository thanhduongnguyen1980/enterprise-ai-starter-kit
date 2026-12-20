package com.enterprise.tfx.auth.api;

import com.enterprise.tfx.auth.domain.AuthSettings;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Manages the HttpOnly Rotating Refresh Token cookie ({@code tfx_rt}) and Origin validation for /refresh.
 */
@Component
public class RefreshTokenCookieHelper {

    private final AuthSettings authSettings;

    public RefreshTokenCookieHelper(AuthSettings authSettings) {
        this.authSettings = authSettings;
    }

    public ResponseCookie buildRefreshCookie(String rawRefreshToken) {
        return ResponseCookie.from(authSettings.cookieName(), rawRefreshToken)
                .httpOnly(true)
                .secure(authSettings.cookieSecure())
                .sameSite(authSettings.cookieSameSite())
                .path(authSettings.cookiePath())
                .maxAge(authSettings.refreshTokenTtl())
                .build();
    }

    public ResponseCookie buildClearCookie() {
        return ResponseCookie.from(authSettings.cookieName(), "")
                .httpOnly(true)
                .secure(authSettings.cookieSecure())
                .sameSite(authSettings.cookieSameSite())
                .path(authSettings.cookiePath())
                .maxAge(Duration.ZERO)
                .build();
    }

    public void attachRefreshCookie(HttpServletResponse response, String rawRefreshToken) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildRefreshCookie(rawRefreshToken).toString());
    }

    public void clearRefreshCookie(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildClearCookie().toString());
    }

    public Optional<String> extractRefreshToken(HttpServletRequest request) {
        if (request == null || request.getCookies() == null) {
            return Optional.empty();
        }
        for (Cookie cookie : request.getCookies()) {
            if (authSettings.cookieName().equals(cookie.getName())) {
                String value = cookie.getValue();
                if (value != null && !value.isBlank()) {
                    return Optional.of(value.trim());
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Defense-in-depth CSRF check for cookie-authenticated refresh calls: if an Origin header is sent by
     * the browser, it must match one of the configured allowed frontend origins.
     */
    public boolean isAllowedRefreshOrigin(HttpServletRequest request) {
        if (request == null) {
            return true;
        }
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null || origin.isBlank()) {
            return true;
        }
        String normalizedOrigin = AuthSettings.normalizeOrigin(origin);
        if (normalizedOrigin.isEmpty()) {
            return true;
        }
        return AuthSettings.normalizeAllowedOrigins(authSettings.allowedOrigins()).contains(normalizedOrigin);
    }

    public String describeAllowedOrigins() {
        return String.join(",", AuthSettings.normalizeAllowedOrigins(authSettings.allowedOrigins()));
    }
}
