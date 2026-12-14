package com.enterprise.tfx.auth.api;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.tfx.auth.application.AuthService;
import com.enterprise.tfx.auth.application.AuthTokenResult;
import com.enterprise.tfx.auth.application.DeskSummaryResponse;
import com.enterprise.tfx.auth.application.UserProfileResponse;
import com.enterprise.tfx.auth.application.UserSessionService;
import com.enterprise.tfx.auth.domain.AccountLockedException;
import com.enterprise.tfx.auth.domain.InvalidCredentialsException;
import com.enterprise.tfx.auth.domain.TokenReuseDetectedException;
import com.enterprise.tfx.auth.infrastructure.AuthProperties;
import com.enterprise.tfx.auth.infrastructure.AuthSecurityConfig;
import com.enterprise.tfx.auth.infrastructure.ClientMetadataSanitizer;
import com.enterprise.tfx.auth.infrastructure.JwtTokenService;
import com.enterprise.tfx.auth.infrastructure.RefreshTokenCookieHelper;
import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.api.GlobalExceptionHandler;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.enterprise.tfx.common.config.ClockConfig;
import com.enterprise.tfx.common.config.JacksonConfig;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.SecurityConfig;
import com.enterprise.tfx.common.security.SecurityContextCurrentUserProvider;
import com.enterprise.tfx.common.security.SessionStatusChecker;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AuthController.class)
@Import({
        AuthController.class,
        AuthControllerTest.TestPropsConfig.class,
        AuthSecurityConfig.class,
        RefreshTokenCookieHelper.class,
        ClientMetadataSanitizer.class,
        JwtTokenService.class,
        SecurityConfig.class,
        SecurityContextCurrentUserProvider.class,
        GlobalExceptionHandler.class,
        ProblemDetailFactory.class,
        TraceCorrelationFilter.class,
        ClockConfig.class,
        JacksonConfig.class
})
class AuthControllerTest {

    private static final String SAMPLE_TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String SAMPLE_TRACEPARENT = "00-" + SAMPLE_TRACE_ID + "-00f067aa0ba902b7-01";
    private static final UUID USER_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID DESK_ID = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID SESSION_ID = UUID.fromString("40000000-0000-4000-8000-000000000001");

    @EnableConfigurationProperties(AuthProperties.class)
    static class TestPropsConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserSessionService userSessionService;

    @MockitoBean
    private SessionStatusChecker sessionStatusChecker;

    @Test
    void loginSuccessReturnsAccessTokenProfileAndSecureHttpOnlyCookie() throws Exception {
        UserProfileResponse profile = sampleProfile();
        when(authService.login(eq("trader_hcm01"), eq("Synthetic#2026Login!"), any()))
                .thenReturn(new AuthTokenResult("jwt-access-token", 900L, "opaque-refresh-token", profile));

        mockMvc.perform(post("/api/v1/auth/login")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"trader_hcm01\",\"password\":\"Synthetic#2026Login!\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString("tfx_rt=opaque-refresh-token"),
                        containsString("HttpOnly"),
                        containsString("Secure"),
                        containsString("SameSite=Strict"),
                        containsString("Path=/api/v1/auth")
                )))
                .andExpect(jsonPath("$.accessToken").value("jwt-access-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(900))
                .andExpect(jsonPath("$.user.username").value("trader_hcm01"))
                .andExpect(jsonPath("$.user.roles[0]").value("FO_TRADER"))
                .andExpect(jsonPath("$.user.desks[0].code").value("FX_HCM"));
    }

    @Test
    void loginValidationFailureReturns400Rfc7807WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ab\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID))
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void loginInvalidCredentialsReturns401AndLockedReturns423Rfc7807() throws Exception {
        when(authService.login(eq("trader_hcm01"), eq("wrong"), any()))
                .thenThrow(new InvalidCredentialsException("Invalid username or password."));

        mockMvc.perform(post("/api/v1/auth/login")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"trader_hcm01\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTH_INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID));

        when(authService.login(eq("locked_user"), eq("wrong"), any()))
                .thenThrow(new AccountLockedException("Account is temporarily locked."));

        mockMvc.perform(post("/api/v1/auth/login")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"locked_user\",\"password\":\"wrong\"}"))
                .andExpect(status().isLocked())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTH_ACCOUNT_LOCKED"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID));
    }

    @Test
    void meEndpointRequiresValidActiveJwtAndBlocksUnauthenticatedOrRevokedSession() throws Exception {
        // 1. Unauthenticated access -> 401 RFC 7807
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTH_INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID));

        // 2. Valid RS256 token + active session -> 200 OK
        String validJwt = issueSampleJwt();
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);
        when(userSessionService.getCurrentUserProfile(any())).thenReturn(sampleProfile());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("trader_hcm01"))
                .andExpect(jsonPath("$.desks[0].code").value("FX_HCM"));

        // 3. Revoked session -> 401 AUTH_TOKEN_EXPIRED
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(false);
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTH_TOKEN_EXPIRED"));
    }

    @Test
    void refreshRotatesCookieAndClearsCookieOnReuseDetectionOrDisallowedOrigin() throws Exception {
        when(authService.refresh(eq("r1-token"), any()))
                .thenReturn(new AuthTokenResult("jwt-new", 900L, "r2-token", sampleProfile()));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .cookie(new Cookie("tfx_rt", "r1-token")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("tfx_rt=r2-token")))
                .andExpect(jsonPath("$.accessToken").value("jwt-new"));

        when(authService.refresh(eq("reused-token"), any()))
                .thenThrow(new TokenReuseDetectedException("Refresh token reuse detected."));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .cookie(new Cookie("tfx_rt", "reused-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
                .andExpect(jsonPath("$.errorCode").value("AUTH_TOKEN_REUSE_DETECTED"));

        // Disallowed browser Origin is blocked at the Spring Security CORS boundary (403)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "https://untrusted.example")
                        .cookie(new Cookie("tfx_rt", "r2-token")))
                .andExpect(status().isForbidden());

        // Missing refresh cookie -> 401 AUTH_TOKEN_EXPIRED
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTH_TOKEN_EXPIRED"));
    }

    @Test
    void logoutClearsCookieAndRevokeForeignSessionReturns403AndCorsAllowsReactOrigin() throws Exception {
        String validJwt = issueSampleJwt();
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt)
                        .cookie(new Cookie("tfx_rt", "active-rt")))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
        verify(authService).logout(any(), eq("active-rt"), any());

        UUID foreignSessionId = UUID.randomUUID();
        when(userSessionService.revokeSession(any(), eq(foreignSessionId), any()))
                .thenThrow(new ForbiddenScopeException("You are not permitted to revoke another user's session."));

        mockMvc.perform(delete("/api/v1/auth/sessions/" + foreignSessionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_DESK_SCOPE"));

        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    @Test
    void mustChangePasswordTokenBlocksSessionsEndpointWith403AndAllowsChangePasswordAndMe() throws Exception {
        AuthenticatedUser forcedChangePrincipal = new AuthenticatedUser(
                USER_ID,
                "trader_hcm01",
                Set.of("FO_TRADER"),
                Set.of("FX_DEAL_READ"),
                Set.of(DESK_ID),
                SESSION_ID,
                true
        );
        String restrictedJwt = jwtTokenService.issueAccessToken(forcedChangePrincipal, SESSION_ID);
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);
        when(userSessionService.getCurrentUserProfile(any())).thenReturn(sampleProfile());

        // Non-allowlisted endpoint is blocked with 403 AUTH_PASSWORD_CHANGE_REQUIRED
        mockMvc.perform(get("/api/v1/auth/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restrictedJwt)
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTH_PASSWORD_CHANGE_REQUIRED"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID));

        // Allowlisted /me succeeds
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restrictedJwt))
                .andExpect(status().isOk());

        // Allowlisted /change-password succeeds and clears refresh cookie
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restrictedJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Temp#2026Pass!\",\"newPassword\":\"NewStrong#2026Pass!\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
        verify(authService).changePassword(any(), eq("Temp#2026Pass!"), eq("NewStrong#2026Pass!"), any());
    }

    private String issueSampleJwt() {
        AuthenticatedUser principal = new AuthenticatedUser(
                USER_ID,
                "trader_hcm01",
                Set.of("FO_TRADER"),
                Set.of("FX_DEAL_CREATE", "FX_DEAL_READ"),
                Set.of(DESK_ID),
                SESSION_ID
        );
        return jwtTokenService.issueAccessToken(principal, SESSION_ID);
    }

    private UserProfileResponse sampleProfile() {
        return new UserProfileResponse(
                USER_ID,
                "trader_hcm01",
                "Nguyen Minh An (Synthetic)",
                List.of("FO_TRADER"),
                List.of("FX_DEAL_CREATE", "FX_DEAL_READ", "REF_DATA_READ"),
                List.of(new DeskSummaryResponse(DESK_ID, "FX_HCM", "Ho Chi Minh FX Spot Desk"))
        );
    }
}
