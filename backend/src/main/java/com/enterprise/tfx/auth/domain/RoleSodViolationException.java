package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class RoleSodViolationException extends DomainException {

    public RoleSodViolationException(UserManagementErrorCode errorCode, String detail) {
        super(DomainErrorCategory.UNPROCESSABLE_ENTITY, errorCode, detail);
    }
}
