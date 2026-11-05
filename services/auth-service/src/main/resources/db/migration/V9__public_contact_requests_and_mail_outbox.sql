CREATE TABLE IF NOT EXISTS public.contact_requests (
    id BIGSERIAL PRIMARY KEY,
    company_name VARCHAR(255) NOT NULL,
    contact_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL,
    phone VARCHAR(30) NOT NULL,
    package_id BIGINT REFERENCES public.service_packages(id) ON DELETE SET NULL,
    expected_users INTEGER,
    message VARCHAR(1000),
    status VARCHAR(20) NOT NULL DEFAULT 'NEW'
        CHECK (status IN ('NEW','CONTACTED','CONVERTED','REJECTED')),
    note VARCHAR(1000),
    tenant_id BIGINT REFERENCES public.tenants(id) ON DELETE SET NULL,
    ip_address INET,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (expected_users IS NULL OR expected_users BETWEEN 1 AND 100000)
);
CREATE INDEX IF NOT EXISTS idx_contact_requests_created ON public.contact_requests(created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_contact_requests_ip_created ON public.contact_requests(ip_address, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_contact_requests_status_created ON public.contact_requests(status, created_at DESC);

CREATE TABLE IF NOT EXISTS public.mail_outbox (
    id BIGSERIAL PRIMARY KEY,
    recipient_email VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    encrypted_body TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','SENDING','SENT','FAILED')),
    attempts INTEGER NOT NULL DEFAULT 0,
    available_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_error VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_mail_outbox_pending ON public.mail_outbox(available_at, id)
    WHERE status IN ('PENDING','SENDING');

GRANT SELECT, INSERT, UPDATE, DELETE ON public.contact_requests, public.mail_outbox TO sflow_org_app;
GRANT USAGE, SELECT ON SEQUENCE public.contact_requests_id_seq, public.mail_outbox_id_seq TO sflow_org_app;
