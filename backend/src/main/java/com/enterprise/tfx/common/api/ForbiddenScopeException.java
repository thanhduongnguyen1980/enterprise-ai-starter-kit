package com.enterprise.tfx.common.api;

public class ForbiddenScopeException extends DomainException {

    public ForbiddenScopeException(String detail) {
        super(DomainErrorCategory.FORBIDDEN, CommonErrorCode.FORBIDDEN_DESK_SCOPE, detail);
    }
}
