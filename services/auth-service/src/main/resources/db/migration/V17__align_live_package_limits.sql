UPDATE public.service_packages
SET max_users = CASE package_code
        WHEN 'STANDARD' THEN 20
        WHEN 'PROFESSIONAL' THEN 100
        WHEN 'ENTERPRISE' THEN 500
        ELSE max_users
    END,
    max_departments = CASE package_code
        WHEN 'STANDARD' THEN 10
        WHEN 'PROFESSIONAL' THEN 50
        WHEN 'ENTERPRISE' THEN 200
        ELSE max_departments
    END,
    storage_limit_gb = CASE package_code
        WHEN 'STANDARD' THEN 1
        WHEN 'PROFESSIONAL' THEN 5
        WHEN 'ENTERPRISE' THEN 20
        ELSE storage_limit_gb
    END,
    max_form_templates = CASE package_code
        WHEN 'STANDARD' THEN 10
        WHEN 'PROFESSIONAL' THEN 50
        WHEN 'ENTERPRISE' THEN NULL
        ELSE max_form_templates
    END,
    max_tickets_per_month = CASE package_code
        WHEN 'STANDARD' THEN 200
        WHEN 'PROFESSIONAL' THEN 2000
        WHEN 'ENTERPRISE' THEN 10000
        ELSE max_tickets_per_month
    END,
    max_ai_calls_per_month = CASE package_code
        WHEN 'STANDARD' THEN 0
        WHEN 'PROFESSIONAL' THEN 500
        WHEN 'ENTERPRISE' THEN 2000
        ELSE max_ai_calls_per_month
    END,
    max_knowledge_chunks = CASE package_code
        WHEN 'STANDARD' THEN 0
        WHEN 'PROFESSIONAL' THEN 5000
        WHEN 'ENTERPRISE' THEN 20000
        ELSE max_knowledge_chunks
    END,
    cpu_limit_millicores = CASE package_code
        WHEN 'STANDARD' THEN 250
        WHEN 'PROFESSIONAL' THEN 500
        WHEN 'ENTERPRISE' THEN 1000
        ELSE cpu_limit_millicores
    END,
    ram_limit_mb = CASE package_code
        WHEN 'STANDARD' THEN 256
        WHEN 'PROFESSIONAL' THEN 512
        WHEN 'ENTERPRISE' THEN 1024
        ELSE ram_limit_mb
    END,
    cpu_limit_cores = NULL,
    updated_at = now()
WHERE package_code IN ('STANDARD', 'PROFESSIONAL', 'ENTERPRISE');
