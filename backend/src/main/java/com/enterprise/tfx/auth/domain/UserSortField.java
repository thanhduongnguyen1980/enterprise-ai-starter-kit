package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import java.util.List;

/**
 * Explicit allowlist of sortable fields for user directory queries (prevents JPA/SQL property injection).
 */
public enum UserSortField {
    CREATED_AT_UTC("createdAtUtc", "createdAtUtc"),
    USERNAME("username", "username"),
    FULL_NAME("fullName", "fullName"),
    STATUS("status", "status"),
    LAST_LOGIN_AT_UTC("lastLoginAtUtc", "lastLoginAtUtc"),
    UPDATED_AT_UTC("updatedAtUtc", "updatedAtUtc");

    private final String apiName;
    private final String entityProperty;

    UserSortField(String apiName, String entityProperty) {
        this.apiName = apiName;
        this.entityProperty = entityProperty;
    }

    public String apiName() {
        return apiName;
    }

    public String entityProperty() {
        return entityProperty;
    }

    public static UserSortField fromApiName(String raw) {
        if (raw == null || raw.isBlank()) {
            return CREATED_AT_UTC;
        }
        String trimmed = raw.trim();
        for (UserSortField field : values()) {
            if (field.apiName.equals(trimmed)) {
                return field;
            }
        }
        throw new DomainException(
                DomainErrorCategory.BAD_REQUEST,
                CommonErrorCode.VALIDATION_ERROR,
                "Unsupported sortBy field: " + trimmed,
                List.of(new FieldValidationError(
                        "sortBy",
                        "must be one of: createdAtUtc, username, fullName, status, lastLoginAtUtc, updatedAtUtc"
                ))
        );
    }
}
