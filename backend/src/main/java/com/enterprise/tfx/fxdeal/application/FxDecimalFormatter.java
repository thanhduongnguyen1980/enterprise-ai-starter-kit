package com.enterprise.tfx.fxdeal.application;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class FxDecimalFormatter {

    private static final int DEFAULT_RATE_SCALE = 6;

    private FxDecimalFormatter() {
    }

    static BigDecimal normalizeAmount(BigDecimal value, String currencyCode) {
        if (value == null) {
            return null;
        }
        int targetScale = ("VND".equals(currencyCode) || "JPY".equals(currencyCode) || "KRW".equals(currencyCode)
                || "IDR".equals(currencyCode)) ? 0 : 2;
        return normalizeAmount(value, targetScale);
    }

    static BigDecimal normalizeAmount(BigDecimal value, int targetScale) {
        if (value == null) {
            return null;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        int effectiveScale = Math.max(0, stripped.scale());
        int finalScale = Math.max(targetScale, effectiveScale);
        return value.setScale(finalScale, RoundingMode.HALF_UP);
    }

    static BigDecimal normalizeRate(BigDecimal rate) {
        return normalizeRate(rate, DEFAULT_RATE_SCALE);
    }

    static BigDecimal normalizeRate(BigDecimal rate, int rateScale) {
        if (rate == null) {
            return null;
        }
        return rate.setScale(rateScale, RoundingMode.HALF_UP);
    }

    static String formatAmount(BigDecimal value, String currencyCode) {
        BigDecimal normalized = normalizeAmount(value, currencyCode);
        return normalized == null ? null : normalized.toPlainString();
    }

    static String formatRate(BigDecimal rate) {
        BigDecimal normalized = normalizeRate(rate);
        return normalized == null ? null : normalized.toPlainString();
    }
}
