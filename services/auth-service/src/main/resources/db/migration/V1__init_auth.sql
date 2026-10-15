CREATE TABLE IF NOT EXISTS public.tenants (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(30) UNIQUE NOT NULL,
    display_name VARCHAR(200) NOT NULL,
    logo_url TEXT,
    primary_color VARCHAR(7),
    default_language VARCHAR(5) DEFAULT 'vi',
    status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','SUSPENDED','DELETED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS public.system_admins (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(100) UNIQUE NOT NULL,
    password_hash TEXT NOT NULL,
    full_name VARCHAR(200),
    email VARCHAR(200),
    status TEXT NOT NULL DEFAULT 'ACTIVE',
    must_change_password BOOLEAN DEFAULT false,
    failed_login_attempts INT DEFAULT 0,
    locked_until TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS public.password_reset_tokens (
    id BIGSERIAL PRIMARY KEY,
    token_hash CHAR(64) UNIQUE NOT NULL,
    user_id BIGINT,
    admin_id BIGINT,
    tenant_code VARCHAR(30),
    expires_at TIMESTAMPTZ NOT NULL,
    used BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK ((user_id IS NOT NULL AND admin_id IS NULL AND tenant_code IS NOT NULL) OR
           (user_id IS NULL AND admin_id IS NOT NULL AND tenant_code IS NULL))
);
CREATE INDEX IF NOT EXISTS idx_password_reset_tokens_expiry ON public.password_reset_tokens(expires_at) WHERE used=false;
CREATE TABLE IF NOT EXISTS public.platform_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    actor_admin_id BIGINT,
    action VARCHAR(100) NOT NULL,
    detail JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
