    # TÀI LIỆU KIẾN TRÚC VÀ ĐẶC TẢ TRIỂN KHAI HẠ TẦNG
## K3s · CloudNativePG · Cloudflare Tunnel · Observability Stack

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Tài liệu Kiến trúc và Đặc tả Triển khai Hạ tầng (Infrastructure Specification) — INF-MTA-01 |
| **Phiên bản** | v1.0 |
| **Ngày lập** | 10/10/2026 |

---

## MỤC LỤC

1. [Bối cảnh và Quyết định phân công](#1-bối-cảnh-và-quyết-định-phân-công)
2. [Nguyên lý kiến trúc hạ tầng cốt lõi](#2-nguyên-lý-kiến-trúc-hạ-tầng-cốt-lõi)
3. [Bảng định lượng tài nguyên (RAM / CPU Sizing)](#3-bảng-định-lượng-tài-nguyên-ram--cpu-sizing)
4. [Sơ đồ kiến trúc tổng thể (Architecture Topology)](#4-sơ-đồ-kiến-trúc-tổng-thể-architecture-topology)
5. [Thiết kế chi tiết các khối hạ tầng](#5-thiết-kế-chi-tiết-các-khối-hạ-tầng)
   - 5.1. Mạng & Định tuyến ngoài (Cloudflare Tunnel + Traefik Ingress)
   - 5.2. Cụm cơ sở dữ liệu có độ sẵn sàng cao (CloudNativePG HA + pgvector)
   - 5.3. Bộ đệm & Chống lạm dụng (Redis Cluster/Standalone)
   - 5.4. Backend Spring Boot (2 Replicas Cân bằng tải)
   - 5.5. Frontend React SPA (Nginx)
6. [Hệ thống Giám sát và Cảnh báo (Observability & Alerting)](#6-hệ-thống-giám-sát-và-cảnh-báo-observability--alerting)
   - 6.1. Thu thập Log & Truy vết phân tán (Loki + TraceID + TenantID)
   - 6.2. Chỉ số hiệu năng (Prometheus + Metrics Server)
   - 6.3. Bảng điều khiển (Grafana Dashboards)
   - 6.4. Cơ chế Cảnh báo phân cấp (Alertmanager: Telegram & Email)
7. [Cơ chế xử lý Vượt hạn mức gói (Quota Enforcement)](#7-cơ-chế-xử-lý-vượt-hạn-mức-gói-quota-enforcement)
8. [Cấu trúc thư mục hạ tầng (GitOps Layout)](#8-cấu-trúc-thư-mục-hạ-tầng-gitops-layout)
9. [Lộ trình triển khai Hạ tầng trước (Infra-First Roadmap)](#9-lộ-trình-triển-khai-hạ-tầng-trước-infra-first-roadmap)

---

# 1. BỐI CẢNH VÀ QUYẾT ĐỊNH PHÂN CÔNG

### 1.1. Phân công vai trò (Nhóm 2 người)
* **Thành viên 1 (Chủ trì Hạ tầng & Backend):**
  * Thiết lập và vận hành toàn bộ cụm K3s, mạng Cloudflare, cụm CSDL CloudNativePG, Redis và bộ công cụ giám sát.
  * Xây dựng mã nguồn Backend (Spring Boot 3, REST API, phân quyền động, cơ chế định tuyến đa người thuê, quản lý hạn mức, background jobs).
* **Thành viên 2 (Chủ trì Giao diện & Trợ lý ảo RAG):**
  * Xây dựng giao diện người dùng (React, TypeScript, Ant Design, Form Builder kéo thả, sơ đồ luồng quy trình).
  * Phát triển pipeline RAG (xử lý tài liệu doanh nghiệp, tính toán embedding vector lưu vào `pgvector`, gọi mô hình Google Gemini).

### 1.2. Quyết định tổ chức mã nguồn: Monorepo (1 Repo duy nhất)
* Giữ toàn bộ mã nguồn (`docs/`, `deploy/`, `sflow-backend/`, `sflow-frontend/`) trong cùng một kho Git.
* Đảm bảo tính nhất quán giữa tài liệu đặc tả API và mã nguồn hai đầu, tránh xung đột phiên bản và phục vụ nộp lưu chiểu đồ án thuận tiện.

---

# 2. NGUYÊN LÝ KIẾN TRÚC HẠ TẦNG CỐT LÕI

### 2.1. Bản địa hóa Kubernetes bằng K3s trên máy cục bộ
* Thay vì chạy Docker Compose đơn giản, hệ thống sử dụng **K3s (Lightweight Kubernetes)** chạy cục bộ trên môi trường Linux/WSL2.
* Cho phép mô phỏng chính xác môi trường Production: cân bằng tải Service, tự động phục hồi Pod (Self-healing), giám sát tài nguyên qua Metrics Server và triển khai dịch vụ bằng K8s Manifests.

### 2.2. Đưa dịch vụ ra Internet bằng Cloudflare Tunnel
* Không sử dụng mở cổng Router (Port Forwarding) hoặc IP tĩnh.
* Sử dụng một tiến trình `cloudflared` kết nối ra Cloudflare Edge qua giao thức HTTPS. Vượt qua mọi lớp tường lửa và CGNAT, cung cấp chứng chỉ SSL/TLS tự động và cho phép Webhook thanh toán (VNPay IPN) gọi ngược về máy kiểm thử.

### 2.3. Loại bỏ mô hình Silo Container (Không tạo Pod riêng cho từng Tenant)
* **Lý do kỹ thuật:** Nếu mỗi tenant tạo riêng 2 Pod Backend và 2 Pod Database thì 3 tenant mẫu sẽ tiêu tốn > 8 GB RAM, làm cạn kiệt tài nguyên máy cá nhân. Đồng thời việc tự động sinh Pod K8s lúc runtime đòi hỏi phải lập trình K8s Operator phức tạp.
* **Quyết định:** Sử dụng **1 cụm Backend chung (2 Replicas)** và **1 cụm Database chung (CloudNativePG HA)**. Sự cô lập giữa các Tenant được đảm bảo tuyệt đối ở tầng CSDL thông qua kiến trúc **Schema-per-tenant** (hoặc Database-per-tenant) và `TenantFilter` ở tầng ứng dụng.

### 2.4. Độ sẵn sàng cao (HA) bằng CloudNativePG thay vì MySQL thủ công
* Kubernetes không thể cấu hình Stateful Database (MySQL/PostgreSQL) với `replicas: 2` theo cách thông thường do nguy cơ xung đột dữ liệu (data corruption).
* **CloudNativePG Operator** thiết lập cụm PostgreSQL gồm **1 Pod Primary (Đọc/Ghi)** và **1 Pod Standby (Chỉ Đọc / Dự phòng)** sử dụng cơ chế Streaming Replication. Khi Primary gặp sự cố, Standby tự động được thăng cấp lên Primary trong vài giây (Zero-downtime Failover).
* Tích hợp sẵn extension **`pgvector`**, cho phép lưu trữ véc-tơ phục vụ RAG AI ngay trong PostgreSQL mà không cần triển khai thêm cụm Qdrant/Milvus riêng biệt.

---

# 3. BẢNG ĐỊNH LƯỢNG TÀI NGUYÊN (RAM / CPU SIZING)

Hệ thống được tối ưu hóa để vận hành trơn tru trên máy cá nhân có **16 GB RAM** (tiêu tốn thực tế ~ 5 GB RAM cho toàn bộ cụm K3s).

| Namespace | Pod / Dịch vụ | Replicas | CPU Request | CPU Limit | RAM Request | RAM Limit | Vai trò |
|---|---|:---:|:---:|:---:|:---:|:---:|---|
| `kube-system` | **K3s Core Services** | 1 | 0.20 | 0.80 | 450 MiB | 900 MiB | Traefik Ingress, CoreDNS, Local-path provisioner |
| `network` | **cloudflared** | 1 | 0.05 | 0.20 | 50 MiB | 100 MiB | Duy trì kết nối Cloudflare Tunnel |
| `cnpg-system` | **cnpg-controller-manager** | 1 | 0.05 | 0.20 | 80 MiB | 150 MiB | Operator điều phối cụm PostgreSQL |
| `storage` | **pg-cluster (Postgres + pgvector)** | **2** | 0.40 | 1.20 | 1000 MiB | 1800 MiB | 1 Primary (500MB) + 1 Standby (500MB) |
| `shared-infra` | **redis-master** | 1 | 0.05 | 0.20 | 100 MiB | 200 MiB | Cache quyền, Rate Limit, Session token |
| `sflow-app` | **sflow-backend (Spring Boot 3)** | **2** | 0.50 | 2.00 | 1024 MiB | 2048 MiB | 2 Replicas chia tải (mỗi pod ~512MB RAM) |
| `sflow-app` | **sflow-frontend (React + Nginx)** | 1 | 0.05 | 0.20 | 50 MiB | 100 MiB | Phục vụ tệp tĩnh giao diện |
| `monitoring` | **prometheus-server** | 1 | 0.10 | 0.50 | 250 MiB | 500 MiB | Thu thập chỉ số hiệu năng K8s & JVM |
| `monitoring` | **loki** | 1 | 0.10 | 0.30 | 150 MiB | 300 MiB | Thu thập và nén nhật ký (Log engine) |
| `monitoring` | **promtail** | 1 | 0.05 | 0.10 | 50 MiB | 100 MiB | Đọc log pod và đẩy vào Loki |
| `monitoring` | **grafana** | 1 | 0.05 | 0.20 | 120 MiB | 250 MiB | Trực quan hóa Dashboard & Alerts |
| `monitoring` | **alertmanager** | 1 | 0.02 | 0.10 | 40 MiB | 80 MiB | Bắn cảnh báo Telegram & Email |
| **TỔNG CỘNG** | **TOÀN BỘ CỤM K3S** | **14 Pods** | **~1.6 Core** | **~6.0 Core** | **~3.4 GiB** | **~6.5 GiB** | **Hoạt động ổn định trên máy 16GB RAM** |

---

# 4. SƠ ĐỒ KIẾN TRÚC TỔNG THỂ (ARCHITECTURE TOPOLOGY)

```mermaid
flowchart TB
    Client([Người dùng / Webhook VNPay]) -->|HTTPS: *.sflow.vn| CF[Cloudflare Edge Network]
    
    subgraph Host["MÁY LOCAL (Linux / WSL2) — Local K3s Cluster"]
        direction TB

        subgraph NS_Net["Namespace: network"]
            CFTunnel["cloudflared Pod<br/>(Outbound Tunnel Client)"]
        end
        CF -.->|Encrypted Tunnel| CFTunnel
        CFTunnel -->|HTTP:80| Ingress["Traefik Ingress Controller<br/>(kube-system)"]

        subgraph NS_App["Namespace: sflow-app"]
            direction TB
            FE["Pod: sflow-frontend (Nginx)<br/>Giao diện React SPA"]
            
            Svc_BE["Service: backend-svc (ClusterIP)"]
            BE1["Pod: backend-1 (Spring Boot 3)"]
            BE2["Pod: backend-2 (Spring Boot 3)"]
            Svc_BE --> BE1
            Svc_BE --> BE2
        end

        Ingress -->|Host: app.sflow.vn / Tệp tĩnh| FE
        Ingress -->|Path: /api/** trên mọi subdomain| Svc_BE

        subgraph NS_Infra["Namespace: shared-infra"]
            Redis[("Pod: redis-master<br/>Cache & Rate Limit")]
        end

        subgraph NS_Storage["Namespace: storage"]
            direction TB
            Svc_RW["Service: pg-cluster-rw"]
            Svc_RO["Service: pg-cluster-ro"]

            PG1[("Pod: pg-cluster-1 (Primary)<br/>PostgreSQL 16 + pgvector")]
            PG2[("Pod: pg-cluster-2 (Standby)<br/>PostgreSQL 16 + pgvector")]

            PG1 == Streaming Replication ==> PG2
            Svc_RW --> PG1
            Svc_RO --> PG2
        end

        BE1 & BE2 --> Redis
        BE1 & BE2 -->|Đọc / Ghi chính| Svc_RW
        BE1 & BE2 -.->|Đọc báo cáo nặng| Svc_RO

        subgraph NS_Mon["Namespace: monitoring (Observability Stack)"]
            Promtail["promtail (Log collector)"] --> Loki["loki (Log store)"]
            Prometheus["prometheus (Metrics store)"]
            Grafana["grafana (Dashboard & Alert UI)"]
            AlertMgr["alertmanager"]

            Loki --> Grafana
            Prometheus --> Grafana
            Prometheus --> AlertMgr
        end

        BE1 & BE2 -.->|MDC Json Logs| Promtail
        BE1 & BE2 -.->|/actuator/prometheus| Prometheus
        PG1 -.->|Metrics Exporter| Prometheus

        AlertMgr -->|Sự cố hạ tầng / Pod chết| Tele["Telegram Bot (System Admin)"]
        AlertMgr -->|Cảnh báo quá hạn mức gói| Mail["Gmail SMTP (Tenant Admin)"]
    end
```

---

# 5. THIẾT KẾ CHI TIẾT CÁC KHỐI HẠ TẦNG

### 5.1. Mạng & Định tuyến ngoài (Cloudflare Tunnel + Traefik Ingress)
* **Cấu hình Wildcard Domain:** Trên Cloudflare DNS, trỏ `*.sflow.vn` (hoặc tên miền định danh) về ID của Tunnel.
* **Traefik Ingress Routing Rules:**
  * Routing theo Host & Path:
    * `app.sflow.vn` (không có tiền tố `/api`) $\rightarrow$ phân luồng tới `sflow-frontend:80`.
    * `*.sflow.vn/api/**` $\rightarrow$ phân luồng tới `backend-svc:8080`.
  * Middleware cấu hình giữ nguyên các headers: `X-Forwarded-Host`, `X-Forwarded-Proto`, `X-Real-IP`.

### 5.2. Cụm cơ sở dữ liệu có độ sẵn sàng cao (CloudNativePG HA + pgvector)
* **Manifest Định nghĩa Cụm (Cluster CRD):**
  * `instances: 2` (1 Primary, 1 Standby).
  * Storage: `local-path` StorageClass với dung lượng `10Gi` cho mỗi instance.
  * Tự động bật extension `pgvector` ngay khi khởi tạo CSDL:
    ```sql
    CREATE EXTENSION IF NOT EXISTS vector;
    ```
* **Cơ chế Multi-Tenancy (Schema-per-tenant):**
  * Master Schema: Quản lý danh sách tenant, tài khoản hệ thống, hợp đồng và cấu hình hạn mức.
  * Tenant Schema: Khi tenant mới được kích hoạt, Backend thực thi `CREATE SCHEMA tenant_<tenant_code>;` và kích hoạt kịch bản Flyway migration.
  * Khi xử lý yêu cầu, `TenantFilter` trích xuất định danh tenant và cấu hình:
    ```sql
    SET search_path TO tenant_<tenant_code>, public;
    ```

### 5.3. Bộ đệm & Chống lạm dụng (Redis)
* Triển khai Redis 7 dưới dạng K8s Deployment độc lập trong namespace `shared-infra`.
* Chức năng:
  * Cache token xác thực và danh sách 38 quyền động của người dùng (TTL: 60s, bị thu hồi tức thì khi phân quyền thay đổi).
  * Bộ đếm Rate Limiting dựa trên địa chỉ IP và mã Tenant để ngăn chặn tấn công DoS/Brute Force.
  * Cache trạng thái hợp đồng tenant (`ACTIVE`, `READ_ONLY`).

### 5.4. Backend Spring Boot (2 Replicas Cân bằng tải)
* Đóng gói mã nguồn với Eclipse Temurin 17 JRE.
* Thiết lập JVM tối ưu bộ nhớ container:
  ```bash
  JAVA_OPTS="-XX:MaxRAMPercentage=65.0 -XX:+UseG1GC"
  ```
* Kết nối bể CSDL HikariCP giới hạn: `maximumPoolSize: 10`, `minimumIdle: 2`.
* Tích hợp Spring Boot Actuator phục vụ Prometheus scrape chỉ số.

### 5.5. Frontend React SPA (Nginx)
* Dựng ứng dụng tĩnh (Static Assets) thông qua Docker đa tầng (Multi-stage build) với Nginx Alpine.
* Cấu hình Nginx xử lý cơ chế HTML5 History API (`try_files $uri $uri/ /index.html;`).

---

# 6. HỆ THỐNG GIÁM SÁT VÀ CẢNH BÁO (OBSERVABILITY & ALERTING)

### 6.1. Thu thập Log & Truy vết phân tán (Loki + TraceID + TenantID)
* **Cấu hình Spring Boot Micrometer Tracing:** Tự động sinh `traceId` và `spanId` cho mỗi yêu cầu HTTP.
* **Gắn ngữ cảnh vào Logback MDC:**
  ```java
  MDC.put("tenantId", tenantCode);
  MDC.put("traceId", tracer.currentSpan().context().traceId());
  ```
* **Định dạng Log:** Xuất log stdout chuẩn JSON. Promtail tự động đọc log từ `/var/log/pods`, trích xuất metadata và đẩy về Grafana Loki.
* **Truy vấn trên Grafana:** Dễ dàng lọc toàn bộ log của một tenant hoặc truy vết lỗi bằng câu lệnh LogQL:
  ```logql
  {namespace="sflow-app"} | json | tenantId="congty-a" |= "ERROR"
  ```

### 6.2. Chỉ số hiệu năng (Prometheus)
* Prometheus thu thập định kỳ (15s/lần):
  * **Hạ tầng K8s:** Mức độ tiêu thụ CPU, RAM, số lần restart của từng Pod.
  * **Backend JVM:** Tần suất request (RPS), phân bố độ trễ (P95, P99 Latency), số lượng lỗi HTTP 4xx/5xx, số kết nối HikariCP đang bận.
  * **Database:** Trạng thái replication lag giữa Primary và Standby, số lượng active queries.

### 6.3. Bảng điều khiển (Grafana Dashboards)
* Dựng 2 Dashboard chính:
  1. **Dashboard Hạ tầng K3s & CSDL:** Giám sát tổng quan sức khỏe phần cứng, dung lượng đĩa PVC và trạng thái failover của CloudNativePG.
  2. **Dashboard Hoạt động Doanh nghiệp (SaaS Operations):** Thống kê tải lượng request theo từng Subdomain Tenant, phát hiện tenant đang phát sinh tải bất thường.

### 6.4. Cơ chế Cảnh báo phân cấp (Alertmanager)

```mermaid
flowchart TD
    Rule[Prometheus / Loki Alert Rules] --> AM[Alertmanager]

    AM -->|Nhóm Sự cố Kỹ thuật| SysRoute{Severity: Critical/Warning}
    AM -->|Nhóm Vi phạm Hạn mức| TenantRoute{Type: QuotaBreach}

    SysRoute -->|Gửi ngay lập tức| TeleBot["Telegram Bot Thông Báo<br/>(Kỹ sư Hạ tầng & Backend)"]
    TenantRoute -->|Gửi Email mẫu| MailService["SMTP Mailer<br/>(Tenant Administrator)"]
```

1. **Kênh Cảnh báo Kỹ thuật (System Admin qua Telegram Bot):**
   * Tiêu chí kích hoạt:
     * Pod Backend bị crash / restart (`rate(kube_pod_container_status_restarts_total[5m]) > 0`).
     * CloudNativePG kích hoạt Failover chuyển đổi Primary.
     * Tỷ lệ lỗi HTTP 5xx vượt quá 5% trong 2 phút liên tiếp.
     * Tài nguyên RAM node chạm mức > 90%.
   * Định dạng tin nhắn: Gửi trực tiếp mã lỗi, tên Pod và `traceId` đại diện vào nhóm Telegram kỹ thuật.

2. **Kênh Cảnh báo Nghiệp vụ (Tenant Admin qua Email):**
   * Tiêu chí kích hoạt:
     * Dung lượng dữ liệu sử dụng đạt **80%** hạn mức gói hợp đồng.
     * Số lượng đơn từ tạo trong tháng chạm trần gói.
   * Định dạng thông báo: Gửi email giải thích tình trạng sử dụng và hướng dẫn nâng cấp gói dịch vụ.

---

# 7. CƠ CHẾ XỬ LÝ VƯỢT HẠN MỨC GÓI (QUOTA ENFORCEMENT)

### 7.1. Nguyên tắc: Không hủy Pod (Anti-Kill Policy)
* Tuyệt đối không hủy (kill) hoặc khởi động lại Pod CSDL khi tenant vượt hạn mức lưu trữ/tài nguyên. Việc kill Pod gây gián đoạn các giao dịch hợp lệ, phát sinh lỗi HTTP 500 diện rộng và ngăn cản khách hàng đăng nhập để khắc phục dữ liệu.

### 7.2. Quy trình Thực thi Hạn mức Chuẩn SaaS
1. **Đo đạc định kỳ (Storage Metering Job):**
   * Tác vụ nền trên Backend thực hiện truy vấn kích thước Schema định kỳ mỗi 60 phút:
     ```sql
     SELECT pg_size_pretty(SUM(pg_total_relation_size(quote_ident(schemaname) || '.' || quote_ident(tablename)))) 
     FROM pg_tables WHERE schemaname = 'tenant_company_a';
     ```
2. **Cập nhật trạng thái hạn mức:**
   * Nếu dung lượng vượt mức đăng ký: Cập nhật cờ `status = 'OVER_QUOTA'` trong bảng quản trị và đồng bộ vào Redis key `tenant:company-a:quota_status`.
3. **Phân tầng xử lý tại Bộ lọc Ứng dụng (Quota Interceptor):**
   * **Yêu cầu Đọc (`GET`):** Cho phép thực thi bình thường để người dùng xem lại thông tin, lập báo cáo hoặc xuất dữ liệu cũ ra file.
   * **Yêu cầu Ghi (`POST`, `PUT`, `DELETE` tạo mới/sửa dữ liệu):** Bị chặn ngay tại bộ lọc và phản hồi mã lỗi `HTTP 429 Too Many Requests`:
     ```json
     {
       "code": "MSG-QUOTA-001",
       "error": "STORAGE_LIMIT_EXCEEDED",
       "message": "Không gian lưu trữ của doanh nghiệp đã vượt quá hạn mức 5.0 GB của gói dịch vụ hiện tại. Vui lòng liên hệ quản trị viên để nâng cấp.",
       "action": "UPGRADE_SUBSCRIPTION"
     }
     ```

---

# 8. CẤU TRÚC THƯ MỤC HẠ TẦNG (GITOPS LAYOUT)

Toàn bộ cấu hình triển khai hạ tầng được lưu trữ tập trung trong thư mục `deploy/` ở thư mục gốc của kho mã:

```text
SaaS-Multi-tenant-SFLOW/
├── docs/                           # Tài liệu phân tích và thiết kế hệ thống
├── deploy/
│   ├── k8s/
│   │   ├── 00-namespaces.yaml      # Khai báo: network, storage, shared-infra, sflow-app, monitoring
│   │   ├── 01-network/
│   │   │   ├── cloudflared-secret.yaml
│   │   │   └── cloudflared-deployment.yaml
│   │   ├── 02-database/
│   │   │   ├── cnpg-operator.yaml
│   │   │   └── postgres-ha-cluster.yaml   # Cluster 2 instances, bật pgvector
│   │   ├── 03-cache/
│   │   │   └── redis-deployment.yaml
│   │   ├── 04-app/
│   │   │   ├── backend-config.yaml
│   │   │   ├── backend-deployment.yaml    # Replicas: 2
│   │   │   ├── frontend-deployment.yaml   # Nginx phục vụ React SPA
│   │   │   └── traefik-ingressroute.yaml  # Định tuyến Ingress theo Subdomain
│   │   └── 05-monitoring/
│   │       ├── loki-promtail.yaml
│   │       ├── prometheus.yaml
│   │       ├── alertmanager-telegram.yaml
│   │       └── grafana-dashboards.yaml
│   └── docker/
│       ├── Dockerfile.backend
│       └── Dockerfile.frontend
├── sflow-backend/                  # Mã nguồn Java 17, Spring Boot 3
└── sflow-frontend/                 # Mã nguồn React, Vite, Ant Design
```

---

# 9. LỘ TRÌNH TRIỂN KHAI HẠ TẦNG TRƯỚC (INFRA-FIRST ROADMAP)

Để đảm bảo Thành viên 2 có thể lập tức xây dựng Frontend và tích hợp RAG mà không bị phụ thuộc, lộ trình triển khai hạ tầng được thực hiện theo 4 giai đoạn cụ thể:

* **Mốc 1: Thiết lập Cụm K3s & Mạng Đường hầm (Ngày 1)**
  * Cài đặt K3s trên máy Linux cá nhân.
  * Cấu hình Cloudflare Tunnel kết nối tới Traefik Ingress. Kiểm thử phân giải thành công tên miền `*.sflow.vn` qua HTTPS.
* **Mốc 2: Triển khai Cụm Lưu trữ & CSDL (Ngày 2)**
  * Cài đặt CloudNativePG Operator.
  * Triển khai CSDL PostgreSQL 2 Pods HA (`pg-cluster-rw` và `pg-cluster-ro`) kèm `pgvector`.
  * Triển khai Redis trong namespace `shared-infra`. Kiểm thử cơ chế tự động Failover của Database.
* **Mốc 3: Thiết lập Nền tảng Giám sát & Báo động (Ngày 3)**
  * Triển khai Prometheus, Loki, Promtail, Grafana.
  * Cấu hình Alertmanager kết nối bot Telegram của nhóm để nhận cảnh báo.
* **Mốc 4: Dựng Khung Backend & Xuất Bản API Contract (Ngày 4)**
  * Khởi tạo dự án Spring Boot 3 kết nối cụm PostgreSQL và Redis.
  * Thiết lập `TenantFilter` nhận diện Subdomain và cấu hình Schema-per-tenant ban đầu.
  * Xuất bản Swagger UI qua Cloudflare Tunnel để Thành viên 2 bắt đầu phát triển giao diện React và mô hình hóa RAG.

---
*Tài liệu INF-MTA-01 v1.0 — Được phê duyệt áp dụng cho toàn bộ đồ án SFLOW.*
