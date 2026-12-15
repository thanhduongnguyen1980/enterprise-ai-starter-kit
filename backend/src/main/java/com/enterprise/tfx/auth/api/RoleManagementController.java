package com.enterprise.tfx.auth.api;

import com.enterprise.tfx.auth.application.PermissionResponse;
import com.enterprise.tfx.auth.application.RoleDetailResponse;
import com.enterprise.tfx.auth.application.RoleManagementService;
import com.enterprise.tfx.auth.application.RoleQueryService;
import com.enterprise.tfx.auth.application.RoleSummaryResponse;
import com.enterprise.tfx.auth.application.UpdateRolePermissionsResponse;
import com.enterprise.tfx.auth.domain.RoleStatus;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.CurrentUserProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1")
public class RoleManagementController {

    private final RoleQueryService roleQueryService;
    private final RoleManagementService roleManagementService;
    private final CurrentUserProvider currentUserProvider;
    private final ClientMetadataSanitizer clientMetadataSanitizer;

    public RoleManagementController(
            RoleQueryService roleQueryService,
            RoleManagementService roleManagementService,
            CurrentUserProvider currentUserProvider,
            ClientMetadataSanitizer clientMetadataSanitizer
    ) {
        this.roleQueryService = roleQueryService;
        this.roleManagementService = roleManagementService;
        this.currentUserProvider = currentUserProvider;
        this.clientMetadataSanitizer = clientMetadataSanitizer;
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('ROLE_READ')")
    public ResponseEntity<List<PermissionResponse>> listPermissions(
            @RequestParam(defaultValue = "false") boolean includeInactive
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(roleQueryService.listPermissions(currentUser, includeInactive));
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('ROLE_READ')")
    public ResponseEntity<List<RoleSummaryResponse>> listRoles(
            @RequestParam(required = false) RoleStatus status
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(roleQueryService.listRoles(currentUser, status));
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('ROLE_CREATE')")
    public ResponseEntity<RoleDetailResponse> createRole(
            @Valid @RequestBody CreateRoleRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        RoleDetailResponse created = roleManagementService.createRole(
                currentUser,
                request.code(),
                request.name(),
                request.description(),
                request.reason(),
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        URI location = URI.create("/api/v1/roles/" + created.roleId());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/roles/{roleId}")
    @PreAuthorize("hasAuthority('ROLE_READ')")
    public ResponseEntity<RoleDetailResponse> getRole(@PathVariable UUID roleId) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(roleQueryService.getRole(currentUser, roleId));
    }

    @PutMapping("/roles/{roleId}")
    @PreAuthorize("hasAuthority('ROLE_UPDATE')")
    public ResponseEntity<RoleDetailResponse> updateRole(
            @PathVariable UUID roleId,
            @Valid @RequestBody UpdateRoleRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        RoleDetailResponse updated = roleManagementService.updateRole(
                currentUser,
                roleId,
                request.name(),
                request.description(),
                request.status(),
                request.reason(),
                request.expectedVersion(),
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        return ResponseEntity.ok(updated);
    }

    @PutMapping("/roles/{roleId}/permissions")
    @PreAuthorize("hasAuthority('ROLE_PERMISSION_UPDATE')")
    public ResponseEntity<UpdateRolePermissionsResponse> updateRolePermissions(
            @PathVariable UUID roleId,
            @Valid @RequestBody UpdateRolePermissionsRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        UpdateRolePermissionsResponse updated = roleManagementService.updateRolePermissions(
                currentUser,
                roleId,
                request.permissionCodes(),
                request.reason(),
                request.expectedVersion(),
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/roles/{roleId}")
    @PreAuthorize("hasAuthority('ROLE_DELETE')")
    public ResponseEntity<Void> deleteRole(
            @PathVariable UUID roleId,
            @RequestParam @Min(0) long expectedVersion,
            @RequestParam @NotBlank @Size(min = 3, max = 500) String reason,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        roleManagementService.deleteRole(
                currentUser,
                roleId,
                expectedVersion,
                reason,
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        return ResponseEntity.noContent().build();
    }
}
