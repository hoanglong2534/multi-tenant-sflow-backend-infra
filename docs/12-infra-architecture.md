# TÀI LIỆU KIẾN TRÚC VÀ ĐẶC TẢ TRIỂN KHAI HẠ TẦNG

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Tài liệu Kiến trúc và Đặc tả Triển khai Hạ tầng — INF-MTA-01 |
| **Phiên bản** | v2.0 |
| **Ngày cập nhật** | 13/10/2026 |
| **Trạng thái** | ✅ Phase 1 (Hạ tầng) — HOÀN THÀNH & XÁC MINH |

> **Lưu ý phiên bản.** v2.0 cập nhật toàn bộ so với v1.0 để phản ánh trạng thái thực tế đã triển khai và xác minh trên cụm K3s. Mọi namespace, tên service và số liệu RAM đều lấy trực tiếp từ `kubectl top` và `kubectl get` trên máy thực.

---

## MỤC LỤC

1. [Phân công vai trò](#1-phân-công-vai-trò)
2. [Nguyên lý kiến trúc hạ tầng cốt lõi](#2-nguyên-lý-kiến-trúc-hạ-tầng-cốt-lõi)
3. [Trạng thái triển khai thực tế](#3-trạng-thái-triển-khai-thực-tế)
4. [Bảng định lượng tài nguyên thực tế](#4-bảng-định-lượng-tài-nguyên-thực-tế)
5. [Sơ đồ kiến trúc tổng thể](#5-sơ-đồ-kiến-trúc-tổng-thể)
6. [Thiết kế chi tiết các khối hạ tầng](#6-thiết-kế-chi-tiết-các-khối-hạ-tầng)
7. [Kiến trúc Backend Microservices (Phase 2)](#7-kiến-trúc-backend-microservices-phase-2)
8. [Cấu trúc thư mục hạ tầng (GitOps Layout)](#8-cấu-trúc-thư-mục-hạ-tầng-gitops-layout)
9. [Lộ trình triển khai](#9-lộ-trình-triển-khai)

---

# 1. PHÂN CÔNG VAI TRÒ

### 1.1. Phân công (Nhóm 2 người)

| Thành viên | Trách nhiệm |
|---|---|
| **Thành viên 1** (Chủ trì Hạ tầng & Backend) | Thiết lập và vận hành toàn bộ cụm K3s, Cloudflare Tunnel, CloudNativePG HA, Redis, Redpanda. Xây dựng 6 microservice Spring Boot 4.1.1 (Java 21; phiên bản đang khai báo trong các `pom.xml`). |
| **Thành viên 2** (Chủ trì Giao diện & RAG AI) | Xây dựng giao diện React SPA. Phát triển pipeline RAG: xử lý tài liệu, tính toán embedding vector → `pgvector`, gọi mô hình Google Gemini. |

### 1.2. Tổ chức mã nguồn: Dual-repo

| Repository | Nội dung |
|---|---|
| `SaaS-Multi-tenant-SFLOW` | Tài liệu thiết kế hệ thống (`docs/`) — nguồn sự thật chung cho cả 2 thành viên |
| `multi-tenant-sflow-backend-infra` | Toàn bộ mã nguồn backend và manifest hạ tầng K8s |

---

# 2. NGUYÊN LÝ KIẾN TRÚC HẠ TẦNG CỐT LÕI

### 2.1. K3s — Kubernetes nhẹ trên máy cá nhân

Thay vì Docker Compose, hệ thống dùng **K3s (Lightweight Kubernetes)** chạy cục bộ trên Linux, giúp mô phỏng chính xác môi trường Production: cân bằng tải Service, self-healing Pod, giám sát tài nguyên.

**Giải pháp chống chập mạng:** Tạo dummy interface `sflow` (`10.200.0.1/24`) cố định, khai báo trong `/etc/rancher/k3s/config.yaml`:
```yaml
node-ip: "10.200.0.1"
flannel-iface: "sflow"
```
→ Cụm K3s không bị mất kết nối khi Wi-Fi thay đổi hoặc máy sleep/wake.

### 2.2. Cloudflare Tunnel — Không cần Port Forwarding hay IP tĩnh

- Một Pod `cloudflared` duy nhất (namespace `default`) duy trì kết nối outbound tới Cloudflare Edge.
- Domain `sflow.io.vn` được Cloudflare định tuyến vào cụm qua tunnel này.
- Cung cấp SSL/TLS tự động và cho phép Webhook (VNPay IPN) gọi ngược về máy dev.

### 2.3. Multi-tenancy: Shared Cluster — Schema-per-Tenant

- **Không tạo Pod riêng cho từng tenant** (tránh bùng nổ tài nguyên).
- 1 cụm Backend chung (6 microservices), 1 cụm Database chung (CloudNativePG HA).
- Cô lập tenant ở tầng CSDL bằng **Schema-per-tenant** và `TenantFilter` ở tầng ứng dụng trích xuất `tenant` từ JWT claim.

### 2.4. CloudNativePG — HA Database bằng Operator

- K8s không thể quản lý stateful DB với `replicas: 2` thông thường (nguy cơ data corruption).
- **CloudNativePG Operator** thiết lập: 1 Pod Primary (Đọc/Ghi) + 1 Pod Replica (Chỉ đọc/Dự phòng) với Streaming Replication.
- Failover tự động trong vài giây khi Primary gặp sự cố.
- Tích hợp sẵn extension **`pgvector`** phục vụ RAG AI — không cần triển khai thêm Qdrant/Milvus.

### 2.5. Redpanda — Kafka API tương thích, không cần JVM

- Dùng **Redpanda** (C++ binary, không phải Java) thay cho Apache Kafka — tiết kiệm ~400 MB RAM.
- Tương thích 100% Kafka API: mọi Kafka consumer/producer của Spring Boot hoạt động bình thường.
- Dùng cho: sự kiện nghiệp vụ bất đồng bộ giữa các microservice (gửi đơn, thông báo, audit log).

---

# 3. TRẠNG THÁI TRIỂN KHAI THỰC TẾ

### ✅ Phase 1: Hạ tầng — HOÀN THÀNH (tính đến 13/10/2026)

| Thành phần | Trạng thái | Xác minh |
|---|:---:|---|
| K3s cluster + Node IP cố định `10.200.0.1` | ✅ Running | `kubectl get node` |
| Traefik Ingress Controller | ✅ Running | `kube-system` namespace |
| Cloudflare Tunnel → `sflow.io.vn` | ✅ Running | Truy cập từ Internet thành công |
| CloudNativePG Operator | ✅ Running | `cnpg-system` namespace |
| PostgreSQL 18 HA (Primary + Replica) + pgvector v0.8.6 | ✅ Running | Replication lag: 0s |
| Redis 7 | ✅ Running | `sflow-shared-infra` namespace |
| Redpanda (Kafka API) | ✅ Running | `sflow-shared-infra` namespace, leader bootstrap |
| Metrics Server | ✅ Running | `kubectl top pods -A` hoạt động |

### 🚧 Phase 2: Backend Microservices — ĐANG TRIỂN KHAI

| Thành phần | Trạng thái |
|---|---|
| Monorepo layout (`libs/common`, `services/`) | ✅ Khởi tạo xong |
| `libs/common` (ApiResponse, GlobalExceptionHandler) | ✅ Viết xong |
| `services/auth-service` | 🚧 Khung bảo mật, tenant filter và Swagger contract ban đầu; nghiệp vụ Auth chưa triển khai |
| `services/org-service` | 🚧 Khung service và Swagger contract ban đầu; nghiệp vụ Organization chưa triển khai |
| `services/form-service` | 🚧 Khung service và Swagger contract ban đầu; nghiệp vụ Form chưa triển khai |
| `services/workflow-service` | 🚧 Khung service và Swagger contract ban đầu; nghiệp vụ Workflow chưa triển khai |
| `services/ticket-service` | 🚧 Khung service và Swagger contract ban đầu; nghiệp vụ Ticket chưa triển khai |
| `services/rag-service` | 🚧 Khung service và Swagger contract ban đầu; nghiệp vụ Assistant chưa triển khai |
| Monitoring Stack (Prometheus, Loki, Grafana) | 🔲 Kế hoạch Phase 3 |

---

# 4. BẢNG ĐỊNH LƯỢNG TÀI NGUYÊN THỰC TẾ

**Máy chủ dev:** Laptop 16 GB RAM, CPU 8 nhân.

**Số liệu thực đo** (lấy từ `kubectl top pods -A` ngày 13/10/2026):

| Namespace | Pod / Dịch vụ | RAM Thực đo | RAM Limit | Ghi chú |
|---|---|:---:|:---:|---|
| `kube-system` | Traefik Ingress | ~25 MiB | 150 MiB | Điểm vào traffic |
| `kube-system` | CoreDNS | ~21 MiB | 100 MiB | DNS nội bộ cluster |
| `kube-system` | Metrics Server | ~34 MiB | 100 MiB | Cung cấp `kubectl top` |
| `kube-system` | local-path-provisioner | ~11 MiB | 50 MiB | StorageClass PVC |
| `kube-system` | svclb-traefik | ~0 MiB | 20 MiB | DaemonSet LB |
| `cnpg-system` | cnpg-controller-manager | ~34 MiB | 150 MiB | Operator điều phối CloudNativePG |
| `default` | cloudflared | ~20 MiB | 100 MiB | Duy trì Cloudflare Tunnel |
| `sflow-postgres-namespace` | cluster-postgres-1 (Primary) | ~77 MiB | 900 MiB | PostgreSQL 18 + pgvector — Đọc/Ghi |
| `sflow-postgres-namespace` | cluster-postgres-2 (Replica) | ~78 MiB | 900 MiB | PostgreSQL 18 + pgvector — Standby |
| `sflow-shared-infra` | redis | ~3 MiB | 200 MiB | Cache + Rate Limit |
| `sflow-shared-infra` | redpanda | ~129 MiB | 512 MiB | Kafka API message broker |
| **TỔNG CỘNG** | **Toàn bộ cụm K3s** | **~432 MiB** | — | **Chỉ 2.7% RAM máy 16GB!** |

> **Kế hoạch tài nguyên cho Phase 2:** Mỗi microservice Spring Boot được giới hạn `limits: memory: 250Mi`. 6 service đồng thời = 1.5 GB. Tổng cụm sau Phase 2 ≈ 2 GB RAM — an toàn và dư dả trên máy 16 GB.

---

# 5. SƠ ĐỒ KIẾN TRÚC TỔNG THỂ

```mermaid
flowchart TB
    Client(["Người dùng / Webhook VNPay"])
    Client -->|"HTTPS: sflow.io.vn"| CF["Cloudflare Edge\n(SSL Termination + DDoS Protection)"]

    subgraph Host["MÁY DEV (Ubuntu Linux) — K3s Single-Node Cluster"]
        direction TB

        subgraph NS_Default["Namespace: default"]
            CFTunnel["Pod: cloudflared\n(Outbound Tunnel)"]
        end

        CF --->|"Encrypted Tunnel"| CFTunnel
        CFTunnel -->|"HTTP → 10.200.0.1:80"| Ingress

        subgraph NS_KubeSystem["Namespace: kube-system"]
            Ingress["Traefik Ingress Controller\n(LoadBalancer: 10.200.0.1)"]
        end

        subgraph NS_Services["Namespace: sflow-app  ── Phase 2, chưa deploy"]
            direction LR
            AuthSvc["auth-service :8081"]
            OrgSvc["org-service :8082"]
            FormSvc["form-service :8083"]
            WorkflowSvc["workflow-service :8084"]
            TicketSvc["ticket-service :8085"]
            RagSvc["rag-service :8086"]
        end

        Ingress -->|"/api/v1/auth/**, /api/v1/admin/auth/**, exact /api/v1/admin/me"| AuthSvc
        Ingress -->|"/api/v1/orgs/**, /users/**, /roles/**, /positions/**, /permissions/**, /admin/** except auth and /admin/me, /billing/**, /payment/**, /tenancy/**, /audit-logs/**, /reports/admin/**"| OrgSvc
        Ingress -->|"/api/v1/forms/**"| FormSvc
        Ingress -->|"/api/v1/workflows/**"| WorkflowSvc
        Ingress -->|"/api/v1/tickets/**, /delegations/**, /transfer-requests/**, /cancel-requests/**, /notifications/**, /reports/** except /reports/admin/**"| TicketSvc
        Ingress -->|"/api/v1/assistant/**"| RagSvc

        subgraph NS_Infra["Namespace: sflow-shared-infra"]
            Redis[("redis\n:6379\n~3 MiB")]
            Redpanda[("redpanda\nKafka API :9092\n~129 MiB")]
        end

        subgraph NS_DB["Namespace: sflow-postgres-namespace"]
            direction TB
            SvcRW["cluster-postgres-rw :5432"]
            SvcRO["cluster-postgres-ro :5432"]
            PG1[("cluster-postgres-1\nPrimary\nPostgreSQL 18 + pgvector\n~77 MiB")]
            PG2[("cluster-postgres-2\nReplica\nPostgreSQL 18 + pgvector\n~78 MiB")]
            PG1 ==Streaming Replication, lag 0s==> PG2
            SvcRW --> PG1
            SvcRO --> PG2
        end

        AuthSvc & OrgSvc & FormSvc & WorkflowSvc & TicketSvc & RagSvc -->|"Đọc/Ghi"| SvcRW
        RagSvc -.->|"Vector query (ivfflat/hnsw)"| SvcRW
        AuthSvc & OrgSvc -->|"Cache + Rate Limit"| Redis
        TicketSvc & FormSvc -->|"Async events"| Redpanda
    end
```

---

# 6. THIẾT KẾ CHI TIẾT CÁC KHỐI HẠ TẦNG

### 6.1. Mạng & Định tuyến (Cloudflare Tunnel + Traefik)

**Vấn đề:** Máy dev không có IP tĩnh, ISP dùng CGNAT.

**Giải pháp:**
- Pod `cloudflared` trong `default` namespace duy trì kết nối outbound tới Cloudflare Edge.
- Cloudflare nhận traffic → chuyển qua tunnel về `10.200.0.1:80` (Traefik trên dummy interface `sflow`).

**Ingress hiện tại (test):**
```yaml
host: sflow.io.vn → nginx-deployment-service:80
```

**Ingress Phase 2 (sẽ thêm vào `infra/app/ingressroute.yaml`):**

| Path Prefix / exact path | Service |
|---|---|
| `/api/v1/admin/auth/`, `/api/v1/auth/`, exact `/api/v1/admin/me` | `auth-service:8081` |
| `/api/v1/orgs/`, `/api/v1/users/`, `/api/v1/roles/`, `/api/v1/positions/`, `/api/v1/permissions/` | `org-service:8082` |
| `/api/v1/admin/` (trừ auth và exact `/admin/me`), `/api/v1/billing/`, `/api/v1/payment/` | `org-service:8082` — MOD-03 Platform |
| `/api/v1/tenancy/`, `/api/v1/audit-logs/` | `org-service:8082` — MOD-01/02 |
| `/api/v1/forms/` | `form-service:8083` |
| `/api/v1/workflows/` | `workflow-service:8084` |
| `/api/v1/tickets/`, `/api/v1/delegations/`, `/api/v1/transfer-requests/`, `/api/v1/cancel-requests/` | `ticket-service:8085` |
| `/api/v1/notifications/`, `/api/v1/reports/` (trừ `/reports/admin/`) | `ticket-service:8085` — MOD-09/10 tenant |
| `/api/v1/reports/admin/` | `org-service:8082` — MOD-10 nền tảng |
| `/api/v1/assistant/` | `rag-service:8086` |

Route `/api/v1/admin/` tổng quát tới `org-service` cũng nhận `/admin/isolation/` và `/admin/notifications/`. Traefik phải ưu tiên `/api/v1/admin/auth/` và exact `/api/v1/admin/me` trước route tổng quát. Không dùng StripPrefix làm thay đổi URL mà FE gọi hoặc path mà OpenAPI công bố.

**Không dùng `/auth-service/api/...` hay `/ticket-service/api/...` trên public URL.** Tên service chỉ là đích nội bộ của Traefik; contract public dùng `/api/v1` và tên tài nguyên. Cùng một service có thể nhận nhiều prefix tài nguyên như `org-service` ở trên.

**Phân bổ contract vào sáu service.** `07-api-specification.md` định nghĩa 243 API nghiệp vụ thuộc 11 module logic và một endpoint vận hành `/actuator/health`. Sáu service là sáu đơn vị triển khai, không đồng nghĩa chỉ có sáu module nghiệp vụ: MOD-01/02/03 được gom vào `org-service` (cơ chế dùng chung của Tenancy/Common vẫn nằm trong `libs/common`); MOD-09 và báo cáo tenant MOD-10 vào `ticket-service`; báo cáo nền tảng MOD-10 vào `org-service`. Như vậy toàn bộ nhóm Auth, Organization, FormTemplate, Workflow, Ticket, Assistant, Platform, Common, Notification, Report và Tenancy đều có đích trong sáu service; không cần service thứ bảy. Phân bổ này chốt ownership API để FE tích hợp, còn phần nghiệp vụ và toàn bộ schema OpenAPI vẫn phải được triển khai đầy đủ. `/actuator/health` là endpoint vận hành được bật cho từng service, không phải endpoint nghiệp vụ FE.

**Mâu thuẫn thiết kế dữ liệu cần đóng trước repository nghiệp vụ.** Tài liệu nghiệp vụ `03–07` và mô hình `06` được duyệt cho monolith + MySQL, một database cho mỗi tenant. Kiến trúc hạ tầng này chọn microservices + PostgreSQL schema-per-tenant. Danh sách 41 bảng trong `06` vẫn là mô hình nghiệp vụ, nhưng DDL MySQL không chạy trực tiếp trên PostgreSQL. `06` đã được ghi chú trạng thái chuyển đổi; phải duyệt migration PostgreSQL (Master trong `public`, tenant trong `tenant_<code>`) trước khi bật `ddl-auto: validate` hay viết repository. Không tự nhân bản các bảng dùng chung sang mọi service; chốt quyền sở hữu bảng và giao tiếp liên service theo MOD trong `05` trước khi triển khai dữ liệu nghiệp vụ.

**Quyền sở hữu logic của 41 bảng theo `05`/`06`:** Platform sở hữu 10 bảng Master; Organization 10 bảng Tenant; FormTemplate 4; Workflow 3; Ticket 9; Assistant 3; Common 1; Notification 1. Auth, Report và Tenancy không sở hữu bảng. Với sáu service đã chốt, MOD-03 cùng bảng Common/Notification được triển khai trong `org-service`/`ticket-service` tương ứng; không tạo bản sao bảng. `auth-service` không tự đọc/ghi bảng Organization hay Platform: cần giao diện nội bộ tới owner trong sáu service để xác minh danh tính. Mỗi service dùng role PostgreSQL riêng; sau khi có migration, chỉ `GRANT` schema/table cần cho MOD đó, không cấp role owner `sflow_system_admin` cho ứng dụng. Các role ứng dụng đã được tách thành biến cấu hình trong `application.yaml`; tạo role, mật khẩu Secret và grants vẫn là bước cần làm trước khi bật repository.

---

### 6.2. Cụm Database HA (CloudNativePG + pgvector)

**Manifest:** `infra/database/cluster-postgres.yaml`

| Thuộc tính | Giá trị |
|---|---|
| Operator | CloudNativePG (namespace `cnpg-system`) |
| Image | `ghcr.io/cloudnative-pg/postgresql:18.6-system-trixie` |
| Instances | 2 (1 Primary + 1 Replica) |
| Storage | `10Gi` (local-path StorageClass) |
| Database / Owner | `sflow` / `sflow_system_admin` |
| RAM Request / Limit | 500 MiB / 900 MiB |
| CPU Request / Limit | 200m / 600m |
| Extension | `pgvector v0.8.6` (ivfflat + hnsw index) |
| Replication Lag | 0 giây (streaming replication) |

**Services K8s:**

| Service | DNS | Mục đích |
|---|---|---|
| `cluster-postgres-rw` | `cluster-postgres-rw.sflow-postgres-namespace:5432` | Đọc/Ghi chính |
| `cluster-postgres-ro` | `cluster-postgres-ro.sflow-postgres-namespace:5432` | Chỉ đọc (báo cáo nặng) |
| `cluster-postgres-r` | `cluster-postgres-r.sflow-postgres-namespace:5432` | Round-robin bất kỳ replica |

**Cơ chế Multi-tenant:**
- Khi tenant mới được kích hoạt: `CREATE SCHEMA tenant_<code>;` + Flyway migration.
- Mỗi request: `TenantFilter` set `search_path = tenant_<code>, public;`

---

### 6.3. Redis 7 — Cache & Rate Limiting

**Manifest:** `infra/redis/`

| Thuộc tính | Giá trị |
|---|---|
| Image | `redis:7-alpine` |
| Service | `redis-service.sflow-shared-infra:6379` |
| RAM Thực đo | ~3 MiB |

**Chức năng:**
- Cache tập 38 quyền động của user (TTL: 30-60s, evict ngay khi phân quyền thay đổi).
- Bộ đếm Rate Limiting theo IP — chặn Brute Force đăng nhập.
- Cache trạng thái contract tenant (`ACTIVE`, `READ_ONLY`, `SUSPENDED`).

---

### 6.4. Redpanda — Message Broker (Kafka API)

**Manifest:** `infra/redpanda/`

| Thuộc tính | Giá trị |
|---|---|
| Image | `docker.redpanda.com/redpandadata/redpanda:latest` |
| Service | `redpanda-service.sflow-shared-infra:9092` |
| RAM Thực đo | ~129 MiB |
| Mode | Single-node, Leader bootstrap |

**Lý do chọn Redpanda thay Apache Kafka:**
- Viết bằng C++ → không cần JVM → tiết kiệm ~400 MiB RAM so với Kafka + Zookeeper.
- Tương thích 100% Kafka API — Spring Kafka hoạt động mà không cần thay đổi code.

**Gotcha quan trọng khi cấu hình Deployment:**
> Phải dùng `args:` thay vì `command:` trong K8s Deployment manifest. Dùng `command:` sẽ override `/entrypoint.sh` của Docker image và chạy thẳng binary C++, dẫn đến lỗi `unrecognised option '--kafka-addr'`.

**Topics dự kiến Phase 2:**

| Topic | Producer | Consumer |
|---|---|---|
| `ticket.submitted` | ticket-service | workflow-service, rag-service |
| `ticket.status.changed` | workflow-service | ticket-service |
| `audit.log` | Mọi service | audit-consumer |

---

# 7. KIẾN TRÚC BACKEND MICROSERVICES (PHASE 2)

### 7.1. Cấu trúc Monorepo Backend

```text
multi-tenant-sflow-backend-infra/
├── libs/
│   └── common/                    # Thư viện dùng chung cho tất cả 6 service
│       └── src/main/java/com/doan/sflow/
│           ├── response/
│           │   ├── ApiResponse.java          # Envelope { success, data, meta, error }
│           │   ├── PageMeta.java             # Phân trang chuẩn
│           │   ├── ApiError.java             # Chuẩn lỗi MSG-*
│           │   └── FieldErrorDetail.java     # Chi tiết lỗi validation từng trường
│           └── exception/
│               ├── BusinessException.java    # RuntimeException gốc của hệ thống
│               └── GlobalExceptionHandler.java  # @RestControllerAdvice tập trung
└── services/
    ├── auth-service/              # Port 8081 — FR-12 → FR-18 (Đăng nhập, JWT, Tenant)
    ├── org-service/               # Port 8082 — FR-19 → FR-28 (Nhân sự, Phòng ban)
    ├── form-service/              # Port 8083 — FR-29 → FR-35 (Mẫu đơn động)
    ├── workflow-service/          # Port 8084 — FR-36 → FR-42 (Quy trình phê duyệt)
    ├── ticket-service/            # Port 8085 — FR-43 → FR-58 (Nộp đơn, Duyệt đơn)
    └── rag-service/               # Port 8086 — FR-68 → FR-73 (Vector search, Gemini)
```

### 7.2. Thông số kỹ thuật chung

| Thuộc tính | Giá trị |
|---|---|
| Java | **21 LTS** (Eclipse Temurin) |
| Framework | Spring Boot **4.1.1** |
| Build | Maven |
| JVM Tuning (khi deploy K8s) | `-XX:MaxRAMPercentage=65.0 -XX:+UseG1GC` |
| RAM Limit per Pod (K8s) | `250 MiB` |
| Lib dùng chung | `com.doan:common:0.0.1-SNAPSHOT` |

### 7.3. Port Dev Local

| Service | Port Local |
|---|---|
| auth-service | `8081` |
| org-service | `8082` |
| form-service | `8083` |
| workflow-service | `8084` |
| ticket-service | `8085` |
| rag-service | `8086` |

*(Khi chạy local, mỗi service dùng port riêng để tránh xung đột. Khi lên K3s Pod độc lập, Traefik định tuyến theo path prefix.)*

---

# 8. CẤU TRÚC THƯ MỤC HẠ TẦNG (GITOPS LAYOUT)

```text
multi-tenant-sflow-backend-infra/
├── README.md
├── docs/                          # Tài liệu kỹ thuật nội bộ backend
├── infra/                         # K8s manifests — GitOps source of truth
│   ├── namespace/
│   │   └── namespaces.yaml        # sflow-postgres-namespace, sflow-shared-infra, sflow-app
│   ├── cloudflare-tunnel.yaml     # Cloudflared Deployment (token Secret tạo ngoài Git)
│   ├── database/
│   │   └── cluster-postgres.yaml  # CloudNativePG Cluster CRD (2 instances + pgvector)
│   ├── redis/
│   │   ├── deployment-redis.yaml
│   │   └── service-redis.yaml
│   ├── redpanda/
│   │   ├── deployment-redpanda.yaml
│   │   └── service-redpanda.yaml
│   └── test/                      # Manifests kiểm thử (sẽ xóa sau Phase 2)
│       ├── deployment-nginx.yaml
│       ├── service-nginx.yaml
│       └── ingress.yaml
├── libs/
│   └── common/                    # Maven library — dùng chung cho 6 service
├── services/                      # 6 Business Microservices
│   ├── auth-service/
│   ├── org-service/
│   ├── form-service/
│   ├── workflow-service/
│   ├── ticket-service/
│   └── rag-service/
└── process/                       # Tài liệu quy trình nội bộ
```

---

# 9. LỘ TRÌNH TRIỂN KHAI

```mermaid
gantt
    title SFLOW — Lộ trình triển khai
    dateFormat  YYYY-MM-DD
    section Phase 1 — Hạ tầng
    K3s + Network cố định (dummy interface)  :done, p1a, 2026-10-10, 1d
    Cloudflare Tunnel → sflow.io.vn          :done, p1b, 2026-10-10, 1d
    CloudNativePG HA + pgvector              :done, p1c, 2026-10-11, 1d
    Redis 7                                  :done, p1d, 2026-10-12, 1d
    Redpanda Kafka API                       :done, p1e, 2026-10-12, 1d
    section Phase 2 — Backend
    libs/common (ApiResponse, Exception)     :done, p2a, 2026-10-13, 1d
    auth-service (JWT, Tenant, Login)        :active, p2b, 2026-10-13, 5d
    org-service (Nhân sự, Phòng ban)         :p2c, after p2b, 4d
    form-service (Mẫu đơn động)             :p2d, after p2b, 4d
    workflow-service (Quy trình phê duyệt)   :p2e, after p2c, 4d
    ticket-service (Nộp đơn, Duyệt đơn)     :p2f, after p2e, 5d
    rag-service (Vector search, Gemini)      :p2g, after p2d, 4d
    section Phase 3 — Deploy & Quan sát
    Docker build + K8s Deployment            :p3a, after p2f, 3d
    Traefik IngressRoute path routing        :p3b, after p3a, 1d
    Monitoring Prometheus + Loki + Grafana   :p3c, after p3a, 3d
    Swagger UI contract public               :milestone, after p3b, 0d
```

### Trạng thái các Mốc

| Mốc | Mô tả | Trạng thái |
|---|---|:---:|
| **M1** | K3s cluster + Node IP cố định, không phụ thuộc Wi-Fi | ✅ Hoàn thành |
| **M2** | `sflow.io.vn` truy cập được từ Internet qua Cloudflare Tunnel | ✅ Hoàn thành |
| **M3** | PostgreSQL 18 HA + pgvector sẵn sàng (replication lag 0s) | ✅ Hoàn thành |
| **M4** | Redis + Redpanda sẵn sàng trong `sflow-shared-infra` | ✅ Hoàn thành |
| **M5** | `libs/common` hoàn thiện — ApiResponse & BusinessException | ✅ Hoàn thành |
| **M6** | Khai báo đủ 243 API route trong sáu service; hoàn thiện Swagger request/response schema | 🚧 Đang làm — route đã khai báo, schema còn tổng quát |
| **M7** | Hoàn thiện hợp đồng OpenAPI chi tiết, đối chiếu từng EP với bảng thân/phản hồi ở `07` | 🔲 Kế hoạch |
| **M8** | Build Docker, deploy 6 Pod K3s với resource limits | 🔲 Kế hoạch |
| **M9** | Monitoring Stack (Prometheus + Loki + Grafana) hoạt động | 🔲 Kế hoạch |

---

*Tài liệu INF-MTA-01 v2.0 — Cập nhật ngày 13/10/2026 theo trạng thái thực tế cụm K3s.*
