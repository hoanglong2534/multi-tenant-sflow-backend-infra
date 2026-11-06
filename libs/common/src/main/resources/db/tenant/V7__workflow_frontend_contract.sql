-- Keep workflow data compatible with the tenant workflow editor contract.
ALTER TABLE workflows ADD COLUMN IF NOT EXISTS workflow_code VARCHAR(30);
UPDATE workflows
SET workflow_code = 'WF_' || lpad(id::text, 6, '0')
WHERE workflow_code IS NULL OR btrim(workflow_code) = '';
ALTER TABLE workflows ALTER COLUMN workflow_code SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_workflows_workflow_code ON workflows (workflow_code);

ALTER TABLE workflows DROP CONSTRAINT IF EXISTS workflows_status_check;
UPDATE workflows SET status = CASE status WHEN 'ACTIVE' THEN 'PUBLISHED' WHEN 'INACTIVE' THEN 'DRAFT' ELSE status END;
ALTER TABLE workflows ADD CONSTRAINT workflows_status_check CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'));

ALTER TABLE workflow_steps ADD COLUMN IF NOT EXISTS step_code VARCHAR(30);
UPDATE workflow_steps
SET step_code = 'STEP_' || lpad(id::text, 6, '0')
WHERE step_code IS NULL OR btrim(step_code) = '';
ALTER TABLE workflow_steps ALTER COLUMN step_code SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_workflow_steps_code ON workflow_steps (workflow_id, step_code);
ALTER TABLE workflow_steps ADD COLUMN IF NOT EXISTS approver_rank_level INT;
ALTER TABLE workflow_steps ADD COLUMN IF NOT EXISTS approver_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE workflow_steps ADD COLUMN IF NOT EXISTS approver_role_id BIGINT REFERENCES roles(id) ON DELETE SET NULL;
ALTER TABLE workflow_steps ADD COLUMN IF NOT EXISTS handling_department_id BIGINT REFERENCES departments(id) ON DELETE SET NULL;
ALTER TABLE workflow_steps ADD COLUMN IF NOT EXISTS fallback_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE workflow_steps ADD COLUMN IF NOT EXISTS sla_hours INT;
ALTER TABLE workflow_steps ADD COLUMN IF NOT EXISTS approver_type VARCHAR(40);
ALTER TABLE workflow_steps DROP CONSTRAINT IF EXISTS workflow_steps_assignment_type_check;
ALTER TABLE workflow_steps ADD CONSTRAINT workflow_steps_assignment_type_check
  CHECK (assignment_type IN ('ROLE', 'USER', 'DEPARTMENT_HEAD', 'DIRECT_MANAGER', 'SUBMITTER_DEPT_HEAD', 'RANK_THRESHOLD', 'DEPARTMENT_POOL'));
UPDATE workflow_steps SET approver_type = CASE assignment_type
  WHEN 'USER' THEN 'SPECIFIC_USER'
  WHEN 'ROLE' THEN 'SPECIFIC_ROLE'
  WHEN 'DEPARTMENT_HEAD' THEN 'DEPARTMENT_MANAGER'
  WHEN 'DIRECT_MANAGER' THEN 'DEPARTMENT_MANAGER'
  WHEN 'SUBMITTER_DEPT_HEAD' THEN 'DEPARTMENT_MANAGER'
  ELSE 'DEPARTMENT_POOL'
END WHERE approver_type IS NULL;
UPDATE workflow_steps
SET approver_user_id = CASE WHEN assignment_type = 'USER' AND assignment_value->>'userId' ~ '^[0-9]+$' THEN (assignment_value->>'userId')::bigint ELSE approver_user_id END,
    approver_role_id = CASE WHEN assignment_type = 'ROLE' AND assignment_value->>'roleId' ~ '^[0-9]+$' THEN (assignment_value->>'roleId')::bigint ELSE approver_role_id END;
