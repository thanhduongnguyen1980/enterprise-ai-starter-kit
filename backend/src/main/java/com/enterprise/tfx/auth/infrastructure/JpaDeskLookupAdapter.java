package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.common.security.DeskLookupPort;
import com.enterprise.tfx.common.security.DeskReference;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Read-only adapter exposing {@code auth.desks} to downstream modules through {@link DeskLookupPort} (ADR-0008).
 */
@Component
public class JpaDeskLookupAdapter implements DeskLookupPort {

    private final DeskRepository deskRepository;

    public JpaDeskLookupAdapter(DeskRepository deskRepository) {
        this.deskRepository = deskRepository;
    }

    @Override
    public Optional<DeskReference> findById(UUID deskId) {
        if (deskId == null) {
            return Optional.empty();
        }
        return deskRepository.findById(deskId).map(JpaDeskLookupAdapter::toReference);
    }

    @Override
    public List<DeskReference> findAllActive() {
        return deskRepository.findAllByOrderByCodeAsc().stream()
                .filter(DeskEntity::isActive)
                .map(JpaDeskLookupAdapter::toReference)
                .toList();
    }

    @Override
    public List<DeskReference> findAll() {
        return deskRepository.findAllByOrderByCodeAsc().stream()
                .map(JpaDeskLookupAdapter::toReference)
                .toList();
    }

    private static DeskReference toReference(DeskEntity entity) {
        return new DeskReference(
                entity.getDeskId(),
                entity.getCode(),
                entity.getName(),
                entity.getLegalEntityCode(),
                entity.getStatus()
        );
    }
}
