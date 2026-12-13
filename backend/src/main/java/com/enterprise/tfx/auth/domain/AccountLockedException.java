package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.ApiErrorCode;
import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class AccountLockedException extends DomainException {

    public AccountLockedException(String detail) {
        super(HttpStatus.LOCKED, ApiErrorCode.AUTH_ACCOUNT_LOCKED, detail);
    }
}
