package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class TempPasswordExpiredException extends DomainException {

    public TempPasswordExpiredException(String detail) {
        super(DomainErrorCategory.UNAUTHORIZED, AuthErrorCode.AUTH_TEMP_PASSWORD_EXPIRED, detail);
    }
}
