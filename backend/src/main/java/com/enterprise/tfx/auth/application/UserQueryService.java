package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserSortField;
import com.enterprise.tfx.auth.infrastructure.DeskRepository;
import com.enterprise.tfx.auth.infrastructure.RoleRepository;
import com.enterprise.tfx.auth.infrastructure.UserSearchRepository;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only Administrative User Management queries (directory search, detail, role/desk catalogs, target sessions).
 */
@Service
public class UserQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserSearchRepository userSearchRepository;
    private final RoleRepository roleRepository;
    private final DeskRepository deskRepository;
    private final UserSessionService userSessionService;
    private final UserAccessGuard accessGuard;
    private final Clock clock;

    public UserQueryService(
            UserSearchRepository userSearchRepository,
            RoleRepository roleRepository,
            DeskRepository deskRepository,
            UserSessionService userSessionService,
            UserAccessGuard accessGuard,
            Clock clock
    ) {
        this.userSearchRepository = userSearchRepository;
        this.roleRepository = roleRepository;
        this.deskRepository = deskRepository;
        this.userSessionService = userSessionService;
        this.accessGuard = accessGuard;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserSummaryResponse> listUsers(
            AuthenticatedUser currentUser,
            UserSearchCriteria criteria
    ) {
        accessGuard.requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        if (criteria.page() < 0 || criteria.size() < 1 || criteria.size() > MAX_PAGE_SIZE) {
            throw new DomainException(
                    DomainErrorCategory.BAD_REQUEST,
                    CommonErrorCode.VALIDATION_ERROR,
                    "Invalid pagination parameters.",
                    List.of(new FieldValidationError("size", "size must be between 1 and " + MAX_PAGE_SIZE))
            );
        }

        Instant now = Instant.now(clock);
        UserSortField sortBy = criteria.sortBy() == null ? UserSortField.CREATED_AT_UTC : criteria.sortBy();
        Page<AdminUserSummaryResponse> page = userSearchRepository.search(
                criteria.query(),
                criteria.username(),
                criteria.email(),
                criteria.status(),
                criteria.roleCode(),
                criteria.deskId(),
                sortBy,
                criteria.ascending(),
                PageRequest.of(criteria.page(), criteria.size())
        ).map(user -> AdminUserSummaryResponse.from(user, now));

        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public AdminUserDetailResponse getUser(AuthenticatedUser currentUser, UUID targetUserId) {
        accessGuard.requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        Instant now = Instant.now(clock);
        UserEntity user = accessGuard.loadUserOrThrow(targetUserId);
        long activeSessionCount = userSessionService.countActiveSessions(targetUserId, now);
        return AdminUserDetailResponse.from(user, activeSessionCount, now);
    }

    @Transactional(readOnly = true)
    public List<RoleSummaryResponse> listRoles(AuthenticatedUser currentUser) {
        accessGuard.requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        return roleRepository.findAllByOrderByCodeAsc().stream()
                .map(RoleSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DeskDetailResponse> listDesks(AuthenticatedUser currentUser) {
        accessGuard.requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        return deskRepository.findAllByOrderByCodeAsc().stream()
                .map(DeskDetailResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserSessionResponse> listTargetUserSessions(AuthenticatedUser currentUser, UUID targetUserId) {
        accessGuard.requireAuthority(currentUser, RoleAuthorityRegistry.AUTHORITY_USER_READ);
        return userSessionService.listActiveSessionsForUser(currentUser, targetUserId);
    }
}
