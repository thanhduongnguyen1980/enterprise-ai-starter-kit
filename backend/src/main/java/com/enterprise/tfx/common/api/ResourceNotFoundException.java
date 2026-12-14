package com.enterprise.tfx.common.api;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends DomainException {

    public ResourceNotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, CommonErrorCode.RESOURCE_NOT_FOUND, detail);
    }
}
