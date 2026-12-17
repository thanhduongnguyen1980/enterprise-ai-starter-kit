package com.enterprise.tfx.referencedata.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.DeskLookupPort;
import com.enterprise.tfx.common.security.DeskScopeGuard;
import com.enterprise.tfx.referencedata.domain.BookEntity;
import com.enterprise.tfx.referencedata.domain.CurrencyPairEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import com.enterprise.tfx.referencedata.infrastructure.BookRepository;
import com.enterprise.tfx.referencedata.infrastructure.CounterpartyRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyPairRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyRepository;
import com.enterprise.tfx.referencedata.infrastructure.HolidayCalendarRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReferenceDataQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T03:00:00Z");
    private static final UUID DESK_HCM = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID DESK_HN = UUID.fromString("20000000-0000-4000-8000-000000000002");

    private CurrencyRepository currencyRepository;
    private CurrencyPairRepository currencyPairRepository;
    private BookRepository bookRepository;
    private CounterpartyRepository counterpartyRepository;
    private HolidayCalendarRepository holidayCalendarRepository;
    private DeskLookupPort deskLookupPort;
    private ReferenceDataQueryService service;

    @BeforeEach
    void setUp() {
        currencyRepository = mock(CurrencyRepository.class);
        currencyPairRepository = mock(CurrencyPairRepository.class);
        bookRepository = mock(BookRepository.class);
        counterpartyRepository = mock(CounterpartyRepository.class);
        holidayCalendarRepository = mock(HolidayCalendarRepository.class);
        deskLookupPort = mock(DeskLookupPort.class);

        service = new ReferenceDataQueryService(
                currencyRepository,
                currencyPairRepository,
                bookRepository,
                counterpartyRepository,
                holidayCalendarRepository,
                deskLookupPort,
                new DeskScopeGuard(),
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void scopesBooksStrictlyToAssignedDesksForFrontOfficeAndReturnsAllForOversightAndAdmin() {
        BookEntity hcmBook = new BookEntity(
                UUID.randomUUID(), DESK_HCM, "FX_HCM", "HCM_SPOT_01", "HCM Spot", "VND",
                false, null, ReferenceDataStatus.ACTIVE, NOW
        );
        BookEntity hnBook = new BookEntity(
                UUID.randomUUID(), DESK_HN, "FX_HN", "HN_SPOT_01", "HN Spot", "VND",
                false, null, ReferenceDataStatus.ACTIVE, NOW
        );

        AuthenticatedUser traderHcm = new AuthenticatedUser(
                UUID.randomUUID(), "trader_hcm01", Set.of("FO_TRADER"),
                Set.of("REF_DATA_READ", "FX_DEAL_READ"), Set.of(DESK_HCM)
        );
        AuthenticatedUser admin = new AuthenticatedUser(
                UUID.randomUUID(), "admin01", Set.of("SYSTEM_ADMIN"),
                Set.of("REF_DATA_READ", "BOOK_STP_UPDATE"), Set.of()
        );
        AuthenticatedUser unscopedUser = new AuthenticatedUser(
                UUID.randomUUID(), "custom01", Set.of("CUSTOM_VIEW"),
                Set.of("REF_DATA_READ"), Set.of()
        );

        when(bookRepository.findActiveByDeskIds(Set.of(DESK_HCM))).thenReturn(List.of(hcmBook));
        when(bookRepository.findAllActive()).thenReturn(List.of(hcmBook, hnBook));

        assertThat(service.listAccessibleBooks(traderHcm))
                .extracting(BookResponse::code)
                .containsExactly("HCM_SPOT_01");
        assertThat(service.listAccessibleBooks(admin))
                .extracting(BookResponse::code)
                .containsExactly("HCM_SPOT_01", "HN_SPOT_01");
        assertThat(service.listAccessibleBooks(unscopedUser)).isEmpty();
        verify(bookRepository).findActiveByDeskIds(Set.of(DESK_HCM));
        verify(bookRepository).findAllActive();
    }

    @Test
    void calculatesSpotDateUsingPairLagAndJointCurrencyHolidays() {
        CurrencyPairEntity usdCad = new CurrencyPairEntity(
                UUID.randomUUID(), "USD/CAD", "USD", "CAD", 1, 6,
                new BigDecimal("1.385000"), 200, ReferenceDataStatus.ACTIVE, NOW
        );
        when(currencyPairRepository.findActiveBySymbol("USD/CAD")).thenReturn(Optional.of(usdCad));
        when(holidayCalendarRepository.findHolidayDatesByCurrencyCode("USD")).thenReturn(Set.of());
        when(holidayCalendarRepository.findHolidayDatesByCurrencyCode("CAD"))
                .thenReturn(Set.of(LocalDate.of(2026, 7, 1)));

        SpotDateResponse response = service.calculateSpotDate("USD/CAD", LocalDate.of(2026, 6, 30));

        assertThat(response.currencyPair()).isEqualTo("USD/CAD");
        assertThat(response.spotLagDays()).isEqualTo(1);
        assertThat(response.spotValueDate()).isEqualTo(LocalDate.of(2026, 7, 2));
    }

    @Test
    void rejectsHolidayOrWeekendValueDateWith422BusinessRuleViolation() {
        when(holidayCalendarRepository.findHolidayDatesByCurrencyCode("USD"))
                .thenReturn(Set.of(LocalDate.of(2026, 12, 25)));
        when(holidayCalendarRepository.findHolidayDatesByCurrencyCode("VND")).thenReturn(Set.of());

        assertThatThrownBy(() -> service.validateSpotValueDate(
                "USD", "VND", LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 25)
        ))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> {
                    DomainException de = (DomainException) ex;
                    assertThat(de.getCategory()).isEqualTo(DomainErrorCategory.UNPROCESSABLE_ENTITY);
                    assertThat(de.getErrorCode()).isEqualTo(CommonErrorCode.BUSINESS_RULE_VIOLATION);
                });
    }

    @Test
    void resolvesVndReferenceRateOrEmptyForFailSafeCrossStp() {
        assertThat(service.findActiveVndReferenceRate("VND")).contains(BigDecimal.ONE);

        CurrencyPairEntity usdVnd = new CurrencyPairEntity(
                UUID.randomUUID(), "USD/VND", "USD", "VND", 2, 6,
                new BigDecimal("25400.000000"), 200, ReferenceDataStatus.ACTIVE, NOW
        );
        when(currencyPairRepository.findActiveBySymbol("USD/VND")).thenReturn(Optional.of(usdVnd));
        when(currencyPairRepository.findActiveBySymbol("CAD/VND")).thenReturn(Optional.empty());

        assertThat(service.findActiveVndReferenceRate("USD")).contains(new BigDecimal("25400.000000"));
        assertThat(service.findActiveVndReferenceRate("CAD")).isEmpty();
        verifyNoInteractions(deskLookupPort);
    }
}
