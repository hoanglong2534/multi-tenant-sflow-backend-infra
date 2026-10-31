GRANT SELECT, INSERT, UPDATE, DELETE ON
    public.tenants,
    public.system_admins,
    public.platform_audit_logs,
    public.service_packages,
    public.invoices,
    public.payment_attempts,
    public.payment_transactions,
    public.tenant_subscriptions,
    public.tenant_backups,
    public.restore_uploads,
    public.bulk_import_jobs
TO sflow_org_app;

GRANT USAGE, SELECT ON SEQUENCE
    public.tenants_id_seq,
    public.system_admins_id_seq,
    public.password_reset_tokens_id_seq,
    public.platform_audit_logs_id_seq,
    public.service_packages_id_seq,
    public.tenant_subscriptions_id_seq,
    public.invoices_id_seq,
    public.payment_attempts_id_seq,
    public.tenant_backups_id_seq,
    public.payment_transactions_id_seq
TO sflow_org_app;
