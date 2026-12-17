package com.enterprise.tfx.fxdeal.infrastructure;

import com.enterprise.tfx.fxdeal.domain.FxDealEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FxDealRepository extends JpaRepository<FxDealEntity, UUID> {

    @Query(value = "SELECT nextval('fx_deal_ref_seq')", nativeQuery = true)
    long nextDealRefSequence();
}
