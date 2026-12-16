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
    void limitModuleNeverDependsOnAuthOrAudit() throws IOException {
        List<String> violations = findForbiddenImports(
                MAIN_JAVA_ROOT.resolve("limit"),
                List.of("com.enterprise.tfx.auth.", "com.enterprise.tfx.audit.")
        );
        assertThat(violations)
                .as("limit.* must remain independent of auth/audit")
                .isEmpty();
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
