package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class InvalidUserStatusTransitionException extends DomainException {

    public InvalidUserStatusTransitionException(UserManagementErrorCode errorCode, String detail) {
        super(HttpStatus.CONFLICT, errorCode, detail);
    }
}
