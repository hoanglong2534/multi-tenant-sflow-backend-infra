#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
SECRET_ENV_FILE="${SECRET_ENV_FILE:-${ROOT}/.env.backend}"
DB_NAMESPACE="sflow-postgres-namespace"
CLUSTER_POD="cluster-postgres-1"

if [[ ! -f "${SECRET_ENV_FILE}" ]]; then
  echo "Secret env file not found: ${SECRET_ENV_FILE}" >&2
  echo "Copy infra/apps/backend-secrets.env.example to .env.backend and fill it in." >&2
  exit 1
fi

python3 - "${SECRET_ENV_FILE}" "${DB_NAMESPACE}" <<'PY' | kubectl apply -f -
import base64
import json
import sys
from pathlib import Path

env_path, namespace = sys.argv[1:]
values = {}
for raw_line in Path(env_path).read_text().splitlines():
    line = raw_line.strip()
    if not line or line.startswith("#"):
        continue
    key, separator, value = line.partition("=")
    if separator:
        values[key.strip()] = value.strip()

roles = {
    "sflow_auth_app": "SFLOW_AUTH_DB_PASSWORD",
    "sflow_org_app": "SFLOW_ORG_DB_PASSWORD",
    "sflow_form_app": "SFLOW_FORM_DB_PASSWORD",
    "sflow_workflow_app": "SFLOW_WORKFLOW_DB_PASSWORD",
    "sflow_ticket_app": "SFLOW_TICKET_DB_PASSWORD",
    "sflow_rag_app": "SFLOW_RAG_DB_PASSWORD",
    "longpxh": "LONGPXH_DB_PASSWORD",
}
documents = []
for username, password_key in roles.items():
    password = values.get(password_key, "")
    if not password or password.startswith("REPLACE_"):
        raise SystemExit(f"Set {password_key} in {env_path} before bootstrapping DB roles")
    secret_name = "longpxh-db-login" if username == "longpxh" else username.replace("_app", "-db-login").replace("_", "-")
    documents.append(
        {
            "apiVersion": "v1",
            "kind": "Secret",
            "metadata": {
                "name": secret_name,
                "namespace": namespace,
                "labels": {"cnpg.io/reload": "true"},
            },
            "type": "kubernetes.io/basic-auth",
            "data": {
                "username": base64.b64encode(username.encode()).decode(),
                "password": base64.b64encode(password.encode()).decode(),
            },
        }
    )
print("\n---\n".join(json.dumps(document) for document in documents))
PY

kubectl apply -f "${ROOT}/infra/database/cluster-postgres.yaml"

owner_user="$(kubectl -n "${DB_NAMESPACE}" get secret cluster-postgres-app -o jsonpath='{.data.username}' | base64 -d)"
owner_password="$(kubectl -n "${DB_NAMESPACE}" get secret cluster-postgres-app -o jsonpath='{.data.password}' | base64 -d)"
org_password="$(kubectl -n "${DB_NAMESPACE}" get secret sflow-org-db-login -o jsonpath='{.data.password}' | base64 -d)"
auth_password="$(kubectl -n "${DB_NAMESPACE}" get secret sflow-auth-db-login -o jsonpath='{.data.password}' | base64 -d)"
trap 'unset owner_user owner_password org_password auth_password app_password' EXIT

roles_query="SELECT count(*) FROM pg_roles WHERE rolname IN ('sflow_auth_app','sflow_org_app','sflow_form_app','sflow_workflow_app','sflow_ticket_app','sflow_rag_app','longpxh')"
for attempt in $(seq 1 30); do
  role_count="$(kubectl exec -n "${DB_NAMESPACE}" "${CLUSTER_POD}" -- env "PGPASSWORD=${owner_password}" psql -h 127.0.0.1 -U "${owner_user}" -d sflow -Atc "${roles_query}" 2>/dev/null || true)"
  [[ "${role_count}" == "6" ]] && break
  sleep 2
done
if [[ "${role_count:-}" != "7" ]]; then
  echo "CloudNativePG has not reconciled all seven managed roles yet. Check: kubectl -n ${DB_NAMESPACE} describe cluster cluster-postgres" >&2
  exit 1
fi

kubectl exec -i -n "${DB_NAMESPACE}" "${CLUSTER_POD}" -- env "PGPASSWORD=${owner_password}" psql -h 127.0.0.1 -U "${owner_user}" -d sflow -v ON_ERROR_STOP=1 -f - <"${ROOT}/infra/database/app-role-schema-grants.sql"
kubectl exec -n "${DB_NAMESPACE}" "${CLUSTER_POD}" -- env "PGPASSWORD=${org_password}" psql -h 127.0.0.1 -U sflow_org_app -d sflow -v ON_ERROR_STOP=1 -c 'GRANT REFERENCES ON TABLE public.users TO sflow_ticket_app'

# Platform administration and reports run in org-service, while platform tables are owned by auth-service.
kubectl exec -n "${DB_NAMESPACE}" "${CLUSTER_POD}" -- env "PGPASSWORD=${auth_password}" psql -h 127.0.0.1 -U sflow_auth_app -d sflow -v ON_ERROR_STOP=1 -c 'GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.tenants, public.system_admins, public.platform_audit_logs, public.service_packages, public.invoices, public.payment_attempts, public.payment_transactions, public.tenant_subscriptions, public.tenant_backups, public.restore_uploads, public.bulk_import_jobs TO sflow_org_app; GRANT USAGE, SELECT ON SEQUENCE public.tenants_id_seq, public.system_admins_id_seq, public.password_reset_tokens_id_seq, public.platform_audit_logs_id_seq, public.service_packages_id_seq, public.tenant_subscriptions_id_seq, public.invoices_id_seq, public.payment_attempts_id_seq, public.tenant_backups_id_seq, public.payment_transactions_id_seq TO sflow_org_app; ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO sflow_org_app; ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT ON SEQUENCES TO sflow_org_app'

# Let the DBeaver database owner inspect public service tables without making it a superuser.
while IFS=: read -r app_role secret_name; do
  app_password="$(kubectl -n "${DB_NAMESPACE}" get secret "${secret_name}" -o jsonpath='{.data.password}' | base64 -d)"
  kubectl exec -n "${DB_NAMESPACE}" "${CLUSTER_POD}" -- env "PGPASSWORD=${app_password}" psql -h 127.0.0.1 -U "${app_role}" -d sflow -v ON_ERROR_STOP=1 -c "DO \$\$ DECLARE item record; BEGIN FOR item IN SELECT schemaname, tablename FROM pg_tables WHERE schemaname = 'public' AND tableowner = current_user LOOP EXECUTE format('GRANT SELECT ON TABLE %I.%I TO sflow_system_admin', item.schemaname, item.tablename); END LOOP; END \$\$; ALTER DEFAULT PRIVILEGES FOR ROLE ${app_role} IN SCHEMA public GRANT SELECT ON TABLES TO sflow_system_admin;"
done <<'ROLES'
sflow_auth_app:sflow-auth-db-login
sflow_org_app:sflow-org-db-login
sflow_form_app:sflow-form-db-login
sflow_workflow_app:sflow-workflow-db-login
sflow_ticket_app:sflow-ticket-db-login
sflow_rag_app:sflow-rag-db-login
ROLES

echo "Six non-superuser app roles are ready; org-service platform-table privileges and DBeaver read privileges are granted."
