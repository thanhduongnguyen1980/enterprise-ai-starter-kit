package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.PermissionCatalog;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Startup fail-fast integrity check verifying that all canonical active permission codes
 * referenced by @PreAuthorize and domain guards exist in the database permissions catalog (ADR-0007).
 */
@Component
@ConditionalOnProperty(
        name = "tfx.auth.rbac.verify-catalog-on-startup",
        havingValue = "true",
        matchIfMissing = true
)
class PermissionCatalogIntegrityValidator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PermissionCatalogIntegrityValidator.class);

    private final PermissionRepository permissionRepository;

    PermissionCatalogIntegrityValidator(PermissionRepository permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        Set<String> dbActiveCodes = new HashSet<>(permissionRepository.findAllActiveCodes());
        List<String> missing = PermissionCatalog.ACTIVE_MVP_PERMISSIONS.stream()
                .filter(code -> !dbActiveCodes.contains(code))
                .sorted()
                .toList();

        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "RBAC permission catalog integrity failure: missing active DB permission codes: "
                            + String.join(", ", missing)
            );
        }

        log.info("rbacPermissionCatalogVerified activeCount={}", dbActiveCodes.size());
    }
}
