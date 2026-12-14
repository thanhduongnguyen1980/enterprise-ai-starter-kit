package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class TempPasswordExpiredException extends DomainException {

    public TempPasswordExpiredException(String detail) {
        super(HttpStatus.UNAUTHORIZED, AuthErrorCode.AUTH_TEMP_PASSWORD_EXPIRED, detail);
    }
}
