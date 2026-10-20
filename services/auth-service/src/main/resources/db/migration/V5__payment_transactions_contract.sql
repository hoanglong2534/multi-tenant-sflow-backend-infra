CREATE TABLE IF NOT EXISTS public.payment_transactions (
    id BIGSERIAL PRIMARY KEY,
    invoice_id BIGINT NOT NULL REFERENCES public.invoices(id) ON DELETE RESTRICT,
    txn_ref VARCHAR(100) NOT NULL UNIQUE,
    gateway_txn_no VARCHAR(100),
    amount NUMERIC(15,2) NOT NULL CHECK (amount >= 0),
    bank_code VARCHAR(30),
    response_code VARCHAR(10),
    status VARCHAR(20) NOT NULL DEFAULT 'INITIATED'
        CHECK (status IN ('INITIATED','SUCCESS','FAILED','SUSPICIOUS')),
    raw_response TEXT,
    pay_date TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_payment_transactions_invoice
    ON public.payment_transactions(invoice_id);
