ALTER TABLE form_templates
  ADD COLUMN IF NOT EXISTS form_type VARCHAR(20) NOT NULL DEFAULT 'APPROVAL';

ALTER TABLE form_templates
  DROP CONSTRAINT IF EXISTS form_templates_form_type_check;

ALTER TABLE form_templates
  ADD CONSTRAINT form_templates_form_type_check
  CHECK (form_type IN ('APPROVAL', 'SERVICE'));

ALTER TABLE form_categories
  ADD COLUMN IF NOT EXISTS category_code VARCHAR(30);

UPDATE form_categories
SET category_code = 'CAT_' || id::text
WHERE category_code IS NULL OR btrim(category_code) = '';

ALTER TABLE form_categories
  ALTER COLUMN category_code SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_form_categories_category_code
  ON form_categories (category_code);
