package com.enterprise.tfx.referencedata.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.outbox.OutboxEventPayload;
import com.enterprise.tfx.common.outbox.OutboxEventWriter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.DeskLookupPort;
import com.enterprise.tfx.common.security.DeskReference;
import com.enterprise.tfx.referencedata.domain.BookEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import com.enterprise.tfx.referencedata.infrastructure.BookRepository;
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

class BookStpConfigServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T04:00:00Z");
    private static final UUID BOOK_ID = UUID.fromString("60000000-0000-4000-8000-000000000001");
    private static final UUID DESK_HCM = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(
            UUID.fromString("30000000-0000-4000-8000-000000000009"),
            "admin01",
            Set.of("SYSTEM_ADMIN"),
            Set.of("REF_DATA_READ", "BOOK_STP_UPDATE"),
            Set.of()
    );

    private BookRepository bookRepository;
    private DeskLookupPort deskLookupPort;
    private AuditEventPublisher auditEventPublisher;
    private OutboxEventWriter outboxEventWriter;
    private BookStpConfigService service;

    @BeforeEach
    void setUp() {
        bookRepository = mock(BookRepository.class);
        deskLookupPort = mock(DeskLookupPort.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        outboxEventWriter = mock(OutboxEventWriter.class);
        service = new BookStpConfigService(
                bookRepository,
                deskLookupPort,
                auditEventPublisher,
                outboxEventWriter,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void updatesBookStpConfigAndEmitsAuditAndOutboxEventsAtomically() {
        BookEntity book = new BookEntity(
                BOOK_ID, DESK_HCM, "FX_HCM", "HCM_SPOT_01", "HCM Spot", "VND",
                false, null, ReferenceDataStatus.ACTIVE, NOW.minusSeconds(3600)
        );
        DeskReference desk = new DeskReference(DESK_HCM, "FX_HCM", "HCM Desk", "VN_HO", "ACTIVE");

        when(bookRepository.findById(BOOK_ID)).thenReturn(Optional.of(book));
        when(deskLookupPort.findById(DESK_HCM)).thenReturn(Optional.of(desk));
        when(bookRepository.saveAndFlush(any(BookEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        BookResponse response = service.updateBookStpConfig(
                ADMIN, BOOK_ID, true, new BigDecimal("5000000000"), 0L
        );

        assertThat(response.stpEnabled()).isTrue();
        assertThat(response.stpMaxAmountVnd()).isEqualTo("5000000000");

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(auditCaptor.capture());
        assertThat(auditCaptor.getValue().action()).isEqualTo("BOOK_STP_CONFIG_UPDATED");
        assertThat(auditCaptor.getValue().resourceType()).isEqualTo("BOOK_STP");

        ArgumentCaptor<OutboxEventPayload> outboxCaptor = ArgumentCaptor.forClass(OutboxEventPayload.class);
        verify(outboxEventWriter).write(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().eventType()).isEqualTo("BookStpConfigUpdated");
        assertThat(outboxCaptor.getValue().aggregateId()).isEqualTo(BOOK_ID);
    }

    @Test
    void rejectsEnablingStpWithoutPositiveThresholdOrOnVersionConflict() {
        BookEntity book = new BookEntity(
                BOOK_ID, DESK_HCM, "FX_HCM", "HCM_SPOT_01", "HCM Spot", "VND",
                false, null, ReferenceDataStatus.ACTIVE, NOW.minusSeconds(3600)
        );
        DeskReference desk = new DeskReference(DESK_HCM, "FX_HCM", "HCM Desk", "VN_HO", "ACTIVE");

        when(bookRepository.findById(BOOK_ID)).thenReturn(Optional.of(book));
        when(deskLookupPort.findById(DESK_HCM)).thenReturn(Optional.of(desk));

        assertThatThrownBy(() -> service.updateBookStpConfig(ADMIN, BOOK_ID, true, null, 0L))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> {
                    DomainException de = (DomainException) ex;
                    assertThat(de.getCategory()).isEqualTo(DomainErrorCategory.UNPROCESSABLE_ENTITY);
                    assertThat(de.getErrorCode()).isEqualTo(CommonErrorCode.BUSINESS_RULE_VIOLATION);
                });

        assertThatThrownBy(() -> service.updateBookStpConfig(ADMIN, BOOK_ID, true, new BigDecimal("5000000000"), 3L))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> {
                    DomainException de = (DomainException) ex;
                    assertThat(de.getCategory()).isEqualTo(DomainErrorCategory.CONFLICT);
                    assertThat(de.getErrorCode()).isEqualTo(CommonErrorCode.CONCURRENT_MODIFICATION);
                });

        verifyNoInteractions(auditEventPublisher, outboxEventWriter);
    }

    @Test
    void blocksStpUpdateWhenOwningDeskIsInactive() {
        BookEntity book = new BookEntity(
                BOOK_ID, DESK_HCM, "FX_HCM", "HCM_SPOT_01", "HCM Spot", "VND",
                false, null, ReferenceDataStatus.ACTIVE, NOW.minusSeconds(3600)
        );
        DeskReference inactiveDesk = new DeskReference(DESK_HCM, "FX_HCM", "HCM Desk", "VN_HO", "INACTIVE");

        when(bookRepository.findById(BOOK_ID)).thenReturn(Optional.of(book));
        when(deskLookupPort.findById(DESK_HCM)).thenReturn(Optional.of(inactiveDesk));

        assertThatThrownBy(() -> service.updateBookStpConfig(ADMIN, BOOK_ID, true, new BigDecimal("1000000"), 0L))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> assertThat(((DomainException) ex).getErrorCode())
                        .isEqualTo(CommonErrorCode.BUSINESS_RULE_VIOLATION));
    }
}
