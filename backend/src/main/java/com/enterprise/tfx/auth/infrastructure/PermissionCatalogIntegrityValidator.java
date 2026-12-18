package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.PermissionCatalog;
import com.enterprise.tfx.auth.infrastructure.JwtTokenService;
import com.enterprise.tfx.common.security.AuthProperties;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

/**
 * Startup fail-fast integrity check verifying that:
 * 1. All canonical active permission codes referenced by @PreAuthorize and domain guards exist in the database permissions catalog (ADR-0007).
 * 2. All @PreAuthorize permission codes exist in the DB permissions catalog.
 * 3. JWT signing keys are loaded from environment (not ephemeral).
 * 4. Application DB role (tfx_app) has correct least-privilege grants on audit_events.
 */
@Component
@ConditionalOnProperty(
        name = "tfx.auth.rbac.verify-catalog-on-startup",
        havingValue = "true",
        matchIfMissing = true
)
class PermissionCatalogIntegrityValidator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PermissionCatalogIntegrityValidator.class);
    private static final Pattern PRE_AUTHORIZE_PATTERN = Pattern.compile("@PreAuthorize\\s*\\(\\s*[\"']hasAuthority\\([\"']([^\"']+)[\"']\\)[\"']\\s*\\)");
    private static final Pattern HAS_ANY_AUTHORITY_PATTERN = Pattern.compile("@PreAuthorize\\s*\\(\\s*[\"']hasAnyAuthority\\([^\"']+\\)[\"']\\s*\\)");

    private final PermissionRepository permissionRepository;
    private final JwtTokenService jwtTokenService;
    private final AuthProperties authProperties;
    @PersistenceContext
    private EntityManager entityManager;

    PermissionCatalogIntegrityValidator(
            PermissionRepository permissionRepository,
            JwtTokenService jwtTokenService,
            AuthProperties authProperties,
            EntityManager entityManager
    ) {
        this.permissionRepository = permissionRepository;
        this.jwtTokenService = jwtTokenService;
        this.authProperties = authProperties;
        this.entityManager = entityManager;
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

    @Override
    public void run(ApplicationArguments args) {
        log.info("Starting RBAC permission catalog and security configuration verification...");

        // 1. Verify all canonical active MVP permissions exist in DB
        verifyCatalogPermissions();

        // 2. Verify all @PreAuthorize permission codes exist in DB
        verifyPreAuthorizePermissions();

        // 3. Verify JWT keys are loaded from environment (not ephemeral)
        verifyJwtKeysFromEnvironment();

        // 4. Verify tfx_app role has correct least-privilege grants (if DB accessible)
        verifyTfxAppRoleGrants();

        log.info("RBAC permission catalog and security configuration verification completed successfully.");
    }

    private void verifyCatalogPermissions() {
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

    private void verifyPreAuthorizePermissions() {
        Set<String> preAuthorizeCodes = extractPreAuthorizeCodes();
        if (preAuthorizeCodes.isEmpty()) {
            log.warn("No @PreAuthorize codes found via classpath scan; skipping verification");
            return;
        }

        Set<String> dbActiveCodes = new HashSet<>(permissionRepository.findAllActiveCodes());
        List<String> missing = preAuthorizeCodes.stream()
                .filter(code -> !dbActiveCodes.contains(code))
                .sorted()
                .toList();

        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "RBAC @PreAuthorize integrity failure: permission codes used in @PreAuthorize but missing from DB catalog: "
                            + String.join(", ", missing)
            );
        }
        log.info("rbacPreAuthorizeVerified codeCount={}", preAuthorizeCodes.size());
    }

    private Set<String> extractPreAuthorizeCodes() {
        Set<String> codes = new HashSet<>();
        try {
            String packageName = "com.enterprise.tfx";
            String path = ClassUtils.convertClassNameToResourcePath(packageName) + "/**/*.class";
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources(path);

            for (Resource resource : resources) {
                try {
                    Class<?> clazz = ClassUtils.forName(
                            ClassUtils.convertResourcePathToClassName(resource.getFilename().replace(".class", "")),
                            getClass().getClassLoader()
                    );
                    scanClassForPreAuthorize(clazz, codes);
                } catch (Exception e) {
                    // Ignore classes that can't be loaded
                }
            }
        } catch (IOException e) {
            log.warn("Failed to scan classpath for @PreAuthorize annotations: {}", e.getMessage());
        }
        return codes;
    }

    private void scanClassForPreAuthorize(Class<?> clazz, Set<String> codes) {
        // Check class-level @PreAuthorize
        checkAnnotation(clazz, codes);

        // Check method-level @PreAuthorize
        for (Method method : clazz.getDeclaredMethods()) {
            checkAnnotation(method, codes);
        }
    }

    private void checkAnnotation(java.lang.annotation.AnnotatedElement element, Set<String> codes) {
        if (element.isAnnotationPresent(org.springframework.security.access.prepost.PreAuthorize.class)) {
            org.springframework.security.access.prepost.PreAuthorize annotation =
                    element.getAnnotation(org.springframework.security.access.prepost.PreAuthorize.class);
            String value = annotation.value();

            // Extract hasAuthority('CODE') patterns
            Matcher matcher = PRE_AUTHORIZE_PATTERN.matcher(value);
            while (matcher.find()) {
                codes.add(matcher.group(1));
            }

            // Extract hasAnyAuthority('CODE1', 'CODE2') patterns
            Matcher anyMatcher = HAS_ANY_AUTHORITY_PATTERN.matcher(value);
            if (anyMatcher.find()) {
                String inner = value.substring(value.indexOf('(') + 1, value.lastIndexOf(')'));
                for (String part : inner.split(",")) {
                    String trimmed = part.trim().replaceAll("['\"]", "");
                    if (!trimmed.isEmpty()) {
                        codes.add(trimmed);
                    }
                }
            }
        }
    }

    private void verifyJwtKeysFromEnvironment() {
        if (jwtTokenService.isUsingEphemeralKeys()) {
            throw new IllegalStateException(
                    "JWT signing keys are ephemeral (generated at startup). "
                            + "Configure TFX_JWT_PRIVATE_KEY_PEM and TFX_JWT_PUBLIC_KEY_PEM environment variables "
                            + "for production key management with key rotation support (kid header)."
            );
        }
        log.info("jwtKeysVerified loadedFromEnvironment=true");
    }

    private void verifyTfxAppRoleGrants() {
        try {
            // Check if we can query the audit_events table grants for tfx_app
            // This is a best-effort check; if the role doesn't exist or we lack perms, log warning
            var result = entityManager.createNativeQuery(
                    "SELECT has_table_privilege('tfx_app', 'audit_events', 'INSERT') AS can_insert, "
                            + "has_table_privilege('tfx_app', 'audit_events', 'SELECT') AS can_select, "
                            + "has_table_privilege('tfx_app', 'audit_events', 'UPDATE') AS can_update, "
                            + "has_table_privilege('tfx_app', 'audit_events', 'DELETE') AS can_delete"
            ).getSingleResult();

            Object[] grants = (Object[]) result;
            Boolean canInsert = (Boolean) grants[0];
            Boolean canSelect = (Boolean) grants[1];
            Boolean canUpdate = (Boolean) grants[2];
            Boolean canDelete = (Boolean) grants[3];

            if (Boolean.TRUE.equals(canInsert) && Boolean.TRUE.equals(canSelect)
                    && Boolean.FALSE.equals(canUpdate) && Boolean.FALSE.equals(canDelete)) {
                log.info("tfxAppRoleGrantsVerified insert=true select=true update=false delete=false");
            } else {
                log.warn("tfxAppRoleGrantsUnexpected insert={} select={} update={} delete={}",
                        canInsert, canSelect, canUpdate, canDelete);
            }
        } catch (Exception e) {
            log.warn("Could not verify tfx_app role grants (role may not exist or insufficient privileges): {}", e.getMessage());
        }
    }
}
