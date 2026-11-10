ALTER TABLE public.service_packages
    ADD COLUMN IF NOT EXISTS cpu_limit_millicores INT
        CHECK (cpu_limit_millicores IS NULL OR cpu_limit_millicores BETWEEN 250 AND 64000);

UPDATE public.service_packages
SET cpu_limit_millicores = CASE package_code
    WHEN 'BASIC' THEN 250
    WHEN 'ADVANCED' THEN 500
    WHEN 'ENTERPRISE' THEN 1000
    ELSE cpu_limit_millicores
END
WHERE package_code IN ('BASIC', 'ADVANCED', 'ENTERPRISE');

UPDATE public.service_packages
SET ram_limit_mb = CASE package_code
    WHEN 'BASIC' THEN 256
    WHEN 'ADVANCED' THEN 512
    WHEN 'ENTERPRISE' THEN 1024
    ELSE ram_limit_mb
END
WHERE package_code IN ('BASIC', 'ADVANCED', 'ENTERPRISE');

UPDATE public.service_packages
SET max_users = CASE package_code
        WHEN 'BASIC' THEN 20 WHEN 'ADVANCED' THEN 100 WHEN 'ENTERPRISE' THEN 500 END,
    max_departments = CASE package_code
        WHEN 'BASIC' THEN 10 WHEN 'ADVANCED' THEN 50 WHEN 'ENTERPRISE' THEN 200 END,
    storage_limit_gb = CASE package_code
        WHEN 'BASIC' THEN 1 WHEN 'ADVANCED' THEN 5 WHEN 'ENTERPRISE' THEN 20 END,
    max_form_templates = CASE package_code
        WHEN 'BASIC' THEN 10 WHEN 'ADVANCED' THEN 50 ELSE NULL END,
    max_tickets_per_month = CASE package_code
        WHEN 'BASIC' THEN 200 WHEN 'ADVANCED' THEN 2000 WHEN 'ENTERPRISE' THEN 10000 END,
    max_ai_calls_per_month = CASE package_code
        WHEN 'BASIC' THEN 0 WHEN 'ADVANCED' THEN 500 WHEN 'ENTERPRISE' THEN 2000 END,
    max_knowledge_chunks = CASE package_code
        WHEN 'BASIC' THEN 0 WHEN 'ADVANCED' THEN 5000 WHEN 'ENTERPRISE' THEN 20000 END,
    cpu_limit_cores = NULL
WHERE package_code IN ('BASIC', 'ADVANCED', 'ENTERPRISE');
