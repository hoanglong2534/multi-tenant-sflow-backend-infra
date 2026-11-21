-- BE-73 / BE-74: the authoritative form -> workflow link moves to form_templates.
-- workflows.form_id is kept for one release for ticket-service compatibility;
-- FormService dual-writes it while all readers migrate to form_templates.workflow_id.

ALTER TABLE form_templates
  ADD COLUMN IF NOT EXISTS workflow_id BIGINT,
  ADD COLUMN IF NOT EXISTS version INTEGER,
  ADD COLUMN IF NOT EXISTS archived_at TIMESTAMPTZ;

-- Backfill from the legacy link on workflows: prefer PUBLISHED, then DRAFT,
-- then the oldest linked workflow so the choice is deterministic on existing tenants.
UPDATE form_templates f
SET workflow_id = (
    SELECT w.id
    FROM workflows w
    WHERE w.form_id = f.id
    ORDER BY CASE w.status WHEN 'PUBLISHED' THEN 0 WHEN 'DRAFT' THEN 1 ELSE 2 END, w.id
    LIMIT 1
)
WHERE f.workflow_id IS NULL;

UPDATE form_templates
SET version = GREATEST(1, COALESCE(current_version, 0))
WHERE version IS NULL;

UPDATE form_templates SET archived_at = updated_at
WHERE status = 'ARCHIVED' AND archived_at IS NULL;

ALTER TABLE form_templates ALTER COLUMN version SET NOT NULL;

ALTER TABLE form_templates DROP CONSTRAINT IF EXISTS ck_form_templates_version;
ALTER TABLE form_templates
  ADD CONSTRAINT ck_form_templates_version CHECK (version >= 1);

-- Generated column before dropping the old UNIQUE(form_code): there is never a
-- moment with two PUBLISHED rows sharing a code.
ALTER TABLE form_templates
  ADD COLUMN IF NOT EXISTS published_form_code VARCHAR(50)
  GENERATED ALWAYS AS (
    CASE WHEN status = 'PUBLISHED' THEN form_code ELSE NULL::varchar(50) END
  ) STORED;

CREATE UNIQUE INDEX IF NOT EXISTS uq_form_templates_published
  ON form_templates (published_form_code);

-- V1 created form_code VARCHAR(50) UNIQUE. Drop every form_code-only unique
-- constraint/index (name varies between Flyway/H2 and hand-created databases).
DO $$
DECLARE constraint_name text;
BEGIN
  FOR constraint_name IN
    SELECT con.conname
    FROM pg_constraint con
    JOIN pg_attribute att ON att.attrelid = con.conrelid AND att.attname = 'form_code'
    WHERE con.conrelid = 'form_templates'::regclass
      AND con.contype = 'u'
      AND con.conkey = ARRAY[att.attnum]::smallint[]
  LOOP
    EXECUTE 'ALTER TABLE form_templates DROP CONSTRAINT ' || quote_ident(constraint_name);
  END LOOP;
END $$;

DO $$
DECLARE index_name text;
BEGIN
  FOR index_name IN
    SELECT i.relname
    FROM pg_index x
    JOIN pg_class i ON i.oid = x.indexrelid
    JOIN pg_attribute att ON att.attrelid = x.indrelid AND att.attname = 'form_code'
    WHERE x.indrelid = 'form_templates'::regclass
      AND x.indisunique
      AND x.indnatts = 1
      AND x.indkey[0] = att.attnum
  LOOP
    EXECUTE 'DROP INDEX IF EXISTS ' || quote_ident(index_name);
  END LOOP;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uq_form_templates_code_version
  ON form_templates (form_code, version);

ALTER TABLE form_templates DROP CONSTRAINT IF EXISTS fk_form_templates_workflow_id;
ALTER TABLE form_templates
  ADD CONSTRAINT fk_form_templates_workflow_id
  FOREIGN KEY (workflow_id) REFERENCES workflows (id) ON DELETE RESTRICT;

-- BE-74: round-robin cursor. NULL means the rotation starts from the beginning.
ALTER TABLE workflow_steps
  ADD COLUMN IF NOT EXISTS last_assigned_user_id BIGINT REFERENCES users (id) ON DELETE SET NULL;

ALTER TABLE workflow_steps DROP CONSTRAINT IF EXISTS ck_workflow_steps_assignment_strategy;
ALTER TABLE workflow_steps
  ADD CONSTRAINT ck_workflow_steps_assignment_strategy
  CHECK (assignment_strategy IS NULL
    OR assignment_strategy IN ('MANUAL', 'ROUND_ROBIN', 'LOAD_BALANCING', 'QUEUE'));
