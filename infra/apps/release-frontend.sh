#!/usr/bin/env bash
set -euo pipefail

REGISTRY="${REGISTRY:?Set REGISTRY, for example docker.io/your-dockerhub-user}"
TAG="${TAG:-dev-001}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
FRONTEND_ROOT="${ROOT}/../SaaS-Multi-tenant-SFLOW/sflow-frontend"
IMAGE="${REGISTRY}/sflow-frontend:${TAG}"

docker build --file "${FRONTEND_ROOT}/Dockerfile" --tag "${IMAGE}" "${FRONTEND_ROOT}"
docker push "${IMAGE}"

sed "s#ghcr.io/doan/sflow-frontend:0.0.1#${IMAGE}#g" "${ROOT}/infra/apps/frontend-deployment.yaml" | kubectl apply -f -
kubectl apply -f "${ROOT}/infra/apps/frontend-ingress-route.yaml"
kubectl delete ingress myingress-test -n default --ignore-not-found
kubectl -n sflow-app rollout status deployment/sflow-frontend --timeout=300s
echo "Frontend ${IMAGE} is ready at https://sflow.io.vn/login"
