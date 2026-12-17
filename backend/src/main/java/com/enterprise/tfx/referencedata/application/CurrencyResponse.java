package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.referencedata.domain.CurrencyEntity;

public record CurrencyResponse(
        String code,
        String name,
        int decimalScale,
        String defaultCalendarCode,
        String status
) {
    public static CurrencyResponse from(CurrencyEntity entity) {
        return new CurrencyResponse(
                entity.getCode(),
                entity.getName(),
                entity.getDecimalScale(),
                entity.getDefaultCalendarCode(),
                entity.getStatus().name()
        );
    }
}
