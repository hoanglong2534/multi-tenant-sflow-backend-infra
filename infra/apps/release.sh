#!/usr/bin/env bash
set -euo pipefail

REGISTRY="${REGISTRY:?Set REGISTRY, for example docker.io/your-dockerhub-user}"
TAG="${TAG:-dev-$(date +%Y%m%d%H%M)}"
NAMESPACE="${NAMESPACE:-sflow-app}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
SECRET_ENV_FILE="${SECRET_ENV_FILE:-${ROOT}/.env.backend}"
MAIL_SECRET_ENV_FILE="${MAIL_SECRET_ENV_FILE:-${ROOT}/.env.mail}"
RAG_SECRET_ENV_FILE="${RAG_SECRET_ENV_FILE:-${ROOT}/.env.rag}"
IMAGE_PULL_SECRET="${IMAGE_PULL_SECRET:-${GHCR_PULL_SECRET:-}}"
RAG_ROOT="${RAG_ROOT:-${ROOT}/../SaaS-Multi-tenant-SFLOW/sflow-rag}"

if [[ ! -f "${SECRET_ENV_FILE}" ]]; then
  echo "Secret env file not found: ${SECRET_ENV_FILE}" >&2
  echo "Copy infra/apps/backend-secrets.env.example to .env.backend and fill it in." >&2
  exit 1
fi

required_keys=(
  SFLOW_JWT_SECRET_BASE64
  SFLOW_APP_AES_KEY_BASE64
  SFLOW_AUTH_DB_PASSWORD
  SFLOW_ORG_DB_PASSWORD
  SFLOW_FORM_DB_PASSWORD
  SFLOW_WORKFLOW_DB_PASSWORD
  SFLOW_TICKET_DB_PASSWORD
  SFLOW_RAG_DB_PASSWORD
)
for key in "${required_keys[@]}"; do
  if ! awk -F= -v key="${key}" '$1 == key && length(substr($0, index($0, "=") + 1)) > 0 { found=1 } END { exit !found }' "${SECRET_ENV_FILE}"; then
    echo "${key} is missing or empty in ${SECRET_ENV_FILE}" >&2
    exit 1
  fi
done

if ! awk -F= '$1 == "SFLOW_INTERNAL_TOKEN" && length(substr($0, index($0, "=") + 1)) > 0 { found=1 } END { exit !found }' "${SECRET_ENV_FILE}"; then
  echo "Warning: SFLOW_INTERNAL_TOKEN is missing or empty in ${SECRET_ENV_FILE}; rag-service and internal service calls require it." >&2
fi

if [[ -n "${IMAGE_PULL_SECRET}" ]]; then
  docker_config="${DOCKER_CONFIG:-${HOME}/.docker}/config.json"
  if [[ ! -r "${docker_config}" ]]; then
    echo "Docker credentials file not found: ${docker_config}" >&2
    echo "Run docker login for ${REGISTRY%%/*}, or publish the images publicly." >&2
    exit 1
  fi
fi

kubectl -n sflow-postgres-namespace get service cluster-postgres-rw >/dev/null
kubectl -n sflow-shared-infra get service redis-service >/dev/null

echo "Precondition: the PostgreSQL login roles and their schema/table grants must already exist."
echo "The passwords in ${SECRET_ENV_FILE} must match those PostgreSQL roles."
echo "For private registry repositories, configure an imagePullSecret before deploying."
read -r -p "Continue building and deploying ${TAG} to ${NAMESPACE}? [y/N] " answer
[[ "${answer}" == "y" || "${answer}" == "Y" ]] || exit 0

bash "${ROOT}/infra/database/bootstrap-app-roles.sh"

kubectl apply -f "${ROOT}/infra/apps/namespace.yaml"
if [[ -n "${IMAGE_PULL_SECRET}" ]]; then
  docker_config="${DOCKER_CONFIG:-${HOME}/.docker}/config.json"
  kubectl -n "${NAMESPACE}" create secret generic "${IMAGE_PULL_SECRET}" \
    --type=kubernetes.io/dockerconfigjson \
    --from-file=".dockerconfigjson=${docker_config}" \
    --dry-run=client -o yaml | kubectl apply -f -
  kubectl -n "${NAMESPACE}" patch serviceaccount default \
    --type=merge -p "{\"imagePullSecrets\":[{\"name\":\"${IMAGE_PULL_SECRET}\"}]}"
fi
secret_args=(--from-env-file="${SECRET_ENV_FILE}")
if [[ -f "${MAIL_SECRET_ENV_FILE}" ]]; then
  secret_args+=(--from-env-file="${MAIL_SECRET_ENV_FILE}")
fi
kubectl -n "${NAMESPACE}" create secret generic sflow-backend-secrets \
  "${secret_args[@]}" \
  --dry-run=client -o yaml | kubectl apply -f -

if [[ -f "${RAG_SECRET_ENV_FILE}" ]]; then
  if awk -F= '$1 == "GEMINI_API_KEY" && length(substr($0, index($0, "=") + 1)) > 0 { found=1 } END { exit !found }' "${RAG_SECRET_ENV_FILE}"; then
    kubectl -n "${NAMESPACE}" create secret generic rag-service-secrets \
      --from-env-file="${RAG_SECRET_ENV_FILE}" \
      --dry-run=client -o yaml | kubectl apply -f -
  else
    echo "Warning: GEMINI_API_KEY is missing or empty in ${RAG_SECRET_ENV_FILE}; rag-service (APP_ENV=prod) will fail to start until rag-service-secrets is set." >&2
  fi
else
  echo "Warning: RAG secret env file not found: ${RAG_SECRET_ENV_FILE}. Create it from infra/apps/rag-service-secrets.env.example if deploying rag-service." >&2
fi

REGISTRY="${REGISTRY}" TAG="${TAG}" RAG_ROOT="${RAG_ROOT}" bash "${ROOT}/infra/apps/build-images.sh"
REGISTRY="${REGISTRY}" TAG="${TAG}" NAMESPACE="${NAMESPACE}" bash "${ROOT}/infra/apps/deploy.sh"

echo "Rollout completed. Check: kubectl -n ${NAMESPACE} get pods"
