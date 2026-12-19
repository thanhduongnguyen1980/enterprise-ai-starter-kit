-- Flyway V11: Query performance indexes for default descending sort orders
-- audit_events: default AuditEventQueryRepository sort (occurred_at_utc DESC, event_id DESC)
-- fx_deals: default global blotter sort (created_at_utc DESC, deal_ref DESC)

CREATE INDEX IF NOT EXISTS idx_audit_events_occurred_event_desc
    ON audit_events (occurred_at_utc DESC, event_id DESC);

CREATE INDEX IF NOT EXISTS idx_fx_deals_created_ref_desc
    ON fx_deals (created_at_utc DESC, deal_ref DESC);
