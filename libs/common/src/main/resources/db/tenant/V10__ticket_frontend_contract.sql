ALTER TABLE tickets
    ADD COLUMN IF NOT EXISTS priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    ADD COLUMN IF NOT EXISTS completed_at TIMESTAMPTZ;

ALTER TABLE tickets DROP CONSTRAINT IF EXISTS ck_tickets_priority;
ALTER TABLE tickets ADD CONSTRAINT ck_tickets_priority
    CHECK (priority IN ('LOW', 'NORMAL', 'HIGH', 'URGENT'));

ALTER TABLE ticket_steps
    ADD COLUMN IF NOT EXISTS step_name VARCHAR(200),
    ADD COLUMN IF NOT EXISTS step_type VARCHAR(20),
    ADD COLUMN IF NOT EXISTS due_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS assigned_by_rule VARCHAR(30),
    ADD COLUMN IF NOT EXISTS created_from VARCHAR(30) NOT NULL DEFAULT 'WORKFLOW';

UPDATE ticket_steps s
SET step_name = COALESCE(s.step_name, ws.name),
    step_type = COALESCE(s.step_type, ws.step_type)
FROM workflow_steps ws
WHERE ws.id = s.workflow_step_id;

CREATE INDEX IF NOT EXISTS idx_ticket_steps_due_date
    ON ticket_steps(due_date) WHERE status = 'PENDING' AND due_date IS NOT NULL;

ALTER TABLE ticket_attachments
    ADD COLUMN IF NOT EXISTS file_size BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS field_key VARCHAR(100);

ALTER TABLE delegations ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ NOT NULL DEFAULT now();
