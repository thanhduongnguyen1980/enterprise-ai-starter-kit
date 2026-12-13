package com.enterprise.tfx.common.api;

import org.springframework.http.HttpStatus;

public class ConflictException extends DomainException {

    public ConflictException(ApiErrorCode errorCode, String detail) {
        super(HttpStatus.CONFLICT, errorCode, detail);
    }
}
