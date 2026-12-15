package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class AccountLockedException extends DomainException {

    public AccountLockedException(String detail) {
        super(DomainErrorCategory.LOCKED, AuthErrorCode.AUTH_ACCOUNT_LOCKED, detail);
    }
}
