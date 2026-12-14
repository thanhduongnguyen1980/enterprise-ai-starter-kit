package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.ErrorCode;

public enum UserManagementErrorCode implements ErrorCode {
    USER_NOT_FOUND("https://errors.enterprise.internal/user-not-found", "User Not Found"),
    USER_ALREADY_EXISTS("https://errors.enterprise.internal/user-already-exists", "User Already Exists"),
    USER_ALREADY_LOCKED("https://errors.enterprise.internal/user-already-locked", "User Already Locked"),
    USER_NOT_LOCKED("https://errors.enterprise.internal/user-not-locked", "User Not Locked"),
    INVALID_USER_STATUS_TRANSITION(
            "https://errors.enterprise.internal/invalid-user-status-transition",
            "Invalid User Status Transition"
    ),
    SELF_ACCOUNT_LOCK_NOT_ALLOWED(
            "https://errors.enterprise.internal/self-account-lock-not-allowed",
            "Self Account Lock Not Allowed"
    ),
    SELF_ROLE_DOWNGRADE_NOT_ALLOWED(
            "https://errors.enterprise.internal/self-role-downgrade-not-allowed",
            "Self Role Downgrade Not Allowed"
    ),
    SELF_PASSWORD_RESET_NOT_ALLOWED(
            "https://errors.enterprise.internal/self-password-reset-not-allowed",
            "Self Password Reset Not Allowed"
    ),
    LAST_ADMIN_PROTECTION("https://errors.enterprise.internal/last-admin-protection", "Last Admin Protection"),
    ROLE_SOD_VIOLATION("https://errors.enterprise.internal/role-sod-violation", "Role Segregation of Duties Violation"),
    DESK_ASSIGNMENT_REQUIRED("https://errors.enterprise.internal/desk-assignment-required", "Desk Assignment Required"),
    INVALID_ROLE_OR_DESK("https://errors.enterprise.internal/invalid-role-or-desk", "Invalid Role or Desk");

    private final String typeUri;
    private final String defaultTitle;

    UserManagementErrorCode(String typeUri, String defaultTitle) {
        this.typeUri = typeUri;
        this.defaultTitle = defaultTitle;
    }

    @Override
    public String code() {
        return name();
    }

    @Override
    public String typeUri() {
        return typeUri;
    }

    @Override
    public String defaultTitle() {
        return defaultTitle;
    }
}
