package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class UserAlreadyExistsException extends DomainException {

    public UserAlreadyExistsException(String detail) {
        super(HttpStatus.CONFLICT, UserManagementErrorCode.USER_ALREADY_EXISTS, detail);
    }
}
