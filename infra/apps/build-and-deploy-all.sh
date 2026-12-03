#!/usr/bin/env bash
set -euo pipefail

REGISTRY="${REGISTRY:-hoanglong2534}"
TAG="${TAG:-0.0.11}"
NAMESPACE="${NAMESPACE:-sflow-app}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
RAG_ROOT="${RAG_ROOT:-${ROOT}/../SaaS-Multi-tenant-SFLOW/sflow-rag}"

echo "=== 1. Building Maven Java artifacts ==="
cd "${ROOT}"
mvn -B -ntp clean package -DskipTests

echo "=== 2. Building & Pushing Docker Images (${REGISTRY}, tag=${TAG}) ==="
declare -A IMAGES=(
  [auth-service]=sflow-auth-service
  [org-service]=sflow-org-service
  [form-service]=sflow-form-service
  [workflow-service]=sflow-workflow-service
  [ticket-service]=sflow-ticket-service
)

for module in "${!IMAGES[@]}"; do
  image="${REGISTRY}/${IMAGES[$module]}:${TAG}"
  echo "Building ${image}..."
  docker build \
    --build-arg "SERVICE_MODULE=${module}" \
    --tag "${image}" \
    "${ROOT}"
  echo "Pushing ${image}..."
  docker push "${image}"
done

MAIL_IMAGE="${REGISTRY}/sflow-mail-service:${TAG}"
echo "Building ${MAIL_IMAGE}..."
docker build \
  --build-arg "PROCESS_MODULE=mail-service" \
  --tag "${MAIL_IMAGE}" \
  "${ROOT}"
echo "Pushing ${MAIL_IMAGE}..."
docker push "${MAIL_IMAGE}"

RAG_IMAGE=""
if [[ -f "${RAG_ROOT}/Dockerfile" ]]; then
  RAG_IMAGE="${REGISTRY}/sflow-rag-service:${TAG}"
  echo "Building ${RAG_IMAGE} from ${RAG_ROOT}..."
  docker build --tag "${RAG_IMAGE}" "${RAG_ROOT}"
  echo "Pushing ${RAG_IMAGE}..."
  docker push "${RAG_IMAGE}"
else
  echo "Skipping rag-service image build: ${RAG_ROOT}/Dockerfile not found (set RAG_ROOT if needed)." >&2
fi

echo "=== 3. Applying Config & Deploying Images to K8s ==="
kubectl -n "${NAMESPACE}" apply -f "${ROOT}/infra/apps/backend-config.yaml"
kubectl -n "${NAMESPACE}" apply -f "${ROOT}/infra/apps/mail-service-deployment.yaml"
kubectl -n "${NAMESPACE}" apply -f "${ROOT}/infra/apps/rag-service.yaml"

for module in "${!IMAGES[@]}"; do
  image="${REGISTRY}/${IMAGES[$module]}:${TAG}"
  echo "Updating deployment/${module} -> ${image}"
  kubectl -n "${NAMESPACE}" set image "deployment/${module}" "${module}=${image}"
done
kubectl -n "${NAMESPACE}" set image "deployment/mail-service" "mail-service=${MAIL_IMAGE}"

if [[ -n "${RAG_IMAGE}" ]]; then
  echo "Updating deployment/rag-service -> ${RAG_IMAGE}"
  kubectl -n "${NAMESPACE}" set image "deployment/rag-service" "rag-service=${RAG_IMAGE}"
fi

echo "=== 4. Waiting for Rollout ==="
for module in "${!IMAGES[@]}"; do
  kubectl -n "${NAMESPACE}" rollout status "deployment/${module}" --timeout=180s
done
kubectl -n "${NAMESPACE}" rollout status deployment/mail-service --timeout=180s
if kubectl -n "${NAMESPACE}" get deployment rag-service >/dev/null 2>&1; then
  echo "Waiting for rag-service rollout (requires rag-service-secrets/sflow-backend-secrets)..."
  kubectl -n "${NAMESPACE}" rollout status "deployment/rag-service" --timeout=180s
fi

echo "=== SUCCESS: Backend services updated (including rag-service when available) ==="
