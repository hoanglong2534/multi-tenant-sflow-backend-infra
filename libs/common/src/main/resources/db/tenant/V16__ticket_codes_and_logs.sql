-- BE-66 / BE-74 / RBE-25: ticket codes, completion time, approval log and counters.
-- Mọi câu lệnh đều idempotent: an toàn nếu V15 đã từng được áp dụng với các thay đổi này.

-- Bỏ unique/index cũ của V1 (VARCHAR(50)) trước khi mở rộng cột ticket_code.
DO $$
DECLARE constraint_name text;
BEGIN
  FOR constraint_name IN
    SELECT con.conname
    FROM pg_constraint con
    JOIN pg_attribute att ON att.attrelid = con.conrelid AND att.attname = 'ticket_code'
    WHERE con.conrelid = 'tickets'::regclass
      AND con.contype = 'u'
      AND con.conkey = ARRAY[att.attnum]::smallint[]
  LOOP
    EXECUTE 'ALTER TABLE tickets DROP CONSTRAINT ' || quote_ident(constraint_name);
  END LOOP;
END $$;

DO $$
DECLARE index_name text;
BEGIN
  FOR index_name IN
    SELECT i.relname
    FROM pg_index x
    JOIN pg_class i ON i.oid = x.indexrelid
    JOIN pg_attribute att ON att.attrelid = x.indrelid AND att.attname = 'ticket_code'
    WHERE x.indrelid = 'tickets'::regclass
      AND x.indisunique
      AND x.indnatts = 1
      AND x.indkey[0] = att.attnum
  LOOP
    EXECUTE 'DROP INDEX IF EXISTS ' || quote_ident(index_name);
  END LOOP;
END $$;

ALTER TABLE tickets ALTER COLUMN ticket_code TYPE VARCHAR(80);
CREATE UNIQUE INDEX IF NOT EXISTS uq_tickets_ticket_code
  ON tickets (ticket_code) WHERE ticket_code IS NOT NULL;
ALTER TABLE tickets ADD COLUMN IF NOT EXISTS completed_at TIMESTAMPTZ;

UPDATE tickets t
SET completed_at = COALESCE(t.updated_at, t.created_at)
WHERE t.status IN ('APPROVED', 'REJECTED') AND t.completed_at IS NULL;

-- RBE-25: nhật ký xử lý ticket, dùng chung cho luồng tra cứu và đồng bộ RAG.
CREATE TABLE IF NOT EXISTS ticket_approval_logs (
  id UUID PRIMARY KEY,
  -- tickets.id / ticket_steps.id are BIGSERIAL (BIGINT); TicketApplicationService
  -- passes long/Long for ticket_id and step_id. UUID here made the FK impossible.
  ticket_id BIGINT NOT NULL REFERENCES tickets (id) ON DELETE CASCADE,
  step_id BIGINT,
  step_code VARCHAR(64),
  action VARCHAR(32) NOT NULL,
  actor_id BIGINT,
  actor_name VARCHAR(255),
  target_id BIGINT,
  from_status VARCHAR(32),
  to_status VARCHAR(32),
  comment TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE ticket_approval_logs ADD COLUMN IF NOT EXISTS target_id BIGINT;
CREATE INDEX IF NOT EXISTS idx_ticket_approval_logs_ticket
  ON ticket_approval_logs (ticket_id, created_at);

-- BE-66 / BR-49: per-form monthly ticket code counters.
CREATE TABLE IF NOT EXISTS code_sequences (
  id BIGSERIAL PRIMARY KEY,
  seq_key VARCHAR(100) NOT NULL,
  last_number INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE code_sequences ALTER COLUMN seq_key TYPE VARCHAR(100);
CREATE UNIQUE INDEX IF NOT EXISTS uq_code_sequences_seq_key
  ON code_sequences (seq_key);
ALTER TABLE code_sequences DROP CONSTRAINT IF EXISTS ck_code_sequences_last;
ALTER TABLE code_sequences
  ADD CONSTRAINT ck_code_sequences_last CHECK (last_number BETWEEN 0 AND 9999);
