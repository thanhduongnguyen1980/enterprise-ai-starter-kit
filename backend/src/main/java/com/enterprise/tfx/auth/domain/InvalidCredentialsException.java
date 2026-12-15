package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class InvalidCredentialsException extends DomainException {

    public InvalidCredentialsException(String detail) {
        super(DomainErrorCategory.UNAUTHORIZED, AuthErrorCode.AUTH_INVALID_CREDENTIALS, detail);
    }
}
