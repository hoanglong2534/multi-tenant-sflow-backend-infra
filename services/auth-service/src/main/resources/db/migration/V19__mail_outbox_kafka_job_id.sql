ALTER TABLE public.mail_outbox
    ADD COLUMN IF NOT EXISTS job_id UUID;

CREATE UNIQUE INDEX IF NOT EXISTS idx_mail_outbox_job_id
    ON public.mail_outbox(job_id)
    WHERE job_id IS NOT NULL;
