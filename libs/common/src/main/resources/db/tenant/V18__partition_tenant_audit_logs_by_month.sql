DO $$
DECLARE
    month_start date;
    month_end date;
    partition_name text;
    permission record;
    current_schema_oid oid := (SELECT oid FROM pg_namespace WHERE nspname = current_schema());
BEGIN
    IF EXISTS (
        SELECT 1
        FROM pg_partitioned_table pt
        JOIN pg_class c ON c.oid = pt.partrelid
        WHERE c.relname = 'tenant_audit_logs'
          AND c.relnamespace = current_schema_oid
    ) THEN
        RETURN;
    END IF;

    ALTER TABLE tenant_audit_logs RENAME TO tenant_audit_logs_old;
    ALTER INDEX tenant_audit_logs_pkey RENAME TO tenant_audit_logs_old_pkey;
    ALTER INDEX IF EXISTS idx_tenant_audit_created RENAME TO idx_tenant_audit_created_old;

    CREATE TABLE tenant_audit_logs (
        LIKE tenant_audit_logs_old INCLUDING DEFAULTS INCLUDING CONSTRAINTS,
        PRIMARY KEY (id, created_at)
    ) PARTITION BY RANGE (created_at);

    -- Keep the sequence value, grants and default intact across the swap.
    ALTER SEQUENCE tenant_audit_logs_id_seq OWNED BY tenant_audit_logs.id;

    FOR month_start IN
        SELECT generate_series(date '2026-01-01', date '2030-12-01', interval '1 month')::date
    LOOP
        month_end := (month_start + interval '1 month')::date;
        partition_name := format('tenant_audit_logs_%s', to_char(month_start, 'YYYY_MM'));
        EXECUTE format(
            'CREATE TABLE %I PARTITION OF tenant_audit_logs FOR VALUES FROM (%L::timestamptz) TO (%L::timestamptz)',
            partition_name,
            to_char(month_start, 'YYYY-MM-DD') || ' 00:00:00+00',
            to_char(month_end, 'YYYY-MM-DD') || ' 00:00:00+00'
        );
    END LOOP;

    CREATE TABLE tenant_audit_logs_default PARTITION OF tenant_audit_logs DEFAULT;

    INSERT INTO tenant_audit_logs SELECT * FROM tenant_audit_logs_old;
    IF EXISTS (SELECT * FROM tenant_audit_logs_old EXCEPT ALL SELECT * FROM tenant_audit_logs)
       OR EXISTS (SELECT * FROM tenant_audit_logs EXCEPT ALL SELECT * FROM tenant_audit_logs_old) THEN
        RAISE EXCEPTION 'Audit log copy mismatch';
    END IF;

    FOR permission IN
        SELECT acl.*
        FROM pg_class c CROSS JOIN LATERAL aclexplode(c.relacl) acl
        WHERE c.oid = 'tenant_audit_logs_old'::regclass AND acl.grantee <> c.relowner
    LOOP
        EXECUTE format('GRANT %s ON tenant_audit_logs TO %s%s',
            permission.privilege_type,
            CASE WHEN permission.grantee = 0 THEN 'PUBLIC'
                 ELSE quote_ident(pg_get_userbyid(permission.grantee)) END,
            CASE WHEN permission.is_grantable THEN ' WITH GRANT OPTION' ELSE '' END);
    END LOOP;

    DROP TABLE tenant_audit_logs_old;
    CREATE INDEX idx_tenant_audit_created ON tenant_audit_logs (created_at DESC, id DESC);
END $$;
