#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
BACKEND_ENV="${ROOT}/.env.backend"
RAG_ENV="${ROOT}/.env.rag"

umask 077

if [[ -e "${BACKEND_ENV}" ]]; then
  echo "Skipping ${BACKEND_ENV} (already exists)." >&2
else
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
  } >"${BACKEND_ENV}"
  chmod 600 "${BACKEND_ENV}"
  echo "Created ${BACKEND_ENV} with random credentials. It is excluded from Git."
fi

if [[ -e "${RAG_ENV}" ]]; then
  echo "Skipping ${RAG_ENV} (already exists)." >&2
else
  {
    echo "# Gemini API key for rag-service (required when APP_ENV=prod / LLM_PROVIDER=gemini)."
    echo "GEMINI_API_KEY="
  } >"${RAG_ENV}"
  chmod 600 "${RAG_ENV}"
  echo "Created ${RAG_ENV}. Set GEMINI_API_KEY before deploying rag-service."
fi
