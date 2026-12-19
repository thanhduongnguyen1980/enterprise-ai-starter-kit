package com.enterprise.tfx.limit.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.enterprise.tfx.common.security.SecurityContextCurrentUserProvider;
import com.enterprise.tfx.common.security.SessionStatusChecker;
import com.enterprise.tfx.common.security.StubJwtTokenVerifier;
import com.enterprise.tfx.limit.application.CounterpartyLimitCommandService;
import com.enterprise.tfx.limit.application.CounterpartyLimitQueryService;
import com.enterprise.tfx.limit.application.CounterpartyLimitResponse;
import com.enterprise.tfx.limit.application.LimitBreachEventResponse;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity.LimitStatus;
import com.enterprise.tfx.limit.domain.LimitBreachEventEntity.BreachType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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

@WebMvcTest(controllers = CounterpartyLimitController.class)
@Import({
        CounterpartyLimitController.class,
        StubJwtTokenVerifier.class,
        SecurityConfig.class,
        SecurityContextCurrentUserProvider.class,
        GlobalExceptionHandler.class,
        ProblemDetailFactory.class,
        TraceCorrelationFilter.class,
        ClockConfig.class,
        JacksonConfig.class
})
class CounterpartyLimitControllerTest {

    private static final UUID SESSION_ID = UUID.fromString("40000000-0000-4000-8000-000000000088");
    private static final UUID LIMIT_ID = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID CPTY_ID = UUID.fromString("70000000-0000-4000-8000-000000000001");
    private static final Instant NOW = Instant.parse("2026-12-19T03:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StubJwtTokenVerifier tokenVerifier;

    @MockitoBean
    private SessionStatusChecker sessionStatusChecker;

    @MockitoBean
    private CounterpartyLimitQueryService queryService;

    @MockitoBean
    private CounterpartyLimitCommandService commandService;

    @BeforeEach
    void setUp() {
        tokenVerifier.clear();
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);
    }

    @Test
    void listLimitsSerializesBigDecimalAsPlainStrings() throws Exception {
        tokenVerifier.register("reader-token", userWithAuthorities("AUDITOR", Set.of("LIMIT_READ")));
        CounterpartyLimitResponse row = new CounterpartyLimitResponse(
                LIMIT_ID, CPTY_ID, "CPTY_VCB", "Vietcombank", 4, "VND",
                new BigDecimal("50000000000.0000"), new BigDecimal("80.00"), LimitStatus.ACTIVE,
                new BigDecimal("1000000000.0000"), new BigDecimal("500000000.0000"),
                new BigDecimal("48500000000.0000"), new BigDecimal("3.00"),
                1L, NOW, NOW
        );
        when(queryService.listLimits(eq(null), eq(null), eq(null), eq(0), eq(20)))
                .thenReturn(new PageResponse<>(List.of(row), 0, 20, 1L, 1));

        mockMvc.perform(get("/api/v1/limits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer reader-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].limitAmountVnd").isString())
                .andExpect(jsonPath("$.items[0].limitAmountVnd").value("50000000000.0000"))
                .andExpect(jsonPath("$.items[0].warningThresholdPct").isString())
                .andExpect(jsonPath("$.items[0].warningThresholdPct").value("80.00"))
                .andExpect(jsonPath("$.items[0].availableAmountVnd").isString())
                .andExpect(jsonPath("$.items[0].utilizationPct").value("3.00"));
    }

    @Test
    void createLimitRequiresLimitUpdateAuthorityAndValidatesBigDecimalBounds() throws Exception {
        tokenVerifier.register("reader-token", userWithAuthorities("AUDITOR", Set.of("LIMIT_READ")));
        String validBody = """
                {
                  "counterpartyId": "70000000-0000-4000-8000-000000000001",
                  "tier": 4,
                  "limitCurrency": "VND",
                  "limitAmountVnd": "25000000000.0000",
                  "warningThresholdPct": "80.00",
                  "reason": "Q4 limit setup"
                }
                """;

        mockMvc.perform(post("/api/v1/limits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer reader-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        tokenVerifier.register("risk-token", userWithAuthorities("MO_RISK", Set.of("LIMIT_READ", "LIMIT_UPDATE")));
        String invalidBody = """
                {
                  "counterpartyId": "70000000-0000-4000-8000-000000000001",
                  "tier": 4,
                  "limitCurrency": "VND",
                  "limitAmountVnd": "0",
                  "warningThresholdPct": "40.00",
                  "reason": "bad"
                }
                """;

        mockMvc.perform(post("/api/v1/limits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer risk-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void updateLimitAndListBreachEventsSucceedWithProperAuthorities() throws Exception {
        tokenVerifier.register("risk-token", userWithAuthorities("MO_RISK", Set.of("LIMIT_READ", "LIMIT_UPDATE")));
        CounterpartyLimitResponse updated = new CounterpartyLimitResponse(
                LIMIT_ID, CPTY_ID, "CPTY_VCB", "Vietcombank", 4, "VND",
                new BigDecimal("60000000000.0000"), new BigDecimal("85.00"), LimitStatus.ACTIVE,
                BigDecimal.ZERO.setScale(4), BigDecimal.ZERO.setScale(4),
                new BigDecimal("60000000000.0000"), BigDecimal.ZERO.setScale(2),
                2L, NOW, NOW
        );
        when(commandService.updateLimit(
                any(AuthenticatedUser.class), eq(LIMIT_ID),
                eq(new BigDecimal("60000000000.0000")), eq(new BigDecimal("85.00")),
                eq(LimitStatus.ACTIVE), eq(1L), eq("Annual credit review")
        )).thenReturn(updated);

        mockMvc.perform(patch("/api/v1/limits/{limitId}", LIMIT_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer risk-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "limitAmountVnd": "60000000000.0000",
                                  "warningThresholdPct": "85.00",
                                  "status": "ACTIVE",
                                  "expectedVersion": 1,
                                  "reason": "Annual credit review"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.limitAmountVnd").value("60000000000.0000"));

        LimitBreachEventResponse breach = new LimitBreachEventResponse(
                UUID.randomUUID(), CPTY_ID, "CPTY_VCB", "Vietcombank", UUID.randomUUID(),
                BreachType.EXCEEDED, new BigDecimal("20000000000.0000"),
                new BigDecimal("10000000000.0000"), new BigDecimal("40000000000.0000"),
                new BigDecimal("50000000000.0000"), null, null, NOW
        );
        when(queryService.listBreachEvents(eq(null), eq(BreachType.EXCEEDED), eq(0), eq(20)))
                .thenReturn(new PageResponse<>(List.of(breach), 0, 20, 1L, 1));

        mockMvc.perform(get("/api/v1/limits/breach-events?breachType=EXCEEDED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer risk-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].breachType").value("EXCEEDED"))
                .andExpect(jsonPath("$.items[0].requestedAmountVnd").isString());
    }

    private static AuthenticatedUser userWithAuthorities(String role, Set<String> authorities) {
        return new AuthenticatedUser(
                UUID.fromString("30000000-0000-4000-8000-000000000010"),
                "risk_mo01",
                Set.of(role),
                authorities,
                Set.of(),
                SESSION_ID
        );
    }
}
