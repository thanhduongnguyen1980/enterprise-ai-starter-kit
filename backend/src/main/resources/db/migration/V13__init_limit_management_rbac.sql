-- Flyway V13: Wave 2B Counterparty Limit Management RBAC Permissions
-- Standards: docs/security/rbac-permission-catalog.md, ADR-0007, ADR-0004
-- Expand-only migration: V1..V12 remain untouched.

-- 1. Seed LIMIT_READ and LIMIT_UPDATE permissions into the RBAC catalog
INSERT INTO permissions (permission_id, code, resource, action, scope, description, is_sensitive, is_active)
VALUES
    (
        '40000000-0000-4000-8000-000000000028',
        'LIMIT_READ',
        'LIMIT',
        'READ',
        'GLOBAL',
        'View counterparty credit limits, utilizations, and limit breach audit events.',
        FALSE,
        TRUE
    ),
    (
        '40000000-0000-4000-8000-000000000029',
        'LIMIT_UPDATE',
        'LIMIT',
        'UPDATE',
        'GLOBAL',
        'Create, update, and deactivate counterparty credit limits with mandatory audit reason.',
        TRUE,
        TRUE
    )
ON CONFLICT (code) DO NOTHING;

-- 2. Grant LIMIT_READ to risk oversight, audit, finance, and system admin;
--    grant LIMIT_UPDATE exclusively to MO_RISK (Segregation of Duties vs FO trading & IAM admin).
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id
FROM roles r
JOIN permissions p ON (
    (r.code IN ('MO_RISK', 'AUDITOR', 'FINANCE_VIEWER', 'SYSTEM_ADMIN') AND p.code = 'LIMIT_READ')
    OR (r.code = 'MO_RISK' AND p.code = 'LIMIT_UPDATE')
)
ON CONFLICT (role_id, permission_id) DO NOTHING;
