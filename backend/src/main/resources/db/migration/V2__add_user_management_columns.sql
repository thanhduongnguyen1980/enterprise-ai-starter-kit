-- Flyway V2: User Management metadata, forced password change, and search/uniqueness indexes
-- Standards: docs/standards/api-and-db-standards.md, ADR-0002 (expand-and-contract; V1 untouched)

ALTER TABLE users
    ADD COLUMN locked_at_utc                TIMESTAMPTZ  NULL,
    ADD COLUMN locked_by                    UUID         NULL REFERENCES users (user_id),
    ADD COLUMN locked_reason                VARCHAR(500) NULL,
    ADD COLUMN must_change_password         BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD COLUMN temp_password_expires_at_utc TIMESTAMPTZ  NULL,
    ADD COLUMN password_changed_at_utc      TIMESTAMPTZ  NULL,
    ADD COLUMN created_by                   UUID         NULL REFERENCES users (user_id),
    ADD COLUMN updated_by                   UUID         NULL REFERENCES users (user_id);

ALTER TABLE users
    ADD CONSTRAINT chk_users_locked_reason_not_blank
        CHECK (locked_reason IS NULL OR LENGTH(TRIM(locked_reason)) > 0),
    ADD CONSTRAINT chk_users_temp_password_requires_flag
        CHECK (temp_password_expires_at_utc IS NULL OR must_change_password = TRUE);

CREATE UNIQUE INDEX uq_users_email_lower
    ON users (LOWER(email));

CREATE INDEX idx_users_status_created_at
    ON users (status, created_at_utc DESC);

CREATE INDEX idx_users_created_at
    ON users (created_at_utc DESC);

CREATE INDEX idx_users_locked_by
    ON users (locked_by)
    WHERE locked_by IS NOT NULL;
