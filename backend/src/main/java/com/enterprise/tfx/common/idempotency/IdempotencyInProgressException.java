package com.enterprise.tfx.common.idempotency;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class IdempotencyInProgressException extends DomainException {

    public IdempotencyInProgressException(String detail) {
        super(DomainErrorCategory.CONFLICT, CommonErrorCode.IDEMPOTENCY_IN_PROGRESS, detail);
    }
}
