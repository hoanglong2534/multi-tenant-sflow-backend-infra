ALTER TABLE public.tenants
    ADD COLUMN IF NOT EXISTS schema_version VARCHAR(20);

CREATE TABLE IF NOT EXISTS public.tenant_schema_upgrades (
    id BIGSERIAL PRIMARY KEY,
    run_code UUID NOT NULL,
    tenant_id BIGINT NOT NULL REFERENCES public.tenants(id) ON DELETE RESTRICT,
    from_version VARCHAR(20),
    target_version VARCHAR(20) NOT NULL,
    to_version VARCHAR(20),
    status VARCHAR(20) NOT NULL DEFAULT 'RUNNING'
        CHECK (status IN ('RUNNING','SUCCESS','FAILED')),
    failed_script VARCHAR(255),
    error_message VARCHAR(2000),
    started_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at TIMESTAMPTZ,
    duration_ms INTEGER CHECK (duration_ms IS NULL OR duration_ms >= 0),
    triggered_by_admin_id BIGINT REFERENCES public.system_admins(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_tenant_schema_upgrades_run
    ON public.tenant_schema_upgrades(run_code, id);
CREATE INDEX IF NOT EXISTS idx_tenant_schema_upgrades_tenant_started
    ON public.tenant_schema_upgrades(tenant_id, started_at DESC);
GRANT SELECT, INSERT, UPDATE, DELETE ON public.tenant_schema_upgrades TO sflow_org_app;
GRANT USAGE, SELECT ON SEQUENCE public.tenant_schema_upgrades_id_seq TO sflow_org_app;
