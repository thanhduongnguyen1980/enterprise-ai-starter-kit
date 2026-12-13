package com.enterprise.tfx.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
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

    @Column(name = "last_login_at_utc")
    private Instant lastLoginAtUtc;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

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

    public boolean isLockedAt(Instant now) {
        if (status == UserStatus.LOCKED && lockedUntilUtc == null) {
            return true;
        }
        return lockedUntilUtc != null && now.isBefore(lockedUntilUtc);
    }

    /**
     * Records a failed login attempt and transitions to LOCKED when maxAttempts is reached.
     *
     * @return true if this failure caused the account to become locked.
     */
    public boolean recordFailedLogin(Instant now, int maxAttempts, Duration lockDuration) {
        if (lockedUntilUtc != null && !now.isBefore(lockedUntilUtc)) {
            this.failedLoginAttempts = 0;
            this.lockedUntilUtc = null;
            this.status = UserStatus.ACTIVE;
        } else if (failedLoginAttempts > 0 && updatedAtUtc != null && updatedAtUtc.plus(lockDuration).isBefore(now)) {
            this.failedLoginAttempts = 0;
        }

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
                .map(RoleEntity::getCode)
                .sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public Set<String> resolveAuthorities() {
        return RoleAuthorityRegistry.resolveAuthorities(resolveRoleCodes());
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

    public Instant getLastLoginAtUtc() {
        return lastLoginAtUtc;
    }

    public Long getVersion() {
        return version;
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
