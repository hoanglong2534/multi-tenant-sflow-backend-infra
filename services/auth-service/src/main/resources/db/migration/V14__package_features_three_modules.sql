-- BE-43: seed/backfill packages whose features_json predates the three-module contract
-- (tickets / report / ai). Legacy rows carrying only {"ai": ...} gain the missing keys so
-- /api/t/me reports the full module set and the enterprise package unlocks reports.
UPDATE public.service_packages
SET features_json = jsonb_set(
        jsonb_set(features_json::jsonb, '{tickets}', 'true'::jsonb, true), '{report}', 'true'::jsonb, true)::text,
    updated_at = now()
WHERE NOT (features_json::jsonb ? 'tickets')
   OR NOT (features_json::jsonb ? 'report');
