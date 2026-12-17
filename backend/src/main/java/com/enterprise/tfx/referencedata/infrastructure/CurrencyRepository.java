package com.enterprise.tfx.referencedata.infrastructure;

import com.enterprise.tfx.referencedata.domain.CurrencyEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CurrencyRepository extends JpaRepository<CurrencyEntity, String> {

    List<CurrencyEntity> findByStatusOrderByCodeAsc(ReferenceDataStatus status);

    default List<CurrencyEntity> findAllActive() {
        return findByStatusOrderByCodeAsc(ReferenceDataStatus.ACTIVE);
    }
}
