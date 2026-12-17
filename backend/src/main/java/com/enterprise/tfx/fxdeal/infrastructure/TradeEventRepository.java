package com.enterprise.tfx.fxdeal.infrastructure;

import com.enterprise.tfx.fxdeal.domain.TradeEventEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TradeEventRepository extends JpaRepository<TradeEventEntity, UUID> {

    List<TradeEventEntity> findByDealIdOrderByOccurredAtUtcAsc(UUID dealId);
}
