package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class InvalidUserStatusTransitionException extends DomainException {

    public InvalidUserStatusTransitionException(UserManagementErrorCode errorCode, String detail) {
        super(DomainErrorCategory.CONFLICT, errorCode, detail);
    }
}
