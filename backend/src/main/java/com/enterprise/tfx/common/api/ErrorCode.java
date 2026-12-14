package com.enterprise.tfx.common.api;

/**
 * Contract for RFC 7807 machine-readable error codes.
 * Each feature module defines its own enum implementing this interface so {@code common/}
 * never accumulates domain-specific error codes.
 */
public interface ErrorCode {

    String code();

    String typeUri();

    String defaultTitle();
}
