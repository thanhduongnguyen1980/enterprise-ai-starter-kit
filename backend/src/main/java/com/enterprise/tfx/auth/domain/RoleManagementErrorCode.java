package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.ErrorCode;

public enum RoleManagementErrorCode implements ErrorCode {
    ROLE_NOT_FOUND("https://errors.enterprise.internal/role-not-found", "Role Not Found"),
    ROLE_ALREADY_EXISTS("https://errors.enterprise.internal/role-already-exists", "Role Already Exists"),
    ROLE_IN_USE("https://errors.enterprise.internal/role-in-use", "Role In Use"),
    SYSTEM_ROLE_PROTECTED("https://errors.enterprise.internal/system-role-protected", "System Role Protected"),
    PERMISSION_SOD_VIOLATION(
            "https://errors.enterprise.internal/permission-sod-violation",
            "Permission Segregation of Duties Violation"
    ),
    UNKNOWN_PERMISSION_CODE("https://errors.enterprise.internal/unknown-permission-code", "Unknown Permission Code"),
    ROLE_INACTIVE("https://errors.enterprise.internal/role-inactive", "Role Inactive");

    private final String typeUri;
    private final String defaultTitle;

    RoleManagementErrorCode(String typeUri, String defaultTitle) {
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
