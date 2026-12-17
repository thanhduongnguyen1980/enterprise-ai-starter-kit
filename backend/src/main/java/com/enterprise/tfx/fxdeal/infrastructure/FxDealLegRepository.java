package com.enterprise.tfx.fxdeal.infrastructure;

import com.enterprise.tfx.fxdeal.domain.FxDealLegEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FxDealLegRepository extends JpaRepository<FxDealLegEntity, UUID> {

    List<FxDealLegEntity> findByDealIdOrderByLegNumberAsc(UUID dealId);

    void deleteByDealId(UUID dealId);
}
