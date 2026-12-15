package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class InvalidTokenException extends DomainException {

    public InvalidTokenException(String detail) {
        super(DomainErrorCategory.UNAUTHORIZED, AuthErrorCode.AUTH_TOKEN_EXPIRED, detail);
    }
}
