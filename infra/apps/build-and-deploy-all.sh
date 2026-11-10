#!/usr/bin/env bash
set -euo pipefail

REGISTRY="${REGISTRY:-hoanglong2534}"
TAG="${TAG:-0.0.11}"
NAMESPACE="${NAMESPACE:-sflow-app}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"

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

echo "=== 3. Applying ConfigMap & Deploying Images to K8s ==="
kubectl -n "${NAMESPACE}" apply -f "${ROOT}/infra/apps/backend-config.yaml"

for module in "${!IMAGES[@]}"; do
  image="${REGISTRY}/${IMAGES[$module]}:${TAG}"
  echo "Updating deployment/${module} -> ${image}"
  kubectl -n "${NAMESPACE}" set image "deployment/${module}" "${module}=${image}"
done

echo "=== 4. Waiting for Rollout ==="
for module in "${!IMAGES[@]}"; do
  kubectl -n "${NAMESPACE}" rollout status "deployment/${module}" --timeout=180s
done

echo "=== SUCCESS: All services updated and running DB-per-tenant ==="
