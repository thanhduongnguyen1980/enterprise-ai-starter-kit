-- Flyway V4: PostgreSQL-Backed Idempotency Store & Transactional Outbox (ADR-0005)
-- Standards: docs/standards/api-and-db-standards.md, ADR-0005
-- Expand-only migration: V1..V3 remain untouched; zero cross-module SQL FKs.

CREATE TABLE idempotency_records (
    idempotency_id  UUID         PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL,
    endpoint        VARCHAR(160) NOT NULL,
    actor_id        UUID         NOT NULL,
    request_sha256  CHAR(64)     NOT NULL,
    status          VARCHAR(24)  NOT NULL CHECK (status IN ('IN_PROGRESS', 'COMPLETED')),
    status_code     INT          NULL,
    response_body   JSONB        NULL,
    location_header VARCHAR(255) NULL,
    created_at_utc  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    expires_at_utc  TIMESTAMPTZ  NOT NULL CHECK (expires_at_utc > created_at_utc),
    CONSTRAINT uq_idempotency_key_endpoint_actor UNIQUE (idempotency_key, endpoint, actor_id),
    CONSTRAINT chk_idempotency_completed_fields CHECK (
        (status = 'IN_PROGRESS' AND status_code IS NULL AND response_body IS NULL)
        OR (status = 'COMPLETED' AND status_code IS NOT NULL AND response_body IS NOT NULL)
    )
);

CREATE INDEX idx_idempotency_records_expires_at
    ON idempotency_records (expires_at_utc);

CREATE TABLE outbox_events (
    outbox_id        UUID         PRIMARY KEY,
    aggregate_type   VARCHAR(64)  NOT NULL,
    aggregate_id     UUID         NOT NULL,
    event_type       VARCHAR(96)  NOT NULL,
    event_version    INT          NOT NULL DEFAULT 1 CHECK (event_version >= 1),
    payload          JSONB        NOT NULL,
    trace_id         VARCHAR(64)  NOT NULL,
    status           VARCHAR(24)  NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED', 'ARCHIVED_MVP')),
    retry_count      INT          NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
    last_error       VARCHAR(500) NULL,
    occurred_at_utc  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    available_at_utc TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    published_at_utc TIMESTAMPTZ  NULL,
    created_at_utc   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at_utc   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_events_status_available
    ON outbox_events (status, available_at_utc, occurred_at_utc);

CREATE INDEX idx_outbox_events_aggregate
    ON outbox_events (aggregate_type, aggregate_id, occurred_at_utc DESC);

-- Least-privilege application DB role grants (when tfx_app exists)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tfx_app') THEN
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE idempotency_records TO tfx_app;
        GRANT SELECT, INSERT, UPDATE ON TABLE outbox_events TO tfx_app;
    END IF;
END $$;
