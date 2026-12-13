package com.enterprise.tfx.auth.infrastructure;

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

    private final AuthProperties authProperties;

    public RefreshTokenCookieHelper(AuthProperties authProperties) {
        this.authProperties = authProperties;
    }

    public ResponseCookie buildRefreshCookie(String rawRefreshToken) {
        return ResponseCookie.from(authProperties.cookieName(), rawRefreshToken)
                .httpOnly(true)
                .secure(authProperties.cookieSecure())
                .sameSite(authProperties.cookieSameSite())
                .path(authProperties.cookiePath())
                .maxAge(authProperties.refreshTokenTtl())
                .build();
    }

    public ResponseCookie buildClearCookie() {
        return ResponseCookie.from(authProperties.cookieName(), "")
                .httpOnly(true)
                .secure(authProperties.cookieSecure())
                .sameSite(authProperties.cookieSameSite())
                .path(authProperties.cookiePath())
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
            if (authProperties.cookieName().equals(cookie.getName())) {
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
        return authProperties.allowedOrigins().contains(origin.trim());
    }
}
