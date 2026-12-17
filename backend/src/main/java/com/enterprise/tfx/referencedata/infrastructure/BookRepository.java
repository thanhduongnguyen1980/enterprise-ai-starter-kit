package com.enterprise.tfx.referencedata.infrastructure;

import com.enterprise.tfx.referencedata.domain.BookEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookRepository extends JpaRepository<BookEntity, UUID> {

    List<BookEntity> findByStatusOrderByCodeAsc(ReferenceDataStatus status);

    default List<BookEntity> findAllActive() {
        return findByStatusOrderByCodeAsc(ReferenceDataStatus.ACTIVE);
    }

    List<BookEntity> findByDeskIdInAndStatusOrderByCodeAsc(Collection<UUID> deskIds, ReferenceDataStatus status);

    default List<BookEntity> findActiveByDeskIds(Collection<UUID> deskIds) {
        return findByDeskIdInAndStatusOrderByCodeAsc(deskIds, ReferenceDataStatus.ACTIVE);
    }

    Optional<BookEntity> findByBookIdAndStatus(UUID bookId, ReferenceDataStatus status);

    default Optional<BookEntity> findActiveById(UUID bookId) {
        return findByBookIdAndStatus(bookId, ReferenceDataStatus.ACTIVE);
    }
}
