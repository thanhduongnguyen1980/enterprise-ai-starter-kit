package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.auth.domain.PermissionCatalog;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.LockModeType;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "username", nullable = false, unique = true, length = 64)
    private String username;

    @Column(name = "full_name", nullable = false, length = 128)
    private String fullName;

    @Column(name = "email", nullable = false, unique = true, length = 160)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private UserStatus status;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "locked_until_utc")
    private Instant lockedUntilUtc;

    @Column(name = "locked_at_utc")
    private Instant lockedAtUtc;

    @Column(name = "locked_by")
    private UUID lockedBy;

    @Column(name = "locked_reason", length = 500)
    private String lockedReason;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(name = "temp_password_expires_at_utc")
    private Instant tempPasswordExpiresAtUtc;

    @Column(name = "password_changed_at_utc")
    private Instant passwordChangedAtUtc;

    @Column(name = "last_login_at_utc")
    private Instant lastLoginAtUtc;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private Set<RoleEntity> roles = new LinkedHashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_desks",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "desk_id")
    )
    private Set<DeskEntity> desks = new LinkedHashSet<>();

    protected UserEntity() {
    }

    public UserEntity(
            UUID userId,
            String username,
            String fullName,
            String email,
            String passwordHash,
            UserStatus status,
            Instant now
    ) {
        this.userId = userId;
        this.username = username.trim().toLowerCase(Locale.ROOT);
        this.fullName = fullName;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.passwordHash = passwordHash;
        this.status = status;
        this.failedLoginAttempts = 0;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public boolean isDisabled() {
        return status == UserStatus.DISABLED;
    }

    public boolean isPermanentlyLocked() {
        return status == UserStatus.LOCKED && lockedUntilUtc == null;
    }

    public boolean isLockedAt(Instant now) {
        if (isPermanentlyLocked()) {
            return true;
        }
        if (lockedUntilUtc != null && now.isBefore(lockedUntilUtc)) {
            return true;
        }
        // Lockout has expired - clear it automatically
        if (lockedUntilUtc != null && !now.isBefore(lockedUntilUtc)) {
            clearExpiredLockout(now);
        }
        return false;
    }

    /**
     * Clears expired temporary lockout status.
     * Should be called before authentication checks to ensure expired lockouts are cleared.
     */
    public void clearExpiredLockout(Instant now) {
        if (lockedUntilUtc != null && !now.isBefore(lockedUntilUtc)) {
            this.failedLoginAttempts = 0;
            this.lockedUntilUtc = null;
            this.status = UserStatus.ACTIVE;
            this.updatedAtUtc = now;
        }
    }

    public UserLockType resolveLockTypeAt(Instant now) {
        // Clear expired lockout first
        clearExpiredLockout(now);
        
        if (isPermanentlyLocked()) {
            return UserLockType.PERMANENT_ADMIN;
        }
        if (lockedUntilUtc != null && now.isBefore(lockedUntilUtc)) {
            return UserLockType.TEMPORARY_BRUTE_FORCE;
        }
        return UserLockType.NONE;
    }

    public boolean isTemporaryPasswordExpiredAt(Instant now) {
        return mustChangePassword && tempPasswordExpiresAtUtc != null && !now.isBefore(tempPasswordExpiresAtUtc);
    }

    public void initializeCreatedBy(UUID actorId) {
        this.createdBy = actorId;
        this.updatedBy = actorId;
    }

    public void updateProfile(String newFullName, String newEmail, UUID actorId, Instant now) {
        this.fullName = newFullName.trim();
        this.email = newEmail.trim().toLowerCase(Locale.ROOT);
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public void adminLock(UUID actorId, String reason, Instant now) {
        this.status = UserStatus.LOCKED;
        this.lockedUntilUtc = null;
        this.lockedAtUtc = now;
        this.lockedBy = actorId;
        this.lockedReason = reason.trim();
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public void adminUnlock(UUID actorId, Instant now) {
        this.status = UserStatus.ACTIVE;
        this.failedLoginAttempts = 0;
        this.lockedUntilUtc = null;
        this.lockedAtUtc = null;
        this.lockedBy = null;
        this.lockedReason = null;
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public void applyTemporaryPassword(String encodedPasswordHash, Instant expiresAtUtc, UUID actorId, Instant now) {
        this.passwordHash = encodedPasswordHash;
        this.mustChangePassword = true;
        this.tempPasswordExpiresAtUtc = expiresAtUtc;
        this.passwordChangedAtUtc = now;
        // Clear temporary brute-force lockout if user forgot password, without ever overriding admin lock/disabled.
        if (this.status == UserStatus.LOCKED && this.lockedUntilUtc != null) {
            this.status = UserStatus.ACTIVE;
            this.failedLoginAttempts = 0;
            this.lockedUntilUtc = null;
        }
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public void changePassword(String encodedPasswordHash, Instant now) {
        this.passwordHash = encodedPasswordHash;
        this.mustChangePassword = false;
        this.tempPasswordExpiresAtUtc = null;
        this.passwordChangedAtUtc = now;
        this.updatedBy = this.userId;
        this.updatedAtUtc = now;
    }

    public void touchUpdatedBy(UUID actorId, Instant now) {
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    /**
     * Records a failed login attempt and transitions to LOCKED when maxAttempts is reached.
     *
     * @return true if this failure caused the account to become locked.
     */
    public boolean recordFailedLogin(Instant now, int maxAttempts, Duration lockDuration) {
        // Clear any expired lockout first
        clearExpiredLockout(now);

        this.failedLoginAttempts++;
        this.updatedAtUtc = now;

        if (this.failedLoginAttempts >= maxAttempts) {
            this.status = UserStatus.LOCKED;
            this.lockedUntilUtc = now.plus(lockDuration);
            return true;
        }
        return false;
    }

    public void recordSuccessfulLogin(Instant now) {
        this.failedLoginAttempts = 0;
        this.lockedUntilUtc = null;
        this.status = UserStatus.ACTIVE;
        this.lastLoginAtUtc = now;
        this.updatedAtUtc = now;
    }

    public void assignRoles(Set<RoleEntity> assignedRoles) {
        this.roles.clear();
        if (assignedRoles != null) {
            this.roles.addAll(assignedRoles);
        }
    }

    public void assignDesks(Set<DeskEntity> assignedDesks) {
        this.desks.clear();
        if (assignedDesks != null) {
            this.desks.addAll(assignedDesks);
        }
    }

    public Set<String> resolveRoleCodes() {
        return roles.stream()
                .filter(RoleEntity::isActive)
                .map(RoleEntity::getCode)
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public Set<String> resolveAuthorities() {
        Set<String> authorities = roles.stream()
                .filter(RoleEntity::isActive)
                .flatMap(role -> role.resolveActivePermissionCodes().stream())
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // AUDITOR_REQUIRED_FLOOR: If user has AUDITOR role, strip ALL write permissions
        // This enforces read-only access for AUDITOR role per governance policy
        if (authorities.contains("AUDITOR")) {
            authorities.removeAll(PermissionCatalog.ALL_WRITE_PERMISSIONS);
            // Ensure AUDIT_READ is always present for AUDITOR
            authorities.add("AUDIT_READ");
        }
        return authorities;
    }

    public Set<UUID> resolveDeskIds() {
        return desks.stream()
                .filter(DeskEntity::isActive)
                .map(DeskEntity::getDeskId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public List<DeskEntity> getActiveDesksSorted() {
        return desks.stream()
                .filter(DeskEntity::isActive)
                .sorted(Comparator.comparing(DeskEntity::getCode))
                .toList();
    }

    public String primaryRoleOrDefault() {
        return resolveRoleCodes().stream().findFirst().orElse("UNASSIGNED");
    }

    public UUID getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserStatus getStatus() {
        return status;
    }

    public int getFailedLoginAttempts() {
        return failedLoginAttempts;
    }

    public Instant getLockedUntilUtc() {
        return lockedUntilUtc;
    }

    public Instant getLockedAtUtc() {
        return lockedAtUtc;
    }

    public UUID getLockedBy() {
        return lockedBy;
    }

    public String getLockedReason() {
        return lockedReason;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public Instant getTempPasswordExpiresAtUtc() {
        return tempPasswordExpiresAtUtc;
    }

    public Instant getPasswordChangedAtUtc() {
        return passwordChangedAtUtc;
    }

    public Instant getLastLoginAtUtc() {
        return lastLoginAtUtc;
    }

    public Long getVersion() {
        return version;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAtUtc() {
        return createdAtUtc;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAtUtc() {
        return updatedAtUtc;
    }

    public Set<RoleEntity> getRoles() {
        return roles;
    }

    public Set<DeskEntity> getDesks() {
        return desks;
    }

    @Override
    public String toString() {
        return "UserEntity[userId=" + userId + ", username=" + username + ", status=" + status + "]";
    }
}
