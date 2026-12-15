package com.enterprise.tfx.common.api;

/**
 * Pure Java error categories decoupling domain exceptions from Spring Web {@code HttpStatus}.
 * Mapped centrally to HTTP status codes inside {@link GlobalExceptionHandler}.
 */
public enum DomainErrorCategory {
    BAD_REQUEST,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    UNPROCESSABLE_ENTITY,
    LOCKED,
    SERVICE_UNAVAILABLE,
    INTERNAL_SERVER_ERROR
}
