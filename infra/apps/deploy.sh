#!/usr/bin/env bash
set -euo pipefail

REGISTRY="${REGISTRY:?Set REGISTRY, for example docker.io/your-dockerhub-user}"
TAG="${TAG:-0.0.1}"
NAMESPACE="${NAMESPACE:-sflow-app}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
kubectl kustomize "${ROOT}/infra/apps" \
  | sed \
      -e "s#ghcr.io/doan/sflow-auth-service:0.0.1#${REGISTRY}/sflow-auth-service:${TAG}#g" \
      -e "s#ghcr.io/doan/sflow-org-service:0.0.1#${REGISTRY}/sflow-org-service:${TAG}#g" \
      -e "s#ghcr.io/doan/sflow-form-service:0.0.1#${REGISTRY}/sflow-form-service:${TAG}#g" \
      -e "s#ghcr.io/doan/sflow-workflow-service:0.0.1#${REGISTRY}/sflow-workflow-service:${TAG}#g" \
      -e "s#ghcr.io/doan/sflow-ticket-service:0.0.1#${REGISTRY}/sflow-ticket-service:${TAG}#g" \
      -e "s#ghcr.io/doan/sflow-rag-service:0.0.1#${REGISTRY}/sflow-rag-service:${TAG}#g" \
  | kubectl apply -f -

for deployment in auth-service org-service form-service workflow-service ticket-service rag-service; do
  kubectl -n "${NAMESPACE}" rollout status "deployment/${deployment}" --timeout=180s
done
