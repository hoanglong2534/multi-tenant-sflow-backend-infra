ALTER TABLE public.mail_outbox
    ADD COLUMN IF NOT EXISTS tenant_id BIGINT REFERENCES public.tenants(id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS idx_mail_outbox_tenant_latest
    ON public.mail_outbox(tenant_id, id DESC) WHERE tenant_id IS NOT NULL;

GRANT SELECT, INSERT, UPDATE, DELETE ON public.mail_outbox TO sflow_org_app;
