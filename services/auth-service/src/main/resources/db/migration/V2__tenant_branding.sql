ALTER TABLE public.tenants ADD COLUMN IF NOT EXISTS branding_display_name VARCHAR(200);
ALTER TABLE public.system_admins ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMPTZ;
