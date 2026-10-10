# TÀI LIỆU CẤU TRÚC MODULE

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Tài liệu Cấu trúc module (Module Structure) — MOD-MTA-01 |
| **Phiên bản** | v1.0 |
| **Ngày** | 07/10/2026 |
| **Trạng thái** | Approved |

> **Phạm vi.** Ranh giới module: ai sở hữu bảng nào, ai gọi được gì của ai, cây thư mục, quy ước đặt tên, ma trận bao phủ, thứ tự phát triển. Đặc tả cột và kiểu dữ liệu ở `06-database-design.md`; đặc tả điểm cuối API ở `07-api-specification.md`.

> **Tài liệu này giải quyết vấn đề gì.** `04-architecture.md` §4.2 đã phác gói backend theo phân hệ `A…I`, nhưng mới ở mức danh sách thư mục kèm dải FR. Nó chưa trả lời ba câu hỏi mà hai người phải trả lời được trước khi gõ dòng mã đầu tiên: **module nào sở hữu bảng nào** · **module nào được gọi gì của module nào** · **có chắc 80 FR và 65 màn hình đã được phân hết chưa**. Không có ba câu trả lời đó thì hai người không chia việc song song được mà không giẫm chân nhau.

> **Quy ước dẫn chiếu.** Mọi nhận định trỏ tới một mã cụ thể — `FR-44`, `UC-F02`, `BR-44`, `NFR-49`, `ADR-20`, `RR-01`, `SCR-52`, `TD-34`. Một nhận định không có dẫn chiếu là một lỗi của tài liệu.

> **Hai nguyên tắc chi phối toàn bộ tài liệu.**
> **(1) Mỗi FR có đúng một module chịu trách nhiệm chính.** Module hỗ trợ ghi riêng, không tính trùng vào ma trận §7.
> **(2) Không module nào đọc hoặc ghi bảng của module khác.** Mọi việc vượt ranh giới đi qua **giao diện công khai** của module chủ sở hữu. Bốn ngoại lệ duy nhất là bốn **cổng đảo phụ thuộc** liệt kê ở §3.3 — không có ngoại lệ thứ năm.

---

## MỤC LỤC

1. [Tổng quan module](#1-tổng-quan-module)
2. [Đặc tả chi tiết từng module](#2-đặc-tả-chi-tiết-từng-module)
3. [Sơ đồ phụ thuộc](#3-sơ-đồ-phụ-thuộc)
4. [Cấu trúc thư mục Backend](#4-cấu-trúc-thư-mục-backend)
5. [Cấu trúc thư mục Frontend](#5-cấu-trúc-thư-mục-frontend)
6. [Quy ước đặt tên](#6-quy-ước-đặt-tên)
7. [Ma trận bao phủ](#7-ma-trận-bao-phủ)
8. [Thứ tự phát triển](#8-thứ-tự-phát-triển)

---

# 1. TỔNG QUAN MODULE

## 1.1. Mười một module

| ID | Module | Trách nhiệm | Loại | Số FR | Số SCR | Số bảng |
|---|---|---|---|---:|---:|---:|
| **MOD-01** | **Tenancy** | Cơ chế đa người thuê: xác định tenant, định tuyến nguồn dữ liệu, cấp phát và nâng cấp vùng dữ liệu, chứng minh cô lập | Dùng chung · hạ tầng | 1 | 1 | 0 |
| **MOD-02** | **Common** | Nhân dùng chung: envelope phản hồi, xử lý lỗi tập trung, hạn mức gói, bật tắt mô-đun, nhật ký tenant, đa ngôn ngữ | Dùng chung · kernel | 4 | 3 | 1 |
| **MOD-03** | **Platform** | Quản trị nền tảng: gói dịch vụ, vòng đời tenant, hợp đồng, hoá đơn, thanh toán, giám sát, sao lưu, nhật ký nền tảng | Nghiệp vụ | 11 | 16 | 10 |
| **MOD-04** | **Auth** | Chính sách xác thực: đăng nhập hai phạm vi, cấp và kiểm mã thông báo, đổi và đặt lại mật khẩu, chống dò mật khẩu | Nghiệp vụ | 7 | 6 | 0 |
| **MOD-05** | **Organization** | Cơ cấu tổ chức, chức danh, hồ sơ nhân viên, vai trò và quyền, nhận diện doanh nghiệp, dữ liệu cá nhân | Nghiệp vụ | 12 | 9 | 10 |
| **MOD-06** | **FormTemplate** | Mẫu đơn động: lĩnh vực, bố cục trường, ràng buộc, xuất bản có phiên bản | Nghiệp vụ | 7 | 6 | 4 |
| **MOD-07** | **Workflow** | Định nghĩa quy trình: bước nối tiếp, điều kiện áp dụng, phân công hai chiều, kiểm tra hợp lệ | Nghiệp vụ | 7 | 5 | 3 |
| **MOD-08** | **Ticket** | Vòng đời đơn từ: soạn, gửi, sinh bước thực thi, chọn người xử lý, duyệt, hiệu chỉnh, uỷ quyền, đính kèm, cảnh báo quá hạn | Nghiệp vụ | 17 | 8 | 9 |
| **MOD-09** | **Notification** | Thông báo trong ứng dụng và thư điện tử | Nghiệp vụ | 2 | 1 | 1 |
| **MOD-10** | **Report** | Bảng điều khiển và báo cáo, xuất tệp bảng tính — **chỉ đọc** | Nghiệp vụ | 6 | 6 | 0 |
| **MOD-11** | **Assistant** | Trợ lý ảo: tài liệu tri thức, tìm kiếm ngữ nghĩa, hỏi đáp có trích dẫn | Nghiệp vụ | 6 | 4 | 3 |
| | | **TỔNG** | **2 dùng chung · 9 nghiệp vụ** | **80** | **65** | **41** |

Ba phép kiểm cộng lại ở §7.

## 1.2. Ba tầng module

Mười một module xếp thành ba tầng, và **mũi tên phụ thuộc chỉ đi từ tầng dưới lên tầng trên**. Đây là thứ giữ cho đồ thị ở §3 không có vòng.

| Tầng | Module | Đặc điểm |
|---|---|---|
| **Tầng nhân** | MOD-01 Tenancy · MOD-02 Common · **MOD-09 Notification** | **Không phụ thuộc bất kỳ module nghiệp vụ nào.** Cái gì ở tầng này cần dữ liệu nghiệp vụ thì lấy qua cổng đảo phụ thuộc, hoặc để bên gọi truyền vào — không gọi thẳng. MOD-09 là module nghiệp vụ *(phân hệ G)* nhưng nằm ở tầng này vì bên gọi truyền sẵn địa chỉ và ngôn ngữ người nhận nên nó không còn phải tra ai (§3.2 vòng 5, 6) |
| **Tầng nghiệp vụ nền** | MOD-03 Platform · MOD-05 Organization | Sở hữu danh tính và cấu hình mà gần như mọi module khác cần đọc. Làm trước, ở Giai đoạn 1 |
| **Tầng nghiệp vụ phụ thuộc** | MOD-04 · MOD-06 → MOD-08 · MOD-10 · MOD-11 | Xây trên hai tầng dưới. MOD-10 Report và MOD-11 Assistant nằm cuối chuỗi — **không module nào phụ thuộc ngược vào chúng**, nên cắt được mà không vỡ hệ thống (`RR-14`) |

## 1.3. Vì sao mười một, không phải nhiều hơn hay ít hơn

- **Chín module nghiệp vụ trùng khít chín phân hệ `A…I`** của `01-requirements.md` §5 và chín gói của `ADR-02`. Không phát minh ranh giới mới — ranh giới đã có sẵn trong tài liệu yêu cầu, chỉ việc làm nó rõ ra.
- **Hai module dùng chung** tách khỏi nhau vì chúng khác loại: Tenancy là *cơ chế cô lập* — trọng tâm học thuật của đề tài; Common là *tiện ích kỹ thuật*. Gộp lại sẽ làm mờ mất thứ đáng khoe nhất khi bảo vệ.
- **Không tách nhỏ hơn.** Phân hệ A từng được cân nhắc tách thành *Platform* và *Billing*; lý do không tách ghi ở §2 MOD-03.
- Nhóm 2 người (`RB-10`), code chung: mười một module trải qua năm giai đoạn là khoảng hai module mỗi giai đoạn — vừa sức hai người.

---

# 2. ĐẶC TẢ CHI TIẾT TỪNG MODULE

Mỗi module viết theo cùng bảy phần. Phần **KHÔNG làm** quan trọng ngang phần **Làm** — nó là chỗ ranh giới bị vi phạm trong thực tế.

---

## MOD-01 · Tenancy — Cơ chế đa người thuê

**Trách nhiệm.** Biến một tiến trình JVM duy nhất thành một nền tảng phục vụ nhiều doanh nghiệp trên những cơ sở dữ liệu hoàn toàn tách rời, và **chứng minh được điều đó**.

**Làm**
- Xác định tenant của mỗi yêu cầu theo thứ tự ưu tiên mã thông báo → tên miền con → đường dẫn (`TenantResolver`), nạp và **xoá** `TenantContext` cùng MDC trong khối `finally` (`RR-01`, `NFR-53`)
- Chọn bể kết nối theo mã tenant hiện tại; dựng bể **lười**, tối đa 3 kết nối, thu hồi sau 30 phút nhàn rỗi (`RB-06`, `NFR-05`, `NFR-06`, `NFR-24`)
- Cấp phát vùng dữ liệu mới lúc chạy: tạo cơ sở dữ liệu, tạo tài khoản riêng chỉ có quyền trên đúng cơ sở dữ liệu đó, chạy nhánh migration `tenant/`
- Nâng cấp cấu trúc cho một tenant, **hỏng riêng lẻ** — một tenant lỗi không chặn tenant còn lại (`NFR-24`)
- Màn hình kiểm chứng cô lập `SCR-28`: hiện vùng dữ liệu đang phục vụ và trình diễn truy cập chéo bị từ chối (`FR-76`, `NFR-13`)
- Chỉ báo sức khoẻ tự viết **liệt kê các bể kết nối tenant đang mở** — vừa là công cụ vận hành, vừa là màn trình diễn kiến trúc trực quan cho Hội đồng (`NFR-13`, `TD-28`, `03` §3.9)
- Phát sự kiện `TenantContextEstablished` **ngay sau khi** `TenantFilter` nạp ngữ cảnh — đây là điểm móc mà `02` §5.8 gọi là *"ngay sau khi TenantFilter xác lập ngữ cảnh"*. Sự kiện chạy **đồng bộ trên cùng luồng yêu cầu** nên bên nghe vẫn thấy đúng `TenantContext`
- Truyền ngữ cảnh sang luồng nền: **bộ trang trí tác vụ** cho luồng `@Async` và **bộ duyệt tenant** cho tác vụ định thời — nạp rồi **xoá** ngữ cảnh cho từng tenant, lỗi một tenant không chặn tenant khác (`RR-01`, `04` §8.2, `NFR-24`)

**KHÔNG làm**
- **Không biết gì về nghiệp vụ nền tảng.** Không đọc hợp đồng, hoá đơn, gói dịch vụ. Thông số kết nối lấy qua `TenantRegistryPort`
- **Không biết ai nghe sự kiện `TenantContextEstablished`.** Việc kéo sự kiện nền tảng về tenant (`BR-88`) là của MOD-03; MOD-01 chỉ phát sự kiện, không gọi thẳng — nếu gọi thẳng sẽ sinh cạnh MOD-01 → MOD-03, mà MOD-03 → MOD-01 đã có
- **Không sở hữu bảng `tenants`** — bảng đó thuộc MOD-03
- Không quyết định *khi nào* cấp phát hay nâng cấp; nó chỉ *biết cách làm*. Quyết định là của MOD-03 (`UC-A02`, `UC-A07`)
- Không tra quyền — đó là việc của MOD-04 trên dữ liệu của MOD-05

**Phụ trách**

| | |
|---|---|
| FR | `FR-76` |
| UC | *Không có UC.* `01` §10.2 ghi rõ lý do: `FR-76` phục vụ trọng tâm học thuật chứ không phục vụ nghiệp vụ đơn từ. Truy vết về `NT-01` → `NT-03` |
| SCR | `SCR-28` |
| Hỗ trợ | `FR-02`, `FR-03`, `FR-08`, `FR-09` — bốn thao tác vòng đời duy nhất được ghi từ phạm vi nền tảng vào Tenant DB: khởi tạo, xoá dữ liệu sau 90 ngày, nâng cấp cấu trúc, phục hồi (`BR-88`) |

**Bảng sở hữu.** *Không có.* Đây là module cơ chế thuần, gồm bảy lớp: `TenantContext` · `TenantResolver` · `TenantFilter` · `TenantRoutingDataSource` · `TenantDataSourceRegistry` · `ProvisioningService` · `SchemaMigrationService` (`diagram-erd-class.md` §3.7 — *"hình quan trọng nhất của đồ án"*).

**Giao diện công khai**

| Dịch vụ | Dùng để |
|---|---|
| `ProvisioningService.provisionDataArea(mã, thôngSốKếtNối)` | MOD-03 gọi khi khởi tạo tenant (`FR-02`) |
| `ProvisioningService.dropDataArea(mã)` | MOD-03 gọi khi xoá tenant đã chấm dứt sau 90 ngày (`FR-03`, `NFR-39`) |
| `ProvisioningService.restoreDataArea(mã, tệpSaoLưu)` | MOD-03 gọi khi phục hồi tenant từ bản sao (`FR-09`, `07` EP-03-41) — nạp đè vùng dữ liệu |
| `TenantDataSourceRegistry.evict(mã)` | MOD-03 gọi ngay sau phục hồi để bỏ bể kết nối đang mở của tenant đó (`07` EP-03-41) |
| `SchemaMigrationService.migrate(mã)` | MOD-03 gọi cho từng tenant khi nâng cấp hàng loạt (`FR-08`) |
| `SchemaMigrationService.currentVersion(mã)` | MOD-03 hiển thị phiên bản cấu trúc ở `SCR-22` (`NFR-35`) |
| `TenantContext.current()` | Mọi module đọc mã tenant hiện tại khi cần ghi nhật ký |
| `IsolationProbeService.describeCurrentDataArea()` | `SCR-28` |
| `TenantPoolHealthIndicator` | Điểm cuối sức khoẻ nội bộ — liệt kê bể kết nối đang mở theo mã tenant (`NFR-13`) |
| Sự kiện `TenantContextEstablished` | MOD-03 lắng nghe để chạy việc tenant tự kéo (`BR-88`, `02` §5.8) |

**Cổng cần được hiện thực.** `TenantRegistryPort` — khai ở đây, MOD-03 hiện thực. Trả về thông số kết nối và trạng thái vòng đời của một tenant. Xem §3.3.

**Phụ thuộc.** MOD-02 Common *(envelope lỗi, xử lý ngoại lệ, bộ ký và kiểm mã thông báo `JwtCodec` mà `JwtAuthFilter` dùng)*. Ngoài ra **không phụ thuộc gì**.

**Tích hợp ngoài.** Không có.

---

## MOD-02 · Common — Nhân dùng chung

**Trách nhiệm.** Những thứ mọi module đều cần và không module nào nên viết lại lần thứ hai.

**Làm**
- Envelope phản hồi `{ success, data, meta, error }` và bộ xử lý ngoại lệ tập trung, ánh xạ sang mã `MSG-*` (`04` §6.3, `NFR-27`)
- `QuotaService` — kiểm 6 hạn mức gói trước mọi thao tác tạo mới, ném lỗi vượt hạn mức trả `429` (`FR-74`, `02` §5.7). Dung lượng = tệp đính kèm đơn *(MOD-08)* + tài liệu tri thức *(MOD-11)*; logo, ảnh đại diện có trần kích thước riêng và bản sao lưu là của nhà vận hành nên **không tính**
- `ModuleToggleService` — kiểm gói dịch vụ có bật mô-đun không, dùng cho chặn tuyến và chặn điểm cuối (`FR-75`)
- Nhật ký hoạt động trong phạm vi tenant, **chỉ ghi thêm**, cùng màn tra cứu `SCR-38` (`FR-77`, `NFR-17`)
- Hạ tầng đa ngôn ngữ phía máy chủ: nguồn thông điệp, chọn ngôn ngữ theo **người nhận** cho thư (`FR-78`, `BR-69`)
- Khung ứng dụng `SCR-08` và trang trạng thái hệ thống `SCR-09`
- Bộ đệm quyền dùng chung — MOD-04 đọc qua đó, MOD-05 xoá qua đó (xem §3.3 ghi chú vòng)
- Tiện ích kỹ thuật: mã hoá AES-256-GCM, bộ mã hoá mật khẩu BCrypt
- **Giới hạn tần suất tầng HTTP** — bộ lọc đứng **trước** `JwtAuthFilter`, đếm theo *(địa chỉ IP, nhóm điểm cuối)* trên Caffeine, vượt ngưỡng trả 429 `MSG-17` (`07` §1.8, `NFR-19`)
- **Bộ ký và kiểm mã thông báo HS256** `JwtCodec` dùng chung: MOD-04 ký khi cấp mã, `JwtAuthFilter` của MOD-01 kiểm ở mỗi yêu cầu. Đặt ở đây vì MOD-01 không được phụ thuộc MOD-04 — cùng lối đã dùng cho bộ đệm quyền (§3.3 ghi chú)

**KHÔNG làm**
- **Không chứa quy tắc nghiệp vụ của bất kỳ phân hệ nào.** Nếu một quy tắc chỉ đúng với đơn từ, nó thuộc MOD-08
- **Không phụ thuộc module nghiệp vụ nào.** Hạn mức và số đếm lấy qua `PackageLimitPort` và `QuotaCounterPort`
- Không sở hữu `users` — bộ mã hoá mật khẩu là một tiện ích, không phải quản lý danh tính

**Phụ trách**

| | |
|---|---|
| FR | `FR-74`, `FR-75`, `FR-77`, `FR-78` |
| UC | *Không có UC riêng.* `01` §10.2 ghi lý do cho cả `FR-75`, `FR-77`, `FR-78`. `FR-74` xuất hiện như bước kiểm trong `UC-A06`, `UC-C05`, `UC-D06`, `UC-F02`, `UC-I04` |
| SCR | `SCR-08`, `SCR-09`, `SCR-38` |

**Bảng sở hữu.** `tenant_audit_logs` *(1 bảng)*.

**Giao diện công khai**

| Dịch vụ | Dùng để |
|---|---|
| `QuotaService.check(loạiHạnMức, sốLượngThêm)` | MOD-05, MOD-06, MOD-08, MOD-11 gọi **trước khi tạo mới** |
| `ModuleToggleService.isEnabled(mãMôĐun)` | Chặn mô-đun ngoài gói |
| `TenantAuditService.record(hànhĐộng, đốiTượng, chiTiết)` | Mọi module ghi nhật ký tenant |
| `MessageResolver.get(mãMSG, ngônNgữ)` | Mọi module dựng thông báo |
| `CryptoService.encrypt / decrypt` | MOD-03 mã hoá mật khẩu kết nối, MOD-05 mã hoá khoá mô hình ngôn ngữ |
| `PermissionCacheService.get / evict` | MOD-04 đọc, MOD-05 xoá khi `FR-22`, `FR-24`, `FR-25` chạy |
| `JwtCodec.sign / verify` | MOD-04 ký mã thông báo khi đăng nhập; `JwtAuthFilter` của MOD-01 kiểm chữ ký và hạn |

**Cổng cần được hiện thực.** `PackageLimitPort` *(MOD-03 hiện thực)* · `QuotaCounterPort` *(MOD-05, MOD-06, MOD-08, MOD-11 hiện thực; MOD-08 và MOD-11 cùng đếm dung lượng)* · `PersonalDataContributorPort` *(MOD-08, MOD-09, MOD-11 hiện thực; MOD-05 gom các hiện thực cho `FR-79`)*.

> **Vì sao `PersonalDataContributorPort` khai ở đây chứ không ở MOD-05.** MOD-09 cũng hiện thực cổng này; khai ở MOD-05 thì MOD-09 → MOD-05, trong khi MOD-05 gửi thư qua MOD-09 → **một vòng**. Đặt cổng ở Common thì cả MOD-05 lẫn ba module đóng góp cùng phụ thuộc xuống, không ai phụ thuộc ngang — đúng lối đã dùng cho `PackageLimitPort` và `QuotaCounterPort`.

**Phụ thuộc.** **Không phụ thuộc module nào.** Đây là đáy của đồ thị.

**Tích hợp ngoài.** Không có.

---

## MOD-03 · Platform — Quản trị nền tảng

**Trách nhiệm.** Toàn bộ nghiệp vụ của nhà vận hành nền tảng, và **toàn bộ Master DB**.

> **Ranh giới của module này trùng khít ranh giới Master DB** — 10 bảng, một `EntityManagerFactory`, một nguồn dữ liệu cố định. Mười module còn lại sống trong Tenant DB. Đây là lát cắt sạch nhất có thể trong hệ thống này và nó phản chiếu thẳng `ADR-01`.

**Làm** — chia ba gói con:

| Gói con | FR | Nội dung |
|---|---|---|
| `tenant/` | `FR-02`, `FR-03`, `FR-08`, `FR-09` | Khởi tạo tenant *(điều phối, gọi MOD-01 làm phần cấp phát)*, chuyển trạng thái vòng đời 7 trạng thái, nâng cấp cấu trúc hàng loạt, sao lưu và phục hồi theo tenant, **đẩy bản sao lên kho ngoài** rồi ghi `tenant_backups.offsite_uploaded_at` (`06` §10.4) |
| `billing/` | `FR-01`, `FR-04`, `FR-05`, `FR-06`, `FR-07` | Gói dịch vụ và 6 hạn mức, hợp đồng và đổi gói, lập hoá đơn, thanh toán qua cổng cùng gọi ngược, giám sát mức sử dụng theo tháng. Cùng gói này có `PlatformEventPullService` — việc *tenant tự kéo* hoá đơn chưa báo (`BR-88`, `02` §5.8), xem dưới |
| `ops/` | `FR-10`, `FR-11` | Nhật ký nền tảng chỉ ghi thêm, tài khoản quản trị nền tảng |

> **Tác vụ nền của module này** *(`04` §8.1)*: `SubscriptionRolloverScheduler` ở `billing/` — hằng ngày chuyển kỳ hợp đồng tới hạn sang hiệu lực, đổi `tenants.package_id` khi hạ gói (`07` §7.3); `InterruptedJobRecovery` ở `tenant/` — **lúc ứng dụng khởi động** chuyển bản ghi `tenants` đang `PROVISIONING` sang `PROVISION_FAILED`, `tenant_schema_upgrades` và `tenant_backups` đang `RUNNING` sang `FAILED`, lý do *"gián đoạn do khởi động lại"* (`ADR-12`). Đẩy hạn tenant khi thu tiền theo **`end_date` của kỳ gắn hoá đơn** (`BR-82`) — `TenantLifecycleService.extendExpiry` nhận ngày đích, không nhận số chu kỳ.

> **Nạp dữ liệu mẫu ở hồ sơ dev** *(`NFR-52`)*: `DevDemoSeeder` ở `tenant/` chạy lúc ứng dụng khởi động, **chỉ ở hồ sơ `dev`** và chỉ khi bảng `tenants` đang rỗng. Nó dựng ba vùng dữ liệu qua `ProvisioningService.provisionDataArea` của MOD-01 *(tạo CSDL, tài khoản riêng, chạy nhánh `tenant/`)*, sinh băm mật khẩu demo và mật khẩu kết nối đã mã hoá, rồi nạp `db/seed/dev/*.sql` (`06` §9.1). Tệp seed tự tạo đơn vị gốc và tài khoản người dùng, nên **không** chạy bước tạo đơn vị gốc và tài khoản quản trị đầu tiên của `FR-02`. Nhờ vậy ba tenant mẫu sẵn sàng **trong cùng lệnh khởi động** của `NFR-37`.

> **Việc tenant tự kéo nằm ở module này.** `PlatformEventPullService` lắng nghe sự kiện `TenantContextEstablished` của MOD-01. Khi người dùng hiện tại giữ vai trò hệ thống *(tra qua bộ đệm quyền của MOD-02 — 38 quyền không có quyền xem hoá đơn; `02` §5.8 kiểm vai trò)*, nó đọc hoá đơn `PENDING`/`FAILED` **của đúng tenant trong ngữ cảnh** ở Master DB, rồi gọi `NotificationService.pushIfAbsent` của MOD-09 để ghi thông báo vào Tenant DB, chống trùng theo số hoá đơn. Đúng nguyên tắc đã dùng cho `FR-61`: **ai sở hữu bảng thì người đó quét** — bảng `invoices` là của MOD-03. Đặt ở MOD-09 thì MOD-09 phải đọc hoá đơn của MOD-03, trong khi MOD-03 gửi thư qua MOD-09, tức **một vòng** (§3.2 vòng 6).

**KHÔNG làm**
- **Không ghi vào Tenant DB ở nghiệp vụ thường nhật** (`BR-88`). **Bốn** ngoại lệ vòng đời `FR-02`, `FR-03`, `FR-08`, `FR-09` (`BR-88`) đều **uỷ thác cho MOD-01**, không tự tay chạm. Thông báo hoá đơn **không phải ngoại lệ thứ ba**: nó chỉ chạy **trong phiên của chính tenant**, dưới `TenantContext` của tenant đó, và lệnh ghi là của MOD-09 — đúng ba điều bảo đảm của `02` §5.8
- Không **tự đẩy** thông báo sang tenant. Không bao giờ chạy việc kéo trong phiên System Admin hay trong tác vụ nền (`BR-88`, `ADR-22`)
- Không xác thực — đăng nhập nền tảng là của MOD-04, module này chỉ sở hữu bảng `system_admins`
- Không tự biết cách tạo cơ sở dữ liệu — đó là cơ chế của MOD-01

**Phụ trách**

| | |
|---|---|
| FR | `FR-01` → `FR-11` *(11 FR)* |
| UC | `UC-A01` → `UC-A10` *(10 UC)* |
| SCR | `SCR-11` → `SCR-25`, `SCR-66` *(16 màn — SCR-66: Tenant Admin xem hợp đồng và hoá đơn qua `07` EP-03-50 → 52)* |
| Popup | `SCR-12-M1`, `SCR-15-M1`, `SCR-15-M2`, `SCR-15-M3`, `SCR-16-M1`, `SCR-17-M1`, `SCR-23-M1` *(7)* |

**Bảng sở hữu.** `system_admins` · `service_packages` · `tenants` · `tenant_subscriptions` · `invoices` · `payment_transactions` · `tenant_usages` · `system_audit_logs` · `tenant_schema_upgrades` · `tenant_backups` *(10 bảng — toàn bộ Master DB)*.
*`tenant_schema_upgrades` lưu kết quả từng lần nâng cấp cấu trúc → `SCR-22`; `tenant_backups` lưu bản ghi sao lưu → `SCR-23`.*

**Giao diện công khai**

| Dịch vụ | Dùng để |
|---|---|
| `TenantQueryService.findByCode(mã)` | MOD-01 lấy thông số kết nối *(qua `TenantRegistryPort`)* |
| `TenantLifecycleService.setStatus / extendExpiry` | Nội bộ gói `billing/` gọi sau khi thanh toán thành công |
| `ServicePackageQueryService.limitsOf(mãTenant)` | MOD-02 `QuotaService` đọc hạn mức *(qua `PackageLimitPort`)* |
| `ServicePackageQueryService.enabledModules(mãTenant)` | MOD-02 `ModuleToggleService` |
| `SystemAdminQueryService.findByUsername(...)` | MOD-04 xác thực đăng nhập nền tảng `SCR-01` |
| `RevenueQueryService.*` | MOD-10 dựng báo cáo doanh thu và tăng trưởng `SCR-26`, `SCR-27` |

**Phụ thuộc**

| Phụ thuộc | Lý do |
|---|---|
| MOD-01 Tenancy | `FR-02` gọi cấp phát vùng dữ liệu; `FR-08` gọi nâng cấp từng tenant; `FR-03` gọi xoá vùng dữ liệu; nghe sự kiện `TenantContextEstablished` |
| MOD-02 Common | Envelope, xử lý lỗi, mã hoá mật khẩu kết nối (`NFR-15`), nhật ký, bộ đệm quyền *(kiểm vai trò hệ thống trước khi kéo)* |
| MOD-09 Notification | Gửi `MAIL-01` khi khởi tạo tenant (`FR-02`), `MAIL-08` khi lập hoá đơn (`FR-05`); ghi thông báo hoá đơn khi tenant tự kéo. **MOD-03 tự truyền địa chỉ và ngôn ngữ người nhận** — MOD-09 không tra ngược |

**Tích hợp ngoài.** **VNPay sandbox** (`FR-06`) — chuyển hướng có chữ ký HMAC-SHA512, gọi ngược là nguồn chân lý duy nhất, xử lý đúng một lần theo mã giao dịch (`BR-10`). Chi tiết ở `04` §7.1. **Kho sao lưu ngoài** — Backblaze B2 hoặc Google Drive gói miễn phí, ứng dụng đẩy bằng `rclone` cài trong ảnh rồi ghi mốc đã đẩy (`03` §3.4, `06` §10.4).

> **Vì sao không tách thành hai module Platform và Billing.** Đã cân nhắc và **bác bỏ**, vì tách sẽ sinh một vòng thật: `UC-A02` bước 12 — khởi tạo tenant phải tạo hợp đồng kỳ đầu, tức Platform → Billing; `UC-A05` — gọi ngược thanh toán thành công phải gia hạn hạn dùng và kích hoạt lại tenant, tức Billing → Platform. Phá vòng đó cần thêm một lớp sự kiện hoặc một cổng đảo phụ thuộc nữa, đổi lấy một ranh giới mà **ba gói con đã cho gần hết lợi ích**. Thêm nữa, tách đôi sẽ làm hai module cùng dùng chung một `EntityManagerFactory` và một cơ sở dữ liệu, tức làm yếu đi chính quy tắc *"module sở hữu bảng của mình"*.

---

## MOD-04 · Auth — Xác thực và tài khoản

**Trách nhiệm.** Chính sách xác thực cho cả hai phạm vi. **Sở hữu hành vi, không sở hữu danh tính.**

**Làm**
- Đăng nhập nền tảng `SCR-01` trên `system_admins`, đăng nhập tenant `SCR-02` trên `users` — hai luồng tách biệt, không nối nhau (`OS-04`)
- Cấp mã thông báo HS256 hạn 8 giờ chứa **`sub` và `tenant`, không chứa danh sách quyền** (`ADR-15`, CH-13); ký bằng `JwtCodec` của MOD-02
- Nạp tập quyền từ Tenant DB ở mỗi yêu cầu, qua bộ đệm của MOD-02 (`ADR-19`), ở gói `authorization/`: bộ kiểm `@PreAuthorize` chạy **sau** `TenantFilter` vì phải biết đang ở CSDL tenant nào; cùng gói chặn tài khoản còn phải đổi mật khẩu (403 `MSG-30`)
- Chống dò mật khẩu: sai 5 lần liên tiếp khoá tạm 15 phút, đăng nhập đúng đặt lại bộ đếm (`FR-18`, `BR-18`)
- Đổi mật khẩu `SCR-05` gồm biến thể ép đổi ở lần đăng nhập đầu; quên và đặt lại mật khẩu với liên kết hạn 30 phút dùng một lần (`BR-17`)
- Hồ sơ cá nhân `SCR-06`: điện thoại, ảnh, ngôn ngữ

**KHÔNG làm**
- **Không sở hữu bảng `users` hay `system_admins`.** Đọc ghi qua dịch vụ hẹp của MOD-05 và MOD-03
- Không quản lý vai trò và quyền — đó là `FR-22`, `FR-24` của MOD-05. Auth chỉ **đọc** tập quyền đã tính sẵn
- Không tạo tài khoản. Ba đường tài khoản ra đời đều thuộc module khác (`04` §6.1.1)
- Không băm mật khẩu bằng bộ mã hoá riêng — dùng của MOD-02 để MOD-05 và MOD-04 luôn cùng thuật toán

**Phụ trách**

| | |
|---|---|
| FR | `FR-12` → `FR-18` *(7 FR)* |
| UC | `UC-B01` → `UC-B06` *(6 UC)* |
| SCR | `SCR-01`, `SCR-02`, `SCR-03`, `SCR-04`, `SCR-05`, `SCR-06` *(6 màn)* |

**Bảng sở hữu.** *Không có.* Ghi rõ để không bị coi là thiếu sót: cột đăng nhập nằm trên `users` (MOD-05) và `system_admins` (MOD-03), nhưng **chính sách** — hạn 8 giờ, 5 lần khoá 15 phút, liên kết 30 phút — nằm ở đây. Tách được vì hai bên nói chuyện qua một dịch vụ hẹp.

**Giao diện công khai**

| Dịch vụ | Dùng để |
|---|---|
| `CurrentUserService.currentUserId() / currentPermissions()` | Mọi module cần biết người đang thao tác là ai |
| `AuthorizationService.hasPermission(mãQuyền)` | Kiểm quyền ở tầng nghiệp vụ, ngoài `@PreAuthorize` ở tầng điều khiển |

**Phụ thuộc**

| Phụ thuộc | Lý do |
|---|---|
| MOD-05 Organization | Tra `users` theo tài khoản, đối chiếu mật khẩu, cập nhật bộ đếm sai và thời điểm đăng nhập, nạp tập quyền từ `user_roles` và `role_permissions` |
| MOD-03 Platform | Tra `system_admins` cho đăng nhập nền tảng `SCR-01` |
| MOD-02 Common | Bộ đệm quyền, bộ mã hoá mật khẩu, envelope lỗi |
| MOD-09 Notification | Gửi thư đặt lại mật khẩu `MAIL-02`. MOD-04 tự truyền địa chỉ và ngôn ngữ của người dùng — đã có sẵn trong tay khi tra `users` |

**Tích hợp ngoài.** Không có trực tiếp — thư đi qua MOD-09.

---

## MOD-05 · Organization — Cơ cấu tổ chức và phân quyền

**Trách nhiệm.** Ai là ai trong doanh nghiệp, ai quản ai, ai được làm gì. Đây là module nền mà gần như mọi module nghiệp vụ khác đều đọc.

**Làm**
- Cấp tổ chức tối đa 5 cấp (`RB-07`), cây đơn vị tự tham chiếu có trưởng và phó, chức danh có thứ bậc
- Hồ sơ nhân viên: tạo, sửa, khoá, mở khoá, xoá mềm, đặt lại mật khẩu
- Vai trò do tenant tự tạo với tổ hợp bất kỳ trong **38 quyền gieo sẵn**; gán vai trò cho người dùng; **xoá bộ đệm quyền ngay** khi `FR-22`, `FR-24`, `FR-25` chạy (`ADR-19`, `RR-16`)
- Nhận diện doanh nghiệp: logo, màu chủ đạo, tên hiển thị (`FR-27`)
- Xuất và **ẩn danh** dữ liệu cá nhân của một nhân viên (`FR-79`) — ẩn danh là **cập nhật tại chỗ**, không xoá, để nhật ký phê duyệt còn nguyên (`TD-30`, `NFR-38`, `NFR-46`)
- Nhập nhân viên hàng loạt từ tệp bảng tính, **kiểm hạn mức trước khi tạo bất kỳ tài khoản nào** (`FR-80`, `ADR-23`)
- Hiện thực `QuotaCounterPort` cho hạn mức số người dùng và số đơn vị

**KHÔNG làm**
- **Không chứa chính sách đăng nhập.** Hạn mã thông báo, số lần sai, thời hạn liên kết đặt lại đều thuộc MOD-04
- **Không tự ý mở cả bảng `tenant_settings`.** Bảng này có ba nhóm cột ba chủ sử dụng khác nhau — xem ghi chú dưới
- Không biết đơn từ là gì. `FR-79` gom dữ liệu của module khác **qua cổng**, không truy vấn `tickets`
- Không tạo quyền mới — danh mục 38 quyền cố định, mỗi quyền phải có một điểm kiểm tra tương ứng (`RB-11`)

**Phụ trách**

| | |
|---|---|
| FR | `FR-19` → `FR-28`, `FR-79`, `FR-80` *(12 FR)* |
| UC | `UC-C01` → `UC-C09` *(9 UC)*. `FR-28` không có UC — `01` §10.2: nó là điều kiện áp lên 77 FR còn lại, không phải một thao tác. `FR-79` và `FR-80` truy vết về `UC-C05` |
| SCR | `SCR-30` → `SCR-37`, `SCR-65` *(9 màn)* |
| Popup | `SCR-31-M1`, `SCR-31-M2`, `SCR-35-M1`, `SCR-36-M1` → `SCR-36-M5` *(8)* |

**Bảng sở hữu.** `org_levels` · `departments` · `positions` · `users` · `roles` · `permissions` · `role_permissions` · `user_roles` · `position_roles` · `tenant_settings` *(10 bảng)*.

> **`tenant_settings` là bảng cấu hình dùng chung — ba nhóm cột, ba chủ sử dụng.** Đúng một dòng cho mỗi vùng dữ liệu tenant, không có khoá ngoại nào. MOD-05 **sở hữu bảng** nhưng chỉ **dùng** nhóm cột nhận diện; hai nhóm còn lại mở ra qua hai hàm hẹp chứ không mở cả bảng:
> | Nhóm cột | Chủ sử dụng | FR | Hàm truy cập |
> |---|---|---|---|
> | Logo, màu chủ đạo, tên hiển thị | MOD-05 | `FR-27` | nội bộ |
> | Khoá dịch vụ mô hình ngôn ngữ *(mã hoá)* | MOD-11 | `FR-70` | `TenantSettingService.getLlmKey / setLlmKey` |
> | Ngôn ngữ mặc định | MOD-02 | `FR-78` | `TenantSettingService.getDefaultLanguage` |

**Giao diện công khai**

| Dịch vụ | Dùng để |
|---|---|
| `UserQueryService.findById / findByUsername / findActiveByIds` | Mọi module cần thông tin người dùng |
| `UserCredentialService.*` | **Chỉ MOD-04 gọi** — đọc mật khẩu băm, cập nhật bộ đếm sai, mốc đăng nhập, mã đặt lại |
| `PermissionQueryService.permissionsOf(userId)` | MOD-04 nạp tập quyền mỗi yêu cầu |
| `DepartmentQueryService.findManagerOf / ancestorsOf / membersOf` | MOD-07 giải nhóm ứng viên theo cây tổ chức; MOD-08 kiểm quyền theo dữ liệu (`BR-58`, `BR-76`) |
| `PositionQueryService.usersWithRankAtLeast(...)` | MOD-07 giải nhóm ứng viên theo cấp bậc |
| `RoleQueryService.usersWithRole(mãVaiTrò)` | MOD-07 giải nhóm ứng viên theo vai trò |
| `TenantSettingService.*` | MOD-02 và MOD-11, ba hàm hẹp như bảng trên |
| `BrandingQueryService.forLoginScreen(mãTenant)` | MOD-04 hiển thị logo ở `SCR-02` |

**Cổng được dùng.** `PersonalDataContributorPort` — **khai ở MOD-02** *(lý do ở MOD-02)*; MOD-08, MOD-09, MOD-11 hiện thực; MOD-05 gom các hiện thực để `FR-79` lấy được dữ liệu cá nhân mà **không** tạo cạnh Organization → Ticket.

**Phụ thuộc**

| Phụ thuộc | Lý do |
|---|---|
| MOD-02 Common | Kiểm hạn mức số người dùng trước khi tạo tài khoản (`FR-74`); xoá bộ đệm quyền; mã hoá khoá mô hình ngôn ngữ; nhật ký tenant; gom `PersonalDataContributorPort` |
| MOD-09 Notification | Gửi `MAIL-07` khi tạo tài khoản nhân viên và khi đặt lại mật khẩu hộ (`FR-23`, `02` §16). MOD-05 tự truyền địa chỉ và ngôn ngữ — nó sở hữu bảng `users` nên đã có sẵn |

**Tích hợp ngoài.** Không có trực tiếp. `FR-80` đọc tệp bảng tính do người dùng tải lên — **bề mặt tấn công** cần tắt giải thực thể ngoài, đặt trần số dòng và trần tỷ lệ giải nén (`RR-15`, `NFR-19`).

---

## MOD-06 · FormTemplate — Mẫu đơn động

**Trách nhiệm.** Cho phép doanh nghiệp tự dựng cấu trúc đơn từ **mà không cần lập trình viên** (`GĐ-08`). Đây là một trong ba module thể hiện trực tiếp trọng tâm học thuật.

**Làm**
- Danh mục lĩnh vực; thông tin chung mẫu đơn; gán quy trình cho mẫu đơn (`FR-40`)
- Trình dựng bố cục kéo thả **7 kiểu trường**, khai ràng buộc và thông báo lỗi tuỳ biến cho từng trường (`FR-31`, `FR-32`)
- Xem trước đúng như người dùng cuối thấy, **không tạo bản ghi nào** (`FR-33`)
- Xuất bản, thu hồi, nhân bản; **đánh phiên bản** — mỗi phiên bản là một bản ghi riêng, bản cũ chuyển lưu trữ, đơn cũ vẫn trỏ đúng cấu trúc cũ (`FR-34`, `FR-35`, `UC-D06`)
- **Kiểm chéo khi xuất bản**: mọi trường mà điều kiện quy trình tham chiếu phải còn tồn tại (`UC-D06` bước 1 — `02` §3.6)
- Hiện thực `QuotaCounterPort` cho hạn mức số mẫu đơn (`BR-36`)

**KHÔNG làm**
- **Không có cột số phiên bản trên bảng đơn.** `tickets.form_id` trỏ thẳng vào bản ghi phiên bản — cơ chế này thuộc MOD-08 nhưng ràng buộc thiết kế đặt ra từ đây
- Không định nghĩa bước quy trình — chỉ giữ tham chiếu tới quy trình đã có
- Không kiểm ràng buộc lúc người dùng gửi đơn; nó **khai** ràng buộc, MOD-08 **thi hành**

**Phụ trách**

| | |
|---|---|
| FR | `FR-29` → `FR-35` *(7 FR)* |
| UC | `UC-D01` → `UC-D06` *(6 UC)* |
| SCR | `SCR-39` → `SCR-44` *(6 màn)* |
| Popup | `SCR-40-M1`, `SCR-40-M2`, `SCR-40-M3`, `SCR-42-M1`, `SCR-42-M2` *(5)* |

**Bảng sở hữu.** `form_categories` · `form_templates` · `form_fields` · `validation_rules` *(4 bảng)*.
**Giao diện công khai**

| Dịch vụ | Dùng để |
|---|---|
| `FormTemplateQueryService.findPublishedById(id)` | MOD-08 nạp cấu trúc khi soạn và khi mở lại đơn cũ |
| `FormTemplateQueryService.listPublishedForUser(...)` | MOD-08 dựng `SCR-51` chọn mẫu đơn |
| `FormFieldQueryService.fieldsOf(formId)` | MOD-08 kết xuất biểu mẫu; MOD-10 đặt tên cột khi xuất báo cáo |
| `ValidationRuleQueryService.rulesOf(formId)` | MOD-08 thi hành ràng buộc phía máy chủ (`NFR-14`) |

**Phụ thuộc**

| Phụ thuộc | Lý do |
|---|---|
| MOD-07 Workflow | `form_templates.workflow_id` — mẫu đơn tham chiếu quy trình (`FR-40`). Khi xuất bản còn đọc điều kiện của quy trình để kiểm trường bị thiếu |
| MOD-05 Organization | Ghi người thiết kế mẫu đơn |
| MOD-02 Common | Kiểm hạn mức số mẫu đơn; nhật ký `FORM_PUBLISH` |

**Tích hợp ngoài.** Không có.

> **Chiều phụ thuộc với MOD-07 chỉ có một.** FormTemplate → Workflow, **không có chiều ngược**.

---

## MOD-07 · Workflow — Quy trình và phân công

**Trách nhiệm.** Cho phép doanh nghiệp tự khai đường đi của đơn và tự khai ai xử lý bước nào. Module thứ hai thể hiện trọng tâm học thuật.

**Làm**
- Vòng đời định nghĩa quy trình; bước **nối tiếp nhau theo thứ tự**, tối đa 7 bước mỗi đơn (`RB-08`)
- Điều kiện áp dụng bước lưu **có cấu trúc** — trường, toán tử, giá trị — nối bằng VÀ hoặc HOẶC. Không lưu chuỗi biểu thức tự do, không viết bộ phân tích cú pháp
- **Phân công hai chiều** (`FR-39`): chiều một là cách xác định nhóm ứng viên — **5 giá trị**; chiều hai là luật chọn trong nhóm — **4 giá trị**. Hai chiều độc lập, khai ở mức từng bước, **không có mặc định toàn cục và không có mặc định theo đơn vị** (`BR-86`)
- Kiểm tra hợp lệ trước khi xuất bản (`FR-42`): phải có ít nhất một bước (`BR-41`), phải có **ít nhất một bước không gắn điều kiện** (`BR-87`), bước giải ra nhiều hơn một ứng viên phải khai luật chọn
- Sơ đồ quy trình **tự sinh, chỉ xem** (`FR-41`, ưu tiên C)
- Giải nhóm ứng viên theo 5 cách, và **bốn lớp luật chọn theo mẫu Strategy** (`ADR-20`)

**KHÔNG làm**
- **Không có bảng cạnh và không có nhánh song song** (`OS-01`). Rẽ nhánh thể hiện bằng điều kiện bỏ qua bước
- **Không đánh phiên bản.** Đơn đang chạy không bị ảnh hưởng vì `ticket_steps` đã là bản sao riêng — cơ chế đó ở MOD-08
- **Không có cờ đánh dấu bước cuối.** Bước cuối của mỗi đơn thay đổi theo dữ liệu người dùng điền
- **Không tự thi hành phân công.** Nó *khai* luật và *cung cấp* thuật toán; MOD-08 gọi lúc gửi đơn và lúc chuyển bước
- Không đọc trường mẫu đơn — `FR-42` chỉ kiểm nội bộ quy trình. Phép kiểm chéo thuộc `UC-D06`

**Phụ trách**

| | |
|---|---|
| FR | `FR-36` → `FR-42` *(7 FR)* |
| UC | `UC-E01` → `UC-E06` *(6 UC)* |
| SCR | `SCR-45` → `SCR-49` *(5 màn)* |
| Popup | `SCR-46-M1` *(1)* |

**Bảng sở hữu.** `workflows` · `workflow_steps` · `workflow_step_conditions` *(3 bảng)*.
*Luật chọn và con trỏ xoay vòng là cột của `workflow_steps`; không có bảng luật cấp đơn vị.*

**Giao diện công khai**

| Dịch vụ | Dùng để |
|---|---|
| `WorkflowQueryService.findByFormTemplate(formId)` | MOD-06 và MOD-08 lấy định nghĩa quy trình |
| `StepGenerationService.generateSteps(dữLiệuĐơn, workflowId)` | MOD-08 sinh danh sách bước khi gửi đơn (`02` §5.1) |
| `AssignmentEngine.resolveAssignee(bước, ngữCảnhĐơn)` | MOD-08 chọn người xử lý — chạy đủ **bốn giai đoạn `BR-44`**. `ngữCảnhĐơn` là `TicketAssignmentContext` do MOD-08 dựng — xem ghi chú cuối mục |
| `WorkflowValidationService.validateForPublish(workflowId)` | `FR-42`, dùng ở `SCR-46-M1` |
| `WorkflowDiagramService.buildViewModel(workflowId)` | `SCR-49` sơ đồ tự sinh |

**Phụ thuộc**

| Phụ thuộc | Lý do |
|---|---|
| MOD-05 Organization | Giải nhóm ứng viên cần cây đơn vị, thứ bậc chức danh, vai trò, thành viên bộ phận — cả **5 cách** của chiều một đều đọc dữ liệu tổ chức |
| MOD-02 Common | Nhật ký `WORKFLOW_CHANGE`; envelope lỗi |

**Tích hợp ngoài.** Không có.

> **Bốn luật chọn nằm ở gói con `assignment/`, mỗi luật một lớp.** `NFR-49` là yêu cầu phi chức năng **duy nhất trong toàn tài liệu quy định thẳng cấu trúc mã**: thêm luật thứ 5 phải là thêm một tệp, với 0 dòng của 4 luật cũ bị sửa và 0 dòng của 5 cách xác định nhóm ứng viên bị chạm. **Thứ tự bốn giai đoạn của `BR-44` nằm ngoài các lớp luật** — lớp luật chỉ chịu trách nhiệm giai đoạn cuối; đặt nhầm việc vào trong là phá `BR-44` (`ADR-20`).

> **Dữ liệu của MOD-08 đi vào phân công bằng cách bên gọi truyền vào.** Giai đoạn 2 *(thay người đang uỷ quyền)*, giai đoạn 3 *(loại người đã xử lý đơn)* và luật cân tải *(số bước đang giữ, `MAX(ticket_steps.started_at)`)* cần `approval_delegations` và `ticket_steps` — hai bảng của MOD-08. MOD-07 đọc thẳng thì sinh cạnh MOD-07 → MOD-08, trong khi MOD-08 → MOD-07 đã có. Cắt đúng lối vòng 5 ở §3.2: MOD-08 vốn có sẵn dữ liệu nên **tự gom và truyền vào** `TicketAssignmentContext` *(người gửi, người đã xử lý đơn, uỷ quyền đang hiệu lực, số bước đang giữ và lần giao gần nhất của từng người)*; MOD-07 không tra ngược.

---

## MOD-08 · Ticket — Đơn từ và xử lý

**Trách nhiệm.** Vòng đời của một đơn, từ nháp tới kết thúc. Module lớn nhất — **17 FR** — và là nơi mọi tuỳ biến của tenant hội tụ và chạy thật.

**Làm**
- Soạn và lưu nháp; gửi đơn: sinh mã đơn không trùng, sinh danh sách bước thực thi, giải người xử lý bước đầu (`UC-F02`)
- Danh sách đơn có tìm kiếm, lọc, phân trang phía máy chủ; dòng thời gian tiến độ
- Xử lý bước: duyệt, từ chối, yêu cầu hiệu chỉnh — tối đa **3 lần** (`RB-09`); chuyển bước kế tiếp; kết thúc đơn **khi không còn bước chưa xử lý**
- Chuyển tiếp và trình cấp trên; ghi đè người xử lý; xin chuyển việc; đề nghị huỷ đơn; thu hồi đơn
- **Chặn trần 7 bước lúc chạy** (`BR-51`): đơn giải ra hơn 7 bước — khi gửi, hoặc khi chuyển tiếp sinh thêm bước (`FR-52`) — thì **đẩy lên Tenant Admin kèm cảnh báo cấu hình, không chạy tiếp âm thầm** (`FR-45` kịch bản 3, `02` §14 `SCR-52`, `SCR-54`). `RB-08` ở MOD-07 chỉ chặn lúc thiết kế, không chặn được bước sinh thêm lúc chạy
- Hiệu chỉnh và gửi lại: **tính lại các bước chưa xử lý**, giữ nguyên bước đã xử lý và bước hiện tại (`02` §5.5)
- Uỷ quyền phê duyệt trong một khoảng thời gian, chặn chồng lấn và chặn vòng uỷ quyền
- Đính kèm, tải xuống và gỡ tệp — **tải xuống qua điểm cuối có kiểm quyền**, không phục vụ tĩnh (`FR-57`, `ADR-16`)
- **Cảnh báo bước quá hạn** — tác vụ định thời quét `ticket_steps`, chỉ cảnh báo, **không tự chuyển đơn sang người khác** (`FR-61`, `BR-71`)
- Hiện thực `QuotaCounterPort` cho hạn mức số đơn mỗi tháng **và phần dung lượng của tệp đính kèm**, và `PersonalDataContributorPort` cho `FR-79`

**KHÔNG làm**
- **Không định nghĩa quy trình hay mẫu đơn.** Nó tiêu thụ hai thứ đó
- **Không tự viết luật chọn người xử lý.** Gọi `AssignmentEngine` của MOD-07
- Không gửi thư trực tiếp — gọi MOD-09
- Không đọc `users` trực tiếp để kiểm quyền theo đơn vị — gọi `DepartmentQueryService` của MOD-05

**Phụ trách**

| | |
|---|---|
| FR | `FR-43` → `FR-58`, **`FR-61`** *(17 FR)* |
| UC | `UC-F01` → `UC-F12` *(12 UC)*, và `UC-G03` cho `FR-61` |
| SCR | `SCR-51` → `SCR-58` *(8 màn)* |
| Popup | `SCR-54-M1` → `SCR-54-M8`, `SCR-56-M1`, `SCR-56-M2` *(10)* |

**Bảng sở hữu.** `tickets` · `ticket_steps` · `ticket_field_values` · `ticket_approval_logs` · `ticket_attachments` · `approval_delegations` · `code_sequences` · `ticket_transfer_requests` · `ticket_cancel_requests` *(9 bảng)*.
*`code_sequences` là bộ đếm sinh mã đơn → `SCR-52`; `ticket_transfer_requests`, `ticket_cancel_requests`: đề nghị chuyển việc → `SCR-54-M8`, `SCR-56`; đề nghị huỷ đơn → `SCR-54-M7`, `SCR-56`.*

**Giao diện công khai**

| Dịch vụ | Dùng để |
|---|---|
| `TicketQueryService.search(bộLọc, phânTrang)` | MOD-10 dựng báo cáo; MOD-11 phục vụ hàm tra cứu của trợ lý |
| `TicketQueryService.findByIdForUser(id, userId)` | MOD-11 — **đã áp đủ ràng buộc quyền của người hỏi** (`FR-72`) |
| `TicketStatisticsService.*` | MOD-10 dựng `SCR-29`, `SCR-59`, `SCR-60` |
| `TicketPersonalDataContributor` | Hiện thực cổng `PersonalDataContributorPort` *(khai ở MOD-02)* cho `FR-79` |

**Phụ thuộc**

| Phụ thuộc | Lý do |
|---|---|
| MOD-06 FormTemplate | Nạp cấu trúc mẫu đơn và ràng buộc để kết xuất và để **thi hành kiểm tra phía máy chủ** |
| MOD-07 Workflow | Sinh danh sách bước thực thi; giải người xử lý cho từng bước. MOD-08 **tự truyền** `TicketAssignmentContext` lấy từ bảng của chính mình |
| MOD-05 Organization | Người gửi, người xử lý, kiểm quyền theo đơn vị (`BR-58`, `BR-76`) |
| MOD-09 Notification | Phát thông báo và thư ở các mốc gửi, duyệt, từ chối, hiệu chỉnh, quá hạn. MOD-08 tự truyền địa chỉ và ngôn ngữ người nhận, lấy qua `UserQueryService` của MOD-05 |
| MOD-02 Common | Kiểm hạn mức số đơn mỗi tháng; nhật ký; envelope lỗi |

**Tích hợp ngoài.** Không có trực tiếp. Tệp đính kèm lưu trên volume theo cây thư mục tách theo tenant; kiểm đuôi, dò kiểu nội dung thật, trần kích thước (`ADR-16`, `NFR-19`).

> **Ba điểm phải làm đúng, không thương lượng.**
> **(1) Bốn giai đoạn `BR-44` đúng thứ tự:** giải nhóm → **thay thế** người đang uỷ quyền → loại trừ → áp luật chọn. Thay thế **trước** loại trừ, nếu đảo thì uỷ quyền không bao giờ có hiệu lực.
> **(2) Hai chỗ khoá bi quan:** cập nhật con trỏ xoay vòng khi áp luật chia đều (`BR-45`) và tăng bộ đếm khi sinh mã đơn (`BR-49`).
> **(3) Khoá lạc quan trên đơn:** hai người cùng xử lý một bước thì người trước thắng, người sau nhận `409` (`UC-F06` E3).

> **Vì sao `FR-61` ở đây chứ không ở MOD-09.** `FR-61` quét bảng `ticket_steps` để tìm bước quá hạn — bảng do module này sở hữu. Đặt ở Notification sẽ tạo cạnh Notification → Ticket, trong khi Ticket → Notification đã có, tức **một vòng**. MOD-09 là module hỗ trợ: nó nhận lời gọi phát thông báo, không đi tìm việc quá hạn. Xem §3.2 vòng 4.

---

## MOD-09 · Notification — Thông báo

**Trách nhiệm.** Một cửa ra duy nhất cho mọi thông báo, dù là trong ứng dụng hay qua thư. **Nằm ở tầng nhân** — chỉ phụ thuộc MOD-02 (§1.2).

**Làm**
- Thông báo trong ứng dụng: danh sách, số chưa đọc, đánh dấu đã đọc, nhấp mở thẳng đối tượng liên quan (`FR-59`, `SCR-07`). Mã người dùng hiện tại đọc từ ngữ cảnh bảo mật mà tầng lọc đã nạp, **không gọi MOD-04**
- Gửi thư ở **8 mốc nghiệp vụ** qua **9 mẫu `MAIL-01` → `MAIL-09`, mỗi mẫu hai ngôn ngữ** (`FR-60`)
- Gửi theo **đúng ngôn ngữ bên gọi truyền vào** — bên gọi truyền ngôn ngữ của **người nhận**, không phải của người gây ra sự kiện (`BR-69`)
- Gửi **bất đồng bộ** có thời hạn chờ; thất bại thì ghi cờ và cho gửi lại, **không ném lỗi ra nghiệp vụ chính** (`BR-70`)
- Ghi thông báo **có chống trùng theo mã tham chiếu dạng chuỗi** (`pushIfAbsent`) — MOD-03 dùng khi tenant tự kéo hoá đơn (`BR-88`, `02` §5.8)
- Hiện thực `PersonalDataContributorPort` *(khai ở MOD-02)* cho `FR-79`

**KHÔNG làm**
- **Không tra người nhận.** Không đọc `users`, không đọc ngôn ngữ, không đọc địa chỉ thư — **bên gọi truyền vào** (§3.2 vòng 5). Đây là thứ giữ MOD-09 ở tầng nhân
- **Không đọc Master DB.** Việc kéo hoá đơn chưa báo là của MOD-03 (§3.2 vòng 6)
- **Không đi tìm việc để thông báo.** Nó chỉ nhận lời gọi. Quét bước quá hạn là của MOD-08 (`FR-61`)
- **Không khoá ngoại xuyên vùng dữ liệu.** Liên kết tới hoá đơn ở Master DB lưu bằng **mã dạng chuỗi** (`BR-88`)
- Không quyết định nội dung nghiệp vụ — module gọi truyền vào mã `NOTI-*` hoặc `MAIL-*` cùng tham số
- Không có kênh thời gian thực. Trình duyệt hỏi vòng mỗi 60 giây (`ADR-11`, `TD-16`)

**Phụ trách**

| | |
|---|---|
| FR | `FR-59`, `FR-60` *(2 FR)* |
| UC | `UC-G01`, `UC-G02` *(2 UC)*. `UC-G03` thuộc MOD-08 cùng `FR-61` |
| SCR | `SCR-07` *(1 màn)* |

**Bảng sở hữu.** `notifications` *(1 bảng)*.

**Giao diện công khai**

| Dịch vụ | Dùng để |
|---|---|
| `NotificationService.push(mãNgườiNhận, loại, mãThamChiếu, thamSố)` | Mọi module phát thông báo trong ứng dụng |
| `NotificationService.pushIfAbsent(mãNgườiNhận, loại, mãThamChiếu, thamSố)` | Như trên, bỏ qua nếu đã có thông báo cùng loại và cùng mã tham chiếu — MOD-03 dùng khi tenant tự kéo (`BR-88`) |
| `MailService.sendAsync(địaChỉ, ngônNgữ, mãMẫuThư, thamSố)` | Mọi module gửi thư — **bên gọi truyền sẵn địa chỉ và ngôn ngữ người nhận** |
| `MailService.resend(idThôngBáo)` | Gửi lại khi lần trước thất bại — **bên gọi duy nhất là `MailRetryScheduler`** của chính module này: quét `notifications.email_sent = false` trong 24 giờ gần nhất, thử lại tối đa 3 lần (`BR-70`, `FR-60` kịch bản 3, `04` §8.1) |

**Phụ thuộc**

| Phụ thuộc | Lý do |
|---|---|
| MOD-02 Common | Nguồn thông điệp hai ngôn ngữ; khai `PersonalDataContributorPort`. Bộ thực thi bất đồng bộ do tầng cấu hình lắp, bộ trang trí truyền ngữ cảnh tenant thuộc MOD-01 |

**Chỉ một dòng.** Bên gọi truyền sẵn địa chỉ và ngôn ngữ người nhận, còn việc đọc hoá đơn chưa báo thuộc MOD-03 — nên MOD-09 không phụ thuộc module nghiệp vụ nào (§3.2 vòng 5, 6).

**Tích hợp ngoài.** **Gmail SMTP** `:587` STARTTLS, dự phòng Brevo đổi bằng cấu hình (`RR-05`). Chi tiết ở `04` §7.2.

---

## MOD-10 · Report — Báo cáo và thống kê

**Trách nhiệm.** Đọc số liệu từ các module khác và trình bày. **Không sở hữu bảng nào, không ghi gì.**

**Làm**
- Bảng điều khiển nền tảng `SCR-10` và bảng điều khiển tenant `SCR-29` — `SCR-29` **cộng dồn các khối** người xem có quyền hoặc có vị trí phụ trách — không có biến thể cứng theo tên vai trò (`07` §13.2)
- Bốn báo cáo: đơn theo đơn vị và trạng thái · thời gian xử lý · doanh thu nền tảng · tăng trưởng tenant
- Xuất kết quả ra tệp bảng tính **phía máy chủ**, ghi theo luồng để không dựng cả bảng tính trong bộ nhớ (`FR-67`, `TD-12`)

**KHÔNG làm**
- **Không ghi bất kỳ bảng nào**
- **Không truy vấn thẳng bảng của module khác.** Mọi số liệu qua dịch vụ công khai — đây là module dễ vi phạm ranh giới nhất vì nó cần dữ liệu từ khắp nơi
- Không bỏ qua kiểm quyền theo dữ liệu: người có quyền xem cấp đơn vị chỉ thấy đơn vị mình thật sự phụ trách (`BR-58`)

**Phụ trách**

| | |
|---|---|
| FR | `FR-62` → `FR-67` *(6 FR)* |
| UC | `UC-H01` → `UC-H06` *(6 UC)* |
| SCR | `SCR-10`, `SCR-26`, `SCR-27`, `SCR-29`, `SCR-59`, `SCR-60` *(6 màn — toàn bộ màn loại Dashboard)* |

**Bảng sở hữu.** *Không có.*

**Giao diện công khai.** *Không có.* **Không module nào phụ thuộc MOD-10** — đây là lá của đồ thị.

**Phụ thuộc**

| Phụ thuộc | Lý do |
|---|---|
| MOD-08 Ticket | Số liệu đơn và bước xử lý cho `FR-62`, `FR-63`, `FR-64` |
| MOD-03 Platform | Số liệu tenant, hoá đơn, mức sử dụng cho `FR-62`, `FR-65`, `FR-66` |
| MOD-05 Organization | Tên đơn vị, tên người xử lý; kiểm quyền theo dữ liệu |
| MOD-06 FormTemplate | Nhãn trường khi xuất tệp bảng tính |
| MOD-02 Common | Envelope; kiểm quyền `REPORT_VIEW` và `REPORT_EXPORT` |

**Tích hợp ngoài.** Không có.

---

## MOD-11 · Assistant — Trợ lý ảo

**Trách nhiệm.** Hỏi đáp có trích dẫn nguồn trên tài liệu của **đúng doanh nghiệp đó**. Ưu tiên **C**, Giai đoạn 4 — cắt được nếu tiến độ căng (`RR-14`).

**Làm**
- Kho tài liệu tri thức: nạp tệp 4 định dạng, bóc tách văn bản, chia đoạn, đánh chỉ mục véc-tơ vào **bộ sưu tập của đúng tenant** (`FR-68`, `BR-78`)
- Phân quyền truy cập tài liệu theo đơn vị hoặc vai trò (`FR-69`)
- Cấu hình khoá dịch vụ mô hình ngôn ngữ riêng của tenant, hiển thị dạng che (`FR-70`)
- Hỏi đáp có trích dẫn; **4 hàm tra cứu chỉ đọc** áp đủ ràng buộc quyền của người hỏi (`FR-71`, `FR-72`)
- Đánh giá chất lượng câu trả lời (`FR-73`)
- Hiện thực `QuotaCounterPort` cho hạn mức lượt gọi **và phần dung lượng của tài liệu tri thức**, và `PersonalDataContributorPort` cho `FR-79`
- **Lúc ứng dụng khởi động**, duyệt từng tenant đã bật mô-đun, chuyển `knowledge_documents` đang `UPLOADED` hoặc `PROCESSING` sang `FAILED` để nút xử lý lại nhận được (`04` §8.1, `ADR-12`)

**KHÔNG làm**
- **Không bao giờ lấy danh tính người hỏi từ nội dung câu hỏi** — luôn từ phiên máy chủ
- **Không truy vấn ra ngoài bộ sưu tập của tenant hiện tại** (`BR-78`)
- **Không suy đoán.** Không tìm thấy căn cứ thì trả lời *không tìm thấy* (`UC-I04` E2)
- Không đọc thẳng bảng `tickets` — gọi `TicketQueryService.findByIdForUser` đã áp sẵn quyền
- Không sở hữu `tenant_settings` — khoá mô hình ngôn ngữ đọc qua hàm hẹp của MOD-05

**Phụ trách**

| | |
|---|---|
| FR | `FR-68` → `FR-73` *(6 FR)* |
| UC | `UC-I01` → `UC-I05` *(5 UC)* |
| SCR | `SCR-61` → `SCR-64` *(4 màn)* |

**Bảng sở hữu.** `knowledge_documents` · `chat_sessions` · `chat_messages` *(3 bảng)*.

**Giao diện công khai.** *Không có.* **Không module nào phụ thuộc MOD-11** — lá thứ hai của đồ thị, nên cắt được mà không vỡ gì.

**Phụ thuộc**

| Phụ thuộc | Lý do |
|---|---|
| MOD-05 Organization | Phạm vi tài liệu theo đơn vị và vai trò; đọc khoá mô hình ngôn ngữ từ `tenant_settings` |
| MOD-08 Ticket | 4 hàm tra cứu của `FR-72` đọc dữ liệu đơn, **qua dịch vụ đã áp quyền** |
| MOD-02 Common | Kiểm hạn mức lượt gọi và kiểm gói có bật mô-đun; giải mã khoá |

**Tích hợp ngoài.** **Google Gemini API** (`FR-71`, `FR-72`) và **Qdrant** (`FR-68`) — Qdrant có ngưỡng chuyển sang lưu véc-tơ nhúng trong MySQL (`ADR-13`). Chi tiết ở `04` §7.3 và §7.4. Lời gọi Gemini — hội thoại và sinh véc-tơ nhúng — gói trong **một lớp duy nhất**, không đặt giao diện riêng: chỉ kho véc-tơ cần đổi được bằng cấu hình (`ADR-13`); đổi nhà cung cấp mô hình ngôn ngữ là sửa lớp đó (`11` §4.8).

---

# 3. SƠ ĐỒ PHỤ THUỘC

## 3.1. Đồ thị

```mermaid
flowchart TD
    subgraph L3["TẦNG LÁ — không module nào phụ thuộc ngược"]
        direction LR
        M10["<b>MOD-10</b><br/>Report<br/><i>0 bảng · chỉ đọc</i>"]
        M11["<b>MOD-11</b><br/>Assistant<br/><i>3 bảng · ưu tiên C</i>"]
    end

    subgraph L2["TẦNG NGHIỆP VỤ PHỤ THUỘC"]
        direction TB
        M08["<b>MOD-08</b> Ticket<br/><i>17 FR · 9 bảng</i>"]
        M06["<b>MOD-06</b> FormTemplate<br/><i>7 FR · 4 bảng</i>"]
        M07["<b>MOD-07</b> Workflow<br/><i>7 FR · 3 bảng</i>"]
        M04["<b>MOD-04</b> Auth<br/><i>7 FR · 0 bảng</i>"]
    end

    subgraph L1["TẦNG NGHIỆP VỤ NỀN"]
        direction LR
        M05["<b>MOD-05</b> Organization<br/><i>12 FR · 10 bảng</i>"]
        M03["<b>MOD-03</b> Platform<br/><i>11 FR · 10 bảng Master</i>"]
    end

    subgraph L0["TẦNG NHÂN — không phụ thuộc module nghiệp vụ nào"]
        direction LR
        M01["<b>MOD-01</b> Tenancy<br/><i>1 FR · 0 bảng</i>"]
        M09["<b>MOD-09</b> Notification<br/><i>2 FR · 1 bảng</i>"]
        M02["<b>MOD-02</b> Common<br/><i>4 FR · 1 bảng</i>"]
    end

    M10 --> M08
    M10 --> M03
    M10 --> M05
    M10 --> M06
    M11 --> M08
    M11 --> M05

    M08 --> M06
    M08 --> M07
    M08 --> M09
    M08 --> M05
    M06 --> M07
    M07 --> M05
    M04 --> M05
    M04 --> M03
    M04 --> M09

    M05 --> M09
    M05 --> M02
    M03 --> M09
    M03 --> M01
    M03 --> M02
    M09 --> M02
    M01 --> M02

    M03 -.->|"hiện thực<br/>TenantRegistryPort"| M01
    M03 -.->|"hiện thực<br/>PackageLimitPort"| M02
    M05 -.->|"hiện thực<br/>QuotaCounterPort"| M02
    M09 -.->|"hiện thực<br/>PersonalDataContributorPort"| M02

    style L0 fill:#ffe0e0,stroke:#c00
    style L1 fill:#fff4d0,stroke:#c90
    style L3 fill:#e0f0e0,stroke:#080
    style M01 fill:#fff,stroke:#c00,stroke-width:2px
```

Đồ thị đọc từ dưới lên: **mọi mũi tên liền nét đều đi xuống tầng thấp hơn hoặc ngang tầng theo một chiều duy nhất**, nên không tồn tại đường quay về điểm xuất phát. Tầng nhân tô đỏ là ba module không được phép biết gì về nghiệp vụ của module khác — `MOD-01` viền đậm vì nó là cơ chế cô lập, thứ đáng trình bày nhất khi bảo vệ; `MOD-09` nằm ở tầng này vì bên gọi truyền sẵn người nhận cho nó. Bốn mũi tên nét đứt là **cổng đảo phụ thuộc**: chúng chạy ngược chiều đọc nhưng **không tạo cạnh phụ thuộc mới**, vì mỗi cổng đều nằm trên một cạnh liền nét đã có sẵn giữa đúng hai module đó. Hai module ở tầng lá không ai phụ thuộc, nên `MOD-11 Assistant` cắt được nguyên khối nếu tiến độ căng (`RR-14`) mà không module nào vỡ.

> **Cạnh xuống MOD-02 được lược bớt cho dễ đọc.** Mọi module đều phụ thuộc MOD-02 — bảng *Phụ thuộc* ở §2 ghi đủ. Sơ đồ chỉ vẽ cạnh xuống MOD-02 của các module tầng nhân và tầng nền; vẽ thêm từ MOD-04, MOD-06 → MOD-08, MOD-10, MOD-11 chỉ làm rối mà không đổi kết luận, vì MOD-02 không phụ thuộc module nào nên không thể nằm trong vòng. Cổng `PersonalDataContributorPort` vẽ một mũi tên từ MOD-09; MOD-08 và MOD-11 hiện thực cổng đó theo cùng cách.

> **Phép kiểm không vòng.** Liệt kê mọi cạnh liền nét rồi kiểm từng cặp: **không có cặp `X → Y` nào mà đồng thời `Y → X`**, và sắp xếp tô-pô thành công theo thứ tự **MOD-02 → MOD-01 → MOD-09 → MOD-03 → MOD-05 → MOD-04 → MOD-07 → MOD-06 → MOD-08 → MOD-10, MOD-11** — chính là thứ tự ở §8.

## 3.2. Sáu vòng phụ thuộc và cách cắt

Sáu vòng dưới đây **có thật** nếu chia module một cách tự nhiên; mỗi vòng được cắt bằng một cách khác nhau.

| # | Vòng | Vì sao xuất hiện | Cách cắt |
|---|---|---|---|
| **1** | MOD-01 Tenancy ↔ MOD-03 Platform | Tenancy cần thông số kết nối nằm ở bảng `tenants` của Platform; Platform cần Tenancy để cấp phát vùng dữ liệu | **Cổng `TenantRegistryPort`** khai ở Tenancy, Platform hiện thực. Chiều phụ thuộc còn lại đúng một: Platform → Tenancy |
| **2** | MOD-02 Common ↔ MOD-03 Platform | `QuotaService` cần 6 hạn mức ở `service_packages` của Platform; Platform lại phụ thuộc Common như mọi module | **Cổng `PackageLimitPort`** khai ở Common, Platform hiện thực. Thêm `QuotaCounterPort` cho phần đếm mức dùng hiện tại, do bốn module nghiệp vụ tự đếm bảng của mình |
| **3** | MOD-05 Organization ↔ MOD-08 Ticket | `FR-79` xuất dữ liệu cá nhân trải trên `tickets`, `notifications`, `chat_messages`; nhưng Ticket đã phụ thuộc Organization để biết người gửi và người xử lý | **Cổng `PersonalDataContributorPort`**; Ticket, Notification, Assistant hiện thực. Organization gom các hiện thực mà **không biết** module nào đóng góp. Cổng khai ở Common để không sinh cạnh Notification → Organization — xem vòng 5 |
| **4** | MOD-08 Ticket ↔ MOD-09 Notification | `FR-61` cảnh báo bước quá hạn cần quét `ticket_steps`; nhưng Ticket đã phụ thuộc Notification để phát thông báo | **Chuyển `FR-61` sang MOD-08.** Không dùng cổng — chỉ cần đặt trách nhiệm đúng chỗ: ai sở hữu bảng thì người đó quét. Notification giữ vai trò hỗ trợ |
| **5** | MOD-05 Organization ↔ MOD-09 Notification | Tạo nhân viên thì Organization nhờ Notification gửi `MAIL-07`; nhưng Notification lại quay về Organization hỏi *"người này email gì, dùng tiếng gì?"* (`BR-69`). Thêm nữa, Notification hiện thực cổng khai ở Organization | **Bên gọi truyền sẵn địa chỉ và ngôn ngữ người nhận** — thứ nó vốn đã có trong tay — nên Notification không phải hỏi ngược; **và** chuyển `PersonalDataContributorPort` xuống Common. Hai việc này xoá hẳn cạnh Notification → Organization |
| **6** | MOD-03 Platform ↔ MOD-09 Notification | Platform gửi `MAIL-01` (`FR-02`) và `MAIL-08` (`FR-05`) qua Notification; nhưng Notification lại đọc hoá đơn chưa báo của Platform để tenant tự kéo (`BR-88`) | **Chuyển việc kéo sang MOD-03 gói `billing/`** — đúng lối vòng 4: `invoices` là bảng của Platform nên Platform quét. Kích hoạt bằng sự kiện `TenantContextEstablished` của MOD-01, chạy trên cạnh Platform → Tenancy đã có. Platform ghi thông báo qua `pushIfAbsent` của Notification |

Vòng 1, 2, 3 cắt bằng **đảo phụ thuộc**; vòng 4 và 6 cắt bằng **đặt lại trách nhiệm**; vòng 5 cắt bằng **bên gọi truyền dữ liệu vào** cộng dời một cổng. Nguyên tắc chọn: nếu việc đó *vốn dĩ* thuộc về chủ sở hữu bảng thì chuyển trách nhiệm — rẻ hơn; nếu bên gọi đã có sẵn dữ liệu thì truyền vào thay vì để bên nhận tra ngược; chỉ khi thật sự cần dữ liệu của người khác mới dùng cổng.

> **Vì sao vòng 5 và 6 không cắt bằng cổng thứ năm.** Một cổng `RecipientResolverPort` khai ở Notification và Organization hiện thực sẽ cắt được vòng 5, nhưng **không cắt được vòng 6** — Notification vẫn phải đọc hoá đơn. Hai cách trên cắt cả hai và không thêm khái niệm mới nào.

## 3.3. Bốn cổng đảo phụ thuộc

| Cổng | Khai ở | Hiện thực bởi | Trả về gì |
|---|---|---|---|
| `TenantRegistryPort` | MOD-01 | MOD-03 | Thông số kết nối và trạng thái vòng đời của một tenant |
| `PackageLimitPort` | MOD-02 | MOD-03 | Sáu hạn mức và danh sách mô-đun bật của gói mà tenant đang dùng |
| `QuotaCounterPort` | MOD-02 | MOD-05, MOD-06, MOD-08, MOD-11 | Mức dùng hiện tại: số người dùng · số đơn vị · số mẫu đơn · số đơn trong tháng · số lượt gọi trợ lý · **dung lượng đã dùng** *(MOD-08 tệp đính kèm + MOD-11 tài liệu tri thức)* |
| `PersonalDataContributorPort` | MOD-02 | MOD-08, MOD-09, MOD-11 — MOD-05 gom | Phần dữ liệu cá nhân của một người dùng nằm trong bảng của module đó |

**Bốn cổng này là ngoại lệ duy nhất** cho nguyên tắc *"không module nào chạm bảng module khác"* — và thật ra chúng **không vi phạm**: mỗi module vẫn chỉ đọc bảng của chính mình rồi trả kết quả ra. Cả bốn dùng chung một lối nghĩ với mẫu Strategy của `ADR-20`: Spring gom các hiện thực lại thành một tập, thêm một module mới chỉ là thêm một lớp hiện thực, **không sửa dòng nào của bên khai cổng**.

> **Một ghi chú về bộ đệm quyền.** Ngoài sáu vòng trên, còn một vòng tiềm ẩn nữa: MOD-04 Auth đọc tập quyền, MOD-05 Organization phải xoá bộ đệm ở **mọi thao tác đổi quyền hoặc đổi trạng thái tài khoản** — sáu điểm cuối `EP-05-19`, `27`, `30`, `31`, `32`, `34` (`07` §1.2, `ADR-19`, `RR-16`). Nếu bộ đệm đặt ở Auth thì Organization → Auth, mà Auth → Organization đã có. **Cách cắt: đặt `PermissionCacheService` ở MOD-02 Common** — cả hai cùng phụ thuộc xuống Common, không ai phụ thuộc ngang. Đây là lý do bộ đệm quyền nằm ở Common chứ không nằm ở Auth.

---

# 4. CẤU TRÚC THƯ MỤC BACKEND

**Cây thư mục đầy đủ ở `11-project-structure.md`** — backend §4, `src/main/resources` §5, `src/test` §6, tệp hạ tầng nằm ngoài hai cây mã §3 và §8. Mục này **không chép lại cây** để hai tài liệu không lệch nhau; nó chỉ giữ những ràng buộc mà **ranh giới module** đặt lên cây thư mục.

## 4.1. Ba quy ước ràng buộc lên cây thư mục

1. **Chỉ những gì nằm trong `api/` mới được module khác gọi.** Mọi thứ ngoài `api/` là nội bộ module. Đây là cách làm cho nguyên tắc *"gọi qua dịch vụ công khai"* kiểm được bằng mắt thay vì bằng lời hứa.
2. **`entity/` và `repository/` không bao giờ nằm trong `api/`.** Module khác nhận DTO, không nhận thực thể — nếu nhận thực thể thì nó gián tiếp chạm bảng của người khác.
3. **Hai nhánh migration không dùng chung tệp nào** (`NFR-34`). Nhánh `master/` chạy một lần lúc khởi động, nhánh `tenant/` chạy cho từng tenant khi khởi tạo hoặc nâng cấp.

## 4.2. Gói chứa thực thể quyết định vùng dữ liệu

Ranh giới MOD-03 trùng khít Master DB (§2 MOD-03), nên **thực thể Master chỉ nằm dưới `module/a_platform/`**. 31 bảng Tenant nằm ở đúng bảy gói: `common/audit/`, `module/c_org/`, `d_form/`, `e_workflow/`, `f_ticket/`, `g_notify/`, `i_assistant/`. Hai `EntityManagerFactory` quét hai tập gói rời nhau (`ADR-04`); ba gói `infra/`, `b_auth/`, `h_report/` không có `entity/`. Quy tắc đầy đủ ở `11` §4.11.

---

# 5. CẤU TRÚC THƯ MỤC FRONTEND

Bố cục theo **bulletproof-react**; cây đầy đủ ở **`11` §7**. Ba điều ranh giới module đặt lên frontend:

1. **`features/` có đúng 11 thư mục, ánh xạ một–một với 11 module backend** (`11` §11.1), nên ma trận bao phủ ở §7 kiểm được bằng mắt. Mỗi feature theo khuôn `api/ · components/ · hooks/ · pages/ · types/`, **một tệp trang cho một mã `SCR`**.
2. **`routes/` giữ hai cây điều hướng không nối nhau** — `/admin/*` và `/t/:tenantCode/*` (`04` §5.1). Bốn màn dùng chung hai phạm vi — `SCR-05`, `SCR-06`, `SCR-07`, `SCR-09` — nằm trong feature của module chủ đạo và được **cả hai cây cùng gắn vào**, nên không phải chép hai lần.
3. **Feature không import feature khác.** Thứ mà hai feature cùng cần thì chuyển xuống phần dùng chung — như bảng tra kiểu trường → thành phần ở `components/form-renderer/`, dùng cho cả `form-template/` *(xem trước)* lẫn `ticket/` *(soạn đơn)* (`04` §5.6).

---

# 6. QUY ƯỚC ĐẶT TÊN

Phần lớn kế thừa từ `06` §3.1, `02` §2.2.4 và `ADR-18` — **không phát minh lại**. Cột *Ví dụ sai* ghi lỗi thật hay gặp, không phải lỗi giả định.

## 6.1. Backend

| Hạng mục | Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|---|
| Gói | chữ thường, tiền tố chữ cái phân hệ | `module.f_ticket.service` | `module.Ticket` |
| Lớp | viết hoa đầu từ, danh từ | `TicketSubmitService` | `ticketSubmitService` |
| Giao diện cổng | hậu tố `Port` | `QuotaCounterPort` | `IQuotaCounter` |
| Lớp hiện thực chiến lược | tên luật + `Strategy` | `RoundRobinStrategy` | `Strategy1` |
| Thực thể | tên bảng **đưa về số ít**, viết hoa đầu từ; tên bảng số nhiều ghi ở `@Table` | `ticket_steps` ↔ `TicketStep` | `TicketSteps` |
| Kho dữ liệu | tên thực thể + `Repository` | `TicketStepRepository` | `TicketStepDao` |
| DTO | `<ĐộngTừ><DanhTừ>Request` / `Response` | `SubmitTicketRequest` | `TicketDTO` |
| Biến và phương thức | viết thường đầu từ, động từ cho phương thức | `resolveAssignee(...)` | `assignee_resolve(...)` |
| Hằng | chữ hoa gạch dưới | `MAX_STEPS_PER_TICKET` | `maxSteps` |
| Giá trị liệt kê | chữ hoa gạch dưới, **lưu dạng chuỗi** | `REVISION_REQUESTED` | lưu số thứ tự |
| Bảng | chữ thường gạch dưới, **số nhiều** *(`06` §3.1)* | `ticket_steps` | `ticket_step`, `TicketSteps` |
| Cột | chữ thường gạch dưới, số ít | `step_order` | `StepOrder` |
| Khoá ngoại | `<tên số ít của bảng đích>_id` | `workflow_step_id` → `workflow_steps` | `workflow_steps_id`, `fk_step` |
| Tệp migration | `V<số>__<mô_tả_ngắn>.sql`, hai nhánh riêng | `tenant/V7__add_code_sequence.sql` | dùng chung một nhánh |
| Nhóm đường dẫn API | `/api/admin/**` · `/api/t/**` · trước đăng nhập `/api/t/{code}/auth/*` · thanh toán công khai `/api/payment/**` — `07` §1.1 | `/api/t/tickets` | `/api/tickets` |
| Mã đơn | `<MÃ_MẪU_ĐƠN>-<yyyyMM>-<4 chữ số>` | `NP-202609-0042` | `NP-2026-9-42` |

## 6.2. Frontend

| Hạng mục | Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|---|
| Thư mục feature | chữ thường gạch ngang | `features/form-template/` | `features/FormTemplate/` |
| Tệp thành phần | viết hoa đầu từ, trùng tên thành phần | `TicketTimeline.tsx` | `ticket-timeline.tsx` |
| Tệp trang | hậu tố `Page`, **một tệp một mã `SCR`** | `TicketComposePage.tsx` | `Page52.tsx` |
| Hook | tiền tố `use` | `useTicketSubmit.ts` | `ticketSubmitHook.ts` |
| Tệp không phải thành phần | viết thường đầu từ | `fieldTypeRegistry.ts` | `FieldTypeRegistry.ts` |
| Khoá i18n | `<khônggiantên>:<màn>.<thànhphần>` | `f_ticket:compose.submitButton` | `submitBtn` |
| Không gian tên i18n | `common` + 9 phân hệ `A…I` | `locales/vi/e_workflow.json` | một tệp `vi.json` khổng lồ |

## 6.3. Git

| Hạng mục | Quy ước | Ví dụ đúng | Ví dụ sai |
|---|---|---|---|
| Nhánh | `feat/`, `fix/`, `docs/`, `chore/` + mô tả gạch ngang, **ngắn ngày** | `feat/mod08-submit-ticket` | `phong-dev` |
| Thông điệp ghi nhận | Conventional Commits, **phạm vi là mã module** | `feat(mod08): sinh mã đơn có khoá — FR-44, BR-49` | `update code` |
| Gắn mã truy vết | mọi ghi nhận chạm nghiệp vụ phải kèm **`FR-xx` hoặc `SCR-xx`** | `fix(mod05): xoá cache quyền khi gỡ vai trò — FR-24, RR-16` | `fix bug` |
| Thẻ phiên bản | một thẻ mỗi giai đoạn của `01` Phụ lục C.2 | `v0.2` cho hết Giai đoạn 2 | thẻ tuỳ hứng |
| Nhập mã | qua yêu cầu kéo, người còn lại duyệt (`ADR-18`) | — | đẩy thẳng vào `main` |

> **Vì sao bắt gắn mã `FR-xx` vào thông điệp ghi nhận.** `03` §3.7 đã chốt lịch sử ghi nhận thay đổi được đưa thẳng vào báo cáo đồ án làm **bằng chứng tiến độ**. Gắn mã biến lịch sử đó thành một ma trận truy vết tự sinh: `git log --grep="FR-44"` trả về mọi thay đổi liên quan một yêu cầu, không phải chép tay lại.

---

# 7. MA TRẬN BAO PHỦ

## 7.1. Module × FR × SCR × Thực thể

| Module | FR | SCR | Thực thể |
|---|---|---|---|
| **MOD-01** Tenancy | `FR-76` | `SCR-28` | *(không sở hữu)* |
| **MOD-02** Common | `FR-74`, `FR-75`, `FR-77`, `FR-78` | `SCR-08`, `SCR-09`, `SCR-38` | `tenant_audit_logs` |
| **MOD-03** Platform | `FR-01`, `FR-02`, `FR-03`, `FR-04`, `FR-05`, `FR-06`, `FR-07`, `FR-08`, `FR-09`, `FR-10`, `FR-11` | `SCR-11`, `SCR-12`, `SCR-13`, `SCR-14`, `SCR-15`, `SCR-16`, `SCR-17`, `SCR-18`, `SCR-19`, `SCR-20`, `SCR-21`, `SCR-22`, `SCR-23`, `SCR-24`, `SCR-25`, `SCR-66` | `system_admins`, `service_packages`, `tenants`, `tenant_subscriptions`, `invoices`, `payment_transactions`, `tenant_usages`, `system_audit_logs`, `tenant_schema_upgrades`, `tenant_backups` |
| **MOD-04** Auth | `FR-12`, `FR-13`, `FR-14`, `FR-15`, `FR-16`, `FR-17`, `FR-18` | `SCR-01`, `SCR-02`, `SCR-03`, `SCR-04`, `SCR-05`, `SCR-06` | *(không sở hữu)* |
| **MOD-05** Organization | `FR-19`, `FR-20`, `FR-21`, `FR-22`, `FR-23`, `FR-24`, `FR-25`, `FR-26`, `FR-27`, `FR-28`, `FR-79`, `FR-80` | `SCR-30`, `SCR-31`, `SCR-32`, `SCR-33`, `SCR-34`, `SCR-35`, `SCR-36`, `SCR-37`, `SCR-65` | `org_levels`, `departments`, `positions`, `users`, `roles`, `permissions`, `role_permissions`, `user_roles`, `position_roles`, `tenant_settings` |
| **MOD-06** FormTemplate | `FR-29`, `FR-30`, `FR-31`, `FR-32`, `FR-33`, `FR-34`, `FR-35` | `SCR-39`, `SCR-40`, `SCR-41`, `SCR-42`, `SCR-43`, `SCR-44` | `form_categories`, `form_templates`, `form_fields`, `validation_rules` |
| **MOD-07** Workflow | `FR-36`, `FR-37`, `FR-38`, `FR-39`, `FR-40`, `FR-41`, `FR-42` | `SCR-45`, `SCR-46`, `SCR-47`, `SCR-48`, `SCR-49` | `workflows`, `workflow_steps`, `workflow_step_conditions` |
| **MOD-08** Ticket | `FR-43`, `FR-44`, `FR-45`, `FR-46`, `FR-47`, `FR-48`, `FR-49`, `FR-50`, `FR-51`, `FR-52`, `FR-53`, `FR-54`, `FR-55`, `FR-56`, `FR-57`, `FR-58`, `FR-61` | `SCR-51`, `SCR-52`, `SCR-53`, `SCR-54`, `SCR-55`, `SCR-56`, `SCR-57`, `SCR-58` | `tickets`, `ticket_steps`, `ticket_field_values`, `ticket_approval_logs`, `ticket_attachments`, `approval_delegations`, `code_sequences`, `ticket_transfer_requests`, `ticket_cancel_requests` |
| **MOD-09** Notification | `FR-59`, `FR-60` | `SCR-07` | `notifications` |
| **MOD-10** Report | `FR-62`, `FR-63`, `FR-64`, `FR-65`, `FR-66`, `FR-67` | `SCR-10`, `SCR-26`, `SCR-27`, `SCR-29`, `SCR-59`, `SCR-60` | *(không sở hữu — chỉ đọc)* |
| **MOD-11** Assistant | `FR-68`, `FR-69`, `FR-70`, `FR-71`, `FR-72`, `FR-73` | `SCR-61`, `SCR-62`, `SCR-63`, `SCR-64` | `knowledge_documents`, `chat_sessions`, `chat_messages` |

## 7.2. Ba phép kiểm cộng lại

**Yêu cầu chức năng — 80/80**

| Module | 01 | 02 | 03 | 04 | 05 | 06 | 07 | 08 | 09 | 10 | 11 | Tổng |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Số FR | 1 | 4 | 11 | 7 | 12 | 7 | 7 | 17 | 2 | 6 | 6 | **80** |

1 + 4 + 11 + 7 + 12 + 7 + 7 + 17 + 2 + 6 + 6 = **80**. Dải `FR-01` → `FR-80` liên tục, **không mã nào bị phân hai lần, không mã nào bị bỏ sót**.

**Màn hình — 65/65**

| Module | 01 | 02 | 03 | 04 | 05 | 06 | 07 | 08 | 09 | 10 | 11 | Tổng |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Số SCR | 1 | 3 | 16 | 6 | 9 | 6 | 5 | 8 | 1 | 6 | 4 | **65** |

1 + 3 + 16 + 6 + 9 + 6 + 5 + 8 + 1 + 6 + 4 = **65**. Mã màn hình không tái sử dụng nên dãy `SCR-*` có một chỗ ngắt.

> **Mười màn dùng chung tính một lần cho module chủ đạo.** Sáu màn dùng chung **cả ba vai trò** — `SCR-03`, `SCR-04`, `SCR-05`, `SCR-07`, `SCR-08`, `SCR-09`; bốn màn dùng chung **hai vai trò** — `SCR-02`, `SCR-06`, `SCR-28`, `SCR-29`. Chúng chỉ xuất hiện **một lần** trong bảng §7.1, thuộc module sở hữu nghiệp vụ chính. Số màn hình theo vai trò và phép kiểm cộng lại ở `02` §13.5.

**Popup — 31/31**

| Module | 03 | 05 | 06 | 07 | 08 | Tổng |
|---|---:|---:|---:|---:|---:|---:|
| Số popup | 7 | 8 | 5 | 1 | 10 | **31** |

`SCR-12-M1`, `SCR-15-M1→M3`, `SCR-16-M1`, `SCR-17-M1`, `SCR-23-M1` → **MOD-03**. `SCR-31-M1`, `SCR-31-M2`, `SCR-35-M1`, `SCR-36-M1→M5` → **MOD-05**. `SCR-40-M1→M3`, `SCR-42-M1`, `SCR-42-M2` → **MOD-06**. `SCR-46-M1` → **MOD-07**. `SCR-54-M1→M8`, `SCR-56-M1`, `SCR-56-M2` → **MOD-08**. Mỗi popup thuộc module của màn hình cha.

**Thực thể — 41/41**

| Module | 02 | 03 | 05 | 06 | 07 | 08 | 09 | 11 | Tổng |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Số bảng | 1 | 10 | 10 | 4 | 3 | 9 | 1 | 3 | **41** |

Master DB **10** *(toàn bộ ở MOD-03)* + Tenant DB **31** = **41**, khớp `02` §6.2, §6.3.

## 7.3. Use case — 63/63

| Module | 01 | 02 | 03 | 04 | 05 | 06 | 07 | 08 | 09 | 10 | 11 | Tổng |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Số UC | 0 | 0 | 10 | 6 | 9 | 6 | 6 | 13 | 2 | 6 | 5 | **63** |

MOD-08 nhận 13 UC vì ngoài `UC-F01` → `UC-F12` nó còn nhận `UC-G03` cùng `FR-61`. **Năm FR không gắn UC** — `FR-28`, `FR-75`, `FR-76`, `FR-77`, `FR-78` — đều có lý do nghiệp vụ ghi ở `01` §10.2, không phải khoảng trống.

---

# 8. THỨ TỰ PHÁT TRIỂN

Bám năm giai đoạn của `01-requirements.md` Phụ lục C.2. **Nguyên tắc: không bao giờ làm một module trước module mà nó phụ thuộc** — thứ tự dưới đây là một phép sắp xếp tô-pô của đồ thị §3.1.

| GĐ | Module | Vì sao thứ tự này | Xong khi nào |
|---|---|---|---|
| **0** — Thăm dò | **MOD-01 Tenancy** *(bản thăm dò)* + khung **MOD-02 Common** | `RR-02` là rủi ro không đảo ngược được: nếu tạo cơ sở dữ liệu lúc chạy thất bại thì **toàn bộ kiến trúc phải đổi sang cô lập theo lược đồ**, và biết ở tuần 1 thì rẻ, biết ở tuần 10 thì rất đắt. Bộ kiểm thử rò ngữ cảnh viết **ngay khi `TenantFilter` ra đời**, không để tới cuối (`03` §5.1) | Hai tenant, đăng nhập mỗi bên thấy dữ liệu riêng — kiểm chứng `GĐ-01` |
| **1** — Lõi đa người thuê | **MOD-09 Notification** → **MOD-03 Platform** → **MOD-05 Organization** → **MOD-04 Auth** | Đúng chiều phụ thuộc, không có cách đảo. **MOD-09 đi đầu — sớm hơn một giai đoạn so với `01` Phụ lục C.2, nơi phân hệ G xếp ở GĐ2 — vì cả ba module còn lại của giai đoạn này đều gửi thư**: MOD-03 gửi `MAIL-01` ở `FR-02`, MOD-05 gửi `MAIL-07` ở `FR-23`, MOD-04 gửi `MAIL-02` ở `FR-16`. MOD-09 chỉ phụ thuộc MOD-02 nên làm ngay được. Không có tenant thì không có gì để đăng nhập vào; không có `users` và `roles` thì Auth không có danh tính để xác thực. MOD-01 hoàn thiện song song vì Platform gọi nó | Tạo tenant qua giao diện, **nhận thư**, đăng nhập, dựng cây tổ chức, tạo vai trò, thêm nhân viên |
| **2** — Mẫu đơn và quy trình | **MOD-07 Workflow** → **MOD-06 FormTemplate** → **MOD-08 Ticket** | Workflow trước FormTemplate vì `form_templates.workflow_id`. Ticket cuối cùng vì nó phụ thuộc cả hai, cộng MOD-09 đã xong từ Giai đoạn 1 | Dựng mẫu đơn và quy trình, gửi đơn, tự động phân công, duyệt, hoàn tất, xem dòng thời gian |
| **3** — Thương mại và báo cáo | Hoàn thiện **MOD-03** gói `billing/` *(`FR-05`, `FR-06`, `FR-09`)* + **MOD-10 Report** | Thanh toán cần đã có tenant và hợp đồng thật để lập hoá đơn; báo cáo cần đã có đơn thật để có số liệu vẽ biểu đồ. Cả hai đều vô nghĩa nếu làm sớm | Lập hoá đơn, thanh toán thử, tự động gia hạn, bốn báo cáo xuất được tệp bảng tính |
| **4** — Trợ lý ảo | **MOD-11 Assistant** | Ưu tiên **C**, và là lá của đồ thị — **không module nào phụ thuộc ngược** nên cắt nguyên khối được nếu tiến độ căng (`RR-14`) | Hỏi đáp tài liệu có trích dẫn, tra cứu đơn đúng phạm vi quyền |

## 8.1. Những việc làm song song được

> **Nhóm code chung, không chia việc cố định theo người**. Hai cột *Luồng A* và *Luồng B* dưới đây **không phải phân công người**, chỉ chỉ ra hai luồng việc chạy song song được mà không giẫm chân nhau. Ai cầm luồng nào do nhóm tự sắp xếp ở từng giai đoạn.

Chỉ những module **không có cạnh nối nhau** trong đồ thị §3.1 mới làm song song được. Bảng dưới là các cặp hợp lệ:

| GĐ | Luồng A | Luồng B | Vì sao song song được |
|---|---|---|---|
| **0** | MOD-01 Tenancy — thăm dò tạo cơ sở dữ liệu, định tuyến, bộ kiểm thử rò ngữ cảnh | MOD-02 Common — envelope, xử lý lỗi, khung i18n | Common không phụ thuộc gì; Tenancy chỉ phụ thuộc Common ở phần envelope, thoả thuận trước một giao diện là đủ |
| **1** | MOD-03 Platform — 10 bảng Master, vòng đời tenant | MOD-09 Notification trước, rồi MOD-05 Organization — 10 bảng Tenant, cây tổ chức, vai trò quyền | **MOD-03 và MOD-05 không có cạnh nào nối nhau** — hai cơ sở dữ liệu khác nhau, hai bộ màn hình khác nhau. Cả hai cùng gọi MOD-09, nên chốt trước chữ ký `MailService.sendAsync(địaChỉ, ngônNgữ, mãMẫuThư, thamSố)` ngay đầu giai đoạn là luồng A dựng được bản giả mà không phải chờ. Luồng B nặng hơn ở giai đoạn này, bù lại nhẹ đi ở Giai đoạn 2 |
| **1** *(cuối)* | MOD-04 Auth | Hoàn thiện màn hình MOD-05 | Auth phụ thuộc Organization, nên chỉ bắt đầu khi `users` và `roles` đã chạy |
| **2** | MOD-07 Workflow + MOD-06 FormTemplate | Dựng khung MOD-08 Ticket trên bản giả của Workflow và FormTemplate | MOD-09 đã xong từ Giai đoạn 1; Ticket chỉ cần chốt giao diện công khai của Workflow và FormTemplate là dựng được bản giả |
| **2** *(cuối)* | MOD-08 Ticket — gửi đơn, sinh bước, phân công | MOD-08 Ticket — xử lý bước, hiệu chỉnh, uỷ quyền, đính kèm | Module lớn nhất, 17 FR: chia theo **luồng nghiệp vụ** chứ không chia theo tầng, để mỗi người làm trọn một luồng chạy được |
| **3** | MOD-03 `billing/` + tích hợp VNPay | MOD-10 Report | Report chỉ đọc, không đụng bảng nào của billing |
| **4** | MOD-11 Assistant — tài liệu và tìm kiếm véc-tơ | MOD-11 Assistant — hỏi đáp và 4 hàm tra cứu | Hai nửa tách được: nạp chỉ mục và truy vấn |

> **Một cảnh báo về Giai đoạn 2.** Ba module của giai đoạn này nằm trên **một chuỗi phụ thuộc thẳng** — Workflow → FormTemplate → Ticket — nên đây là giai đoạn **khó song song hoá nhất** và cũng là giai đoạn nặng nhất về số FR (**31 FR** = 7 + 7 + 17). Cách giảm rủi ro: chốt **giao diện công khai** của Workflow và FormTemplate ngay đầu giai đoạn để người làm Ticket dựng được bản giả mà không phải chờ.

---

**Lịch sử phiên bản:** v1.0 — 07/10/2026 — Phiên bản chốt.

*Hết tài liệu MOD-MTA-01 v1.0.*
