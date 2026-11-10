CREATE TABLE IF NOT EXISTS ticket_submission_history (
    ticket_id BIGINT NOT NULL REFERENCES tickets(id) ON DELETE CASCADE,
    submission_round INTEGER NOT NULL,
    submitted_values JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (ticket_id, submission_round)
);

GRANT SELECT, INSERT ON TABLE ticket_submission_history TO CURRENT_USER;
