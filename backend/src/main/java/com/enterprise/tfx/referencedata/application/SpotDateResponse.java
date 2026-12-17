package com.enterprise.tfx.referencedata.application;

import java.time.LocalDate;

public record SpotDateResponse(
        String currencyPair,
        LocalDate tradeDate,
        LocalDate spotValueDate,
        int spotLagDays,
        String rollConvention
) {
}
