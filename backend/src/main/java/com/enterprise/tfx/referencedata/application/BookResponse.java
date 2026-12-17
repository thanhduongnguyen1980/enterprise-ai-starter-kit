package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.referencedata.domain.BookEntity;
import java.math.BigDecimal;
import java.util.UUID;

public record BookResponse(
        UUID bookId,
        UUID deskId,
        String deskCode,
        String code,
        String name,
        String baseCurrency,
        boolean stpEnabled,
        String stpMaxAmountVnd,
        String status,
        long version
) {
    public static BookResponse from(BookEntity entity) {
        BigDecimal maxVnd = entity.getStpMaxAmountVnd();
        return new BookResponse(
                entity.getBookId(),
                entity.getDeskId(),
                entity.getDeskCode(),
                entity.getCode(),
                entity.getName(),
                entity.getBaseCurrency(),
                entity.isStpEnabled(),
                formatAmount(maxVnd),
                entity.getStatus().name(),
                entity.getVersion() == null ? 0L : entity.getVersion()
        );
    }

    private static String formatAmount(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal normalized = value.stripTrailingZeros();
        if (normalized.scale() < 0) {
            normalized = normalized.setScale(0);
        }
        return normalized.toPlainString();
    }
}
