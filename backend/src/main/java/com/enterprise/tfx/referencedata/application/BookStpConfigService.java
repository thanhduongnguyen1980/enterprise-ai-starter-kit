package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.ResourceNotFoundException;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.outbox.OutboxEventPayload;
import com.enterprise.tfx.common.outbox.OutboxEventWriter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.DeskLookupPort;
import com.enterprise.tfx.common.security.DeskReference;
import com.enterprise.tfx.referencedata.domain.BookEntity;
import com.enterprise.tfx.referencedata.infrastructure.BookRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Governs Book-level Straight-Through Processing (STP) configuration updates (ADR-0003, ADR-0008).
 * Restricted to {@code BOOK_STP_UPDATE}; enforces optimistic locking, active Desk ownership check,
 * atomic before/after audit logging, and transactional outbox event emission.
 */
@Service
public class BookStpConfigService {

    private final BookRepository bookRepository;
    private final DeskLookupPort deskLookupPort;
    private final AuditEventPublisher auditEventPublisher;
    private final OutboxEventWriter outboxEventWriter;
    private final Clock clock;

    public BookStpConfigService(
            BookRepository bookRepository,
            DeskLookupPort deskLookupPort,
            AuditEventPublisher auditEventPublisher,
            OutboxEventWriter outboxEventWriter,
            Clock clock
    ) {
        this.bookRepository = bookRepository;
        this.deskLookupPort = deskLookupPort;
        this.auditEventPublisher = auditEventPublisher;
        this.outboxEventWriter = outboxEventWriter;
        this.clock = clock;
    }

    @Transactional
    public BookResponse updateBookStpConfig(
            AuthenticatedUser actor,
            UUID bookId,
            boolean stpEnabled,
            BigDecimal stpMaxAmountVnd,
            long expectedVersion
    ) {
        BookEntity book = bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Trading book not found: " + bookId));

        DeskReference desk = deskLookupPort.findById(book.getDeskId())
                .filter(DeskReference::isActive)
                .orElseThrow(() -> new DomainException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        CommonErrorCode.BUSINESS_RULE_VIOLATION,
                        "Cannot update STP configuration because the owning Desk is inactive or missing."
                ));

        long currentVersion = book.getVersion() == null ? 0L : book.getVersion();
        if (!Objects.equals(currentVersion, expectedVersion)) {
            throw new DomainException(
                    DomainErrorCategory.CONFLICT,
                    CommonErrorCode.CONCURRENT_MODIFICATION,
                    "Book STP configuration was modified by another request. Reload and retry."
            );
        }

        Map<String, Object> before = snapshotStp(book);
        Instant now = clock.instant();
        book.updateStpConfig(stpEnabled, stpMaxAmountVnd, now);
        BookEntity saved = bookRepository.saveAndFlush(book);
        BookResponse response = BookResponse.from(saved);

        Map<String, Object> after = snapshotStp(saved);
        Map<String, Object> auditDiff = new LinkedHashMap<>();
        auditDiff.put("bookCode", saved.getCode());
        auditDiff.put("deskCode", desk.code());
        auditDiff.put("before", before);
        auditDiff.put("after", after);

        String traceId = TraceCorrelationFilter.resolveCurrentTraceId(null);
        String actorRole = actor.roles().stream().sorted().findFirst().orElse("UNKNOWN");

        auditEventPublisher.publish(new AuditEventRecord(
                UUID.randomUUID(),
                now,
                actor.userId().toString(),
                actorRole,
                "BOOK_STP_CONFIG_UPDATED",
                "BOOK_STP",
                saved.getBookId().toString(),
                AuditEventRecord.AuditOutcome.SUCCESS,
                traceId,
                auditDiff
        ));

        Map<String, Object> outboxPayload = new LinkedHashMap<>();
        outboxPayload.put("bookId", saved.getBookId().toString());
        outboxPayload.put("bookCode", saved.getCode());
        outboxPayload.put("deskId", desk.deskId().toString());
        outboxPayload.put("deskCode", desk.code());
        outboxPayload.put("stpEnabled", saved.isStpEnabled());
        outboxPayload.put("stpMaxAmountVnd", response.stpMaxAmountVnd() == null ? null : response.stpMaxAmountVnd().toPlainString());
        outboxPayload.put("version", response.version());
        outboxPayload.put("updatedBy", actor.userId().toString());
        outboxPayload.put("updatedAtUtc", now.toString());

        outboxEventWriter.write(OutboxEventPayload.v1(
                "BOOK_STP_CONFIG",
                saved.getBookId(),
                "BookStpConfigUpdated",
                outboxPayload
        ));

        return response;
    }

    private static Map<String, Object> snapshotStp(BookEntity book) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("stpEnabled", book.isStpEnabled());
        snapshot.put("stpMaxAmountVnd", book.getStpMaxAmountVnd() == null ? null : book.getStpMaxAmountVnd().toPlainString());
        snapshot.put("version", book.getVersion() == null ? 0L : book.getVersion());
        return snapshot;
    }
}
