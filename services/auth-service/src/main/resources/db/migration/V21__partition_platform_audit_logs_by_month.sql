DO $$
DECLARE
    month_start date;
    month_end date;
    partition_name text;
    permission record;
BEGIN
    IF EXISTS (
        SELECT 1
        FROM pg_partitioned_table pt
        JOIN pg_class c ON c.oid = pt.partrelid
        WHERE c.relname = 'platform_audit_logs'
          AND c.relnamespace = 'public'::regnamespace
    ) THEN
        RETURN;
    END IF;

    ALTER TABLE public.platform_audit_logs RENAME TO platform_audit_logs_old;
    ALTER INDEX public.platform_audit_logs_pkey RENAME TO platform_audit_logs_old_pkey;
    ALTER INDEX IF EXISTS public.idx_platform_audit_created RENAME TO idx_platform_audit_created_old;

    CREATE TABLE public.platform_audit_logs (
        LIKE public.platform_audit_logs_old INCLUDING DEFAULTS INCLUDING CONSTRAINTS,
        PRIMARY KEY (id, created_at)
    ) PARTITION BY RANGE (created_at);

    -- Keep the sequence value, grants and default intact across the swap.
    ALTER SEQUENCE public.platform_audit_logs_id_seq OWNED BY public.platform_audit_logs.id;

    FOR month_start IN
        SELECT generate_series(date '2026-01-01', date '2030-12-01', interval '1 month')::date
    LOOP
        month_end := (month_start + interval '1 month')::date;
        partition_name := format('platform_audit_logs_%s', to_char(month_start, 'YYYY_MM'));
        EXECUTE format(
            'CREATE TABLE public.%I PARTITION OF public.platform_audit_logs FOR VALUES FROM (%L::timestamptz) TO (%L::timestamptz)',
            partition_name,
            to_char(month_start, 'YYYY-MM-DD') || ' 00:00:00+00',
            to_char(month_end, 'YYYY-MM-DD') || ' 00:00:00+00'
        );
    END LOOP;

    CREATE TABLE public.platform_audit_logs_default PARTITION OF public.platform_audit_logs DEFAULT;

    INSERT INTO public.platform_audit_logs SELECT * FROM public.platform_audit_logs_old;
    IF EXISTS (SELECT * FROM public.platform_audit_logs_old EXCEPT ALL SELECT * FROM public.platform_audit_logs)
       OR EXISTS (SELECT * FROM public.platform_audit_logs EXCEPT ALL SELECT * FROM public.platform_audit_logs_old) THEN
        RAISE EXCEPTION 'Audit log copy mismatch';
    END IF;

    FOR permission IN
        SELECT acl.*
        FROM pg_class c CROSS JOIN LATERAL aclexplode(c.relacl) acl
        WHERE c.oid = 'public.platform_audit_logs_old'::regclass AND acl.grantee <> c.relowner
    LOOP
        EXECUTE format('GRANT %s ON public.platform_audit_logs TO %s%s',
            permission.privilege_type,
            CASE WHEN permission.grantee = 0 THEN 'PUBLIC'
                 ELSE quote_ident(pg_get_userbyid(permission.grantee)) END,
            CASE WHEN permission.is_grantable THEN ' WITH GRANT OPTION' ELSE '' END);
    END LOOP;

    DROP TABLE public.platform_audit_logs_old;
    CREATE INDEX idx_platform_audit_created ON public.platform_audit_logs (created_at DESC, id DESC);
END $$;
