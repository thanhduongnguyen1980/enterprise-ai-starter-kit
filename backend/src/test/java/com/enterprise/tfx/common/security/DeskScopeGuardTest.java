package com.enterprise.tfx.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.ForbiddenScopeException;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeskScopeGuardTest {

    private static final UUID DESK_HCM = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID DESK_HN = UUID.fromString("20000000-0000-4000-8000-000000000002");

    private final DeskScopeGuard guard = new DeskScopeGuard();

    @Test
    void requireDeskAccessAllowsAssignedDeskAndBlocksCrossDeskEvenWithGlobalRead() {
        AuthenticatedUser traderHcm = new AuthenticatedUser(
                UUID.randomUUID(),
                "trader_hcm01",
                Set.of("FO_TRADER"),
                Set.of("FX_DEAL_READ", "FX_DEAL_CREATE"),
                Set.of(DESK_HCM)
        );
        AuthenticatedUser riskOfficer = new AuthenticatedUser(
                UUID.randomUUID(),
                "risk_mo01",
                Set.of("MO_RISK"),
                Set.of("FX_DEAL_GLOBAL_READ"),
                Set.of()
        );

        assertThatCode(() -> guard.requireDeskAccess(traderHcm, DESK_HCM)).doesNotThrowAnyException();

        assertThatThrownBy(() -> guard.requireDeskAccess(traderHcm, DESK_HN))
                .isInstanceOf(ForbiddenScopeException.class)
                .satisfies(ex -> {
                    ForbiddenScopeException fse = (ForbiddenScopeException) ex;
                    assertThat(fse.getCategory()).isEqualTo(DomainErrorCategory.FORBIDDEN);
                    assertThat(fse.getErrorCode()).isEqualTo(CommonErrorCode.FORBIDDEN_DESK_SCOPE);
                });

        assertThatThrownBy(() -> guard.requireDeskAccess(riskOfficer, DESK_HCM))
                .isInstanceOf(ForbiddenScopeException.class);
    }

    @Test
    void requireDeskReadAccessAndFilterHonorGlobalReadAuthorities() {
        AuthenticatedUser traderHcm = new AuthenticatedUser(
                UUID.randomUUID(),
                "trader_hcm01",
                Set.of("FO_TRADER"),
                Set.of("REF_DATA_READ", "FX_DEAL_READ"),
                Set.of(DESK_HCM)
        );
        AuthenticatedUser auditor = new AuthenticatedUser(
                UUID.randomUUID(),
                "auditor01",
                Set.of("AUDITOR"),
                Set.of("REF_DATA_READ", "FX_DEAL_GLOBAL_READ"),
                Set.of()
        );
        AuthenticatedUser admin = new AuthenticatedUser(
                UUID.randomUUID(),
                "admin01",
                Set.of("SYSTEM_ADMIN"),
                Set.of("REF_DATA_READ", "BOOK_STP_UPDATE"),
                Set.of()
        );

        assertThatCode(() -> guard.requireDeskReadAccess(traderHcm, DESK_HCM, "FX_DEAL_GLOBAL_READ"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.requireDeskReadAccess(traderHcm, DESK_HN, "FX_DEAL_GLOBAL_READ"))
                .isInstanceOf(ForbiddenScopeException.class);
        assertThatCode(() -> guard.requireDeskReadAccess(auditor, DESK_HN, "FX_DEAL_GLOBAL_READ"))
                .doesNotThrowAnyException();

        assertThat(guard.resolveReadDeskFilter(traderHcm, "FX_DEAL_GLOBAL_READ", "BOOK_STP_UPDATE"))
                .contains(Set.of(DESK_HCM));
        assertThat(guard.resolveReadDeskFilter(auditor, "FX_DEAL_GLOBAL_READ", "BOOK_STP_UPDATE"))
                .isEmpty();
        assertThat(guard.resolveReadDeskFilter(admin, "FX_DEAL_GLOBAL_READ", "BOOK_STP_UPDATE"))
                .isEmpty();
    }
}
