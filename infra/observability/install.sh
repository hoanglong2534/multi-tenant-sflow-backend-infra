#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
NAMESPACE="${NAMESPACE:-sflow-observability}"

kubectl apply -f "${ROOT}/namespace.yaml"
kubectl -n "${NAMESPACE}" create secret generic grafana-admin \
  --from-literal=password="$(openssl rand -hex 18)" \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl apply -f "${ROOT}/loki.yaml"
kubectl apply -f "${ROOT}/promtail.yaml"
kubectl apply -f "${ROOT}/grafana.yaml"
kubectl apply -f "${ROOT}/grafana-ingress-route.yaml"

kubectl -n "${NAMESPACE}" rollout status deployment/loki --timeout=180s
kubectl -n "${NAMESPACE}" rollout status daemonset/promtail --timeout=180s
kubectl -n "${NAMESPACE}" rollout status deployment/grafana --timeout=180s

