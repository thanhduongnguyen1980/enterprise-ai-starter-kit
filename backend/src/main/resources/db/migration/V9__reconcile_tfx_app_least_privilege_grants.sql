-- Flyway V9: Reconcile least-privilege grants for tfx_app across all V1..V7 tables
-- and harden append-only immutability on audit_events and trade_events.

-- 1. Enforce TRUNCATE protection on audit_events (V1 only had row-level UPDATE/DELETE)
CREATE TRIGGER trg_audit_events_no_truncate
    BEFORE TRUNCATE ON audit_events
    FOR EACH STATEMENT EXECUTE FUNCTION prevent_audit_event_mutation();

-- 2. Enforce append-only immutability on trade_events at DB layer
CREATE OR REPLACE FUNCTION prevent_trade_event_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'trade_events is append-only; UPDATE, DELETE, and TRUNCATE are prohibited';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_trade_events_immutable
    BEFORE UPDATE OR DELETE ON trade_events
    FOR EACH ROW EXECUTE FUNCTION prevent_trade_event_mutation();

CREATE TRIGGER trg_trade_events_no_truncate
    BEFORE TRUNCATE ON trade_events
    FOR EACH STATEMENT EXECUTE FUNCTION prevent_trade_event_mutation();

-- 3. Reconcile exact least-privilege permissions for tfx_app across all 19 tables & sequence
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tfx_app') THEN
        -- Revoke over-privileged grants introduced by V8
        REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON TABLE permissions FROM tfx_app;
        REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON TABLE desks FROM tfx_app;
        REVOKE DELETE, TRUNCATE ON TABLE users, user_sessions FROM tfx_app;
        REVOKE UPDATE, DELETE, TRUNCATE ON TABLE audit_events, trade_events FROM tfx_app;

        -- Auth & RBAC (V1, V3)
        GRANT SELECT ON TABLE permissions, desks TO tfx_app;
        GRANT SELECT, INSERT, UPDATE ON TABLE users, user_sessions TO tfx_app;
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE roles, role_permissions, user_roles, user_desks TO tfx_app;
        GRANT SELECT, INSERT ON TABLE audit_events TO tfx_app;

        -- Idempotency & Outbox (V4)
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE idempotency_records TO tfx_app;
        GRANT SELECT, INSERT, UPDATE ON TABLE outbox_events TO tfx_app;

        -- Reference Data & Book STP (V5, V7)
        GRANT SELECT, INSERT, UPDATE ON TABLE currencies, currency_pairs, counterparties, holiday_calendars TO tfx_app;
        GRANT SELECT, UPDATE ON TABLE books TO tfx_app;

        -- FX Spot Deals (V6)
        GRANT USAGE, SELECT ON SEQUENCE fx_deal_ref_seq TO tfx_app;
        GRANT SELECT, INSERT, UPDATE ON TABLE fx_deals, contractual_cashflows TO tfx_app;
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE fx_deal_legs TO tfx_app;
        GRANT SELECT, INSERT ON TABLE trade_events TO tfx_app;
    END IF;
END $$;
