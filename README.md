# SFLOW

**Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp** — đồ án tốt nghiệp.

SFLOW là nền tảng quản lý quy trình và đơn từ nội bộ, phục vụ **nhiều doanh nghiệp trên cùng một mã nguồn**. Mỗi doanh nghiệp (gọi là *tenant*) tự xây dựng cơ cấu tổ chức, vai trò và quyền hạn, mẫu đơn và quy trình duyệt của riêng mình. Khi nhân viên gửi đơn, hệ thống tự sinh các bước xử lý và phân công người duyệt. Trợ lý ảo trả lời câu hỏi dựa trên tài liệu nội bộ của chính doanh nghiệp đó.

**Trọng tâm học thuật là cơ chế đa người thuê**, không phải nghiệp vụ đơn từ. Mỗi tenant có một cơ sở dữ liệu riêng, và sự cô lập dữ liệu giữa các tenant phải chứng minh được bằng thực nghiệm, không chỉ dừng ở khẳng định.

## Trạng thái

| Hạng mục | Trạng thái |
|---|---|
| Bộ tài liệu phân tích và thiết kế | ✅ Phiên bản 1.0 — 9 tài liệu trong thư mục `docs/`; tài liệu cấu trúc dự án `11` đang ở bản nháp |
| Mã nguồn ứng dụng | ⏳ Chưa bắt đầu. Việc đầu tiên: thử nghiệm tạo cơ sở dữ liệu lúc chạy (`03` §5.1) |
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

## Kiến trúc tóm tắt

- **Mỗi tenant một cơ sở dữ liệu.** Master DB lưu danh sách tenant, thông số kết nối, hợp đồng và hoá đơn. Mỗi tenant có một Tenant DB MySQL riêng, và **không bảng nào trong Tenant DB có cột `tenant_id`** — ranh giới cô lập chính là cơ sở dữ liệu.
- **Định tuyến theo từng yêu cầu.** `TenantFilter` lấy mã tenant từ mã thông báo, nạp vào `TenantContext` và luôn xoá trong khối `finally`. `AbstractRoutingDataSource` chọn đúng bể kết nối của tenant; bể chỉ được tạo khi cần và giới hạn 3 kết nối.
- **Phân quyền động.** Vai trò và 38 quyền nằm trong dữ liệu của từng tenant. Mã thông báo chỉ mang danh tính, không mang danh sách quyền.
- **Mẫu đơn có phiên bản, quy trình thì không.** Khi gửi, mỗi đơn được sinh sẵn danh sách bước xử lý của riêng nó, nên việc sửa quy trình không ảnh hưởng tới các đơn đang chạy.
- **Một ứng dụng nguyên khối, chia tầng và chia module.** Chi tiết ở `04` §1 và `05` §3.

## Công nghệ

| Lớp | Công nghệ |
|---|---|
| Backend | Java 17, Spring Boot 3, Spring Security, Spring Data JPA, Flyway, Caffeine |
| Frontend | React, TypeScript, Vite, Ant Design, TanStack Query, Zustand, react-i18next |
| Cơ sở dữ liệu | MySQL 8.4 |
| Trợ lý ảo | Qdrant, Google Gemini |
| Thanh toán | VNPay sandbox |
| Kiểm thử | JUnit, Testcontainers, Playwright, k6, OWASP ZAP |
| Triển khai | Docker Compose, Caddy, một máy ảo chạy liên tục |

Lý do chọn từng thành phần và các phương án đã loại: `03-tech-stack.md`.

## Cơ sở hạ tầng

Toàn bộ hệ thống chạy trên **một máy ảo miễn phí**, khởi động bằng **một lệnh Docker Compose**. Chi phí vận hành **0đ/tháng**, phù hợp với điều kiện làm đồ án. Chi tiết ở `03` §3.7 → §3.9 và `04` §9.

### Mô hình triển khai

```mermaid
flowchart LR
    U(["Người dùng<br/>trình duyệt"]) -->|HTTPS| CADDY
    VNP["VNPay sandbox"] -->|"báo kết quả thanh toán"| CADDY
    subgraph VM["Máy ảo miễn phí — Docker Compose"]
        CADDY["caddy<br/>HTTPS · giao diện React"] --> APP["app<br/>Spring Boot"]
        APP --> DB[("mysql<br/>Master DB + Tenant DB")]
        APP --> QD[("qdrant<br/>giai đoạn 4")]
    end
    APP -->|"gửi thư"| MAIL["Gmail SMTP"]
    APP -->|"trợ lý ảo"| AI["Google Gemini"]
    APP -->|"sao lưu hằng đêm"| BK["Backblaze B2 /<br/>Google Drive"]
    UR["UptimeRobot"] -->|"kiểm tra 5 phút/lần"| CADDY
```

| Thành phần | Vai trò |
|---|---|
| **caddy** | Cửa vào duy nhất qua cổng 443. Tự xin và gia hạn chứng chỉ HTTPS (Let's Encrypt), phục vụ giao diện React và chuyển các yêu cầu `/api/*` vào backend. Giao diện và API dùng chung một địa chỉ nên không phải cấu hình CORS |
| **app** | Backend Spring Boot. Bộ định thời chạy ngay trong ứng dụng: cảnh báo quá hạn, sao lưu, dọn nhật ký, chuyển kỳ hợp đồng |
| **mysql** | Một Master DB cho nền tảng và một Tenant DB cho mỗi doanh nghiệp |
| **qdrant** | Kho véc-tơ cho trợ lý ảo, chỉ thêm ở giai đoạn 4 |

Dữ liệu nằm trên 4 volume Docker (`mysql-data`, `app-uploads`, `caddy-data`, `qdrant-data`), nên không mất khi cập nhật phiên bản.

### Vì sao phải là một máy ảo tự quản

Máy chủ phải thoả cả ba điều kiện sau:

1. **Ứng dụng được quyền tạo cơ sở dữ liệu lúc chạy** (`CREATE DATABASE`) — điều kiện bắt buộc của mô hình mỗi tenant một cơ sở dữ liệu. Các dịch vụ MySQL miễn phí đều không cấp quyền này.
2. **Ổ đĩa bền** — tệp đính kèm và dữ liệu còn nguyên sau mỗi lần triển khai lại.
3. **Không ngủ đông** — VNPay phải gọi ngược được bất kỳ lúc nào, và bộ định thời phải chạy liên tục.

Vì điều kiện 3, các gói miễn phí của Render, Koyeb, Fly.io và Vercel bị loại: chúng tự tắt sau vài phút không có truy cập.

### Lựa chọn máy chủ

| Ưu tiên | Phương án | Cấu hình | Lưu ý |
|---:|---|---|---|
| 1 | **Oracle Cloud Always Free** *(khuyến nghị)* | ARM, tối đa 4 nhân / 24 GB RAM / 200 GB đĩa | Miễn phí vĩnh viễn. Một số vùng hay báo hết tài nguyên, có thể phải thử nhiều ngày; cần thẻ để xác minh; ảnh Docker phải dựng cho `linux/arm64` |
| 2 | Tín dụng GitHub Student Pack / DigitalOcean | 1–2 GB RAM | Miễn phí khoảng 12 tháng — đủ cho thời gian làm đồ án; hết tín dụng phải chuyển đi |
| 3 | Google Cloud `e2-micro` | 1 GB RAM | Rất chật, phải bỏ Qdrant |
| 4 | Máy của nhóm + Cloudflare Tunnel | Máy cá nhân | Dùng cho buổi bảo vệ khi các phương án trên đều không được |

Nếu cả bốn phương án đều không dùng được, nhóm báo cáo giảng viên hướng dẫn, không tự chi trả.

### Quy trình đưa mã lên máy chủ

```
Đẩy mã lên nhánh main trên GitHub
  → GitHub Actions: biên dịch, chạy kiểm thử, quét lỗ hổng thư viện, dựng ảnh Docker
  → Đẩy ảnh lên GHCR (kho ảnh của GitHub)
  → SSH vào máy ảo: docker compose pull && docker compose up -d
```

- Làm việc trên nhánh ngắn (`feat/*`, `fix/*`), gộp vào `main` qua Pull Request và thành viên còn lại duyệt.
- Mỗi giai đoạn của lộ trình được gắn một thẻ phiên bản, từ `v0.1` tới `v1.0`.
- Mật khẩu và khoá bí mật để trong tệp `.env` trên máy ảo và trong GitHub Secrets — không bao giờ đưa vào mã nguồn.

### Môi trường

| | Phát triển | Production |
|---|---|---|
| Chạy ở đâu | Docker trên máy của từng thành viên | Máy ảo |
| Thanh toán VNPay | Mở địa chỉ công khai bằng Cloudflare Tunnel hoặc ngrok để VNPay gọi ngược về máy | Địa chỉ HTTPS thật |
| Dữ liệu | Tự nạp sẵn 3 doanh nghiệp mẫu kèm 4 quy trình mẫu | Dữ liệu thật |

Nhóm không dựng môi trường staging riêng: với 2 người và một máy ảo, chi phí vận hành không xứng với lợi ích (`ADR-18`).

### Vận hành

- **Sao lưu:** mỗi đêm sao lưu riêng từng tenant bằng `mysqldump`, giữ 7 bản gần nhất, đẩy ra kho ngoài (Backblaze B2 hoặc Google Drive).
- **Giám sát:** UptimeRobot gọi `/actuator/health` 5 phút một lần, vừa cảnh báo khi hệ thống ngừng, vừa đo tỷ lệ sẵn sàng.
- **Nhật ký:** mỗi dòng gắn mã tenant, giữ 7 ngày, giới hạn khoảng 500 MB để không làm đầy đĩa.

### Chi phí

| Hạng mục | Dịch vụ | Chi phí |
|---|---|---|
| Máy chủ | Oracle Cloud Always Free | 0đ |
| Tên miền và HTTPS | Tên miền `.id.vn` (miễn phí năm đầu) hoặc DuckDNS · Let's Encrypt qua Caddy | 0đ |
| Mã nguồn, CI/CD, kho ảnh | GitHub, GitHub Actions, GHCR | 0đ |
| Gửi thư | Gmail SMTP (khoảng 500 thư/ngày), dự phòng Brevo | 0đ |
| Thanh toán | VNPay sandbox | 0đ |
| Trợ lý ảo | Google Gemini — gói miễn phí | 0đ |
| Sao lưu | Backblaze B2 (10 GB) hoặc Google Drive | 0đ |
| Giám sát | UptimeRobot | 0đ |
| **Tổng** | | **0đ/tháng** |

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
