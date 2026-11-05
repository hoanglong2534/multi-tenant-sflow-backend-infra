-- Destructive reset for a development/test environment.
-- Keeps service packages, platform admins, platform audit history, and contact requests.
-- Run against the master database as the PostgreSQL superuser (longpxh).

DO $$
BEGIN
    IF current_database() <> 'sflow' THEN
        RAISE EXCEPTION 'Refusing reset: expected database sflow, connected to %', current_database();
    END IF;
END
$$;

BEGIN;

-- Remove every tenant schema, including orphan schemas left by failed provisioning.
DO $$
DECLARE
    tenant_schema RECORD;
BEGIN
    FOR tenant_schema IN
        SELECT schema_name
        FROM information_schema.schemata
        WHERE left(schema_name, 7) = 'tenant_'
    LOOP
        EXECUTE format('DROP SCHEMA %I CASCADE', tenant_schema.schema_name);
    END LOOP;
END
$$;

-- Remove rows that restrict deleting tenant subscriptions and invoices.
DELETE FROM public.payment_transactions;
DELETE FROM public.payment_attempts;
DELETE FROM public.tenant_backups;
DELETE FROM public.invoices;
DELETE FROM public.tenant_subscriptions;
DELETE FROM public.restore_uploads;

-- Credentials queued for old tenants must not be sent after the reset.
DELETE FROM public.mail_outbox;

-- Invalidate outstanding tenant password-reset links, while keeping platform-admin tokens.
DELETE FROM public.password_reset_tokens
WHERE tenant_code IN (SELECT code FROM public.tenants);

-- Keep the leads, but make previously converted requests available for another test.
UPDATE public.contact_requests
SET status = CASE WHEN status = 'CONVERTED' THEN 'NEW' ELSE status END,
    tenant_id = NULL,
    updated_at = now()
WHERE status = 'CONVERTED' OR tenant_id IS NOT NULL;

DELETE FROM public.tenants;

-- Restart IDs for tenant-owned master records cleared above.
ALTER SEQUENCE public.tenants_id_seq RESTART WITH 1;
ALTER SEQUENCE public.tenant_subscriptions_id_seq RESTART WITH 1;
ALTER SEQUENCE public.invoices_id_seq RESTART WITH 1;
ALTER SEQUENCE public.payment_attempts_id_seq RESTART WITH 1;
ALTER SEQUENCE public.payment_transactions_id_seq RESTART WITH 1;
ALTER SEQUENCE public.tenant_backups_id_seq RESTART WITH 1;
ALTER SEQUENCE public.mail_outbox_id_seq RESTART WITH 1;

COMMIT;

SELECT count(*) AS tenants_remaining FROM public.tenants;
SELECT schema_name
FROM information_schema.schemata
WHERE left(schema_name, 7) = 'tenant_'
ORDER BY schema_name;
