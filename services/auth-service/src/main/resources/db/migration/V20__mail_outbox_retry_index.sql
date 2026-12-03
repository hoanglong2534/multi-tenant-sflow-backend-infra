CREATE INDEX IF NOT EXISTS idx_mail_outbox_retry_due
    ON public.mail_outbox(status, available_at, id)
    WHERE status IN ('PENDING', 'FAILED', 'SENDING');
