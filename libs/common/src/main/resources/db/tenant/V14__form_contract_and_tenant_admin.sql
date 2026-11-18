-- BE-64: TENANT_ADMIN is a role, not a permission code. Remove the leaked catalog
-- entry so GET /api/t/me no longer returns 38 permissions (catalog: 37).
DELETE FROM role_permissions WHERE permission_code = 'TENANT_ADMIN';

-- BE-08: form template/field columns required by the frontend contract.
ALTER TABLE form_templates ADD COLUMN IF NOT EXISTS archive_reason VARCHAR(20);
ALTER TABLE form_templates DROP CONSTRAINT IF EXISTS form_templates_archive_reason_check;
ALTER TABLE form_templates
  ADD CONSTRAINT form_templates_archive_reason_check
  CHECK (archive_reason IS NULL OR archive_reason IN ('WITHDRAWN', 'SUPERSEDED'));

ALTER TABLE form_fields ADD COLUMN IF NOT EXISTS placeholder VARCHAR(200);
ALTER TABLE form_fields ADD COLUMN IF NOT EXISTS help_text VARCHAR(500);
ALTER TABLE form_fields ADD COLUMN IF NOT EXISTS default_value TEXT;
