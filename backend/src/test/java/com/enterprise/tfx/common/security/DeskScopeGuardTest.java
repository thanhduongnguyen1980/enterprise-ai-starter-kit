package com.enterprise.tfx.common.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.api.MakerCheckerViolationException;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeskScopeGuardTest {

    private final DeskScopeGuard guard = new DeskScopeGuard();

    @Test
    void allowsSameDeskAccessAndBlocksCrossDeskAccess() {
        UUID deskHcm = UUID.randomUUID();
        UUID deskHn = UUID.randomUUID();
        AuthenticatedUser hcmTrader = new AuthenticatedUser(
                UUID.randomUUID(), "trader_hcm", Set.of("FO_TRADER"), Set.of("FX_DEAL_READ"), Set.of(deskHcm)
        );

        assertThatCode(() -> guard.assertCanReadDesk(hcmTrader, deskHcm)).doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.assertCanReadDesk(hcmTrader, deskHn))
                .isInstanceOf(ForbiddenScopeException.class);
    }

    @Test
    void allowsGlobalReadOnlyRoleAcrossDesksButBlocksMutation() {
        UUID deskHcm = UUID.randomUUID();
        AuthenticatedUser auditor = new AuthenticatedUser(
                UUID.randomUUID(), "auditor01", Set.of("AUDITOR"), Set.of(DeskScopeGuard.AUTHORITY_GLOBAL_READ), Set.of()
        );

        assertThatCode(() -> guard.assertCanReadDesk(auditor, deskHcm)).doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.assertCanMutateDesk(auditor, deskHcm))
                .isInstanceOf(ForbiddenScopeException.class);
    }

    @Test
    void blocksMakerFromSelfApprovingAndAllowsDifferentChecker() {
        UUID makerId = UUID.randomUUID();
        UUID checkerId = UUID.randomUUID();
        UUID deskHcm = UUID.randomUUID();
        AuthenticatedUser maker = new AuthenticatedUser(makerId, "maker", Set.of("FO_TRADER"), Set.of(), Set.of(deskHcm));
        AuthenticatedUser checker = new AuthenticatedUser(checkerId, "checker", Set.of("FO_SUPERVISOR"), Set.of(), Set.of(deskHcm));

        assertThatThrownBy(() -> guard.assertMakerCheckerDifferent(makerId, maker))
                .isInstanceOf(MakerCheckerViolationException.class);
        assertThatCode(() -> guard.assertMakerCheckerDifferent(makerId, checker))
                .doesNotThrowAnyException();
    }
}
