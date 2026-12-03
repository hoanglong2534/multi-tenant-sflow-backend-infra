# SFLOW

**Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp** — đồ án tốt nghiệp.

SFLOW là nền tảng quản lý quy trình và đơn từ nội bộ, phục vụ **nhiều doanh nghiệp trên cùng một mã nguồn**. Mỗi doanh nghiệp (gọi là *tenant*) tự xây dựng cơ cấu tổ chức, vai trò và quyền hạn, mẫu đơn và quy trình duyệt của riêng mình. Khi nhân viên gửi đơn, hệ thống tự sinh các bước xử lý và phân công người duyệt. Trợ lý ảo trả lời câu hỏi dựa trên tài liệu nội bộ của chính doanh nghiệp đó.

**Trọng tâm học thuật là cơ chế đa người thuê**, không phải nghiệp vụ đơn từ. Mỗi tenant có một cơ sở dữ liệu riêng, và sự cô lập dữ liệu giữa các tenant phải chứng minh được bằng thực nghiệm, không chỉ dừng ở khẳng định.

## Trạng thái

| Hạng mục | Trạng thái |
|---|---|
| Bộ tài liệu phân tích và thiết kế | ✅ Tài liệu nghiệp vụ `01–07` đã duyệt; [`12-infra-architecture.md`](docs/12-infra-architecture.md) là kiến trúc triển khai hiện hành: PostgreSQL master DB + CNPG cluster-per-tenant |
| Mã nguồn ứng dụng | 🚧 Phase 2: sáu service Spring Boot, route legacy `/api/*` tương thích FE, migration PostgreSQL, Swagger và manifest K3s đang được hoàn thiện |
| Nhóm thực hiện | 2 thành viên fullstack |
| Ngân sách hạ tầng | **0đ** — chỉ dùng thư viện và dịch vụ miễn phí (`RB-03`) |

## Thứ tự đọc tài liệu

| # | Tài liệu | Nội dung | Dành cho |
|---:|---|---|---|
| 1 | [`01-requirements.md`](docs/01-requirements.md) | 80 yêu cầu chức năng (FR) có tiêu chí Given/When/Then, 87 quy tắc nghiệp vụ (BR), 53 yêu cầu phi chức năng (NFR), ma trận truy vết, 23 quyết định thiết kế kèm lý do | Cả nhóm — đọc đầu tiên |
| 2 | [`diagram-use-case.md`](docs/diagram-use-case.md) | Sơ đồ của 63 use case và 3 sơ đồ hoạt động | Cả nhóm |
| 3 | [`02-specification.md`](docs/02-specification.md) | Phần I: luồng use case, máy trạng thái, 8 thuật toán lõi. Phần II: đặc tả 65 màn hình, 101 thông báo, 9 mẫu thư | Người làm nghiệp vụ và giao diện |
| 4 | [`03-tech-stack.md`](docs/03-tech-stack.md) | Lựa chọn công nghệ, hạ tầng, 24 quyết định kiến trúc (ADR), rủi ro | Người phụ trách hạ tầng |
| 5 | [`04-architecture.md`](docs/04-architecture.md) | Kiến trúc C4, vòng đời một yêu cầu, 10 sơ đồ tuần tự, kiến trúc triển khai | Mọi người viết mã |
| 6 | [`05-module-structure.md`](docs/05-module-structure.md) | 11 module, đồ thị phụ thuộc, thứ tự phát triển | Mọi người viết mã |
| 7 | [`06-database-design.md`](docs/06-database-design.md) | 41 bảng, 74 khoá ngoại, chỉ mục, script DDL MySQL đã chạy thử | Người làm backend |
| 8 | [`diagram-erd-class.md`](docs/diagram-erd-class.md) | ERD và sơ đồ lớp theo nhóm bảng, sơ đồ lớp của cơ chế đa người thuê | Người làm backend |
| 9 | [`07-api-specification.md`](docs/07-api-specification.md) | 244 điểm cuối API, quy ước chung, mã lỗi | Người làm backend và frontend |
| 10 | [`11-project-structure.md`](docs/11-project-structure.md) | Cây thư mục backend, frontend, hạ tầng; bảng *thứ này đặt ở đâu*; quy ước đặt tên — **bản nháp** | Mọi người viết mã — đọc trước khi dựng khung |
| 11 | [`12-infra-architecture.md`](docs/12-infra-architecture.md) | Kiến trúc và đặc tả triển khai hạ tầng: K3s, CloudNativePG HA, Cloudflare Tunnel, Observability & Alerting | Người phụ trách hạ tầng và backend |

Muốn nắm tổng quan trong 15 phút: đọc `01` §1, `04` §1 và hình tổng thể ở `diagram-erd-class.md` §2.10.

## Kiến trúc triển khai hiện hành

- **Sáu Spring Boot service** chạy trong K3s: Auth, Organization, Form, Workflow, Ticket và Assistant; thêm tiến trình nền `process/mail-service` để gửi mail. Traefik route API legacy `/api/admin/**`, `/api/t/**`, `/api/payment/**` và các resource `/api/**` tới Kubernetes Service. Tên như `auth-service` chỉ dùng nội bộ, không nằm trong URL của FE.
- **PostgreSQL HA + cluster-per-tenant.** `sflow` là master DB; mỗi tenant có namespace, CNPG cluster 2 instance, PVC và role riêng. `TenantFilter` xác thực JWT, lấy claim `tenant`, đặt `TenantContext`; datasource route thẳng tới service `postgres-rw` của tenant rồi xoá context sau mỗi request.
- **Redis** phục vụ cache/rate limit; Redpanda cung cấp Kafka API cho sự kiện liên service. Chi tiết và trạng thái cụm ở [`12-infra-architecture.md`](docs/12-infra-architecture.md).
- **API contract** runtime dùng prefix legacy `/api` để khớp FE hiện tại; [`07-api-specification.md`](docs/07-api-specification.md) là nguồn nghiệp vụ và ánh xạ endpoint. OpenAPI được phục vụ tại `/swagger-ui.html` và `/v3/api-docs` trên từng service.

> **Lưu ý đồng bộ tài liệu:** các tài liệu `03–07` ban đầu chốt monolith + MySQL
> per-tenant, trong khi kiến trúc triển khai `12` hiện chọn microservices +
> PostgreSQL **cluster-per-tenant**. Mô hình 41 bảng trong `06` là nguồn nghiệp vụ,
> nhưng DDL MySQL không chạy trực tiếp trên cụm PostgreSQL; schema thực tế được tạo
> bởi Flyway trong `libs/common/src/main/resources/db/tenant/`. Không dùng mô hình
> schema-per-tenant cũ để triển khai mới.

## Công nghệ

| Lớp | Công nghệ |
|---|---|
| Backend | Java 21, Spring Boot 4.1.1, Spring Security, Spring Data JPA, PostgreSQL, Redis |
| Frontend | React, TypeScript, Vite, Ant Design, TanStack Query, Zustand, react-i18next |
| Cơ sở dữ liệu | PostgreSQL 18 HA, pgvector; master DB và CNPG cluster-per-tenant |
| Trợ lý ảo | pgvector, Google Gemini |
| Thanh toán | VNPay sandbox |
| Kiểm thử | JUnit, Testcontainers, Playwright, k6, OWASP ZAP |
| Triển khai | K3s, Traefik, Cloudflare Tunnel, CloudNativePG |

Lý do chọn từng thành phần và các phương án đã loại: `03-tech-stack.md`.

## Cơ sở hạ tầng hiện hành

Cụm phát triển chạy trên Linux bằng K3s. Cloudflare Tunnel đưa `sflow.io.vn` vào Traefik mà không cần mở cổng mạng; backend, PostgreSQL và Redis dùng ClusterIP nội bộ.

| Thành phần | Vai trò |
|---|---|
| K3s + Traefik | Điều phối workload và định tuyến API theo `/api` |
| Cloudflare Tunnel | HTTPS public và nhận webhook mà không cần IP tĩnh |
| CloudNativePG | PostgreSQL HA hai instance, có extension `pgvector` |
| Redis 7 | Cache và giới hạn tần suất |
| Redpanda | Broker tương thích Kafka cho sự kiện giữa service |
| Loki + Grafana + Promtail | ✅ Đã triển khai; lưu log 7 ngày trên PVC nội bộ |

Các manifest triển khai nằm trong `infra/`. Trạng thái vận hành và giới hạn tài nguyên thực tế được ghi trong [`docs/12-infra-architecture.md`](docs/12-infra-architecture.md). Không dùng hướng dẫn cũ về Docker Compose/Caddy/MySQL trong các phần tài liệu trước `12` để triển khai cụm hiện tại.

### Nhật ký request/response

Các service Spring Boot dùng bộ ghi log chung trong
[`libs/common/src/main/java/com/doan/sflow/observability`](libs/common/src/main/java/com/doan/sflow/observability).
Mỗi request được ghi một dòng audit lên stdout, để Kubernetes/Fluent Bit/Loki/Elastic
có thể thu thập mà không cần gọi trực tiếp từ ứng dụng tới Elasticsearch. Trường ghi
gồm method, path (không kèm query string), status HTTP, thời gian xử lý, request ID
(`trace.id`), tenant, controller class, controller method và error code. Mỗi audit event
là một JSON object trên một dòng log, có các trường tương thích ECS để collector Elastic
có thể parse.
Body request/response, query string, JWT, mật khẩu, username và thông báo exception
không được ghi; response không bị buffer trong bộ nhớ để lấy log.

Ví dụ truy vấn log:

```bash
kubectl -n sflow-app logs deployment/org-service | grep '"event":"http_request"'
kubectl -n sflow-app logs deployment/auth-service | grep 'requestId=<id>'
```

Mẫu triển khai hiện tại đang dùng Promtail → Loki → Grafana, chưa có Elasticsearch/Elastic
cluster. Các log JSON có thể được collector Elastic ingest và truy vấn theo `trace.id`;
muốn xem log trong Elastic cần cấu hình collector và endpoint Elastic riêng.

### Kiểm thử tải với k6

Các bài kiểm thử journey và cách chạy được mô tả trong [`perf/k6/README.md`](perf/k6/README.md).
`public-api-journey.js` kiểm tra API public và thông tin tenant; `tenant-read-journey.js`
đăng nhập một lần mỗi VU rồi đọc profile, nhân viên, form, workflow và đơn của người dùng.
Mặc định là smoke test một VU; profile `load` tăng tải có giới hạn tới tối đa 10 VU.
Chỉ chạy tải trên local/staging có dữ liệu test; target ngoài máy local cần bật cờ xác nhận.

```bash
K6_ORG_BASE_URL=http://127.0.0.1:18082 \
K6_AUTH_BASE_URL=http://127.0.0.1:18081 \
K6_TENANT_CODE=ptit \
K6_PROFILE=smoke \
k6 run perf/k6/public-api-journey.js

K6_AUTH_BASE_URL=http://127.0.0.1:18081 \
K6_ORG_BASE_URL=http://127.0.0.1:18082 \
K6_FORM_BASE_URL=http://127.0.0.1:18083 \
K6_WORKFLOW_BASE_URL=http://127.0.0.1:18084 \
K6_TICKET_BASE_URL=http://127.0.0.1:18085 \
K6_TENANT_CODE=ptit \
K6_USERNAME="$SFLOW_TEST_USERNAME" \
K6_PASSWORD="$SFLOW_TEST_PASSWORD" \
k6 run perf/k6/tenant-read-journey.js
```

Để chạy profile tải trên staging, đặt `K6_PROFILE=load`, giới hạn ban đầu bằng
`K6_MAX_VUS=5`, đồng thời thêm `K6_ALLOW_EXTERNAL_TARGET=true`. Không chạy stress test
trên production hoặc node 16 GB hiện tại khi RAM/swap đã gần đầy. Bài mail queue chưa có
script vì worker chưa deploy và enqueue có thể gửi email thật; cần staging cùng SMTP sink
trước khi kiểm thử luồng đó.

Health-only smoke test (không đại diện tải nghiệp vụ):

```bash
K6_BASE_URL=http://127.0.0.1:18081 \
  k6 run perf/k6/http-bounded-load.js
```

### Triển khai backend lên K3s

Cụm của bạn đã có K3s, PostgreSQL, Redis, Redpanda, Traefik và Cloudflare Tunnel.
Backend chưa được triển khai: namespace `sflow-app` và route API chưa tồn tại.
Các tài nguyên sáu service nằm trong Kustomize tại [`infra/apps`](infra/apps).

**Bước 1 — tạo credentials cục bộ.** Script sinh JWT secret và sáu mật khẩu ngẫu
nhiên vào `.env.backend`, file này đã được Git ignore:

```bash
bash infra/apps/create-dev-secrets-env.sh
```

Script cũng sinh `SFLOW_APP_AES_KEY_BASE64` để mã hoá dữ liệu nhạy cảm và `SFLOW_INTERNAL_TOKEN`
để bảo vệ các điểm cuối gọi nội bộ.
Mật khẩu SMTP nằm riêng trong `.env.mail` (mẫu `infra/apps/backend-mail-secrets.env.example`), không đặt trong
`.env.backend`, ConfigMap hoặc Git. Tạo Secret bằng lệnh `kubectl` hoặc script triển khai; không commit mật khẩu vào Git. Cấu hình SMTP công khai
được đặt trong `infra/apps/backend-config.yaml`; địa chỉ gửi là `lienhe@sflow.io.vn`.

Không commit hay gửi file này qua chat.

**Bước 2 — build và deploy.** Cài Docker, đăng nhập Docker Hub. Dùng tag mới
mỗi lần phát hành. Nếu các repository trên Docker Hub để private, truyền tên
`imagePullSecret` để K3s tải image:

```bash
docker login -u hoanglong2534
REGISTRY=hoanglong2534 TAG=tenant-cluster-demo-20261111 bash infra/apps/build-and-deploy-all.sh
```

Script build/push năm backend image Java cùng `sflow-mail-service`, cập nhật ConfigMap và rollout các Deployment.
RBAC cho `org-service` nằm ở [`infra/apps/org-service-tenant-cluster-rbac.yaml`](infra/apps/org-service-tenant-cluster-rbac.yaml)
và phải được apply trước khi tạo tenant. `org-service` dùng RBAC này để tạo namespace,
Secret và CNPG Cluster cho từng tenant; không cần cấp quyền superuser PostgreSQL cho
các service ứng dụng.

Sau khi deploy, kiểm tra cluster nền tảng và tạo tenant mới qua màn quản trị. Không tạo
database/role tenant thủ công:

```bash
kubectl apply -f infra/apps/org-service-tenant-cluster-rbac.yaml
kubectl -n sflow-app get pods
kubectl get clusters.postgresql.cnpg.io -A
kubectl get pvc -A
```

Tenant mới phải đi qua đủ các bước `CREATE_DATABASE`, `CREATE_DB_USER`, `MIGRATE`,
`SEED_CATALOG`, `CREATE_ADMIN`, `ACTIVATE`. Kiểm tra bằng:

```bash
curl -H "Authorization: Bearer ${SFLOW_ADMIN_TOKEN}" \
  https://sflow.io.vn/api/admin/tenants/<id>/provisioning
kubectl -n tenant-<tenant-code> get cluster,pods,pvc,secret,svc
```

Mỗi tenant demo dùng 2 PostgreSQL pod và PVC riêng. Trên máy 8 CPU/15 GiB RAM,
giới hạn thực tế nên giữ khoảng 3–4 tenant hoạt động đồng thời.

Để dọn tenant test, chỉ terminate qua API/UI rồi dùng cleanup lifecycle; không kill
PostgreSQL pod nền tảng và không xoá database `sflow`:

```bash
curl -X PATCH "https://sflow.io.vn/api/admin/tenants/<id>/status" \
  -H "Authorization: Bearer ${SFLOW_ADMIN_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"targetStatus":"TERMINATED","reason":"test cleanup","confirmCode":"<tenant-code>"}'
```

Khách gửi form `/api/public/contact-requests` sẽ được lưu trong `public.contact_requests`.
Quản trị viên tạo tenant từ yêu cầu ở màn Yêu cầu tư vấn; sau khi provisioning thành công,
Các service mã hoá nội dung AES-256-GCM rồi publish job lên topic Redpanda `sflow.mail.send`.
Tiến trình `mail-service` nhận job và gửi thư từ `lienhe@sflow.io.vn`; nếu gửi thất bại,
worker ghi trạng thái/nội dung mã hoá vào `public.mail_outbox`. Scheduler dùng JPA/Hibernate
quét retry theo lô mỗi 15 giây (tối đa 8 lần); Redis lock và khoá hàng JPA ngăn nhiều scheduler
xử lý cùng lô. Nếu publish ban đầu lỗi, service nghiệp vụ lưu thư vào outbox để scheduler thử lại.
Xem các thư đang chờ hoặc lỗi bằng
`select id,recipient_email,status,attempts,last_error from public.mail_outbox order by id desc;`.
Quản trị viên nền tảng có thể đẩy ngay thư kế tiếp vào worker bằng
`POST /api/admin/mail-outbox/send-next`, hoặc gửi/thử lại một thư theo ID bằng
`POST /api/admin/mail-outbox/{id}/send-now` với Bearer token nền tảng.
Tiến trình `GET /api/admin/tenants/{id}/provisioning` giữ bước `ACTIVATE` ở trạng thái
`RUNNING` cho tới khi thư được gửi thành công; phản hồi kèm `credentialEmail` với trạng thái
`PENDING`, `SENDING`, `SENT` hoặc `FAILED` và số lần thử. Gửi lại thư cập nhật cùng tiến trình.

**Bước 3 — kiểm tra API:**

```bash
kubectl -n sflow-app get pods
kubectl get ingressroute -A
curl -i https://sflow.io.vn/api/admin/me
```

API trả `401` khi chưa đăng nhập là dấu hiệu request đã vào backend; `404` từ nginx
thường nghĩa là route chưa được áp dụng. FE chạy tại máy dev bằng `npm run dev:http`
trong repo frontend. Tài khoản mock không có trong database thật; cần tạo tenant và
tài khoản thật sau khi migration chạy.

### Xoay Cloudflare Tunnel token

Token đã từng nằm trong manifest nên cần rotate trên Cloudflare. Sau khi Cloudflare
cấp token mới, chạy lệnh dưới đây để nhập kín token, cập nhật Secret `tunnel-token`
và restart `cloudflared`:

```bash
bash infra/rotate-cloudflare-token.sh
```

Manifest `infra/cloudflare-tunnel.yaml` chỉ chứa Deployment; Secret không lưu trong
Git.

## Cấu trúc thư mục

```
docs/
├── 01-requirements.md … 07-api-specification.md   bảy tài liệu chính
├── diagram-erd-class.md · diagram-use-case.md      hai tài liệu sơ đồ
└── diagrams/          ảnh SVG và PNG của mọi sơ đồ, dùng để chèn vào báo cáo in
```

## Quy ước mã

Mọi mã được cấp tuần tự và **không tái sử dụng**; mã đã loại để lại khoảng trống trong dãy số.

| Mã | Ý nghĩa | Nơi định nghĩa |
|---|---|---|
| `FR-xx` · `BR-xx` · `NFR-xx` | Yêu cầu chức năng · quy tắc nghiệp vụ · yêu cầu phi chức năng | `01` §5, §6, §7 |
| `UC-Xnn` | Use case, `X` là phân hệ A → I | `01` §10.1 |
| `CH-xx` | Quyết định thiết kế | `01` §11 |
| `SCR-xx` · `SCR-xx-Mn` | Màn hình · popup | `02` §13 |
| `MSG-xx` · `MAIL-xx` · `NOTI-xx` | Thông báo · mẫu thư · thông báo trong ứng dụng | `02` §15, §16 |
| `ADR-xx` · `TD-xx` · `RR-xx` | Quyết định kiến trúc · yếu tố kỹ thuật dẫn dắt lựa chọn công nghệ · rủi ro | `03` |
| `MOD-xx` | Module mã nguồn | `05` §2 |
| `EP-xx-yy` | Điểm cuối API, `xx` là số module | `07` §2 |

Trong tài liệu, dẫn chiếu được viết theo dạng `` `02` §5.3 ``, nghĩa là tài liệu số 02, mục 5.3.
