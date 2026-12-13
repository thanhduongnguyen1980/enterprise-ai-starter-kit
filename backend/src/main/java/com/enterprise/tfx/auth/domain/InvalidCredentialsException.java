package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.ApiErrorCode;
import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class InvalidCredentialsException extends DomainException {

    public InvalidCredentialsException(String detail) {
        super(HttpStatus.UNAUTHORIZED, ApiErrorCode.AUTH_INVALID_CREDENTIALS, detail);
    }
}
