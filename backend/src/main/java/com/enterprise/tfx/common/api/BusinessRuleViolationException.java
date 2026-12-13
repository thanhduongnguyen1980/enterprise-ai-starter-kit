package com.enterprise.tfx.common.api;

import java.util.List;
import org.springframework.http.HttpStatus;

public class BusinessRuleViolationException extends DomainException {

    public BusinessRuleViolationException(String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, ApiErrorCode.BUSINESS_RULE_VIOLATION, detail);
    }

    public BusinessRuleViolationException(ApiErrorCode errorCode, String detail, List<FieldValidationError> errors) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, errorCode, detail, errors);
    }
}
