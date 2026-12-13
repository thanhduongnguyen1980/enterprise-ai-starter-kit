package com.enterprise.tfx.common.api;

import org.springframework.http.HttpStatus;

public class MakerCheckerViolationException extends DomainException {

    public MakerCheckerViolationException(String detail) {
        super(HttpStatus.FORBIDDEN, ApiErrorCode.MAKER_CHECKER_VIOLATION, detail);
    }
}
