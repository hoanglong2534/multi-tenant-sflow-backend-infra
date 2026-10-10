# TÀI LIỆU CẤU TRÚC DỰ ÁN

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Tài liệu Cấu trúc dự án (Project Structure) — PRS-MTA-01 |
| **Phiên bản** | v1.0 |
| **Ngày** | 07/10/2026 |
| **Trạng thái** | Draft |

> **Phạm vi.** Cây thư mục của toàn bộ kho mã: thư mục gốc, backend, frontend, hạ tầng và vận hành. Tài liệu trả lời *tệp nào nằm ở đâu và vì sao*. Ranh giới module (ai sở hữu bảng nào, ai được gọi ai) vẫn ở `05-module-structure.md` §1 → §3; cột và kiểu dữ liệu ở `06`; điểm cuối ở `07`.

> **Quy ước trình bày.** Tên thư mục và tệp viết tiếng Anh, phần giải thích viết tiếng Việt. Mỗi dòng trong cây thư mục có tối đa một dòng ghi chú. Tài liệu **không chứa mã nguồn**: chỉ có tên tệp, vai trò của tệp, và tên khoá cấu hình khi chính khoá đó là lý do tệp tồn tại. Mọi nhận định đều dẫn chiếu một mã cụ thể (`ADR-13`, `NFR-49`, `05` §3.3).

> **Quy ước đọc cây.** `◄ MASTER DB` và `◄ TENANT DB` đánh dấu vùng dữ liệu của thực thể. Dòng `───` mở đầu một khối có ràng buộc riêng.

---

## MỤC LỤC

1. [Nguyên tắc tổ chức](#1-nguyên-tắc-tổ-chức)
2. [Quyết định tổ chức repo](#2-quyết-định-tổ-chức-repo)
3. [Cây thư mục gốc](#3-cây-thư-mục-gốc)
4. [Cây thư mục Backend](#4-cây-thư-mục-backend)
5. [Cây `src/main/resources`](#5-cây-srcmainresources)
6. [Cây `src/test`](#6-cây-srctest)
7. [Cây thư mục Frontend](#7-cây-thư-mục-frontend)
8. [Thư mục hạ tầng và vận hành](#8-thư-mục-hạ-tầng-và-vận-hành)
9. [Thứ này đặt ở đâu?](#9-thứ-này-đặt-ở-đâu)
10. [Quy ước đặt tên](#10-quy-ước-đặt-tên)
11. [Ánh xạ cấu trúc ↔ tài liệu thiết kế](#11-ánh-xạ-cấu-trúc--tài-liệu-thiết-kế)
12. [Những điều cố ý KHÔNG làm](#12-những-điều-cố-ý-không-làm)
13. [Điểm đi lệch quy ước cộng đồng](#13-điểm-đi-lệch-quy-ước-cộng-đồng)
14. [Thứ tự dựng khung](#14-thứ-tự-dựng-khung)
15. [Nguồn tham khảo](#15-nguồn-tham-khảo)

---

# 1. NGUYÊN TẮC TỔ CHỨC

## 1.1. Tám nguyên tắc

| # | Nguyên tắc | Ràng buộc gốc | Thể hiện trong cây |
|---|---|---|---|
| **N1** | **Bên ngoài chia theo phân hệ, bên trong chia theo tầng.** Gói cấp một là một phân hệ `A…I`; bên trong mỗi gói là `controller/ → service/ → repository/` | `ADR-02`, `04` §1.1, §4.1 | `module/a_platform/` … `module/i_assistant/` (§4.1) |
| **N2** | **Vùng dữ liệu đọc được từ đường dẫn.** Thực thể Master DB chỉ nằm dưới `module/a_platform/`; thực thể Tenant DB nằm ở đúng bảy gói khác. Hai `EntityManagerFactory` quét hai tập gói rời nhau | `ADR-01`, `ADR-04`, `03` §3.10.4 | §4.2, bảng §4.11 |
| **N3** | **`api/` là cửa ngang duy nhất giữa các module.** Module khác chỉ gọi lớp trong `api/`; `entity/` và `repository/` không bao giờ nằm trong `api/` | `04` §4.6, `05` §4.1 | `module/*/api/` |
| **N4** | **Tầng nhân không biết nghiệp vụ.** `infra/` (MOD-01), `common/` (MOD-02), `module/g_notify/` (MOD-09) không nhập gói nào của module nghiệp vụ; cần dữ liệu thì đi qua bốn cổng đảo phụ thuộc | `05` §1.2, §3.3 | `infra/port/`, `common/quota/port/`, `common/privacy/port/` |
| **N5** | **Hai nhánh migration không dùng chung tệp nào**, chạy bằng hai cấu hình Flyway riêng | `NFR-34`, `TD-03`, `06` §10.1 | `db/migration/master/`, `db/migration/tenant/` (§5) |
| **N6** | **Điểm mở rộng là thêm tệp, không sửa tệp.** Luật chọn thứ 5, kiểu trường thứ 8, kho véc-tơ thứ hai đều là một tệp hoặc một thư mục mới | `NFR-49`, `NFR-51`, `ADR-13`, `ADR-20` | `assignment/strategy/`, `form-renderer/fields/`, `vectorstore/<adapter>/` |
| **N7** | **Frontend: một feature ↔ một module, một trang ↔ một mã SCR, hai cây tuyến không nối nhau** | `05` §5, `04` §5.1, `OS-04` | `src/features/` (11), `src/routes/` (§7) |
| **N8** | **Ngữ cảnh tenant chỉ được nạp ở ba chỗ đã biết**: `TenantFilter`, bộ trang trí luồng `@Async`, và bộ duyệt tenant của tác vụ nền. Chỗ nào nạp thì chỗ đó xoá | `RR-01`, `04` §8.2, `TD-07` | `infra/filter/`, `infra/context/` |

## 1.2. Hướng phụ thuộc — backend

Đọc theo hàng: gói ở cột trái **được** hay **không được** nhập gói ở hàng tiêu đề.

| Từ \ Tới | `config/` | `infra/` | `common/` | `module/X/api/` | `module/X/` *(ngoài `api/`)* |
|---|---|---|---|---|---|
| `config/` | — | ✅ | ✅ | ✅ | ✅ *(chỉ để khai tên gói quét và đăng ký bộ lọc)* |
| `infra/` *(MOD-01)* | ❌ | — | ✅ | ❌ | ❌ |
| `common/` *(MOD-02)* | ❌ | ❌ | — | ❌ | ❌ |
| `module/g_notify/` *(MOD-09)* | ❌ | `infra/context` để đọc mã tenant | ✅ | ❌ | ❌ |
| `module/Y/` nghiệp vụ | ❌ | `infra/context`, `infra/event`; riêng `a_platform` gọi thêm `infra/provisioning`, `infra/datasource` | ✅ | ✅ **chỉ theo 22 cạnh liền nét của `05` §3.1** | ❌ **tuyệt đối** |

**Bị cấm, không có ngoại lệ:**
- Nhập `entity/`, `repository/`, `service/` của module khác. Module khác nhận DTO trong `api/dto/` (`05` §4.1 quy ước 2).
- `controller/` gọi thẳng `repository/` (`04` §4.1).
- `service/` nhận hoặc trả đối tượng HTTP (`04` §4.1).
- Khai quan hệ JPA giữa một thực thể Master và một thực thể Tenant (§4.11).
- Thêm cạnh làm thành vòng — ví dụ `e_workflow → f_ticket`, `g_notify → c_org` (`05` §3.2).

## 1.3. Hướng phụ thuộc — frontend

Theo hướng một chiều của bulletproof-react *(phần dùng chung → feature → tầng tuyến)*. Luật ESLint `import/no-restricted-paths` trong `eslint.config.js` ép tự động.

| Từ \ Tới | `components/`, `hooks/`, `lib/`, `utils/`, `types/`, `config/`, `locales/` | `features/<khác>/` | `features/<chính nó>/` | `routes/` |
|---|---|---|---|---|
| Phần dùng chung | ✅ | ❌ | — | ❌ |
| `features/<f>/` | ✅ | ❌ **cấm import chéo giữa feature** | ✅ | ❌ |
| `routes/` | ✅ | ✅ *(chỉ import `pages/`)* | — | ✅ |
| `main.tsx`, `App.tsx` | ✅ | ❌ | — | ✅ |

Hai feature cần cùng một thứ thì thứ đó chuyển xuống phần dùng chung, như `components/form-renderer/` dùng cho cả `form-template/` *(xem trước SCR-43)* và `ticket/` *(soạn đơn SCR-52)*.

---

# 2. QUYẾT ĐỊNH TỔ CHỨC REPO

## 2.1. Ba phương án

| Tiêu chí | **(a) Một repo `sflow/`** chứa tài liệu, backend, frontend, hạ tầng | (b) Hai repo backend / frontend | (c) Một repo mã + repo tài liệu riêng |
|---|---|---|---|
| Nhóm 2 người, code chung (`RB-10`, `05` §8.1) | Một nơi rà soát, một danh sách yêu cầu kéo | Hai nơi, mỗi tính năng xuyên tầng là hai yêu cầu kéo phải nhập đồng thời | Như (a) cho mã; tài liệu lệch nhịp |
| CI/CD GitHub Actions (`03` §3.7) | Một bộ workflow, lọc theo đường dẫn thay đổi | Hai bộ workflow; CD phải điều phối ảnh của hai repo | Một bộ workflow |
| Docker Compose một máy ảo (`ADR-10`) | `docker-compose.yml` ở gốc nhìn thấy cả hai thư mục dựng | `docker-compose.yml` phải nằm ở một repo và kéo ảnh của repo kia | Như (a) |
| Caddy cùng origin (`ADR-05`) | `Caddyfile` và bản dựng frontend cùng một kho, ảnh `web` dựng thẳng từ đây | Caddyfile nằm xa bản dựng nó phục vụ | Như (a) |
| Thẻ theo giai đoạn (`ADR-18`, `01` Phụ lục C.2) | **Một thẻ `v0.N` chụp đúng bản trình diễn**: mã hai phía và tài liệu cùng một mốc | Hai thẻ phải gắn tay cho khớp | Hai thẻ |
| Truy vết `FR-xx` trong thông điệp ghi nhận (`05` §6.3) | Một ghi nhận sửa điểm cuối, màn hình và `07` cùng lúc → `git log --grep` ra trọn một yêu cầu | Truy vết vỡ làm hai | Tài liệu tách khỏi lịch sử mã |

## 2.2. Khuyến nghị — đã chốt 07/10/2026

**Phương án (a): một repo duy nhất, và đó chính là repo đang chứa `docs/` hiện nay.** Repo này trở thành `sflow/`; hai thư mục `sflow-backend/`, `sflow-frontend/` và các tệp hạ tầng được thêm vào cạnh `docs/`.

**Hệ quả phải chấp nhận:**

| Hệ quả | Xử lý |
|---|---|
| CI chạy cả hai ngăn xếp ở mọi yêu cầu kéo sẽ chậm | `ci.yml` tách hai việc backend và frontend, mỗi việc chỉ chạy khi đường dẫn tương ứng thay đổi (§8) |
| `.gitignore` phải phủ cả Maven lẫn Node | Một tệp ở gốc (§3); **có dòng `.env` trước lần ghi nhận đầu tiên** (`NFR-15`, `04` §7.7) |
| Ảnh PNG/SVG trong `docs/diagrams/` làm repo nặng hơn | Chấp nhận — 35 sơ đồ, mỗi sơ đồ một tệp SVG và một tệp PNG, đều cần cho báo cáo in |
| Thư mục làm việc trên máy Windows của nhóm đang có dấu tiếng Việt trong đường dẫn | Java trên Windows có thể đọc sai đường dẫn có dấu. **Nhân bản repo vào một đường dẫn chỉ gồm ký tự ASCII**, ví dụ thư mục tên `sflow`. Tên thư mục làm việc không thuộc Git nên không ảnh hưởng ai khác |
| Hai ảnh Docker thay vì một | Ảnh `app` dựng từ `sflow-backend/`, ảnh `web` dựng từ `sflow-frontend/` *(`03` §3.7, §8)* |

---

# 3. CÂY THƯ MỤC GỐC

```text
sflow/
├── README.md                     giới thiệu, thứ tự đọc tài liệu, cách khởi động một lệnh (NFR-37)
├── .gitignore                    .env · target/ · node_modules/ · dist/ · *.local · uploads cục bộ — có .env TRƯỚC ghi nhận đầu
├── .gitattributes                ép xuống dòng LF cho *.sh, *.sql, Caddyfile — máy dev Windows, máy ảo Linux
├── .editorconfig                 UTF-8, thụt lề chung cho Java, TypeScript, YAML, SQL
├── docker-compose.yml            mysql · app · caddy · qdrant (hồ sơ compose "rag", từ GĐ4) — §8
├── docker-compose.dev.yml        ghép thêm khi phát triển: chỉ mysql (+ qdrant) mở cổng ra máy (04 §9.1)
├── .env.example                  khuôn tên biến môi trường, giá trị để trống; .env thật KHÔNG vào Git (NFR-15)
├── Caddyfile                     TLS tự động · phục vụ / tĩnh · chuyển tiếp /api/* · header bảo mật (03 §3.7)
├── .github/                      CI/CD, Dependabot, khuôn yêu cầu kéo — §8
├── docs/                         bộ tài liệu thiết kế 01 → 07, 11, diagram-*, diagrams/
├── scripts/                      kịch bản vận hành: sao lưu tay, diễn tập phục hồi, dựng máy ảo — §8
├── bruno/                        bộ sưu tập API, một thư mục mỗi module (03 §4)
├── perf/                         kịch bản đo tải k6 cho NFR-01, NFR-04, NFR-07 — chạy GĐ3
├── sflow-backend/                ứng dụng Spring Boot — §4, §5, §6
└── sflow-frontend/               ứng dụng React — §7
```

**Vì sao `docker-compose.yml`, `.env.example`, `Caddyfile` nằm ở gốc mà không vào một thư mục `infra/`:** compose lấy thư mục chứa tệp làm thư mục dự án và dựng cả hai ảnh từ hai thư mục con, còn `Caddyfile` được cả ảnh `web` lẫn máy ảo đọc — đúng vị trí `04` §9.3 đã chốt.

---

# 4. CÂY THƯ MỤC BACKEND

**Quy tắc độ sâu.** Khai triển tới cấp tệp: **`module/f_ticket/`** là phân hệ tiêu biểu (§4.6), cùng với những phần prompt bắt buộc — `config/` hai nguồn dữ liệu (§4.2), `infra/` (§4.3), `common/` kèm xử lý ngoại lệ tập trung (§4.4), cụm Strategy `e_workflow/assignment/` (§4.7), bộ kiểm tra dữ liệu động (§4.6), tác vụ nền (§4.10), toàn bộ `i_assistant/` (§4.8). Các module còn lại chỉ ghi tới thư mục con (§4.9).

**Vì sao chọn `f_ticket/` (MOD-08) làm phân hệ tiêu biểu:** đây là module phức tạp nhất. Nó có **17 FR**, **9 bảng**, **46 điểm cuối**, **8 màn hình** và **10 popup**. Mọi tuỳ biến của tenant hội tụ ở đây: nó gọi Strategy phân công của MOD-07, thi hành `validation_rules` của MOD-06, kiểm hạn mức của MOD-02 và phát thông báo qua MOD-09. Nó cũng giữ đủ ba loại khoá — khoá lạc quan trên đơn, khoá bi quan khi sinh mã đơn (`BR-49`), và khoá bi quan khi nhận việc từ hàng đợi chung — và có một tác vụ nền. Hiểu khuôn của `f_ticket/` thì đọc được mười module còn lại.

## 4.1. Toàn cảnh

```text
sflow-backend/
├── pom.xml                              Java 17 · Spring Boot 3.5.x · Surefire (*Test) + Failsafe (*IT) · flyway-mysql
├── Dockerfile                           đa tầng maven:3.9-temurin-17 → temurin:17-jre + mysql-client (TD-22) + rclone · linux/arm64
├── .mvn/ · mvnw · mvnw.cmd              Maven Wrapper — cùng phiên bản Maven trên hai máy và CI
└── src/
    ├── main/
    │   ├── java/com/sflow/
    │   │   ├── SflowApplication.java    lớp khởi động ở gói gốc — mọi gói khác nằm dưới
    │   │   ├── config/                  ─── LẮP RÁP: cấu hình Spring, không chứa nghiệp vụ — §4.2
    │   │   ├── infra/                   ─── MOD-01 TENANCY · không bảng · tầng nhân — §4.3
    │   │   ├── common/                  ─── MOD-02 COMMON · 1 bảng ◄ TENANT DB · tầng nhân — §4.4
    │   │   └── module/
    │   │       ├── a_platform/          ─── MOD-03 · Phân hệ A · ◄ TOÀN BỘ MASTER DB (10 bảng) — §4.9
    │   │       ├── b_auth/              ─── MOD-04 · Phân hệ B · 0 bảng — §4.9
    │   │       ├── c_org/               ─── MOD-05 · Phân hệ C · 10 bảng ◄ TENANT DB — §4.9
    │   │       ├── d_form/              ─── MOD-06 · Phân hệ D · 4 bảng ◄ TENANT DB — §4.9
    │   │       ├── e_workflow/          ─── MOD-07 · Phân hệ E · 3 bảng ◄ TENANT DB · cụm Strategy — §4.7
    │   │       ├── f_ticket/            ─── MOD-08 · Phân hệ F · 9 bảng ◄ TENANT DB · PHÂN HỆ TIÊU BIỂU — §4.6
    │   │       ├── g_notify/            ─── MOD-09 · Phân hệ G · 1 bảng ◄ TENANT DB · tầng nhân — §4.9
    │   │       ├── h_report/            ─── MOD-10 · Phân hệ H · 0 bảng · chỉ đọc — §4.9
    │   │       └── i_assistant/         ─── MOD-11 · Phân hệ I · 3 bảng ◄ TENANT DB · GĐ4 — §4.8
    │   └── resources/                   §5
    └── test/                            §6
```

**Khuôn chung của một module nghiệp vụ** — mọi module dưới `module/` theo khuôn này, trừ ba chỗ khác biệt có lý do: `a_platform/` chia thêm ba gói con (`05` §2 MOD-03); `e_workflow/` có `assignment/`; `i_assistant/` chia theo chặng của luồng RAG.

```text
module/<x>/
├── controller/      @RestController — nhận và trả DTO, @PreAuthorize theo mã quyền, không chứa quy tắc nghiệp vụ
├── service/         nghiệp vụ, @Transactional, kiểm quyền theo dữ liệu — không biết HTTP
├── repository/      Spring Data JPA — không lọc theo tenant (ADR-01)
├── entity/          @Entity của chính module + enum chỉ dùng nội bộ
├── dto/request/     <Động từ><Danh từ>Request
├── dto/response/    <Danh từ>…Response
├── mapper/          thực thể ↔ DTO — thực thể không lọt ra ngoài module
└── api/             ─── CỬA NGANG DUY NHẤT (04 §4.6) — dịch vụ công khai, hiện thực cổng, api/dto/ dùng chung liên module
```

## 4.2. `config/` — hai nguồn dữ liệu và lắp ráp

```text
config/
├── MasterDataSourceConfig.java          nguồn Master CỐ ĐỊNH + EntityManagerFactory "master" + TransactionManager "master"
│                                        quét thực thể và repository: com.sflow.module.a_platform — DUY NHẤT gói này
├── TenantDataSourceConfig.java          TenantRoutingDataSource + EntityManagerFactory "tenant" + TransactionManager "tenant"
│                                        quét đúng 7 gói — bảng §4.11; thêm module có bảng Tenant thì thêm gói ở ĐÚNG tệp này
├── MasterFlywayConfig.java              gắn Flyway tự động của Spring Boot vào nguồn Master: spring.flyway.locations = db/migration/master
├── SecurityConfig.java                  stateless; chuỗi lọc RateLimitFilter → JwtAuthFilter → TenantFilter; tắt CSRF có căn cứ (04 §8.1)
├── MethodSecurityConfig.java            bật @PreAuthorize, nối bộ kiểm quyền của b_auth/authorization/
├── CacheConfig.java                     Caffeine: siêu dữ liệu tenant · tập quyền · bộ đếm tần suất · "kéo một lần" theo (tenant, sub, iat)
├── AsyncConfig.java                     ThreadPoolTaskExecutor có giới hạn + TenantContextTaskDecorator (ADR-12, RR-01)
├── SchedulingConfig.java                bật @Scheduled — bộ định thời trong ứng dụng (CH-12)
├── I18nConfig.java                      MessageSource đọc messages/, LocaleResolver theo Accept-Language (FR-78)
├── OpenApiConfig.java                   springdoc, lược đồ bảo mật bearerAuth cho Swagger UI (03 §3.2)
└── SflowProperties.java                 gom khoá sflow.*: khoá AES, khoá ký JWT, thư mục tệp, sflow.assistant.vector-store …
```

**Vì sao hai `EntityManagerFactory` buộc thực thể phải tách gói.** Tài liệu Spring Boot 3.5 về nhiều `EntityManagerFactory` cho mỗi EMF quét một danh sách gói, và mỗi nhóm repository chỉ ra EMF của mình bằng `entityManagerFactoryRef` (§15 nguồn 3). Nếu thực thể Master và Tenant nằm chung một gói `entity/`, không cách nào chỉ cho mỗi EMF biết lớp nào là của mình. Vì vậy ranh giới Master/Tenant phải là ranh giới gói: MOD-03 sở hữu trọn Master DB (`05` §2 MOD-03), nên cả vùng Master gói gọn trong `module/a_platform/`.

**Hai nhánh Flyway chạy theo hai đường khác nhau** (`06` §10.2):

| Nhánh | Chạy bởi | Khi nào | Location |
|---|---|---|---|
| `master/` | Flyway tự động của Spring Boot, gắn vào nguồn Master qua `MasterFlywayConfig` | Mỗi lần ứng dụng khởi động | `classpath:db/migration/master` |
| `tenant/` | `infra/provisioning/SchemaMigrationService` — Flyway gọi bằng mã, **một đối tượng Flyway cho mỗi CSDL tenant** | Khi khởi tạo tenant (`FR-02`), khi System Admin bấm nâng cấp (`FR-08`), sau phục hồi nếu bản sao cũ hơn (`06` §10.4) | `classpath:db/migration/tenant` |

Hai location **không bao giờ khai chung trong một cấu hình**: Flyway gộp mọi location của một cấu hình thành một tập migration duy nhất (§15 nguồn 10), nên khai chung là trộn hai nhánh. Ứng dụng **không** tự nâng cấp Tenant DB lúc khởi động (`06` §10.2).

## 4.3. `infra/` — MOD-01 Tenancy

```text
infra/                                   MOD-01 · không bảng · chỉ phụ thuộc common/ (05 §2 MOD-01)
├── context/
│   ├── TenantContext.java               ThreadLocal giữ mã tenant; current() cho mọi module đọc
│   ├── TenantResolver.java              ba mức mã thông báo → tên miền con → đường dẫn; có mã thông báo thì KHÔNG tin URL (NFR-50)
│   ├── TenantContextTaskDecorator.java  truyền ngữ cảnh + MDC sang luồng @Async, xoá khi tác vụ xong (04 §8.2)
│   ├── TenantScopedRunner.java          tác vụ nền: duyệt tenant, nạp → chạy → xoá cho từng tenant; lỗi một tenant không chặn tenant khác
│   └── DevContextLeakGuard.java         chỉ hồ sơ dev: ném lỗi nếu ngữ cảnh KHÁC RỖNG ở đầu yêu cầu (04 §9.1)
├── filter/
│   ├── JwtAuthFilter.java               bộ lọc thứ 2: kiểm HS256 qua common/security/JwtCodec, đặt sub + tenant; không tra quyền
│   └── TenantFilter.java                bộ lọc thứ 3: tra tenant qua Caffeine, kiểm trạng thái, set ngữ cảnh + MDC, phát sự kiện
│                                        → finally XOÁ cả TenantContext lẫn MDC (RR-01) · bộ lọc thứ 1 ở common/ratelimit/
├── datasource/
│   ├── TenantRoutingDataSource.java     kế thừa AbstractRoutingDataSource; ghi đè việc chọn đích để lấy bể từ sổ đăng ký
│   ├── TenantDataSourceRegistry.java    ConcurrentMap mã → bể HikariCP; dựng LƯỜI lần gọi đầu; evict(mã) sau phục hồi
│   ├── TenantDataSourceFactory.java     dựng bể: tối đa 3, tối thiểu 0 (RB-06); mật khẩu giải mã qua CryptoService
│   └── IdlePoolEvictionScheduler.java   TÁC VỤ NỀN 1 — mỗi 10 phút đóng bể nhàn rỗi quá 30 phút (NFR-06)
├── provisioning/
│   ├── ProvisioningService.java         provisionDataArea · dropDataArea · restoreDataArea — FR-02, FR-03, FR-09
│   ├── SchemaMigrationService.java      Flyway nhánh tenant/ cho một CSDL: migrate(mã), currentVersion(mã) — FR-08, NFR-35
│   ├── DatabaseNameGuard.java           kiểm mã tenant ^[a-z0-9-]{3,30}$ TRƯỚC khi ghép câu tạo CSDL (04 §8.1)
│   ├── MysqlAdminClient.java            tạo CSDL, tạo tài khoản chỉ có quyền trên đúng CSDL đó, xoá CSDL
│   └── MysqlDumpRunner.java             gọi mysqldump / mysql có sẵn trong ảnh — sao lưu, phục hồi từng tenant (TD-22)
├── isolation/
│   ├── IsolationProbeService.java       SCR-28: tên CSDL đang phục vụ + cố ý đọc định danh tenant khác → không tìm thấy (FR-76)
│   └── IsolationCheckController.java    điểm cuối EP-01-* của SCR-28, cả hai phạm vi
├── health/
│   └── TenantPoolHealthIndicator.java   liệt kê bể tenant đang mở; chi tiết chỉ cho SA (NFR-13, TD-28)
├── event/
│   └── TenantContextEstablished.java    phát ĐỒNG BỘ ngay sau khi TenantFilter nạp ngữ cảnh ──► a_platform/billing/ nghe (BR-88)
└── port/
    ├── TenantRegistryPort.java          cổng đảo phụ thuộc ◄── a_platform/api/ hiện thực (05 §3.3)
    └── TenantConnectionInfo.java        thông số kết nối + trạng thái vòng đời trả qua cổng
```

`infra/` không có `entity/`, `repository/` hay `api/`: nó không có bảng nào, còn danh sách giao diện công khai của nó là bảng *Giao diện công khai* ở `05` §2 MOD-01. Nếu một thư mục `entity/` xuất hiện ở đây thì đó là lỗi.

## 4.4. `common/` — MOD-02 Common và xử lý ngoại lệ tập trung

```text
common/                                  MOD-02 · không phụ thuộc module nào — đáy đồ thị (05 §2 MOD-02)
├── response/
│   ├── ApiResponse.java                 envelope { success, data, meta, error } (04 §6.3, 07 §1.3)
│   ├── PageMeta.java                    page / size / total cho phân trang phía máy chủ (07 §1.5)
│   └── ApiError.java                    code (MSG-*) · message · action · fields[]
├── exception/                           ─── XỬ LÝ NGOẠI LỆ TẬP TRUNG — một điểm duy nhất (NFR-27, 04 §4.5)
│   ├── GlobalExceptionHandler.java      @RestControllerAdvice DUY NHẤT: ngoại lệ → HTTP → mã MSG-* → envelope lỗi
│   ├── MessageCode.java                 101 hằng MSG-*, gom theo 9 nhóm của 02 §15 — khoá nối máy chủ ↔ bản dịch
│   ├── FieldValidationException.java    400 — @Valid hoặc ràng buộc động sai, kèm fields[]
│   ├── ForbiddenException.java          403 — thiếu mã quyền, hoặc có quyền nhưng không phụ trách đơn vị (BR-76)
│   ├── NotFoundException.java           404 — kể cả định danh của tenant khác, không phân biệt với "không tồn tại"
│   ├── ConflictException.java           409 — khoá lạc quan, trạng thái đã đổi (MSG-34)
│   ├── BusinessRuleException.java       422 — BR-87, vòng uỷ quyền, đùn đẩy vòng tròn
│   ├── QuotaExceededException.java      429 — vượt hạn mức gói (FR-74)
│   ├── RateLimitedException.java        429 — MSG-17 kèm Retry-After (07 §1.8)
│   ├── ExternalServiceException.java    503 — MSG-51, 52, 53, 57
│   └── ErrorResponseFactory.java        dựng envelope lỗi; vết lỗi chỉ ghi nhật ký kỹ thuật, KHÔNG BAO GIỜ trả ra ngoài
├── quota/
│   ├── QuotaService.java                check(loại, số thêm) trước mọi thao tác tạo mới — 02 §5.7
│   ├── QuotaType.java                   6 hạn mức gói
│   └── port/
│       ├── PackageLimitPort.java        ◄── a_platform/api/ hiện thực
│       └── QuotaCounterPort.java        ◄── c_org, d_form, f_ticket, i_assistant hiện thực
├── module/
│   ├── ModuleToggleService.java         gói có bật mô-đun không — FR-75
│   └── ModuleCode.java                  mã mô-đun gói dịch vụ
├── audit/                               FR-77 · SCR-38
│   ├── TenantAuditService.java          record(hành động, đối tượng, chi tiết) — CHỈ GHI THÊM (NFR-17)
│   ├── TenantAuditController.java       SCR-38 tra cứu — EP-02-*
│   ├── TenantAuditLogPurgeScheduler.java  TÁC VỤ NỀN 4 (phần tenant) — dọn > 12 tháng, giữ 4 loại dòng bằng chứng (BR-52)
│   ├── entity/TenantAuditLog.java       ◄ TENANT DB — tenant_audit_logs
│   └── repository/TenantAuditLogRepository.java   không có phương thức sửa; xoá chỉ có truy vấn dọn theo mốc thời gian
├── i18n/
│   └── MessageResolver.java             get(mã MSG, ngôn ngữ) — ngôn ngữ của NGƯỜI NHẬN do bên gọi truyền (BR-69)
├── privacy/port/
│   └── PersonalDataContributorPort.java ◄── f_ticket, g_notify, i_assistant hiện thực · c_org gom (FR-79)
├── security/
│   ├── PermissionCacheService.java      get / evict tập quyền — b_auth đọc, c_org xoá ở 6 điểm cuối (ADR-19)
│   ├── PermissionCode.java              38 mã quyền — khớp 01 Phụ lục A và src/config/permissions.ts
│   ├── JwtCodec.java                    ký và kiểm HS256 — b_auth cấp mã, infra/filter kiểm mã (05 §2 MOD-02)
│   ├── CryptoService.java               AES-256-GCM bằng javax.crypto, khoá từ biến môi trường (TD-19)
│   └── PasswordEncoderProvider.java     BCrypt độ mạnh 10 (NFR-16)
├── ratelimit/                           bộ lọc giới hạn tần suất (05 §2 MOD-02, 07 §1.8)
│   ├── RateLimitFilter.java             bộ lọc thứ 1, TRƯỚC JwtAuthFilter: đếm theo (IP, nhóm điểm cuối) trên Caffeine
│   └── RateLimitPolicy.java             4 nhóm ngưỡng của 07 §1.8
└── util/                                tiện ích thuần, không phụ thuộc Spring, không chứa quy tắc nghiệp vụ
```

**Thứ tự chuỗi bộ lọc** khai ở `config/SecurityConfig.java`, ba lớp ở hai gói:

| Thứ tự | Lớp | Gói | Việc |
|---:|---|---|---|
| 1 | `RateLimitFilter` | `common/ratelimit/` | Chặn gọi dồn dập theo địa chỉ IP — trả 429 `MSG-17` (`07` §1.8) |
| 2 | `JwtAuthFilter` | `infra/filter/` | Xác lập danh tính `sub` + `tenant` — phải chạy trước vì `TenantFilter` lấy mã tenant **từ mã thông báo** (`04` §4.3) |
| 3 | `TenantFilter` | `infra/filter/` | Xác lập `TenantContext` + MDC, phát `TenantContextEstablished`, **xoá trong `finally`** |
| sau chuỗi | bộ kiểm `@PreAuthorize` | `module/b_auth/authorization/` | Tra tập quyền trong Tenant DB qua bộ đệm — chỉ chạy được **sau** bước 3, vì trước đó chưa biết CSDL nào (`ADR-19`, `05` §2 MOD-04) |

## 4.5. `module/` — quy tắc chung

Mỗi gói con có **tiền tố là chữ cái phân hệ** (`a_` … `i_`). Nhờ vậy cây thư mục xếp đúng thứ tự `A…I` của `01` §5, và tên gói báo ngay phân hệ. Phân hệ J **không có gói `j_*`**, vì nó là yêu cầu xuyên suốt nằm ở `common/` và `infra/` (`ADR-02`).

## 4.6. Phân hệ tiêu biểu — `module/f_ticket/` (MOD-08), khai triển tới tệp

```text
module/f_ticket/                         MOD-08 · Phân hệ F · FR-43 → FR-58, FR-61 · 9 bảng ◄ TENANT DB · EP-08-* (46)
├── controller/
│   ├── TicketController.java            soạn, gửi, danh sách, chi tiết, thu hồi — SCR-51, 52, 53, 54, 55
│   ├── TicketStepController.java        duyệt, từ chối, yêu cầu hiệu chỉnh, chuyển tiếp, ghi đè — SCR-54-M1 → M5
│   ├── TicketRequestController.java     xin chuyển việc, đề nghị huỷ, quyết định đề nghị — SCR-54-M7, M8, SCR-56
│   ├── DelegationController.java        uỷ quyền phê duyệt — SCR-57
│   ├── AttachmentController.java        tải lên và tải xuống CÓ KIỂM QUYỀN, không phục vụ tĩnh — FR-57, ADR-16
│   └── QueueController.java             hàng đợi việc chung, tự nhận việc có khoá dòng — SCR-58
├── service/
│   ├── TicketDraftService.java          FR-43 — lưu nháp, KHÔNG kiểm ràng buộc
│   ├── TicketSubmitService.java         FR-44, 45, 46 — điều phối UC-F02 trong một giao dịch; quá 7 bước → đẩy Tenant Admin (BR-51)
│   ├── TicketCodeGenerator.java         FR-44 — khoá bi quan dòng code_sequences (BR-49, 02 §5.6)
│   ├── TicketAssignmentContextBuilder.java  gom dữ liệu MOD-08 truyền cho AssignmentEngine: người đã xử lý, uỷ quyền, tải (05 §2 MOD-07)
│   ├── TicketStepProcessService.java    FR-50, 51 — duyệt, từ chối, yêu cầu hiệu chỉnh ≤ 3 lần (RB-09); hoàn tất khi hết bước chưa xử lý
│   ├── TicketForwardService.java        FR-52 — chèn bước, chặn đùn đẩy vòng tròn, kiểm lại trần 7 bước
│   ├── TicketRevisionService.java       FR-53 — tính lại bước chưa xử lý (02 §5.5)
│   ├── TicketReassignService.java       FR-54, 55 — ghi đè người xử lý, xin chuyển việc
│   ├── TicketRecallCancelService.java   FR-47, 58 — thu hồi, đề nghị huỷ, người gửi tự huỷ đơn chờ hiệu chỉnh (NOTI-13)
│   ├── QueueClaimService.java           nhận việc từ hàng đợi chung — khoá dòng ticket_steps (07 EP-08-29)
│   ├── DelegationService.java           FR-56 — chặn chồng lấn và chặn vòng uỷ quyền
│   ├── AttachmentService.java           FR-57 — Tika dò kiểu thật, trần kích thước, tên sinh lại chặn đi ngang thư mục
│   ├── TicketAccessGuard.java           kiểm quyền theo dữ liệu, lớp thứ hai: có quyền VÀ thật sự phụ trách (BR-58, BR-76)
│   └── OverdueStepScheduler.java        TÁC VỤ NỀN 2 — quét ticket_steps; CHỈ cảnh báo, không tự chuyển (FR-61, BR-71)
├── validation/                          ─── BỘ KIỂM TRA DỮ LIỆU ĐỘNG — đọc validation_rules, không dùng annotation (TD-09)
│   ├── DynamicFormValidator.java        điều phối: duyệt trường của ĐÚNG phiên bản mẫu đơn, gom lỗi theo field_key → 400
│   ├── FieldValueParser.java            chuỗi nhập → giá trị theo 7 kiểu FieldType
│   ├── RequiredCheck.java               is_required
│   ├── LengthCheck.java                 min_length / max_length
│   ├── RangeCheck.java                  min_value / max_value
│   ├── PatternCheck.java                custom_pattern — gọi SafePatternMatcher
│   ├── FileCheck.java                   allowed_extensions / max_size_mb trên trường FILE
│   ├── SafePatternMatcher.java          biểu thức do tenant nhập: trần độ dài mẫu và chuỗi, so khớp có thời hạn (RR-11)
│   └── FieldViolation.java              một lỗi = field_key + error_message do tenant khai
├── repository/
│   ├── TicketRepository.java            truy vấn có khoá lạc quan theo cột phiên bản
│   ├── TicketStepRepository.java        có truy vấn khoá dòng cho nhận việc từ hàng đợi
│   ├── TicketFieldValueRepository.java
│   ├── TicketApprovalLogRepository.java CHỈ GHI THÊM — không có phương thức sửa hay xoá (NFR-17)
│   ├── TicketAttachmentRepository.java
│   ├── ApprovalDelegationRepository.java
│   ├── CodeSequenceRepository.java      SELECT … FOR UPDATE khi sinh mã đơn (BR-49)
│   ├── TicketTransferRequestRepository.java
│   └── TicketCancelRequestRepository.java
├── entity/                              ◄ TENANT DB — 9 bảng
│   ├── Ticket.java                      @Version; form_id trỏ thẳng bản ghi phiên bản — KHÔNG có cột số phiên bản mẫu đơn
│   ├── TicketStep.java                  thể hiện của bước; KHÔNG có cờ bước cuối
│   ├── TicketFieldValue.java
│   ├── TicketApprovalLog.java
│   ├── TicketAttachment.java
│   ├── ApprovalDelegation.java
│   ├── CodeSequence.java                bộ đếm theo mẫu đơn và tháng, trần 9999
│   ├── TicketTransferRequest.java       FR-55
│   ├── TicketCancelRequest.java         FR-58 — đơn vẫn PENDING, không có trạng thái "chờ huỷ"
│   ├── TicketStepStatus.java            enum nội bộ
│   ├── StepCreatedFrom.java             enum nội bộ
│   └── ApprovalAction.java              enum nội bộ — 15 giá trị (02 §9.1)
├── dto/
│   ├── request/                         SubmitTicketRequest · ProcessStepRequest · ForwardStepRequest · …
│   └── response/                        TicketDetailResponse · TicketTimelineResponse · …
├── mapper/
│   └── TicketMapper.java                thực thể ↔ DTO
└── api/                                 ─── GIAO DIỆN CÔNG KHAI — đúng 4 dòng ở 05 §2 MOD-08, cộng 1 cổng hạn mức
    ├── TicketQueryService.java          search(...) cho MOD-10 · findByIdForUser(...) đã áp quyền cho MOD-11 (FR-72)
    ├── TicketStatisticsService.java     số liệu cho SCR-29, 59, 60
    ├── TicketPersonalDataContributor.java  hiện thực PersonalDataContributorPort — FR-79
    ├── TicketQuotaCounter.java          hiện thực QuotaCounterPort — số đơn/tháng + dung lượng tệp đính kèm
    └── dto/                             DTO liên module + enum module khác cần đọc: TicketStatus, Priority
```

**Cách đọc.** Trục dọc là `controller/ → service/ → repository/`. `validation/` là bộ máy kiểm ràng buộc động. MOD-06 **khai** ràng buộc, MOD-08 **thi hành** (`05` §2 MOD-06), nên bộ kiểm nằm ở đây và đọc bản ghi `validation_rules` qua `ValidationRuleQueryService` của `d_form/api/`. Mỗi nhóm cột của `validation_rules` có một lớp kiểm riêng. Thêm một loại ràng buộc là thêm một lớp, không sửa `DynamicFormValidator`. `TicketSubmitService` và `TicketRevisionService` gọi bộ kiểm; `TicketDraftService` thì không (`FR-43`).

## 4.7. Cụm Strategy — `module/e_workflow/` (MOD-07), khai triển tới tệp

```text
module/e_workflow/                       MOD-07 · Phân hệ E · FR-36 → FR-42 · 3 bảng ◄ TENANT DB · EP-07-* (20)
├── controller/
│   ├── WorkflowController.java          SCR-45, 46 — vòng đời quy trình, sắp thứ tự bước, xuất bản
│   ├── WorkflowStepController.java      SCR-47 chi tiết bước và phân công hai chiều · SCR-48 điều kiện áp dụng bước
│   └── WorkflowDiagramController.java   SCR-49 — sơ đồ tự sinh, chỉ xem
├── service/
│   ├── WorkflowService.java             FR-36, 37 — bước nối tiếp theo step_order, tối đa 7 (RB-08)
│   ├── StepConditionService.java        FR-38 — field_key / operator / value nối VÀ, HOẶC; không bộ phân tích biểu thức
│   └── StepAssignmentConfigService.java FR-39 — khai hai chiều ở mức bước; KHÔNG mặc định toàn cục, KHÔNG mặc định theo đơn vị (BR-86)
├── condition/
│   └── ConditionEvaluator.java          so điều kiện có cấu trúc với dữ liệu đơn — 8 ConditionOperator (02 §5.1)
├── assignment/                          ─── PHÂN CÔNG HAI CHIỀU — FR-39 · ADR-20 · NFR-49
│   ├── stage/                           ─── BỐN GIAI ĐOẠN BR-44 — NẰM NGOÀI MỌI STRATEGY, chạy đúng thứ tự
│   │   ├── CandidateStage.java          GĐ 1 — gọi đúng một CandidateResolver theo approver_type; bước chuyển tiếp tay trả người đã chỉ định
│   │   ├── DelegationStage.java         GĐ 2 — THAY người đang uỷ quyền đi vắng, rồi loại trùng (02 §5.4)
│   │   ├── ExclusionStage.java          GĐ 3 — loại người khoá hoặc đã xoá, chính người gửi, người đã xử lý đơn
│   │   ├── SelectionStage.java          GĐ 4 — một ứng viên thì trả luôn (BR-43); nhiều hơn mới tra AssignmentStrategyRegistry
│   │   └── FallbackResolver.java        nhóm rỗng → fallback_user, không có thì Tenant Admin + NOTI-12 (BR-46, UC-F02 E4)
│   ├── candidate/                       ─── CHIỀU 1 — 5 CÁCH XÁC ĐỊNH NHÓM ỨNG VIÊN (ApproverType) — tách rời, chạy trước
│   │   ├── CandidateResolver.java       giao diện chung của 5 cách
│   │   ├── CandidateResolverRegistry.java   gom 5 hiện thực theo ApproverType
│   │   ├── DepartmentManagerResolver.java   DEPARTMENT_MANAGER — leo cây đơn vị qua DepartmentQueryService
│   │   ├── RankThresholdResolver.java   RANK_THRESHOLD — qua PositionQueryService
│   │   ├── SpecificUserResolver.java    SPECIFIC_USER
│   │   ├── SpecificRoleResolver.java    SPECIFIC_ROLE — qua RoleQueryService
│   │   └── DepartmentPoolResolver.java  DEPARTMENT_POOL — thành viên bộ phận xử lý
│   └── strategy/                        ─── CHIỀU 2 — 4 LUẬT CHỌN (AssignmentRuleType) — MẪU STRATEGY, MỖI LUẬT MỘT TỆP
│       ├── AssignmentStrategy.java      giao diện: chọn trong nhóm ĐÃ QUA GĐ 1–3; không biết gì về ba giai đoạn trước
│       ├── AssignmentStrategyRegistry.java  Map<AssignmentRuleType, AssignmentStrategy> do Spring gom từ mọi hiện thực
│       ├── RoundRobinStrategy.java      ROUND_ROBIN — khoá dòng workflow_steps, cập nhật last_assigned_user_id (BR-45)
│       ├── LoadBalancingStrategy.java   LOAD_BALANCING — ít bước chưa xong nhất; hoà → MAX(started_at) cũ nhất (06 §1.1)
│       ├── QueueStrategy.java           QUEUE — không giao ai, đưa vào hàng đợi chung SCR-58
│       └── ManualStrategy.java          MANUAL — giao tay
├── repository/
│   ├── WorkflowRepository.java
│   ├── WorkflowStepRepository.java      có truy vấn SELECT … FOR UPDATE cho RoundRobinStrategy
│   └── WorkflowStepConditionRepository.java
├── entity/                              ◄ TENANT DB — 3 bảng
│   ├── Workflow.java                    không đánh phiên bản
│   ├── WorkflowStep.java                approver_type · assignment_rule_type · last_assigned_user_id — KHÔNG cờ bước cuối
│   ├── WorkflowStepCondition.java       field_key / operator / value
│   ├── ApproverType.java                enum 5 giá trị
│   ├── AssignmentRuleType.java          enum 4 giá trị — luật thứ 5 thêm MỘT giá trị ở đây
│   ├── ConditionOperator.java           enum 8 giá trị
│   └── StepType.java · WorkflowStatus.java · LogicOperator.java
├── dto/ · mapper/
└── api/                                 ─── 5 dịch vụ công khai của 05 §2 MOD-07
    ├── WorkflowQueryService.java        MOD-06, MOD-08 lấy định nghĩa quy trình
    ├── StepGenerationService.java       02 §5.1 — sinh danh sách bước khi gửi đơn, dùng ConditionEvaluator
    ├── AssignmentEngine.java            CỬA VÀO DUY NHẤT của phân công: gọi stage/ theo thứ tự 1 → 2 → 3 → 4
    ├── WorkflowValidationService.java   FR-42 — BR-41, BR-87, bước giải ra > 1 ứng viên phải khai luật chọn
    ├── WorkflowDiagramService.java      FR-41 — mô hình sơ đồ cho SCR-49
    └── dto/
        ├── TicketAssignmentContext.java dữ liệu MOD-08 truyền vào: người gửi, người đã xử lý, uỷ quyền hiệu lực, tải hiện tại (05 §2 MOD-07)
        └── AssignmentResult.java        người được giao · vào hàng đợi · dự phòng kèm cảnh báo cấu hình
```

**Ba chỗ cây thể hiện đúng `ADR-20` và `BR-44`:**

1. **Bốn giai đoạn của `BR-44` nằm ở `assignment/stage/`, ngoài `strategy/`.** `AssignmentEngine` gọi `CandidateStage → DelegationStage → ExclusionStage → SelectionStage`. Chỉ `SelectionStage` chạm tới `strategy/`, và chỉ khi nhóm có nhiều hơn một người. Lớp luật chọn không bao giờ thấy người đang uỷ quyền hay người gửi đơn — hai việc đó đã xong trước khi nhóm tới tay nó.
2. **Năm cách xác định nhóm ứng viên nằm ở `assignment/candidate/`**, một thành phần tách rời. `strategy/` không nhập gì từ `candidate/`, và ngược lại.
3. **Bốn luật chọn là bốn tệp riêng**, cùng hiện thực `AssignmentStrategy`.

**Phép đo của `NFR-49` khi thêm luật chọn thứ 5:**

| Thay đổi | Số tệp |
|---|---:|
| Thêm `assignment/strategy/<Tên>Strategy.java` | 1 tệp mới |
| Thêm một giá trị vào `entity/AssignmentRuleType.java` | 1 dòng |
| Thêm `db/migration/tenant/V<n>__…sql` nới ràng buộc `CHECK` (`06` §10.3 quy tắc 4) | 1 tệp mới |
| Thêm nhãn luật vào `locales/{vi,en}/e_workflow.json` (SCR-47) | 2 dòng |
| Thêm ca kiểm thử `algorithm/selection/<Tên>StrategyTest.java` | 1 tệp mới |
| **Sửa 4 tệp luật cũ · `candidate/` · `stage/` · `AssignmentStrategyRegistry`** | **0 dòng** |

## 4.8. Phân hệ I — `module/i_assistant/` (MOD-11), khai triển đầy đủ

```text
module/i_assistant/                      MOD-11 · Phân hệ I · FR-68 → FR-73 · 3 bảng ◄ TENANT DB · EP-11-* (19) · GĐ4
├── controller/
│   ├── KnowledgeDocumentController.java SCR-61, 62 — tải lên, phân quyền, xử lý lại, xoá tài liệu
│   ├── AssistantSettingController.java  SCR-63 — khoá mô hình ngôn ngữ dạng che, thử khoá
│   └── ChatController.java              SCR-64 — phiên hội thoại, câu hỏi, đánh giá câu trả lời
├── knowledge/                           ─── KHO TÀI LIỆU — FR-68, FR-69
│   ├── KnowledgeDocumentService.java    vòng đời tài liệu; xoá tài liệu thì xoá véc-tơ qua VectorStorePort
│   ├── DocumentAccessPolicy.java        phạm vi ALL / DEPARTMENT / ROLE — lọc trước khi gửi đoạn cho mô hình
│   └── KnowledgeFileStore.java          lưu tệp gốc trong cây thư mục của tenant trên volume (ADR-16)
├── ingestion/                           ─── NẠP CHỈ MỤC: bóc tách → chia đoạn → sinh véc-tơ → ghi — chạy @Async
│   ├── IngestionPipeline.java           điều phối 4 chặng; DocStatus UPLOADED → PROCESSING → INDEXED | FAILED
│   ├── TextExtractor.java               Apache Tika — PDF · DOCX · TXT · XLSX; dò kiểu nội dung thật (NFR-19)
│   ├── TextChunker.java                 chia đoạn theo độ dài, có phần chồng lấn giữa hai đoạn liền kề
│   └── KnowledgeIngestionRecovery.java  TÁC VỤ NỀN 8 (phần MOD-11) — lúc khởi động: UPLOADED, PROCESSING → FAILED (ADR-12)
├── vectorstore/                         ─── RANH GIỚI CỔNG / BỘ ĐIỀU HỢP — ADR-13
│   ├── VectorStorePort.java             GIAO DIỆN: ghi đoạn · xoá theo tài liệu · tìm k đoạn gần nhất — luôn trong bộ sưu tập của tenant
│   ├── VectorRecord.java                kiểu trung lập: mã đoạn, mã tài liệu, nội dung, véc-tơ, phạm vi truy cập
│   ├── VectorMatch.java                 kết quả: mã đoạn, điểm tương đồng, trích đoạn
│   ├── TenantCollectionNamer.java       tên bộ sưu tập theo mã tenant hiện tại — knowledge_documents.vector_collection (BR-78)
│   ├── qdrant/                          ─── BỘ ĐIỀU HỢP 1 · mặc định
│   │   ├── QdrantVectorStore.java       hiện thực cổng qua API HTTP của Qdrant, một bộ sưu tập mỗi tenant
│   │   └── QdrantVectorStoreConfig.java chỉ bật khi sflow.assistant.vector-store = qdrant
│   └── mysql/                           ─── BỘ ĐIỀU HỢP 2 · dưới ~10.000 đoạn hoặc RAM căng
│       ├── MysqlVectorStore.java        lưu véc-tơ ngay trong Tenant DB, tính độ tương đồng cô-sin trong Java
│       ├── MysqlVectorStoreConfig.java  chỉ bật khi sflow.assistant.vector-store = mysql
│       ├── entity/KnowledgeChunk.java   ◄ TENANT DB — bảng knowledge_chunks, CHỈ khi chọn phương án này (03 ADR-13)
│       └── repository/KnowledgeChunkRepository.java
├── retrieval/                           ─── TRUY XUẤT
│   ├── RetrievalService.java            câu hỏi → véc-tơ → tìm qua VectorStorePort → lọc bằng DocumentAccessPolicy → k đoạn
│   └── CitationBuilder.java             trích dẫn nguồn ghi vào chat_messages.sources
├── chat/                                ─── HỘI THOẠI — FR-71, FR-73
│   ├── ChatService.java                 danh tính người hỏi LUÔN từ phiên máy chủ (BR-75); không có căn cứ → "không tìm thấy" (UC-I04 E2)
│   ├── ChatSessionService.java          phiên hội thoại của người dùng
│   ├── PromptAssembler.java             ghép câu hỏi + đoạn ĐÃ LỌC QUYỀN + khai báo 4 hàm tra cứu — không gửi cả kho (04 §7.3)
│   └── AnswerFeedbackService.java       FR-73 — HELPFUL / NOT_HELPFUL
├── tools/                               ─── 4 HÀM TRA CỨU CHỈ ĐỌC — FR-72 · không có hàm ghi (BR-77)
│   ├── AssistantTool.java               giao diện một hàm tra cứu
│   ├── ToolRegistry.java                gom 4 hàm khai cho mô hình
│   ├── MyTicketsTool.java               (1) đơn của tôi
│   ├── TicketDetailTool.java            (2) chi tiết một đơn — qua TicketQueryService.findByIdForUser
│   ├── MyPendingTasksTool.java          (3) việc đang chờ tôi xử lý
│   └── DepartmentTicketsTool.java       (4) đơn của đơn vị tôi quản lý — có quyền VÀ thật sự phụ trách (BR-76)
├── llm/                                 ─── MÔ HÌNH NGÔN NGỮ — một lớp, không có giao diện riêng (05 §2 MOD-11)
│   ├── GeminiClient.java                hội thoại có gọi hàm + sinh véc-tơ nhúng; thời hạn chờ ngắn (NFR-22)
│   └── LlmKeyResolver.java              khoá riêng của tenant qua TenantSettingService; khoá nền tảng CHỈ khi tenant không khai
├── settings/
│   └── AssistantSettingService.java     FR-70 — hiển thị dạng che, thử khoá; khoá bị từ chối → MSG-57 + LLM_KEY_INVALID
├── repository/
│   ├── KnowledgeDocumentRepository.java
│   ├── ChatSessionRepository.java
│   └── ChatMessageRepository.java
├── entity/                              ◄ TENANT DB — 3 bảng
│   ├── KnowledgeDocument.java           vector_collection · DocStatus · DocScopeType
│   ├── ChatSession.java
│   └── ChatMessage.java                 sources lưu chuỗi JSON trong TEXT (03 §3.10.3)
├── dto/ · mapper/
└── api/                                 không module nào gọi MOD-11 (lá của đồ thị) — chỉ chứa hiện thực cổng
    ├── AssistantQuotaCounter.java       QuotaCounterPort — lượt gọi trợ lý + dung lượng tài liệu tri thức
    └── AssistantPersonalDataContributor.java   PersonalDataContributorPort — FR-79
```

**Đổi kho véc-tơ thì động tới những gì** (`ADR-13`, chốt ở đầu GĐ4):

| | Qdrant → MySQL | MySQL → Qdrant |
|---|---|---|
| **Khoá cấu hình** | `sflow.assistant.vector-store` = `mysql` trong `.env` | = `qdrant` |
| **Thư mục bộ điều hợp** | `vectorstore/mysql/` *(dựng nếu chưa có)* | `vectorstore/qdrant/` *(dựng nếu chưa có)* |
| **Migration** | Thêm `db/migration/tenant/V<n>__add_knowledge_chunks.sql` — Tenant DB thành 32 bảng, cập nhật `06` (`03` ADR-13) | Không bắt buộc; muốn gỡ bảng cũ thì thêm một migration mới (`06` §10.3) |
| **Compose** | Không bật hồ sơ `rag` → không chạy dịch vụ `qdrant` | Bật hồ sơ `rag`, volume `qdrant-data` |
| **Dữ liệu** | Bấm *xử lý lại* để đánh chỉ mục lại tài liệu đã nạp | Như trên |
| **KHÔNG sửa dòng nào** | `VectorStorePort.java`, `VectorRecord.java`, `VectorMatch.java`, `knowledge/`, `ingestion/`, `retrieval/`, `chat/`, `tools/`, `llm/`, `settings/`, `controller/`, `entity/` *(3 bảng)*, `api/`, toàn bộ `sflow-frontend/` | Như trên |

`ingestion/` và `retrieval/` chỉ biết `VectorStorePort`. Không lớp nào ngoài `vectorstore/qdrant/` và `vectorstore/mysql/` được nhập tên lớp của một bộ điều hợp. Một bộ điều hợp chỉ được bật khi khoá cấu hình chọn nó, nên trong một lần chạy chỉ có đúng một hiện thực của cổng.

**Đổi nhà cung cấp mô hình ngôn ngữ** thì sửa trong `llm/` cộng khoá cấu hình. Lớp này không đứng sau giao diện riêng (`05` §2 MOD-11): nếu chữ ký của `GeminiClient` đổi, nơi gọi ở `chat/` và `ingestion/` phải sửa theo.

## 4.9. Các module còn lại — tới cấp thư mục con

```text
module/a_platform/                       MOD-03 · Phân hệ A · FR-01 → FR-11 · ◄ MASTER DB — 10/10 bảng · EP-03-* (56)
├── tenant/                              FR-02, 03, 08, 09 — vòng đời 7 trạng thái, khởi tạo (gọi infra/provisioning), nâng cấp, sao lưu
│   ├── controller/ · service/ · dto/
│   ├── entity/                          Tenant · TenantSchemaUpgrade · TenantBackup — ◄ MASTER DB
│   ├── repository/
│   ├── DailyBackupScheduler.java        TÁC VỤ NỀN 5 — 02:00 giờ Việt Nam, giữ 7 bản SCHEDULED (06 §10.4)
│   ├── InterruptedJobRecovery.java      TÁC VỤ NỀN 8 (phần Master) — PROVISIONING, RUNNING → lỗi lúc khởi động
│   ├── OffsiteBackupUploader.java       đẩy bản sao lên kho ngoài bằng rclone, ghi offsite_uploaded_at (06 §10.4)
│   └── DevDemoSeeder.java               CHỈ hồ sơ dev, bảng tenants rỗng: dựng 3 vùng dữ liệu rồi nạp db/seed/dev/ (NFR-52)
├── billing/                             FR-01, 04, 05, 06, 07 — gói, hợp đồng, hoá đơn, thanh toán, mức sử dụng
│   ├── controller/ · service/ · dto/
│   ├── entity/                          ServicePackage · TenantSubscription · Invoice · PaymentTransaction · TenantUsage — ◄ MASTER DB
│   ├── repository/
│   ├── vnpay/                           ký HMAC-SHA512, IPN xử lý đúng một lần theo mã giao dịch (BR-10, 04 §7.1)
│   ├── PlatformEventPullService.java    nghe TenantContextEstablished → ghi thông báo hoá đơn qua g_notify/api (BR-88, 02 §5.8)
│   ├── SubscriptionRolloverScheduler.java   TÁC VỤ NỀN 6 — hằng ngày chuyển kỳ hợp đồng tới hạn (07 §7.3)
│   └── UsageSnapshotScheduler.java      TÁC VỤ NỀN 3 — chụp số liệu sử dụng theo kỳ vào tenant_usages (FR-07)
├── ops/                                 FR-10, 11 — nhật ký nền tảng, tài khoản quản trị nền tảng
│   ├── controller/ · service/ · dto/
│   ├── entity/                          SystemAdmin · SystemAuditLog — ◄ MASTER DB
│   ├── repository/
│   ├── SystemAuditLogPurgeScheduler.java    TÁC VỤ NỀN 4 (phần Master) — dọn > 12 tháng, giữ 4 loại dòng bằng chứng
│   └── SystemAdminBootstrap.java        lúc khởi động: tạo SA đầu tiên từ SFLOW_ADMIN_* nếu bảng rỗng (06 §9.1)
└── api/                                 TenantQueryService · ServicePackageQueryService · SystemAdminQueryService · RevenueQueryService
                                         + PlatformTenantRegistry (TenantRegistryPort) · PlatformPackageLimits (PackageLimitPort)

module/b_auth/                           MOD-04 · Phân hệ B · FR-12 → FR-18 · 0 bảng — chỉ chính sách · EP-04-* (21)
├── controller/                          AdminAuthController (SCR-01) · TenantAuthController (SCR-02→04, /api/t/{code}/auth/*) · AccountController (SCR-05, 06)
├── service/                             đăng nhập hai phạm vi · cấp mã 8 giờ chứa sub + tenant, KHÔNG quyền · 5 lần sai khoá 15 phút · đặt lại 30 phút
├── authorization/                       bộ kiểm @PreAuthorize nạp tập quyền qua PermissionCacheService · chặn khi còn phải đổi mật khẩu (MSG-30)
├── dto/
└── api/                                 CurrentUserService · AuthorizationService

module/c_org/                            MOD-05 · Phân hệ C · FR-19 → FR-28, FR-79, FR-80 · 10 bảng ◄ TENANT DB · EP-05-* (41)
├── controller/ · service/ · repository/ · dto/ · mapper/
├── entity/                              OrgLevel · Department · Position · User · Role · Permission · RolePermission · UserRole · PositionRole · TenantSetting
├── importer/                            FR-80 — đọc .xlsx theo luồng: tắt XXE, trần số dòng, trần tỷ lệ giải nén, kiểm hạn mức TRƯỚC khi tạo (ADR-23)
├── privacy/                             FR-79 — xuất và ẩn danh TẠI CHỖ; gom các PersonalDataContributorPort
└── api/                                 UserQueryService · UserCredentialService · PermissionQueryService · DepartmentQueryService
                                         · PositionQueryService · RoleQueryService · TenantSettingService · BrandingQueryService · OrgQuotaCounter

module/d_form/                           MOD-06 · Phân hệ D · FR-29 → FR-35 · 4 bảng ◄ TENANT DB · EP-06-* (19)
├── controller/ · service/ · repository/ · dto/ · mapper/
├── entity/                              FormCategory · FormTemplate (published_form_code sinh, UNIQUE) · FormField · ValidationRule
└── api/                                 FormTemplateQueryService · FormFieldQueryService · ValidationRuleQueryService · FormQuotaCounter
                                         + api/dto/FieldType — 7 giá trị, MOD-08 và MOD-10 cùng đọc

module/g_notify/                         MOD-09 · Phân hệ G · FR-59, FR-60 · 1 bảng ◄ TENANT DB · tầng nhân · EP-09-* (4)
├── controller/                          SCR-07 — danh sách, số chưa đọc, đánh dấu đã đọc
├── service/                             ghi thông báo · gửi thư @Async có thời hạn chờ · dựng mẫu Thymeleaf theo ngôn ngữ BÊN GỌI truyền
│   └── MailRetryScheduler.java          TÁC VỤ NỀN 7 — email_sent = false trong 24 giờ, thử lại tối đa 3 lần (BR-70)
├── entity/                              Notification (ref_code dạng chuỗi — không khoá ngoại xuyên vùng) · NotificationType (13 = NOTI-01→13)
├── repository/
└── api/                                 NotificationService (push, pushIfAbsent) · MailService (sendAsync, resend) · MailTemplate (9 MAIL-*)
                                         · NotificationPersonalDataContributor

module/h_report/                         MOD-10 · Phân hệ H · FR-62 → FR-67 · 0 bảng · chỉ đọc · lá đồ thị · EP-10-* (10)
├── controller/                          SCR-10, 26, 27 (/api/admin) · SCR-29, 59, 60 (/api/t)
├── service/                             cộng dồn khối theo quyền (07 §13.2) · 4 báo cáo · phạm vi dữ liệu BR-58, BR-73, BR-76
├── export/                              ghi tệp bảng tính theo luồng SXSSFWorkbook (FR-67, TD-12)
└── dto/                                 — KHÔNG có entity/, repository/, api/
```

## 4.10. Tám tác vụ nền → lớp → gói

`04` §8.1 liệt kê **tám tác vụ**. Hiện thực bằng **mười lớp**, vì hai tác vụ chạm bảng của hai module khác nhau mà nguyên tắc *ai sở hữu bảng thì người đó quét* (`05` §3.2 vòng 4) không cho một lớp nào đọc bảng của module khác.

| # | Tác vụ (`04` §8.1) | Lớp | Gói | Khi nào | Ngữ cảnh tenant |
|---:|---|---|---|---|---|
| 1 | Thu hồi bể kết nối | `IdlePoolEvictionScheduler` | `infra/datasource/` | Mỗi 10 phút | Không cần — chỉ duyệt sổ đăng ký |
| 2 | Cảnh báo bước quá hạn | `OverdueStepScheduler` | `module/f_ticket/service/` | Định kỳ | `TenantScopedRunner` |
| 3 | Chụp số liệu sử dụng | `UsageSnapshotScheduler` | `module/a_platform/billing/` | Theo kỳ | Ghi Master |
| 4 | Dọn nhật ký quá hạn | `SystemAuditLogPurgeScheduler` · `TenantAuditLogPurgeScheduler` | `module/a_platform/ops/` · `common/audit/` | Hằng tháng (`06` §10.4) | Master · `TenantScopedRunner` |
| 5 | Sao lưu hằng ngày | `DailyBackupScheduler` | `module/a_platform/tenant/` | 02:00 giờ Việt Nam | Gọi `infra/provisioning/MysqlDumpRunner` |
| 6 | Chuyển kỳ hợp đồng tới hạn | `SubscriptionRolloverScheduler` | `module/a_platform/billing/` | Hằng ngày | Master |
| 7 | Gửi lại thư lỗi | `MailRetryScheduler` | `module/g_notify/service/` | Định kỳ, cửa sổ 24 giờ | `TenantScopedRunner` |
| 8 | Lúc khởi động — đánh dấu việc nền dở dang | `InterruptedJobRecovery` · `KnowledgeIngestionRecovery` | `module/a_platform/tenant/` · `module/i_assistant/ingestion/` | Khi ứng dụng sẵn sàng | Master · `TenantScopedRunner` |

**Quy tắc:** tác vụ nền nằm trong module **sở hữu bảng nó quét**, không gom vào một gói `scheduler/` chung. Tác vụ nào đọc dữ liệu tenant **bắt buộc** đi qua `infra/context/TenantScopedRunner`. Luồng định thời không có ngữ cảnh tenant, nên quên bộ duyệt là đọc nhầm CSDL hoặc không đọc được gì (`04` §8.2).

Việc kéo thông báo hoá đơn (`PlatformEventPullService`) **không phải tác vụ nền**: nó chạy trong phiên của tenant ngay sau `TenantFilter` (`ADR-22`, `TD-40`).

## 4.11. Hai vùng dữ liệu — quy tắc tách thực thể

| | **EntityManagerFactory `master`** | **EntityManagerFactory `tenant`** |
|---|---|---|
| Khai ở | `config/MasterDataSourceConfig.java` | `config/TenantDataSourceConfig.java` |
| Nguồn dữ liệu | Bể HikariCP cố định trỏ Master DB | `infra/datasource/TenantRoutingDataSource` |
| **Gói thực thể và repository quét** | `com.sflow.module.a_platform` *(gồm `tenant`, `billing`, `ops`)* | `com.sflow.common.audit` · `com.sflow.module.c_org` · `com.sflow.module.d_form` · `com.sflow.module.e_workflow` · `com.sflow.module.f_ticket` · `com.sflow.module.g_notify` · `com.sflow.module.i_assistant` |
| Số bảng | **10** = 3 (`tenant/`) + 5 (`billing/`) + 2 (`ops/`) | **31** = 1 + 10 + 4 + 3 + 9 + 1 + 3 |
| Bộ quản lý giao dịch | `master` | `tenant` |
| Migration | `db/migration/master/` — tự động lúc khởi động | `db/migration/tenant/` — bằng mã, từng CSDL |

**Sáu quy tắc:**

1. **Thực thể Master chỉ nằm dưới `module/a_platform/**/entity/`. `module/a_platform/` không chứa thực thể Tenant nào.** Nhìn đường dẫn là biết bảng thuộc vùng nào.
2. **Cấm mọi quan hệ JPA xuyên vùng** — không `@ManyToOne`, `@OneToMany`, `@OneToOne`, `@ManyToMany` giữa một thực thể Master và một thực thể Tenant. Liên kết xuyên vùng lưu bằng **mã dạng chuỗi**, ví dụ `notifications.ref_code` giữ số hoá đơn (`03` §3.10.4, `BR-88`, CH-23). Đây là chỗ công cụ sinh thực thể tự động hay làm sai nhất.
3. **Không cột `tenant_id`, không bộ lọc tenant của Hibernate** ở bất kỳ thực thể nào (`ADR-01`, `RB-01`).
4. **`b_auth/`, `h_report/`, `infra/` không có `entity/`.** Thư mục đó xuất hiện ở ba gói này là lỗi cấu trúc.
5. **Thêm một module có bảng Tenant** thì thêm tên gói vào `TenantDataSourceConfig` — đúng một tệp. Thêm bảng Master thì thêm vào một gói con của `a_platform/`, không cần sửa cấu hình.
6. **Một lớp cần cả hai vùng** (như `PlatformEventPullService` đọc hoá đơn ở Master rồi ghi thông báo ở Tenant) dùng repository của vùng mình cho phần đọc và gọi `api/` của module chủ cho phần ghi. Không có giao dịch nào trải hai vùng.

---

# 5. CÂY `src/main/resources`

```text
src/main/resources/
├── application.yml                      cấu hình chung · spring.jpa.hibernate.ddl-auto = validate — Flyway là chủ lược đồ
├── application-dev.yml                  bật DevContextLeakGuard · CORS cho :5173 — chỗ DUY NHẤT cần CORS (04 §9.1)
├── application-prod.yml                 chỉ /actuator/health công khai · tắt các điểm cuối đo lường khác (07 EP-01-06)
├── logback-spring.xml                   mẫu ghi có %X{tenantCode} (NFR-53) · xoay theo kích thước, giữ 7 ngày, trần ~500 MB
├── db/
│   ├── migration/
│   │   ├── master/                      ─── NHÁNH MASTER — chạy MỘT LẦN mỗi lần khởi động · không chung tệp với tenant/
│   │   │   ├── V1__init.sql             10 bảng — 06 §11.1
│   │   │   └── V2__seed_packages.sql    3 gói dịch vụ — 06 §9.3
│   │   └── tenant/                      ─── NHÁNH TENANT — chạy CHO TỪNG CSDL tenant khi khởi tạo và nâng cấp
│   │       ├── V1__init.sql             31 bảng — 06 §11.2
│   │       └── V2__seed_catalog.sql     38 quyền · 3 vai trò mẫu · cấp tổ chức mặc định · 1 dòng tenant_settings — 06 §9.2
│   └── seed/dev/                        KHÔNG phải location Flyway; a_platform/tenant/DevDemoSeeder nạp ở hồ sơ dev
│       ├── master_demo.sql
│       ├── tenant_anphat.sql            3 cấp · gói Cơ bản (06 §9.5)
│       ├── tenant_minhlong.sql          5 cấp · gói Nâng cao
│       └── tenant_daiviet.sql           4 cấp · gói Doanh nghiệp
├── messages/
│   ├── messages_vi.properties           101 MSG-* · 13 nhãn NOTI-* · tiêu đề 9 thư — tiếng Việt
│   └── messages_en.properties           đúng cùng tập khoá — NFR-25 kiểm bằng so hai tập khoá
└── templates/mail/                      9 mẫu MAIL-* × 2 ngôn ngữ = 18 tệp (FR-60, BR-69)
    ├── vi/
    │   ├── mail-01-tenant-activated.html      MAIL-01 · FR-02
    │   ├── mail-02-password-reset.html        MAIL-02 · FR-16
    │   ├── mail-03-step-assigned.html         MAIL-03 · FR-60
    │   ├── mail-04-ticket-approved.html       MAIL-04 · FR-60
    │   ├── mail-05-ticket-rejected.html       MAIL-05 · FR-60
    │   ├── mail-06-revision-requested.html    MAIL-06 · FR-60
    │   ├── mail-07-account-credentials.html   MAIL-07 · FR-23, FR-11
    │   ├── mail-08-invoice-issued.html        MAIL-08 · FR-05
    │   └── mail-09-step-overdue.html          MAIL-09 · FR-61
    └── en/                              9 tệp CÙNG TÊN với vi/
```

**Bốn điều cây này bảo đảm:**
- `db/migration/master/` và `db/migration/tenant/` là hai thư mục anh em, không thư mục nào nằm trong thư mục kia. Hai cấu hình Flyway trỏ hai location khác nhau (§4.2) nên **không tệp nào thuộc cả hai nhánh** (`NFR-34`). Số phiên bản `V<n>` tăng **riêng** cho từng nhánh.
- Không có tệp `R__` nào: mọi thay đổi có số phiên bản để `tenants.schema_version` và SCR-22 so được (`06` §10.1).
- `db/seed/dev/` không nằm dưới `db/migration/`, nên Flyway của môi trường production không bao giờ quét tới.
- Không có `static/` hay `public/` phía backend: bản dựng frontend do Caddy phục vụ (`ADR-05`); tệp đính kèm tải qua API (`ADR-16`).

---

# 6. CÂY `src/test`

Kiểm thử đơn **phản chiếu cây chính**: lớp kiểm thử nằm cùng gói với lớp được kiểm. Năm loại kiểm thử còn lại có **thư mục riêng gọi đúng tên**, vì chúng là bằng chứng trình bày trước Hội đồng chứ không phải kiểm thử của riêng một lớp. Hậu tố tên lớp quyết định ai chạy: `*Test` do Surefire chạy ở `mvn test`, `*IT` do Failsafe chạy ở `mvn verify` — đều là mẫu mặc định của hai plugin (§15 nguồn 12).

```text
src/test/
├── java/com/sflow/
│   ├── support/                         ─── DỮ LIỆU CỐ ĐỊNH VÀ HẠ TẦNG KIỂM THỬ DÙNG CHUNG
│   │   ├── MySqlContainerConfig.java    MỘT container MySQL 8.4 đúng bản sản phẩm cho cả bộ IT (ADR-14) — không H2
│   │   ├── TwoTenantFixture.java        dựng tenant A và B THẬT bằng ProvisioningService trên container đó
│   │   ├── FiveTenantFixture.java       5 tenant cho kiểm thử cô lập sự cố (NFR-24)
│   │   ├── TenantDataBuilder.java       dựng tổ chức, người dùng, mẫu đơn, quy trình theo 01 Phụ lục E, F
│   │   ├── TokenFactory.java            cấp mã thông báo hai phạm vi cho MockMvc
│   │   └── DeadExternalServices.java    thư · cổng thanh toán · mô hình ngôn ngữ đều "không phản hồi" — cho degradation/
│   │
│   ├── algorithm/                       ─── KIỂM THỬ ĐƠN 8 THUẬT TOÁN LÕI (02 §5) — *Test · nơi kiểm thử DÀY nhất (03 §3.6)
│   │   ├── StepGenerationTest.java              §5.1 sinh danh sách bước
│   │   ├── CandidateResolutionTest.java         §5.2 giải nhóm ứng viên + thứ tự 4 giai đoạn BR-44
│   │   ├── selection/                           §5.3 luật chọn — mỗi luật một ca độc lập (ADR-20)
│   │   │   ├── RoundRobinStrategyTest.java
│   │   │   ├── LoadBalancingStrategyTest.java
│   │   │   ├── QueueStrategyTest.java
│   │   │   └── ManualStrategyTest.java
│   │   ├── DelegationTest.java                  §5.4 áp dụng uỷ quyền
│   │   ├── RevisionRecalculationTest.java       §5.5 tính lại sau hiệu chỉnh
│   │   ├── TicketCodeFormatTest.java            §5.6 định dạng mã đơn — tính không trùng ở concurrency/
│   │   ├── QuotaCheckTest.java                  §5.7 kiểm hạn mức gói
│   │   └── PlatformEventPullTest.java           §5.8 sinh thông báo cho sự kiện phạm vi nền tảng
│   │
│   ├── infra/ · common/ · module/       ─── KIỂM THỬ ĐƠN KHÁC — *Test, phản chiếu đúng gói của cây main
│   │                                    ví dụ module/f_ticket/validation/SafePatternMatcherTest.java (ReDoS)
│   │
│   ├── integration/                     ─── KIỂM THỬ TÍCH HỢP — *IT · Testcontainers MySQL thật
│   │   ├── tenancy/                     cấp phát CSDL lúc chạy < 60 giây (NFR-03) · định tuyến hai tenant · nâng cấp từng tenant
│   │   ├── migration/                   nhánh master/ và tenant/ chạy độc lập; ddl-auto validate khớp 41 bảng
│   │   ├── api/                         một lớp MockMvc mỗi module, theo hợp đồng 07 — ví dụ TicketApiIT.java
│   │   └── RestartDurabilityIT.java     20 đơn ở các bước khác nhau, khởi động lại, đối chiếu trước–sau (NFR-23)
│   │
│   ├── isolation/                       ─── BỘ KIỂM THỬ CÔ LẬP — ≥ 10 CA, ĐẠT 100% (NFR-12) — *IT
│   │   ├── TenantContextLeakIT.java     đăng nhập A rồi B TRÊN CÙNG MỘT LUỒNG · ngữ cảnh rỗng ở đầu mỗi yêu cầu
│   │   ├── CrossTenantAccessIT.java     mã thông báo tenant A gọi định danh tenant B → không tìm thấy (07 §1.4)
│   │   ├── PathTenantIgnoredIT.java     mã tenant trên đường dẫn bị bỏ qua khi có mã thông báo (BR-16, EP-01-03)
│   │   ├── AsyncContextPropagationIT.java   luồng @Async và tác vụ nền mang đúng tenant, xoá khi xong (04 §8.2)
│   │   └── PerEntityGroupIsolationIT.java   ≥ 1 ca cho MỖI nhóm: tổ chức · nhân sự · vai trò · mẫu đơn · quy trình
│   │                                        · đơn · tệp · tài liệu · báo cáo · nhật ký (03 §3.6) — ca "tài liệu" từ GĐ4
│   │
│   ├── concurrency/                     ─── KIỂM THỬ ĐỒNG THỜI — *IT · ExecutorService trên MySQL thật
│   │   ├── RoundRobinConcurrencyIT.java N đơn song song vào một bước chia đều → phân bổ đều, không trùng người (BR-45)
│   │   ├── TicketCodeConcurrencyIT.java cùng mẫu cùng tháng gửi đồng thời → mã đơn không trùng (BR-49)
│   │   ├── QueueClaimConcurrencyIT.java hai người cùng nhận một việc ở hàng đợi chung → đúng một người thắng
│   │   └── OptimisticLockIT.java        hai người cùng xử lý một bước → người sau nhận 409 (UC-F06 E3)
│   │
│   ├── faultisolation/                  ─── KIỂM THỬ CÔ LẬP SỰ CỐ — *IT (NFR-24, TD-33)
│   │   ├── BrokenTenantPoolIT.java      5 tenant, khai sai thông số kết nối 1 → 4 tenant còn lại phục vụ bình thường
│   │   └── PartialUpgradeFailureIT.java nâng cấp hàng loạt, một tenant lỗi → các tenant khác vẫn lên phiên bản (BR-06)
│   │
│   └── degradation/                     ─── KIỂM THỬ SUY GIẢM MỀM — *IT (NFR-22, TD-42)
│       └── ExternalServicesDownIT.java  thư + thanh toán + mô hình ngôn ngữ cùng chết → gửi – duyệt – hoàn tất một đơn vẫn xong
│
└── resources/
    ├── application-test.yml             hồ sơ test — chỉ trỏ container Testcontainers, KHÔNG H2
    └── fixtures/
        ├── import/                      tệp .xlsx nhập nhân viên: hợp lệ · vượt trần dòng · zip bomb · có XXE (RR-15)
        ├── upload/                      tệp đổi đuôi, tệp vượt kích thước — kiểm dò kiểu thật (NFR-19)
        └── rag/                         PDF · DOCX · TXT · XLSX mẫu cho ingestion/ (GĐ4)
```

| Loại | Thư mục | Hậu tố | Lệnh Maven | Cần Docker |
|---|---|---|---|---|
| Kiểm thử đơn 8 thuật toán lõi | `algorithm/` | `*Test` | `test` | Không |
| Kiểm thử đơn khác | phản chiếu `infra/`, `common/`, `module/` | `*Test` | `test` | Không |
| Kiểm thử tích hợp | `integration/` | `*IT` | `verify` | Có |
| **Bộ kiểm thử cô lập ≥ 10 ca** | `isolation/` | `*IT` | `verify`; chạy riêng bằng tham số `-Dit.test` trỏ gói `isolation` | Có |
| Kiểm thử đồng thời | `concurrency/` | `*IT` | `verify` | Có |
| Kiểm thử cô lập sự cố | `faultisolation/` | `*IT` | `verify` | Có |
| Kiểm thử suy giảm mềm | `degradation/` | `*IT` | `verify` | Có |

`isolation/` có ít nhất 14 ca: mười ca của `PerEntityGroupIsolationIT` cộng bốn lớp còn lại. Trước GĐ4 chưa có nhóm *tài liệu*, nên bộ còn 13 ca — vẫn trên ngưỡng 10 của `NFR-12`.

Kiểm thử đầu–cuối Playwright nằm ở `sflow-frontend/e2e/` (§7); kịch bản k6 ở `perf/` (§8). Cả hai không chạy ở mỗi yêu cầu kéo (`04` §9.3).

---

# 7. CÂY THƯ MỤC FRONTEND

**Quy tắc độ sâu.** Khai triển tới cấp tệp `features/ticket/` (§7.2). Cùng mức tệp, khai triển đủ những phần prompt bắt buộc: lớp gọi API và bộ chặn, hai cây định tuyến, kho trạng thái phiên, bảng tra kiểu trường, bộ chuyển đổi `validation_rules`, i18n, bố cục, thành phần dùng chung (§7.1). Mười feature còn lại chỉ ghi tới thư mục (§7.3).

## 7.1. Toàn cảnh

```text
sflow-frontend/
├── package.json · package-lock.json     React 18.3.1 · Vite 6 · TypeScript 5 · antd 5 · TanStack Query 5 · Zustand 5 (03 §3.1)
├── index.html
├── vite.config.ts                       bí danh @ → src/ · proxy /api → :8080 CHỈ khi dev (04 §9.1)
├── tsconfig.json · tsconfig.app.json · tsconfig.node.json   strict theo từng bước (ADR-17) · paths @/* phải khớp vite.config.ts
├── eslint.config.js                     import/no-restricted-paths: cấm feature ↔ feature, cấm dùng chung → feature (§1.3)
├── .prettierrc
├── playwright.config.ts                 Chrome · Edge · Firefox + khung 360 px (NFR-30, NFR-32)
├── .env.example                         VITE_API_BASE_URL — chỉ dev; KHÔNG để bí mật trong VITE_* vì lộ ra trình duyệt
├── Dockerfile                           ảnh web: Node 22 dựng → caddy:2 chứa dist/ + Caddyfile (03 §3.7)
├── public/                              favicon, ảnh tĩnh phục vụ nguyên trạng ở /
├── e2e/
│   ├── journeys/                        6–8 hành trình lõi: khởi tạo tenant · đăng nhập và cô lập · dựng mẫu đơn · khai quy trình
│   │                                    · gửi đơn · duyệt và hiệu chỉnh · thanh toán · (hỏi trợ lý — GĐ4)
│   ├── mobile/                          4 màn ở 360 px: danh sách SCR-53 · chi tiết SCR-54 · xử lý SCR-54-M* · soạn SCR-52 (NFR-30)
│   └── fixtures/                        tài khoản demo theo db/seed/dev/
└── src/
    ├── main.tsx                         gắn React, khởi tạo i18n, QueryClientProvider
    ├── App.tsx                          ConfigProvider của antd: colorPrimary theo tenant + locale ghép (FR-27, NFR-25)
    ├── vite-env.d.ts                    kiểu ImportMetaEnv cho VITE_*
    │
    ├── routes/                          ─── HAI CÂY ĐIỀU HƯỚNG KHÔNG NỐI NHAU (04 §5.1, OS-04)
    │   ├── index.tsx                    ghép nhóm công khai + hai cây; KHÔNG có tuyến nào dẫn từ admin sang tenant
    │   ├── publicRoutes.tsx             /login SCR-01 · /t/:tenantCode/login SCR-02 · SCR-03, 04 · /pay/:invoiceNo SCR-19, 20
    │   ├── adminRoutes.tsx              /admin/* — phạm vi nền tảng: SCR-10 → 27, SCR-28
    │   ├── tenantRoutes.tsx             /t/:tenantCode/* — phạm vi tenant: SCR-28 → 49, 51 → 66
    │   ├── sharedRoutes.tsx             SCR-05, 06, 07, 09 — một khai báo, CẢ HAI cây cùng gắn (05 §5)
    │   └── guards/
    │       ├── RequireAuth.tsx          có mã thông báo chưa, đúng phạm vi admin hay tenant chưa
    │       ├── RequireModule.tsx        gói dịch vụ có bật mô-đun không — FR-75
    │       └── RequirePermission.tsx    tập quyền có mã này không — FR-28; chỉ để trải nghiệm, thẩm quyền ở máy chủ (NFR-14)
    │
    ├── features/                        ─── 11 THƯ MỤC = 11 MODULE BACKEND — §7.3, bảng §11.1
    │
    ├── components/                      ─── DÙNG CHUNG THẬT SỰ — không import features/
    │   ├── layout/                      bố cục theo PHẠM VI; menu theo TẬP QUYỀN, không theo tên vai trò (04 §5.2)
    │   │   ├── AdminLayout.tsx          khung phạm vi nền tảng
    │   │   ├── TenantLayout.tsx         SCR-08 khung tenant: chuông thông báo, đổi ngôn ngữ, logo + tên doanh nghiệp, đăng xuất
    │   │   ├── Sidebar.tsx              vẽ cây menu đã lọc
    │   │   ├── menu/
    │   │   │   ├── adminMenu.ts         khai mục menu nền tảng
    │   │   │   ├── tenantMenu.ts        khai mục menu tenant, mỗi mục gắn mã quyền + mã mô-đun
    │   │   │   └── filterMenu.ts        lọc theo tập quyền ∩ mô-đun gói bật (FR-22, FR-75)
    │   │   └── DesktopRecommendedNotice.tsx   màn cấu hình dưới 1280 px hiện khuyến nghị dùng máy tính (NFR-31)
    │   ├── form-renderer/               ─── BIỂU MẪU ĐỘNG (04 §5.6)
    │   │   ├── fieldTypeRegistry.ts     BẢNG TRA field_type → thành phần, 7 dòng — kiểu thứ 8 là thêm MỘT dòng (NFR-51, TD-36)
    │   │   ├── buildRules.ts            validation_rules → mảng rules của antd, sinh LÚC CHẠY (ADR-08)
    │   │   ├── DynamicForm.tsx          kết xuất biểu mẫu từ siêu dữ liệu — SCR-52, 55, xem trước SCR-43
    │   │   ├── DynamicFieldView.tsx     hiển thị chỉ đọc giá trị đã gửi — SCR-54
    │   │   └── fields/
    │   │       ├── TextField.tsx        TEXT
    │   │       ├── TextareaField.tsx    TEXTAREA
    │   │       ├── NumberField.tsx      NUMBER
    │   │       ├── DateField.tsx        DATE
    │   │       ├── SelectField.tsx      SELECT
    │   │       ├── CheckboxField.tsx    CHECKBOX
    │   │       └── FileField.tsx        FILE — allowed_extensions, max_size_mb kiểm ngay ở trường tệp
    │   ├── data-table/
    │   │   ├── ServerTable.tsx          bảng phân trang, sắp xếp, lọc PHÍA MÁY CHỦ (FR-48)
    │   │   └── useTableParams.ts        đồng bộ page/size/sort với địa chỉ trang
    │   └── feedback/
    │       ├── MessageText.tsx          mã MSG-* → chuỗi đã dịch, đủ nguyên nhân + việc cần làm (NFR-27)
    │       ├── ConfirmDialog.tsx        hộp xác nhận thao tác không hoàn tác được (NFR-28)
    │       ├── EmptyState.tsx           mẫu trạng thái rỗng (02 §15.10)
    │       └── ErrorBoundary.tsx        lỗi kết xuất không làm trắng trang
    │
    ├── lib/
    │   ├── api/                         ─── LỚP GỌI API — MỘT thực thể Axios cho cả ứng dụng (04 §5.4)
    │   │   ├── client.ts                thực thể Axios dùng chung
    │   │   ├── requestInterceptor.ts    gắn Authorization: Bearer (khoá sflow.token) + Accept-Language mỗi yêu cầu
    │   │   ├── responseInterceptor.ts   bóc envelope { success, data, meta, error } → màn hình chỉ nhận data
    │   │   ├── errorMapping.ts          HTTP + error.code → MSG-* + hành vi: 401 về SCR-02 · 403/404 SCR-09 · 409 tải lại · 429 theo code
    │   │   ├── envelope.ts              kiểu ApiResponse, PageMeta, ApiError khớp 07 §1.3
    │   │   └── paths.ts                 bốn nhóm tiền tố: /api/admin · /api/t · /api/t/{code}/auth · /api/payment (07 §1.1)
    │   ├── query/
    │   │   ├── queryClient.ts           TanStack Query — làm mới sau ghi; refetchInterval 60 giây cho FR-59 khai ở feature
    │   │   └── queryKeys.ts             quy ước khoá truy vấn theo module
    │   ├── i18n/
    │   │   ├── i18n.ts                  react-i18next: 10 không gian tên, defaultNS = common, nạp gộp vào bản dựng
    │   │   ├── languageSync.ts          đổi ngôn ngữ → lưu vào hồ sơ người dùng (BR-69) + đổi Accept-Language; không đăng nhập lại (NFR-26)
    │   │   └── antdLocale.ts            ghép locale vi_VN / en_US của antd
    │   ├── theme/
    │   │   └── tenantTheme.ts           màu chủ đạo, logo từ tenant_settings → token của antd (FR-27)
    │   └── store/                       ─── KHO TRẠNG THÁI PHIÊN — Zustand, KHÔNG Redux (ADR-07)
    │       ├── sessionStore.ts          người dùng · phạm vi · mã tenant · TẬP QUYỀN từ API · mô-đun bật · ngôn ngữ
    │       ├── uiStore.ts               trạng thái giao diện tạm: tab, popup, bộ lọc chưa áp (04 §5.3)
    │       └── token.ts                 đọc, ghi, xoá localStorage khoá sflow.token (ADR-15)
    │
    ├── config/
    │   ├── env.ts                       đọc VITE_* đúng một chỗ
    │   ├── permissions.ts               38 mã quyền — khớp 01 Phụ lục A và common/security/PermissionCode
    │   └── modules.ts                   mã mô-đun gói dịch vụ (FR-75)
    ├── hooks/                           usePermission.ts · useModuleEnabled.ts · useTenantCode.ts
    ├── utils/                           định dạng ngày giờ (lưu UTC, hiển thị giờ Việt Nam) · tiền VND làm tròn đồng (BR-83)
    ├── types/                           kiểu dùng chung: Page<T>, enum dùng ở nhiều feature (TicketStatus, FieldType)
    └── locales/                         ─── 10 KHÔNG GIAN TÊN = common + 9 phân hệ A…I (TD-41)
        ├── vi/
        │   ├── common.json              nhãn dùng chung · 101 MSG-* · chuỗi của MOD-01 (SCR-28) và MOD-02
        │   ├── a_platform.json          Phân hệ A
        │   ├── b_auth.json              Phân hệ B
        │   ├── c_org.json               Phân hệ C
        │   ├── d_form.json              Phân hệ D
        │   ├── e_workflow.json          Phân hệ E
        │   ├── f_ticket.json            Phân hệ F
        │   ├── g_notify.json            Phân hệ G · 13 NOTI-*, khoá là tên hằng NotificationType
        │   ├── h_report.json            Phân hệ H
        │   └── i_assistant.json         Phân hệ I (GĐ4)
        └── en/                          10 tệp CÙNG TÊN, CÙNG TẬP KHOÁ với vi/ (NFR-25)
```

**Vì sao `MSG-*` nằm trong `common.json`:** 101 mã gom theo 9 *nhóm thông báo* của `02` §15, không theo phân hệ. Mỗi mã dùng lại ở nhiều màn hình, và bộ chặn `errorMapping.ts` ánh xạ chúng ở **một chỗ**. Tệp `common` khoảng 101 mã cộng nhãn chung, dưới mức 300 mục mà tài liệu i18next khuyên tách (§15 nguồn 13).

**Vì sao tệp dịch nằm trong `src/` mà không ở `public/`:** mười không gian tên đều nhỏ. Gộp vào bản dựng thì đổi ngôn ngữ không phải chờ tải mạng — `NFR-26` đòi xong dưới 2 giây.

## 7.2. Feature tiêu biểu — `features/ticket/` (MOD-08), khai triển tới tệp

```text
features/ticket/                         MOD-08 · SCR-51 → 58 · 10 popup · không gian tên f_ticket
├── api/
│   ├── ticketApi.ts                     EP-08-* nhóm đơn: nháp, gửi, danh sách, chi tiết, thu hồi, hiệu chỉnh và gửi lại
│   ├── stepApi.ts                       duyệt · từ chối · yêu cầu hiệu chỉnh · chuyển tiếp · ghi đè · nhận việc từ hàng đợi
│   ├── requestApi.ts                    xin chuyển việc · đề nghị huỷ · quyết định đề nghị
│   ├── delegationApi.ts                 uỷ quyền phê duyệt
│   ├── attachmentApi.ts                 tải lên, tải xuống qua API có kiểm quyền (FR-57)
│   └── ticketQueries.ts                 useQuery / useMutation và khoá truy vấn của feature
├── components/
│   ├── TicketTimeline.tsx               dòng thời gian bằng Steps của antd (FR-49)
│   ├── StepActionBar.tsx                nút hiện theo MÃ QUYỀN + trạng thái bước, không theo tên vai trò
│   ├── TicketFilterBar.tsx              bộ lọc gửi lên máy chủ (FR-48)
│   ├── AttachmentList.tsx
│   ├── ConfigWarningBanner.tsx          cảnh báo đơn quá 7 bước hoặc rơi về dự phòng (BR-51, NOTI-12)
│   └── popups/
│       ├── ApproveStepModal.tsx         SCR-54-M1 duyệt hoặc hoàn tất bước
│       ├── RejectTicketModal.tsx        SCR-54-M2 từ chối đơn
│       ├── RequestRevisionModal.tsx     SCR-54-M3 yêu cầu hiệu chỉnh — trần 3 lần (RB-09)
│       ├── ForwardStepModal.tsx         SCR-54-M4 chuyển tiếp hoặc trình cấp trên
│       ├── ReassignModal.tsx            SCR-54-M5 ghi đè người xử lý
│       ├── RecallTicketModal.tsx        SCR-54-M6 thu hồi đơn
│       ├── CancelRequestModal.tsx       SCR-54-M7 đề nghị huỷ đơn
│       ├── TransferRequestModal.tsx     SCR-54-M8 xin chuyển việc được giao
│       ├── ApproveRequestModal.tsx      SCR-56-M1 chấp thuận đề nghị
│       └── DeclineRequestModal.tsx      SCR-56-M2 từ chối đề nghị kèm lý do
├── hooks/
│   ├── useTicketSubmit.ts
│   ├── useTicketFilters.ts
│   └── useStepAction.ts
├── pages/                               MỘT tệp cho MỘT màn hình, tên gắn mã SCR
│   ├── FormPickerPage.tsx               SCR-51 · 360 px
│   ├── TicketComposePage.tsx            SCR-52 · 360 px — dùng components/form-renderer/DynamicForm
│   ├── TicketListPage.tsx               SCR-53 · 360 px
│   ├── TicketDetailPage.tsx             SCR-54 · 360 px + 8 popup SCR-54-M1 → M8
│   ├── TicketRevisePage.tsx             SCR-55 · 360 px
│   ├── PendingRequestsPage.tsx          SCR-56 + SCR-56-M1, M2
│   ├── DelegationPage.tsx               SCR-57
│   └── SharedQueuePage.tsx              SCR-58
└── types/
    ├── ticket.ts                        bám DTO của 07: TicketDetailResponse, TicketTimelineResponse …
    ├── step.ts
    └── request.ts
```

## 7.3. Mười feature còn lại — tới cấp thư mục

Mỗi feature theo cùng khuôn `api/ · components/ · hooks/ · pages/ · types/` của `05` §5, và chỉ tạo thư mục nào thật sự cần (bulletproof-react).

```text
features/
├── tenancy/          MOD-01 · SCR-28 kiểm chứng cô lập — gắn vào CẢ HAI cây tuyến
├── common/           MOD-02 · SCR-09 trạng thái hệ thống · SCR-38 nhật ký tenant — khung SCR-08 ở components/layout/
├── platform/         MOD-03 · SCR-11 → 25 · SCR-66 (gắn ở tenantRoutes) · popup SCR-12-M1, 15-M1→M3, 16-M1, 17-M1, 23-M1
│   └── pages/ · components/popups/ · api/ · types/
├── auth/             MOD-04 · SCR-01 → 06
├── organization/     MOD-05 · SCR-30 → 37, SCR-65 · popup SCR-31-M1, M2, 35-M1, 36-M1→M5
│   └── components/   sơ đồ tổ chức + xuất ảnh/PDF bằng html2canvas + jsPDF (FR-26)
├── form-template/    MOD-06 · SCR-39 → 44 · popup SCR-40-M1→M3, 42-M1, M2
│   └── components/   trình dựng bố cục kéo thả dnd-kit (FR-31) — xem trước dùng components/form-renderer/
├── workflow/         MOD-07 · SCR-45 → 49 · popup SCR-46-M1
│   └── components/   sắp thứ tự bước dnd-kit (FR-37) · sơ đồ @xyflow/react + dagre CHỈ XEM (FR-41)
├── ticket/           MOD-08 · §7.2
├── notification/     MOD-09 · SCR-07 · đếm chưa đọc hỏi vòng 60 giây (ADR-11)
├── report/           MOD-10 · SCR-10, 26, 27, 29, 59, 60
│   └── components/   biểu đồ Recharts — 2 bảng điều khiển + 4 báo cáo (TD-11)
└── assistant/        MOD-11 · SCR-61 → 64 · GĐ4
```

**Sáu thư viện đồ hoạ nằm ở đâu:** Recharts ở `report/components/`; `@xyflow/react` + `dagre` ở `workflow/components/`; `html2canvas` + `jsPDF` ở `organization/components/`; `dnd-kit` ở `form-template/components/` và `workflow/components/`. Không thư viện nào trong số này nằm ở `components/` dùng chung, vì mỗi cái chỉ phục vụ một feature.

---

# 8. THƯ MỤC HẠ TẦNG VÀ VẬN HÀNH

Các tệp dưới đây không thuộc hai cây mã nhưng mang nội dung quan trọng. Nhóm code chung nên cả nhóm cùng chịu trách nhiệm; sửa chúng vẫn đi qua yêu cầu kéo như sửa mã (`ADR-18`). Sao lưu hằng ngày, đẩy bản sao ra kho ngoài và nạp dữ liệu mẫu đều do **ứng dụng** làm (§4.9); `scripts/` chỉ giữ việc phải chạy khi ứng dụng không chạy.

```text
sflow/
├── docker-compose.yml                   ─── MỘT LỆNH KHỞI ĐỘNG (NFR-37) — 4 dịch vụ, 4 volume bền
│                                        mysql (8.4, mysql-data) · app (ảnh sflow-app, app-uploads) · caddy (ảnh sflow-web, caddy-data)
│                                        · qdrant (hồ sơ compose "rag", qdrant-data — chỉ bật từ GĐ4)
├── docker-compose.dev.yml               ghép thêm khi dev: chỉ mysql (+ qdrant) mở cổng; app chạy từ IDE, frontend chạy Vite
├── .env.example                         tên biến, giá trị trống: khoá ký JWT · khoá AES · SFLOW_ADMIN_* · SMTP · VNPay · Gemini · MySQL · kho sao lưu ngoài
├── Caddyfile                            / → dist/ · /api/* và /actuator/health → app:8080 · CSP, nosniff, Referrer-Policy, HSTS
├── .github/
│   ├── workflows/
│   │   ├── ci.yml                       mỗi yêu cầu kéo — việc backend: biên dịch · *Test · *IT · Dependency-Check · SpotBugs + PMD
│   │   │                                việc frontend: lint · kiểm kiểu · dựng — mỗi việc chỉ chạy khi thư mục của nó đổi
│   │   ├── cd.yml                       nhập main: dựng HAI ảnh linux/arm64 sflow-app, sflow-web → GHCR → SSH: compose pull, up -d
│   │   └── e2e.yml                      chạy tay trước mỗi thẻ: Playwright ba trình duyệt + 360 px, lưu video (04 §9.3)
│   ├── dependabot.yml                   theo dõi Maven · npm · GitHub Actions · ảnh Docker (03 §4)
│   └── pull_request_template.md         ô bắt buộc: mã FR-xx / SCR-xx · đã chạy bộ cô lập chưa (05 §6.3)
├── scripts/                             chạy trên máy ảo hoặc máy dev — KHÔNG thay chức năng sao lưu trong ứng dụng (FR-09)
│   ├── vm-bootstrap.sh                  lần đầu trên máy ảo ARM64: Docker, tường lửa, thư mục volume (03 §3.8.2)
│   ├── backup-tenant.sh                 sao lưu tay một tenant khi ứng dụng không chạy — dự phòng cho RTO ≤ 4 giờ (NFR-21)
│   └── restore-drill.sh                 diễn tập bấm giờ: xoá tenant thử → phục hồi → đối chiếu số bản ghi từng bảng (NFR-40)
├── bruno/                               ─── BỘ SƯU TẬP API — lưu trong kho, rà soát qua yêu cầu kéo (03 §4)
│   ├── <tệp gốc bộ sưu tập>             định dạng OpenCollection YAML — mặc định hiện nay của Bruno
│   ├── environments/                    local · production — chỉ biến KHÔNG bí mật; bí mật để ở tệp cục bộ ngoài Git
│   ├── mod01-tenancy/ … mod11-assistant/   một thư mục mỗi module, mỗi yêu cầu đặt tên theo mã EP-xx-yy (244 điểm cuối)
│   └── flows/                           chuỗi trình diễn: đăng nhập tenant A → gọi định danh tenant B → không tìm thấy
└── perf/                                ─── k6 — chạy trước nghiệm thu GĐ3 trên môi trường chuẩn đo 01 §7.0
    ├── scenarios/                       read-50-users (NFR-01) · write (NFR-07) · list-1000-tickets (NFR-04)
    └── setup/                           dựng 5 tenant · 50 người dùng · 2.000 đơn mỗi tenant
```

**Hai ảnh Docker** (`03` §3.7):

| Ảnh | Dockerfile | Tầng dựng → tầng chạy | Chứa |
|---|---|---|---|
| `sflow-app` | `sflow-backend/Dockerfile` | Maven + Temurin 17 → Temurin 17 JRE | tệp JAR · **`mysql-client`** cho `mysqldump` (`TD-22`) · **`rclone`** đẩy bản sao ra kho ngoài (`06` §10.4) · tuỳ chọn JVM `MaxRAMPercentage=50` |
| `sflow-web` | `sflow-frontend/Dockerfile` | Node 22 dựng Vite → `caddy:2` | `dist/` · `Caddyfile` ở gốc kho *(ngữ cảnh dựng là thư mục gốc)* |

Cả hai dựng cho `linux/arm64`, vì máy ảo đích là Ampere A1 (`03` §3.8.2). CD đẩy cả hai lên GHCR. Trên máy ảo, `docker compose pull` kéo đúng nhãn đã dựng (§10.12).

---

# 9. THỨ NÀY ĐẶT Ở ĐÂU?

| # | Tình huống | Đặt ở đâu | **Không** đặt ở | Căn cứ |
|---:|---|---|---|---|
| 1 | Thêm một màn hình phạm vi tenant | `features/<module>/pages/<Tên>Page.tsx` · khai tuyến ở `routes/tenantRoutes.tsx` bọc `RequireModule`, `RequirePermission` · mục menu ở `components/layout/menu/tenantMenu.ts` · nhãn ở `locales/{vi,en}/<ns>.json` · cấp mã `SCR-67` ở `02` | `components/` · `routes/` *(chỉ khai tuyến, không chứa trang)* | `05` §5, `04` §5.1 |
| 2 | Thêm một màn hình phạm vi nền tảng | Như dòng 1 nhưng `routes/adminRoutes.tsx`, `menu/adminMenu.ts` | Cây tenant | `04` §5.1, `OS-04` |
| 3 | Thêm một popup có logic riêng | `features/<f>/components/popups/<Tên>Modal.tsx`, mã `SCR-xx-Mn` | Hộp xác nhận thuần — dùng `components/feedback/ConfirmDialog.tsx` + `MSG-*`, không cấp mã | `02` §13.3 |
| 4 | Thêm một điểm cuối mới | `module/<x>/controller/` + `service/` + `dto/request`, `dto/response` · đặc tả trước ở `07` · yêu cầu Bruno ở `bruno/modNN-*/` · hàm gọi ở `features/<f>/api/` | `config/` · controller của module khác | `07` §1.13 |
| 5 | Module khác cần gọi chức năng của module X | `module/X/api/<Tên>Service.java`, DTO ở `module/X/api/dto/` | `module/X/service/` gọi thẳng · trả thực thể | `04` §4.6 |
| 6 | Thêm luật chọn người xử lý thứ 5 | `module/e_workflow/assignment/strategy/<Tên>Strategy.java` + 1 giá trị `AssignmentRuleType` + migration tenant nới `CHECK` + nhãn `e_workflow.json` | Sửa 4 tệp luật cũ · `candidate/` · `stage/` — **0 dòng** | `NFR-49`, `ADR-20`, §4.7 |
| 7 | Thêm cách xác định nhóm ứng viên thứ 6 | `module/e_workflow/assignment/candidate/<Tên>Resolver.java` + 1 giá trị `ApproverType` | `strategy/` | `ADR-20` |
| 8 | Thêm kiểu trường thứ 8 | `components/form-renderer/fields/<Tên>Field.tsx` + **1 dòng** `fieldTypeRegistry.ts` · giá trị `d_form/api/dto/FieldType` · nhánh ở `f_ticket/validation/FieldValueParser.java` · migration tenant nới `CHECK` | Chuỗi `if`/`switch` trong `DynamicForm.tsx` | `NFR-51`, `TD-36` |
| 9 | Thêm một loại ràng buộc trường (cột mới ở `validation_rules`) | Migration tenant · `d_form/entity/ValidationRule.java` · lớp kiểm mới ở `f_ticket/validation/` · một nhánh ánh xạ ở `buildRules.ts` | Annotation Bean Validation | `TD-09`, `ADR-08` |
| 10 | Thêm một bảng vào Tenant DB | `db/migration/tenant/V<n>__…sql` · thực thể + repository trong module chủ *(một trong 7 gói §4.11)* · cập nhật `06` · nếu là gói mới thì thêm vào `config/TenantDataSourceConfig.java` | `module/a_platform/` · `db/migration/master/` | `ADR-01`, §4.11 |
| 11 | Thêm một bảng vào Master DB | `db/migration/master/V<n>__…sql` · `module/a_platform/<tenant\|billing\|ops>/entity/`, `repository/` | Bất kỳ module nào khác | `05` §2 MOD-03 |
| 12 | Liên kết sang đối tượng ở vùng dữ liệu kia | Cột mã dạng chuỗi, ví dụ `ref_code` | `@ManyToOne` / khoá ngoại xuyên vùng | `03` §3.10.4, `BR-88` |
| 13 | Thêm một migration | Nhánh của **đúng vùng**, `V<số kế tiếp của nhánh đó>__<mô_tả>.sql`, một tệp một thay đổi cấu trúc | Sửa tệp đã chạy · tệp `R__` · tệp dùng cho cả hai nhánh | `06` §10.1, §10.3, `NFR-34` |
| 14 | Thêm một mã `MSG-*` | Cấp mã ở `02` §15 *(không tái dùng số)* · `common/exception/MessageCode.java` · `messages_vi`, `messages_en.properties` · `locales/{vi,en}/common.json` · nếu cần hành vi mới thì `lib/api/errorMapping.ts` | Chuỗi cứng trong controller | `NFR-27`, `TD-41` |
| 15 | Thêm một mẫu thư | `templates/mail/vi/` và `en/` cùng tên `mail-10-<việc>.html` · hằng ở `g_notify/api/MailTemplate.java` · tiêu đề trong `messages_*` · cấp `MAIL-10` | Một ngôn ngữ duy nhất | `FR-60`, `BR-69` |
| 16 | Thêm một thông báo trong ứng dụng | Giá trị `g_notify/entity/NotificationType.java` · `NOTI-14` · nhãn `g_notify.json` theo tên hằng · migration tenant nới `CHECK` | Đặt khoá dịch tự do | `TD-41` |
| 17 | Thêm một tác vụ nền | `<Việc>Scheduler.java` trong **module sở hữu bảng nó quét** · cần dữ liệu tenant thì bọc bằng `infra/context/TenantScopedRunner` · ghi vào bảng tác vụ `04` §8.1 | Gói `scheduler/` chung · `config/` | `05` §3.2 vòng 4, §4.10 |
| 18 | Thêm một việc `@Async` | Module chủ; dùng bộ thực thi đã có ở `config/AsyncConfig.java` | Tự tạo bộ thực thi riêng không có bộ trang trí ngữ cảnh | `RR-01` |
| 19 | Thêm một quyền mới | `01` Phụ lục A · migration tenant seed quyền và gán cho vai trò hệ thống · `common/security/PermissionCode.java` · `src/config/permissions.ts` · `@PreAuthorize` ở điểm cuối dùng nó | Màn hình cho tenant tự tạo quyền | `RB-11`, `ADR-19` |
| 20 | Thêm một mô-đun bật/tắt theo gói | `common/module/ModuleCode.java` · `src/config/modules.ts` · seed `service_packages` nhánh master | Kiểm theo tên gói dịch vụ | `FR-75` |
| 21 | Thêm một định dạng tài liệu cho trợ lý | `module/i_assistant/ingestion/TextExtractor.java` *(danh sách kiểu Tika)* + danh sách đuôi cho phép ở `knowledge/` | `retrieval/`, `chat/`, `vectorstore/` | `TD-27`, `FR-68` |
| 22 | Đổi nhà cung cấp mô hình ngôn ngữ | `module/i_assistant/llm/` + khoá cấu hình + `.env.example` | Rải lời gọi HTTP ra `chat/`, `tools/` | Quyết định 07/10/2026, §4.8 |
| 23 | Đổi kho véc-tơ | Khoá `sflow.assistant.vector-store` · `module/i_assistant/vectorstore/<qdrant\|mysql>/` · hồ sơ compose `rag` | Mọi gói khác của `i_assistant/` | `ADR-13`, bảng §4.8 |
| 24 | Thêm một hàm tra cứu cho trợ lý | `module/i_assistant/tools/<Tên>Tool.java` — chỉ đọc, gọi `f_ticket/api/` đã áp quyền | Hàm ghi · truy vấn thẳng `tickets` | `BR-77`, `FR-72` |
| 25 | Thêm một ca kiểm thử cô lập | `src/test/java/com/sflow/isolation/<Tên>IT.java`, dựng dữ liệu bằng `support/TwoTenantFixture` | `integration/` · hậu tố `*Test` | `NFR-12`, §6 |
| 26 | Thêm kiểm thử đơn cho thuật toán lõi | `src/test/java/com/sflow/algorithm/` *(luật chọn ở `algorithm/selection/`)* | Kiểm thử có Testcontainers | `03` §3.6 |
| 27 | Thêm một ngôn ngữ giao diện thứ ba | `locales/<lng>/` 10 tệp · `messages_<lng>.properties` · `templates/mail/<lng>/` 9 tệp · `lib/i18n/antdLocale.ts` | Dịch nội dung do tenant nhập | `RB-12`, `OS-09` — chỉ làm khi mở lại `RB-12` |
| 28 | Thêm một chuỗi giao diện | `locales/{vi,en}/<ns của module>.json`; dùng ở từ 2 module trở lên thì đưa vào `common.json` | Chuỗi cứng trong JSX | `NFR-25` |
| 29 | Thêm một enum mà module khác cũng đọc | `module/<chủ>/api/dto/` | `common/` *(không chứa nghiệp vụ)* · `entity/` | `05` §2 MOD-02 |
| 30 | Thêm tiện ích kỹ thuật không phụ thuộc nghiệp vụ | `common/util/` · `src/utils/` | `module/<x>/` | `05` §2 MOD-02 |
| 31 | Thêm thành phần React | Dùng ở từ 2 feature trở lên → `src/components/` · dùng ở 1 → `features/<f>/components/` | Import chéo giữa feature | §1.3 |
| 32 | Thêm hook | Dùng chung → `src/hooks/` · của feature → `features/<f>/hooks/` | — | bulletproof-react |
| 33 | Thêm trạng thái phía client | Phiên và giao diện tạm → `lib/store/` · dữ liệu máy chủ → TanStack Query ở `features/<f>/api/` | Chép dữ liệu máy chủ vào Zustand | `ADR-07` |
| 34 | Thêm biến môi trường | `.env.example` *(giá trị trống)* · backend đọc qua `config/SflowProperties.java` · frontend `src/config/env.ts` nếu là `VITE_*` không bí mật · CI dùng GitHub Secrets | Giá trị thật trong kho mã | `NFR-15` |
| 35 | Thêm header bảo mật HTTP | `Caddyfile` | Bộ lọc Spring | `03` §3.7 |
| 36 | Thêm một tích hợp ngoài | Gói con trong module dùng nó, như `a_platform/billing/vnpay/` · thời hạn chờ ngắn, lỗi không lan vào giao dịch | `common/` | `NFR-22`, `TD-42` |
| 37 | Thêm hành trình đầu–cuối | `sflow-frontend/e2e/journeys/` · màn 360 px ở `e2e/mobile/` | Chạy mỗi yêu cầu kéo | `04` §9.3 |
| 38 | Thêm yêu cầu Bruno | `bruno/modNN-<module>/`, tên theo mã `EP-xx-yy` | Bộ sưu tập trên đám mây | `03` §4 |
| 39 | Thêm kịch bản đo tải | `perf/scenarios/` | `sflow-backend/` | `03` §3.6 |
| 40 | Thêm dịch vụ chạy kèm | `docker-compose.yml` + volume bền; chỉ dùng ở một giai đoạn thì đặt sau một hồ sơ compose | Chạy tay ngoài compose | `NFR-37` |
| 41 | Thêm dữ liệu mẫu cho tenant demo | `db/seed/dev/*.sql` — `a_platform/tenant/DevDemoSeeder` nạp lúc khởi động hồ sơ dev | `db/migration/tenant/` *(nhánh tenant không chứa dữ liệu của một doanh nghiệp cụ thể)* | `06` §10.3 quy tắc 5, `NFR-52` |
| 42 | Thêm cổng đảo phụ thuộc thứ năm | **Không thêm** — `05` §3.3 chốt đúng bốn cổng; phải mở lại quyết định ở `05` trước | — | `05` §3.3 |

---

# 10. QUY ƯỚC ĐẶT TÊN

Kế thừa `05` §6, `06` §3.1, `ADR-18`; bảng dưới mở rộng cho những chỗ cây thư mục này thêm vào.

## 10.1. Gói Java

| Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|
| Gốc `com.sflow`; module nghiệp vụ dưới `module.` với tiền tố chữ phân hệ | `com.sflow.module.f_ticket.validation` | `com.sflow.ticket.validation` |
| Gói con viết thường, một từ, số ít | `assignment.strategy` | `assignment.Strategies` |
| Thực thể nằm ở `entity/` của module chủ | `module.e_workflow.entity.WorkflowStep` | `com.sflow.entity.WorkflowStep` |

## 10.2. Lớp theo vai trò

| Vai trò | Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|---|
| Controller | `<Danh từ>Controller` | `TicketStepController` | `TicketStepApi`, `StepCtrl` |
| Service nội bộ | `<Danh từ hoặc việc>Service` | `TicketRevisionService` | `TicketRevisionManager` |
| Dịch vụ công khai | `<Danh từ>QueryService`, `…Service`, `…Engine` trong `api/` | `api/TicketQueryService` | `service/TicketQueryServiceImpl` gọi từ module khác |
| Repository | `<Thực thể>Repository` | `TicketStepRepository` | `TicketStepDao` |
| Entity | tên bảng **về số ít**, viết hoa đầu từ | `ticket_steps` ↔ `TicketStep` | `TicketSteps`, `TicketStepEntity` |
| DTO | `<Động từ><Danh từ>Request` · `<Danh từ>…Response` | `SubmitTicketRequest`, `TicketDetailResponse` | `TicketDTO` |
| Mapper | `<Thực thể>Mapper` | `TicketMapper` | `TicketConverterUtil` |
| Strategy luật chọn | `<Luật>Strategy` | `LoadBalancingStrategy` | `Strategy2`, `LbAssign` |
| Bộ giải nhóm ứng viên | `<Cách>Resolver` | `RankThresholdResolver` | `RankStrategy` *(nhầm sang chiều 2)* |
| Giai đoạn `BR-44` | `<Việc>Stage` | `DelegationStage` | `Step2Handler` |
| Filter | `<Việc>Filter` | `TenantFilter` | `TenantInterceptor` |
| Config | `<Chủ đề>Config` | `TenantDataSourceConfig` | `TenantConfiguration2` |
| Exception | `<Tình huống>Exception`, một lớp một mã HTTP | `ConflictException` | `LoiVuotHanMuc`, `MyException` |
| Tác vụ định kỳ | `<Việc>Scheduler` | `MailRetryScheduler` | `MailJob`, `Cron1` |
| Tác vụ lúc khởi động | `<Việc>Recovery` hoặc `<Việc>Bootstrap` | `InterruptedJobRecovery` | `StartupRunner` |
| Cổng | `<Vai trò>Port` | `QuotaCounterPort` | `IQuotaCounter` |
| Hiện thực cổng | `<Module><Vai trò>` trong `api/` | `TicketQuotaCounter` | `QuotaCounterPortImpl` |
| Bộ điều hợp kho véc-tơ | `<Công nghệ>VectorStore` | `QdrantVectorStore` | `VectorStoreImpl` |
| Sự kiện | cụm danh từ ở dạng đã xảy ra | `TenantContextEstablished` | `TenantEvent` |
| Kiểm tra ràng buộc động | `<Nhóm cột>Check` | `LengthCheck` | `Validator3` |

## 10.3. Tệp migration

| Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|
| `V<số>__<mô_tả_ngắn>.sql`, số tăng **riêng** cho mỗi nhánh | `tenant/V3__add_knowledge_chunks.sql` | `V3_add.sql` *(một gạch dưới)* |
| Đặt đúng nhánh của vùng chứa bảng | `master/V3__add_invoice_note.sql` | `tenant/V3__add_invoice_note.sql` *(`invoices` ở Master)* |
| Một tệp một thay đổi cấu trúc | `V4__add_users_avatar.sql` | `V4__many_changes.sql` |
| Không migration lặp lại | — | `R__views.sql` |

## 10.4. Thư mục và tệp frontend

| Hạng mục | Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|---|
| Thư mục feature | chữ thường gạch ngang, tên module | `features/form-template/` | `features/FormTemplate/`, `features/d_form/` |
| Tệp thành phần | PascalCase, trùng tên thành phần | `TicketTimeline.tsx` | `ticket-timeline.tsx` |
| Tệp trang | hậu tố `Page`, một tệp một mã SCR | `TicketComposePage.tsx` | `Page52.tsx` |
| Tệp popup | hậu tố `Modal`, ghi mã `SCR-xx-Mn` ở chú thích đầu tệp | `ForwardStepModal.tsx` | `Popup4.tsx` |
| Tệp không phải thành phần | camelCase | `fieldTypeRegistry.ts` | `FieldTypeRegistry.ts` |
| Tệp gọi API | `<danh từ>Api.ts` | `stepApi.ts` | `api2.ts` |
| Tệp khai truy vấn | `<feature>Queries.ts` | `ticketQueries.ts` | `hooksQuery.ts` |
| Tệp tuyến | `<phạm vi>Routes.tsx` | `tenantRoutes.tsx` | `routes2.tsx` |
| Trường động | `<Kiểu>Field.tsx`, khớp giá trị `FieldType` | `CheckboxField.tsx` | `Cb.tsx` |

## 10.5. Thành phần React

| Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|
| Danh từ PascalCase, xuất có tên | `StepActionBar` | `stepActionBar`, xuất mặc định vô danh |
| Điều kiện hiển thị theo **mã quyền** | hiện khi tập quyền có `TICKET_APPROVE` | hiện khi tên vai trò là "Trưởng phòng" |

## 10.6. Hook

| Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|
| Tiền tố `use`, camelCase, một hook một tệp | `useStepAction.ts` | `stepActionHook.ts` |

## 10.7. Kho trạng thái

| Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|
| Hậu tố `Store`, Zustand, nằm ở `lib/store/` | `sessionStore.ts` | `reducers/session.ts`, `redux/` |
| Không chứa dữ liệu máy chủ | `sessionStore` giữ tập quyền nhận từ API | `ticketStore` chép danh sách đơn |

## 10.8. Khoá dịch

| Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|
| `<không gian tên>:<màn>.<thành phần>` | `f_ticket:compose.submitButton` | `submitBtn` |
| Mã thông báo dùng chính mã | `common:msg.MSG-34` | `common:conflictError` |
| Thông báo trong ứng dụng dùng tên hằng `NotificationType` | `g_notify:noti.TICKET_ASSIGNED` | `g_notify:noti.assigned1` |
| Không gian tên = `common` + 9 phân hệ | `locales/vi/e_workflow.json` | một tệp `vi.json` khổng lồ |

## 10.9. Tệp kiểm thử

| Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|
| Kiểm thử đơn: `<Lớp>Test.java`, cùng gói với lớp được kiểm | `module/f_ticket/validation/RangeCheckTest.java` | `RangeCheckTests2.java` |
| Kiểm thử tích hợp: `<Chủ đề>IT.java` | `CrossTenantAccessIT.java` | `CrossTenantAccessTest.java` *(Surefire chạy nhầm khi không có Docker)* |
| Đầu–cuối: `<hành trình>.spec.ts` | `submit-ticket.spec.ts` | `test1.spec.ts` |

## 10.10. Nhánh Git và thông điệp ghi nhận

| Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|
| `feat/`, `fix/`, `docs/`, `chore/` + mã module + mô tả gạch ngang, ngắn ngày | `feat/mod07-load-balancing-strategy` | `phong-dev`, `develop` |
| Conventional Commits, phạm vi là mã module, kèm `FR-xx` hoặc `SCR-xx` | `feat(mod08): khoá dòng khi nhận việc — SCR-58` | `update code` |

## 10.11. Tài nguyên và cấu hình

| Hạng mục | Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|---|
| Mẫu thư | `mail-<2 số>-<việc>.html`, cùng tên ở `vi/` và `en/` | `mail-08-invoice-issued.html` | `invoice_vi.html` |
| Biến môi trường | chữ hoa, tiền tố `SFLOW_` cho biến riêng của hệ thống | `SFLOW_ADMIN_USERNAME` | `adminUser` |
| Khoá cấu hình | tiền tố `sflow.`, kebab-case | `sflow.assistant.vector-store` | `vectorStoreType` |
| Kịch bản vận hành | kebab-case `.sh` | `restore-drill.sh` | `RestoreDrill.sh` |
| Thư mục Bruno | `mod<2 số>-<module>` | `mod08-ticket/` | `Ticket API/` |

## 10.12. Nhãn ảnh Docker

| Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|
| `ghcr.io/<chủ kho>/sflow-app` và `…/sflow-web` | `ghcr.io/<chủ kho>/sflow-web` | `sflow-frontend-image` |
| Mỗi lần nhập `main`: nhãn `sha-<7 ký tự ghi nhận>` | `sflow-app:sha-3f9c2ab` | `sflow-app:new` |
| Mỗi thẻ giai đoạn: nhãn trùng thẻ Git `v0.<số giai đoạn>` | `sflow-app:v0.2` | `sflow-app:final` |
| Compose production trỏ nhãn cụ thể để quay lại được | `sflow-app:v0.3` | `sflow-app:latest` |

---

# 11. ÁNH XẠ CẤU TRÚC ↔ TÀI LIỆU THIẾT KẾ

## 11.1. Module ↔ gói backend ↔ feature frontend

Số liệu đếm lại từ `05` §2, §7 *(FR, SCR, popup, bảng)* và `07` §2 *(điểm cuối)*.

| Module | Phân hệ | Gói backend | Feature frontend | Không gian tên i18n | FR | SCR | Popup | Bảng | Vùng | Điểm cuối | Bruno |
|---|---|---|---|---|---:|---:|---:|---:|---|---:|---|
| **MOD-01** Tenancy | J (`FR-76`) | `infra/` | `tenancy/` | `common` | 1 | 1 | 0 | 0 | — | 6 | `mod01-tenancy/` |
| **MOD-02** Common | J (`FR-74, 75, 77, 78`) | `common/` | `common/` | `common` | 4 | 3 | 0 | 1 | Tenant | 2 | `mod02-common/` |
| **MOD-03** Platform | A | `module/a_platform/` | `platform/` | `a_platform` | 11 | 16 | 7 | 10 | **Master** | 56 | `mod03-platform/` |
| **MOD-04** Auth | B | `module/b_auth/` | `auth/` | `b_auth` | 7 | 6 | 0 | 0 | — | 21 | `mod04-auth/` |
| **MOD-05** Organization | C | `module/c_org/` | `organization/` | `c_org` | 12 | 9 | 8 | 10 | Tenant | 41 | `mod05-organization/` |
| **MOD-06** FormTemplate | D | `module/d_form/` | `form-template/` | `d_form` | 7 | 6 | 5 | 4 | Tenant | 19 | `mod06-form-template/` |
| **MOD-07** Workflow | E | `module/e_workflow/` | `workflow/` | `e_workflow` | 7 | 5 | 1 | 3 | Tenant | 20 | `mod07-workflow/` |
| **MOD-08** Ticket | F (+ `FR-61` của G) | `module/f_ticket/` | `ticket/` | `f_ticket` | 17 | 8 | 10 | 9 | Tenant | 46 | `mod08-ticket/` |
| **MOD-09** Notification | G | `module/g_notify/` | `notification/` | `g_notify` | 2 | 1 | 0 | 1 | Tenant | 4 | `mod09-notification/` |
| **MOD-10** Report | H | `module/h_report/` | `report/` | `h_report` | 6 | 6 | 0 | 0 | — | 10 | `mod10-report/` |
| **MOD-11** Assistant | I | `module/i_assistant/` | `assistant/` | `i_assistant` | 6 | 4 | 0 | 3 | Tenant | 19 | `mod11-assistant/` |
| **Tổng** | | **11** | **11** | **10** | **80** | **65** | **31** | **41** | 10 + 31 | **244** | **11** |

Phép kiểm cộng lại: FR 1+4+11+7+12+7+7+17+2+6+6 = **80** · SCR 1+3+16+6+9+6+5+8+1+6+4 = **65** · popup 7+8+5+1+10 = **31** · bảng 1+10+10+4+3+9+1+3 = **41** (Master 10, Tenant 31) · điểm cuối 6+2+56+21+41+19+20+46+4+10+19 = **244**.

**Ánh xạ một–một kiểm được bằng mắt:** mỗi hàng có đúng một gói backend và đúng một feature frontend; không gói hay feature nào xuất hiện ở hai hàng. Có hai chỗ lệch cố ý:
- Không gian tên i18n là 10, không phải 11. MOD-01 và MOD-02 cùng dùng `common`, vì `TD-41` chia theo phân hệ `A…I` + `common`, mà phân hệ J không có không gian tên riêng.
- Khung `SCR-08` của MOD-02 nằm ở `components/layout/TenantLayout.tsx` chứ không ở `features/common/pages/`, vì cây tuyến dùng nó làm khung bọc mọi trang tenant (§7.1). Theo ma trận nó vẫn tính cho MOD-02.

## 11.2. Phân hệ yêu cầu ↔ gói

| Phân hệ (`01` §5) | FR | Gói |
|---|---|---|
| A — Quản trị nền tảng | `FR-01` → `FR-11` | `module/a_platform/` |
| B — Xác thực và tài khoản | `FR-12` → `FR-18` | `module/b_auth/` |
| C — Cơ cấu tổ chức và phân quyền | `FR-19` → `FR-28`, `FR-79`, `FR-80` | `module/c_org/` *(`importer/` cho `FR-80`, `privacy/` cho `FR-79`)* |
| D — Mẫu đơn động | `FR-29` → `FR-35` | `module/d_form/` |
| E — Quy trình và phân công | `FR-36` → `FR-42` | `module/e_workflow/` |
| F — Đơn từ và xử lý | `FR-43` → `FR-58` | `module/f_ticket/` |
| G — Thông báo | `FR-59`, `FR-60` · `FR-61` | `module/g_notify/` · `FR-61` ở `module/f_ticket/service/OverdueStepScheduler` (`05` §3.2 vòng 4) |
| H — Báo cáo và thống kê | `FR-62` → `FR-67` | `module/h_report/` |
| I — Trợ lý ảo | `FR-68` → `FR-73` | `module/i_assistant/` |
| J — Yêu cầu xuyên suốt | `FR-74`, `FR-75`, `FR-77`, `FR-78` · `FR-76` | `common/quota/`, `common/module/`, `common/audit/`, `common/i18n/` · `infra/isolation/` (`ADR-02`) |

## 11.3. Tầng kiến trúc (`04`) ↔ thư mục

| Tầng | Nguồn | Thư mục |
|---|---|---|
| Lọc | `04` §4.1, §4.3 | `common/ratelimit/` · `infra/filter/` · thứ tự khai ở `config/SecurityConfig.java` |
| Điều khiển | `04` §4.1 | `module/*/controller/` · `common/exception/GlobalExceptionHandler.java` |
| Nghiệp vụ | `04` §4.1 | `module/*/service/` · `e_workflow/assignment/`, `e_workflow/condition/` · `f_ticket/validation/` · `i_assistant/ingestion|retrieval|chat|tools/` |
| Trục ngang | `04` §4.6 | `module/*/api/` · `infra/port/` · `common/quota/port/` · `common/privacy/port/` |
| Truy cập dữ liệu | `04` §4.1 | `module/*/repository/`, `module/*/entity/` · hai EMF ở `config/` |
| Hạ tầng cô lập | `04` §4.1, §4.4 | `infra/datasource/` · `infra/provisioning/` · `infra/context/` |
| Kiểm chứng cô lập | `04` §4.7 | `infra/isolation/` · `infra/health/` · `src/test/…/isolation/` |
| Định tuyến frontend | `04` §5.1, §5.5 | `src/routes/` · `src/routes/guards/` |
| Bố cục theo quyền | `04` §5.2 | `src/components/layout/` |
| Trạng thái | `04` §5.3 | `src/lib/store/` · `src/lib/query/` · `features/*/api/` |
| Tầng gọi API | `04` §5.4 | `src/lib/api/` |
| Tuỳ biến theo tenant | `04` §5.6 | `src/lib/theme/` · `src/components/form-renderer/` · `src/lib/i18n/` |
| Triển khai | `04` §9 | `docker-compose.yml` · hai `Dockerfile` · `Caddyfile` · `.github/workflows/` |

---

# 12. NHỮNG ĐIỀU CỐ Ý KHÔNG LÀM

| # | Cấu trúc chuẩn thường có | SFLOW không có | Căn cứ |
|---:|---|---|---|
| 1 | Một gói `entity/` và một gói `repository/` chung cho cả ứng dụng | Thực thể và kho nằm trong module chủ, hai vùng tách gói | `ADR-04` *(hai EMF)*, `05` §2 MOD-03 |
| 2 | Cột `tenant_id` và bộ lọc tenant của Hibernate trong thực thể | Không có ở bảng nào | `ADR-01`, `RB-01`, `03` §3.10.4 |
| 3 | Cơ sở dữ liệu nhúng H2 và `application-test` trỏ H2 | Mọi `*IT` chạy Testcontainers MySQL 8.4 | `ADR-14`, `TD-20` |
| 4 | `src/it/` cho kiểm thử tích hợp | Kiểm thử tích hợp ở `src/test/` với hậu tố `*IT` | `ADR-14`; Maven chỉ dành `src/it` cho plugin (§15 nguồn 1) |
| 5 | Một gói hoặc dịch vụ riêng cho mỗi module (microservices) | Một tiến trình, một `pom.xml` | `ADR-02` |
| 6 | Gói `j_*` cho phân hệ J | Phân hệ J nằm ở `common/` và `infra/` | `ADR-02`, `04` §4.2 |
| 7 | Thư mục `store/` theo Redux: `slices/`, `reducers/` | Zustand trong `lib/store/`, dữ liệu máy chủ ở TanStack Query | `ADR-07` |
| 8 | Thư mục WebSocket/STOMP, `socket/` phía client | Hỏi vòng 60 giây | `ADR-11`, `TD-16` |
| 9 | Cấu hình Redis, message broker, thư mục `messaging/` | Caffeine, `@Async`, `@Scheduled` trong tiến trình | `ADR-12` |
| 10 | Cấu trúc `app/` và `pages/` kiểu kết xuất phía máy chủ (Next.js) | SPA Vite tĩnh | `ADR-05`, `TD-26` |
| 11 | Thư mục `k8s/`, `helm/` | Docker Compose trên một máy ảo | `03` §3.7, `ADR-10`, `NFR-08` |
| 12 | Gói refresh token, bảng thu hồi mã thông báo | Một mã thông báo 8 giờ | `ADR-15`, `NFR-18` |
| 13 | Thư mục `static/` hoặc `uploads/` phục vụ tệp đính kèm trực tiếp | Tải xuống qua `AttachmentController` có kiểm quyền | `ADR-16`, `FR-57` |
| 14 | Thư mục lược đồ Zod, React Hook Form | Một hệ biểu mẫu antd, `rules` sinh lúc chạy | `ADR-08` |
| 15 | Trình vẽ canvas quy trình kéo thả, bảng cạnh | Sơ đồ tự sinh chỉ xem ở `workflow/components/` | `OS-01`, `OS-02`, `TD-10` |
| 16 | Migration lặp lại `R__` | Chỉ có migration đánh số | `06` §10.1 |
| 17 | Gói `skill/` và luật phân công theo kỹ năng | Bốn luật chọn ở `assignment/strategy/` | `OS-03`, `ADR-20` |
| 18 | Gói `impersonate/`, tuyến đăng nhập hộ từ admin sang tenant | Hai cây tuyến không nối nhau | `OS-04`, `04` §5.1 |
| 19 | Thư mục dịch nội dung do tenant nhập | i18n chỉ cho giao diện, thư, thông báo lỗi | `OS-09`, `RB-12` |
| 20 | Bộ đếm giới hạn tần suất ở Caddy | Bộ lọc trong ứng dụng ở `common/ratelimit/` | `07` §1.8 |
| 21 | Thư mục cấu hình Prometheus, Grafana, ELK | Actuator `/actuator/health` + chỉ báo bể tự viết | `03` §3.9 |
| 22 | Thư viện ngắt mạch (circuit breaker) | Thời hạn chờ ngắn, `@Async`, hàng đợi gửi lại | `TD-42`, `03` §3.5 |

---

# 13. ĐIỂM ĐI LỆCH QUY ƯỚC CỘNG ĐỒNG

| # | Quy ước cộng đồng | Nguồn | SFLOW làm | Lý do buộc phải khác |
|---:|---|---|---|---|
| 1 | Tên tệp và thư mục kebab-case, ép bằng ESLint | bulletproof-react *(§15 nguồn 7)* | Thư mục feature kebab-case, **tệp thành phần PascalCase** | `05` §6.2 đã chốt; tên tệp trùng tên thành phần giúp tìm `TicketComposePage` ↔ SCR-52 nhanh hơn. Quyết định đã chốt thắng |
| 2 | Tuyến nằm ở `src/app/routes/`; tệp tuyến đồng thời là trang | bulletproof-react *(nguồn 6)* | `src/routes/` chỉ khai tuyến; trang ở `features/<f>/pages/` | Ma trận `05` §7 phải kiểm bằng mắt *"feature X giữ đúng các SCR của module X"*; trang nằm ngoài feature thì phép kiểm đó mất |
| 3 | `src/stores/` ở cấp một | bulletproof-react | `src/lib/store/` | Chỉ có một kho phiên và một kho giao diện (`04` §5.3), không đủ để thành thư mục cấp một; đặt cạnh `lib/api/`, `lib/query/` vì cùng là hạ tầng phía trình duyệt |
| 4 | `app/provider.tsx`, `app/router.tsx` | bulletproof-react | `App.tsx` + `routes/index.tsx` | Hai cây tuyến tách biệt là thứ cần nhìn thấy đầu tiên (`04` §5.1, `05` §5) |
| 5 | Gói miền đặt thẳng dưới gói gốc | Spring Boot — Structuring Your Code *(nguồn 2)* | Gom dưới `module/`, tiền tố chữ phân hệ có gạch dưới (`a_platform`) | Thứ tự `A…I` khớp `01` §5 và `ADR-02`; tách rõ chín module nghiệp vụ khỏi `infra/`, `common/`, `config/`. Gạch dưới hợp lệ trong tên gói Java |
| 6 | Gói gốc của module là API, gói con là nội bộ | Spring Modulith *(nguồn 5)* | Thư mục `api/` riêng trong mỗi module | Spring Modulith 2.x đòi Spring Boot 4, dự án dùng 3.5; `03` §3.2 đã không chọn Modulith. `api/` kiểm được bằng mắt mà không cần thư viện |
| 7 | Một `spring.flyway.locations` cho toàn ứng dụng, chạy lúc khởi động | Spring Boot · Reflectoring *(nguồn 17)* | Master tự động; Tenant bằng mã, từng CSDL, chỉ khi khởi tạo hoặc nâng cấp | `NFR-34`, `06` §10.2; bài Reflectoring chạy migrate mọi tenant lúc khởi động — một tenant lỗi làm hỏng cả lần khởi động, trái `NFR-24` |
| 8 | `AbstractRoutingDataSource` khai sẵn bản đồ nguồn dữ liệu lúc khởi tạo | Javadoc Spring 6.2 *(nguồn 4)* | Ghi đè việc chọn đích để lấy bể từ sổ đăng ký lười | Bản đồ của lớp gốc cố định sau khởi tạo; `NFR-48` đòi thêm tenant không khởi động lại, `NFR-24` đòi bể lỗi không chặn khởi động |
| 9 | `@ServiceConnection` nối thẳng container vào nguồn dữ liệu | Spring Boot 3.5 Testcontainers *(nguồn 11)* | Chỉ cho nguồn Master; CSDL tenant do `ProvisioningService` tạo trên cùng container | Bản thân việc tạo CSDL lúc chạy là thứ cần kiểm (`ADR-14`, `TD-01`) |
| 10 | Một `EntityManagerFactory` do Spring Boot tự cấu hình | Spring Boot | Hai EMF tự khai | `ADR-04` — hai lược đồ hoàn toàn khác nhau |
| 11 | Tệp `compose.yaml` | Docker *(nguồn 14)* | `docker-compose.yml` | `03` §3.7 và `04` §9.3 đều dùng tên này; Docker vẫn nhận. Đổi tên không đáng hai chỗ sửa tài liệu |
| 12 | Tệp dịch nạp lười từ `public/locales/` | react-i18next *(nguồn 13)* | Gộp vào bản dựng từ `src/locales/` | `NFR-26` — đổi ngôn ngữ dưới 2 giây; 10 tệp nhỏ |
| 13 | Cây `src/test` chỉ phản chiếu cây chính | Maven | Phản chiếu cho kiểm thử đơn, cộng sáu thư mục theo loại kiểm thử | `NFR-12`, `NFR-22`, `NFR-24` cần bằng chứng gom một chỗ để trình bày |
| 14 | Bí danh khai một lần, Vite tự đọc `tsconfig` | Vite 8 *(nguồn 9)* | Khai ở cả `vite.config.ts` lẫn `tsconfig.app.json` | Dự án dùng Vite 6, chưa có tuỳ chọn đọc `paths` của dòng 8 |
| 15 | Một ảnh Docker cho một ứng dụng web | — | Hai ảnh `sflow-app`, `sflow-web` | Caddy phục vụ bản dựng tĩnh cùng origin (`ADR-05`, `03` §3.7) |
| 16 | `VectorStore` của Spring AI | Spring AI *(nguồn 16)* | `VectorStorePort` tự viết, hai bộ điều hợp tự viết | Spring AI 2.x đòi Spring Boot 4; `03` chỉ chốt Tika, Gemini, Qdrant. Mượn tên chặng, không mượn thư viện |

---

# 14. THỨ TỰ DỰNG KHUNG

Bám thứ tự module ở `05` §8 và năm giai đoạn ở `01` Phụ lục C.2. Nguyên tắc: **không dựng thư mục của một module trước module mà nó phụ thuộc**, và hết mỗi giai đoạn phải có bản chạy được, gắn thẻ `v0.<số giai đoạn>` (`05` §6.3).

| GĐ | Dựng ở gốc và hạ tầng | Dựng ở backend | Dựng ở frontend | Kiểm thử | Xong khi |
|---|---|---|---|---|---|
| **0 — Thăm dò** | `.gitignore` có `.env` **trước ghi nhận đầu** · `.gitattributes`, `.editorconfig` · `docker-compose.dev.yml` *(chỉ mysql)* · `.github/workflows/ci.yml` | `pom.xml`, `SflowApplication` · `config/` hai nguồn dữ liệu, `MasterFlywayConfig`, `SecurityConfig` tối thiểu, `AsyncConfig` · **toàn bộ `infra/`** trừ `health/`, `isolation/` · `common/response/`, `exception/`, `i18n/`, `security/` · `db/migration/master/V1`, `tenant/V1`, `V2` | `package.json`, `vite.config.ts`, `tsconfig*` · `lib/api/`, `lib/i18n/`, `lib/store/` · `routes/` ba nhóm rỗng · `locales/*/common.json` | `support/MySqlContainerConfig`, `TwoTenantFixture` · **`isolation/TenantContextLeakIT` viết ngay khi `TenantFilter` ra đời** (`03` §5.1) | Hai tenant, mỗi bên thấy dữ liệu riêng (`GĐ-01`) |
| **1 — Lõi đa người thuê** | `docker-compose.yml` · `Caddyfile` · hai `Dockerfile` · `cd.yml` · `scripts/vm-bootstrap.sh` · `bruno/mod01` → `mod05`, `mod09` | Theo `05` §8: `g_notify/` → `a_platform/` *(trừ `billing/vnpay/`)* → `c_org/` → `b_auth/` · `common/quota/`, `module/`, `audit/`, `ratelimit/` · `infra/health/`, `isolation/` · `templates/mail/` MAIL-01, 02, 07 | `features/tenancy`, `common`, `platform`, `auth`, `organization`, `notification` · `components/layout/` · `components/data-table/`, `feedback/` | `isolation/` các nhóm tổ chức, nhân sự, vai trò, nhật ký · `integration/tenancy/`, `migration/` | Tạo tenant qua giao diện, nhận thư, đăng nhập, dựng cây tổ chức, tạo vai trò, thêm nhân viên |
| **2 — Mẫu đơn và quy trình** | `db/seed/dev/` + `a_platform/tenant/DevDemoSeeder` *(4 quy trình mẫu cần MOD-06, MOD-07)* · `bruno/mod06` → `mod08` | `e_workflow/` gồm `assignment/` → `d_form/` → `f_ticket/` gồm `validation/` · MAIL-03 → 06, 09 | `components/form-renderer/` · `features/workflow`, `form-template`, `ticket` | `algorithm/` đủ 8 · `concurrency/` · `faultisolation/` · `degradation/` · `isolation/` các nhóm mẫu đơn, quy trình, đơn, tệp · `e2e/journeys/` đầu tiên · `e2e.yml` | Dựng mẫu đơn và quy trình, gửi đơn, tự phân công, duyệt, hoàn tất |
| **3 — Thương mại và báo cáo** | `perf/` · `scripts/restore-drill.sh`, `backup-tenant.sh` · `bruno/mod10` | `a_platform/billing/vnpay/` · MAIL-08 · `h_report/` · `DailyBackupScheduler` + `OffsiteBackupUploader` (`FR-09`) | Trang thanh toán SCR-19, 20 trong `features/platform` · `features/report` | `isolation/` nhóm báo cáo · k6 · OWASP ZAP | Lập hoá đơn, thanh toán thử, gia hạn, xuất bốn báo cáo |
| **4 — Trợ lý ảo** | Dịch vụ `qdrant` + volume `qdrant-data` sau hồ sơ `rag` *(nếu chọn Qdrant)* · `bruno/mod11` | **Toàn bộ `module/i_assistant/`** · chỉ dựng **một** bộ điều hợp `vectorstore/` theo lựa chọn đầu GĐ4 (`ADR-13`) | `features/assistant` · `locales/*/i_assistant.json` | `isolation/` nhóm tài liệu · `test/resources/fixtures/rag/` | Hỏi đáp có trích dẫn, tra cứu đơn đúng phạm vi quyền |

**Chỉ dựng từ Giai đoạn 4:** `module/i_assistant/**` · `features/assistant/**` · `locales/{vi,en}/i_assistant.json` · dịch vụ `qdrant` và volume `qdrant-data` · `bruno/mod11-assistant/` · `src/test/resources/fixtures/rag/` · ca nhóm *tài liệu* trong `PerEntityGroupIsolationIT`. MOD-11 là lá của đồ thị (`05` §3.1), nên **cắt nguyên khối được** nếu tiến độ căng (`RR-14`): xoá các đường dẫn trên không làm vỡ thư mục nào khác.

---

# 15. NGUỒN THAM KHẢO

Tra cứu ngày 07/10/2026. Cột *Cảnh báo* ghi rõ nguồn nào không khớp phiên bản dự án đang dùng.

| # | Nguồn | Đường dẫn | Cập nhật | Dùng cho | Cảnh báo |
|---:|---|---|---|---|---|
| 1 | Maven — Introduction to the Standard Directory Layout | https://maven.apache.org/guides/introduction/introduction-to-the-standard-directory-layout.html | 04/10/2026 | `src/main`, `src/test`; `src/it` chỉ cho plugin | — |
| 2 | Spring Boot — Structuring Your Code | https://docs.spring.io/spring-boot/reference/using/structuring-your-code.html | bản 4.1.1 | Lớp chính ở gói gốc; chia gói theo miền | Bản 4.x; mục này không đổi so với 3.5 |
| 3 | Spring Boot 3.5 — Data Access how-to | https://docs.spring.io/spring-boot/3.5/how-to/data-access.html | 3.5 | Nhiều `EntityManagerFactory`, mỗi cái một tập gói | — |
| 4 | Spring Framework 6.2 — Javadoc `AbstractRoutingDataSource` | https://docs.spring.io/spring-framework/docs/6.2.x/javadoc-api/org/springframework/jdbc/datasource/lookup/AbstractRoutingDataSource.html | 6.2 | Bản đồ nguồn dữ liệu cố định sau khởi tạo | — |
| 5 | Spring Modulith — Fundamentals | https://docs.spring.io/spring-modulith/reference/fundamentals.html | 2.1.1 | Quy ước API / nội bộ của module | **Modulith 2.x đòi Spring Boot 4** |
| 6 | bulletproof-react — Project Structure + mã `apps/react-vite` | https://github.com/alan2207/bulletproof-react/blob/master/docs/project-structure.md | commit 14/05/2026 | `features/`, hướng phụ thuộc một chiều, cấm import chéo | — |
| 7 | bulletproof-react — Project Standards | https://github.com/alan2207/bulletproof-react/blob/master/docs/project-standards.md | như trên | Bí danh `@/`, kebab-case | — |
| 8 | Vite — Env Variables and Modes | https://vite.dev/guide/env-and-mode | bản 8.3.1 | `.env*`, tiền tố `VITE_`, `*.local` | Bản 8; phần env khớp Vite 6 |
| 9 | Vite — Shared Options | https://vite.dev/config/shared-options | bản 8.3.1 | `resolve.alias`, `publicDir` | **`resolve.tsconfigPaths` chỉ có ở dòng 8** |
| 10 | Flyway — Locations | https://documentation.red-gate.com/fd/locations-224919725.html | 2026 | Nhiều location gộp thành một tập migration | — |
| 11 | Spring Boot 3.5 — Testcontainers | https://docs.spring.io/spring-boot/3.5/reference/testing/testcontainers.html | 3.5 | Dùng chung container, `@ServiceConnection` | — |
| 12 | Maven Surefire / Failsafe — Inclusions and Exclusions | https://maven.apache.org/surefire/maven-surefire-plugin/examples/inclusion-exclusion.html · https://maven.apache.org/surefire/maven-failsafe-plugin/examples/inclusion-exclusion.html | 3.6.0, 31/08/2026 | Mẫu tên mặc định `*Test` / `*IT` | — |
| 13 | i18next — Namespaces · react-i18next — Multiple Translation Files | https://www.i18next.com/principles/namespaces · https://react.i18next.com/guides/multiple-translation-files | không ghi ngày | `locales/{lng}/{ns}.json`, `common`, trần ~300 mục | — |
| 14 | Docker — Compose Application Model | https://docs.docker.com/compose/intro/compose-application-model/ | 2026 | Tên tệp compose, ghép nhiều tệp | — |
| 15 | Bruno — Bru Lang Overview | https://docs.usebruno.com/bru-lang/overview | 2026 | Bộ sưu tập là tệp trong kho; OpenCollection YAML | Định dạng `.bru` nay là định dạng cũ |
| 16 | Spring AI — ETL Pipeline | https://docs.spring.io/spring-ai/reference/api/etl-pipeline.html | 2.0.1 | Tên chặng Reader → Splitter → VectorStore | **Spring AI 2.x đòi Spring Boot 4** — không dùng |
| 17 | Reflectoring — Multitenancy Applications with Spring Boot and Flyway | https://reflectoring.io/flyway-spring-boot-multitenancy | 04/02/2020 | `TenantRoutingDataSource` + Flyway bằng mã | **Cũ**: Boot 2, H2, migrate mọi tenant lúc khởi động |

---

**Lịch sử phiên bản:** v1.0 — 07/10/2026 — Bản nháp đầu.

*Hết tài liệu PRS-MTA-01 v1.0.*
