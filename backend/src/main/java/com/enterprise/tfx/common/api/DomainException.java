package com.enterprise.tfx.common.api;

import java.util.List;
import org.springframework.http.HttpStatus;

public class DomainException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final ApiErrorCode errorCode;
    private final List<FieldValidationError> errors;

    public DomainException(HttpStatus httpStatus, ApiErrorCode errorCode, String detail) {
        this(httpStatus, errorCode, detail, List.of());
    }

    public DomainException(
            HttpStatus httpStatus,
            ApiErrorCode errorCode,
            String detail,
            List<FieldValidationError> errors
    ) {
        super(detail);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
        this.errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public ApiErrorCode getErrorCode() {
        return errorCode;
    }

    public List<FieldValidationError> getErrors() {
        return errors;
    }
}
