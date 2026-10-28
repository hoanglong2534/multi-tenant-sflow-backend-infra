CREATE TABLE IF NOT EXISTS knowledge_processing_runs (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT NOT NULL REFERENCES knowledge_documents(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'QUEUED'
        CHECK (status IN ('QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED')),
    error_message TEXT,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_knowledge_processing_runs_document
    ON knowledge_processing_runs(document_id, created_at DESC);

CREATE TABLE IF NOT EXISTS knowledge_document_links (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT NOT NULL REFERENCES knowledge_documents(id) ON DELETE CASCADE,
    form_id BIGINT,
    ticket_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (form_id IS NOT NULL OR ticket_id IS NOT NULL)
);

CREATE INDEX IF NOT EXISTS idx_knowledge_document_links_form
    ON knowledge_document_links(form_id);

CREATE INDEX IF NOT EXISTS idx_knowledge_document_links_ticket
    ON knowledge_document_links(ticket_id);

CREATE UNIQUE INDEX IF NOT EXISTS uq_knowledge_document_link
    ON knowledge_document_links(document_id, COALESCE(form_id, 0), COALESCE(ticket_id, 0));

ALTER TABLE chat_messages
    ADD COLUMN IF NOT EXISTS token_count INT NOT NULL DEFAULT 0;
