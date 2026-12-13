package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.auth.domain.PasswordPolicyValidator;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Optional local-DEV seeder for the 9 synthetic personas documented in docs/HANDOFF.md.
 * Disabled by default; requires an externally supplied password meeting BR-AUTH-01 (zero hardcoded secrets).
 */
@Component
@ConditionalOnProperty(name = "tfx.auth.dev-seed.enabled", havingValue = "true")
public class DevUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevUserSeeder.class);

    private final AuthProperties authProperties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DeskRepository deskRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public DevUserSeeder(
            AuthProperties authProperties,
            UserRepository userRepository,
            RoleRepository roleRepository,
            DeskRepository deskRepository,
            PasswordEncoder passwordEncoder,
            Clock clock
    ) {
        this.authProperties = authProperties;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.deskRepository = deskRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String rawPassword = authProperties.devSeed().password();
        if (!PasswordPolicyValidator.isValid(rawPassword)) {
            throw new IllegalStateException(
                    "TFX_DEV_SEED_PASSWORD must be provided and satisfy BR-AUTH-01 (>= 12 chars with upper, lower, digit, special)."
            );
        }

        List<SyntheticAccount> accounts = List.of(
                new SyntheticAccount("30000000-0000-4000-8000-000000000001", "trader_hcm01", "Nguyen Minh An (Synthetic)", "trader.hcm01@tfx.local", "FO_TRADER", "FX_HCM"),
                new SyntheticAccount("30000000-0000-4000-8000-000000000002", "trader_hcm02", "Tran Gia Bao (Synthetic)", "trader.hcm02@tfx.local", "FO_TRADER", "FX_HCM"),
                new SyntheticAccount("30000000-0000-4000-8000-000000000003", "supervisor_hcm01", "Le Thu Ha (Synthetic)", "supervisor.hcm01@tfx.local", "FO_SUPERVISOR", "FX_HCM"),
                new SyntheticAccount("30000000-0000-4000-8000-000000000004", "trader_hn01", "Pham Quoc Huy (Synthetic)", "trader.hn01@tfx.local", "FO_TRADER", "FX_HN"),
                new SyntheticAccount("30000000-0000-4000-8000-000000000005", "supervisor_hn01", "Hoang Lan Anh (Synthetic)", "supervisor.hn01@tfx.local", "FO_SUPERVISOR", "FX_HN"),
                new SyntheticAccount("30000000-0000-4000-8000-000000000006", "risk_mo01", "Vo Duc Khanh (Synthetic)", "risk.mo01@tfx.local", "MO_RISK", null),
                new SyntheticAccount("30000000-0000-4000-8000-000000000007", "bo_ops01", "Dang Thao Vy (Synthetic)", "bo.ops01@tfx.local", "BO_OPERATOR", null),
                new SyntheticAccount("30000000-0000-4000-8000-000000000008", "auditor01", "Bui Quang Vinh (Synthetic)", "auditor01@tfx.local", "AUDITOR", null),
                new SyntheticAccount("30000000-0000-4000-8000-000000000009", "admin01", "Doan Hai Nam (Synthetic)", "admin01@tfx.local", "SYSTEM_ADMIN", null)
        );

        String encodedPassword = passwordEncoder.encode(rawPassword);
        Instant now = Instant.now(clock);
        int createdCount = 0;

        for (SyntheticAccount account : accounts) {
            if (userRepository.existsByUsernameIgnoreCase(account.username())) {
                continue;
            }
            RoleEntity role = roleRepository.findByCode(account.roleCode())
                    .orElseThrow(() -> new IllegalStateException("Missing seeded role: " + account.roleCode()));

            UserEntity user = new UserEntity(
                    UUID.fromString(account.userId()),
                    account.username(),
                    account.fullName(),
                    account.email(),
                    encodedPassword,
                    UserStatus.ACTIVE,
                    now
            );
            user.assignRoles(Set.of(role));
            if (account.deskCode() != null) {
                DeskEntity desk = deskRepository.findByCode(account.deskCode())
                        .orElseThrow(() -> new IllegalStateException("Missing seeded desk: " + account.deskCode()));
                user.assignDesks(Set.of(desk));
            }
            userRepository.save(user);
            createdCount++;
        }

        log.info("devUserSeedCompleted createdCount={}", createdCount);
    }

    private record SyntheticAccount(
            String userId,
            String username,
            String fullName,
            String email,
            String roleCode,
            String deskCode
    ) {
    }
}
