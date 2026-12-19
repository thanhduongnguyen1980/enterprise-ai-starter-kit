package com.enterprise.tfx.fxdeal.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.enterprise.tfx.common.api.GlobalExceptionHandler;
import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.enterprise.tfx.common.config.ClockConfig;
import com.enterprise.tfx.common.config.JacksonConfig;
import com.enterprise.tfx.common.idempotency.IdempotencyConflictException;
import com.enterprise.tfx.common.idempotency.IdempotencyExecutionResult;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.SecurityConfig;
import com.enterprise.tfx.common.security.SecurityContextCurrentUserProvider;
import com.enterprise.tfx.common.security.SessionStatusChecker;
import com.enterprise.tfx.common.security.StubJwtTokenVerifier;
import com.enterprise.tfx.fxdeal.application.FxDealCommandService;
import com.enterprise.tfx.fxdeal.application.FxDealDetailResponse;
import com.enterprise.tfx.fxdeal.application.FxDealQueryService;
import com.enterprise.tfx.fxdeal.application.FxDealSummaryResponse;
import com.enterprise.tfx.fxdeal.application.PendingApprovalSummaryResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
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

@WebMvcTest(controllers = FxDealController.class)
@Import({
        FxDealController.class,
        StubJwtTokenVerifier.class,
        SecurityConfig.class,
        SecurityContextCurrentUserProvider.class,
        GlobalExceptionHandler.class,
        ProblemDetailFactory.class,
        TraceCorrelationFilter.class,
        ClockConfig.class,
        JacksonConfig.class
})
class FxDealControllerTest {

    private static final UUID SESSION_ID = UUID.fromString("40000000-0000-4000-8000-000000000066");
    private static final UUID DESK_HCM = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID DEAL_ID = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID BOOK_ID = UUID.fromString("60000000-0000-4000-8000-000000000001");
    private static final UUID CPTY_ID = UUID.fromString("70000000-0000-4000-8000-000000000001");
    private static final Instant NOW = Instant.parse("2026-12-17T03:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StubJwtTokenVerifier tokenVerifier;

    @MockitoBean
    private FxDealCommandService commandService;

    @MockitoBean
    private FxDealQueryService queryService;

    @MockitoBean
    private SessionStatusChecker sessionStatusChecker;

    @BeforeEach
    void reset() {
        tokenVerifier.clear();
    }

    @Test
    void enforcesAuthnRbacIdempotencyHeadersAndRfc7807Errors() throws Exception {
        mockMvc.perform(get("/api/v1/fx-deals"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        String adminToken = registerToken("admin-fx", "SYSTEM_ADMIN", Set.of("USER_READ", "BOOK_STP_UPDATE"), Set.of());
        String traderToken = registerToken("trader-fx", "FO_TRADER", Set.of("FX_DEAL_READ", "FX_DEAL_CREATE", "FX_DEAL_SUBMIT"), Set.of(DESK_HCM));

        // SYSTEM_ADMIN has zero FX_DEAL_* authorities -> 403
        mockMvc.perform(get("/api/v1/fx-deals").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        // Trader blotter search -> 200
        FxDealSummaryResponse summary = new FxDealSummaryResponse(
                DEAL_ID, "FXS-20261217-000001", "FX_SPOT", 0L, "DRAFT", "MAKER_CHECKER", "NOT_CHECKED",
                "NOT_INITIATED", "NOT_GENERATED", "FX_HCM", "HCM_SPOT_01", "CPTY_VCB", "USD/VND",
                "BUY", "USD", "VND", new BigDecimal("1000000.00"), new BigDecimal("25000.000000"), new BigDecimal("25000000000"),
                LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 21), UUID.randomUUID(), NOW
        );
        when(queryService.searchDeals(any(), any(), eq(0), eq(20)))
                .thenReturn(new PageResponse<>(List.of(summary), 0, 20, 1L, 1));

        mockMvc.perform(get("/api/v1/fx-deals").header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].dealRef").value("FXS-20261217-000001"))
                .andExpect(jsonPath("$.items[0].baseAmount").isString())
                .andExpect(jsonPath("$.items[0].baseAmount").value("1000000.00"))
                .andExpect(jsonPath("$.items[0].dealRate").value("25000.000000"));

        // Missing Idempotency-Key -> 400 VALIDATION_ERROR
        String validCreateJson = """
                {
                  "bookId": "%s",
                  "counterpartyId": "%s",
                  "currencyPair": "USD/VND",
                  "direction": "BUY",
                  "baseAmount": "1000000.00",
                  "dealRate": "25000.000000",
                  "valueDate": "2026-12-21"
                }
                """.formatted(BOOK_ID, CPTY_ID);

        mockMvc.perform(post("/api/v1/fx-deals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        // Replayed creation -> 201 + Location + Idempotency-Replayed: true
        FxDealDetailResponse detail = new FxDealDetailResponse(
                DEAL_ID, "FXS-20261217-000001", "FX_SPOT", 0L, 1, "DRAFT", "MAKER_CHECKER", "NOT_CHECKED",
                "NOT_INITIATED", "NOT_GENERATED", "FX_HCM", "HCM_SPOT_01", "CPTY_VCB", "USD/VND",
                "BUY", "USD", "VND", new BigDecimal("1000000.00"), new BigDecimal("25000.000000"), new BigDecimal("25000000000"), new BigDecimal("25400.000000"),
                LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 21), null,
                UUID.randomUUID(), NOW, null, null, null, null, null, null, null,
                UUID.randomUUID(), NOW,
                List.of(), List.of(), List.of()
        );
        when(commandService.createDeal(any(), eq("11111111-2222-4333-8444-555555555555"), any()))
                .thenReturn(IdempotencyExecutionResult.replayed(201, detail, "/api/v1/fx-deals/" + DEAL_ID));

        mockMvc.perform(post("/api/v1/fx-deals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken)
                        .header(FxDealController.IDEMPOTENCY_KEY_HEADER, "11111111-2222-4333-8444-555555555555")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/fx-deals/" + DEAL_ID))
                .andExpect(header().string(FxDealController.IDEMPOTENCY_REPLAYED_HEADER, "true"))
                .andExpect(jsonPath("$.dealRef").value("FXS-20261217-000001"));

        // Idempotency hash mismatch -> 409 IDEMPOTENCY_CONFLICT
        when(commandService.createDeal(any(), eq("conflict-key-123456"), any()))
                .thenThrow(new IdempotencyConflictException("Payload mismatch"));

        mockMvc.perform(post("/api/v1/fx-deals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken)
                        .header(FxDealController.IDEMPOTENCY_KEY_HEADER, "conflict-key-123456")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_CONFLICT"));

        // Trader cannot approve -> 403 FORBIDDEN_ACCESS
        mockMvc.perform(post("/api/v1/fx-deals/" + DEAL_ID + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken)
                        .header(FxDealController.IDEMPOTENCY_KEY_HEADER, "approve-key-123456")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedVersion\":0}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));
    }

    @Test
    void enforcesAuthzAndValidationForPendingApprovalsEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/fx-deals/pending-approvals"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        String traderToken = registerToken("trader-pa", "FO_TRADER", Set.of("FX_DEAL_READ", "FX_DEAL_CREATE"), Set.of(DESK_HCM));
        String supervisorToken = registerToken("sup-pa", "FO_SUPERVISOR", Set.of("FX_DEAL_READ", "FX_DEAL_APPROVE"), Set.of(DESK_HCM));
        String customCheckerToken = registerToken("custom-pa", "DESK_CHECKER", Set.of("FX_DEAL_APPROVE"), Set.of(DESK_HCM));

        mockMvc.perform(get("/api/v1/fx-deals/pending-approvals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        FxDealSummaryResponse summary = new FxDealSummaryResponse(
                DEAL_ID, "FXS-20261220-000042", "FX_SPOT", 1L, "PENDING_APPROVAL", "MAKER_CHECKER", "RESERVED",
                "NOT_INITIATED", "NOT_GENERATED", "FX_HCM", "HCM_SPOT_01", "CPTY_VCB", "USD/VND",
                "BUY", "USD", "VND", new BigDecimal("250000.00"), new BigDecimal("25400.000000"), new BigDecimal("6350000000"),
                LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22), UUID.randomUUID(), NOW
        );
        when(queryService.getPendingApprovals(any(), eq(5)))
                .thenReturn(new PendingApprovalSummaryResponse(12L, List.of(summary)));

        mockMvc.perform(get("/api/v1/fx-deals/pending-approvals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supervisorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingCount").value(12))
                .andExpect(jsonPath("$.items[0].dealRef").value("FXS-20261220-000042"))
                .andExpect(jsonPath("$.items[0].baseAmount").isString())
                .andExpect(jsonPath("$.items[0].baseAmount").value("250000.00"));

        // Any custom role holding FX_DEAL_APPROVE also receives 200 (multi-role 4-eyes support)
        mockMvc.perform(get("/api/v1/fx-deals/pending-approvals")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customCheckerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingCount").value(12));

        mockMvc.perform(get("/api/v1/fx-deals/pending-approvals?limit=21")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supervisorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/fx-deals/pending-approvals?limit=0")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + supervisorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    private String registerToken(String token, String role, Set<String> authorities, Set<UUID> deskIds) {
        return tokenVerifier.register(token, new AuthenticatedUser(
                UUID.randomUUID(),
                role.toLowerCase() + "01",
                Set.of(role),
                authorities,
                deskIds,
                SESSION_ID
        ));
    }
}
