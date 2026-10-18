CREATE TABLE IF NOT EXISTS org_levels (
    id BIGSERIAL PRIMARY KEY,
    level_name VARCHAR(100) NOT NULL UNIQUE,
    level_order INT NOT NULL CHECK (level_order BETWEEN 1 AND 5),
    description TEXT,
    CONSTRAINT uq_org_levels_order UNIQUE (level_order) DEFERRABLE INITIALLY DEFERRED
);

INSERT INTO org_levels (level_name, level_order)
VALUES ('Công ty', 1), ('Phòng ban', 2), ('Nhóm', 3)
ON CONFLICT (level_order) DO NOTHING;

INSERT INTO org_levels (level_name, level_order)
SELECT 'Cấp ' || level_order, level_order
FROM generate_series(4, (SELECT greatest(coalesce(max(level), 3), 3) FROM departments)) AS level_order
WHERE level_order <= 5
ON CONFLICT (level_order) DO NOTHING;

ALTER TABLE departments ADD COLUMN IF NOT EXISTS level_id BIGINT;
ALTER TABLE departments ADD COLUMN IF NOT EXISTS deputy_manager_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE departments ADD COLUMN IF NOT EXISTS description TEXT;
UPDATE departments d SET level_id = l.id FROM org_levels l WHERE l.level_order = d.level AND d.level_id IS NULL;
ALTER TABLE departments ADD CONSTRAINT fk_departments_level
    FOREIGN KEY (level_id) REFERENCES org_levels(id) ON DELETE RESTRICT;
CREATE INDEX IF NOT EXISTS idx_departments_level_id ON departments(level_id);
ALTER TABLE delegations ADD COLUMN IF NOT EXISTS reason VARCHAR(500);
ALTER TABLE ticket_steps ADD COLUMN IF NOT EXISTS delegated_from_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS idx_delegations_owner_dates ON delegations(delegator_id, start_date, end_date) WHERE status='ACTIVE';
CREATE INDEX IF NOT EXISTS idx_ticket_steps_delegated_from ON ticket_steps(delegated_from_user_id) WHERE delegated_from_user_id IS NOT NULL;
ALTER TABLE transfer_requests ALTER COLUMN target_user_id DROP NOT NULL;
ALTER TABLE transfer_requests ADD COLUMN IF NOT EXISTS decision_note TEXT;
ALTER TABLE transfer_requests ADD COLUMN IF NOT EXISTS decided_by BIGINT REFERENCES users(id);
ALTER TABLE transfer_requests ADD COLUMN IF NOT EXISTS assigned_user_id BIGINT REFERENCES users(id);
ALTER TABLE transfer_requests ADD COLUMN IF NOT EXISTS decided_at TIMESTAMPTZ;
ALTER TABLE cancel_requests ADD COLUMN IF NOT EXISTS decision_note TEXT;
ALTER TABLE cancel_requests ADD COLUMN IF NOT EXISTS decided_by BIGINT REFERENCES users(id);
ALTER TABLE cancel_requests ADD COLUMN IF NOT EXISTS decided_at TIMESTAMPTZ;
