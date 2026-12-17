package com.enterprise.tfx.fxdeal.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;

/**
 * Pure domain state machine governing Trade Lifecycle transitions (ADR-0003).
 */
public final class FxDealStateMachine {

    public void requireCanEdit(TradeLifecycleStatus current) {
        if (current != TradeLifecycleStatus.DRAFT) {
            throw invalidTransition(current, "edit (only DRAFT deals can be edited)");
        }
    }

    public void requireCanSubmit(TradeLifecycleStatus current) {
        if (current != TradeLifecycleStatus.DRAFT) {
            throw invalidTransition(current, "submit (only DRAFT deals can be submitted)");
        }
    }

    public void requireCanApprove(TradeLifecycleStatus current) {
        if (current != TradeLifecycleStatus.PENDING_APPROVAL) {
            throw invalidTransition(current, "approve (only PENDING_APPROVAL deals can be approved)");
        }
    }

    public void requireCanReject(TradeLifecycleStatus current) {
        if (current != TradeLifecycleStatus.PENDING_APPROVAL) {
            throw invalidTransition(current, "reject (only PENDING_APPROVAL deals can be rejected)");
        }
    }

    public void requireCanCancel(TradeLifecycleStatus current) {
        if (current != TradeLifecycleStatus.DRAFT
                && current != TradeLifecycleStatus.PENDING_APPROVAL
                && current != TradeLifecycleStatus.BOOKED) {
            throw invalidTransition(current, "cancel (only DRAFT, PENDING_APPROVAL, or BOOKED deals can be cancelled)");
        }
    }

    private static FxDealException invalidTransition(TradeLifecycleStatus current, String attemptedAction) {
        return new FxDealException(
                DomainErrorCategory.CONFLICT,
                FxDealErrorCode.INVALID_STATE_TRANSITION,
                "Cannot " + attemptedAction + " while deal status is " + current + "."
        );
    }
}
