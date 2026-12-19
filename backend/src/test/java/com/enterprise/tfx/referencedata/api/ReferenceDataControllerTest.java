package com.enterprise.tfx.referencedata.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.enterprise.tfx.common.security.SecurityContextCurrentUserProvider;
import com.enterprise.tfx.common.security.SessionStatusChecker;
import com.enterprise.tfx.common.security.StubJwtTokenVerifier;
import com.enterprise.tfx.referencedata.application.BookResponse;
import com.enterprise.tfx.referencedata.application.BookStpConfigService;
import com.enterprise.tfx.referencedata.application.CounterpartyResponse;
import com.enterprise.tfx.referencedata.application.CurrencyPairResponse;
import com.enterprise.tfx.referencedata.application.CurrencyResponse;
import com.enterprise.tfx.referencedata.application.HolidayResponse;
import com.enterprise.tfx.referencedata.application.ReferenceDataCommandService;
import com.enterprise.tfx.referencedata.application.ReferenceDataQueryService;
import com.enterprise.tfx.referencedata.application.SpotDateResponse;
import java.math.BigDecimal;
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

@WebMvcTest(controllers = ReferenceDataController.class)
@Import({
        ReferenceDataController.class,
        StubJwtTokenVerifier.class,
        SecurityConfig.class,
        SecurityContextCurrentUserProvider.class,
        GlobalExceptionHandler.class,
        ProblemDetailFactory.class,
        TraceCorrelationFilter.class,
        ClockConfig.class,
        JacksonConfig.class
})
class ReferenceDataControllerTest {

    private static final UUID SESSION_ID = UUID.fromString("40000000-0000-4000-8000-000000000077");
    private static final UUID DESK_HCM = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID BOOK_ID = UUID.fromString("60000000-0000-4000-8000-000000000001");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StubJwtTokenVerifier tokenVerifier;

    @MockitoBean
    private ReferenceDataQueryService queryService;

    @MockitoBean
    private ReferenceDataCommandService commandService;

    @MockitoBean
    private BookStpConfigService bookStpConfigService;

    @MockitoBean
    private SessionStatusChecker sessionStatusChecker;

    @BeforeEach
    void reset() {
        tokenVerifier.clear();
    }

    @Test
    void enforcesAuthnRbacAndReturnsReferenceDataAndSpotDate() throws Exception {
        mockMvc.perform(get("/api/v1/reference-data/books"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        String traderToken = registerToken("trader-ref", "FO_TRADER", Set.of("REF_DATA_READ", "FX_DEAL_READ"), Set.of(DESK_HCM));
        String adminToken = registerToken("admin-ref", "SYSTEM_ADMIN", Set.of("REF_DATA_READ", "BOOK_STP_UPDATE"), Set.of());

        when(queryService.listCurrencies(false)).thenReturn(List.of(
                new CurrencyResponse("USD", "US Dollar", 2, "US", "ACTIVE", 0L)
        ));
        when(queryService.listCurrencyPairs(false)).thenReturn(List.of(
                new CurrencyPairResponse(UUID.randomUUID(), "USD/VND", "USD", "VND", 2, 6, new BigDecimal("25400.000000"), 200, "ACTIVE", 0L)
        ));
        when(queryService.listCounterparties(null, 0, 20, false)).thenReturn(new PageResponse<>(
                List.of(new CounterpartyResponse(UUID.randomUUID(), "CPTY_VCB", "Vietcombank", "BFTVVNVX", "BANK", "AA", "ACTIVE", 0L)),
                0, 20, 1L, 1
        ));
        when(queryService.listAccessibleBooks(any())).thenReturn(List.of(
                new BookResponse(BOOK_ID, DESK_HCM, "FX_HCM", "HCM_SPOT_01", "HCM Spot", "VND", false, null, "ACTIVE", 0L)
        ));
        when(queryService.listHolidays("USD", 2026, false)).thenReturn(List.of(
                new HolidayResponse(UUID.randomUUID(), "USD", "US", LocalDate.of(2026, 12, 25), "Christmas Day", "ACTIVE", 0L)
        ));
        when(queryService.calculateSpotDate("USD/VND", LocalDate.of(2026, 12, 17))).thenReturn(
                new SpotDateResponse("USD/VND", LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 21), 2, "FOLLOWING")
        );

        mockMvc.perform(get("/api/v1/reference-data/currencies")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("USD"));

        mockMvc.perform(get("/api/v1/reference-data/currency-pairs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].symbol").value("USD/VND"));

        mockMvc.perform(get("/api/v1/reference-data/counterparties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].code").value("CPTY_VCB"));

        mockMvc.perform(get("/api/v1/reference-data/books")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("HCM_SPOT_01"));

        mockMvc.perform(get("/api/v1/reference-data/holidays?currencyCode=USD&year=2026")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].holidayName").value("Christmas Day"));

        mockMvc.perform(get("/api/v1/reference-data/spot-date?currencyPair=USD/VND&tradeDate=2026-12-17")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spotValueDate").value("2026-12-21"));

        // Trader cannot update Book STP Config -> 403 FORBIDDEN_ACCESS
        mockMvc.perform(patch("/api/v1/reference-data/books/" + BOOK_ID + "/stp-config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + traderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stpEnabled\":true,\"stpMaxAmountVnd\":\"5000000000\",\"expectedVersion\":0}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        // Admin with BOOK_STP_UPDATE succeeds -> 200 OK
        when(bookStpConfigService.updateBookStpConfig(
                any(), eq(BOOK_ID), eq(true), eq(new BigDecimal("5000000000")), eq(0L)
        )).thenReturn(new BookResponse(
                BOOK_ID, DESK_HCM, "FX_HCM", "HCM_SPOT_01", "HCM Spot", "VND", true, new BigDecimal("5000000000"), "ACTIVE", 1L
        ));

        mockMvc.perform(patch("/api/v1/reference-data/books/" + BOOK_ID + "/stp-config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stpEnabled\":true,\"stpMaxAmountVnd\":\"5000000000\",\"expectedVersion\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stpEnabled").value(true))
                .andExpect(jsonPath("$.stpMaxAmountVnd").value("5000000000"))
                .andExpect(jsonPath("$.version").value(1));

        // Invalid decimal format -> 400 VALIDATION_ERROR
        mockMvc.perform(patch("/api/v1/reference-data/books/" + BOOK_ID + "/stp-config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stpEnabled\":true,\"stpMaxAmountVnd\":\"-500\",\"expectedVersion\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        // Invalid negative page -> 400 VALIDATION_ERROR
        mockMvc.perform(get("/api/v1/reference-data/counterparties?page=-1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void enforcesRefDataCreateAndUpdatePermissionsSeparatelyFromBookStp() throws Exception {
        when(sessionStatusChecker.isSessionActive(SESSION_ID)).thenReturn(true);

        String readOnlyToken = registerToken("ro-ref", "AUDITOR", Set.of("REF_DATA_READ"), Set.of());
        String refEditorToken = registerToken("ed-ref", "BO_OPERATOR", Set.of("REF_DATA_READ", "REF_DATA_CREATE", "REF_DATA_UPDATE"), Set.of());
        String stpOnlyToken = registerToken("stp-only", "SYSTEM_ADMIN", Set.of("REF_DATA_READ", "BOOK_STP_UPDATE"), Set.of());

        // Read-only and STP-only users cannot create or update Reference Data -> 403 FORBIDDEN_ACCESS
        mockMvc.perform(post("/api/v1/reference-data/currency-pairs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"baseCurrency\":\"GBP\",\"quoteCurrency\":\"USD\",\"spotLagDays\":2,\"rateScale\":6,\"maxToleranceBps\":200}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        mockMvc.perform(post("/api/v1/reference-data/counterparties")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stpOnlyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"CPTY_TEST\",\"legalName\":\"Test Bank\",\"partyType\":\"BANK\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        // RefData Editor without BOOK_STP_UPDATE cannot mutate Book STP -> 403 FORBIDDEN_ACCESS
        mockMvc.perform(patch("/api/v1/reference-data/books/" + BOOK_ID + "/stp-config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refEditorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stpEnabled\":true,\"stpMaxAmountVnd\":\"5000000000\",\"expectedVersion\":0}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN_ACCESS"));

        // RefData Editor can create/update Currency, Currency Pair, Counterparty, Holiday
        UUID pairId = UUID.randomUUID();
        when(commandService.createCurrencyPair(
                any(), eq("GBP"), eq("USD"), eq(2), eq(6), eq(new BigDecimal("1.275000")), eq(200), eq("ACTIVE")
        )).thenReturn(new CurrencyPairResponse(
                pairId, "GBP/USD", "GBP", "USD", 2, 6, new BigDecimal("1.275000"), 200, "ACTIVE", 0L
        ));

        mockMvc.perform(post("/api/v1/reference-data/currency-pairs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refEditorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"baseCurrency\":\"GBP\",\"quoteCurrency\":\"USD\",\"spotLagDays\":2,\"rateScale\":6,\"marketReferenceRate\":\"1.275000\",\"maxToleranceBps\":200,\"status\":\"ACTIVE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.symbol").value("GBP/USD"))
                .andExpect(jsonPath("$.version").value(0));

        UUID holidayId = UUID.randomUUID();
        when(commandService.updateHoliday(
                any(), eq(holidayId), eq("VN"), eq(LocalDate.of(2026, 9, 2)), eq("National Day"), eq("INACTIVE"), eq(0L)
        )).thenReturn(new HolidayResponse(
                holidayId, "VND", "VN", LocalDate.of(2026, 9, 2), "National Day", "INACTIVE", 1L
        ));

        mockMvc.perform(patch("/api/v1/reference-data/holidays/" + holidayId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refEditorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"calendarCode\":\"VN\",\"holidayDate\":\"2026-09-02\",\"holidayName\":\"National Day\",\"status\":\"INACTIVE\",\"expectedVersion\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"))
                .andExpect(jsonPath("$.version").value(1));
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
