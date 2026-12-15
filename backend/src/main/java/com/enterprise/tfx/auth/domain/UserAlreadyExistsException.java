package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class UserAlreadyExistsException extends DomainException {

    public UserAlreadyExistsException(String detail) {
        super(DomainErrorCategory.CONFLICT, UserManagementErrorCode.USER_ALREADY_EXISTS, detail);
    }
}
