-- Flyway V6: FX Spot Deals, Extensible Legs, Contractual Cashflows, and Immutable Trade Events
-- Standards: docs/standards/api-and-db-standards.md, ADR-0001, ADR-0003, ADR-0004, ADR-0008
-- Expand-only migration: V1..V5 remain untouched; zero cross-module SQL FKs (desk_id, book_id, counterparty_id are logical UUID refs).

CREATE SEQUENCE fx_deal_ref_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE fx_deals (
    deal_id               UUID           PRIMARY KEY,
    deal_ref              VARCHAR(32)    NOT NULL UNIQUE,
    product_type          VARCHAR(16)    NOT NULL DEFAULT 'FX_SPOT' CHECK (product_type = 'FX_SPOT'),
    trade_version         INT            NOT NULL DEFAULT 1 CHECK (trade_version >= 1),
    version               BIGINT         NOT NULL DEFAULT 0,
    status                VARCHAR(24)    NOT NULL
        CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'BOOKED', 'REJECTED', 'CANCELLED', 'MATURED')),
    approval_mode         VARCHAR(24)    NOT NULL DEFAULT 'MAKER_CHECKER'
        CHECK (approval_mode IN ('MAKER_CHECKER', 'STP_AUTO')),
    limit_check_status    VARCHAR(24)    NOT NULL DEFAULT 'NOT_CHECKED'
        CHECK (limit_check_status IN ('NOT_CHECKED', 'SKIPPED_MVP', 'RESERVED', 'CONSUMED', 'RELEASED')),
    desk_id               UUID           NOT NULL,
    desk_code             VARCHAR(32)    NOT NULL,
    book_id               UUID           NOT NULL,
    book_code             VARCHAR(32)    NOT NULL,
    counterparty_id       UUID           NOT NULL,
    counterparty_code     VARCHAR(32)    NOT NULL,
    currency_pair         VARCHAR(7)     NOT NULL,
    direction             VARCHAR(8)     NOT NULL CHECK (direction IN ('BUY', 'SELL')),
    base_currency         VARCHAR(3)     NOT NULL,
    quote_currency        VARCHAR(3)     NOT NULL,
    base_amount           NUMERIC(19, 4) NOT NULL CHECK (base_amount > 0),
    deal_rate             NUMERIC(19, 6) NOT NULL CHECK (deal_rate > 0),
    quote_amount          NUMERIC(19, 4) NOT NULL CHECK (quote_amount > 0),
    market_reference_rate NUMERIC(19, 6) NULL CHECK (market_reference_rate IS NULL OR market_reference_rate > 0),
    trade_date            DATE           NOT NULL,
    value_date            DATE           NOT NULL,
    remarks               VARCHAR(500)   NULL,
    created_by            UUID           NOT NULL,
    created_at_utc        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_by            UUID           NULL,
    updated_at_utc        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    submitted_at_utc      TIMESTAMPTZ    NULL,
    approved_by           UUID           NULL,
    approved_at_utc       TIMESTAMPTZ    NULL,
    rejected_by           UUID           NULL,
    rejected_at_utc       TIMESTAMPTZ    NULL,
    rejection_reason      VARCHAR(500)   NULL,
    cancelled_by          UUID           NULL,
    cancelled_at_utc      TIMESTAMPTZ    NULL,
    cancellation_reason   VARCHAR(500)   NULL,
    CONSTRAINT chk_fx_deals_distinct_ccy CHECK (base_currency <> quote_currency),
    CONSTRAINT chk_fx_deals_value_date CHECK (value_date >= trade_date),
    CONSTRAINT chk_fx_deals_maker_checker_sod CHECK (approved_by IS NULL OR approved_by <> created_by),
    CONSTRAINT chk_fx_deals_reject_sod CHECK (rejected_by IS NULL OR rejected_by <> created_by),
    CONSTRAINT chk_fx_deals_stp_no_approver CHECK (approval_mode <> 'STP_AUTO' OR approved_by IS NULL),
    CONSTRAINT chk_fx_deals_booked_approval_integrity CHECK (
        status <> 'BOOKED'
        OR (approval_mode = 'STP_AUTO' AND approved_by IS NULL)
        OR (approval_mode = 'MAKER_CHECKER' AND approved_by IS NOT NULL AND approved_by <> created_by)
    ),
    CONSTRAINT chk_fx_deals_reject_reason CHECK (
        status <> 'REJECTED' OR (rejection_reason IS NOT NULL AND LENGTH(TRIM(rejection_reason)) >= 3)
    ),
    CONSTRAINT chk_fx_deals_cancel_reason CHECK (
        status <> 'CANCELLED' OR (cancellation_reason IS NOT NULL AND LENGTH(TRIM(cancellation_reason)) >= 3)
    )
);

CREATE INDEX idx_fx_deals_desk_status_created
    ON fx_deals (desk_id, status, created_at_utc DESC);
CREATE INDEX idx_fx_deals_trade_date
    ON fx_deals (trade_date DESC, created_at_utc DESC);
CREATE INDEX idx_fx_deals_book_id
    ON fx_deals (book_id);
CREATE INDEX idx_fx_deals_counterparty_id
    ON fx_deals (counterparty_id);
CREATE INDEX idx_fx_deals_currency_pair
    ON fx_deals (currency_pair);

CREATE TABLE fx_deal_legs (
    leg_id      UUID           PRIMARY KEY,
    deal_id     UUID           NOT NULL REFERENCES fx_deals (deal_id) ON DELETE CASCADE,
    leg_number  INT            NOT NULL CHECK (leg_number IN (1, 2)),
    leg_role    VARCHAR(16)    NOT NULL CHECK (leg_role IN ('BASE', 'QUOTE')),
    pay_receive VARCHAR(16)    NOT NULL CHECK (pay_receive IN ('PAY', 'RECEIVE')),
    currency    VARCHAR(3)     NOT NULL,
    amount      NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    value_date  DATE           NOT NULL,
    CONSTRAINT uq_fx_deal_legs_deal_number UNIQUE (deal_id, leg_number)
);

CREATE INDEX idx_fx_deal_legs_deal_id
    ON fx_deal_legs (deal_id);

CREATE TABLE contractual_cashflows (
    cashflow_id    UUID           PRIMARY KEY,
    deal_id        UUID           NOT NULL REFERENCES fx_deals (deal_id),
    direction      VARCHAR(16)    NOT NULL CHECK (direction IN ('PAY', 'RECEIVE')),
    currency       VARCHAR(3)     NOT NULL,
    amount         NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    value_date     DATE           NOT NULL,
    status         VARCHAR(16)    NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN ('SCHEDULED', 'CANCELLED')),
    created_at_utc TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at_utc TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_contractual_cashflows_deal_id
    ON contractual_cashflows (deal_id);

CREATE TABLE trade_events (
    event_id        UUID         PRIMARY KEY,
    deal_id         UUID         NOT NULL REFERENCES fx_deals (deal_id),
    trade_version   INT          NOT NULL CHECK (trade_version >= 1),
    event_type      VARCHAR(48)  NOT NULL,
    from_status     VARCHAR(24)  NULL,
    to_status       VARCHAR(24)  NOT NULL,
    actor_id        UUID         NOT NULL,
    reason          VARCHAR(500) NULL,
    trace_id        VARCHAR(64)  NOT NULL,
    occurred_at_utc TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_trade_events_deal_occurred
    ON trade_events (deal_id, occurred_at_utc ASC);

-- Least-privilege application DB role grants (when tfx_app exists)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tfx_app') THEN
        GRANT USAGE, SELECT ON SEQUENCE fx_deal_ref_seq TO tfx_app;
        GRANT SELECT, INSERT, UPDATE ON TABLE fx_deals, contractual_cashflows TO tfx_app;
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE fx_deal_legs TO tfx_app;
        GRANT SELECT, INSERT ON TABLE trade_events TO tfx_app;
    END IF;
END $$;
