package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.referencedata.domain.BookEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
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
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal stpMaxAmountVnd,
        String status,
        long version
) {
    public static BookResponse from(BookEntity entity) {
        return new BookResponse(
                entity.getBookId(),
                entity.getDeskId(),
                entity.getDeskCode(),
                entity.getCode(),
                entity.getName(),
                entity.getBaseCurrency(),
                entity.isStpEnabled(),
                normalizeAmount(entity.getStpMaxAmountVnd()),
                entity.getStatus().name(),
                entity.getVersion() == null ? 0L : entity.getVersion()
        );
    }

    private static BigDecimal normalizeAmount(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal normalized = value.stripTrailingZeros();
        if (normalized.scale() < 0) {
            normalized = normalized.setScale(0);
        }
        return normalized;
    }
}
