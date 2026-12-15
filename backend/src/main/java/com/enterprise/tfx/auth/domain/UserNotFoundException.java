package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class UserNotFoundException extends DomainException {

    public UserNotFoundException(String detail) {
        super(DomainErrorCategory.NOT_FOUND, UserManagementErrorCode.USER_NOT_FOUND, detail);
    }
}
