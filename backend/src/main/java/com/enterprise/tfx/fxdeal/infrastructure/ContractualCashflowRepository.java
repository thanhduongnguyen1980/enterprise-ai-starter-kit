package com.enterprise.tfx.fxdeal.infrastructure;

import com.enterprise.tfx.fxdeal.domain.ContractualCashflowEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContractualCashflowRepository extends JpaRepository<ContractualCashflowEntity, UUID> {

    List<ContractualCashflowEntity> findByDealIdOrderByDirectionDescCurrencyAsc(UUID dealId);
}
