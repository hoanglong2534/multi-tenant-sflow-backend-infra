DO $$
DECLARE
  tenant_schema text := current_schema();
BEGIN
  EXECUTE format(
    'GRANT SELECT ON ALL TABLES IN SCHEMA %I TO sflow_auth_app, sflow_org_app, sflow_form_app, sflow_workflow_app, sflow_ticket_app, sflow_rag_app',
    tenant_schema
  );
  EXECUTE format(
    'GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA %I TO sflow_auth_app, sflow_org_app, sflow_form_app, sflow_workflow_app, sflow_ticket_app, sflow_rag_app',
    tenant_schema
  );

  EXECUTE format(
    'GRANT SELECT, UPDATE ON TABLE %I.users TO sflow_auth_app',
    tenant_schema
  );
  EXECUTE format(
    'GRANT INSERT, UPDATE, DELETE ON TABLE %I.org_levels, %I.departments, %I.positions, %I.users, %I.roles, %I.role_permissions, %I.user_roles, %I.bulk_import_jobs, %I.tenant_audit_logs TO sflow_org_app',
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema
  );
  EXECUTE format(
    'GRANT INSERT, UPDATE, DELETE ON TABLE %I.form_categories, %I.form_fields, %I.form_templates, %I.form_versions TO sflow_form_app',
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema
  );
  EXECUTE format(
    'GRANT INSERT, UPDATE, DELETE ON TABLE %I.workflows, %I.workflow_steps TO sflow_workflow_app',
    tenant_schema,
    tenant_schema
  );
  EXECUTE format(
    'GRANT INSERT, UPDATE, DELETE ON TABLE %I.tickets, %I.ticket_steps, %I.ticket_attachments, %I.cancel_requests, %I.delegations, %I.notifications, %I.transfer_requests TO sflow_ticket_app',
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema
  );
  EXECUTE format(
    'GRANT INSERT, UPDATE, DELETE ON TABLE %I.assistant_configs, %I.chat_messages, %I.chat_sessions, %I.knowledge_chunks, %I.knowledge_documents, %I.knowledge_processing_runs, %I.knowledge_document_links TO sflow_rag_app',
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema,
    tenant_schema
  );
END
$$;
