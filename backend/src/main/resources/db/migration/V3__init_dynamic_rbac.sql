-- Flyway V3: Dynamic DB-Backed RBAC (Permissions Catalog, Role-Permission Bindings, Role Governance Metadata)
-- Standards: docs/standards/api-and-db-standards.md, ADR-0007, docs/security/rbac-permission-catalog.md
-- Expand-only migration: V1 and V2 remain untouched; zero cross-module SQL FKs.

-- 1. Extend roles table with lifecycle, governance policy, optimistic locking, and audit metadata
ALTER TABLE roles
    ADD COLUMN description       VARCHAR(255) NULL,
    ADD COLUMN is_system         BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD COLUMN permission_policy VARCHAR(32)  NOT NULL DEFAULT 'CUSTOM',
    ADD COLUMN status            VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN version           BIGINT       NOT NULL DEFAULT 0,
    ADD COLUMN created_by        UUID         NULL REFERENCES users (user_id),
    ADD COLUMN updated_by        UUID         NULL REFERENCES users (user_id),
    ADD COLUMN created_at_utc    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    ADD COLUMN updated_at_utc    TIMESTAMPTZ  NOT NULL DEFAULT NOW();

ALTER TABLE roles
    ADD CONSTRAINT chk_roles_permission_policy
        CHECK (permission_policy IN ('LOCKED_CORE_ADMIN', 'LOCKED_READ_ONLY', 'MODIFIABLE_WITH_SOD', 'CUSTOM')),
    ADD CONSTRAINT chk_roles_status
        CHECK (status IN ('ACTIVE', 'INACTIVE')),
    ADD CONSTRAINT chk_roles_system_must_be_active
        CHECK (NOT is_system OR status = 'ACTIVE'),
    ADD CONSTRAINT chk_roles_code_upper
        CHECK (code = UPPER(code));

CREATE UNIQUE INDEX uq_roles_code_lower
    ON roles (LOWER(code));

-- 2. Code-anchored canonical permissions catalog (owned by auth module)
CREATE TABLE permissions (
    permission_id  UUID         PRIMARY KEY,
    code           VARCHAR(64)  NOT NULL UNIQUE CHECK (code = UPPER(code)),
    resource       VARCHAR(32)  NOT NULL,
    action         VARCHAR(32)  NOT NULL,
    scope          VARCHAR(16)  NOT NULL CHECK (scope IN ('SELF', 'DESK', 'GLOBAL')),
    description    VARCHAR(255) NOT NULL,
    is_sensitive   BOOLEAN      NOT NULL DEFAULT FALSE,
    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at_utc TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_permissions_resource_active
    ON permissions (resource, is_active);

-- 3. Role-to-Permission join table (ON DELETE CASCADE safe: only unassigned custom roles can be deleted)
CREATE TABLE role_permissions (
    role_id        UUID        NOT NULL REFERENCES roles (role_id) ON DELETE CASCADE,
    permission_id  UUID        NOT NULL REFERENCES permissions (permission_id),
    granted_at_utc TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    granted_by     UUID        NULL REFERENCES users (user_id),
    PRIMARY KEY (role_id, permission_id)
);

CREATE INDEX idx_role_permissions_permission_id
    ON role_permissions (permission_id);

-- 4. Seed all 27 canonical permissions (26 active for Phases 1-3; ROLE_CHANGE_APPROVE reserved inactive for Model 2)
INSERT INTO permissions (permission_id, code, resource, action, scope, description, is_sensitive, is_active) VALUES
    ('40000000-0000-4000-8000-000000000001', 'USER_READ',              'USER',     'READ',        'GLOBAL', 'Search, list, and view user directory, profile metadata, assigned roles, and desks', FALSE, TRUE),
    ('40000000-0000-4000-8000-000000000002', 'USER_CREATE',            'USER',     'CREATE',      'GLOBAL', 'Create a new user account and generate one-time temporary password',                 TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000003', 'USER_UPDATE',            'USER',     'UPDATE',      'GLOBAL', 'Update user profile fields (fullName, email) and desk scope assignments',            TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000004', 'USER_LOCK',              'USER',     'UPDATE',      'GLOBAL', 'Administratively lock or unlock user accounts with mandatory reason',                TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000005', 'USER_PASSWORD_RESET',    'USER',     'UPDATE',      'GLOBAL', 'Issue one-time 24h temporary password and revoke user active sessions',              TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000006', 'USER_ROLE_ASSIGN',       'USER',     'UPDATE',      'GLOBAL', 'Assign or replace RBAC roles on a user account subject to SoD',                      TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000007', 'ROLE_READ',              'ROLE',     'READ',        'GLOBAL', 'View role definitions, system/custom flags, and assigned permission matrices',       FALSE, TRUE),
    ('40000000-0000-4000-8000-000000000008', 'ROLE_CREATE',            'ROLE',     'CREATE',      'GLOBAL', 'Create a new custom role definition starting with zero permissions',                 TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000009', 'ROLE_UPDATE',            'ROLE',     'UPDATE',      'GLOBAL', 'Update custom role display name, description, or active/inactive status',            TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000010', 'ROLE_DELETE',            'ROLE',     'DELETE',      'GLOBAL', 'Delete an unassigned custom role (is_system = FALSE and 0 assigned users)',          TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000011', 'ROLE_PERMISSION_UPDATE', 'ROLE',     'UPDATE',      'GLOBAL', 'Grant or revoke permissions on a modifiable role with SoD & session revocation',     TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000012', 'ROLE_CHANGE_APPROVE',    'ROLE',     'APPROVE',     'GLOBAL', 'Reserved for Model 2 (4-eyes Maker-Checker): approve/reject role-permission diffs',  TRUE,  FALSE),
    ('40000000-0000-4000-8000-000000000013', 'AUDIT_READ',             'AUDIT',    'READ',        'GLOBAL', 'Query immutable audit_events trail with PII-masked diff payloads',                   TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000014', 'SESSION_GLOBAL_READ',    'SESSION',  'GLOBAL_READ', 'GLOBAL', 'Inspect active sessions belonging to other users',                                   FALSE, TRUE),
    ('40000000-0000-4000-8000-000000000015', 'SESSION_REVOKE',         'SESSION',  'DELETE',      'GLOBAL', 'Administratively revoke another user active session',                                TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000016', 'REF_DATA_READ',          'REF_DATA', 'READ',        'GLOBAL', 'Read currencies, currency pairs, counterparties, holidays, and accessible books',    FALSE, TRUE),
    ('40000000-0000-4000-8000-000000000017', 'REF_DATA_CREATE',        'REF_DATA', 'CREATE',      'GLOBAL', 'Create new reference data records (currencies, pairs, counterparties, books)',       TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000018', 'REF_DATA_UPDATE',        'REF_DATA', 'UPDATE',      'GLOBAL', 'Update or deactivate reference data records (excluding Book STP fields)',            TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000019', 'BOOK_STP_UPDATE',        'BOOK_STP', 'UPDATE',      'GLOBAL', 'Configure Book-level stp_enabled flag and stp_max_amount_vnd threshold',             TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000020', 'FX_DEAL_READ',           'FX_DEAL',  'READ',        'DESK',   'Read FX Spot deals, legs, cashflows, and trade events within assigned desk',         FALSE, TRUE),
    ('40000000-0000-4000-8000-000000000021', 'FX_DEAL_GLOBAL_READ',    'FX_DEAL',  'GLOBAL_READ', 'GLOBAL', 'Read FX Spot deals, legs, cashflows, and trade events across all desks',             TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000022', 'FX_DEAL_CREATE',         'FX_DEAL',  'CREATE',      'DESK',   'Capture a new FX Spot deal in DRAFT state within assigned desk',                     TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000023', 'FX_DEAL_UPDATE',         'FX_DEAL',  'UPDATE',      'DESK',   'Edit an FX Spot deal while in DRAFT state within assigned desk',                     TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000024', 'FX_DEAL_SUBMIT',         'FX_DEAL',  'UPDATE',      'DESK',   'Submit a DRAFT deal for 4-eyes approval or STP auto-booking within assigned desk',   TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000025', 'FX_DEAL_APPROVE',        'FX_DEAL',  'APPROVE',     'DESK',   'Approve or reject a PENDING_APPROVAL deal under 4-eyes Maker-Checker in same desk',  TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000026', 'FX_DEAL_CANCEL',         'FX_DEAL',  'CANCEL',      'DESK',   'Cancel a DRAFT or PENDING_APPROVAL deal within assigned desk with mandatory reason', TRUE,  TRUE),
    ('40000000-0000-4000-8000-000000000027', 'FX_DEAL_CANCEL_BOOKED',  'FX_DEAL',  'CANCEL',      'DESK',   'Cancel an already BOOKED FX Spot deal and void contractual cashflows in same desk',  TRUE,  TRUE);

-- 5. Backfill V1 system roles with governance policy and descriptions (DEC-RBAC-04)
UPDATE roles
SET is_system         = TRUE,
    permission_policy = CASE code
                            WHEN 'SYSTEM_ADMIN' THEN 'LOCKED_CORE_ADMIN'
                            WHEN 'AUDITOR'      THEN 'LOCKED_READ_ONLY'
                            ELSE 'MODIFIABLE_WITH_SOD'
                        END,
    description       = CASE code
                            WHEN 'FO_TRADER'      THEN 'Front Office trader: desk-scoped FX Spot deal capture, edit, submit, and pre-booked cancel.'
                            WHEN 'FO_SUPERVISOR'  THEN 'Front Office supervisor: desk-scoped 4-eyes FX Spot checker approval and post-book cancellation.'
                            WHEN 'MO_RISK'        THEN 'Middle Office risk officer: cross-desk read-only FX blotter and reference data oversight.'
                            WHEN 'BO_OPERATOR'    THEN 'Back Office operations: cross-desk read-only FX deal visibility for settlement preparation.'
                            WHEN 'FINANCE_VIEWER' THEN 'Finance & accounting viewer: cross-desk read-only FX deal and cashflow reporting.'
                            WHEN 'AUDITOR'        THEN 'Internal audit & compliance: strictly read-only global oversight across audit, users, roles, sessions, and deals.'
                            WHEN 'SYSTEM_ADMIN'   THEN 'System & security administrator: IAM, RBAC, session governance, audit read, and Book STP config (zero FX deal rights).'
                        END
WHERE code IN ('FO_TRADER', 'FO_SUPERVISOR', 'MO_RISK', 'BO_OPERATOR', 'FINANCE_VIEWER', 'AUDITOR', 'SYSTEM_ADMIN');

-- 6. Seed baseline role_permissions matching docs/security/rbac-permission-catalog.md Section 5
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id
FROM roles r
JOIN permissions p ON (
    (r.code = 'FO_TRADER' AND p.code IN (
        'REF_DATA_READ', 'FX_DEAL_READ', 'FX_DEAL_CREATE', 'FX_DEAL_UPDATE', 'FX_DEAL_SUBMIT', 'FX_DEAL_CANCEL'
    ))
    OR (r.code = 'FO_SUPERVISOR' AND p.code IN (
        'REF_DATA_READ', 'FX_DEAL_READ', 'FX_DEAL_APPROVE', 'FX_DEAL_CANCEL', 'FX_DEAL_CANCEL_BOOKED'
    ))
    OR (r.code = 'MO_RISK' AND p.code IN (
        'REF_DATA_READ', 'FX_DEAL_GLOBAL_READ'
    ))
    OR (r.code = 'BO_OPERATOR' AND p.code IN (
        'REF_DATA_READ', 'FX_DEAL_GLOBAL_READ'
    ))
    OR (r.code = 'FINANCE_VIEWER' AND p.code IN (
        'REF_DATA_READ', 'FX_DEAL_GLOBAL_READ'
    ))
    OR (r.code = 'AUDITOR' AND p.code IN (
        'REF_DATA_READ', 'FX_DEAL_GLOBAL_READ', 'AUDIT_READ', 'USER_READ', 'ROLE_READ', 'SESSION_GLOBAL_READ'
    ))
    OR (r.code = 'SYSTEM_ADMIN' AND p.code IN (
        'USER_READ', 'USER_CREATE', 'USER_UPDATE', 'USER_LOCK', 'USER_PASSWORD_RESET', 'USER_ROLE_ASSIGN',
        'ROLE_READ', 'ROLE_CREATE', 'ROLE_UPDATE', 'ROLE_DELETE', 'ROLE_PERMISSION_UPDATE',
        'AUDIT_READ', 'SESSION_GLOBAL_READ', 'SESSION_REVOKE', 'REF_DATA_READ', 'BOOK_STP_UPDATE'
    ))
);

-- 7. Least-privilege application DB role grants (when tfx_app exists)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tfx_app') THEN
        GRANT SELECT ON TABLE permissions TO tfx_app;
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE roles, role_permissions TO tfx_app;
    END IF;
END $$;
