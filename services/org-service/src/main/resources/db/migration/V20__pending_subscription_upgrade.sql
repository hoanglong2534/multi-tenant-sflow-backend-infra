ALTER TABLE public.tenant_subscriptions
    ADD COLUMN IF NOT EXISTS replaces_subscription_id BIGINT REFERENCES public.tenant_subscriptions(id);
