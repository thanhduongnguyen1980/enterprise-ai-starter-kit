-- Flyway V2: Create least-privilege application database role (tfx_app)
-- This migration creates the tfx_app PostgreSQL role with minimal privileges.
-- It requires superuser privileges to execute (typically run by Flyway with a privileged user).

-- Create the application role with no login capability and no role inheritance
-- This follows the principle of least privilege for database application accounts
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tfx_app') THEN
        CREATE ROLE tfx_app WITH NOINHERIT NOLOGIN;
    END IF;
END $$;

-- Grant minimal required privileges on audit_events table
-- tfx_app should only be able to INSERT (write audit logs) and SELECT (read own logs if needed)
-- UPDATE and DELETE are explicitly revoked to enforce append-only audit trail
DO $$
BEGIN
    -- Revoke any excessive privileges first
    REVOKE UPDATE, DELETE, TRUNCATE ON TABLE audit_events FROM tfx_app;
    -- Grant least-privilege access
    GRANT SELECT, INSERT ON TABLE audit_events TO tfx_app;
    
    -- Grant usage on sequences if audit_events uses serial/identity columns
    -- (not needed for UUID primary keys, but included for completeness)
    GRANT USAGE ON ALL SEQUENCES IN SCHEMA public TO tfx_app;
END $$;

-- Grant usage on schema for the application to access its tables
GRANT USAGE ON SCHEMA public TO tfx_app;

-- Grant necessary table permissions for application tables
-- These are the tables the application needs to read/write during normal operation
DO $$
DECLARE
    tbl text;
BEGIN
    FOR tbl IN 
        SELECT tablename FROM pg_tables 
        WHERE schemaname = 'public' 
        AND tablename IN ('users', 'roles', 'user_roles', 'desks', 'user_desks', 'user_sessions', 'permissions', 'role_permissions')
    LOOP
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE %I TO tfx_app', tbl);
    END LOOP;
END $$;