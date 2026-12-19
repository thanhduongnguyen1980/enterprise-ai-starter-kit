package com.enterprise.tfx.referencedata.infrastructure;

import com.enterprise.tfx.referencedata.domain.CounterpartyEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CounterpartyRepository extends JpaRepository<CounterpartyEntity, UUID>, CounterpartyRepositoryCustom {

    Page<CounterpartyEntity> findByStatusOrderByCodeAsc(ReferenceDataStatus status, Pageable pageable);

    Page<CounterpartyEntity> findAllByOrderByCodeAsc(Pageable pageable);

    boolean existsByCodeIgnoreCase(String code);

    Optional<CounterpartyEntity> findByCounterpartyIdAndStatus(UUID counterpartyId, ReferenceDataStatus status);

    List<CounterpartyEntity> findByCounterpartyIdIn(Collection<UUID> counterpartyIds);

    default Optional<CounterpartyEntity> findActiveById(UUID counterpartyId) {
        return findByCounterpartyIdAndStatus(counterpartyId, ReferenceDataStatus.ACTIVE);
    }

    default Page<CounterpartyEntity> searchActive(String query, Pageable pageable) {
        return search(query, false, pageable);
    }

    default Page<CounterpartyEntity> search(String query, boolean includeInactive, Pageable pageable) {
        ReferenceDataStatus status = includeInactive ? null : ReferenceDataStatus.ACTIVE;
        if (query == null || query.isBlank()) {
            return includeInactive
                    ? findAllByOrderByCodeAsc(pageable)
                    : findByStatusOrderByCodeAsc(ReferenceDataStatus.ACTIVE, pageable);
        }
        String escaped = query.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        String pattern = "%" + escaped + "%";
        return searchByOptionalStatusAndPattern(status, pattern, pageable);
    }
}
