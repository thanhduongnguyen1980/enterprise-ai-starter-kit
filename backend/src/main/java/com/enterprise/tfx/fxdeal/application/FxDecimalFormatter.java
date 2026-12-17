package com.enterprise.tfx.fxdeal.application;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class FxDecimalFormatter {

    private FxDecimalFormatter() {
    }

    static String formatAmount(BigDecimal value, String currencyCode) {
        if (value == null) {
            return null;
        }
        int targetScale = ("VND".equals(currencyCode) || "JPY".equals(currencyCode)) ? 0 : 2;
        BigDecimal stripped = value.stripTrailingZeros();
        int effectiveScale = Math.max(0, stripped.scale());
        int finalScale = Math.max(targetScale, effectiveScale);
        return value.setScale(finalScale, RoundingMode.HALF_UP).toPlainString();
    }

    static String formatRate(BigDecimal rate) {
        if (rate == null) {
            return null;
        }
        return rate.setScale(6, RoundingMode.HALF_UP).toPlainString();
    }
}
