CREATE TABLE IF NOT EXISTS public.invoices (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES public.tenants(id) ON DELETE RESTRICT,
    subscription_id BIGINT REFERENCES public.tenant_subscriptions(id) ON DELETE RESTRICT,
    invoice_number VARCHAR(50) NOT NULL UNIQUE,
    amount NUMERIC(15,2) NOT NULL CHECK (amount >= 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'VND',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','PROCESSING','PAID','FAILED','CANCELLED','EXPIRED')),
    due_date DATE,
    paid_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.payment_attempts (
    id BIGSERIAL PRIMARY KEY,
    invoice_id BIGINT NOT NULL REFERENCES public.invoices(id) ON DELETE CASCADE,
    provider VARCHAR(30) NOT NULL,
    transaction_reference VARCHAR(150),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    amount NUMERIC(15,2) NOT NULL CHECK (amount >= 0),
    provider_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.tenant_backups (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES public.tenants(id) ON DELETE RESTRICT,
    status VARCHAR(20) NOT NULL DEFAULT 'REQUESTED',
    file_key TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at TIMESTAMPTZ
);
ALTER TABLE public.tenant_backups ADD COLUMN IF NOT EXISTS backup_type VARCHAR(30) NOT NULL DEFAULT 'FULL';
ALTER TABLE public.tenant_backups ADD COLUMN IF NOT EXISTS file_name VARCHAR(255);
ALTER TABLE public.tenant_backups ADD COLUMN IF NOT EXISTS file_size_bytes BIGINT;
ALTER TABLE public.tenant_backups ADD COLUMN IF NOT EXISTS checksum_sha256 CHAR(64);
ALTER TABLE public.tenant_backups ADD COLUMN IF NOT EXISTS file_content BYTEA;
CREATE TABLE IF NOT EXISTS public.restore_uploads (
    id UUID PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES public.tenants(id) ON DELETE CASCADE,
    file_content BYTEA NOT NULL,
    tenant_code VARCHAR(30) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_invoices_tenant_status ON public.invoices(tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_payment_attempts_invoice ON public.payment_attempts(invoice_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_payment_attempt_provider_reference
    ON public.payment_attempts(provider, transaction_reference)
    WHERE transaction_reference IS NOT NULL;
