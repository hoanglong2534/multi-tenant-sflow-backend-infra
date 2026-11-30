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
kubectl apply -f "${ROOT}/kube-state-metrics.yaml"
kubectl apply -f "${ROOT}/prometheus.yaml"

# Grafana gửi alert qua cùng SMTP relay với backend; không lưu mật khẩu trong repo.
MAIL_USERNAME="$(kubectl -n sflow-app get secret sflow-backend-secrets \
  -o jsonpath='{.data.SFLOW_MAIL_USERNAME}' | base64 -d)"
MAIL_PASSWORD="$(kubectl -n sflow-app get secret sflow-backend-secrets \
  -o jsonpath='{.data.SFLOW_MAIL_PASSWORD}' | base64 -d)"
kubectl -n "${NAMESPACE}" create secret generic grafana-smtp \
  --from-literal=user="${MAIL_USERNAME}" \
  --from-literal=password="${MAIL_PASSWORD}" \
  --dry-run=client -o yaml | kubectl apply -f -

kubectl apply -f "${ROOT}/grafana.yaml"
kubectl apply -f "${ROOT}/grafana-ingress-route.yaml"

kubectl -n "${NAMESPACE}" rollout status deployment/loki --timeout=180s
kubectl -n "${NAMESPACE}" rollout status daemonset/promtail --timeout=180s
kubectl -n "${NAMESPACE}" rollout status deployment/kube-state-metrics --timeout=180s
kubectl -n "${NAMESPACE}" rollout status deployment/prometheus --timeout=180s
kubectl -n "${NAMESPACE}" rollout status deployment/grafana --timeout=180s

