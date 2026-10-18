CREATE TABLE IF NOT EXISTS public.service_packages (
    id BIGSERIAL PRIMARY KEY,
    package_code VARCHAR(30) NOT NULL UNIQUE,
    package_name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    max_users INT CHECK (max_users IS NULL OR max_users >= 0),
    max_departments INT CHECK (max_departments IS NULL OR max_departments >= 0),
    storage_limit_gb INT CHECK (storage_limit_gb IS NULL OR storage_limit_gb >= 0),
    max_form_templates INT CHECK (max_form_templates IS NULL OR max_form_templates >= 0),
    max_tickets_per_month INT CHECK (max_tickets_per_month IS NULL OR max_tickets_per_month >= 0),
    max_ai_calls_per_month INT CHECK (max_ai_calls_per_month IS NULL OR max_ai_calls_per_month >= 0),
    features_json VARCHAR(1000) NOT NULL DEFAULT '{}',
    cpu_limit_cores INT CHECK (cpu_limit_cores IS NULL OR cpu_limit_cores >= 0),
    ram_limit_mb INT CHECK (ram_limit_mb IS NULL OR ram_limit_mb >= 0),
    price NUMERIC(15,2) NOT NULL CHECK (price >= 0),
    duration_months INT NOT NULL CHECK (duration_months > 0),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE public.tenants ADD COLUMN IF NOT EXISTS package_id BIGINT REFERENCES public.service_packages(id) ON DELETE RESTRICT;

CREATE TABLE IF NOT EXISTS public.tenant_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES public.tenants(id) ON DELETE RESTRICT,
    package_id BIGINT NOT NULL REFERENCES public.service_packages(id) ON DELETE RESTRICT,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL CHECK (end_date > start_date),
    price NUMERIC(15,2) NOT NULL CHECK (price >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','ACTIVE','EXPIRED','CANCELLED')),
    note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_tenant_subscriptions_package_status ON public.tenant_subscriptions(package_id,status);
