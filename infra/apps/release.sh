#!/usr/bin/env bash
set -euo pipefail

REGISTRY="${REGISTRY:?Set REGISTRY, for example docker.io/your-dockerhub-user}"
TAG="${TAG:-dev-$(date +%Y%m%d%H%M)}"
NAMESPACE="${NAMESPACE:-sflow-app}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
SECRET_ENV_FILE="${SECRET_ENV_FILE:-${ROOT}/.env.backend}"
MAIL_SECRET_ENV_FILE="${MAIL_SECRET_ENV_FILE:-${ROOT}/.env.mail}"
IMAGE_PULL_SECRET="${IMAGE_PULL_SECRET:-${GHCR_PULL_SECRET:-}}"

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

echo "Precondition: the six PostgreSQL login roles and their schema/table grants must already exist."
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

REGISTRY="${REGISTRY}" TAG="${TAG}" bash "${ROOT}/infra/apps/build-images.sh"
REGISTRY="${REGISTRY}" TAG="${TAG}" NAMESPACE="${NAMESPACE}" bash "${ROOT}/infra/apps/deploy.sh"

echo "Backend rollout completed. Check: kubectl -n ${NAMESPACE} get pods"
