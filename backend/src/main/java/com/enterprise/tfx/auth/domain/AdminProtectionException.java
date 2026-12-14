package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainException;
import org.springframework.http.HttpStatus;

public class AdminProtectionException extends DomainException {

    public AdminProtectionException(HttpStatus status, UserManagementErrorCode errorCode, String detail) {
        super(status, errorCode, detail);
    }
}
