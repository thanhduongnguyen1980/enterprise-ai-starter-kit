package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.ApiErrorCode;
import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class TokenReuseDetectedException extends DomainException {

    public TokenReuseDetectedException(String detail) {
        super(HttpStatus.UNAUTHORIZED, ApiErrorCode.AUTH_TOKEN_REUSE_DETECTED, detail);
    }
}
