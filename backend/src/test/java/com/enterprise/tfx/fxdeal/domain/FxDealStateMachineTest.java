package com.enterprise.tfx.fxdeal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import org.junit.jupiter.api.Test;

class FxDealStateMachineTest {

    private final FxDealStateMachine stateMachine = new FxDealStateMachine();

    @Test
    void permitsValidLifecycleTransitionsAndRejectsIllegalOnesWith409() {
        assertThatCode(() -> stateMachine.requireCanEdit(TradeLifecycleStatus.DRAFT)).doesNotThrowAnyException();
        assertThatCode(() -> stateMachine.requireCanSubmit(TradeLifecycleStatus.DRAFT)).doesNotThrowAnyException();
        assertThatCode(() -> stateMachine.requireCanApprove(TradeLifecycleStatus.PENDING_APPROVAL)).doesNotThrowAnyException();
        assertThatCode(() -> stateMachine.requireCanReject(TradeLifecycleStatus.PENDING_APPROVAL)).doesNotThrowAnyException();
        assertThatCode(() -> stateMachine.requireCanCancel(TradeLifecycleStatus.DRAFT)).doesNotThrowAnyException();
        assertThatCode(() -> stateMachine.requireCanCancel(TradeLifecycleStatus.PENDING_APPROVAL)).doesNotThrowAnyException();
        assertThatCode(() -> stateMachine.requireCanCancel(TradeLifecycleStatus.BOOKED)).doesNotThrowAnyException();

        assertThatThrownBy(() -> stateMachine.requireCanEdit(TradeLifecycleStatus.PENDING_APPROVAL))
                .isInstanceOf(FxDealException.class)
                .satisfies(ex -> {
                    FxDealException fde = (FxDealException) ex;
                    assertThat(fde.getCategory()).isEqualTo(DomainErrorCategory.CONFLICT);
                    assertThat(fde.getErrorCode()).isEqualTo(FxDealErrorCode.INVALID_STATE_TRANSITION);
                });

        assertThatThrownBy(() -> stateMachine.requireCanApprove(TradeLifecycleStatus.BOOKED))
                .isInstanceOf(FxDealException.class);
        assertThatThrownBy(() -> stateMachine.requireCanCancel(TradeLifecycleStatus.REJECTED))
                .isInstanceOf(FxDealException.class);
        assertThatThrownBy(() -> stateMachine.requireCanCancel(TradeLifecycleStatus.CANCELLED))
                .isInstanceOf(FxDealException.class);
    }
}
