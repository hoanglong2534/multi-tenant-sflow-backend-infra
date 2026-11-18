# SFLOW log monitoring

This stack keeps application logs in Kubernetes and provides searchable views
without exposing a monitoring service publicly:

- **Promtail** reads pod stdout from the node and sends it to Loki.
- **Loki** stores log chunks on a `local-path` PVC for seven days.
- **Grafana** has Loki provisioned as its default data source and stores its
  configuration on a PVC.

Install from the backend repository root:

```bash
bash infra/observability/install.sh
```

Open Grafana locally:

```bash
kubectl -n sflow-observability port-forward svc/grafana 3000:3000
```

Then open `http://localhost:3000`, sign in as `admin`, and retrieve the generated
password with:

```bash
kubectl -n sflow-observability get secret grafana-admin \
  -o jsonpath='{.data.password}' | base64 -d; echo
```

The provisioned dashboard **SFLOW HTTP Logs** is available under
**Dashboards**. It includes a request log table plus request counts, 4xx/5xx
counts, slow-request counts, and Service/Status filters. Audit records are
structured JSON, so selecting a log entry shows fields such as `path`,
`handlerClass`, `handlerMethod`, `requestId`, `tenant`, `status`, and
`durationMs`.

Useful LogQL queries:

```logql
{namespace="sflow-app"}
{namespace="sflow-app", app="org-service"} |= "HTTP "
{namespace="sflow-app"} |~ "status=5[0-9][0-9]"
{namespace="sflow-app"} |= "requestId="
```

The stack is intentionally ClusterIP-only. The install script removes the
legacy public IngressRoute; keep Grafana available only through `kubectl
port-forward` until a reviewed access policy, individual Viewer accounts, and
TLS are in place.
