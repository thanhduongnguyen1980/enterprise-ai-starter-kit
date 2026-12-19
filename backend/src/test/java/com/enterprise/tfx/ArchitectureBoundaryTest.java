package com.enterprise.tfx;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Zero-dependency architectural boundary verification enforcing Modular Monolith module
 * isolation and 4-layer dependency DAG rules (ADR-0001 / docs/architecture/module-dependency-matrix.md).
 */
class ArchitectureBoundaryTest {

    private static final Path MAIN_JAVA_ROOT = Path.of("src/main/java/com/enterprise/tfx");
    private static final Path TEST_JAVA_ROOT = Path.of("src/test/java/com/enterprise/tfx");
    private static final Pattern IMPORT_PATTERN = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+);");

    @Test
    void commonModuleNeverDependsOnBusinessModules() throws IOException {
        List<String> violations = findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("common"),
                List.of(
                        "com.enterprise.tfx.auth.",
                        "com.enterprise.tfx.audit.",
                        "com.enterprise.tfx.limit.",
                        "com.enterprise.tfx.referencedata.",
                        "com.enterprise.tfx.fxdeal.",
                        "com.enterprise.tfx.fx."
                )
        );
        assertThat(violations)
                .as("common.* must remain business-module agnostic")
                .isEmpty();
    }

    @Test
    void auditModuleMainAndTestsNeverDependOnAuthOrOtherBusinessModules() throws IOException {
        List<String> forbidden = List.of(
                "com.enterprise.tfx.auth.",
                "com.enterprise.tfx.limit.",
                "com.enterprise.tfx.referencedata.",
                "com.enterprise.tfx.fxdeal.",
                "com.enterprise.tfx.fx."
        );
        List<String> mainViolations = findForbiddenImports(MAIN_JAVA_ROOT.resolve("audit"), forbidden);
        List<String> testViolations = findForbiddenImports(TEST_JAVA_ROOT.resolve("audit"), forbidden);

        assertThat(mainViolations)
                .as("audit main sources must not import auth/limit/fx")
                .isEmpty();
        assertThat(testViolations)
                .as("audit test sources must use common.security stubs instead of auth internals (ADD-03)")
                .isEmpty();
    }

    @Test
    void limitModuleNeverDependsOnAuthAuditFxDealOrRefDataInternals() throws IOException {
        List<String> violations = findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("limit"),
                List.of(
                        "com.enterprise.tfx.auth.",
                        "com.enterprise.tfx.fxdeal.",
                        "com.enterprise.tfx.referencedata.api.",
                        "com.enterprise.tfx.referencedata.domain.",
                        "com.enterprise.tfx.referencedata.infrastructure."
                )
        );
        assertThat(violations)
                .as("limit.* may only depend on common.*, audit public contracts, and referencedata.application public query port")
                .isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("limit/domain"),
                List.of(
                        "com.enterprise.tfx.limit.api.",
                        "com.enterprise.tfx.limit.application.",
                        "com.enterprise.tfx.limit.infrastructure.",
                        "com.enterprise.tfx.audit.",
                        "org.springframework.http.",
                        "org.springframework.web."
                )
        )).as("limit.domain must remain HTTP-free and inner-layer pure").isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("limit/api"),
                List.of("com.enterprise.tfx.limit.infrastructure.", "jakarta.persistence.", "com.enterprise.tfx.audit.")
        )).as("limit.api must not import infrastructure, JPA, or audit").isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("limit/application"),
                List.of("com.enterprise.tfx.limit.api.")
        )).as("limit.application must not import api").isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("limit/infrastructure"),
                List.of(
                        "com.enterprise.tfx.limit.api.",
                        "com.enterprise.tfx.limit.application.",
                        "com.enterprise.tfx.audit."
                )
        )).as("limit.infrastructure must not depend back on api/application or audit").isEmpty();
    }

    @Test
    void authDomainLayerIsFreeOfWebAndOuterLayerDependencies() throws IOException {
        List<String> violations = findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("auth/domain"),
                List.of(
                        "com.enterprise.tfx.auth.api.",
                        "com.enterprise.tfx.auth.application.",
                        "com.enterprise.tfx.auth.infrastructure.",
                        "org.springframework.http.",
                        "org.springframework.web."
                )
        );
        assertThat(violations)
                .as("auth.domain must not import outer layers or Spring Web/HTTP types")
                .isEmpty();
    }

    @Test
    void authApiLayerNeverDependsOnAuthInfrastructureOrRepositories() throws IOException {
        List<String> violations = findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("auth/api"),
                List.of(
                        "com.enterprise.tfx.auth.infrastructure.",
                        "jakarta.persistence."
                )
        );
        assertThat(violations)
                .as("auth.api must depend only on auth.application, auth.domain, and common")
                .isEmpty();
    }

    @Test
    void authApplicationLayerNeverDependsOnApiOrAuthPropertiesImplementation() throws IOException {
        List<String> violations = findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("auth/application"),
                List.of(
                        "com.enterprise.tfx.auth.api.",
                        "com.enterprise.tfx.auth.infrastructure.AuthProperties"
                )
        );
        assertThat(violations)
                .as("auth.application must not import auth.api or concrete AuthProperties")
                .isEmpty();
    }

    @Test
    void authInfrastructureNeverDependsOnApiOrApplicationEliminatingLayerCycles() throws IOException {
        List<String> violations = findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("auth/infrastructure"),
                List.of(
                        "com.enterprise.tfx.auth.api.",
                        "com.enterprise.tfx.auth.application."
                )
        );
        assertThat(violations)
                .as("auth.infrastructure must implement domain/common ports without depending back on application/api")
                .isEmpty();
    }

    @Test
    void referenceDataModuleRespectsBoundariesAndAcyclicLayers() throws IOException {
        List<String> moduleViolations = findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("referencedata"),
                List.of(
                        "com.enterprise.tfx.auth.",
                        "com.enterprise.tfx.limit.",
                        "com.enterprise.tfx.fxdeal."
                )
        );
        assertThat(moduleViolations)
                .as("referencedata.* must never import auth, limit, or fxdeal (ADR-0001 / ADR-0008)")
                .isEmpty();

        List<String> testViolations = findForbiddenImports(
                TEST_JAVA_ROOT.resolve("referencedata"),
                List.of("com.enterprise.tfx.auth.")
        );
        assertThat(testViolations)
                .as("referencedata tests must use common.security stubs instead of auth internals")
                .isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("referencedata/domain"),
                List.of(
                        "com.enterprise.tfx.referencedata.api.",
                        "com.enterprise.tfx.referencedata.application.",
                        "com.enterprise.tfx.referencedata.infrastructure.",
                        "org.springframework.http.",
                        "org.springframework.web."
                )
        )).as("referencedata.domain must remain HTTP-free and inner-layer pure").isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("referencedata/api"),
                List.of("com.enterprise.tfx.referencedata.infrastructure.", "jakarta.persistence.")
        )).as("referencedata.api must not import infrastructure or JPA").isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("referencedata/application"),
                List.of("com.enterprise.tfx.referencedata.api.")
        )).as("referencedata.application must not import api").isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("referencedata/infrastructure"),
                List.of(
                        "com.enterprise.tfx.referencedata.api.",
                        "com.enterprise.tfx.referencedata.application."
                )
        )).as("referencedata.infrastructure must not depend back on api/application").isEmpty();
    }

    @Test
    void fxDealModuleRespectsBoundariesAndAcyclicLayers() throws IOException {
        List<String> moduleViolations = findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("fxdeal"),
                List.of(
                        "com.enterprise.tfx.auth.",
                        "com.enterprise.tfx.referencedata.domain.",
                        "com.enterprise.tfx.referencedata.infrastructure.",
                        "com.enterprise.tfx.referencedata.api."
                )
        );
        assertThat(moduleViolations)
                .as("fxdeal.* must never import auth internals or referencedata non-public layers (ADR-0001 / ADR-0008)")
                .isEmpty();

        List<String> testViolations = findForbiddenImports(
                TEST_JAVA_ROOT.resolve("fxdeal"),
                List.of("com.enterprise.tfx.auth.")
        );
        assertThat(testViolations)
                .as("fxdeal tests must use common.security stubs instead of auth internals")
                .isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("fxdeal/domain"),
                List.of(
                        "com.enterprise.tfx.fxdeal.api.",
                        "com.enterprise.tfx.fxdeal.application.",
                        "com.enterprise.tfx.fxdeal.infrastructure.",
                        "org.springframework.http.",
                        "org.springframework.web."
                )
        )).as("fxdeal.domain must remain HTTP-free and inner-layer pure").isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("fxdeal/api"),
                List.of("com.enterprise.tfx.fxdeal.infrastructure.", "jakarta.persistence.")
        )).as("fxdeal.api must not import infrastructure or JPA").isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("fxdeal/application"),
                List.of("com.enterprise.tfx.fxdeal.api.")
        )).as("fxdeal.application must not import api").isEmpty();

        assertThat(findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("fxdeal/infrastructure"),
                List.of(
                        "com.enterprise.tfx.fxdeal.api.",
                        "com.enterprise.tfx.fxdeal.application."
                )
        )).as("fxdeal.infrastructure must not depend back on api/application").isEmpty();
    }

    @Test
    void controllersNeverInjectRepositoriesOrEntityManagerDirectly() throws IOException {
        List<String> violations = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(MAIN_JAVA_ROOT)) {
            List<Path> controllers = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith("Controller.java"))
                    .toList();
            for (Path controller : controllers) {
                for (String imported : extractImports(controller)) {
                    if (imported.endsWith("Repository") || imported.startsWith("jakarta.persistence.EntityManager")) {
                        violations.add(MAIN_JAVA_ROOT.relativize(controller) + " imports " + imported);
                    }
                }
            }
        }
        assertThat(violations)
                .as("Controllers must delegate through services rather than repositories")
                .isEmpty();
    }

    private List<String> findForbiddenImports(Path directory, List<String> forbiddenPrefixes) throws IOException {
        List<String> violations = new ArrayList<>();
        if (!Files.exists(directory)) {
            return violations;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            List<Path> javaFiles = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .toList();
            for (Path javaFile : javaFiles) {
                for (String imported : extractImports(javaFile)) {
                    for (String prefix : forbiddenPrefixes) {
                        if (imported.startsWith(prefix) || imported.equals(prefix)) {
                            violations.add(directory.relativize(javaFile) + " -> " + imported);
                        }
                    }
                }
            }
        }
        return violations;
    }

    private List<String> extractImports(Path javaFile) throws IOException {
        List<String> imports = new ArrayList<>();
        for (String line : Files.readAllLines(javaFile, StandardCharsets.UTF_8)) {
            Matcher matcher = IMPORT_PATTERN.matcher(line.trim());
            if (matcher.find()) {
                imports.add(matcher.group(1));
            }
        }
        return imports;
    }
}
