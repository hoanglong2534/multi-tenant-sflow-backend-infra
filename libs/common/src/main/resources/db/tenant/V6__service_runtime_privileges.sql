DO $$
DECLARE
  tenant_schema text := current_schema();
  tenant_role text := current_user;
BEGIN
  -- Tenant clusters use one application role; the legacy shared deployment
  -- used one role per service. Grant to the role that owns this connection.
  EXECUTE format(
    'GRANT USAGE ON SCHEMA %I TO %I',
    tenant_schema,
    tenant_role
  );
  EXECUTE format(
    'GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA %I TO %I',
    tenant_schema,
    tenant_role
  );
  EXECUTE format(
    'GRANT USAGE, SELECT, UPDATE ON ALL SEQUENCES IN SCHEMA %I TO %I',
    tenant_schema,
    tenant_role
  );
END
$$;
