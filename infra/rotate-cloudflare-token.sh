#!/usr/bin/env bash
set -euo pipefail

command -v kubectl >/dev/null || { echo "kubectl is required" >&2; exit 1; }
[[ -r /dev/tty ]] || { echo "Run this script from an interactive terminal" >&2; exit 1; }

token_file="$(mktemp)"
chmod 600 "${token_file}"
trap 'rm -f "${token_file}"' EXIT

read -r -s -p "Paste the newly rotated Cloudflare Tunnel token: " tunnel_token </dev/tty
printf '\n'
if [[ -z "${tunnel_token}" ]]; then
  echo "Token cannot be empty" >&2
  exit 1
fi
printf '%s' "${tunnel_token}" >"${token_file}"
unset tunnel_token

kubectl -n default create secret generic tunnel-token \
  --from-file="token=${token_file}" \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl -n default rollout restart deployment/cloudflared
kubectl -n default rollout status deployment/cloudflared --timeout=180s
echo "Cloudflare Tunnel is using the rotated token."
