-- Flyway V10: Pre-Trade Counterparty Limit Engine (Wave 2B)
-- Implements ADR-0004: Architecture-ready PreTradeLimitPort with real engine
-- Standards: docs/standards/api-and-db-standards.md, ADR-0004, BR-LIM-01

-- Counterparty Limit Hierarchy Table
-- Stores limit tiers per counterparty in base currency (VND)
CREATE TABLE counterparty_limits (
    limit_id              UUID            PRIMARY KEY,
    counterparty_id       UUID            NOT NULL,                                       -- Logical ref to counterparties (no cross-module FK per ADR-0001)
    tier                  INT             NOT NULL CHECK (tier BETWEEN 1 AND 5),           -- 1=Global, 2=Regional, 3=Country, 4=Counterparty, 5=Product
    limit_currency        VARCHAR(3)      NOT NULL,                                       -- Logical ref to currencies (VND base, no cross-module FK per ADR-0001)
    limit_amount_vnd      NUMERIC(19, 4)  NOT NULL CHECK (limit_amount_vnd > 0),          -- Hard limit in VND
    warning_threshold_pct NUMERIC(5, 2)   NOT NULL DEFAULT 80.00 CHECK (warning_threshold_pct BETWEEN 50 AND 99), -- Warning % of limit
    status                VARCHAR(16)     NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    version               BIGINT          NOT NULL DEFAULT 0,
    created_at_utc        TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at_utc        TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_counterparty_limits_cpty_tier UNIQUE (counterparty_id, tier)
);

CREATE INDEX idx_counterparty_limits_cpty_status
    ON counterparty_limits (counterparty_id, status, tier);

-- Limit Utilization Tracking (per deal reservation)
-- Tracks reserved/consumed amounts per counterparty for limit checking
CREATE TABLE limit_utilizations (
    utilization_id        UUID            PRIMARY KEY,
    counterparty_id       UUID            NOT NULL,                                       -- Logical ref to counterparties (no cross-module FK per ADR-0001)
    deal_id               UUID            NOT NULL,                                       -- FK to fx_deals (no cross-module FK enforced)
    reserved_amount_vnd   NUMERIC(19, 4)  NOT NULL CHECK (reserved_amount_vnd >= 0),      -- Reserved (pending approve) in VND
    consumed_amount_vnd   NUMERIC(19, 4)  NOT NULL DEFAULT 0 CHECK (consumed_amount_vnd >= 0), -- Consumed (booked) in VND
    status                VARCHAR(24)     NOT NULL DEFAULT 'RESERVED' CHECK (status IN ('RESERVED', 'CONSUMED', 'RELEASED')),
    version               BIGINT          NOT NULL DEFAULT 0,
    created_at_utc        TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at_utc        TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_limit_utilizations_deal UNIQUE (deal_id)
);

CREATE INDEX idx_limit_utilizations_cpty_status
    ON limit_utilizations (counterparty_id, status);

-- Counterparty Limit Breach Audit Log
-- Immutable audit trail for limit breaches and overrides
CREATE TABLE limit_breach_events (
    breach_id             UUID            PRIMARY KEY,
    counterparty_id       UUID            NOT NULL,                                       -- Logical ref to counterparties (no cross-module FK per ADR-0001)
    deal_id               UUID            NOT NULL,
    breach_type           VARCHAR(32)     NOT NULL CHECK (breach_type IN ('EXCEEDED', 'WARNING', 'OVERRIDE', 'UNAVAILABLE')),
    requested_amount_vnd  NUMERIC(19, 4)  NOT NULL,
    available_limit_vnd   NUMERIC(19, 4)  NOT NULL,
    current_utilization_vnd NUMERIC(19, 4) NOT NULL,
    limit_amount_vnd      NUMERIC(19, 4)  NOT NULL,
    override_user_id      UUID            NULL,                                           -- MO_RISK override user
    override_reason       VARCHAR(512)    NULL,
    occurred_at_utc       TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_limit_breach_events_cpty_occurred
    ON limit_breach_events (counterparty_id, occurred_at_utc DESC);

-- Seed default limits for synthetic counterparties (VND base)
-- Tier 4 = Counterparty-specific limit
INSERT INTO counterparty_limits (limit_id, counterparty_id, tier, limit_currency, limit_amount_vnd, warning_threshold_pct, status) VALUES
    ('90000000-0000-4000-8000-000000000001', '70000000-0000-4000-8000-000000000001', 4, 'VND', 50000000000.0000, 80.00, 'ACTIVE'),  -- CPTY_VCB: 50B VND
    ('90000000-0000-4000-8000-000000000002', '70000000-0000-4000-8000-000000000002', 4, 'VND', 30000000000.0000, 80.00, 'ACTIVE'),  -- CPTY_BIDV: 30B VND
    ('90000000-0000-4000-8000-000000000003', '70000000-0000-4000-8000-000000000003', 4, 'VND', 100000000000.0000, 80.00, 'ACTIVE'), -- CPTY_JPM_SG: 100B VND
    ('90000000-0000-4000-8000-000000000004', '70000000-0000-4000-8000-000000000004', 4, 'VND', 10000000000.0000, 80.00, 'ACTIVE');   -- CPTY_CORP_VN1: 10B VND

-- Enforce append-only immutability on limit_breach_events at DB layer
CREATE OR REPLACE FUNCTION prevent_limit_breach_event_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'limit_breach_events is append-only; UPDATE, DELETE, and TRUNCATE are prohibited';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_limit_breach_events_immutable
    BEFORE UPDATE OR DELETE ON limit_breach_events
    FOR EACH ROW EXECUTE FUNCTION prevent_limit_breach_event_mutation();

CREATE TRIGGER trg_limit_breach_events_no_truncate
    BEFORE TRUNCATE ON limit_breach_events
    FOR EACH STATEMENT EXECUTE FUNCTION prevent_limit_breach_event_mutation();

-- Least-privilege application DB role grants (when tfx_app exists)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tfx_app') THEN
        REVOKE UPDATE, DELETE, TRUNCATE ON TABLE limit_breach_events FROM tfx_app;
        GRANT SELECT, INSERT, UPDATE ON TABLE counterparty_limits, limit_utilizations TO tfx_app;
        GRANT SELECT, INSERT ON TABLE limit_breach_events TO tfx_app;
    END IF;
END $$;