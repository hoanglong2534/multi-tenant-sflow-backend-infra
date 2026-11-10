ALTER TABLE positions
    ADD COLUMN IF NOT EXISTS position_code VARCHAR(30),
    ADD COLUMN IF NOT EXISTS rank_level INTEGER,
    ADD COLUMN IF NOT EXISTS department_id BIGINT REFERENCES departments(id) ON DELETE SET NULL;

UPDATE positions
SET position_code = 'POSITION_' || id::text
WHERE position_code IS NULL OR btrim(position_code) = '';

UPDATE positions
SET rank_level = LEAST(id, 99)::integer
WHERE rank_level IS NULL;

ALTER TABLE positions ALTER COLUMN position_code SET NOT NULL;
ALTER TABLE positions ALTER COLUMN rank_level SET NOT NULL;
ALTER TABLE positions DROP CONSTRAINT IF EXISTS ck_positions_rank_level;
ALTER TABLE positions ADD CONSTRAINT ck_positions_rank_level CHECK (rank_level BETWEEN 1 AND 99);
CREATE UNIQUE INDEX IF NOT EXISTS uq_positions_position_code ON positions(position_code);

ALTER TABLE roles ADD COLUMN IF NOT EXISTS role_code VARCHAR(30);
UPDATE roles
SET role_code = LEFT(regexp_replace(upper(name), '[^A-Z0-9]+', '_', 'g'), 20) || '_' || id::text
WHERE role_code IS NULL OR btrim(role_code) = '';
ALTER TABLE roles ALTER COLUMN role_code SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_roles_role_code ON roles(role_code);

CREATE TABLE IF NOT EXISTS position_roles (
    position_id BIGINT NOT NULL REFERENCES positions(id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    PRIMARY KEY (position_id, role_id)
);

INSERT INTO role_permissions(role_id, permission_code)
SELECT r.id, permission_code
FROM roles r
CROSS JOIN unnest(ARRAY[
    'ORG_VIEW','ORG_EDIT','ORG_LEVEL_EDIT','POSITION_VIEW','POSITION_EDIT',
    'USER_VIEW','USER_CREATE','USER_EDIT','USER_LOCK','USER_RESET_PASSWORD',
    'ROLE_VIEW','ROLE_EDIT','CATEGORY_EDIT','FORM_VIEW','FORM_CREATE','FORM_EDIT','FORM_PUBLISH','FORM_ARCHIVE',
    'WORKFLOW_VIEW','WORKFLOW_EDIT','WORKFLOW_PUBLISH','ASSIGNMENT_RULE_EDIT',
    'TICKET_CREATE','TICKET_VIEW_OWN','TICKET_VIEW_DEPT','TICKET_VIEW_ALL','TICKET_APPROVE','TICKET_PROCESS',
    'TICKET_FORWARD','TICKET_REASSIGN','TICKET_CANCEL','DELEGATION_MANAGE','REPORT_VIEW','REPORT_EXPORT',
    'KNOWLEDGE_MANAGE','KNOWLEDGE_QUERY','AUDIT_VIEW','BRANDING_EDIT'
]) AS permission_code
WHERE r.is_system = true
ON CONFLICT DO NOTHING;

DELETE FROM role_permissions rp
USING roles r
WHERE rp.role_id = r.id AND r.is_system = true AND rp.permission_code = 'TENANT_ADMIN';
