package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserSortField;
import com.enterprise.tfx.auth.domain.UserStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

/**
 * Two-step paginated search for {@link UserEntity} using correlated EXISTS subqueries for role/desk filters
 * to avoid Hibernate HHH90003004 in-memory pagination and PostgreSQL SELECT DISTINCT + ORDER BY errors.
 */
@Repository
public class UserSearchRepository {

    private static final char LIKE_ESCAPE_CHAR = '\\';

    private final EntityManager entityManager;
    private final UserRepository userRepository;

    public UserSearchRepository(EntityManager entityManager, UserRepository userRepository) {
        this.entityManager = entityManager;
        this.userRepository = userRepository;
    }

    public Page<UserEntity> search(
            String query,
            String username,
            String email,
            UserStatus status,
            String roleCode,
            UUID deskId,
            UserSortField sortField,
            boolean ascending,
            Pageable pageable
    ) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        // Step 1: Fetch page of ordered userIds with database-level LIMIT/OFFSET
        CriteriaQuery<UUID> idQuery = cb.createQuery(UUID.class);
        Root<UserEntity> root = idQuery.from(UserEntity.class);
        List<Predicate> predicates = buildPredicates(
                cb, idQuery, root, query, username, email, status, roleCode, deskId
        );
        idQuery.select(root.get("userId"));
        idQuery.where(predicates.toArray(Predicate[]::new));

        Order primaryOrder = ascending
                ? cb.asc(root.get(sortField.entityProperty()))
                : cb.desc(root.get(sortField.entityProperty()));
        Order tieBreaker = ascending ? cb.asc(root.get("userId")) : cb.desc(root.get("userId"));
        idQuery.orderBy(primaryOrder, tieBreaker);

        TypedQuery<UUID> typedIdQuery = entityManager.createQuery(idQuery);
        typedIdQuery.setFirstResult((int) pageable.getOffset());
        typedIdQuery.setMaxResults(pageable.getPageSize());
        List<UUID> pageIds = typedIdQuery.getResultList();

        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<UserEntity> countRoot = countQuery.from(UserEntity.class);
        List<Predicate> countPredicates = buildPredicates(
                cb, countQuery, countRoot, query, username, email, status, roleCode, deskId
        );
        countQuery.select(cb.count(countRoot));
        countQuery.where(countPredicates.toArray(Predicate[]::new));
        long total = entityManager.createQuery(countQuery).getSingleResult();

        if (pageIds.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, total);
        }

        // Step 2: Hydrate roles & desks for at most 100 IDs and preserve exact SQL sort order
        List<UserEntity> hydrated = userRepository.findWithRolesAndDesksByUserIdIn(pageIds);
        Map<UUID, UserEntity> byId = new LinkedHashMap<>();
        for (UserEntity entity : hydrated) {
            byId.put(entity.getUserId(), entity);
        }
        List<UserEntity> ordered = new ArrayList<>(pageIds.size());
        for (UUID id : pageIds) {
            UserEntity entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return new PageImpl<>(ordered, pageable, total);
    }

    private List<Predicate> buildPredicates(
            CriteriaBuilder cb,
            CriteriaQuery<?> parentQuery,
            Root<UserEntity> root,
            String query,
            String username,
            String email,
            UserStatus status,
            String roleCode,
            UUID deskId
    ) {
        List<Predicate> predicates = new ArrayList<>();

        if (query != null && !query.isBlank()) {
            String pattern = toContainsPattern(query);
            predicates.add(cb.or(
                    cb.like(cb.lower(root.get("username")), pattern, LIKE_ESCAPE_CHAR),
                    cb.like(cb.lower(root.get("fullName")), pattern, LIKE_ESCAPE_CHAR),
                    cb.like(cb.lower(root.get("email")), pattern, LIKE_ESCAPE_CHAR)
            ));
        }
        if (username != null && !username.isBlank()) {
            predicates.add(cb.like(cb.lower(root.get("username")), toContainsPattern(username), LIKE_ESCAPE_CHAR));
        }
        if (email != null && !email.isBlank()) {
            predicates.add(cb.like(cb.lower(root.get("email")), toContainsPattern(email), LIKE_ESCAPE_CHAR));
        }
        if (status != null) {
            predicates.add(cb.equal(root.get("status"), status));
        }
        if (roleCode != null && !roleCode.isBlank()) {
            Subquery<UUID> roleSubquery = parentQuery.subquery(UUID.class);
            Root<UserEntity> subUser = roleSubquery.from(UserEntity.class);
            Join<UserEntity, RoleEntity> roleJoin = subUser.join("roles");
            roleSubquery.select(subUser.get("userId"))
                    .where(
                            cb.equal(subUser.get("userId"), root.get("userId")),
                            cb.equal(cb.upper(roleJoin.get("code")), roleCode.trim().toUpperCase(Locale.ROOT))
                    );
            predicates.add(cb.exists(roleSubquery));
        }
        if (deskId != null) {
            Subquery<UUID> deskSubquery = parentQuery.subquery(UUID.class);
            Root<UserEntity> subUser = deskSubquery.from(UserEntity.class);
            Join<UserEntity, DeskEntity> deskJoin = subUser.join("desks");
            deskSubquery.select(subUser.get("userId"))
                    .where(
                            cb.equal(subUser.get("userId"), root.get("userId")),
                            cb.equal(deskJoin.get("deskId"), deskId)
                    );
            predicates.add(cb.exists(deskSubquery));
        }
        return predicates;
    }

    private static String toContainsPattern(String raw) {
        String normalized = raw.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + normalized + "%";
    }
}
