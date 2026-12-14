package com.enterprise.tfx.audit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.infrastructure.AuthProperties;
import com.enterprise.tfx.auth.infrastructure.AuthSecurityConfig;
import com.enterprise.tfx.auth.infrastructure.JwtTokenService;
import com.enterprise.tfx.common.api.GlobalExceptionHandler;
import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.enterprise.tfx.common.config.ClockConfig;
import com.enterprise.tfx.common.config.JacksonConfig;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.SecurityConfig;
import com.enterprise.tfx.common.security.SessionStatusChecker;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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

@WebMvcTest(controllers = AuditQueryController.class)
@Import({
        AuditQueryController.class,
        AuditQueryControllerTest.TestPropsConfig.class,
        AuthSecurityConfig.class,
        JwtTokenService.class,
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        ProblemDetailFactory.class,
        TraceCorrelationFilter.class,
        ClockConfig.class,
        JacksonConfig.class
})
class AuditQueryControllerTest {

    private static final UUID SESSION_ID = UUID.fromString("40000000-0000-4000-8000-000000000088");
    private static final Instant NOW = Instant.parse("2026-12-15T04:00:00Z");

    @EnableConfigurationProperties(AuthProperties.class)
    static class TestPropsConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private AuditQueryService auditQueryService;

    @MockitoBean
    private SessionStatusChecker sessionStatusChecker;

    @Test
    void restrictsAuditQueryToAuditReadAndValidatesPaginationBounds() throws Exception {
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        String traderJwt = issueJwt("FO_TRADER");
        mockMvc.perform(get("/api/v1/audit-events?resourceType=USER")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderJwt))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        AuditEventResponse sampleEvent = new AuditEventResponse(
                UUID.randomUUID(),
                NOW,
                "30000000-0000-4000-8000-000000000009",
                "SYSTEM_ADMIN",
                "USER_LOCKED",
                "USER",
                "30000000-0000-4000-8000-000000000001",
                "SUCCESS",
                "trace-audit-01",
                Map.of("reason", "Security hold")
        );
        when(auditQueryService.searchAuditEvents(
                eq("USER"), eq("30000000-0000-4000-8000-000000000001"), any(), any(), any(), any(), eq(0), eq(20)
        )).thenReturn(new PageResponse<>(List.of(sampleEvent), 0, 20, 1L, 1));

        String adminJwt = issueJwt("SYSTEM_ADMIN");
        mockMvc.perform(get("/api/v1/audit-events?resourceType=USER&resourceId=30000000-0000-4000-8000-000000000001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").value("USER_LOCKED"))
                .andExpect(jsonPath("$.totalElements").value(1));

        String auditorJwt = issueJwt("AUDITOR");
        mockMvc.perform(get("/api/v1/audit-events?resourceType=USER&resourceId=30000000-0000-4000-8000-000000000001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").value("USER_LOCKED"));

        mockMvc.perform(get("/api/v1/audit-events?size=101")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    private String issueJwt(String roleCode) {
        AuthenticatedUser principal = new AuthenticatedUser(
                UUID.randomUUID(),
                roleCode.toLowerCase() + "01",
                Set.of(roleCode),
                RoleAuthorityRegistry.resolveAuthorities(roleCode),
                Set.of(),
                SESSION_ID
        );
        return jwtTokenService.issueAccessToken(principal, SESSION_ID);
    }
}
