ALTER TABLE workflow_steps
    ADD COLUMN IF NOT EXISTS assignment_strategy TEXT
        CHECK (assignment_strategy IN ('ROUND_ROBIN', 'LOAD_BALANCING', 'QUEUE', 'MANUAL'));
