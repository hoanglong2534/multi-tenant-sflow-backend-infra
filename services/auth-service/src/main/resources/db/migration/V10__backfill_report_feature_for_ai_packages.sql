-- Legacy packages that enabled AI but predate the report flag retain the existing default
-- application module and gain the report module. Preserve an explicit false/true setting.
UPDATE public.service_packages
SET features_json = jsonb_set(features_json::jsonb, '{report}', 'true'::jsonb, true)::text,
    updated_at = now()
WHERE NOT (features_json::jsonb ? 'report')
  AND COALESCE((features_json::jsonb ->> 'ai')::boolean, false);
