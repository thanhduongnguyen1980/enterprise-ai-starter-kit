-- Flyway V12: Harden limit schema introduced in V10 (forward-only migration)
-- 1. Remove cross-module SQL foreign keys (logical refs only per ADR-0001)
-- 2. Enforce append-only immutability on limit_breach_events via triggers
-- 3. Restrict tfx_app grants on limit_breach_events to SELECT, INSERT

ALTER TABLE counterparty_limits
    DROP CONSTRAINT IF EXISTS counterparty_limits_counterparty_id_fkey,
    DROP CONSTRAINT IF EXISTS counterparty_limits_limit_currency_fkey;

ALTER TABLE limit_utilizations
    DROP CONSTRAINT IF EXISTS limit_utilizations_counterparty_id_fkey;

ALTER TABLE limit_breach_events
    DROP CONSTRAINT IF EXISTS limit_breach_events_counterparty_id_fkey;

-- Enforce append-only immutability on limit_breach_events at DB layer
CREATE OR REPLACE FUNCTION prevent_limit_breach_event_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'limit_breach_events is append-only; UPDATE, DELETE, and TRUNCATE are prohibited';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_limit_breach_events_immutable ON limit_breach_events;
CREATE TRIGGER trg_limit_breach_events_immutable
    BEFORE UPDATE OR DELETE ON limit_breach_events
    FOR EACH ROW EXECUTE FUNCTION prevent_limit_breach_event_mutation();

DROP TRIGGER IF EXISTS trg_limit_breach_events_no_truncate ON limit_breach_events;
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
