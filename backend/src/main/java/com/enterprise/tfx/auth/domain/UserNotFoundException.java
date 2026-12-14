package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class UserNotFoundException extends DomainException {

    public UserNotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, UserManagementErrorCode.USER_NOT_FOUND, detail);
    }
}
