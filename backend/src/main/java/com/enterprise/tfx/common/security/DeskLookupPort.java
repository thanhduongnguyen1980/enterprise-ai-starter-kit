package com.enterprise.tfx.common.security;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only cross-module SPI for resolving Desk metadata owned by {@code auth/} (ADR-0008).
 * Keeps {@code referencedata/} and {@code fxdeal/} decoupled from {@code auth.*} internals.
 */
public interface DeskLookupPort {

    Optional<DeskReference> findById(UUID deskId);

    List<DeskReference> findAllActive();

    List<DeskReference> findAll();
}
