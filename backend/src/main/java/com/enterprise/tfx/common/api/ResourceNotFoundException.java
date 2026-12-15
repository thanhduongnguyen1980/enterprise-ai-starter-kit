package com.enterprise.tfx.common.api;

public class ResourceNotFoundException extends DomainException {

    public ResourceNotFoundException(String detail) {
        super(DomainErrorCategory.NOT_FOUND, CommonErrorCode.RESOURCE_NOT_FOUND, detail);
    }
}
