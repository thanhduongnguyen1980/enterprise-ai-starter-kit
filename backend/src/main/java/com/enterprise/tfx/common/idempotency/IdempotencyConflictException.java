package com.enterprise.tfx.common.idempotency;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class IdempotencyConflictException extends DomainException {

    public IdempotencyConflictException(String detail) {
        super(DomainErrorCategory.CONFLICT, CommonErrorCode.IDEMPOTENCY_CONFLICT, detail);
    }
}
