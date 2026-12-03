#!/usr/bin/env bash
set -euo pipefail

REGISTRY="${REGISTRY:?Set REGISTRY, for example docker.io/your-dockerhub-user}"
TAG="${TAG:-0.0.1}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
RAG_ROOT="${RAG_ROOT:-${ROOT}/../SaaS-Multi-tenant-SFLOW/sflow-rag}"

declare -A IMAGES=(
  [auth-service]=sflow-auth-service
  [org-service]=sflow-org-service
  [form-service]=sflow-form-service
  [workflow-service]=sflow-workflow-service
  [ticket-service]=sflow-ticket-service
)

for module in "${!IMAGES[@]}"; do
  image="${REGISTRY}/${IMAGES[$module]}:${TAG}"
  echo "Building ${image}"
  docker build \
    --build-arg "SERVICE_MODULE=${module}" \
    --tag "${image}" \
    "${ROOT}"
  docker push "${image}"
done

mail_image="${REGISTRY}/sflow-mail-service:${TAG}"
echo "Building ${mail_image}"
docker build \
  --build-arg "PROCESS_MODULE=mail-service" \
  --tag "${mail_image}" \
  "${ROOT}"
docker push "${mail_image}"

if [[ -f "${RAG_ROOT}/Dockerfile" ]]; then
  rag_image="${REGISTRY}/sflow-rag-service:${TAG}"
  echo "Building ${rag_image} from ${RAG_ROOT}"
  docker build --tag "${rag_image}" "${RAG_ROOT}"
  docker push "${rag_image}"
else
  echo "Skipping rag-service image build: ${RAG_ROOT}/Dockerfile not found (set RAG_ROOT if needed)." >&2
fi

echo "Images pushed with tag ${TAG}"
