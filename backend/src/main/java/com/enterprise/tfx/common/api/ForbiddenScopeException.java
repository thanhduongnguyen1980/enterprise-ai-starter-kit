package com.enterprise.tfx.common.api;

import org.springframework.http.HttpStatus;

public class ForbiddenScopeException extends DomainException {

    public ForbiddenScopeException(String detail) {
        super(HttpStatus.FORBIDDEN, ApiErrorCode.FORBIDDEN_DESK_SCOPE, detail);
    }
}
