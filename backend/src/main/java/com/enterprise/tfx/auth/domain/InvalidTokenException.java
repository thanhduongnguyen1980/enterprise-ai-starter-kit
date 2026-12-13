package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.ApiErrorCode;
import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class InvalidTokenException extends DomainException {

    public InvalidTokenException(String detail) {
        super(HttpStatus.UNAUTHORIZED, ApiErrorCode.AUTH_TOKEN_EXPIRED, detail);
    }
}
