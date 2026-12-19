package com.enterprise.tfx.common.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class IdempotencyServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T03:00:00Z");
    private static final UUID ACTOR_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final String ENDPOINT = "POST /api/v1/fx-deals";
    private static final String KEY = "11111111-2222-4333-8444-555555555555";

    private IdempotencyRecordRepository repository;
    private RequestPayloadHasher hasher;
    private ObjectMapper objectMapper;
    private IdempotencyService service;

    record SampleResponse(UUID id, String status) {
    }

    @BeforeEach
    void setUp() {
        repository = mock(IdempotencyRecordRepository.class);
        hasher = new RequestPayloadHasher();
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        service = new IdempotencyService(repository, hasher, objectMapper, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void executesCommandOnceAndPersistsCompletedResponseInSameTransaction() {
        Map<String, Object> payload = Map.of("pair", "USD/VND", "amount", "100000.00");
        UUID dealId = UUID.randomUUID();
        AtomicInteger calls = new AtomicInteger();

        when(repository.tryInsertInProgress(
                any(UUID.class), eq(KEY), eq(ENDPOINT), eq(ACTOR_ID), any(), eq(NOW), eq(NOW.plus(IdempotencyService.DEFAULT_TTL))
        )).thenReturn(1);
        when(repository.findById(any(UUID.class))).thenAnswer(inv -> {
            UUID id = inv.getArgument(0);
            return Optional.of(new IdempotencyRecordEntity(
                    id, KEY, ENDPOINT, ACTOR_ID, hasher.sha256Hex(payload),
                    IdempotencyStatus.IN_PROGRESS, null, null, null, NOW, NOW.plus(IdempotencyService.DEFAULT_TTL)
            ));
        });

        IdempotencyExecutionResult<SampleResponse> result = service.execute(
                KEY,
                ENDPOINT,
                ACTOR_ID,
                payload,
                SampleResponse.class,
                () -> {
                    calls.incrementAndGet();
                    return IdempotencyActionOutcome.created(
                            new SampleResponse(dealId, "DRAFT"),
                            "/api/v1/fx-deals/" + dealId
                    );
                }
        );

        assertThat(calls.get()).isEqualTo(1);
        assertThat(result.replayed()).isFalse();
        assertThat(result.statusCode()).isEqualTo(201);
        assertThat(result.locationHeader()).isEqualTo("/api/v1/fx-deals/" + dealId);
        assertThat(result.body()).isEqualTo(new SampleResponse(dealId, "DRAFT"));

        ArgumentCaptor<IdempotencyRecordEntity> savedCaptor = ArgumentCaptor.forClass(IdempotencyRecordEntity.class);
        verify(repository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getStatus()).isEqualTo(IdempotencyStatus.COMPLETED);
        assertThat(savedCaptor.getValue().getStatusCode()).isEqualTo(201);
        assertThat(savedCaptor.getValue().getResponseBody()).containsEntry("status", "DRAFT");
    }

    @Test
    void replaysCompletedResponseDeterministicallyWithoutReExecutingAction() {
        Map<String, Object> payload = Map.of("pair", "USD/VND", "amount", "100000.00");
        UUID dealId = UUID.randomUUID();
        String hash = hasher.sha256Hex(payload);

        IdempotencyRecordEntity completed = new IdempotencyRecordEntity(
                UUID.randomUUID(),
                KEY,
                ENDPOINT,
                ACTOR_ID,
                hash,
                IdempotencyStatus.COMPLETED,
                201,
                Map.of("id", dealId.toString(), "status", "DRAFT"),
                "/api/v1/fx-deals/" + dealId,
                NOW.minusSeconds(60),
                NOW.plusSeconds(3600)
        );

        when(repository.tryInsertInProgress(any(), eq(KEY), eq(ENDPOINT), eq(ACTOR_ID), eq(hash), eq(NOW), any()))
                .thenReturn(0);
        when(repository.findByIdempotencyKeyAndEndpointAndActorId(KEY, ENDPOINT, ACTOR_ID))
                .thenReturn(Optional.of(completed));

        AtomicInteger calls = new AtomicInteger();
        IdempotencyExecutionResult<SampleResponse> result = service.execute(
                KEY,
                ENDPOINT,
                ACTOR_ID,
                payload,
                SampleResponse.class,
                () -> {
                    calls.incrementAndGet();
                    return IdempotencyActionOutcome.ok(new SampleResponse(UUID.randomUUID(), "OTHER"));
                }
        );

        assertThat(calls.get()).isZero();
        assertThat(result.replayed()).isTrue();
        assertThat(result.statusCode()).isEqualTo(201);
        assertThat(result.locationHeader()).isEqualTo("/api/v1/fx-deals/" + dealId);
        assertThat(result.body()).isEqualTo(new SampleResponse(dealId, "DRAFT"));
        verify(repository, never()).save(any());
    }

    @Test
    void throws409ConflictWhenSameKeyIsReusedWithDifferentPayload() {
        Map<String, Object> originalPayload = Map.of("amount", "100000.00");
        Map<String, Object> modifiedPayload = Map.of("amount", "200000.00");

        IdempotencyRecordEntity existing = new IdempotencyRecordEntity(
                UUID.randomUUID(),
                KEY,
                ENDPOINT,
                ACTOR_ID,
                hasher.sha256Hex(originalPayload),
                IdempotencyStatus.COMPLETED,
                201,
                Map.of("id", UUID.randomUUID().toString(), "status", "DRAFT"),
                null,
                NOW.minusSeconds(30),
                NOW.plusSeconds(3600)
        );

        when(repository.tryInsertInProgress(any(), eq(KEY), eq(ENDPOINT), eq(ACTOR_ID), any(), eq(NOW), any()))
                .thenReturn(0);
        when(repository.findByIdempotencyKeyAndEndpointAndActorId(KEY, ENDPOINT, ACTOR_ID))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.execute(
                KEY, ENDPOINT, ACTOR_ID, modifiedPayload, SampleResponse.class,
                () -> IdempotencyActionOutcome.ok(new SampleResponse(UUID.randomUUID(), "DRAFT"))
        ))
                .isInstanceOf(IdempotencyConflictException.class)
                .satisfies(ex -> {
                    DomainException de = (DomainException) ex;
                    assertThat(de.getCategory()).isEqualTo(DomainErrorCategory.CONFLICT);
                    assertThat(de.getErrorCode()).isEqualTo(CommonErrorCode.IDEMPOTENCY_CONFLICT);
                });
    }

    @Test
    void throws409InProgressWhenExistingRecordIsNotYetCompleted() {
        Map<String, Object> payload = Map.of("amount", "100000.00");
        String hash = hasher.sha256Hex(payload);
        IdempotencyRecordEntity inProgress = new IdempotencyRecordEntity(
                UUID.randomUUID(),
                KEY,
                ENDPOINT,
                ACTOR_ID,
                hash,
                IdempotencyStatus.IN_PROGRESS,
                null,
                null,
                null,
                NOW.minusSeconds(5),
                NOW.plusSeconds(3600)
        );

        when(repository.tryInsertInProgress(any(), eq(KEY), eq(ENDPOINT), eq(ACTOR_ID), eq(hash), eq(NOW), any()))
                .thenReturn(0);
        when(repository.findByIdempotencyKeyAndEndpointAndActorId(KEY, ENDPOINT, ACTOR_ID))
                .thenReturn(Optional.of(inProgress));

        assertThatThrownBy(() -> service.execute(
                KEY, ENDPOINT, ACTOR_ID, payload, SampleResponse.class,
                () -> IdempotencyActionOutcome.ok(new SampleResponse(UUID.randomUUID(), "DRAFT"))
        ))
                .isInstanceOf(IdempotencyInProgressException.class)
                .satisfies(ex -> {
                    DomainException de = (DomainException) ex;
                    assertThat(de.getCategory()).isEqualTo(DomainErrorCategory.CONFLICT);
                    assertThat(de.getErrorCode()).isEqualTo(CommonErrorCode.IDEMPOTENCY_IN_PROGRESS);
                });
    }

    @Test
    void replacesExpiredRecordAndExecutesFreshly() {
        Map<String, Object> payload = Map.of("amount", "50000.00");
        UUID dealId = UUID.randomUUID();
        IdempotencyRecordEntity expired = new IdempotencyRecordEntity(
                UUID.randomUUID(),
                KEY,
                ENDPOINT,
                ACTOR_ID,
                "old-hash-0000000000000000000000000000000000000000000000000000000",
                IdempotencyStatus.COMPLETED,
                201,
                Map.of("id", UUID.randomUUID().toString(), "status", "DRAFT"),
                null,
                NOW.minusSeconds(90000),
                NOW.minusSeconds(1)
        );

        when(repository.tryInsertInProgress(any(), eq(KEY), eq(ENDPOINT), eq(ACTOR_ID), any(), eq(NOW), any()))
                .thenReturn(0)
                .thenReturn(1);
        when(repository.findByIdempotencyKeyAndEndpointAndActorId(KEY, ENDPOINT, ACTOR_ID))
                .thenReturn(Optional.of(expired));
        when(repository.findById(any(UUID.class))).thenAnswer(inv -> Optional.of(new IdempotencyRecordEntity(
                inv.getArgument(0), KEY, ENDPOINT, ACTOR_ID, hasher.sha256Hex(payload),
                IdempotencyStatus.IN_PROGRESS, null, null, null, NOW, NOW.plus(IdempotencyService.DEFAULT_TTL)
        )));

        IdempotencyExecutionResult<SampleResponse> result = service.execute(
                KEY, ENDPOINT, ACTOR_ID, payload, SampleResponse.class,
                () -> IdempotencyActionOutcome.ok(new SampleResponse(dealId, "BOOKED"))
        );

        verify(repository).delete(expired);
        verify(repository).flush();
        assertThat(result.replayed()).isFalse();
        assertThat(result.body().status()).isEqualTo("BOOKED");
    }

    @Test
    void rejectsShortOrBlankIdempotencyKeyWith400ValidationError() {
        assertThatThrownBy(() -> service.execute(
                "short", ENDPOINT, ACTOR_ID, Map.of(), SampleResponse.class,
                () -> IdempotencyActionOutcome.ok(new SampleResponse(UUID.randomUUID(), "DRAFT"))
        ))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> {
                    DomainException de = (DomainException) ex;
                    assertThat(de.getCategory()).isEqualTo(DomainErrorCategory.BAD_REQUEST);
                    assertThat(de.getErrorCode()).isEqualTo(CommonErrorCode.VALIDATION_ERROR);
                });
    }

    @Test
    void purgesExpiredRecordsBatchWithCurrentUtcClock() {
        when(repository.deleteExpiredRecordsBatch(NOW, 250)).thenReturn(17);

        int deleted = service.purgeExpiredBatch(250);

        assertThat(deleted).isEqualTo(17);
        verify(repository).deleteExpiredRecordsBatch(NOW, 250);
    }

    @Test
    void rejectsNonPositiveBatchSizeOnPurgeExpiredBatch() {
        assertThatThrownBy(() -> service.purgeExpiredBatch(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.purgeExpiredBatch(-5))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).deleteExpiredRecordsBatch(any(), any(Integer.class));
    }
}
