package com.enterprise.tfx.auth.domain;

public enum PermissionPolicy {
    LOCKED_CORE_ADMIN,
    LOCKED_READ_ONLY,
    MODIFIABLE_WITH_SOD,
    CUSTOM
}
