package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class RoleSodViolationException extends DomainException {

    public RoleSodViolationException(UserManagementErrorCode errorCode, String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, errorCode, detail);
    }
}
