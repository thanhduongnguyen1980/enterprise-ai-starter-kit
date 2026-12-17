package com.enterprise.tfx.referencedata.infrastructure;

import com.enterprise.tfx.referencedata.domain.CounterpartyEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CounterpartyRepository extends JpaRepository<CounterpartyEntity, UUID> {

    Page<CounterpartyEntity> findByStatusOrderByCodeAsc(ReferenceDataStatus status, Pageable pageable);

    @Query("""
            SELECT c
            FROM CounterpartyEntity c
            WHERE c.status = :status
              AND (LOWER(c.code) LIKE :pattern OR LOWER(c.legalName) LIKE :pattern)
            ORDER BY c.code ASC
            """)
    Page<CounterpartyEntity> searchByStatusAndPattern(
            @Param("status") ReferenceDataStatus status,
            @Param("pattern") String pattern,
            Pageable pageable
    );

    default Page<CounterpartyEntity> searchActive(String query, Pageable pageable) {
        if (query == null || query.isBlank()) {
            return findByStatusOrderByCodeAsc(ReferenceDataStatus.ACTIVE, pageable);
        }
        String pattern = "%" + query.trim().toLowerCase() + "%";
        return searchByStatusAndPattern(ReferenceDataStatus.ACTIVE, pattern, pageable);
    }

    Optional<CounterpartyEntity> findByCounterpartyIdAndStatus(UUID counterpartyId, ReferenceDataStatus status);

    default Optional<CounterpartyEntity> findActiveById(UUID counterpartyId) {
        return findByCounterpartyIdAndStatus(counterpartyId, ReferenceDataStatus.ACTIVE);
    }
}
