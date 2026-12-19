package com.enterprise.tfx.fxdeal.application;

import java.util.List;

/**
 * Lightweight actionable 4-eyes Maker-Checker queue summary for header notification badge and preview popover.
 */
public record PendingApprovalSummaryResponse(
        long pendingCount,
        List<FxDealSummaryResponse> items
) {
}
