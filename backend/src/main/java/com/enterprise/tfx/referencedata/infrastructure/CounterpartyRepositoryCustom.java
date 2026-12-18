package com.enterprise.tfx.referencedata.infrastructure;

import com.enterprise.tfx.referencedata.domain.CounterpartyEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CounterpartyRepositoryCustom {

    Page<CounterpartyEntity> searchByOptionalStatusAndPattern(
            ReferenceDataStatus status,
            String pattern,
            Pageable pageable
    );
}