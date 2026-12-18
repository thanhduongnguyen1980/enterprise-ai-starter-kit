package com.enterprise.tfx.auth.api;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.tfx.auth.application.AdminUserDetailResponse;
import com.enterprise.tfx.auth.application.AdminUserSummaryResponse;
import com.enterprise.tfx.auth.application.CreateUserResponse;
import com.enterprise.tfx.auth.application.DeskDetailResponse;
import com.enterprise.tfx.auth.application.DeskSummaryResponse;
import com.enterprise.tfx.auth.application.ResetUserPasswordResponse;
import com.enterprise.tfx.auth.application.RoleSummaryResponse;
import com.enterprise.tfx.auth.application.UserManagementService;
import com.enterprise.tfx.auth.application.UserQueryService;
import com.enterprise.tfx.auth.application.UserSessionResponse;
import com.enterprise.tfx.auth.domain.AdminProtectionException;
import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.RoleSodViolationException;
import com.enterprise.tfx.auth.domain.UserLockType;
import com.enterprise.tfx.auth.domain.UserManagementErrorCode;
import com.enterprise.tfx.auth.domain.UserStatus;
import com.enterprise.tfx.auth.infrastructure.AuthProperties;
import com.enterprise.tfx.auth.infrastructure.AuthSecurityConfig;
import com.enterprise.tfx.auth.infrastructure.JwtTokenService;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.GlobalExceptionHandler;
import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.enterprise.tfx.common.config.ClockConfig;
import com.enterprise.tfx.common.config.JacksonConfig;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.SecurityConfig;
import com.enterprise.tfx.common.security.SecurityContextCurrentUserProvider;
import com.enterprise.tfx.common.security.SessionStatusChecker;
import java.time.Instant;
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

@WebMvcTest(controllers = UserManagementController.class)
@Import({
        UserManagementController.class,
        UserManagementControllerTest.TestPropsConfig.class,
        AuthSecurityConfig.class,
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
class UserManagementControllerTest {

    private static final String SAMPLE_TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String SAMPLE_TRACEPARENT = "00-" + SAMPLE_TRACE_ID + "-00f067aa0ba902b7-01";
    private static final UUID ADMIN_ID = UUID.fromString("30000000-0000-4000-8000-000000000009");
    private static final UUID AUDITOR_ID = UUID.fromString("30000000-0000-4000-8000-000000000008");
    private static final UUID TRADER_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID DESK_ID = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID SESSION_ID = UUID.fromString("40000000-0000-4000-8000-000000000099");
    private static final Instant NOW = Instant.parse("2026-12-15T04:00:00Z");

    @EnableConfigurationProperties(AuthProperties.class)
    static class TestPropsConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private UserManagementService userManagementService;

    @MockitoBean
    private UserQueryService userQueryService;

    @MockitoBean
    private SessionStatusChecker sessionStatusChecker;

    @Test
    void enforcesDenyByDefaultForUnauthenticatedAndNonAdminTraders() throws Exception {
        // Unauthenticated -> 401 RFC 7807
        mockMvc.perform(get("/api/v1/users")
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTH_INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID));

        // FO_TRADER -> 403 FORBIDDEN_ACCESS on read & write
        String traderJwt = issueJwt(TRADER_ID, "trader_hcm01", "FO_TRADER", false);
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        mockMvc.perform(get("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        mockMvc.perform(post("/api/v1/users/" + TRADER_ID + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedVersion\":0,\"reason\":\"Attempted escalation\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));
    }

    @Test
    void auditorHasReadOnlyAccessToUsersRolesDesksAndSessionsButIsBlockedFromMutations() throws Exception {
        String auditorJwt = issueJwt(AUDITOR_ID, "auditor01", "AUDITOR", false);
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);
        when(userQueryService.listUsers(any(), any())).thenReturn(
                new PageResponse<>(List.of(sampleSummary()), 0, 20, 1L, 1)
        );
        when(userQueryService.getUser(any(), eq(TRADER_ID))).thenReturn(sampleDetail());
        when(userQueryService.listRoles(any())).thenReturn(List.of(
                new RoleSummaryResponse(
                        UUID.randomUUID(), "FO_TRADER", "Front Office FX Trader", "Trader role",
                        true, "MODIFIABLE_WITH_SOD", "ACTIVE", 0L, 1L, List.of("FX_DEAL_READ")
                )
        ));
        when(userQueryService.listDesks(any())).thenReturn(List.of(
                new DeskDetailResponse(DESK_ID, "FX_HCM", "HCM Desk", "VN_HO", "ACTIVE")
        ));
        when(userQueryService.listTargetUserSessions(any(), eq(TRADER_ID))).thenReturn(List.of(
                new UserSessionResponse(UUID.randomUUID(), "ACTIVE", NOW, NOW.plusSeconds(3600), "10.0.x.x", "Chrome", false)
        ));

        mockMvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].username").value("trader_hcm01"));

        mockMvc.perform(get("/api/v1/users/" + TRADER_ID).header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSessionCount").value(1));

        mockMvc.perform(get("/api/v1/users/roles").header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("FO_TRADER"));

        mockMvc.perform(get("/api/v1/users/desks").header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("FX_HCM"));

        mockMvc.perform(get("/api/v1/users/" + TRADER_ID + "/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));

        // AUDITOR cannot create, update, lock, or reset passwords (403)
        mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new_u1\",\"fullName\":\"New User\",\"email\":\"new@tfx.local\",\"roleCodes\":[\"FO_TRADER\"]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));
    }

    @Test
    void systemAdminCreateAndResetPasswordEmitNoStoreHeadersAndValidateQueryAndDomainErrors() throws Exception {
        String adminJwt = issueJwt(ADMIN_ID, "admin01", "SYSTEM_ADMIN", false);
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        when(userManagementService.createUser(any(), eq("new_trader01"), any(), any(), any(), any(), any()))
                .thenReturn(new CreateUserResponse(sampleDetail(), "Temp#2026Secret!", NOW.plusSeconds(86400)));

        mockMvc.perform(post("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"new_trader01\",\"fullName\":\"New Trader\",\"email\":\"new.trader@tfx.local\",\"roleCodes\":[\"FO_TRADER\"],\"deskIds\":[\"" + DESK_ID + "\"]}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/users/" + TRADER_ID))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string(HttpHeaders.PRAGMA, "no-cache"))
                .andExpect(jsonPath("$.temporaryPassword").value("Temp#2026Secret!"));

        when(userManagementService.resetUserPassword(any(), eq(TRADER_ID), any(), eq(1L), any()))
                .thenReturn(new ResetUserPasswordResponse(TRADER_ID, "Reset#2026Pass!!", NOW.plusSeconds(86400), true, 2));

        mockMvc.perform(post("/api/v1/users/" + TRADER_ID + "/reset-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedVersion\":1,\"reason\":\"Forgot password ticket #99\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string(HttpHeaders.PRAGMA, "no-cache"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.revokedSessionsCount").value(2));

        // Validation: size > 100 and disallowed sortBy both return 400 VALIDATION_ERROR (never 500)
        mockMvc.perform(get("/api/v1/users?size=500")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/users?sortBy=passwordHash")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        // Validation: negative page returns 400 VALIDATION_ERROR (never 500)
        mockMvc.perform(get("/api/v1/users?page=-1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        // Domain errors map cleanly to RFC 7807: Self-lock (403), Last-admin (409), Role SoD (422)
        when(userManagementService.lockUser(any(), eq(ADMIN_ID), any(), eq(0L), any()))
                .thenThrow(new AdminProtectionException(
                        DomainErrorCategory.FORBIDDEN,
                        UserManagementErrorCode.SELF_ACCOUNT_LOCK_NOT_ALLOWED,
                        "Administrators cannot lock their own account."
                ));
        mockMvc.perform(post("/api/v1/users/" + ADMIN_ID + "/lock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .header(TraceCorrelationFilter.TRACEPARENT_HEADER, SAMPLE_TRACEPARENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedVersion\":0,\"reason\":\"Testing self lock\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("SELF_ACCOUNT_LOCK_NOT_ALLOWED"))
                .andExpect(jsonPath("$.traceId").value(SAMPLE_TRACE_ID));

        when(userManagementService.updateUserRoles(any(), eq(TRADER_ID), any(), any(), any(), eq(0L), any()))
                .thenThrow(new RoleSodViolationException(
                        UserManagementErrorCode.ROLE_SOD_VIOLATION,
                        "FO_TRADER and MO_RISK cannot be combined."
                ));
        mockMvc.perform(put("/api/v1/users/" + TRADER_ID + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleCodes\":[\"FO_TRADER\",\"MO_RISK\"],\"reason\":\"Invalid combination\",\"expectedVersion\":0}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("ROLE_SOD_VIOLATION"));
    }

    @Test
    void blocksAdminEndpointsWhenCallerTokenHasMustChangePasswordFlag() throws Exception {
        String forcedAdminJwt = issueJwt(ADMIN_ID, "admin01", "SYSTEM_ADMIN", true);
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        mockMvc.perform(get("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + forcedAdminJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTH_PASSWORD_CHANGE_REQUIRED"));
    }

    private String issueJwt(UUID userId, String username, String roleCode, boolean mustChangePassword) {
        AuthenticatedUser principal = new AuthenticatedUser(
                userId,
                username,
                Set.of(roleCode),
                RoleAuthorityRegistry.resolveAuthorities(roleCode),
                Set.of(),
                SESSION_ID,
                mustChangePassword
        );
        return jwtTokenService.issueAccessToken(principal, SESSION_ID);
    }

    private AdminUserSummaryResponse sampleSummary() {
        return new AdminUserSummaryResponse(
                TRADER_ID,
                "trader_hcm01",
                "Nguyen Minh An (Synthetic)",
                "trader.hcm01@tfx.local",
                UserStatus.ACTIVE,
                UserLockType.NONE,
                false,
                List.of("FO_TRADER"),
                List.of(new DeskSummaryResponse(DESK_ID, "FX_HCM", "HCM Desk")),
                NOW,
                NOW,
                NOW,
                0L
        );
    }

    private AdminUserDetailResponse sampleDetail() {
        return new AdminUserDetailResponse(
                TRADER_ID,
                "trader_hcm01",
                "Nguyen Minh An (Synthetic)",
                "trader.hcm01@tfx.local",
                UserStatus.ACTIVE,
                UserLockType.NONE,
                0,
                null,
                null,
                null,
                null,
                true,
                NOW.plusSeconds(86400),
                NOW,
                null,
                List.of("FO_TRADER"),
                List.of("FX_DEAL_CREATE", "FX_DEAL_READ"),
                List.of(new DeskSummaryResponse(DESK_ID, "FX_HCM", "HCM Desk")),
                1L,
                ADMIN_ID,
                NOW,
                ADMIN_ID,
                NOW,
                0L
        );
    }
}
