package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.PermissionCatalog;
import com.enterprise.tfx.auth.domain.PermissionEntity;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.RoleStatus;
import com.enterprise.tfx.auth.infrastructure.PermissionRepository;
import com.enterprise.tfx.auth.infrastructure.RoleRepository;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only Dynamic RBAC queries (canonical permission catalog, role list, role detail).
 */
@Service
public class RoleQueryService {

    private final PermissionRepository permissionRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final UserSessionService userSessionService;
    private final RoleAccessGuard accessGuard;
    private final Clock clock;

    public RoleQueryService(
            PermissionRepository permissionRepository,
            RoleRepository roleRepository,
            UserRepository userRepository,
            UserSessionService userSessionService,
            RoleAccessGuard accessGuard,
            Clock clock
    ) {
        this.permissionRepository = permissionRepository;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.userSessionService = userSessionService;
        this.accessGuard = accessGuard;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PermissionResponse> listPermissions(AuthenticatedUser currentUser, boolean includeInactive) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.ROLE_READ);
        List<PermissionEntity> entities = includeInactive
                ? permissionRepository.findAllActiveOrderByResourceAndAction()
                : permissionRepository.findByActiveTrueOrderByResourceAscCodeAsc();
        return entities.stream().map(PermissionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<RoleSummaryResponse> listRoles(AuthenticatedUser currentUser, RoleStatus statusFilter) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.ROLE_READ);
        List<RoleEntity> roles = statusFilter == null
                ? roleRepository.findAllByOrderByCodeAsc()
                : roleRepository.findByStatusOrderByCodeAsc(statusFilter);
        Map<UUID, Long> assignedCounts = accessGuard.loadAssignedUserCountsByRoleId();
        return roles.stream()
                .map(role -> RoleSummaryResponse.from(role, assignedCounts.getOrDefault(role.getRoleId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public RoleDetailResponse getRole(AuthenticatedUser currentUser, UUID roleId) {
        accessGuard.requireAuthority(currentUser, PermissionCatalog.ROLE_READ);
        RoleEntity role = accessGuard.loadRoleWithPermissionsOrThrow(roleId);
        Instant now = Instant.now(clock);
        long assignedUsers = userRepository.countAllUsersByRoleId(roleId);
        long activeSessions = userSessionService.countActiveSessionsByRoleId(roleId, now);
        return RoleDetailResponse.from(role, assignedUsers, activeSessions);
    }
}
