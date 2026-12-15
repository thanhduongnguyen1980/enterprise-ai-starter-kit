package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.ErrorCode;

public class RoleManagementException extends DomainException {

    public RoleManagementException(DomainErrorCategory category, ErrorCode errorCode, String message) {
        super(category, errorCode, message);
    }
}
