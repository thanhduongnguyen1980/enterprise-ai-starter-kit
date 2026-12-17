package com.enterprise.tfx.referencedata.application;

import java.util.UUID;

/**
 * Public cross-module immutable specification of an active counterparty.
 */
public record CounterpartySpec(
        UUID counterpartyId,
        String code,
        String legalName,
        String partyType
) {
}
