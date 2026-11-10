#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
OUTPUT="${ROOT}/.env.backend"

if [[ -e "${OUTPUT}" ]]; then
  echo "Refusing to overwrite ${OUTPUT}; edit it manually or move it aside first." >&2
  exit 1
fi

umask 077
{
  printf 'SFLOW_JWT_SECRET_BASE64=%s\n' "$(openssl rand -base64 32 | tr -d '\n')"
  printf 'SFLOW_APP_AES_KEY_BASE64=%s\n' "$(openssl rand -base64 32 | tr -d '\n')"
  printf 'SFLOW_INTERNAL_TOKEN=%s\n' "$(openssl rand -hex 32)"
  printf 'SFLOW_AUTH_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SFLOW_ORG_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SFLOW_FORM_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SFLOW_WORKFLOW_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SFLOW_TICKET_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'SFLOW_RAG_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)"
  printf 'LONGPXH_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)"
} >"${OUTPUT}"

chmod 600 "${OUTPUT}"
echo "Created ${OUTPUT} with random credentials. It is excluded from Git."
