package com.enterprise.tfx.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.auth.domain.PermissionCatalog;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

class PermissionCatalogIntegrityValidatorTest {

    @Test
    void extractsPreAuthorizeCodesAndPassesWhenDbCatalogMatches() {
        PermissionRepository permissionRepository = mock(PermissionRepository.class);
        EntityManager entityManager = mock(EntityManager.class);
        when(permissionRepository.findAllActiveCodes())
                .thenReturn(List.copyOf(PermissionCatalog.ACTIVE_MVP_PERMISSIONS));

        PermissionCatalogIntegrityValidator validator =
                new PermissionCatalogIntegrityValidator(permissionRepository, entityManager);

        Set<String> extracted = validator.extractPreAuthorizeCodes();
        assertThat(extracted)
                .isNotEmpty()
                .contains("FX_DEAL_CREATE", "FX_DEAL_APPROVE", "AUDIT_READ", "USER_READ", "ROLE_READ");

        validator.run(new DefaultApplicationArguments());
    }

    @Test
    void failsStartupWhenAnyPreAuthorizeCodeIsMissingFromDbCatalog() {
        PermissionRepository permissionRepository = mock(PermissionRepository.class);
        EntityManager entityManager = mock(EntityManager.class);
        List<String> incomplete = PermissionCatalog.ACTIVE_MVP_PERMISSIONS.stream()
                .filter(code -> !"FX_DEAL_APPROVE".equals(code))
                .toList();
        when(permissionRepository.findAllActiveCodes()).thenReturn(incomplete);

        PermissionCatalogIntegrityValidator validator =
                new PermissionCatalogIntegrityValidator(permissionRepository, entityManager);

        assertThatThrownBy(() -> validator.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FX_DEAL_APPROVE");
    }
}
