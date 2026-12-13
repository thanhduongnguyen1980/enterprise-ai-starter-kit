package com.enterprise.tfx.auth.domain;

public enum SessionStatus {
    ACTIVE,
    ROTATED,
    REVOKED,
    COMPROMISED,
    EXPIRED
}
