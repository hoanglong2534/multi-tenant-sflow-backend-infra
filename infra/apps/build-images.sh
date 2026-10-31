#!/usr/bin/env bash
set -euo pipefail

REGISTRY="${REGISTRY:?Set REGISTRY, for example docker.io/your-dockerhub-user}"
TAG="${TAG:-0.0.1}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"

declare -A IMAGES=(
  [auth-service]=sflow-auth-service
  [org-service]=sflow-org-service
  [form-service]=sflow-form-service
  [workflow-service]=sflow-workflow-service
  [ticket-service]=sflow-ticket-service
  [rag-service]=sflow-rag-service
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

echo "Images pushed with tag ${TAG}"
