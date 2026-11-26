-- BE-06: org-service has its own Flyway history table, so the columns added for auth-service
-- in V18 must be applied again for the master schema used by this service.
ALTER TABLE public.tenant_backups
    ADD COLUMN IF NOT EXISTS created_by_admin_id BIGINT REFERENCES public.system_admins(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS schema_version VARCHAR(20);
