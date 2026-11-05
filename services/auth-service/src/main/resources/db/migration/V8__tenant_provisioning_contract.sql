ALTER TABLE public.tenants
    ADD COLUMN IF NOT EXISTS tax_code VARCHAR(20),
    ADD COLUMN IF NOT EXISTS admin_email VARCHAR(100),
    ADD COLUMN IF NOT EXISTS phone VARCHAR(20),
    ADD COLUMN IF NOT EXISTS address VARCHAR(500),
    ADD COLUMN IF NOT EXISTS effective_date DATE,
    ADD COLUMN IF NOT EXISTS expire_date DATE,
    ADD COLUMN IF NOT EXISTS admin_username VARCHAR(100),
    ADD COLUMN IF NOT EXISTS admin_full_name VARCHAR(100),
    ADD COLUMN IF NOT EXISTS provisioning_error TEXT,
    ADD COLUMN IF NOT EXISTS terminated_at TIMESTAMPTZ;

ALTER TABLE public.tenants DROP CONSTRAINT IF EXISTS tenants_status_check;
ALTER TABLE public.tenants ADD CONSTRAINT tenants_status_check
    CHECK (status IN ('PENDING','PROVISIONING','PROVISION_FAILED','ACTIVE','SUSPENDED','EXPIRED','DELETED'));

CREATE TABLE IF NOT EXISTS public.tenant_provisioning_steps (
    tenant_id BIGINT NOT NULL REFERENCES public.tenants(id) ON DELETE CASCADE,
    step_no SMALLINT NOT NULL CHECK (step_no BETWEEN 1 AND 6),
    step_name VARCHAR(40) NOT NULL,
    state VARCHAR(12) NOT NULL CHECK (state IN ('PENDING','RUNNING','DONE','FAILED')),
    duration_ms BIGINT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, step_no)
);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.tenant_provisioning_steps TO sflow_org_app;
