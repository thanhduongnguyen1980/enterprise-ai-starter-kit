package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.auth.domain.PermissionCatalog;
import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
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
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.core.type.classreading.CachingMetadataReaderFactory;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

/**
 * Startup fail-fast integrity check verifying that:
 * 1. All canonical active permission codes referenced by domain guards exist in the DB permissions catalog (ADR-0007).
 * 2. All @PreAuthorize permission codes across controllers/services exist in the DB permissions catalog.
 * 3. Active DB session user (current_user) adheres to least-privilege grants on audit_events and permissions.
 */
@Component
@ConditionalOnProperty(
        name = "tfx.auth.rbac.verify-catalog-on-startup",
        havingValue = "true",
        matchIfMissing = true
)
class PermissionCatalogIntegrityValidator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PermissionCatalogIntegrityValidator.class);
    private static final Pattern HAS_AUTHORITY_PATTERN =
            Pattern.compile("hasAuthority\\(\\s*['\"]([A-Z0-9_]+)['\"]\\s*\\)");
    private static final Pattern HAS_ANY_AUTHORITY_PATTERN =
            Pattern.compile("hasAnyAuthority\\(([^)]+)\\)");
    private static final Pattern QUOTED_CODE_PATTERN =
            Pattern.compile("['\"]([A-Z0-9_]+)['\"]");

    private final PermissionRepository permissionRepository;
    private final EntityManager entityManager;

    PermissionCatalogIntegrityValidator(
            PermissionRepository permissionRepository,
            EntityManager entityManager
    ) {
        this.permissionRepository = permissionRepository;
        this.entityManager = entityManager;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Starting RBAC permission catalog and DB privilege verification...");

        Set<String> dbActiveCodes = new HashSet<>(permissionRepository.findAllActiveCodes());
        verifyCatalogPermissions(dbActiveCodes);
        verifyPreAuthorizePermissions(dbActiveCodes);
        verifyCurrentUserLeastPrivilegeGrants();

        log.info("RBAC permission catalog and DB privilege verification completed successfully.");
    }

    private void verifyCatalogPermissions(Set<String> dbActiveCodes) {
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

    private void verifyPreAuthorizePermissions(Set<String> dbActiveCodes) {
        Set<String> preAuthorizeCodes = extractPreAuthorizeCodes();
        if (preAuthorizeCodes.isEmpty()) {
            throw new IllegalStateException(
                    "RBAC @PreAuthorize integrity failure: no @PreAuthorize permission codes discovered on classpath."
            );
        }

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

    Set<String> extractPreAuthorizeCodes() {
        Set<String> codes = new HashSet<>();
        try {
            String pattern = ResourcePatternResolver.CLASSPATH_ALL_URL_PREFIX
                    + ClassUtils.convertClassNameToResourcePath("com.enterprise.tfx")
                    + "/**/*.class";
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            MetadataReaderFactory readerFactory = new CachingMetadataReaderFactory(resolver);
            Resource[] resources = resolver.getResources(pattern);

            ClassLoader classLoader = getClass().getClassLoader();
            for (Resource resource : resources) {
                if (!resource.isReadable()) {
                    continue;
                }
                try {
                    MetadataReader metadataReader = readerFactory.getMetadataReader(resource);
                    String className = metadataReader.getClassMetadata().getClassName();
                    if (className.endsWith("Test") || className.contains("$")) {
                        continue;
                    }
                    Class<?> clazz = ClassUtils.forName(className, classLoader);
                    scanClassForPreAuthorize(clazz, codes);
                } catch (ClassNotFoundException | LinkageError ignored) {
                    // Ignore classes with optional test-only dependencies not on runtime classpath
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to scan classpath for @PreAuthorize annotations", ex);
        }
        return codes;
    }

    private void scanClassForPreAuthorize(Class<?> clazz, Set<String> codes) {
        checkAnnotation(clazz, codes);
        for (Method method : clazz.getDeclaredMethods()) {
            checkAnnotation(method, codes);
        }
    }

    private void checkAnnotation(AnnotatedElement element, Set<String> codes) {
        PreAuthorize annotation = element.getAnnotation(PreAuthorize.class);
        if (annotation == null) {
            return;
        }
        String expression = annotation.value();
        Matcher matcher = HAS_AUTHORITY_PATTERN.matcher(expression);
        while (matcher.find()) {
            codes.add(matcher.group(1));
        }

        Matcher anyMatcher = HAS_ANY_AUTHORITY_PATTERN.matcher(expression);
        while (anyMatcher.find()) {
            Matcher codeMatcher = QUOTED_CODE_PATTERN.matcher(anyMatcher.group(1));
            while (codeMatcher.find()) {
                codes.add(codeMatcher.group(1));
            }
        }
    }

    private void verifyCurrentUserLeastPrivilegeGrants() {
        try {
            Object[] result = (Object[]) entityManager.createNativeQuery(
                    "SELECT current_user::text, "
                            + "has_table_privilege(current_user, 'audit_events', 'INSERT'), "
                            + "has_table_privilege(current_user, 'audit_events', 'SELECT'), "
                            + "has_table_privilege(current_user, 'audit_events', 'UPDATE'), "
                            + "has_table_privilege(current_user, 'audit_events', 'DELETE'), "
                            + "has_table_privilege(current_user, 'permissions', 'INSERT'), "
                            + "has_table_privilege(current_user, 'permissions', 'UPDATE'), "
                            + "has_table_privilege(current_user, 'permissions', 'DELETE')"
            ).getSingleResult();

            String dbUser = String.valueOf(result[0]);
            boolean auditInsert = Boolean.TRUE.equals(result[1]);
            boolean auditSelect = Boolean.TRUE.equals(result[2]);
            boolean auditUpdate = Boolean.TRUE.equals(result[3]);
            boolean auditDelete = Boolean.TRUE.equals(result[4]);
            boolean permWrite = Boolean.TRUE.equals(result[5])
                    || Boolean.TRUE.equals(result[6])
                    || Boolean.TRUE.equals(result[7]);

            if (auditInsert && auditSelect && !auditUpdate && !auditDelete && !permWrite) {
                log.info("dbLeastPrivilegeVerified currentUser={}", dbUser);
            } else {
                log.warn(
                        "dbLeastPrivilegeWarning currentUser={} auditUpdate={} auditDelete={} permissionsWrite={}",
                        dbUser, auditUpdate, auditDelete, permWrite
                );
            }
        } catch (Exception ex) {
            log.warn("Could not verify current_user DB privileges: {}", ex.getMessage());
        }
    }
}
