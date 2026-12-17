package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.referencedata.domain.CounterpartyEntity;
import java.util.UUID;

public record CounterpartyResponse(
        UUID counterpartyId,
        String code,
        String legalName,
        String bicCode,
        String partyType,
        String riskRating,
        String status,
        long version
) {
    public static CounterpartyResponse from(CounterpartyEntity entity) {
        return new CounterpartyResponse(
                entity.getCounterpartyId(),
                entity.getCode(),
                entity.getLegalName(),
                entity.getBicCode(),
                entity.getPartyType(),
                entity.getRiskRating(),
                entity.getStatus().name(),
                entity.getVersion() == null ? 0L : entity.getVersion()
        );
    }
}
