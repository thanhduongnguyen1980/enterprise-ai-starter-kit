package com.enterprise.tfx.auth.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.tfx.auth.application.PermissionResponse;
import com.enterprise.tfx.auth.application.RoleDetailResponse;
import com.enterprise.tfx.auth.application.RoleManagementService;
import com.enterprise.tfx.auth.application.RoleQueryService;
import com.enterprise.tfx.auth.application.RoleSummaryResponse;
import com.enterprise.tfx.auth.application.UpdateRolePermissionsResponse;
import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.RoleManagementErrorCode;
import com.enterprise.tfx.auth.domain.RoleManagementException;
import com.enterprise.tfx.auth.infrastructure.AuthProperties;
import com.enterprise.tfx.auth.infrastructure.AuthSecurityConfig;
import com.enterprise.tfx.auth.infrastructure.JwtTokenService;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.GlobalExceptionHandler;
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

@WebMvcTest(controllers = RoleManagementController.class)
@Import({
        RoleManagementController.class,
        RoleManagementControllerTest.TestPropsConfig.class,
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
class RoleManagementControllerTest {

    private static final UUID ADMIN_ID = UUID.fromString("30000000-0000-4000-8000-000000000009");
    private static final UUID AUDITOR_ID = UUID.fromString("30000000-0000-4000-8000-000000000008");
    private static final UUID TRADER_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID SESSION_ID = UUID.fromString("40000000-0000-4000-8000-000000000098");
    private static final UUID ROLE_ID = UUID.fromString("10000000-0000-4000-8000-000000000099");
    private static final Instant NOW = Instant.parse("2026-12-16T04:00:00Z");

    @EnableConfigurationProperties(AuthProperties.class)
    static class TestPropsConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private RoleQueryService roleQueryService;

    @MockitoBean
    private RoleManagementService roleManagementService;

    @MockitoBean
    private SessionStatusChecker sessionStatusChecker;

    @Test
    void enforcesDenyByDefaultAndAuditorReadOnlyAccess() throws Exception {
        mockMvc.perform(get("/api/v1/roles"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);
        String traderJwt = issueJwt(TRADER_ID, "trader_hcm01", "FO_TRADER");
        mockMvc.perform(get("/api/v1/roles").header(HttpHeaders.AUTHORIZATION, "Bearer " + traderJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        String auditorJwt = issueJwt(AUDITOR_ID, "auditor01", "AUDITOR");
        when(roleQueryService.listPermissions(any(), eq(false))).thenReturn(List.of(
                new PermissionResponse(UUID.randomUUID(), "USER_READ", "USER", "READ", "GLOBAL", "Read users", false, true)
        ));
        when(roleQueryService.listRoles(any(), eq(null))).thenReturn(List.of(
                new RoleSummaryResponse(ROLE_ID, "HELPDESK_OPS", "Helpdesk", null, false, "CUSTOM", "ACTIVE", 0L, 0L, List.of())
        ));

        mockMvc.perform(get("/api/v1/permissions").header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("USER_READ"));

        mockMvc.perform(get("/api/v1/roles").header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("HELPDESK_OPS"));

        mockMvc.perform(post("/api/v1/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"NEW_ROLE\",\"name\":\"New Role\",\"reason\":\"Attempt write\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));
    }

    @Test
    void systemAdminCanCreateUpdatePermissionsDeleteAndReceivesRfc7807OnSodError() throws Exception {
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);
        String adminJwt = issueJwt(ADMIN_ID, "admin01", "SYSTEM_ADMIN");

        RoleDetailResponse detail = new RoleDetailResponse(
                ROLE_ID, "HELPDESK_OPS", "Helpdesk", "Password resets", false,
                "CUSTOM", "ACTIVE", 0L, 0L, 0L, List.of(), NOW, NOW
        );
        when(roleManagementService.createRole(any(), eq("HELPDESK_OPS"), any(), any(), any(), any()))
                .thenReturn(detail);

        mockMvc.perform(post("/api/v1/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"HELPDESK_OPS\",\"name\":\"Helpdesk\",\"description\":\"Password resets\",\"reason\":\"Ticket #501\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/roles/" + ROLE_ID))
                .andExpect(jsonPath("$.code").value("HELPDESK_OPS"));

        when(roleManagementService.updateRolePermissions(any(), eq(ROLE_ID), any(), any(), eq(0L), any()))
                .thenReturn(new UpdateRolePermissionsResponse(detail, 2L, 3L));

        mockMvc.perform(put("/api/v1/roles/" + ROLE_ID + "/permissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionCodes\":[\"USER_READ\",\"USER_PASSWORD_RESET\"],\"reason\":\"Ticket #502\",\"expectedVersion\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revokedSessionsCount").value(3));

        when(roleManagementService.updateRolePermissions(any(), eq(ROLE_ID), any(), any(), eq(1L), any()))
                .thenThrow(new RoleManagementException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                        "SOD-01 violation"
                ));

        mockMvc.perform(put("/api/v1/roles/" + ROLE_ID + "/permissions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionCodes\":[\"FX_DEAL_CREATE\",\"FX_DEAL_APPROVE\"],\"reason\":\"Invalid\",\"expectedVersion\":1}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("PERMISSION_SOD_VIOLATION"));

        mockMvc.perform(delete("/api/v1/roles/" + ROLE_ID + "?expectedVersion=1&reason=Retire+unused+role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isNoContent());
    }

    private String issueJwt(UUID userId, String username, String roleCode) {
        AuthenticatedUser user = new AuthenticatedUser(
                userId,
                username,
                Set.of(roleCode),
                RoleAuthorityRegistry.resolveAuthorities(roleCode),
                Set.of(),
                SESSION_ID
        );
        return jwtTokenService.issueAccessToken(user, SESSION_ID);
    }
}
