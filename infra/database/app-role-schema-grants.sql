GRANT CONNECT ON DATABASE sflow TO
  sflow_auth_app,
  sflow_org_app,
  sflow_form_app,
  sflow_workflow_app,
  sflow_ticket_app,
  sflow_rag_app;

GRANT USAGE, CREATE ON SCHEMA public TO
  sflow_auth_app,
  sflow_org_app,
  sflow_form_app,
  sflow_workflow_app,
  sflow_ticket_app,
  sflow_rag_app;

GRANT CREATE ON DATABASE sflow TO sflow_org_app;
ALTER ROLE sflow_org_app CREATEDB CREATEROLE;

DO $$
DECLARE
  tenant_schema record;
BEGIN
  FOR tenant_schema IN
    SELECT schema_name
    FROM information_schema.schemata
    WHERE left(schema_name, 7) = 'tenant_'
  LOOP
    EXECUTE format(
      'GRANT USAGE, CREATE ON SCHEMA %I TO sflow_auth_app, sflow_org_app, sflow_form_app, sflow_workflow_app, sflow_ticket_app, sflow_rag_app',
      tenant_schema.schema_name
    );
  END LOOP;
END
$$;
