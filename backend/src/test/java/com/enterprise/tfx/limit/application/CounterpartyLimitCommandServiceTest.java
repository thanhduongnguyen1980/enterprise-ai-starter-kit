package com.enterprise.tfx.limit.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity.LimitStatus;
import com.enterprise.tfx.limit.infrastructure.CounterpartyLimitRepository;
import com.enterprise.tfx.limit.infrastructure.ReferenceDataAdapter;
import com.enterprise.tfx.referencedata.application.CounterpartySpec;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CounterpartyLimitCommandServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T03:00:00Z");
    private static final UUID CPTY_ID = UUID.fromString("70000000-0000-4000-8000-000000000001");
    private static final AuthenticatedUser RISK_OFFICER = new AuthenticatedUser(
            UUID.fromString("30000000-0000-4000-8000-000000000010"),
            "risk_mo01",
            Set.of("MO_RISK"),
            Set.of("LIMIT_READ", "LIMIT_UPDATE"),
            Set.of(),
            UUID.randomUUID()
    );

    private CounterpartyLimitRepository limitRepository;
    private CounterpartyLimitQueryService queryService;
    private ReferenceDataAdapter referenceDataAdapter;
    private AuditEventPublisher auditEventPublisher;
    private CounterpartyLimitCommandService commandService;

    @BeforeEach
    void setUp() {
        limitRepository = mock(CounterpartyLimitRepository.class);
        queryService = mock(CounterpartyLimitQueryService.class);
        referenceDataAdapter = mock(ReferenceDataAdapter.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        commandService = new CounterpartyLimitCommandService(
                limitRepository,
                queryService,
                referenceDataAdapter,
                auditEventPublisher,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void createLimitPersistsEmitsAuditAndReturnsResponse() {
        CounterpartySpec spec = new CounterpartySpec(CPTY_ID, "CPTY_VCB", "Vietcombank", "BANK");
        when(referenceDataAdapter.getActiveCounterpartySpec(CPTY_ID)).thenReturn(spec);
        when(referenceDataAdapter.isCurrencyActive("VND")).thenReturn(true);
        when(limitRepository.existsByCounterpartyIdAndTier(CPTY_ID, 4)).thenReturn(false);
        when(limitRepository.saveAndFlush(any(CounterpartyLimitEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(queryService.toLimitResponse(any(CounterpartyLimitEntity.class)))
                .thenAnswer(inv -> CounterpartyLimitResponse.from(
                        inv.getArgument(0), "CPTY_VCB", "Vietcombank", BigDecimal.ZERO, BigDecimal.ZERO
                ));

        CounterpartyLimitResponse response = commandService.createLimit(
                RISK_OFFICER,
                CPTY_ID,
                4,
                "VND",
                new BigDecimal("50000000000"),
                new BigDecimal("80"),
                LimitStatus.ACTIVE,
                "Approved Q4 annual credit line"
        );

        assertThat(response.limitAmountVnd()).isEqualByComparingTo("50000000000.0000");
        assertThat(response.warningThresholdPct()).isEqualByComparingTo("80.00");
        assertThat(response.availableAmountVnd()).isEqualByComparingTo("50000000000.0000");
        assertThat(response.counterpartyCode()).isEqualTo("CPTY_VCB");

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(auditCaptor.capture());
        assertThat(auditCaptor.getValue().action()).isEqualTo("LIMIT_CREATED");
        assertThat(auditCaptor.getValue().resourceType()).isEqualTo("COUNTERPARTY_LIMIT");
    }

    @Test
    void createLimitRejectsDuplicateCounterpartyAndTierWithConflict() {
        when(referenceDataAdapter.getActiveCounterpartySpec(CPTY_ID))
                .thenReturn(new CounterpartySpec(CPTY_ID, "CPTY_VCB", "Vietcombank", "BANK"));
        when(referenceDataAdapter.isCurrencyActive("VND")).thenReturn(true);
        when(limitRepository.existsByCounterpartyIdAndTier(CPTY_ID, 4)).thenReturn(true);

        assertThatThrownBy(() -> commandService.createLimit(
                RISK_OFFICER, CPTY_ID, 4, "VND", new BigDecimal("50000000000"),
                new BigDecimal("80.00"), LimitStatus.ACTIVE, "Duplicate limit"
        ))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> {
                    DomainException dex = (DomainException) ex;
                    assertThat(dex.getCategory()).isEqualTo(DomainErrorCategory.CONFLICT);
                    assertThat(dex.getErrorCode()).isEqualTo(CommonErrorCode.CONCURRENT_MODIFICATION);
                });
    }

    @Test
    void updateLimitRejectsStaleVersionAndPublishesAuditOnValidUpdate() {
        UUID limitId = UUID.randomUUID();
        CounterpartyLimitEntity entity = new CounterpartyLimitEntity(
                limitId, CPTY_ID, 4, "VND",
                new BigDecimal("50000000000.0000"), new BigDecimal("80.00"),
                LimitStatus.ACTIVE, NOW
        );
        when(limitRepository.findById(limitId)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> commandService.updateLimit(
                RISK_OFFICER, limitId, new BigDecimal("60000000000"),
                new BigDecimal("85.00"), LimitStatus.ACTIVE, 99L, "Stale update"
        ))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> assertThat(((DomainException) ex).getCategory()).isEqualTo(DomainErrorCategory.CONFLICT));

        when(limitRepository.saveAndFlush(any(CounterpartyLimitEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(queryService.toLimitResponse(any(CounterpartyLimitEntity.class)))
                .thenAnswer(inv -> CounterpartyLimitResponse.from(
                        inv.getArgument(0), "CPTY_VCB", "Vietcombank", BigDecimal.ZERO, BigDecimal.ZERO
                ));

        CounterpartyLimitResponse updated = commandService.updateLimit(
                RISK_OFFICER, limitId, new BigDecimal("60000000000"),
                new BigDecimal("85.00"), LimitStatus.ACTIVE, 0L, "Annual review increase"
        );
        assertThat(updated.limitAmountVnd()).isEqualByComparingTo("60000000000.0000");
        assertThat(updated.warningThresholdPct()).isEqualByComparingTo("85.00");
        verify(auditEventPublisher).publish(any(AuditEventRecord.class));
    }
}
