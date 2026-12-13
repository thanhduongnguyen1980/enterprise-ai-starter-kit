-- Flyway V1: Authentication, RBAC, Desk Scope, Rotating Sessions, and Append-Only Audit Trail
-- Standards: docs/standards/api-and-db-standards.md, docs/standards/observability-standards.md, ADR-0002

CREATE TABLE desks (
    desk_id           UUID PRIMARY KEY,
    code              VARCHAR(32)  NOT NULL UNIQUE,
    name              VARCHAR(128) NOT NULL,
    legal_entity_code VARCHAR(32)  NOT NULL DEFAULT 'VN_HO',
    status            VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at_utc    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at_utc    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE roles (
    role_id UUID PRIMARY KEY,
    code    VARCHAR(32) NOT NULL UNIQUE,
    name    VARCHAR(64) NOT NULL
);

CREATE TABLE users (
    user_id               UUID PRIMARY KEY,
    username              VARCHAR(64)  NOT NULL UNIQUE CHECK (username = LOWER(username)),
    full_name             VARCHAR(128) NOT NULL,
    email                 VARCHAR(160) NOT NULL UNIQUE,
    password_hash         VARCHAR(255) NOT NULL,
    status                VARCHAR(24)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'LOCKED', 'DISABLED')),
    failed_login_attempts INT          NOT NULL DEFAULT 0 CHECK (failed_login_attempts >= 0),
    locked_until_utc      TIMESTAMPTZ  NULL,
    last_login_at_utc     TIMESTAMPTZ  NULL,
    version               BIGINT       NOT NULL DEFAULT 0,
    created_at_utc        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at_utc        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users (user_id),
    role_id UUID NOT NULL REFERENCES roles (role_id),
    PRIMARY KEY (user_id, role_id)
);

CREATE INDEX idx_user_roles_role_id ON user_roles (role_id);

CREATE TABLE user_desks (
    user_id UUID NOT NULL REFERENCES users (user_id),
    desk_id UUID NOT NULL REFERENCES desks (desk_id),
    PRIMARY KEY (user_id, desk_id)
);

CREATE INDEX idx_user_desks_desk_id ON user_desks (desk_id);

CREATE TABLE user_sessions (
    session_id         UUID PRIMARY KEY,
    family_id          UUID         NOT NULL,
    user_id            UUID         NOT NULL REFERENCES users (user_id),
    refresh_token_hash CHAR(64)     NOT NULL UNIQUE,
    status             VARCHAR(24)  NOT NULL CHECK (status IN ('ACTIVE', 'ROTATED', 'REVOKED', 'COMPROMISED', 'EXPIRED')),
    issued_at_utc      TIMESTAMPTZ  NOT NULL,
    expires_at_utc     TIMESTAMPTZ  NOT NULL CHECK (expires_at_utc > issued_at_utc),
    revoked_at_utc     TIMESTAMPTZ  NULL,
    revoke_reason      VARCHAR(64)  NULL,
    client_ip_masked   VARCHAR(64)  NULL,
    user_agent_summary VARCHAR(160) NULL
);

CREATE INDEX idx_user_sessions_user_status ON user_sessions (user_id, status);
CREATE INDEX idx_user_sessions_family      ON user_sessions (family_id);

CREATE TABLE audit_events (
    event_id        UUID PRIMARY KEY,
    occurred_at_utc TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    actor_id        VARCHAR(128) NOT NULL,
    actor_role      VARCHAR(64)  NOT NULL,
    action          VARCHAR(64)  NOT NULL,
    resource_type   VARCHAR(64)  NOT NULL,
    resource_id     VARCHAR(128) NOT NULL,
    outcome         VARCHAR(16)  NOT NULL CHECK (outcome IN ('SUCCESS', 'DENIED', 'FAILED')),
    trace_id        VARCHAR(64)  NOT NULL,
    redacted_diff   JSONB        NOT NULL
);

CREATE INDEX idx_audit_events_resource ON audit_events (resource_type, resource_id, occurred_at_utc DESC);
CREATE INDEX idx_audit_events_trace_id ON audit_events (trace_id);
CREATE INDEX idx_audit_events_actor    ON audit_events (actor_id, occurred_at_utc DESC);

-- Enforce append-only immutability on audit_events at the database layer.
CREATE OR REPLACE FUNCTION prevent_audit_event_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'audit_events is append-only; UPDATE and DELETE are prohibited';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_events_immutable
    BEFORE UPDATE OR DELETE ON audit_events
    FOR EACH ROW EXECUTE FUNCTION prevent_audit_event_mutation();

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tfx_app') THEN
        REVOKE UPDATE, DELETE, TRUNCATE ON TABLE audit_events FROM tfx_app;
        GRANT SELECT, INSERT ON TABLE audit_events TO tfx_app;
    END IF;
END $$;

-- Canonical MVP RBAC Roles (zero credentials stored in migrations)
INSERT INTO roles (role_id, code, name) VALUES
    ('10000000-0000-4000-8000-000000000001', 'FO_TRADER',      'Front Office FX Trader'),
    ('10000000-0000-4000-8000-000000000002', 'FO_SUPERVISOR',  'Front Office FX Supervisor'),
    ('10000000-0000-4000-8000-000000000003', 'MO_RISK',        'Middle Office Risk Officer'),
    ('10000000-0000-4000-8000-000000000004', 'BO_OPERATOR',    'Back Office Operations'),
    ('10000000-0000-4000-8000-000000000005', 'FINANCE_VIEWER', 'Finance & Accounting Viewer'),
    ('10000000-0000-4000-8000-000000000006', 'AUDITOR',        'Internal Audit & Compliance'),
    ('10000000-0000-4000-8000-000000000007', 'SYSTEM_ADMIN',   'System & Security Administrator');

-- Canonical MVP Desks (Anti-IDOR isolation boundary)
INSERT INTO desks (desk_id, code, name, legal_entity_code, status) VALUES
    ('20000000-0000-4000-8000-000000000001', 'FX_HCM', 'Ho Chi Minh FX Spot Desk', 'VN_HO', 'ACTIVE'),
    ('20000000-0000-4000-8000-000000000002', 'FX_HN',  'Hanoi FX Spot Desk',       'VN_HO', 'ACTIVE');
