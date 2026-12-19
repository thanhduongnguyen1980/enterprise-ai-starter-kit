package com.enterprise.tfx.referencedata.domain;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "books")
public class BookEntity {

    @Id
    @Column(name = "book_id", nullable = false, updatable = false)
    private UUID bookId;

    @Column(name = "desk_id", nullable = false)
    private UUID deskId;

    @Column(name = "desk_code", nullable = false, length = 32)
    private String deskCode;

    @Column(name = "code", nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency;

    @Column(name = "stp_enabled", nullable = false)
    private boolean stpEnabled;

    @Column(name = "stp_max_amount_vnd", precision = 19, scale = 4)
    private BigDecimal stpMaxAmountVnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ReferenceDataStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    protected BookEntity() {
    }

    public BookEntity(
            UUID bookId,
            UUID deskId,
            String deskCode,
            String code,
            String name,
            String baseCurrency,
            boolean stpEnabled,
            BigDecimal stpMaxAmountVnd,
            ReferenceDataStatus status,
            Instant now
    ) {
        this.bookId = bookId;
        this.deskId = deskId;
        this.deskCode = deskCode;
        this.code = code;
        this.name = name;
        this.baseCurrency = baseCurrency;
        this.stpEnabled = stpEnabled;
        this.stpMaxAmountVnd = stpMaxAmountVnd;
        this.status = status;
        this.version = null;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public void updateStpConfig(boolean newStpEnabled, BigDecimal newStpMaxAmountVnd, Instant now) {
        if (this.status != ReferenceDataStatus.ACTIVE) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "Cannot modify STP configuration on an INACTIVE book."
            );
        }
        if (newStpEnabled && (newStpMaxAmountVnd == null || newStpMaxAmountVnd.compareTo(BigDecimal.ZERO) <= 0)) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "stpMaxAmountVnd must be strictly positive when STP is enabled.",
                    List.of(new FieldValidationError("stpMaxAmountVnd", "must be greater than 0 when stpEnabled is true"))
            );
        }
        if (!newStpEnabled && newStpMaxAmountVnd != null && newStpMaxAmountVnd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "stpMaxAmountVnd must be null or strictly positive.",
                    List.of(new FieldValidationError("stpMaxAmountVnd", "must be greater than 0"))
            );
        }
        if (newStpMaxAmountVnd != null && newStpMaxAmountVnd.abs().compareTo(new BigDecimal("999999999999999.9999")) > 0) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "stpMaxAmountVnd exceeds maximum allowed value for NUMERIC(19,4).",
                    List.of(new FieldValidationError("stpMaxAmountVnd", "exceeds maximum 999,999,999,999,999.9999"))
            );
        }
        this.stpEnabled = newStpEnabled;
        this.stpMaxAmountVnd = newStpMaxAmountVnd;
        this.updatedAtUtc = now;
    }

    public UUID getBookId() {
        return bookId;
    }

    public UUID getDeskId() {
        return deskId;
    }

    public String getDeskCode() {
        return deskCode;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getBaseCurrency() {
        return baseCurrency;
    }

    public boolean isStpEnabled() {
        return stpEnabled;
    }

    public BigDecimal getStpMaxAmountVnd() {
        return stpMaxAmountVnd;
    }

    public ReferenceDataStatus getStatus() {
        return status;
    }

    public boolean isActive() {
        return status == ReferenceDataStatus.ACTIVE;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAtUtc() {
        return createdAtUtc;
    }

    public Instant getUpdatedAtUtc() {
        return updatedAtUtc;
    }
}
