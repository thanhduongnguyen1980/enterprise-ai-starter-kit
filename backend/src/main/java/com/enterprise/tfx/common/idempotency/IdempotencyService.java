package com.enterprise.tfx.common.idempotency;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL-backed transactional Idempotency Store (ADR-0005 / docs/standards/api-and-db-standards.md).
 * Enforces unique (idempotency_key, endpoint, actor_id), SHA-256 payload check, deterministic replay,
 * 409 Conflict on payload mismatch or in-progress collision, and 24-hour TTL expiry within the same
 * ACID transaction as the business mutation.
 */
@Service
public class IdempotencyService {

    public static final Duration DEFAULT_TTL = Duration.ofHours(24);
    private static final int MIN_KEY_LENGTH = 8;
    private static final int MAX_KEY_LENGTH = 128;
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final IdempotencyRecordRepository repository;
    private final RequestPayloadHasher payloadHasher;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public IdempotencyService(
            IdempotencyRecordRepository repository,
            RequestPayloadHasher payloadHasher,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.repository = repository;
        this.payloadHasher = payloadHasher;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public <T> IdempotencyExecutionResult<T> execute(
            String rawIdempotencyKey,
            String endpoint,
            UUID actorId,
            Object requestPayload,
            Class<T> responseType,
            Supplier<IdempotencyActionOutcome<T>> action
    ) {
        String idempotencyKey = validateKey(rawIdempotencyKey);
        if (endpoint == null || endpoint.isBlank()) {
            throw new IllegalArgumentException("Idempotency endpoint must not be blank.");
        }
        if (actorId == null) {
            throw new IllegalArgumentException("Idempotency actorId must not be null.");
        }

        Instant now = clock.instant();
        Instant expiresAt = now.plus(DEFAULT_TTL);
        String requestSha256 = payloadHasher.sha256Hex(requestPayload);

        UUID recordId = UUID.randomUUID();
        int inserted = repository.tryInsertInProgress(
                recordId,
                idempotencyKey,
                endpoint,
                actorId,
                requestSha256,
                now,
                expiresAt
        );

        if (inserted == 0) {
            Optional<IdempotencyRecordEntity> existingOpt =
                    repository.findByIdempotencyKeyAndEndpointAndActorId(idempotencyKey, endpoint, actorId);
            if (existingOpt.isEmpty()) {
                throw new IdempotencyInProgressException(
                        "An identical idempotent request is currently in progress. Retry shortly."
                );
            }

            IdempotencyRecordEntity existing = existingOpt.get();
            if (existing.isExpiredAt(now)) {
                repository.delete(existing);
                repository.flush();
                recordId = UUID.randomUUID();
                int retried = repository.tryInsertInProgress(
                        recordId,
                        idempotencyKey,
                        endpoint,
                        actorId,
                        requestSha256,
                        now,
                        expiresAt
                );
                if (retried == 0) {
                    throw new IdempotencyInProgressException(
                            "Concurrent request claimed the expired Idempotency-Key. Retry shortly."
                    );
                }
            } else {
                return resolveExisting(existing, requestSha256, responseType);
            }
        }

        IdempotencyActionOutcome<T> outcome = action.get();
        if (outcome == null || outcome.body() == null) {
            throw new IllegalStateException("Idempotent command returned a null outcome or body.");
        }

        final UUID persistedRecordId = recordId;
        Map<String, Object> serializedBody = objectMapper.convertValue(outcome.body(), MAP_TYPE);
        IdempotencyRecordEntity managed = repository.findById(persistedRecordId)
                .orElseThrow(() -> new IllegalStateException(
                        "Expected newly inserted idempotency record to exist in current transaction: " + persistedRecordId
                ));
        managed.markCompleted(outcome.statusCode(), serializedBody, outcome.locationHeader());
        repository.save(managed);

        return IdempotencyExecutionResult.executed(
                outcome.statusCode(),
                outcome.body(),
                outcome.locationHeader()
        );
    }

    @Transactional
    public int purgeExpired() {
        return repository.deleteExpiredRecords(clock.instant());
    }

    @Transactional
    public int purgeExpiredBatch(int batchSize) {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize must be > 0");
        }
        return repository.deleteExpiredRecordsBatch(clock.instant(), batchSize);
    }

    private <T> IdempotencyExecutionResult<T> resolveExisting(
            IdempotencyRecordEntity existing,
            String incomingRequestSha256,
            Class<T> responseType
    ) {
        if (!existing.getRequestSha256().equals(incomingRequestSha256)) {
            throw new IdempotencyConflictException(
                    "Idempotency-Key was already used with a different request payload."
            );
        }
        if (existing.getStatus() == IdempotencyStatus.IN_PROGRESS) {
            throw new IdempotencyInProgressException(
                    "A request with this Idempotency-Key is currently being processed."
            );
        }
        T replayedBody = objectMapper.convertValue(existing.getResponseBody(), responseType);
        return IdempotencyExecutionResult.replayed(
                existing.getStatusCode(),
                replayedBody,
                existing.getLocationHeader()
        );
    }

    private static String validateKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new DomainException(
                    DomainErrorCategory.BAD_REQUEST,
                    CommonErrorCode.VALIDATION_ERROR,
                    "Idempotency-Key header is required.",
                    List.of(new FieldValidationError("Idempotency-Key", "must not be blank"))
            );
        }
        String trimmed = rawKey.trim();
        if (trimmed.length() < MIN_KEY_LENGTH || trimmed.length() > MAX_KEY_LENGTH) {
            throw new DomainException(
                    DomainErrorCategory.BAD_REQUEST,
                    CommonErrorCode.VALIDATION_ERROR,
                    "Idempotency-Key header length must be between 8 and 128 characters.",
                    List.of(new FieldValidationError("Idempotency-Key", "length must be between 8 and 128"))
            );
        }
        return trimmed;
    }
}
