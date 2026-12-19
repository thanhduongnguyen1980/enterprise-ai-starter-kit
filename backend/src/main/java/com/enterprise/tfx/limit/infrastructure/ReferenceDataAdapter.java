package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.referencedata.application.CounterpartySpec;
import com.enterprise.tfx.referencedata.application.ReferenceDataQueryService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Adapter to access reference data from the referencedata module.
 * This respects module boundaries - limit module only depends on referencedata's public API.
 */
@Component
public class ReferenceDataAdapter {

    private final ReferenceDataQueryService referenceDataQueryService;

    public ReferenceDataAdapter(ReferenceDataQueryService referenceDataQueryService) {
        this.referenceDataQueryService = referenceDataQueryService;
    }

    /**
     * Find active VND reference rate for a currency.
     * Returns rate as: 1 {currency} = X VND
     */
    public Optional<BigDecimal> findActiveVndReferenceRate(String currencyCode) {
        if ("VND".equals(currencyCode)) {
            return Optional.of(BigDecimal.ONE);
        }
        return referenceDataQueryService.findActiveVndReferenceRate(currencyCode);
    }

    public CounterpartySpec getActiveCounterpartySpec(UUID counterpartyId) {
        return referenceDataQueryService.getActiveCounterpartySpec(counterpartyId);
    }

    public Map<UUID, CounterpartySpec> getCounterpartySpecsByIds(Collection<UUID> counterpartyIds) {
        return referenceDataQueryService.getCounterpartySpecsByIds(counterpartyIds);
    }

    public boolean isCurrencyActive(String currencyCode) {
        return referenceDataQueryService.isCurrencyActive(currencyCode);
    }
}