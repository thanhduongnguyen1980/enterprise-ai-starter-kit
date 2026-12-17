package com.enterprise.tfx.audit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.tfx.common.api.GlobalExceptionHandler;
import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.enterprise.tfx.common.config.ClockConfig;
import com.enterprise.tfx.common.config.JacksonConfig;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.SecurityConfig;
import com.enterprise.tfx.common.security.SessionStatusChecker;
import com.enterprise.tfx.common.security.StubJwtTokenVerifier;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AuditQueryController.class)
@Import({
        AuditQueryController.class,
        StubJwtTokenVerifier.class,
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

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StubJwtTokenVerifier tokenVerifier;

    @MockitoBean
    private AuditQueryService auditQueryService;

    @MockitoBean
    private SessionStatusChecker sessionStatusChecker;

    @BeforeEach
    void resetTokens() {
        tokenVerifier.clear();
    }

    @Test
    void restrictsAuditQueryToAuditReadAndValidatesPaginationBounds() throws Exception {
        // 1. Unauthenticated -> 401 RFC 7807
        mockMvc.perform(get("/api/v1/audit-events?resourceType=USER"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTH_INVALID_CREDENTIALS"));

        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        // 2. Authenticated without AUDIT_READ -> 403 FORBIDDEN_ACCESS
        String traderToken = registerToken("trader-token", "FO_TRADER", Set.of("FX_DEAL_READ"));
        mockMvc.perform(get("/api/v1/audit-events?resourceType=USER")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken))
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

        // 3. SYSTEM_ADMIN and AUDITOR with AUDIT_READ -> 200 OK
        String adminToken = registerToken("admin-token", "SYSTEM_ADMIN", Set.of("AUDIT_READ", "USER_READ", "USER_ROLE_ASSIGN"));
        mockMvc.perform(get("/api/v1/audit-events?resourceType=USER&resourceId=30000000-0000-4000-8000-000000000001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").value("USER_LOCKED"))
                .andExpect(jsonPath("$.totalElements").value(1));

        String auditorToken = registerToken("auditor-token", "AUDITOR", Set.of("AUDIT_READ", "USER_READ"));
        mockMvc.perform(get("/api/v1/audit-events?resourceType=USER&resourceId=30000000-0000-4000-8000-000000000001")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").value("USER_LOCKED"));

        // 4. Pagination cap violation -> 400 VALIDATION_ERROR
        mockMvc.perform(get("/api/v1/audit-events?size=101")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        // 5. Negative page violation -> 400 VALIDATION_ERROR
        mockMvc.perform(get("/api/v1/audit-events?page=-1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        // 6. Revoked session -> 401 AUTH_TOKEN_EXPIRED via real JwtAuthenticationFilter
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(false);
        mockMvc.perform(get("/api/v1/audit-events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + auditorToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTH_TOKEN_EXPIRED"));
    }

    private String registerToken(String token, String roleCode, Set<String> authorities) {
        AuthenticatedUser principal = new AuthenticatedUser(
                UUID.randomUUID(),
                roleCode.toLowerCase() + "01",
                Set.of(roleCode),
                authorities,
                Set.of(),
                SESSION_ID
        );
        return tokenVerifier.register(token, principal);
    }
}
