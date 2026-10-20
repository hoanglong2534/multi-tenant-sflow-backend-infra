CREATE TABLE IF NOT EXISTS public.bulk_import_jobs (
    id UUID PRIMARY KEY,
    tenant_code VARCHAR(30) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    total_rows INTEGER NOT NULL CHECK (total_rows >= 0),
    created_rows INTEGER NOT NULL DEFAULT 0 CHECK (created_rows >= 0),
    skipped_rows INTEGER NOT NULL DEFAULT 0 CHECK (skipped_rows >= 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('PREVIEWED','COMPLETED','FAILED')),
    error_details JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_by BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE public.restore_uploads ADD COLUMN IF NOT EXISTS checksum_sha256 CHAR(64);
