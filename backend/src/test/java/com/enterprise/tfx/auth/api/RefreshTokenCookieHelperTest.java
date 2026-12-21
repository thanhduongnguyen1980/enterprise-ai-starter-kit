package com.enterprise.tfx.auth.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.enterprise.tfx.auth.domain.AuthSettings;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;

class RefreshTokenCookieHelperTest {

    @Test
    void normalizesCommaSeparatedSpacesTrailingSlashQuotesAndCase() {
        AuthSettings settings = fixedSettings(List.of(
                "http://localhost:5173, \"https://Enterprise-AI-Starter-Kit.vercel.app/\" "
        ));
        RefreshTokenCookieHelper helper = new RefreshTokenCookieHelper(settings);

        assertThat(helper.isAllowedRefreshOrigin(requestWithOrigin("https://enterprise-ai-starter-kit.vercel.app")))
                .isTrue();
        assertThat(helper.isAllowedRefreshOrigin(requestWithOrigin("https://enterprise-ai-starter-kit.vercel.app/")))
                .isTrue();
        assertThat(helper.isAllowedRefreshOrigin(requestWithOrigin("http://localhost:5173")))
                .isTrue();
        assertThat(helper.isAllowedRefreshOrigin(requestWithOrigin("https://evil.example.com")))
                .isFalse();
        assertThat(helper.isAllowedRefreshOrigin(
                requestWithOrigin("https://enterprise-ai-starter-kit.vercel.app.evil.com")
        )).isFalse();
    }

    @Test
    void allowsMissingOriginHeaderForNonBrowserClients() {
        RefreshTokenCookieHelper helper = new RefreshTokenCookieHelper(
                fixedSettings(List.of("https://enterprise-ai-starter-kit.vercel.app"))
        );
        assertThat(helper.isAllowedRefreshOrigin(new MockHttpServletRequest())).isTrue();
    }

    private static MockHttpServletRequest requestWithOrigin(String origin) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.ORIGIN, origin);
        return req;
    }

    private static AuthSettings fixedSettings(List<String> origins) {
        return new AuthSettings() {
            @Override
            public Duration accessTokenTtl() {
                return Duration.ofMinutes(15);
            }

            @Override
            public Duration refreshTokenTtl() {
                return Duration.ofHours(2);
            }

            @Override
            public Duration absoluteSessionTtl() {
                return Duration.ofHours(8);
            }

            @Override
            public int maxFailedLoginAttempts() {
                return 5;
            }

            @Override
            public Duration lockoutDuration() {
                return Duration.ofMinutes(15);
            }

            @Override
            public String cookieName() {
                return "tfx_rt";
            }

            @Override
            public boolean cookieSecure() {
                return true;
            }

            @Override
            public String cookieSameSite() {
                return "Strict";
            }

            @Override
            public String cookiePath() {
                return "/api/v1/auth";
            }

            @Override
            public List<String> allowedOrigins() {
                return origins;
            }
        };
    }
}
