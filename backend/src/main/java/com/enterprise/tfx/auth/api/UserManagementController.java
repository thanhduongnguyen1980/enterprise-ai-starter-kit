package com.enterprise.tfx.auth.api;

import com.enterprise.tfx.auth.application.AdminUserDetailResponse;
import com.enterprise.tfx.auth.application.AdminUserSummaryResponse;
import com.enterprise.tfx.auth.application.CreateUserResponse;
import com.enterprise.tfx.auth.application.DeskDetailResponse;
import com.enterprise.tfx.auth.application.ResetUserPasswordResponse;
import com.enterprise.tfx.auth.application.RoleSummaryResponse;
import com.enterprise.tfx.auth.application.UserManagementService;
import com.enterprise.tfx.auth.application.UserQueryService;
import com.enterprise.tfx.auth.application.UserSearchCriteria;
import com.enterprise.tfx.auth.application.UserSessionResponse;
import com.enterprise.tfx.auth.domain.UserSortField;
import com.enterprise.tfx.auth.domain.UserStatus;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.CurrentUserProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserManagementController {

    private final UserManagementService userManagementService;
    private final UserQueryService userQueryService;
    private final CurrentUserProvider currentUserProvider;
    private final ClientMetadataSanitizer clientMetadataSanitizer;

    public UserManagementController(
            UserManagementService userManagementService,
            UserQueryService userQueryService,
            CurrentUserProvider currentUserProvider,
            ClientMetadataSanitizer clientMetadataSanitizer
    ) {
        this.userManagementService = userManagementService;
        this.userQueryService = userQueryService;
        this.currentUserProvider = currentUserProvider;
        this.clientMetadataSanitizer = clientMetadataSanitizer;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USER_READ')")
    public ResponseEntity<PageResponse<AdminUserSummaryResponse>> listUsers(
            @RequestParam(required = false) @Size(max = 128) String query,
            @RequestParam(required = false) @Size(max = 64) String username,
            @RequestParam(required = false) @Size(max = 160) String email,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) @Size(max = 32) String roleCode,
            @RequestParam(required = false) UUID deskId,
            @RequestParam(defaultValue = "createdAtUtc") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        UserSortField parsedSortBy = UserSortField.fromApiName(sortBy);
        boolean ascending = parseSortDirection(sortDir);
        UserSearchCriteria criteria = new UserSearchCriteria(
                query, username, email, status, roleCode, deskId, parsedSortBy, ascending, page, size
        );
        return ResponseEntity.ok(userQueryService.listUsers(currentUser, criteria));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_CREATE')")
    public ResponseEntity<CreateUserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        CreateUserResponse created = userManagementService.createUser(
                currentUser,
                request.username(),
                request.fullName(),
                request.email(),
                request.roleCodes(),
                request.deskIds(),
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        URI location = URI.create("/api/v1/users/" + created.user().userId());
        return ResponseEntity.created(location)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(created);
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('USER_READ')")
    public ResponseEntity<List<RoleSummaryResponse>> listRoles() {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(userQueryService.listRoles(currentUser));
    }

    @GetMapping("/desks")
    @PreAuthorize("hasAuthority('USER_READ')")
    public ResponseEntity<List<DeskDetailResponse>> listDesks() {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(userQueryService.listDesks(currentUser));
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasAuthority('USER_READ')")
    public ResponseEntity<AdminUserDetailResponse> getUser(@PathVariable UUID userId) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(userQueryService.getUser(currentUser, userId));
    }

    @PutMapping("/{userId}")
    @PreAuthorize("hasAuthority('USER_UPDATE')")
    public ResponseEntity<AdminUserDetailResponse> updateUser(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        AdminUserDetailResponse updated = userManagementService.updateUser(
                currentUser,
                userId,
                request.fullName(),
                request.email(),
                request.deskIds(),
                request.expectedVersion(),
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        return ResponseEntity.ok(updated);
    }

    @PutMapping("/{userId}/roles")
    @PreAuthorize("hasAuthority('USER_ROLE_ASSIGN')")
    public ResponseEntity<AdminUserDetailResponse> updateUserRoles(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserRolesRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        AdminUserDetailResponse updated = userManagementService.updateUserRoles(
                currentUser,
                userId,
                request.roleCodes(),
                request.deskIds(),
                request.reason(),
                request.expectedVersion(),
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{userId}/lock")
    @PreAuthorize("hasAuthority('USER_LOCK')")
    public ResponseEntity<AdminUserDetailResponse> lockUser(
            @PathVariable UUID userId,
            @Valid @RequestBody UserStatusActionRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        AdminUserDetailResponse locked = userManagementService.lockUser(
                currentUser,
                userId,
                request.reason(),
                request.expectedVersion(),
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        return ResponseEntity.ok(locked);
    }

    @PostMapping("/{userId}/unlock")
    @PreAuthorize("hasAuthority('USER_LOCK')")
    public ResponseEntity<AdminUserDetailResponse> unlockUser(
            @PathVariable UUID userId,
            @Valid @RequestBody UserStatusActionRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        AdminUserDetailResponse unlocked = userManagementService.unlockUser(
                currentUser,
                userId,
                request.reason(),
                request.expectedVersion(),
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        return ResponseEntity.ok(unlocked);
    }

    @PostMapping("/{userId}/reset-password")
    @PreAuthorize("hasAuthority('USER_PASSWORD_RESET')")
    public ResponseEntity<ResetUserPasswordResponse> resetUserPassword(
            @PathVariable UUID userId,
            @Valid @RequestBody UserStatusActionRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        ResetUserPasswordResponse response = userManagementService.resetUserPassword(
                currentUser,
                userId,
                request.reason(),
                request.expectedVersion(),
                ClientContextResolver.resolve(servletRequest, clientMetadataSanitizer)
        );
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(response);
    }

    @GetMapping("/{userId}/sessions")
    @PreAuthorize("hasAuthority('SESSION_GLOBAL_READ')")
    public ResponseEntity<List<UserSessionResponse>> listTargetUserSessions(@PathVariable UUID userId) {
        AuthenticatedUser currentUser = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(userQueryService.listTargetUserSessions(currentUser, userId));
    }

    private boolean parseSortDirection(String rawSortDir) {
        String normalized = rawSortDir == null ? "DESC" : rawSortDir.trim().toUpperCase(Locale.ROOT);
        if ("ASC".equals(normalized)) {
            return true;
        }
        if ("DESC".equals(normalized)) {
            return false;
        }
        throw new DomainException(
                DomainErrorCategory.BAD_REQUEST,
                CommonErrorCode.VALIDATION_ERROR,
                "Unsupported sortDir value. Allowed values: ASC, DESC.",
                List.of(new FieldValidationError("sortDir", "must be ASC or DESC"))
        );
    }
}
