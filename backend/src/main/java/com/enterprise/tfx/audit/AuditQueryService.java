package com.enterprise.tfx.audit;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import com.enterprise.tfx.common.api.PageResponse;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditQueryService {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 100;

    private final AuditEventQueryRepository auditEventQueryRepository;

    AuditQueryService(AuditEventQueryRepository auditEventQueryRepository) {
        this.auditEventQueryRepository = auditEventQueryRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditEventResponse> searchAuditEvents(
            String resourceType,
            String resourceId,
            String actorId,
            String traceId,
            Instant fromUtc,
            Instant toUtc,
            int page,
            int size
    ) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new DomainException(
                    DomainErrorCategory.BAD_REQUEST,
                    CommonErrorCode.VALIDATION_ERROR,
                    "Invalid pagination parameters.",
                    List.of(new FieldValidationError("size", "size must be between 1 and " + MAX_PAGE_SIZE))
            );
        }
        if (fromUtc != null && toUtc != null && fromUtc.isAfter(toUtc)) {
            throw new DomainException(
                    DomainErrorCategory.BAD_REQUEST,
                    CommonErrorCode.VALIDATION_ERROR,
                    "fromUtc must not be after toUtc.",
                    List.of(new FieldValidationError("fromUtc", "must be before or equal to toUtc"))
            );
        }

        Page<AuditEventResponse> result = auditEventQueryRepository
                .search(resourceType, resourceId, actorId, traceId, fromUtc, toUtc, PageRequest.of(page, size))
                .map(AuditEventResponse::from);
        return PageResponse.from(result);
    }
}
