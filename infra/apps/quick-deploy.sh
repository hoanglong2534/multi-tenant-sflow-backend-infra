#!/usr/bin/env bash
set -euo pipefail

REGISTRY="${REGISTRY:-hoanglong2534}"
TAG="${TAG:-0.0.13}"
NAMESPACE="${NAMESPACE:-sflow-app}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"

echo "=== 1. Cleaning and Building Maven Java artifacts ==="
cd "${ROOT}"
mvn -B -ntp clean package -DskipTests

echo "=== 2. Building & Pushing Docker Image for org-service (${REGISTRY}, tag=${TAG}) ==="
image="${REGISTRY}/sflow-org-service:${TAG}"
echo "Building ${image}..."
docker build \
  --build-arg "SERVICE_MODULE=org-service" \
  --tag "${image}" \
  "${ROOT}"

echo "Pushing ${image}..."
docker push "${image}"

echo "=== 3. Applying ConfigMap & Updating K8s Deployment ==="
kubectl -n "${NAMESPACE}" apply -f "${ROOT}/infra/apps/backend-config.yaml"
kubectl apply -f "${ROOT}/infra/apps/org-service-tenant-cluster-rbac.yaml"
kubectl -n "${NAMESPACE}" set image "deployment/org-service" "org-service=${image}"

echo "=== 4. Waiting for Rollout ==="
kubectl -n "${NAMESPACE}" rollout status "deployment/org-service" --timeout=180s

echo "=== SUCCESS: org-service updated with DB-per-tenant pure JDBC fixes ==="
