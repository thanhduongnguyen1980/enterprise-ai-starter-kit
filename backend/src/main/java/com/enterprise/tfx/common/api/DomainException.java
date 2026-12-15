package com.enterprise.tfx.common.api;

import java.util.List;

public class DomainException extends RuntimeException {

    private final DomainErrorCategory category;
    private final ErrorCode errorCode;
    private final List<FieldValidationError> errors;

    public DomainException(DomainErrorCategory category, ErrorCode errorCode, String detail) {
        this(category, errorCode, detail, List.of());
    }

    public DomainException(
            DomainErrorCategory category,
            ErrorCode errorCode,
            String detail,
            List<FieldValidationError> errors
    ) {
        super(detail);
        this.category = category;
        this.errorCode = errorCode;
        this.errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public DomainErrorCategory getCategory() {
        return category;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public List<FieldValidationError> getErrors() {
        return errors;
    }
}
