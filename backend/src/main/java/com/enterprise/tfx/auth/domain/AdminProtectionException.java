package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;

public class AdminProtectionException extends DomainException {

    public AdminProtectionException(DomainErrorCategory category, UserManagementErrorCode errorCode, String detail) {
        super(category, errorCode, detail);
    }
}
