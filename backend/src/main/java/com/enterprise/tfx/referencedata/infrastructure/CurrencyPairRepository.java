package com.enterprise.tfx.referencedata.infrastructure;

import com.enterprise.tfx.referencedata.domain.CurrencyPairEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CurrencyPairRepository extends JpaRepository<CurrencyPairEntity, UUID> {

    List<CurrencyPairEntity> findByStatusOrderBySymbolAsc(ReferenceDataStatus status);

    List<CurrencyPairEntity> findAllByOrderBySymbolAsc();

    boolean existsBySymbol(String symbol);

    default List<CurrencyPairEntity> findAllActive() {
        return findByStatusOrderBySymbolAsc(ReferenceDataStatus.ACTIVE);
    }

    Optional<CurrencyPairEntity> findBySymbolAndStatus(String symbol, ReferenceDataStatus status);

    default Optional<CurrencyPairEntity> findActiveBySymbol(String symbol) {
        return findBySymbolAndStatus(symbol, ReferenceDataStatus.ACTIVE);
    }
}
