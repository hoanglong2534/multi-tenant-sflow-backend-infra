# SFLOW observability

Stack trong namespace `sflow-observability` gồm hai luồng:

- **Logs:** Promtail → Loki (giữ 7 ngày trên PVC `local-path`) → Grafana.
- **Metrics:** kube-state-metrics → Prometheus (giữ 7 ngày trên PVC 2Gi) → Grafana.

Grafana dùng chung SMTP relay với backend (`smtp.zeptomail.com:587`, user lấy từ secret
`sflow-backend-secrets` trong `sflow-app`, copy sang secret `grafana-smtp`) để gửi alert email.

Install/cập nhật từ thư mục gốc repo backend:

```bash
bash infra/observability/install.sh
```

Script tạo secret `grafana-admin` (đăng nhập) và `grafana-smtp` (gửi mail), apply toàn bộ
manifest, rồi chờ rollout của Loki, Promtail, kube-state-metrics, Prometheus và Grafana.
Grafana có init container chờ `prometheus/-/ready` và `loki/ready` trước khi start để tránh
alert giả lúc cụm mới boot.

## Truy cập

- **Từ UI System Admin:** `https://sflow.io.vn/admin/grafana/` (Traefik IngressRoute trong
  `grafana-ingress-route.yaml`, Grafana chạy subpath).
- **Port-forward:**

```bash
kubectl -n sflow-observability port-forward svc/grafana 3000:3000
kubectl -n sflow-observability port-forward svc/prometheus 9090:9090
```

Đăng nhập `admin`, lấy mật khẩu:

```bash
kubectl -n sflow-observability get secret grafana-admin \
  -o jsonpath='{.data.password}' | base64 -d; echo
```

## Dashboard

Chỉ còn một dashboard được provision: **SFLOW Discover** (`uid: sflow-discover`). Dashboard
`SFLOW HTTP Logs` đã bị gỡ.

- Phần log: chỉ giữ bảng **HTTP requests (Discover table)**, các ô lọc có tên cột rõ ràng
  (`Dịch vụ`, `Tenant`, `Phương thức`, `Trạng thái`, `Path`, `Search`, `Min duration (ms)`,
  `Health check`). Bấm header cột để sort/filter; bấm Request ID để xem mọi log của cùng
  một yêu cầu. Panel Raw logs đã bỏ.
- Phần **CPU / RAM — tài nguyên đã đặt chỗ theo tenant**: 2 gauge
  (CPU/RAM requests ÷ tổng allocatable, màu xanh <70%, vàng 70–85%, đỏ ≥90%), 2 biểu đồ tròn
  phân bổ requests theo namespace, và 2 **biểu đồ cột — mỗi cột là một tenant**
  (`namespace=~"tenant-.+"`): CPU tính bằng core, RAM tính bằng byte. Biến
  `Namespace (CPU/RAM)` chọn `tenant-<mã>` để thu hẹp biểu đồ tròn. Nguồn là Prometheus
  (`uid: sflow-prometheus`), metric `kube_pod_container_resource_requests` và
  `kube_node_status_allocatable`.

**Requests vs limits:** *requests* là phần tài nguyên Kubernetes dành riêng cho pod —
scheduler dùng nó để quyết định đặt pod lên node, và là số cần nhìn khi thêm tenant. *limits*
là trần tối đa lúc chạy: vượt CPU limit thì bị throttle, vượt RAM limit thì pod bị OOMKill.
Dashboard chỉ giữ requests vì đó là số quyết định còn chỗ cho tenant mới.

**Ngưỡng và hành vi:** <70% là thoải mái; 70–85% cần chú ý; CPU >90% / RAM >85% trong 5 phút
sẽ gửi alert email. Khi tổng requests tiệm ~100%, **pod mới bị Pending** (`Insufficient
cpu/memory`) — Kubernetes **không tự động kill pod nào** vì chỉ số requests. Alert cũng
**không kill gì**, chỉ gửi mail. Pod chỉ bị OOMKill nếu vượt chính RAM limit của nó.

Lưu ý: đây là **requests đã đăng ký với Kubernetes**, không phải sử dụng thực tế. Số đo
thực tế cần cAdvisor/node-exporter (chưa triển khai).

## Alert

Provision qua ConfigMap `grafana-alerting`, gửi về `phamxuanhoanglong@gmail.com`:

| Rule | Điều kiện | `for` |
| --- | --- | --- |
| CPU requests vượt 90% allocatable | `> 90%` | 5m |
| RAM requests vượt 85% allocatable | `> 85%` | 5m |
| Pod không Ready quá 10 phút | `kube_pod_status_ready == 0` | 10m |
| HTTP 5xx tăng | log `status=~"5.."` > 20 trong 5m | 5m |

`noDataState: OK` để không phát alert khi không có log/metric; `execErrState: Error` vẫn báo
khi datasource lỗi thật. Nhóm theo `alertname`, gửi lại sau 12h.

Kiểm tra:

```bash
PASS=$(kubectl -n sflow-observability get secret grafana-admin \
  -o jsonpath='{.data.password}' | base64 -d)
kubectl -n sflow-observability port-forward svc/grafana 3000:3000

curl -s -u "admin:$PASS" http://localhost:3000/api/search?type=dash-db
curl -s -u "admin:$PASS" http://localhost:3000/api/v1/provisioning/alert-rules
curl -s -u "admin:$PASS" http://localhost:3000/api/v1/provisioning/contact-points
curl -s -u "admin:$PASS" http://localhost:3000/api/alertmanager/grafana/api/v2/alerts
```

Test gửi email (không cần đợi rule fire):

```bash
curl -X POST -u "admin:$PASS" -H 'Content-Type: application/json' \
  http://localhost:3000/api/alertmanager/grafana/config/api/v1/receivers/test \
  -d '{"receivers":[{"name":"sflow-email","grafana_managed_receiver_configs":[{"uid":"sflow-email-primary","name":"sflow-email-primary","type":"email","settings":{"addresses":"phamxuanhoanglong@gmail.com"}}]}],"alert":{"labels":{"alertname":"SFLOW test alert","severity":"info"},"annotations":{"summary":"Test email từ Grafana SFLOW"}}}'
```

Kết quả mong đợi: receiver `status: ok`.

LogQL hữu ích:

```logql
{namespace="sflow-app"}
{namespace="sflow-app", service="org-service"} |= `"event":"http_request"`
{namespace="sflow-app"} |~ "status=5[0-9][0-9]"
{namespace="sflow-app"} |= "requestId="
```
