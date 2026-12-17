package com.enterprise.tfx.referencedata.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.outbox.OutboxEventWriter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.referencedata.domain.CounterpartyEntity;
import com.enterprise.tfx.referencedata.domain.CurrencyEntity;
import com.enterprise.tfx.referencedata.domain.CurrencyPairEntity;
import com.enterprise.tfx.referencedata.domain.HolidayCalendarEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import com.enterprise.tfx.referencedata.infrastructure.CounterpartyRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyPairRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyRepository;
import com.enterprise.tfx.referencedata.infrastructure.HolidayCalendarRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReferenceDataCommandServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-18T01:00:00Z");
    private static final AuthenticatedUser ACTOR = new AuthenticatedUser(
            UUID.fromString("30000000-0000-4000-8000-000000000007"),
            "bo_ops01",
            Set.of("BO_OPERATOR"),
            Set.of("REF_DATA_READ", "REF_DATA_CREATE", "REF_DATA_UPDATE"),
            Set.of(),
            UUID.randomUUID()
    );

    private CurrencyRepository currencyRepository;
    private CurrencyPairRepository currencyPairRepository;
    private CounterpartyRepository counterpartyRepository;
    private HolidayCalendarRepository holidayCalendarRepository;
    private AuditEventPublisher auditEventPublisher;
    private OutboxEventWriter outboxEventWriter;
    private ReferenceDataCommandService service;

    @BeforeEach
    void setUp() {
        currencyRepository = mock(CurrencyRepository.class);
        currencyPairRepository = mock(CurrencyPairRepository.class);
        counterpartyRepository = mock(CounterpartyRepository.class);
        holidayCalendarRepository = mock(HolidayCalendarRepository.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        outboxEventWriter = mock(OutboxEventWriter.class);
        service = new ReferenceDataCommandService(
                currencyRepository,
                currencyPairRepository,
                counterpartyRepository,
                holidayCalendarRepository,
                auditEventPublisher,
                outboxEventWriter,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void createsCurrencyAndEmitsAuditAndOutbox() {
        when(currencyRepository.existsByCodeIgnoreCase("GBP")).thenReturn(false);
        when(currencyRepository.saveAndFlush(any(CurrencyEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CurrencyResponse created = service.createCurrency(ACTOR, "gbp", "British Pound", 2, "uk", "ACTIVE");

        assertThat(created.code()).isEqualTo("GBP");
        assertThat(created.defaultCalendarCode()).isEqualTo("UK");
        assertThat(created.status()).isEqualTo("ACTIVE");
        verify(auditEventPublisher).publish(any());
        verify(outboxEventWriter).write(any());
    }

    @Test
    void rejectsDuplicateCurrencyPairOrSameBaseAndQuote() {
        assertThatThrownBy(() -> service.createCurrencyPair(
                ACTOR, "USD", "USD", 2, 6, new BigDecimal("1.0"), 200, "ACTIVE"
        ))
                .isInstanceOf(DomainException.class)
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.BUSINESS_RULE_VIOLATION);

        when(currencyRepository.existsByCodeIgnoreCase("USD")).thenReturn(true);
        when(currencyRepository.existsByCodeIgnoreCase("VND")).thenReturn(true);
        when(currencyPairRepository.existsBySymbol("USD/VND")).thenReturn(true);

        assertThatThrownBy(() -> service.createCurrencyPair(
                ACTOR, "USD", "VND", 2, 6, new BigDecimal("25400"), 200, "ACTIVE"
        ))
                .isInstanceOf(DomainException.class)
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.CONCURRENT_MODIFICATION);
    }

    @Test
    void rejectsStaleExpectedVersionOnCounterpartyUpdate() {
        UUID id = UUID.randomUUID();
        CounterpartyEntity existing = new CounterpartyEntity(
                id, "CPTY_VCB", "Vietcombank", "BFTVVNVX", "BANK", "AA", ReferenceDataStatus.ACTIVE, NOW
        );
        when(counterpartyRepository.findById(id)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.updateCounterparty(
                ACTOR, id, "Vietcombank Updated", "BFTVVNVX", "BANK", "AAA", "ACTIVE", 2L
        ))
                .isInstanceOf(DomainException.class)
                .extracting("errorCode")
                .isEqualTo(CommonErrorCode.CONCURRENT_MODIFICATION);
    }

    @Test
    void deactivatesHolidayAndEmitsAuditAndOutbox() {
        UUID id = UUID.randomUUID();
        HolidayCalendarEntity existing = new HolidayCalendarEntity(
                id, "VND", "VN", LocalDate.of(2026, 9, 2), "National Day", ReferenceDataStatus.ACTIVE, NOW
        );
        when(holidayCalendarRepository.findById(id)).thenReturn(Optional.of(existing));
        when(holidayCalendarRepository.existsByCurrencyCodeAndHolidayDateAndHolidayIdNot(
                "VND", LocalDate.of(2026, 9, 2), id
        )).thenReturn(false);
        when(holidayCalendarRepository.saveAndFlush(any(HolidayCalendarEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        HolidayResponse updated = service.updateHoliday(
                ACTOR, id, "VN", LocalDate.of(2026, 9, 2), "Vietnam National Day", "INACTIVE", 0L
        );

        assertThat(updated.status()).isEqualTo("INACTIVE");
        assertThat(updated.holidayName()).isEqualTo("Vietnam National Day");
        verify(auditEventPublisher).publish(any());
        verify(outboxEventWriter).write(any());
    }
}
