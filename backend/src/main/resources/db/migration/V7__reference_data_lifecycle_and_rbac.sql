-- Flyway V7: Reference Data Lifecycle (holiday_calendars status/version) & RBAC Grants (REF_DATA_CREATE / REF_DATA_UPDATE)
-- Standards: docs/standards/api-and-db-standards.md, docs/security/rbac-permission-catalog.md, ADR-0007
-- Expand-only migration: V1..V6 remain untouched.

-- 1. Extend holiday_calendars for non-destructive deactivation (REF_DATA DELETE is prohibited) and optimistic locking
ALTER TABLE holiday_calendars
    ADD COLUMN status         VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    ADD COLUMN version        BIGINT      NOT NULL DEFAULT 0,
    ADD COLUMN updated_at_utc TIMESTAMPTZ NOT NULL DEFAULT NOW();

CREATE INDEX idx_holiday_calendars_status_ccy_date
    ON holiday_calendars (status, currency_code, holiday_date);

-- 2. Grant REF_DATA_CREATE and REF_DATA_UPDATE by default to SYSTEM_ADMIN and BO_OPERATOR
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id
FROM roles r
JOIN permissions p ON p.code IN ('REF_DATA_CREATE', 'REF_DATA_UPDATE')
WHERE r.code IN ('SYSTEM_ADMIN', 'BO_OPERATOR')
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- 3. Seed custom roles for granular Edit vs Read-only separation (DEV/UAT & least-privilege workflows)
INSERT INTO roles (role_id, code, name, description, is_system, permission_policy, status)
VALUES
    (
        '10000000-0000-4000-8000-000000000008',
        'REF_DATA_EDITOR',
        'Reference Data Editor',
        'Custom role granting create and update rights on master reference data (currencies, pairs, counterparties, holidays).',
        FALSE,
        'CUSTOM',
        'ACTIVE'
    ),
    (
        '10000000-0000-4000-8000-000000000009',
        'FX_VIEWER',
        'FX Desk Viewer',
        'Custom role granting desk-scoped read-only visibility into FX Spot deals and reference data.',
        FALSE,
        'CUSTOM',
        'ACTIVE'
    ),
    (
        '10000000-0000-4000-8000-000000000010',
        'BO_VIEWER',
        'Back Office Viewer',
        'Custom role granting cross-desk read-only FX deal and reference data visibility without mutation rights.',
        FALSE,
        'CUSTOM',
        'ACTIVE'
    )
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id
FROM roles r
JOIN permissions p ON (
    (r.code = 'REF_DATA_EDITOR' AND p.code IN ('REF_DATA_READ', 'REF_DATA_CREATE', 'REF_DATA_UPDATE'))
    OR (r.code = 'FX_VIEWER' AND p.code IN ('REF_DATA_READ', 'FX_DEAL_READ'))
    OR (r.code = 'BO_VIEWER' AND p.code IN ('REF_DATA_READ', 'FX_DEAL_GLOBAL_READ'))
)
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- 4. Least-privilege application DB role grants (when tfx_app exists)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tfx_app') THEN
        GRANT INSERT, UPDATE ON TABLE currencies, currency_pairs, counterparties, holiday_calendars TO tfx_app;
    END IF;
END $$;
