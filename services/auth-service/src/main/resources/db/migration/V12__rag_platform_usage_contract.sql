ALTER TABLE public.tenants
    ADD COLUMN IF NOT EXISTS db_host VARCHAR(255),
    ADD COLUMN IF NOT EXISTS db_port INTEGER,
    ADD COLUMN IF NOT EXISTS db_name VARCHAR(63),
    ADD COLUMN IF NOT EXISTS db_user VARCHAR(63),
    ADD COLUMN IF NOT EXISTS db_password_encrypted TEXT;
ALTER TABLE public.service_packages
    ADD COLUMN IF NOT EXISTS max_knowledge_chunks INTEGER CHECK (max_knowledge_chunks IS NULL OR max_knowledge_chunks >= 0);

CREATE TABLE IF NOT EXISTS public.tenant_usages (
    tenant_id BIGINT NOT NULL REFERENCES public.tenants(id) ON DELETE CASCADE,
    usage_month DATE NOT NULL CHECK (EXTRACT(DAY FROM usage_month) = 1),
    ai_call_count BIGINT NOT NULL DEFAULT 0 CHECK (ai_call_count >= 0),
    knowledge_chunk_count BIGINT NOT NULL DEFAULT 0 CHECK (knowledge_chunk_count >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, usage_month)
);
CREATE INDEX IF NOT EXISTS idx_tenant_usages_month ON public.tenant_usages(usage_month DESC);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.tenant_usages TO sflow_org_app;
