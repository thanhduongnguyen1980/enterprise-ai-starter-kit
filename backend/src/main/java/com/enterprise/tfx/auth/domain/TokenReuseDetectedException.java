package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class TokenReuseDetectedException extends DomainException {

    public TokenReuseDetectedException(String detail) {
        super(DomainErrorCategory.UNAUTHORIZED, AuthErrorCode.AUTH_TOKEN_REUSE_DETECTED, detail);
    }
}
