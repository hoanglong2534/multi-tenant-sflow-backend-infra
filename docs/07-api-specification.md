# TÀI LIỆU ĐẶC TẢ GIAO DIỆN LẬP TRÌNH (API SPECIFICATION)

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Đặc tả giao diện lập trình (API Specification) — API-MTA-01 |
| **Phiên bản** | v1.0 |
| **Ngày** | 07/10/2026 |
| **Trạng thái** | Approved |

> **Phạm vi.** Hợp đồng giữa trình duyệt và máy chủ: quy ước chung, danh mục **đủ mọi điểm cuối**, đặc tả từng điểm cuối theo module, truy vết FR ↔ điểm cuối. Màn hình đặc tả ở `02` Phần II; mô hình dữ liệu ở `06`.

> **Quy ước dẫn chiếu** kế thừa `04`: `FR-44` · `BR-44` · `NFR-10` · `SCR-52` · `SCR-54-M3` · `MSG-42` · `MAIL-08` · `NOTI-12` · `ADR-19` · `CH-13`. Mỗi điểm cuối có mã **`EP-<module>-<số>`** — `EP-08-07` là điểm cuối thứ 7 của MOD-08. Mã **cố định, không tái sử dụng**, cùng nguyên tắc với mã màn hình.

---

## MỤC LỤC

1. [Quy ước chung](#1-quy-ước-chung)
2. [Danh mục điểm cuối](#2-danh-mục-điểm-cuối)
3. [Phép kiểm bao phủ](#3-phép-kiểm-bao-phủ)
4. [MOD-01 Tenancy](#4-mod-01-tenancy--kiểm-chứng-cô-lập)
5. [MOD-02 Common](#5-mod-02-common--nhật-ký-tenant)
6. [MOD-09 Notification](#6-mod-09-notification--thông-báo-trong-ứng-dụng)
7. [MOD-03 Platform](#7-mod-03-platform--quản-trị-nền-tảng-và-thanh-toán)
8. [MOD-05 Organization](#8-mod-05-organization--tổ-chức-nhân-sự-phân-quyền)
9. [MOD-04 Auth](#9-mod-04-auth--xác-thực-và-tài-khoản)
10. [MOD-07 Workflow](#10-mod-07-workflow--quy-trình-và-phân-công)
11. [MOD-06 FormTemplate](#11-mod-06-formtemplate--mẫu-đơn-động)
12. [MOD-08 Ticket](#12-mod-08-ticket--đơn-từ-và-xử-lý)
13. [MOD-10 Report](#13-mod-10-report--báo-cáo)
14. [MOD-11 Assistant](#14-mod-11-assistant--trợ-lý-ảo)
15. [Ma trận truy vết FR ↔ điểm cuối](#15-ma-trận-truy-vết-fr--điểm-cuối)
16. [Quyết định thiết kế API](#16-quyết-định-thiết-kế-api)

Thứ tự §4 → §14 là **thứ tự phát triển** của `05` §8 — tầng nhân trước, lá của đồ thị phụ thuộc sau.

---

# 1. QUY ƯỚC CHUNG

Mọi quy ước ở đây áp cho **cả 244 điểm cuối**. Mục chi tiết ở §4 → §14 chỉ ghi phần **khác** quy ước chung.

## 1.1. Bốn nhóm đường dẫn

| Nhóm | Tiền tố | Xác thực | Nguồn xác định tenant | Dữ liệu chạm tới |
|---|---|---|---|---|
| **Nền tảng** | `/api/v1/admin/**` | Mã thông báo phạm vi nền tảng | — | Master DB · riêng thao tác vòng đời FR-02/03/08/09 chạm Tenant schema (§1.9) |
| **Tenant** | `/api/v1/**` theo tài nguyên, trừ `/admin/**`, `/payment/**` và login công khai | Mã thông báo phạm vi tenant | **Claim `tenant` trong mã thông báo — không bao giờ từ đường dẫn** (`BR-16`, `NFR-11`) | Schema `tenant_<code>`; **đọc** Master khi cần, **không ghi** (§1.9) |
| **Trước đăng nhập** | `/api/v1/auth/tenants/{code}/**` | **Không nhận mã thông báo** — tiêu đề `Authorization` nếu có bị bỏ qua | `{code}` trên đường dẫn — vì chưa có mã thông báo | Schema `tenant_<code>` |
| **Thanh toán công khai** | `/api/v1/payment/**` | Không đăng nhập — **chỉ tin chữ ký** trên tham số | Từ hoá đơn | Master schema `public` |
| *Vận hành* | `/actuator/health` | Không — chỉ trả `UP`/`DOWN`; chi tiết bể kết nối cần tài khoản SA | — | — |

**Nhóm trước đăng nhập có đúng bốn điểm cuối** cần mã tenant khi chưa có mã thông báo: nhận diện, đăng nhập, gửi liên kết đặt lại mật khẩu và đặt mật khẩu mới (`EP-04-08`, `-09`, `-11` → `-13`). Mã tenant trên URL chỉ dùng cho các điểm cuối công khai này. Sau đăng nhập, tenant chỉ lấy từ JWT; `EP-01-03` vẫn là ngoại lệ trình diễn có chủ đích để chứng minh URL giả không đổi tenant đang xác thực (`SCR-28`, khối ③).

**Quy ước public path của Phase 2.** Mọi API công khai đều có `/api/v1`; tên service Kubernetes không xuất hiện trong URL. Các endpoint tenant trước đây ghi `/api/t/...` được chuẩn hoá theo nhóm tài nguyên trong bảng sau; endpoint nền tảng và thanh toán có `/api/v1` thêm trước. Bảng này cũng là định tuyến Traefik. Có đúng sáu service triển khai; các module logic trong tài liệu nghiệp vụ được gom vào sáu service này, không tạo thêm service.

| Nhóm tài nguyên public | Service đích | Ghi chú |
|---|---|---|
| `/api/v1/auth/**`, `/api/v1/admin/auth/**` | `auth-service` | Đăng nhập, phiên, hồ sơ |
| `/api/v1/admin/me` | `auth-service` | Điểm cuối danh tính phiên System Admin (EP-04-07); route chính xác trước prefix admin chung |
| `/api/v1/orgs/**`, `/api/v1/users/**`, `/api/v1/roles/**`, `/api/v1/positions/**`, `/api/v1/permissions/**` | `org-service` | Các tài nguyên MOD-05 |
| `/api/v1/admin/**` trừ `/api/v1/admin/auth/**` và `/api/v1/admin/me`; `/api/v1/billing/**`; `/api/v1/payment/**` | `org-service` | MOD-03 Platform: gói, tenant, hợp đồng, hóa đơn, thanh toán, quản trị và tác vụ vòng đời tenant; giữ nguyên kiểm tra phạm vi System Admin/công khai của từng EP |
| `/api/v1/tenancy/**`; `/api/v1/admin/isolation/**` | `org-service` | MOD-01 kiểm chứng tenancy; middleware cô lập vẫn là thư viện dùng chung, các EP kiểm chứng chạy trong service này |
| `/api/v1/audit-logs/**` | `org-service` | MOD-02 API nhật ký tenant; dùng thành phần ghi audit dùng chung |
| `/api/v1/forms/**` | `form-service` | Bao gồm lĩnh vực/mẫu đơn/trường |
| `/api/v1/workflows/**` | `workflow-service` | MOD-07 |
| `/api/v1/tickets/**`, `/api/v1/delegations/**`, `/api/v1/transfer-requests/**`, `/api/v1/cancel-requests/**` | `ticket-service` | MOD-08 |
| `/api/v1/notifications/**`; `/api/v1/admin/notifications/**` | `ticket-service`; `org-service` | MOD-09: thông báo tenant do ticket-service; thông báo quản trị nền tảng thuộc MOD-03 tại org-service |
| `/api/v1/reports/admin/**` | `org-service` | MOD-10 báo cáo nền tảng, dữ liệu thuộc phạm vi Platform |
| `/api/v1/reports/**` trừ `/api/v1/reports/admin/**` | `ticket-service` | MOD-10 báo cáo tenant, dữ liệu nghiệp vụ đơn |
| `/api/v1/assistant/**` | `rag-service` | Tài liệu tri thức và phiên hỏi đáp |
| Thành phần Common không có prefix riêng | `libs/common` và service sở hữu endpoint | MOD-02 ApiResponse, lỗi, kiểm quyền/audit dùng chung là thư viện; hai API audit được phục vụ bởi org-service |

Ánh xạ từ các nhóm nguồn trong bản contract đã duyệt: `/api/admin/auth/*` → `/api/v1/admin/auth/*`; `/api/t/{code}/auth/*` → `/api/v1/auth/tenants/{code}/*`; `/api/t/auth/*`, `/api/t/me`, `/api/t/profile` → `/api/v1/auth/*`; `/api/t/org-levels`, `/departments`, `/branding` → `/api/v1/orgs/*`; `/api/t/users`, `/roles`, `/positions`, `/permissions` → tài nguyên cấp một dưới `/api/v1`; `/api/t/form-categories` → `/api/v1/forms/categories`; `/api/t/forms/*` → `/api/v1/forms/*`; `/api/t/tickets/*` → `/api/v1/tickets/*`; `/api/t/knowledge/*` và `/api/t/ai/*` → `/api/v1/assistant/*`; các nhóm `/api/t/tickets/{id}/...` và `/api/t/{delegations,transfer-requests,cancel-requests}` → `ticket-service`. Các API MOD-01/02/03/09/10 được gom theo bảng trên vào `org-service` hoặc `ticket-service`; không còn endpoint contract nào ngoài sáu service.

Đường dẫn viết **chữ thường, gạch ngang, danh từ số nhiều** (`/api/v1/forms/categories`); thao tác không phải CRUD là **động từ ở cuối** (`/submit`, `/publish`, `/claim`) — khớp `05` §6.1.

## 1.2. Mã thông báo và phạm vi

| Hạng mục | Quy định | Căn cứ |
|---|---|---|
| Truyền | Tiêu đề `Authorization: Bearer <mã>`. **Không dùng cookie** — miễn nhiễm giả mạo yêu cầu liên trang | `04` §5.4 |
| Thuật toán, thời hạn | HS256, **8 giờ**, không có mã làm mới, không có danh sách thu hồi | `ADR-15`, `NFR-18` |
| Nội dung | `sub` — mã người dùng (`users.id`, hoặc `system_admins.id` ở phạm vi nền tảng) · `tenant` — mã tenant, **chỉ có ở mã thông báo tenant** · `iat`, `exp`. **Không mang danh sách quyền** | `ADR-19`, `CH-13` |
| Phân biệt phạm vi | Có claim `tenant` → phạm vi tenant; không có → phạm vi nền tảng. Dùng mã thông báo sai phạm vi → **403 `MSG-30`** | `BR-13`, `04` §6.3.2 |
| Tập quyền | Tra từ Tenant DB **ở mỗi yêu cầu** qua bộ đệm Caffeine TTL 30–60 giây, **xoá tường minh** khi `EP-05-19` (sửa vai trò), `EP-05-31`, `EP-05-32` (gán vai trò), `EP-05-27`, `EP-05-30`, `EP-05-34` (khoá, xoá mềm, ẩn danh) chạy | `ADR-19`, `FR-28` |
| Đăng xuất | Trình duyệt xoá khoá `sflow.token` **và** gọi `EP-04-02` / `EP-04-10` để ghi nhật ký đăng xuất (`FR-14` kịch bản 2). Mã thông báo cũ vẫn hợp lệ tới hết 8 giờ — hệ quả đã nói thẳng ở `04` §6.1.2 | `FR-14` |

## 1.3. Khung phản hồi

Mọi phản hồi JSON dùng đúng **envelope bốn khoá** đã chốt ở `04` §6.3 — `success`, `data`, `meta`, `error` luôn có mặt. Tài liệu này chốt thêm bốn điểm `04` chưa nói:

1. **`error.fields[].key`** là tên trường của thân yêu cầu (camelCase) với biểu mẫu cấu trúc cố định, và là **`form_fields.field_key` do tenant đặt** với dữ liệu đơn — trình duyệt ánh xạ thẳng sang ô nhập (`04` §6.3.1).
2. **`error.reference`** — mã tham chiếu 8 ký tự, **chỉ có ở lỗi 500**, trùng mã ghi trong nhật ký kỹ thuật kèm MDC tenant. `MSG-50` đã hứa hiện mã này để báo hỗ trợ.
3. **Mã trạng thái thành công:** `200` cho đọc, sửa, thao tác; `201` cho tạo mới kèm `Location`; `202` cho việc chạy nền (khởi tạo tenant, nâng cấp cấu trúc, phục hồi) — `data` trả `id` và trạng thái để hỏi tiến trình. **Không dùng `204`**: xoá thành công trả `200` với `data: null`, để hình dạng phản hồi không có ngoại lệ.
4. **Thao tác xong nhưng thư không gửi được** vẫn là thành công: `200`/`201`, và `data.mailSent = false` để trình duyệt hiện `MSG-52` kèm nút *Gửi lại* (`BR-70`). Không tráo thành lỗi, vì nghiệp vụ chính đã hoàn tất.

```json
{
  "success": true,
  "data": { "id": 118, "username": "tranthib", "mailSent": false },
  "meta": null,
  "error": null
}
```

**Ba ngoại lệ có chủ đích với quy tắc *"hình dạng cố định ở mọi điểm cuối"*** (`04` §6.3.3 quy tắc 1):

| Ngoại lệ | Điểm cuối | Vì sao | Khi lỗi |
|---|---|---|---|
| **Khuôn của cổng thanh toán** | `EP-03-56` IPN | VNPay chỉ hiểu `{"RspCode":"00","Message":"Confirm Success"}`; trả envelope thì cổng coi là lỗi và **gọi lại tối đa 10 lần** | Vẫn khuôn của cổng — bảng mã ở §7.9 |
| **Điểm kiểm tra sức khoẻ** | `EP-01-06` `/actuator/health` | Nằm ngoài `/api/**`, dùng định dạng của Spring Boot Actuator vì bên gọi là UptimeRobot (`04` §7.5), không phải trình duyệt | Định dạng Actuator |
| **Luồng tệp** | Mọi điểm cuối `resp = file` — tải đính kèm, tệp mẫu, xuất bảng tính, tải bản sao lưu | Nội dung là tệp nhị phân | **Envelope JSON bình thường** với đúng mã HTTP — trình duyệt đọc được vì tiêu đề `Content-Type` là `application/json` |

## 1.4. Mã HTTP và `error.code`

`error.code` **luôn là một mã `MSG-*` có thật** ở `02` §15 (`04` §6.3.3 quy tắc 2). Bảy mã HTTP của `04` §6.3.2 giữ nguyên; tài liệu này **thêm `503`** cho trường hợp `04` chưa phân biệt: **dịch vụ ngoài không phản hồi** ở thao tác mà mục đích chính là gọi dịch vụ đó.

| HTTP | Khi nào | `error.code` | Ghi chú |
|---|---|---|---|
| **400** | Sai định dạng, `@Valid` thất bại, vi phạm `validation_rules` | Mã riêng nếu có (`MSG-61` trùng giá trị, `MSG-25` mật khẩu yếu, `MSG-84` tệp…), không thì **`MSG-58`** | `error.fields` **có** |
| **401** | Thiếu mã thông báo, sai chữ ký, quá 8 giờ · sai tài khoản khi đăng nhập | `MSG-16` · `MSG-10` | Bộ chặn Axios **không** điều hướng khi 401 đến từ điểm cuối đăng nhập |
| **403** | Thiếu mã quyền · sai phạm vi · mô-đun ngoài gói · tài khoản khoá · tenant khoá, hết hạn, chấm dứt | `MSG-30` · `MSG-31` · `MSG-12` · `MSG-13`, `-14`, `-15` · `MSG-18` *(chưa tới ngày hiệu lực)* | |
| **404** | Không có bản ghi, **hoặc có nhưng nằm ngoài phạm vi xem của người gọi** | `MSG-32` | Cố ý không phân biệt hai trường hợp để không lộ sự tồn tại (`SCR-53`, `FR-76` kịch bản 2) |
| **409** | Khoá lạc quan thất bại — người khác vừa xử lý; hoặc đối tượng **đã ở trạng thái khác** nên thao tác không còn áp dụng | **`MSG-34`** *(mã chung)*, `MSG-96`, `MSG-97`, `MSG-104`, `MSG-105` | Trình duyệt hiện thông báo rồi **tải lại** |
| **422** | Vi phạm quy tắc nghiệp vụ | Mã riêng của quy tắc — `MSG-55`, `MSG-56`, `MSG-60` → `MSG-116` | Giữ nguyên dữ liệu đang nhập |
| **429** | Vượt hạn mức gói · khoá tạm do dò mật khẩu · vượt giới hạn tần suất | `MSG-40` → `MSG-45`, `MSG-112` · `MSG-11` · **`MSG-17`** | Có tiêu đề `Retry-After` khi là giới hạn tần suất |
| **503** | Dịch vụ ngoài không phản hồi: vùng dữ liệu tenant, thư, cổng thanh toán, mô hình ngôn ngữ | `MSG-51` · `MSG-52` · `MSG-53` · `MSG-57` | Bổ sung so với `04` §6.3.2 — §16 quyết định 3 |
| **500** | Lỗi không lường trước | **`MSG-59`** ở thao tác ghi, `MSG-50` ở thao tác đọc | Có `error.reference`; **không bao giờ** trả vết lỗi, tên bảng, câu truy vấn (`NFR-27`) |

**Phân biệt 403 và 404 khi bị chặn theo dữ liệu.** Đọc **một đối tượng cụ thể** mà người gọi không được xem → **404 `MSG-32`**, như `SCR-53` đã quy định. Gọi **thao tác** trên đối tượng mình xem được nhưng không đủ điều kiện — duyệt khi không được giao bước, xem danh sách đơn vị mình không phụ trách → **403 `MSG-30`** (`04` §4.5).

## 1.5. Phân trang, sắp xếp, tìm kiếm

| Tham số | Quy ước | Căn cứ |
|---|---|---|
| `page` | Đếm **từ 0**, mặc định 0 | Mẫu `04` §6.3.1 |
| `size` | **1 → 100**, mặc định 20. Giao diện dùng 20 · 50 · 100 (`02` §13.4 mục g); bảng thả xuống của chuông thông báo dùng 10. Quá 100 → 400 | `02` §13.4 mục g, SCR-07 |
| `sort` | `trường,asc` hoặc `trường,desc`; lặp được. **Chỉ nhận trường trong danh sách cho phép** của từng điểm cuối — trường lạ → 400, để không lộ tên cột | — |
| `q` | Tìm đồng thời trên **mã và tên**, không phân biệt hoa thường **và dấu** — đúng tính chất của đối chiếu `utf8mb4_0900_ai_ci` (`06` §3.1) | `02` §13.4 mục g |
| Bộ lọc | Tham số truy vấn đặt tên như trường JSON; danh sách nhiều giá trị viết lặp: `status=PENDING&status=REVISION_REQUESTED` | |

Danh sách phân trang trả `meta` `{ page, size, totalElements, totalPages, sort }`. **Danh sách nhỏ có trần cứng** — 5 cấp tổ chức, 38 quyền, cây đơn vị, bước của một quy trình — trả **cả mảng**, `meta: null`. Phân trang **luôn ở máy chủ** (`NFR-04`).

## 1.6. Kiểu dữ liệu và ký hiệu điều kiện

| Kiểu | Trong JSON |
|---|---|
| Tên trường | **camelCase** — `ticketCode`, `assigneeUserId`. Bảng dưới mỗi thân yêu cầu ghi cột tương ứng ở `06` |
| Mã định danh | Số nguyên — `BIGINT` của `06` |
| Liệt kê | **Chuỗi** đúng giá trị ở `02` §9.1 — `"REVISION_REQUESTED"`, không dùng số thứ tự |
| Thời điểm (`DATETIME`) | ISO-8601 **UTC có `Z`** — `"2026-09-29T02:15:00Z"`. Trình duyệt tự đổi sang giờ địa phương |
| Ngày nghiệp vụ (`DATE`) | `"yyyy-MM-dd"`, hiểu theo giờ Việt Nam — hạn hợp đồng, khoảng uỷ quyền |
| Tiền | Số nguyên **VND**, làm tròn đồng, không phần thập phân (`BR-83`) |
| Giá trị rỗng | Trả `null`, không bỏ khoá. `PUT` gửi **đủ** trường của biểu mẫu; `PATCH` chỉ gửi trường đổi |

**Cột *Quyền* ở §2 dùng hai loại ký hiệu.** Loại thứ nhất là 38 mã quyền. Loại thứ hai:

| Ký hiệu | Nghĩa |
|---|---|
| PUBLIC | Không cần mã thông báo |
| SIGNED | Không cần mã thông báo — chỉ tin **chữ ký** trên tham số (liên kết thanh toán, gọi ngược của cổng) |
| SA | Mã thông báo phạm vi nền tảng (tài khoản System Admin đang hoạt động) |
| AUTH | Mã thông báo phạm vi tenant, không đòi mã quyền nào |
| TENANT_ADMIN | Giữ **vai trò hệ thống** (`roles.is_system = true`) — kiểm theo vai trò, không theo mã quyền (`02` §5.8, §11.2) |

Khi cột *Quyền* có `⚙`, tầng nghiệp vụ **kiểm thêm** điều kiện theo dữ liệu — có quyền **chưa đủ** (`04` §4.1, hàng *Nghiệp vụ*):

| Ký hiệu | Điều kiện theo dữ liệu — kiểm ở tầng nghiệp vụ |
|---|---|
| `SELF` | Chỉ bản ghi của chính người gọi |
| `OWNER` | Là người gửi đơn (`tickets.creator_user_id`) |
| `ASSIGNEE` | Là người được giao bước hiện tại (`ticket_steps.assignee_user_id`) — FR-50 kịch bản 4 |
| `CANDIDATE` | Thuộc nhóm ứng viên của bước hàng đợi chung |
| `DEPT_MANAGER` | Thật sự phụ trách đơn vị (`departments.manager_id`) — BR-58, BR-76 |
| `HOLDER_MANAGER` | Là trưởng đơn vị của người đang giữ bước — BR-66 |
| `HOLDER` | Là người đang giữ đơn (được giao bước hiện tại) — người quyết đề nghị huỷ |
| `VIEWER` | Xem được đơn: là người gửi · phụ trách đơn vị của người gửi (VIEW_DEPT) · VIEW_ALL · từng hoặc đang được giao một bước của đơn |
| `SCOPE_DOC` | Tài liệu nằm trong phạm vi truy cập của người gọi — FR-69 |

## 1.7. Khoá lạc quan và chống xử lý trùng

| Tình huống | Cơ chế | Khi thua |
|---|---|---|
| Hai người cùng xử lý một bước (`BR-56`) | Mọi thao tác trên đơn gửi kèm **`version`** đọc được lúc mở đơn; máy chủ so với `tickets.version` | **409 `MSG-96`** kèm ai đã quyết và quyết gì |
| Hai người cùng nhận một việc ở hàng đợi | Khoá dòng `ticket_steps` (`SELECT … FOR UPDATE`) | **409 `MSG-97`** |
| Hai trưởng đơn vị cùng quyết một đề nghị | Chỉ quyết được đề nghị ở `PENDING`, kiểm trong cùng giao dịch | **409 `MSG-105`** |
| Gửi lại khi đơn đã đổi trạng thái | Kiểm `status = REVISION_REQUESTED` và `version` | **409 `MSG-104`** |
| Cổng gọi IPN nhiều lần (`BR-10`) | UNIQUE `payment_transactions.txn_ref`, kiểm trong cùng giao dịch cập nhật | Trả `RspCode 02` *đã xác nhận*, **không cộng hạn hai lần** |
| Sinh mã đơn, con trỏ chia đều | Khoá bi quan trên `code_sequences` và `workflow_steps` (`BR-49`, `BR-45`) | Chờ khoá — không báo lỗi |

## 1.8. Giới hạn tần suất tầng HTTP

Nhóm xác thực và điểm cuối gọi ngược thanh toán cần chặn gọi dồn dập ở tầng HTTP: `BR-18` chỉ khoá **một tài khoản** sau 5 lần sai, còn kẻ dò thử có thể rải trên nhiều tài khoản từ một địa chỉ. Tài liệu này chốt cách làm:

- **Một bộ lọc trong ứng dụng**, đứng trước `JwtAuthFilter`, đếm theo cặp *(địa chỉ IP, nhóm điểm cuối)* trong **cửa sổ cố định**, bộ đếm là một bộ đệm **Caffeine đã có sẵn** trong ngăn xếp. **Không thêm thư viện nào.**
- **Không dùng giới hạn tần suất của Caddy**: bản dựng chuẩn của Caddy không có sẵn chức năng này, phải dựng lại Caddy kèm mô-đun ngoài — thêm một ảnh tự dựng phải bảo trì, đổi lấy thứ ứng dụng làm được với vài chục dòng.
- Bộ đếm nằm trong bộ nhớ nên **mất khi khởi động lại** và **chỉ đúng với một tiến trình** — khớp triển khai một máy ảo của `04` §9. Chạy nhiều bản sao thì phải chuyển bộ đếm ra ngoài; ghi sẵn ở đây làm giới hạn đã biết.
- Vượt ngưỡng → **429**, tiêu đề `Retry-After`, `error.code` **`MSG-17`** *(`02` §15.2)*. Không thay `BR-18`: `BR-18` chặn theo tài khoản, bộ lọc này chặn theo địa chỉ — hai lớp bổ sung nhau.

| Nhóm | Ngưỡng | Điểm cuối |
|---|---|---|
| Đăng nhập · kiểm mã đặt lại · đặt lại mật khẩu | 10 yêu cầu / 1 phút / địa chỉ IP | EP-04-01, EP-04-04, EP-04-05, EP-04-09, EP-04-12, EP-04-13 |
| Gửi liên kết đặt lại mật khẩu | 5 yêu cầu / 15 phút / địa chỉ IP | EP-04-03, EP-04-11 |
| Tạo yêu cầu thanh toán | 10 yêu cầu / 1 phút / địa chỉ IP | EP-03-54 |
| Gọi ngược IPN của cổng | 60 yêu cầu / 1 phút / địa chỉ IP — cổng chỉ gọi lại tối đa 10 lần, cách nhau 5 phút, nên ngưỡng này không bao giờ chặn nhầm cổng thật | EP-03-56 |

## 1.9. Ranh giới hai vùng dữ liệu

| Hướng | Quy tắc | Ngoại lệ đã biết |
|---|---|---|
| Phạm vi tenant → **ghi** Master | **Không có điểm cuối nào** (`CH-15`, `BR-88`) — phép kiểm 6 | Hai lượt ghi **không do điểm cuối nào gây ra mà do cơ chế nền tảng tự làm trong phiên tenant**: tự chuyển `EXPIRED` khi quá hạn (`BR-85`) và ghi bộ đếm `tenant_usages` sau mỗi thao tác có đếm hạn mức (`02` §5.7). Cả hai là **siêu dữ liệu vận hành do nền tảng sở hữu**, không phải dữ liệu tenant — **`BR-88`** gọi tên cả hai |
| Phạm vi tenant → **đọc** Master | Được, **luôn lọc cứng theo mã tenant trong mã thông báo** | `EP-03-50` → `EP-03-52` Tenant Admin xem hợp đồng, hoá đơn của chính mình; bước *tenant tự kéo* hoá đơn (`02` §5.8) |
| Phạm vi nền tảng → **ghi** Tenant DB | **Chỉ bốn thao tác vòng đời** mức cơ sở dữ liệu: khởi tạo (FR-02), xoá dữ liệu sau 90 ngày (FR-03), nâng cấp cấu trúc (FR-08), phục hồi (FR-09) — phép kiểm 6 | **`BR-88`** kể đủ bốn |
| Phạm vi nền tảng → **đọc** Tenant DB | Chỉ `EP-01-05` đối chiếu trùng tên ở `SCR-28` và phép thử kết nối `EP-03-18` | — |

Trong kiến trúc Phase 2 hiện hành, *Master DB* trong contract nghĩa là schema `public` của PostgreSQL; *Tenant DB* nghĩa là schema `tenant_<code>` trong cùng database. Các nguyên tắc truy cập ở bảng trên vẫn giữ nguyên, nhưng cách cấp phát dữ liệu đã đổi từ tạo database MySQL riêng sang tạo schema PostgreSQL. DDL và thuật toán ở tài liệu thiết kế cũ chỉ áp dụng sau khi được chuyển đổi và duyệt theo `06`.

## 1.10. Tệp tải lên và tải xuống

| Hạng mục | Quy định | Căn cứ |
|---|---|---|
| Tải lên | `multipart/form-data`, phần tệp tên `file`. Máy chủ kiểm **đuôi**, **kiểu nội dung thật** bằng Apache Tika, **dung lượng**, rồi mới lưu | `ADR-16`, `NFR-19` |
| Giới hạn | Ảnh đại diện: `jpg`, `jpeg`, `png` ≤ 2 MB · logo: `png`, `jpg`, `jpeg`, `svg` ≤ 1 MB, cạnh dài ≤ 1024 px (`EP-05-40`) · tệp đính kèm: theo `validation_rules` của trường `FILE` · tài liệu tri thức: `pdf`, `docx`, `txt`, `xlsx` ≤ 20 MB · tệp nhập nhân viên: `xlsx` ≤ 2 MB, ≤ 500 dòng · tệp bản sao: `.sql`, `.zip` | `02` SCR-06, 37, 42, 62, 65, 23 |
| Tải xuống | **Luôn qua điểm cuối có kiểm quyền**, không phục vụ tĩnh. Tiêu đề `Content-Disposition: attachment; filename*=UTF-8''…` và `X-Content-Type-Options: nosniff` | `FR-57`, `NFR-10` |
| Bảng tính | Apache POI chế độ ghi theo luồng — không dựng cả bảng tính trong bộ nhớ | `FR-67`, `TD-12` |
| **PDF** | **Sinh ở trình duyệt** bằng jsPDF từ dữ liệu JSON — in đơn, hoá đơn, biên bản kiểm chứng, sơ đồ. Ngăn xếp chỉ có jsPDF phía trình duyệt (`03` §3.1), không có thư viện PDF phía máy chủ — và không cần thêm | `FR-26`, `TD-13` |

## 1.11. Ngôn ngữ, mô-đun theo gói, hạn mức

- **Ngôn ngữ phản hồi** theo tiêu đề `Accept-Language` (`vi` hoặc `en`) mà trình duyệt gắn ở mọi yêu cầu (`04` §5.4). **Ngôn ngữ thư** theo `users.language` của **người nhận**, không theo người gọi (`BR-69`).
- **Mô-đun ngoài gói** (`FR-75`): mọi điểm cuối của MOD-11 bị chặn khi `service_packages.features_json` tắt `ai`; báo cáo tenant (`EP-10-07` → `EP-10-10`) bị chặn khi tắt `report`. Chặn → **403 `MSG-31`**. Chặn ở máy chủ là lớp thật; ẩn menu chỉ là lớp trải nghiệm (`04` §5.5).
- **Hạn mức gói** (`FR-74`) kiểm **trước khi tạo** bất cứ thứ gì có đếm: nhân viên, đơn vị, dung lượng tệp, mẫu đơn xuất bản, đơn gửi trong tháng, lượt hỏi trợ lý. Vượt → **429** với `MSG-40` → `MSG-45`.

## 1.12. Cách đọc đặc tả chi tiết §4 → §14

Quyền, FR, SCR của từng điểm cuối **đã ở §2** — mục chi tiết không chép lại. Mỗi module viết theo hai khuôn:

- **Khuôn gọn** — một dòng trong bảng, mã in đậm `**EP-…**`: dành cho điểm cuối CRUD mà quy ước chung đã nói gần hết. Ghi tham số, thân yêu cầu, phản hồi và lỗi riêng.
- **Khuôn đủ** — một mục tiêu đề riêng `EP-… ·`: dành cho điểm cuối có thuật toán, có nhiều nhánh lỗi, hoặc là trọng tâm học thuật. Ghi mục đích, điều kiện, thân yêu cầu, các bước xử lý, phản hồi mẫu, bảng lỗi.

Lỗi chung của §1.4 — 400 sai định dạng, 401, 403 thiếu quyền, 404 không có bản ghi, 500 — **không ghi lại** ở từng điểm cuối. Bảng *Thân yêu cầu* có cột **Cột** trỏ về `06`: kiểu, độ dài và `CHECK` sinh thẳng từ `dbspec.py`, nên ràng buộc ở API **không thể lệch** ràng buộc ở cơ sở dữ liệu. Ràng buộc chỉ có ở giao diện — biểu thức chính quy, khoảng độ dài — lấy từ mục *d* của màn hình ở `02` §14 và ghi thêm dưới bảng.

## 1.13. Hợp đồng máy đọc được

Mã nguồn sinh đặc tả **OpenAPI** bằng springdoc (`03` §3.2) và Swagger UI cho Hội đồng bấm thử. **Tài liệu này là nguồn chân lý; OpenAPI sinh từ mã phải khớp nó**, không ngược lại. Tên lớp, tên DTO theo `05` §6.1: `SubmitTicketRequest`, `TicketDetailResponse`. Contract tài liệu bao phủ 244 endpoint và các phép kiểm FR/SCR/CRUD ở §3 báo 0 lệch. Phase 2 đã khai báo đủ 243 route nghiệp vụ theo §2.2 vào sáu service; endpoint còn lại là `/actuator/health`. Các route đang là khung contract, một số request/response vẫn dùng object tổng quát và trả 501, nên FE chưa nên sinh client từ Swagger như schema cuối cho tới khi DTO của từng EP được đối chiếu với bảng thân/phản hồi ở §4 → §14.

---

# 2. DANH MỤC ĐIỂM CUỐI

## 2.1. Tổng hợp

| Module | Nền tảng `/api/v1/admin` | Tenant `/api/v1` theo tài nguyên | Trước đăng nhập `/api/v1/auth/tenants/{code}` | Thanh toán `/api/v1/payment` | Vận hành `/actuator` | Tổng |
|---|---:|---:|---:|---:|---:|---:|
| **MOD-01** Tenancy | 2 | 3 | · | · | 1 | **6** |
| **MOD-02** Common | · | 2 | · | · | · | **2** |
| **MOD-09** Notification | · | 4 | · | · | · | **4** |
| **MOD-03** Platform | 49 | 3 | · | 4 | · | **56** |
| **MOD-05** Organization | · | 41 | · | · | · | **41** |
| **MOD-04** Auth | 7 | 9 | 5 | · | · | **21** |
| **MOD-07** Workflow | · | 20 | · | · | · | **20** |
| **MOD-06** FormTemplate | · | 19 | · | · | · | **19** |
| **MOD-08** Ticket | · | 46 | · | · | · | **46** |
| **MOD-10** Report | 5 | 5 | · | · | · | **10** |
| **MOD-11** Assistant | · | 19 | · | · | · | **19** |
| **Tổng** | **63** | **171** | **5** | **4** | **1** | **244** |

## 2.2. Danh mục theo module

Cột **Quyền**: mã quyền trong 38 quyền (`01` Phụ lục A.1), hoặc một điều kiện ở §1.6. `⚙` = thêm điều kiện theo dữ liệu kiểm ở tầng nghiệp vụ. *Lọc theo* = quyền không chặn cả điểm cuối mà quyết định **phần dữ liệu** trả về.

### MOD-01 · Tenancy — 6 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-01-01 | `GET` | `/api/v1/tenancy/isolation-check` | Khối ① — vùng dữ liệu đang phục vụ phiên | TENANT_ADMIN | FR-76 | SCR-28 |
| EP-01-02 | `GET` | `/api/v1/tenancy/isolation-check/probe` | Khối ② — thử đọc một định danh của tenant khác | TENANT_ADMIN | FR-76 | SCR-28 |
| EP-01-03 | `GET` | `/api/v1/tenancy/{code}/isolation-check` | Khối ③ — gọi lại với mã tenant giả trên đường dẫn | TENANT_ADMIN | FR-76, FR-13 | SCR-28 |
| EP-01-04 | `GET` | `/api/v1/admin/isolation/pools` | Khối ① phạm vi nền tảng — bể kết nối tenant đang mở | SA | FR-76 | SCR-28 |
| EP-01-05 | `GET` | `/api/v1/admin/isolation/name-collision` | Khối ④ — đối chiếu trùng mã đơn vị, tên đăng nhập giữa các tenant | SA | FR-76 | SCR-28 |
| EP-01-06 | `GET` | `/actuator/health` | Sức khoẻ ứng dụng cho UptimeRobot — chỉ trạng thái, chi tiết bể kết nối cần tài khoản SA | PUBLIC | — | — |

### MOD-02 · Common — 2 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-02-01 | `GET` | `/api/v1/audit-logs` | Tra cứu nhật ký hoạt động tenant | `AUDIT_VIEW` | FR-77 | SCR-38 |
| EP-02-02 | `GET` | `/api/v1/audit-logs/export` | Xuất nhật ký tenant đúng bộ lọc | `AUDIT_VIEW` | FR-77, FR-67 | SCR-38 |

### MOD-09 · Notification — 4 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-09-01 | `GET` | `/api/v1/notifications` | Danh sách thông báo của chính mình | AUTH ⚙ SELF | FR-59, FR-61 | SCR-07, SCR-08 |
| EP-09-02 | `GET` | `/api/v1/notifications/unread-count` | Số thông báo chưa đọc — trình duyệt hỏi mỗi 60 giây | AUTH ⚙ SELF | FR-59 | SCR-08 |
| EP-09-03 | `PATCH` | `/api/v1/notifications/{id}/read` | Đánh dấu một thông báo đã đọc | AUTH ⚙ SELF | FR-59 | SCR-07 |
| EP-09-04 | `POST` | `/api/v1/notifications/read-all` | Đánh dấu tất cả đã đọc | AUTH ⚙ SELF | FR-59 | SCR-07 |

### MOD-03 · Platform — 56 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-03-01 | `GET` | `/api/v1/admin/packages` | Danh sách gói dịch vụ kèm số hợp đồng tham chiếu | SA | FR-01 | SCR-11, SCR-14, SCR-16 |
| EP-03-02 | `GET` | `/api/v1/admin/packages/{id}` | Chi tiết một gói | SA | FR-01 | SCR-12 |
| EP-03-03 | `POST` | `/api/v1/admin/packages` | Tạo gói dịch vụ | SA | FR-01 | SCR-12 |
| EP-03-04 | `PUT` | `/api/v1/admin/packages/{id}` | Sửa gói dịch vụ | SA | FR-01 | SCR-12 |
| EP-03-05 | `PATCH` | `/api/v1/admin/packages/{id}/status` | Ngừng bán hoặc bán lại gói | SA | FR-01 | SCR-11, SCR-12-M1 |
| EP-03-06 | `DELETE` | `/api/v1/admin/packages/{id}` | Xoá gói chưa có hợp đồng tham chiếu | SA | FR-01 | SCR-11 |
| EP-03-07 | `POST` | `/api/v1/admin/packages/{id}/limit-impact` | Xem trước tenant sẽ vượt nếu giảm hạn mức gói | SA | FR-01 | SCR-12 |
| EP-03-08 | `GET` | `/api/v1/admin/tenants` | Danh sách doanh nghiệp | SA | FR-03, FR-02 | SCR-13 |
| EP-03-09 | `GET` | `/api/v1/admin/tenants/code-availability` | Kiểm mã doanh nghiệp còn trống | SA | FR-02 | SCR-14 |
| EP-03-10 | `POST` | `/api/v1/admin/tenants` | Khởi tạo doanh nghiệp — cấp phát vùng dữ liệu lúc chạy | SA | FR-02 | SCR-14 |
| EP-03-11 | `GET` | `/api/v1/admin/tenants/{id}` | Chi tiết doanh nghiệp — năm tab | SA | FR-03, FR-07 | SCR-15 |
| EP-03-12 | `PUT` | `/api/v1/admin/tenants/{id}` | Sửa thông tin doanh nghiệp — mã không sửa được | SA | FR-03 | SCR-15 |
| EP-03-13 | `GET` | `/api/v1/admin/tenants/{id}/provisioning` | Tiến trình 6 bước con của lần khởi tạo | SA | FR-02 | SCR-14, SCR-15-M2 |
| EP-03-14 | `POST` | `/api/v1/admin/tenants/{id}/retry-provision` | Chạy lại khởi tạo từ bước lỗi | SA | FR-02 | SCR-15-M2, SCR-13 |
| EP-03-15 | `POST` | `/api/v1/admin/tenants/{id}/reset-provision` | Xoá dấu vết khởi tạo dở rồi chạy lại từ đầu | SA | FR-02 | SCR-15-M2 |
| EP-03-16 | `PATCH` | `/api/v1/admin/tenants/{id}/status` | Tạm khoá · mở khoá · chấm dứt | SA | FR-03 | SCR-15-M1, SCR-13, SCR-15 |
| EP-03-17 | `DELETE` | `/api/v1/admin/tenants/{id}/data` | Xoá vùng dữ liệu của tenant đã chấm dứt đủ 90 ngày | SA | FR-03 | SCR-15-M3 |
| EP-03-18 | `POST` | `/api/v1/admin/tenants/{id}/connection-test` | Thử mở kết nối tới vùng dữ liệu | SA | FR-02 | SCR-15 |
| EP-03-19 | `GET` | `/api/v1/admin/tenants/{id}/usage` | Mức sử dụng 6 hạn mức theo tháng của một tenant | SA | FR-07 | SCR-15, SCR-21 |
| EP-03-20 | `GET` | `/api/v1/admin/tenants/{id}/subscriptions` | Lịch sử kỳ hợp đồng | SA | FR-04 | SCR-16, SCR-15 |
| EP-03-21 | `POST` | `/api/v1/admin/tenants/{id}/subscriptions` | Tạo kỳ hợp đồng mới — gia hạn hoặc đổi gói | SA | FR-04 | SCR-16 |
| EP-03-22 | `GET` | `/api/v1/admin/tenants/{id}/package-fit` | Đối chiếu mức đang dùng với hạn mức của gói định chuyển | SA | FR-04 | SCR-16, SCR-16-M1 |
| EP-03-23 | `GET` | `/api/v1/admin/tenants/{id}/package-suggestion` | Gợi ý gói nhỏ nhất đáp ứng mức đang dùng | SA | FR-07, FR-04 | SCR-21 |
| EP-03-24 | `GET` | `/api/v1/admin/invoices` | Danh sách hoá đơn | SA | FR-05, FR-65 | SCR-17 |
| EP-03-25 | `POST` | `/api/v1/admin/invoices` | Lập hoá đơn cho một kỳ hợp đồng | SA | FR-05 | SCR-17-M1, SCR-16, SCR-15 |
| EP-03-26 | `GET` | `/api/v1/admin/invoices/export` | Xuất danh sách hoá đơn đúng bộ lọc | SA | FR-67 | SCR-17 |
| EP-03-27 | `GET` | `/api/v1/admin/invoices/{id}` | Chi tiết hoá đơn kèm các lần thử thanh toán | SA | FR-05, FR-06 | SCR-18 |
| EP-03-28 | `POST` | `/api/v1/admin/invoices/{id}/resend-mail` | Gửi lại thư thanh toán MAIL-08 | SA | FR-05, FR-60 | SCR-17, SCR-18 |
| EP-03-29 | `POST` | `/api/v1/admin/invoices/{id}/cancel` | Huỷ hoá đơn chưa thu | SA | FR-05 | SCR-17, SCR-18 |
| EP-03-30 | `POST` | `/api/v1/admin/invoices/{id}/mark-paid` | Đánh dấu đã thu thủ công — đối soát khi cổng không gọi ngược | SA | FR-06 | SCR-17, SCR-18 |
| EP-03-31 | `GET` | `/api/v1/admin/invoices/{id}/payment-link` | Liên kết thanh toán có chữ ký để sao chép | SA | FR-06 | SCR-18 |
| EP-03-32 | `GET` | `/api/v1/admin/usages` | Sáu hạn mức cạnh mức đã dùng của mọi tenant | SA | FR-07 | SCR-21 |
| EP-03-33 | `GET` | `/api/v1/admin/usages/export` | Xuất bảng mức sử dụng đúng bộ lọc | SA | FR-07, FR-67 | SCR-21 |
| EP-03-34 | `GET` | `/api/v1/admin/schema/versions` | Phiên bản cấu trúc của từng tenant và phiên bản đích | SA | FR-08 | SCR-22 |
| EP-03-35 | `POST` | `/api/v1/admin/schema/upgrades` | Chạy nâng cấp cấu trúc cho các tenant đã chọn — lỗi không lan | SA | FR-08 | SCR-22 |
| EP-03-36 | `GET` | `/api/v1/admin/schema/upgrades` | Kết quả từng tenant của các lần chạy nâng cấp | SA | FR-08 | SCR-22 |
| EP-03-37 | `GET` | `/api/v1/admin/tenants/{id}/backups` | Lịch sử bản sao lưu của một tenant | SA | FR-09 | SCR-23 |
| EP-03-38 | `POST` | `/api/v1/admin/tenants/{id}/backups` | Sao lưu ngay | SA | FR-09 | SCR-23 |
| EP-03-39 | `GET` | `/api/v1/admin/backups/{id}/file` | Tải tệp bản sao | SA | FR-09 | SCR-23 |
| EP-03-40 | `POST` | `/api/v1/admin/tenants/{id}/restore/inspect` | Đọc phần đầu tệp bản sao trước khi phục hồi | SA | FR-09 | SCR-23 |
| EP-03-41 | `POST` | `/api/v1/admin/tenants/{id}/restore` | Phục hồi — ghi đè toàn bộ vùng dữ liệu, xác nhận hai bước | SA | FR-09 | SCR-23-M1 |
| EP-03-42 | `GET` | `/api/v1/admin/audit-logs` | Tra cứu nhật ký nền tảng | SA | FR-10 | SCR-24 |
| EP-03-43 | `GET` | `/api/v1/admin/audit-logs/export` | Xuất nhật ký nền tảng đúng bộ lọc | SA | FR-10, FR-67 | SCR-24 |
| EP-03-44 | `GET` | `/api/v1/admin/system-admins` | Danh sách tài khoản quản trị nền tảng | SA | FR-11 | SCR-25 |
| EP-03-45 | `POST` | `/api/v1/admin/system-admins` | Tạo tài khoản quản trị nền tảng | SA | FR-11 | SCR-25 |
| EP-03-46 | `PATCH` | `/api/v1/admin/system-admins/{id}/status` | Khoá, mở khoá tài khoản quản trị | SA | FR-11 | SCR-25 |
| EP-03-47 | `POST` | `/api/v1/admin/system-admins/{id}/unlock-login` | Gỡ khoá tạm do dò mật khẩu | SA | FR-11, FR-18 | SCR-25 |
| EP-03-48 | `POST` | `/api/v1/admin/system-admins/{id}/reset-password` | Đặt lại mật khẩu tài khoản quản trị, gửi MAIL-07 | SA | FR-11 | SCR-25 |
| EP-03-49 | `GET` | `/api/v1/admin/notifications` | Cảnh báo nền tảng cho System Admin — tính từ dữ liệu Master, không lưu trạng thái đã đọc | SA | FR-59 | SCR-07, SCR-08 |
| EP-03-50 | `GET` | `/api/v1/billing/subscriptions` | Tenant Admin xem kỳ hợp đồng của chính doanh nghiệp | TENANT_ADMIN | FR-04 | SCR-66 |
| EP-03-51 | `GET` | `/api/v1/billing/invoices` | Tenant Admin xem hoá đơn của chính doanh nghiệp | TENANT_ADMIN | FR-05 | SCR-66 |
| EP-03-52 | `GET` | `/api/v1/billing/invoices/{invoiceNo}` | Chi tiết một hoá đơn kèm liên kết thanh toán có chữ ký | TENANT_ADMIN | FR-05, FR-06 | SCR-66, SCR-19 |
| EP-03-53 | `GET` | `/api/v1/payment/invoices/{invoiceNo}` | Trang thanh toán — đọc đúng một hoá đơn bằng liên kết có chữ ký | SIGNED | FR-06 | SCR-19 |
| EP-03-54 | `POST` | `/api/v1/payment/invoices/{invoiceNo}/create-url` | Sinh địa chỉ chuyển hướng sang cổng, ký HMAC-SHA512 | SIGNED | FR-06 | SCR-19 |
| EP-03-55 | `GET` | `/api/v1/payment/vnpay-return` | Người dùng quay về — chỉ để HIỂN THỊ, không ghi sổ | PUBLIC | FR-06 | SCR-20 |
| EP-03-56 | `GET` | `/api/v1/payment/vnpay-ipn` | Cổng gọi ngược IPN — nguồn chân lý duy nhất, chịu gọi lặp | SIGNED | FR-06 | SCR-18, SCR-20 |

### MOD-05 · Organization — 41 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-05-01 | `GET` | `/api/v1/orgs/levels` | Danh sách cấp tổ chức | `ORG_VIEW` | FR-19 | SCR-30, SCR-31-M1 |
| EP-05-02 | `POST` | `/api/v1/orgs/levels` | Thêm cấp tổ chức | `ORG_LEVEL_EDIT` | FR-19 | SCR-30 |
| EP-05-03 | `PUT` | `/api/v1/orgs/levels/{id}` | Sửa tên cấp tổ chức | `ORG_LEVEL_EDIT` | FR-19 | SCR-30 |
| EP-05-04 | `PUT` | `/api/v1/orgs/levels/order` | Đổi thứ tự cấp tổ chức | `ORG_LEVEL_EDIT` | FR-19 | SCR-30 |
| EP-05-05 | `DELETE` | `/api/v1/orgs/levels/{id}` | Xoá cấp tổ chức chưa có đơn vị | `ORG_LEVEL_EDIT` | FR-19 | SCR-30 |
| EP-05-06 | `GET` | `/api/v1/orgs/departments` | Danh sách đơn vị dạng bảng | `ORG_VIEW` | FR-20 | SCR-31 |
| EP-05-07 | `GET` | `/api/v1/orgs/departments/tree` | Cây đơn vị kèm trưởng, phó, số nhân viên, số đơn vị con | `ORG_VIEW` | FR-20, FR-26 | SCR-31, SCR-36, SCR-35, SCR-47, SCR-62, SCR-65 |
| EP-05-08 | `POST` | `/api/v1/orgs/departments` | Thêm đơn vị | `ORG_EDIT` | FR-20, FR-74 | SCR-31-M1, SCR-31 |
| EP-05-09 | `PUT` | `/api/v1/orgs/departments/{id}` | Sửa đơn vị, đổi trưởng và phó | `ORG_EDIT` | FR-20 | SCR-31-M1, SCR-31 |
| EP-05-10 | `PATCH` | `/api/v1/orgs/departments/{id}/parent` | Kéo thả đổi đơn vị cha cho cả nhánh | `ORG_EDIT` | FR-20 | SCR-31 |
| EP-05-11 | `DELETE` | `/api/v1/orgs/departments/{id}` | Xoá đơn vị không còn nhân viên và đơn vị con | `ORG_EDIT` | FR-20 | SCR-31-M2 |
| EP-05-12 | `GET` | `/api/v1/positions` | Danh mục chức danh kèm vai trò mặc định | `POSITION_VIEW` | FR-21 | SCR-32, SCR-36, SCR-47, SCR-65 |
| EP-05-13 | `POST` | `/api/v1/positions` | Thêm chức danh | `POSITION_EDIT` | FR-21 | SCR-32 |
| EP-05-14 | `PUT` | `/api/v1/positions/{id}` | Sửa chức danh, thứ bậc và vai trò mặc định | `POSITION_EDIT` | FR-21 | SCR-32 |
| EP-05-15 | `DELETE` | `/api/v1/positions/{id}` | Xoá chức danh không còn người giữ | `POSITION_EDIT` | FR-21 | SCR-32 |
| EP-05-16 | `GET` | `/api/v1/roles` | Danh sách vai trò kèm số người giữ, số quyền | `ROLE_VIEW` | FR-22 | SCR-33, SCR-36, SCR-36-M1, SCR-32, SCR-47, SCR-62 |
| EP-05-17 | `GET` | `/api/v1/roles/{id}` | Một vai trò kèm tập mã quyền | `ROLE_VIEW` | FR-22 | SCR-34 |
| EP-05-18 | `POST` | `/api/v1/roles` | Tạo vai trò từ tổ hợp trong 38 quyền | `ROLE_EDIT` | FR-22 | SCR-34 |
| EP-05-19 | `PUT` | `/api/v1/roles/{id}` | Sửa vai trò và tập quyền — hiệu lực ngay | `ROLE_EDIT` | FR-22, FR-28 | SCR-34 |
| EP-05-20 | `DELETE` | `/api/v1/roles/{id}` | Xoá vai trò không còn người giữ | `ROLE_EDIT` | FR-22 | SCR-33 |
| EP-05-21 | `GET` | `/api/v1/permissions` | 38 quyền gom 9 nhóm — chỉ đọc | `ROLE_VIEW` | FR-22 | SCR-34 |
| EP-05-22 | `GET` | `/api/v1/users` | Danh sách nhân viên | `USER_VIEW` | FR-23 | SCR-35, SCR-31, SCR-31-M1, SCR-47 |
| EP-05-23 | `GET` | `/api/v1/users/export` | Xuất danh sách nhân viên đúng bộ lọc | `USER_VIEW` | FR-23, FR-67 | SCR-35 |
| EP-05-24 | `GET` | `/api/v1/users/{id}` | Hồ sơ một nhân viên | `USER_VIEW` | FR-23 | SCR-36 |
| EP-05-25 | `POST` | `/api/v1/users` | Tạo tài khoản nhân viên, gửi MAIL-07 | `USER_CREATE` | FR-23, FR-74 | SCR-36, SCR-35 |
| EP-05-26 | `PUT` | `/api/v1/users/{id}` | Sửa hồ sơ nhân viên | `USER_EDIT` | FR-23 | SCR-36 |
| EP-05-27 | `PATCH` | `/api/v1/users/{id}/status` | Khoá, mở khoá tài khoản | `USER_LOCK` | FR-25 | SCR-35-M1, SCR-35, SCR-36 |
| EP-05-28 | `POST` | `/api/v1/users/{id}/unlock-login` | Gỡ khoá tạm do dò mật khẩu | `USER_LOCK` | FR-25, FR-18 | SCR-35 |
| EP-05-29 | `POST` | `/api/v1/users/{id}/reset-password` | Đặt lại mật khẩu cho nhân viên, gửi MAIL-07 | `USER_RESET_PASSWORD` | FR-23 | SCR-36-M2, SCR-35, SCR-36 |
| EP-05-30 | `DELETE` | `/api/v1/users/{id}` | Xoá mềm nhân viên | `USER_EDIT` | FR-23 | SCR-36-M3 |
| EP-05-31 | `PUT` | `/api/v1/users/{id}/roles` | Gán vai trò cho một người — hiệu lực ngay | `ROLE_EDIT` | FR-24, FR-28 | SCR-36-M1, SCR-36 |
| EP-05-32 | `POST` | `/api/v1/users/role-assignments` | Gán vai trò hàng loạt — thêm vào hoặc thay thế | `ROLE_EDIT` | FR-24 | SCR-35, SCR-36-M1 |
| EP-05-33 | `GET` | `/api/v1/users/{id}/personal-data` | Xuất dữ liệu cá nhân của một nhân viên | `USER_EDIT` | FR-79 | SCR-36-M4 |
| EP-05-34 | `POST` | `/api/v1/users/{id}/anonymize` | Ẩn danh dữ liệu cá nhân tại chỗ, giữ nhật ký | `USER_EDIT` | FR-79 | SCR-36-M5 |
| EP-05-35 | `GET` | `/api/v1/users/import/template` | Tệp mẫu nhập nhân viên theo danh mục hiện tại | `USER_CREATE` | FR-80 | SCR-65 |
| EP-05-36 | `POST` | `/api/v1/users/import/preview` | Đọc và kiểm tệp — chưa ghi gì | `USER_CREATE` | FR-80 | SCR-65 |
| EP-05-37 | `POST` | `/api/v1/users/import` | Nhập hàng loạt trong một giao dịch, kiểm hạn mức trước | `USER_CREATE` | FR-80, FR-74 | SCR-65 |
| EP-05-38 | `GET` | `/api/v1/orgs/branding` | Đọc cấu hình nhận diện để sửa | `BRANDING_EDIT` | FR-27 | SCR-37 |
| EP-05-39 | `PUT` | `/api/v1/orgs/branding` | Lưu màu chủ đạo và tên hiển thị | `BRANDING_EDIT` | FR-27 | SCR-37 |
| EP-05-40 | `PUT` | `/api/v1/orgs/branding/logo` | Tải logo lên | `BRANDING_EDIT` | FR-27 | SCR-37 |
| EP-05-41 | `DELETE` | `/api/v1/orgs/branding` | Khôi phục nhận diện mặc định của nền tảng | `BRANDING_EDIT` | FR-27 | SCR-37 |

### MOD-04 · Auth — 21 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-04-01 | `POST` | `/api/v1/admin/auth/login` | Đăng nhập phạm vi nền tảng | PUBLIC | FR-12, FR-18 | SCR-01 |
| EP-04-02 | `POST` | `/api/v1/admin/auth/logout` | Đăng xuất phạm vi nền tảng — ghi nhật ký | SA | FR-14 | SCR-08 |
| EP-04-03 | `POST` | `/api/v1/admin/auth/forgot-password` | Gửi liên kết đặt lại mật khẩu — nền tảng | PUBLIC | FR-16 | SCR-03 |
| EP-04-04 | `POST` | `/api/v1/admin/auth/reset-password/verify` | Kiểm mã đặt lại trước khi hiện biểu mẫu — nền tảng | PUBLIC | FR-16 | SCR-04 |
| EP-04-05 | `POST` | `/api/v1/admin/auth/reset-password` | Đặt mật khẩu mới bằng mã dùng một lần — nền tảng | PUBLIC | FR-16 | SCR-04 |
| EP-04-06 | `POST` | `/api/v1/admin/auth/change-password` | Đổi mật khẩu của chính mình — nền tảng | SA ⚙ SELF | FR-15 | SCR-05 |
| EP-04-07 | `GET` | `/api/v1/admin/me` | Danh tính phiên nền tảng cho khung ứng dụng | SA ⚙ SELF | FR-12 | SCR-08 |
| EP-04-08 | `GET` | `/api/v1/auth/tenants/{code}/login-info` | Nhận diện doanh nghiệp cho màn đăng nhập — không lộ trạng thái | PUBLIC | FR-13, FR-27 | SCR-02 |
| EP-04-09 | `POST` | `/api/v1/auth/tenants/{code}/login` | Đăng nhập tenant và xác lập ngữ cảnh | PUBLIC | FR-13, FR-18, FR-03 | SCR-02 |
| EP-04-10 | `POST` | `/api/v1/auth/logout` | Đăng xuất tenant — ghi nhật ký | AUTH ⚙ SELF | FR-14 | SCR-08 |
| EP-04-11 | `POST` | `/api/v1/auth/tenants/{code}/forgot-password` | Gửi liên kết đặt lại mật khẩu — tenant | PUBLIC | FR-16 | SCR-03 |
| EP-04-12 | `POST` | `/api/v1/auth/tenants/{code}/reset-password/verify` | Kiểm mã đặt lại trước khi hiện biểu mẫu — tenant | PUBLIC | FR-16 | SCR-04 |
| EP-04-13 | `POST` | `/api/v1/auth/tenants/{code}/reset-password` | Đặt mật khẩu mới bằng mã dùng một lần — tenant | PUBLIC | FR-16 | SCR-04 |
| EP-04-14 | `POST` | `/api/v1/auth/change-password` | Đổi mật khẩu của chính mình, gồm biến thể ép đổi lần đầu | AUTH ⚙ SELF | FR-15 | SCR-05 |
| EP-04-15 | `GET` | `/api/v1/auth/me` | Danh tính, tập quyền, mô-đun của gói và nhận diện — dựng menu | AUTH ⚙ SELF | FR-28, FR-75, FR-27, FR-78 | SCR-08, SCR-09, SCR-05 |
| EP-04-16 | `GET` | `/api/v1/auth/profile` | Hồ sơ cá nhân | AUTH ⚙ SELF | FR-17 | SCR-06 |
| EP-04-17 | `PUT` | `/api/v1/auth/profile` | Sửa điện thoại, giới tính, ngày sinh, ngôn ngữ | AUTH ⚙ SELF | FR-17, FR-78 | SCR-06 |
| EP-04-18 | `PUT` | `/api/v1/auth/profile/avatar` | Tải ảnh đại diện | AUTH ⚙ SELF | FR-17 | SCR-06 |
| EP-04-19 | `DELETE` | `/api/v1/auth/profile/avatar` | Xoá ảnh đại diện | AUTH ⚙ SELF | FR-17 | SCR-06 |
| EP-04-20 | `PUT` | `/api/v1/auth/profile/language` | Đổi ngôn ngữ giao diện và thư — áp dụng ngay | AUTH ⚙ SELF | FR-78 | SCR-08, SCR-06 |
| EP-04-21 | `POST` | `/api/v1/auth/profile/privacy-notice-ack` | Ghi nhận đã đọc thông báo xử lý dữ liệu cá nhân | AUTH ⚙ SELF | — | SCR-06 |

### MOD-07 · Workflow — 20 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-07-01 | `GET` | `/api/v1/workflows` | Danh sách quy trình kèm số mẫu đơn tham chiếu | `WORKFLOW_VIEW` hoặc `FORM_EDIT` | FR-36, FR-40 | SCR-45, SCR-41 |
| EP-07-02 | `GET` | `/api/v1/workflows/{id}` | Một quy trình kèm bước và điều kiện | `WORKFLOW_VIEW` | FR-36, FR-37 | SCR-46, SCR-47, SCR-48 |
| EP-07-03 | `POST` | `/api/v1/workflows` | Tạo quy trình nháp | `WORKFLOW_EDIT` | FR-36 | SCR-45 |
| EP-07-04 | `PUT` | `/api/v1/workflows/{id}` | Sửa tên, mô tả quy trình | `WORKFLOW_EDIT` | FR-36 | SCR-46 |
| EP-07-05 | `DELETE` | `/api/v1/workflows/{id}` | Xoá quy trình nháp chưa được mẫu đơn nào gán | `WORKFLOW_EDIT` | FR-36 | SCR-45 |
| EP-07-06 | `POST` | `/api/v1/workflows/{id}/duplicate` | Nhân bản quy trình kèm bước, điều kiện, luật chọn | `WORKFLOW_EDIT` | FR-36 | SCR-45 |
| EP-07-07 | `POST` | `/api/v1/workflows/{id}/archive` | Lưu trữ quy trình đã xuất bản | `WORKFLOW_EDIT` | FR-36 | SCR-45 |
| EP-07-08 | `GET` | `/api/v1/workflows/{id}/forms` | Mẫu đơn đang gán quy trình này | `WORKFLOW_VIEW` hoặc `FORM_VIEW` | FR-36, FR-40 | SCR-45 |
| EP-07-09 | `GET` | `/api/v1/workflows/{id}/validation` | Chạy 7 mục kiểm tra hợp lệ trước khi xuất bản | `WORKFLOW_EDIT` hoặc `WORKFLOW_PUBLISH` | FR-42 | SCR-46-M1 |
| EP-07-10 | `POST` | `/api/v1/workflows/{id}/publish` | Xuất bản quy trình | `WORKFLOW_PUBLISH` | FR-42 | SCR-46-M1 |
| EP-07-11 | `GET` | `/api/v1/workflows/{id}/diagram` | Mô hình hiển thị cho sơ đồ tự sinh — chỉ xem | `WORKFLOW_VIEW` | FR-41 | SCR-49, SCR-41 |
| EP-07-12 | `POST` | `/api/v1/workflows/{id}/steps` | Thêm bước | `WORKFLOW_EDIT` | FR-37, FR-39 | SCR-47, SCR-46 |
| EP-07-13 | `PUT` | `/api/v1/workflows/{id}/steps/{stepId}` | Sửa bước — loại, cách xác định nhóm ứng viên, dự phòng, thời hạn | `WORKFLOW_EDIT` | FR-37, FR-39 | SCR-47 |
| EP-07-14 | `DELETE` | `/api/v1/workflows/{id}/steps/{stepId}` | Xoá bước và điều kiện của nó | `WORKFLOW_EDIT` | FR-37 | SCR-46 |
| EP-07-15 | `PUT` | `/api/v1/workflows/{id}/steps/order` | Đổi thứ tự bước | `WORKFLOW_EDIT` | FR-37 | SCR-46 |
| EP-07-16 | `PUT` | `/api/v1/workflows/{id}/steps/{stepId}/assignment-rule` | Chọn luật chọn trong nhóm ứng viên (FR-39 chiều 2) | `ASSIGNMENT_RULE_EDIT` | FR-39 | SCR-47 |
| EP-07-17 | `POST` | `/api/v1/workflows/{id}/steps/candidates-preview` | Xem trước nhóm ứng viên cho cấu hình đang soạn | `WORKFLOW_EDIT` | FR-39 | SCR-47 |
| EP-07-18 | `GET` | `/api/v1/workflows/{id}/condition-fields` | Trường dùng được trong điều kiện — từ các mẫu đơn gán quy trình | `WORKFLOW_EDIT` | FR-38 | SCR-48 |
| EP-07-19 | `PUT` | `/api/v1/workflows/{id}/steps/{stepId}/conditions` | Ghi lại toàn bộ điều kiện áp dụng của một bước | `WORKFLOW_EDIT` | FR-38 | SCR-48 |
| EP-07-20 | `POST` | `/api/v1/workflows/{id}/steps/{stepId}/conditions/evaluate` | Thử điều kiện với giá trị mẫu — đúng thuật toán 02 §5.1 | `WORKFLOW_EDIT` | FR-38 | SCR-48 |

### MOD-06 · FormTemplate — 19 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-06-01 | `GET` | `/api/v1/forms/categories` | Danh mục lĩnh vực | `CATEGORY_EDIT` hoặc `FORM_VIEW` | FR-29 | SCR-39, SCR-40, SCR-41, SCR-51 |
| EP-06-02 | `POST` | `/api/v1/forms/categories` | Thêm lĩnh vực | `CATEGORY_EDIT` | FR-29 | SCR-39 |
| EP-06-03 | `PUT` | `/api/v1/forms/categories/{id}` | Sửa lĩnh vực | `CATEGORY_EDIT` | FR-29 | SCR-39 |
| EP-06-04 | `PUT` | `/api/v1/forms/categories/order` | Đổi thứ tự lĩnh vực | `CATEGORY_EDIT` | FR-29 | SCR-39 |
| EP-06-05 | `DELETE` | `/api/v1/forms/categories/{id}` | Xoá lĩnh vực không còn mẫu đơn | `CATEGORY_EDIT` | FR-29 | SCR-39 |
| EP-06-06 | `GET` | `/api/v1/forms` | Danh sách mẫu đơn — lọc lĩnh vực, trạng thái, phiên bản | `FORM_VIEW` | FR-30 | SCR-40 |
| EP-06-07 | `GET` | `/api/v1/forms/{id}` | Một bản ghi phiên bản mẫu đơn kèm trường và ràng buộc | `FORM_VIEW` | FR-30, FR-33 | SCR-41, SCR-42, SCR-43, SCR-44 |
| EP-06-08 | `POST` | `/api/v1/forms` | Tạo mẫu đơn nháp | `FORM_CREATE` | FR-30 | SCR-41 |
| EP-06-09 | `PUT` | `/api/v1/forms/{id}` | Sửa thông tin chung và gán quy trình | `FORM_EDIT` | FR-30, FR-40 | SCR-41 |
| EP-06-10 | `DELETE` | `/api/v1/forms/{id}` | Xoá mẫu đơn nháp chưa có đơn tham chiếu | `FORM_EDIT` | FR-30 | SCR-40 |
| EP-06-11 | `GET` | `/api/v1/forms/{id}/workflow-check` | Đối chiếu điều kiện của quy trình định gán với trường của mẫu đơn | `FORM_EDIT` | FR-40 | SCR-41 |
| EP-06-12 | `PUT` | `/api/v1/forms/{id}/fields` | Ghi bố cục: toàn bộ trường và ràng buộc | `FORM_EDIT` | FR-31, FR-32 | SCR-42, SCR-42-M1 |
| EP-06-13 | `GET` | `/api/v1/forms/{id}/fields/{fieldKey}/references` | Điều kiện quy trình đang tham chiếu một trường | `FORM_EDIT` | FR-31 | SCR-42-M2, SCR-42 |
| EP-06-14 | `GET` | `/api/v1/forms/{id}/publish-check` | Năm điều kiện xuất bản — trả danh sách đạt, chưa đạt | `FORM_PUBLISH` | FR-34 | SCR-40-M1 |
| EP-06-15 | `POST` | `/api/v1/forms/{id}/publish` | Xuất bản — sinh phiên bản mới nếu cấu trúc đổi | `FORM_PUBLISH` | FR-34, FR-35, FR-74 | SCR-40-M1 |
| EP-06-16 | `POST` | `/api/v1/forms/{id}/archive` | Thu hồi mẫu đơn — đơn đang chạy vẫn chạy | `FORM_ARCHIVE` | FR-34 | SCR-40-M2 |
| EP-06-17 | `POST` | `/api/v1/forms/{id}/duplicate` | Nhân bản mẫu đơn thành bản nháp mới | `FORM_CREATE` | FR-34 | SCR-40-M3 |
| EP-06-18 | `GET` | `/api/v1/forms/{id}/versions` | Các phiên bản cùng mã mẫu đơn kèm số đơn neo vào | `FORM_VIEW` · lọc theo `TICKET_VIEW_ALL` | FR-35 | SCR-44 |
| EP-06-19 | `POST` | `/api/v1/forms/{id}/restore-version` | Chép cấu trúc một phiên bản cũ thành bản nháp mới | `FORM_EDIT` | FR-35 | SCR-44 |

### MOD-08 · Ticket — 46 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-08-01 | `GET` | `/api/v1/tickets/form-catalog` | Mẫu đơn người dùng được gửi — phiên bản đã xuất bản mới nhất | `TICKET_CREATE` | FR-43, FR-29 | SCR-51 |
| EP-08-02 | `GET` | `/api/v1/tickets/form-catalog/{formId}` | Cấu trúc mẫu đơn để soạn — trường và ràng buộc | `TICKET_CREATE` | FR-43 | SCR-52 |
| EP-08-03 | `POST` | `/api/v1/tickets` | Lưu nháp đơn mới — không kiểm ràng buộc đầy đủ | `TICKET_CREATE` | FR-43 | SCR-52 |
| EP-08-04 | `PUT` | `/api/v1/tickets/{id}` | Sửa nháp, hoặc lưu nháp khi đang hiệu chỉnh | `TICKET_CREATE` ⚙ OWNER | FR-43, FR-53 | SCR-52, SCR-55 |
| EP-08-05 | `DELETE` | `/api/v1/tickets/{id}` | Xoá đơn nháp | `TICKET_CREATE` ⚙ OWNER | FR-43 | SCR-52 |
| EP-08-06 | `POST` | `/api/v1/tickets/path-preview` | Xem trước các bước sẽ sinh với dữ liệu đang nhập — không ghi | `TICKET_CREATE` | FR-45 | SCR-52, SCR-55 |
| EP-08-07 | `POST` | `/api/v1/tickets/{id}/submit` | Gửi đơn — mã đơn, danh sách bước, phân công bước đầu | `TICKET_CREATE` ⚙ OWNER | FR-44, FR-45, FR-46, FR-74 | SCR-52 |
| EP-08-08 | `GET` | `/api/v1/tickets` | Toàn bộ đơn trong tenant | `TICKET_VIEW_ALL` | FR-48, FR-61 | SCR-53, SCR-40, SCR-44 |
| EP-08-09 | `GET` | `/api/v1/tickets/mine` | Đơn tôi gửi, kể cả nháp | `TICKET_VIEW_OWN` ⚙ OWNER | FR-48 | SCR-53, SCR-29, SCR-51 |
| EP-08-10 | `GET` | `/api/v1/tickets/assigned` | Việc chờ tôi xử lý | AUTH ⚙ ASSIGNEE | FR-48, FR-61 | SCR-53, SCR-29 |
| EP-08-11 | `GET` | `/api/v1/tickets/related` | Đơn liên quan tới tôi — tôi gửi hoặc từng xử lý | AUTH ⚙ VIEWER | FR-48 | SCR-53, SCR-57, SCR-60 |
| EP-08-12 | `GET` | `/api/v1/tickets/department` | Đơn của đơn vị tôi phụ trách | `TICKET_VIEW_DEPT` ⚙ DEPT_MANAGER | FR-48 | SCR-53, SCR-29, SCR-59 |
| EP-08-13 | `GET` | `/api/v1/tickets/export` | Xuất danh sách đơn đúng tab và bộ lọc | `REPORT_EXPORT` · lọc theo `TICKET_VIEW_OWN`, `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL` | FR-67, FR-48 | SCR-53 |
| EP-08-14 | `GET` | `/api/v1/tickets/{id}` | Chi tiết đơn — dữ liệu, bước, tệp, hành động được phép | `TICKET_VIEW_OWN` hoặc `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL` hoặc `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ VIEWER | FR-49 | SCR-54, SCR-55, SCR-58 |
| EP-08-15 | `GET` | `/api/v1/tickets/{id}/timeline` | Dòng thời gian theo vòng nộp | `TICKET_VIEW_OWN` hoặc `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL` hoặc `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ VIEWER | FR-49 | SCR-54 |
| EP-08-16 | `POST` | `/api/v1/tickets/{id}/approve` | Duyệt hoặc hoàn tất bước, chuyển bước kế | `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ ASSIGNEE | FR-50, FR-51, FR-46 | SCR-54-M1, SCR-53 |
| EP-08-17 | `POST` | `/api/v1/tickets/{id}/reject` | Từ chối — kết thúc đơn ngay | `TICKET_APPROVE` ⚙ ASSIGNEE | FR-50, FR-51 | SCR-54-M2 |
| EP-08-18 | `POST` | `/api/v1/tickets/{id}/request-revision` | Yêu cầu hiệu chỉnh — lần thứ 4 tự chuyển Bị từ chối | `TICKET_APPROVE` ⚙ ASSIGNEE | FR-50, FR-53 | SCR-54-M3 |
| EP-08-19 | `GET` | `/api/v1/tickets/{id}/forward-candidates` | Người nhận chuyển tiếp thoả cả ba ràng buộc | `TICKET_FORWARD` ⚙ ASSIGNEE | FR-52 | SCR-54-M4 |
| EP-08-20 | `POST` | `/api/v1/tickets/{id}/forward` | Chuyển tiếp hoặc trình cấp trên — chèn bước mới | `TICKET_FORWARD` ⚙ ASSIGNEE | FR-52 | SCR-54-M4 |
| EP-08-21 | `GET` | `/api/v1/tickets/{id}/reassign-candidates` | Người nhận ghi đè — trong đơn vị mình phụ trách, kèm số việc đang tồn | `TICKET_REASSIGN` ⚙ HOLDER_MANAGER | FR-54, FR-55 | SCR-54-M5, SCR-56-M1 |
| EP-08-22 | `POST` | `/api/v1/tickets/{id}/reassign` | Ghi đè người xử lý | `TICKET_REASSIGN` ⚙ HOLDER_MANAGER | FR-54 | SCR-54-M5 |
| EP-08-23 | `POST` | `/api/v1/tickets/{id}/recall` | Thu hồi đơn chưa bước nào được xử lý | `TICKET_CREATE` ⚙ OWNER | FR-47 | SCR-54-M6 |
| EP-08-24 | `POST` | `/api/v1/tickets/{id}/cancel-requests` | Đề nghị huỷ đơn đã qua ít nhất một bước | `TICKET_CANCEL` ⚙ OWNER | FR-58 | SCR-54-M7 |
| EP-08-25 | `GET` | `/api/v1/tickets/{id}/transfer-candidates` | Người trong cùng đơn vị để đề xuất nhận việc | AUTH ⚙ ASSIGNEE | FR-55 | SCR-54-M8 |
| EP-08-26 | `POST` | `/api/v1/tickets/{id}/transfer-requests` | Xin chuyển việc được giao | AUTH ⚙ ASSIGNEE | FR-55 | SCR-54-M8 |
| EP-08-27 | `POST` | `/api/v1/tickets/{id}/resubmit` | Gửi lại sau hiệu chỉnh — quay đúng bước đã yêu cầu | `TICKET_CREATE` ⚙ OWNER | FR-53, FR-45, FR-46 | SCR-55 |
| EP-08-28 | `GET` | `/api/v1/tickets/queue` | Hàng đợi việc chung tôi thuộc nhóm ứng viên | `TICKET_PROCESS` ⚙ CANDIDATE | FR-39, FR-46 | SCR-58 |
| EP-08-29 | `POST` | `/api/v1/tickets/{id}/claim` | Nhận việc từ hàng đợi chung — khoá dòng | `TICKET_PROCESS` ⚙ CANDIDATE | FR-46, FR-39 | SCR-58, SCR-54 |
| EP-08-30 | `POST` | `/api/v1/tickets/{id}/release` | Trả việc về hàng đợi khi chưa xử lý | `TICKET_PROCESS` ⚙ ASSIGNEE | FR-46 | SCR-58, SCR-54 |
| EP-08-31 | `GET` | `/api/v1/tickets/transfer-requests` | Đề nghị chuyển việc chờ tôi quyết định | `TICKET_REASSIGN` ⚙ DEPT_MANAGER | FR-55 | SCR-56, SCR-29 |
| EP-08-32 | `POST` | `/api/v1/tickets/transfer-requests/{id}/approve` | Chấp thuận chuyển việc — một giao dịch | `TICKET_REASSIGN` ⚙ DEPT_MANAGER | FR-55 | SCR-56-M1 |
| EP-08-33 | `POST` | `/api/v1/tickets/transfer-requests/{id}/reject` | Từ chối đề nghị chuyển việc kèm lý do | `TICKET_REASSIGN` ⚙ DEPT_MANAGER | FR-55 | SCR-56-M2 |
| EP-08-34 | `GET` | `/api/v1/tickets/cancel-requests` | Đề nghị huỷ đơn chờ tôi quyết định | `TICKET_CANCEL` ⚙ HOLDER | FR-58 | SCR-56, SCR-29 |
| EP-08-35 | `POST` | `/api/v1/tickets/cancel-requests/{id}/approve` | Chấp thuận huỷ đơn — các bước còn lại bỏ qua | `TICKET_CANCEL` ⚙ HOLDER | FR-58 | SCR-56-M1 |
| EP-08-36 | `POST` | `/api/v1/tickets/cancel-requests/{id}/reject` | Từ chối đề nghị huỷ kèm lý do — đơn chạy tiếp | `TICKET_CANCEL` ⚙ HOLDER | FR-58 | SCR-56-M2 |
| EP-08-37 | `GET` | `/api/v1/tickets/delegations` | Uỷ quyền tôi đã khai | `DELEGATION_MANAGE` ⚙ SELF | FR-56 | SCR-57 |
| EP-08-38 | `GET` | `/api/v1/tickets/delegations/candidates` | Người được uỷ quyền khả dĩ | `DELEGATION_MANAGE` | FR-56 | SCR-57 |
| EP-08-39 | `POST` | `/api/v1/tickets/delegations` | Khai uỷ quyền — chặn tự uỷ quyền, chồng lấn, vòng | `DELEGATION_MANAGE` ⚙ SELF | FR-56 | SCR-57 |
| EP-08-40 | `PUT` | `/api/v1/tickets/delegations/{id}` | Sửa uỷ quyền sắp tới hoặc đang hiệu lực | `DELEGATION_MANAGE` ⚙ SELF | FR-56 | SCR-57 |
| EP-08-41 | `POST` | `/api/v1/tickets/delegations/{id}/cancel` | Huỷ sớm uỷ quyền đang hiệu lực | `DELEGATION_MANAGE` ⚙ SELF | FR-56 | SCR-57 |
| EP-08-42 | `DELETE` | `/api/v1/tickets/delegations/{id}` | Xoá uỷ quyền sắp tới chưa phát sinh bước | `DELEGATION_MANAGE` ⚙ SELF | FR-56 | SCR-57 |
| EP-08-43 | `POST` | `/api/v1/tickets/{id}/attachments` | Đính kèm tệp — kiểm đuôi, kiểu thật, dung lượng, hạn mức | `TICKET_CREATE` ⚙ OWNER | FR-57, FR-74 | SCR-52, SCR-54, SCR-55 |
| EP-08-44 | `GET` | `/api/v1/tickets/{id}/attachments/{attachmentId}` | Tải tệp đính kèm qua điểm cuối có kiểm quyền | `TICKET_VIEW_OWN` hoặc `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL` hoặc `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ VIEWER | FR-57 | SCR-54 |
| EP-08-45 | `DELETE` | `/api/v1/tickets/{id}/attachments/{attachmentId}` | Gỡ tệp khi đơn còn nháp, đang hiệu chỉnh hoặc đã thu hồi | `TICKET_CREATE` ⚙ OWNER | FR-57 | SCR-52, SCR-54, SCR-55 |
| EP-08-46 | `POST` | `/api/v1/tickets/{id}/cancel` | Người gửi tự huỷ đơn đang chờ hiệu chỉnh | `TICKET_CREATE` ⚙ OWNER | FR-53 | SCR-55 |

### MOD-10 · Report — 10 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-10-01 | `GET` | `/api/v1/reports/admin/dashboard` | Bảng điều khiển nền tảng | SA | FR-62, FR-07 | SCR-10 |
| EP-10-02 | `GET` | `/api/v1/reports/admin/revenue` | Báo cáo doanh thu — chỉ tính hoá đơn đã thu | SA | FR-65 | SCR-26 |
| EP-10-03 | `GET` | `/api/v1/reports/admin/revenue/export` | Xuất báo cáo doanh thu — 3 trang tính | SA | FR-67, FR-65 | SCR-26 |
| EP-10-04 | `GET` | `/api/v1/reports/admin/growth` | Báo cáo tăng trưởng tenant | SA | FR-66 | SCR-27 |
| EP-10-05 | `GET` | `/api/v1/reports/admin/growth/export` | Xuất báo cáo tăng trưởng | SA | FR-67, FR-66 | SCR-27 |
| EP-10-06 | `GET` | `/api/v1/reports/dashboard` | Bảng điều khiển tenant — khối cộng dồn theo quyền | AUTH · lọc theo `TICKET_VIEW_OWN`, `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL`, `REPORT_VIEW` | FR-62, FR-61 | SCR-29 |
| EP-10-07 | `GET` | `/api/v1/reports/tickets` | Báo cáo đơn theo đơn vị, lĩnh vực, trạng thái | `REPORT_VIEW` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL` | FR-63 | SCR-59 |
| EP-10-08 | `GET` | `/api/v1/reports/tickets/export` | Xuất báo cáo đơn — 4 trang tính | `REPORT_EXPORT` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL` | FR-67 | SCR-59 |
| EP-10-09 | `GET` | `/api/v1/reports/processing-time` | Báo cáo thời gian xử lý theo người và theo tổng thời gian đơn | `REPORT_VIEW` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL` | FR-64 | SCR-60 |
| EP-10-10 | `GET` | `/api/v1/reports/processing-time/export` | Xuất báo cáo thời gian xử lý — 3 trang tính | `REPORT_EXPORT` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL` | FR-67 | SCR-60 |

### MOD-11 · Assistant — 19 điểm cuối

| Mã | Phương thức | Đường dẫn | Mục đích | Quyền | FR | SCR |
|---|---|---|---|---|---|---|
| EP-11-01 | `GET` | `/api/v1/assistant/knowledge/documents` | Kho tài liệu tri thức | `KNOWLEDGE_MANAGE` | FR-68 | SCR-61 |
| EP-11-02 | `POST` | `/api/v1/assistant/knowledge/documents` | Tải lên và đánh chỉ mục vào collection của đúng tenant | `KNOWLEDGE_MANAGE` | FR-68, FR-69, FR-74 | SCR-62, SCR-61 |
| EP-11-03 | `GET` | `/api/v1/assistant/knowledge/documents/{id}` | Một tài liệu kèm phạm vi và trạng thái | `KNOWLEDGE_MANAGE` | FR-68, FR-69 | SCR-62 |
| EP-11-04 | `PUT` | `/api/v1/assistant/knowledge/documents/{id}` | Sửa tên, mô tả tài liệu | `KNOWLEDGE_MANAGE` | FR-68 | SCR-62 |
| EP-11-05 | `PUT` | `/api/v1/assistant/knowledge/documents/{id}/scope` | Đổi phạm vi truy cập — hiệu lực ở câu hỏi kế tiếp | `KNOWLEDGE_MANAGE` | FR-69 | SCR-62 |
| EP-11-06 | `PUT` | `/api/v1/assistant/knowledge/documents/{id}/file` | Thay tệp và đánh chỉ mục lại | `KNOWLEDGE_MANAGE` | FR-68, FR-74 | SCR-61 |
| EP-11-07 | `POST` | `/api/v1/assistant/knowledge/documents/{id}/reindex` | Đánh chỉ mục lại tài liệu lỗi | `KNOWLEDGE_MANAGE` | FR-68 | SCR-61 |
| EP-11-08 | `GET` | `/api/v1/assistant/knowledge/documents/{id}/file` | Tải tệp gốc — cả khi mở trích dẫn nguồn | `KNOWLEDGE_MANAGE` hoặc `KNOWLEDGE_QUERY` ⚙ SCOPE_DOC | FR-68, FR-69, FR-71 | SCR-61, SCR-64 |
| EP-11-09 | `DELETE` | `/api/v1/assistant/knowledge/documents/{id}` | Xoá tài liệu và gỡ khỏi kho véc-tơ | `KNOWLEDGE_MANAGE` | FR-68 | SCR-61 |
| EP-11-10 | `GET` | `/api/v1/assistant/config` | Trạng thái khoá mô hình ngôn ngữ — chỉ hiện dạng che | `KNOWLEDGE_MANAGE` | FR-70 | SCR-63 |
| EP-11-11 | `PUT` | `/api/v1/assistant/config` | Lưu khoá riêng của tenant, mã hoá AES-256-GCM | `KNOWLEDGE_MANAGE` | FR-70 | SCR-63 |
| EP-11-12 | `DELETE` | `/api/v1/assistant/config` | Gỡ khoá riêng, quay về khoá nền tảng | `KNOWLEDGE_MANAGE` | FR-70 | SCR-63 |
| EP-11-13 | `POST` | `/api/v1/assistant/config/test` | Kiểm khoá bằng một yêu cầu thử | `KNOWLEDGE_MANAGE` | FR-70 | SCR-63 |
| EP-11-14 | `GET` | `/api/v1/assistant/sessions` | Các phiên hỏi đáp của chính mình | `KNOWLEDGE_QUERY` ⚙ SELF | FR-71 | SCR-64 |
| EP-11-15 | `POST` | `/api/v1/assistant/sessions` | Tạo phiên hỏi đáp mới | `KNOWLEDGE_QUERY` ⚙ SELF | FR-71 | SCR-64 |
| EP-11-16 | `DELETE` | `/api/v1/assistant/sessions/{id}` | Xoá một phiên và tin nhắn của nó | `KNOWLEDGE_QUERY` ⚙ SELF | FR-71 | SCR-64 |
| EP-11-17 | `GET` | `/api/v1/assistant/sessions/{id}/messages` | Tin nhắn của một phiên | `KNOWLEDGE_QUERY` ⚙ SELF | FR-71, FR-73 | SCR-64 |
| EP-11-18 | `POST` | `/api/v1/assistant/sessions/{id}/messages` | Hỏi trợ lý — danh tính từ phiên, 4 hàm tra cứu chỉ đọc | `KNOWLEDGE_QUERY` ⚙ SELF | FR-71, FR-72, FR-74 | SCR-64 |
| EP-11-19 | `PUT` | `/api/v1/assistant/messages/{id}/rating` | Đánh giá câu trả lời | `KNOWLEDGE_QUERY` ⚙ SELF | FR-73 | SCR-64 |

## 2.3. Ghi chú thiết kế đường dẫn

- **IPN của cổng thanh toán dùng `GET`**, tham số trên chuỗi truy vấn — tài liệu tích hợp của VNPay quy định *"Phương thức: GET"*; khai `POST` thì cổng gọi vào sẽ nhận 405 (§7.9).
- **Lập hoá đơn ở `POST /api/v1/admin/invoices`**, không lồng dưới tenant: hoá đơn lập từ `SCR-17-M1`, nơi chọn doanh nghiệp ngay trong hộp thoại.
- **Bước quy trình có năm điểm cuối theo bước** thay vì ghi cả danh sách: `SCR-47` lưu từng bước, `SCR-46` đổi thứ tự, `SCR-48` lưu điều kiện của một bước; luật chọn tách riêng ở `EP-07-16` — một điểm cuối một quyền.
- **Danh sách đơn có bốn điểm cuối** `/mine`, `/assigned`, `/related`, `/department` — bốn tab và bốn phạm vi xem của `SCR-53`, **mỗi phạm vi một quyền** (`BR-58`).
- **Xuất báo cáo có hai điểm cuối**, mỗi cái nhận đúng bộ lọc của báo cáo tương ứng (`FR-67` kịch bản 1).
- **Câu hỏi trợ lý thuộc một phiên**: `POST /api/v1/assistant/sessions/{id}/messages` (`chat_sessions`).
- **Đánh giá câu trả lời dùng `PUT`** — ghi đè được, gọi lại cho cùng kết quả.
- **Đăng xuất có điểm cuối riêng** (`EP-04-02`, `EP-04-10`): `FR-14` kịch bản 2 đòi bản ghi nhật ký đăng xuất, nên trình duyệt vừa xoá mã thông báo vừa gọi máy chủ.

---

# 3. PHÉP KIỂM BAO PHỦ

Chín phép kiểm đối chiếu danh mục §2 với số liệu của các tài liệu khác — 38 quyền (`01` Phụ lục A.1), cặp quyền–màn (`02` §11.3), màn hình và popup (`02` §13), mã thông báo (`02` §15), FR ↔ màn (`02` §17), ma trận CRUD (`06` §8), bảng và cột (`06` §3). Mọi phép phải báo **0 lệch**.

| # | Phép kiểm | Phạm vi | Lệch |
|---|---|---|---:|
| 1 | Mỗi ô C/U/D của `06` §8.1–8.2 có điểm cuối ghi; điểm cuối ghi gì thì `06` §8 cũng ghi | 194 ô C/U/D | **0** |
| 2 | 38 quyền đều được kiểm; mỗi cặp quyền–màn ở `02` §11.3 có điểm cuối | 38/38 quyền | **0** |
| 3 | Mọi FR có màn hình (`02` §17.1) có điểm cuối | 68 FR · 13/13 FR nền có điểm cuối | **0** |
| 4 | Không đường dẫn phạm vi tenant nào chứa mã tenant, trừ nhóm trước đăng nhập (không nhận mã thông báo) và điểm cuối trình diễn EP-01-03 | — | **0** |
| 5 | Không điểm cuối nào sửa hay xoá ba bảng nhật ký (NFR-17, BR-52) | — | **0** |
| 6 | Phạm vi tenant không ghi Master; phạm vi nền tảng chỉ ghi Tenant DB ở FR-02/03/08/09 | — | **0** |
| 7 | Mọi FR, BR, NFR, SCR, MSG, bảng, cột dẫn chiếu đều có thật và còn hiệu lực | — | **0** |
| 8 | Không trùng; đúng quy ước đường dẫn; mỗi điểm cuối đúng một mục chi tiết | 244 điểm cuối | **0** |
| 9 | Mọi khối JSON trong `07` parse được | 13 khối | **0** |

**Phép 1 kiểm hai chiều.** Chiều xuôi: 171 ô C/U/D của `06` §8.1–8.2 đều có điểm cuối ghi. Chiều ngược: điểm cuối ghi bảng nào ở màn nào thì `06` §8 cũng phải ghi — chỉ hai loại được chấp nhận — xoá dây chuyền theo khoá ngoại và xử lý nền đã ở `06` §8.3 — liệt kê ở bảng dưới.

| Điểm cuối | Bảng · thao tác | Loại | Lý do |
|---|---|---|---|
| EP-05-20 | `role_permissions` · D | Xoá dây chuyền — không thiếu | `role_permissions.role_id` ON DELETE CASCADE |
| EP-06-10 | `form_fields` · D | Xoá dây chuyền — không thiếu | `form_fields.form_id` ON DELETE CASCADE |
| EP-06-10 | `validation_rules` · D | Xoá dây chuyền — không thiếu | `validation_rules.field_id` ON DELETE CASCADE |
| EP-07-14 | `workflow_step_conditions` · D | Xoá dây chuyền — không thiếu | `workflow_step_conditions.step_id` ON DELETE CASCADE |
| EP-08-16 | `workflow_steps` · U | Xử lý nền, đã ở `06` §8.3 | Con trỏ xoay vòng khi phân công bước kế — FR-46 ở 06 §8.3, cùng giao dịch |
| EP-11-16 | `chat_messages` · D | Xoá dây chuyền — không thiếu | `chat_messages.session_id` ON DELETE CASCADE |

**Phép 2 dùng chính ma trận đo `NFR-14`.** `02` §11.3 là bảng *"quyền → màn hình dùng quyền đó"* mà `01` Phụ lục A.1 chỉ định làm căn cứ đo `NFR-14`. Mỗi cặp phải có ít nhất một điểm cuối **của màn đó kiểm quyền đó** — nên *"38 quyền đều có điểm kiểm tra ở tầng máy chủ"* là một phép đếm, không phải một lời hứa.

---

# 4. MOD-01 TENANCY — KIỂM CHỨNG CÔ LẬP

MOD-01 là cơ chế, không phải nghiệp vụ: nó không sở hữu bảng nào và phần lớn công việc nằm ở bộ lọc (`TenantFilter`) chứ không ở điểm cuối. Sáu điểm cuối dưới đây tồn tại để **chứng minh** cơ chế đó cho Hội đồng — `SCR-28`, `FR-76`, `NFR-13` — đúng như `04` §4.7 đã đặt ra. Bốn khối của `SCR-28` ứng với bốn điểm cuối, không gộp: mỗi khối là một luận điểm riêng và phải chứng minh được riêng.

| Khối `SCR-28` | Luận điểm | Điểm cuối |
|---|---|---|
| ① Vùng dữ liệu đang phục vụ phiên | Mã tenant trong mã thông báo và cơ sở dữ liệu kết nối thật **khớp nhau** | `EP-01-01` · phạm vi nền tảng `EP-01-04` |
| ② Thử truy cập chéo | Định danh của tenant khác **không tìm thấy** — truy vấn chạy trên đúng một vùng dữ liệu | `EP-01-02` |
| ③ Sửa mã trên địa chỉ | Mã trên đường dẫn **bị bỏ qua** khi đã có mã thông báo | `EP-01-03` |
| ④ Trùng tên giữa hai tenant | Cùng mã đơn vị, cùng tên đăng nhập ở hai tenant **cùng tồn tại, không xung đột** | `EP-01-05` |

## EP-01-01 · `GET /api/v1/tenancy/isolation-check` — vùng dữ liệu đang phục vụ phiên

**Điều kiện.** Giữ vai trò hệ thống của chính tenant trong mã thông báo (`02` SCR-28 mục a). Không phụ thuộc gói dịch vụ.

**Xử lý.** (1) Đọc `TenantContext` — do `TenantFilter` nạp từ claim `tenant`. (2) Chạy `SELECT DATABASE()` **trên chính kết nối** mà `TenantRoutingDataSource` vừa cấp — không đọc lại cấu hình, vì mục đích là chứng minh kết nối thật. (3) So với `tenants.db_name` của tenant trong ngữ cảnh. (4) Hỏi `TenantDataSourceRegistry` số kết nối đang mở của bể tenant này. Không khớp ở bước 3 → `match: false` và **ghi nhật ký kỹ thuật mức cảnh báo** — tình huống này nghĩa là `RR-01` đã xảy ra.

```json
{
  "success": true,
  "data": {
    "tenantCodeInToken": "anphat",
    "connectedDatabase": "anphat_db",
    "expectedDatabase": "anphat_db",
    "sessionUsername": "nguyenvana",
    "openConnections": 2,
    "maxConnections": 3,
    "match": true,
    "checkedAt": "2026-09-29T02:15:00Z"
  },
  "meta": null,
  "error": null
}
```

## EP-01-02 · `GET /api/v1/tenancy/isolation-check/probe` — thử đọc định danh của tenant khác

| Tham số | Kiểu | Ràng buộc |
|---|---|---|
| `type` | chuỗi | `TICKET` · `USER` · `DEPARTMENT` — ba loại đủ minh hoạ, đều tra bằng khoá chính |
| `id` | số nguyên | ≥ 1 |

**Xử lý.** Chạy **đúng truy vấn nghiệp vụ thường ngày** — `findById` của kho dữ liệu tương ứng, **không có điều kiện lọc tenant nào** vì ranh giới cô lập là bản thân cơ sở dữ liệu (`04` §4.1). Kết quả trả về **luôn là 200**, kể cả khi không tìm thấy: đây là màn trình diễn, *không tìm thấy* chính là kết quả cần chứng minh chứ không phải lỗi.

```json
{
  "success": true,
  "data": {
    "type": "TICKET",
    "id": 5821,
    "found": false,
    "queriedDatabase": "anphat_db",
    "otherDatabasesTouched": 0,
    "explanation": "Truy vấn chỉ chạy trên anphat_db. Không có kết nối nào tới vùng dữ liệu khác."
  },
  "meta": null,
  "error": null
}
```

Định danh tình cờ tồn tại trong chính tenant này → `found: true`, kèm `ownTenant: true` và tóm tắt đối tượng — giao diện ghi *"Định danh này thuộc chính doanh nghiệp của bạn"*. `otherDatabasesTouched` là số đếm thật: `TenantDataSourceRegistry` ghi nhận bể nào được xin kết nối trong yêu cầu này.

## EP-01-03 · `GET /api/v1/tenancy/{code}/isolation-check` — mã tenant trên đường dẫn bị bỏ qua

**Vì sao đường dẫn có `{code}`.** Để trình diễn `BR-16` phải có một yêu cầu **thật sự mang mã tenant khác trên đường dẫn** đi qua `TenantResolver`. Bộ phân giải xét ba mức *mã thông báo → tên miền con → đường dẫn* (`04` §4.3); có mã thông báo thì mức thứ ba không bao giờ được xét. Điểm cuối này chỉ **trả lại** `{code}` để giao diện đặt cạnh mã trong mã thông báo — **không dùng nó cho việc gì khác**. Phép kiểm 4 ghi nhận đây là đường dẫn phạm vi tenant duy nhất có `{code}` mà vẫn nhận mã thông báo.

```json
{
  "success": true,
  "data": {
    "tenantCodeInPath": "minhlong",
    "tenantCodeInToken": "anphat",
    "servedTenant": "anphat",
    "connectedDatabase": "anphat_db",
    "pathIgnored": true
  },
  "meta": null,
  "error": null
}
```

## EP-01-04 · `GET /api/v1/admin/isolation/pools` — bể kết nối tenant đang mở

Đọc `TenantDataSourceRegistry` — không truy vấn cơ sở dữ liệu nào. Mỗi dòng: `tenantCode`, `activeConnections`, `idleConnections`, `maxConnections` (luôn 3 — `RB-06`), `lastUsedAt`, `evictAfter` (mốc bị thu hồi nếu vẫn nhàn rỗi — 30 phút, `NFR-06`). Cách trình diễn ở `04` §4.7: mở màn này **trước và sau** khi tenant thứ hai đăng nhập — một bể mới xuất hiện, đúng cơ chế dựng lười. Cùng dữ liệu với chỉ báo `tenantPools` của `EP-01-06` khi gọi bằng tài khoản SA.

## EP-01-05 · `GET /api/v1/admin/isolation/name-collision` — trùng tên giữa các tenant

| Tham số | Kiểu | Ràng buộc |
|---|---|---|
| `deptCode` | chuỗi | ≤ 30 ký tự — tối thiểu một trong hai tham số |
| `username` | chuỗi | ≤ 50 ký tự |

**Xử lý.** Với **mỗi tenant `ACTIVE`**, mở kết nối qua `TenantDataSourceRegistry` như mọi yêu cầu khác, chạy một câu `SELECT COUNT(*)` **chỉ đọc** trên `departments.dept_code` và `users.username`, đóng ngữ cảnh ngay trong khối `finally`. Đây là một trong hai chỗ phạm vi nền tảng **đọc** Tenant DB (§1.9), và nó **không ghi gì**. Trả `[{ tenantCode, deptCodeExists, usernameExists }]` kèm `conclusion` — *"Hai bên cùng tồn tại, không xung đột, không bên nào nhìn thấy bên kia"* khi có từ hai tenant trùng (`NT-01`, `BR-14`).

## EP-01-06 · `GET /actuator/health` — sức khoẻ ứng dụng

Công khai trả đúng `{"status":"UP"}` hoặc `"DOWN"` — đủ cho UptimeRobot đo `NFR-20`. Gọi kèm mã thông báo SA thì có thêm thành phần `tenantPools` (dữ liệu của `EP-01-04`) và `db`. Các điểm cuối đo lường khác của Actuator **tắt**, vì chúng lộ cấu hình nội bộ (`NFR-27`, `04` §7.5). Định dạng là của Actuator, không phải envelope — ngoại lệ đã ghi ở §1.3.

---

# 5. MOD-02 COMMON — NHẬT KÝ TENANT

MOD-02 là nhân dùng chung nên gần như không có điểm cuối riêng: envelope, bộ xử lý ngoại lệ, hạn mức gói, bật tắt mô-đun đều **chạy bên trong** điểm cuối của module khác (§1.3, §1.11). Hai điểm cuối riêng phục vụ `SCR-38`. Bảng `tenant_audit_logs` **chỉ ghi thêm**: không tồn tại điểm cuối sửa hay xoá — phép kiểm 5 (`NFR-17`, `BR-52`).

| Mã | Tham số | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-02-01** | `from`, `to` (ngày, mặc định 30 ngày gần nhất, tối đa 12 tháng — bằng thời hạn giữ ở `NFR-42`) · `actorUserId` · `action` lặp được, trong danh mục `06` §5.12 · `q` tìm trên `target_id` · phân trang; `sort` chỉ nhận `createdAt`, mặc định giảm dần | Mỗi dòng: `id`, `createdAt`, `actor { id, fullName }` *(tên đã ẩn danh nếu người đó bị ẩn danh — `FR-79`)*, `action`, `targetType`, `targetId`, `targetLabel`, `detail` dạng *trước → sau*, `ipAddress`. `targetLabel` rỗng khi đối tượng đã bị xoá — dòng nhật ký **vẫn giữ nguyên** (`02` SCR-38) | Khoảng quá 12 tháng → 400 |
| **EP-02-02** | Như `EP-02-01`, không phân trang | Tệp `xlsx`, tối đa 50.000 dòng; vượt thì 400 yêu cầu thu hẹp khoảng thời gian | — |

---

# 6. MOD-09 NOTIFICATION — THÔNG BÁO TRONG ỨNG DỤNG

Bốn điểm cuối, **chỉ đọc và đánh dấu đã đọc** — mọi dòng `notifications` do module nghiệp vụ tạo qua `NotificationService.push` (`05` §2 MOD-09), không có điểm cuối nào để người dùng tự tạo thông báo. Mọi truy vấn lọc cứng `user_id` = người gọi (`SELF`); thông báo của người khác trả **404** chứ không 403, để không lộ sự tồn tại.

| Mã | Tham số / thân | Phản hồi | Ghi chú |
|---|---|---|---|
| **EP-09-01** | `type` lặp được, trong 12 giá trị `NotificationType` · `read` = `true` / `false` · phân trang, **không nhận `sort`** — cố định `createdAt` giảm dần (`02` SCR-07 mục g) | Mỗi dòng: `id`, `type`, `title`, `content`, `link`, `isRead`, `createdAt` | Bảng thả xuống của chuông gọi `size=10` |
| **EP-09-02** | — | `{ "unread": 7 }` | Trình duyệt hỏi mỗi **60 giây** (`ADR-11`). Đây cũng là yêu cầu hay chạm bước *tenant tự kéo* hoá đơn nhất: bước đó chạy **một lần cho mỗi mã thông báo** — đệm Caffeine theo khoá `(tenant, sub, iat)`, vì máy chủ không giữ phiên — ngay sau khi `TenantFilter` xác lập ngữ cảnh ở bất kỳ yêu cầu nào (`02` §5.8, `BR-88`) |
| **EP-09-03** | — | Thông báo sau khi đánh dấu, kèm `link` | Gọi lặp cho cùng kết quả. Trình duyệt mở `link`; nếu đối tượng đích trả 404 thì **trình duyệt** hiện `MSG-33` — thông báo vẫn đã được đánh dấu đọc (`02` SCR-07) |
| **EP-09-04** | — | `{ "updated": 7 }` | Chỉ đánh dấu thông báo **của chính người gọi** |

**Thông báo của System Admin** ở `SCR-07` là việc khác, không đi qua bảng này — Master DB không có bảng thông báo. Xem `EP-03-49` ở §7.

---

# 7. MOD-03 PLATFORM — QUẢN TRỊ NỀN TẢNG VÀ THANH TOÁN

Ranh giới MOD-03 trùng ranh giới Master DB (`05` §2). Năm mươi sáu điểm cuối chia ba nhóm đường dẫn: `/api/v1/admin/**` cho System Admin, `/api/v1/billing/**` cho Tenant Admin **xem** hợp đồng và hoá đơn của chính mình (`02` §11.2 nhóm A — *"chỉ xem, không tạo, không sửa, không huỷ"*), và `/api/v1/payment/**` công khai cho trang thanh toán. Mọi điểm cuối `/api/v1/admin/**` chỉ cần tài khoản SA đang hoạt động; hệ phân quyền 38 mã của tenant **không áp** ở đây (`BR-13`, `01` Phụ lục A.1 *"Phạm vi nền tảng — kiểm soát bằng tài khoản System Admin"*).

## 7.1. Gói dịch vụ — `SCR-11`, `SCR-12`

Thân yêu cầu của `EP-03-03` và `EP-03-04`:

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `packageCode` | string | ✅ | ≤ 30 ký tự · duy nhất | `service_packages.package_code` |
| `packageName` | string | ✅ | ≤ 100 ký tự | `service_packages.package_name` |
| `description` | string | ⬜ | ≤ 500 ký tự | `service_packages.description` |
| `maxUsers` | integer | ⬜ | CHECK NULL hoặc ≥ 0 | `service_packages.max_users` |
| `maxDepartments` | integer | ⬜ | CHECK NULL hoặc ≥ 0 | `service_packages.max_departments` |
| `storageLimitGb` | integer | ⬜ | CHECK NULL hoặc ≥ 0 | `service_packages.storage_limit_gb` |
| `maxFormTemplates` | integer | ⬜ | CHECK NULL hoặc ≥ 0 | `service_packages.max_form_templates` |
| `maxTicketsPerMonth` | integer | ⬜ | CHECK NULL hoặc ≥ 0 | `service_packages.max_tickets_per_month` |
| `maxAiCallsPerMonth` | integer | ⬜ | CHECK NULL hoặc ≥ 0 | `service_packages.max_ai_calls_per_month` |
| `cpuLimitCores` | integer | ⬜ | — | `service_packages.cpu_limit_cores` |
| `ramLimitMb` | integer | ⬜ | — | `service_packages.ram_limit_mb` |
| `price` | number | ✅ | VND, làm tròn đồng (BR-83) · CHECK ≥ 0 | `service_packages.price` |
| `durationMonths` | integer | ✅ | CHECK > 0 | `service_packages.duration_months` |
| `isActive` | boolean | ⬜ | mặc định `TRUE` | `service_packages.is_active` |

Thêm từ `02` SCR-12 mục d: `packageCode` 2–30 ký tự `^[A-Z0-9_]+$`, **không sửa được sau lần lưu đầu** — `EP-03-04` bỏ qua trường này nếu gửi lên · `packageName` 3–100 · sáu hạn mức: **`null` nghĩa là không giới hạn** (`06` §3.2.2, gói *Doanh nghiệp* ở `BR-84`), khác `null` thì trong khoảng của `02` SCR-12 · `maxAiCallsPerMonth` = 0 hợp lệ khi tắt trợ lý · `price` 0 → 999.999.999.999, làm tròn đồng · `durationMonths` 1–60. **`featuresJson` không gửi dạng chuỗi** — thân yêu cầu có trường `features: { "tickets": true, "report": true, "ai": false }`; `tickets` luôn `true` (`02` SCR-12), bật `ai` mà `maxAiCallsPerMonth = 0` → 400. Máy chủ tự tuần tự hoá vào cột `features_json`.

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-03-01** | `active` = `true`/`false` · `q` · phân trang; `sort` nhận `packageCode`, `price`, `createdAt` | Mỗi dòng: các trường gói + `activeSubscriptionCount` — số hợp đồng đang tham chiếu, dùng để quyết nút *Xoá* hay *Ngừng bán* | — |
| **EP-03-02** | — | Đủ trường gói, `features` dạng đối tượng, `activeSubscriptionCount`, `tenantCount` | — |
| **EP-03-03** | Bảng trên | `201`, gói vừa tạo | 400 `MSG-61` trùng `packageCode` |
| **EP-03-04** | Bảng trên, **cộng `acknowledgeOverLimit`** (luận lý) | Gói sau khi sửa | Giảm hạn mức làm có tenant vượt mà `acknowledgeOverLimit` ≠ `true` → **400** với `error.fields` ghi từng hạn mức bị vượt. Giao diện gọi `EP-03-07` trước để hiện cảnh báo, rồi mới gửi cờ này — tinh thần `BR-08`: không chặn, nhưng buộc xác nhận có chủ đích |
| **EP-03-05** | `{ "isActive": false }` | Gói sau khi đổi | — Ngừng bán không ảnh hưởng tenant đang dùng (`BR-03`) |
| **EP-03-06** | — | `data: null` | 422 `MSG-60` khi còn hợp đồng tham chiếu — chỉ được ngừng bán (`BR-03`) |
| **EP-03-07** | Sáu hạn mức mới, như thân `EP-03-04` | `[{ tenantCode, tenantName, limit, current, newLimit }]` — mỗi hạn mức bị vượt một dòng; rỗng = không ai vượt | — |

## 7.2. Vòng đời tenant — `SCR-13` → `SCR-15`

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-03-08** | `status` lặp được, 7 giá trị · `packageId` · `expireBefore` (ngày) · `q` tìm trên mã và tên · phân trang; `sort` nhận `tenantCode`, `expireDate`, `createdAt` | Mỗi dòng: `id`, `tenantCode`, `tenantName`, `status`, `package { id, packageName }`, `effectiveDate`, `expireDate`, `schemaVersion` | — |
| **EP-03-09** | `code` | `{ "code": "anphat", "available": false, "reason": "TAKEN" }` — `reason` ∈ `TAKEN` · `RESERVED` · `INVALID_FORMAT`. **Không phải lỗi**: giao diện hiện `MSG-63` khi `TAKEN` | — |
| **EP-03-11** | — | Năm khối ứng năm tab: `info` · `connection` *(máy chủ, cổng, tên CSDL, tài khoản — **không bao giờ trả mật khẩu**, dù đã mã hoá)* · `subscriptions` (5 kỳ gần nhất) · `invoices` (5 gần nhất) · `usage` (tháng hiện tại, như `EP-03-19`) | — |
| **EP-03-12** | `tenantName`, `taxCode`, `adminEmail`, `phone`, `address`, `defaultLanguage` — **không có `tenantCode`**: gửi lên bị bỏ qua (`BR-01`) | Tenant sau khi sửa | — |
| **EP-03-13** | — | `{ "status": "PROVISIONING", "steps": [ { "no": 1, "name": "CREATE_DATABASE", "state": "DONE" }, … ], "error": null }` — sáu bước con của `EP-03-10`, `state` ∈ `PENDING` · `RUNNING` · `DONE` · `FAILED`. Giao diện hỏi mỗi giây khi còn `RUNNING` | — |
| **EP-03-14** | — | `202`, như `EP-03-13` | Tenant không ở `PROVISION_FAILED` → 409 `MSG-34`. Chạy **tiếp từ bước lỗi**, bước đã xong không làm lại (`02` UC-A02 E3). Tenant kẹt `PROVISIONING` vì ứng dụng khởi động lại giữa chừng đã được tác vụ lúc khởi động chuyển sang `PROVISION_FAILED` (`04` §8.1), nên chạy lại được |
| **EP-03-15** | `{ "confirmCode": "anphat" }` — gõ lại khít mã | `202` | `confirmCode` sai → 400. Tenant không ở `PROVISION_FAILED` → 409 `MSG-34`. Xoá cơ sở dữ liệu và tài khoản CSDL dở dang rồi chạy lại từ bước 1 (`BR-05`) |
| **EP-03-18** | — | `{ "reachable": true, "latencyMs": 12 }` hoặc `{ "reachable": false, "hint": "Kiểm tra máy chủ cơ sở dữ liệu và cổng kết nối." }` — **không trả thông điệp lỗi thô** của hệ quản trị dữ liệu (`NFR-27`) | — |
| **EP-03-19** | `month` = `yyyy-MM`, mặc định tháng hiện tại | Sáu cặp `{ limit, used, percent }` — `limit: null` là không giới hạn; `percent` ≥ 90 được giao diện tô cảnh báo | — |

**Không có điểm cuối xoá cứng tenant**: `BR-02` cấm xoá cứng tenant và `06` §8.1 không có thao tác xoá `tenants`.

### EP-03-10 · `POST /api/v1/admin/tenants` — khởi tạo doanh nghiệp, cấp phát vùng dữ liệu lúc chạy

**Đây là điểm cuối minh hoạ trọng tâm học thuật số một**: một yêu cầu HTTP tạo ra một cơ sở dữ liệu mới, không cần khởi động lại ứng dụng (`NFR-48`). Sơ đồ tuần tự ở `04` §6.2.2.

**Thân yêu cầu**

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `tenantCode` | string | ✅ | ≤ 30 ký tự · CHECK `^[a-z0-9-]{3,30}$` · duy nhất | `tenants.tenant_code` |
| `tenantName` | string | ✅ | ≤ 200 ký tự | `tenants.tenant_name` |
| `taxCode` | string | ⬜ | ≤ 20 ký tự | `tenants.tax_code` |
| `adminEmail` | string | ✅ | ≤ 100 ký tự | `tenants.admin_email` |
| `phone` | string | ⬜ | ≤ 20 ký tự | `tenants.phone` |
| `address` | string | ⬜ | ≤ 500 ký tự | `tenants.address` |
| `packageId` | integer | ✅ | mã của `service_packages` | `tenants.package_id` |
| `effectiveDate` | string | ✅ | `yyyy-MM-dd` | `tenants.effective_date` |
| `defaultLanguage` | string | ⬜ | ≤ 5 ký tự · CHECK IN vi · en · mặc định `vi` | `tenants.default_language` |

| Trường thêm | Kiểu | Bắt buộc | Ràng buộc |
|---|---|:---:|---|
| `adminUsername` | string | ✅ | 3–50 ký tự, `^[a-zA-Z0-9._-]+$`, mặc định `admin` — thành `users.username` **trong vùng dữ liệu mới** |
| `adminFullName` | string | ✅ | 3–100 ký tự |

Ràng buộc thêm từ `02` SCR-14: `tenantCode` **3–30 ký tự** `^[a-z0-9][a-z0-9-]{2,29}$` — khớp CHECK của `06` — không thuộc từ khoá dành riêng `www`, `api`, `admin`, `app`, `system` · `taxCode` `^[0-9]{10}(-[0-9]{3})?$` · `effectiveDate` từ hôm nay tới 90 ngày tới · `packageId` phải là gói `isActive = true`. `expireDate` **không gửi lên** — máy chủ tính = `effectiveDate` + `durationMonths` của gói.

**Xử lý** — đúng mười bốn bước của `02` UC-A02, chạy **nền** vì trải trên hai cơ sở dữ liệu và có thao tác quản trị CSDL, không gói được trong một giao dịch:

1. Kiểm mã đúng định dạng và **chưa tồn tại** — trùng thì dừng **trước khi cấp phát bất cứ tài nguyên nào** (`BR-01`).
2. Ghi `tenants` trạng thái `PENDING`, sinh thông số kết nối `tenant_<mã>`, mật khẩu ngẫu nhiên **mã hoá AES-256-GCM** rồi mới lưu (`BR-04`, `NFR-15`); ghi `tenant_subscriptions` kỳ đầu.
3. Trả **`202`** ngay, rồi chạy nền sáu bước con — `EP-03-13` báo tiến trình:
   `CREATE_DATABASE` → `CREATE_DB_USER` *(chỉ có quyền trên đúng CSDL đó)* → `MIGRATE` *(nhánh `tenant/` của Flyway)* → `SEED_CATALOG` *(38 quyền, 3 vai trò, cấp gốc, một dòng `tenant_settings` — `06` §9.2)* → `CREATE_ADMIN` *(đơn vị gốc mang tên doanh nghiệp, tài khoản quản trị đầu tiên gán vai trò hệ thống)* → `ACTIVATE` *(`status = ACTIVE`, ghi `schema_version`, gửi `MAIL-01` kèm mật khẩu tạm — **thư lỗi không làm hỏng khởi tạo**, `BR-70`)*.
4. Bất kỳ bước con nào lỗi → `PROVISION_FAILED`, ghi `provision_error` nêu rõ bước, **không để lại dữ liệu dở dang dùng nhầm được** (`BR-05`). Lỗi ở ba bước đầu thì xoá CSDL tạo dở; lỗi ở ba bước sau thì giữ nguyên để `EP-03-14` chạy tiếp.

Ngày hiệu lực ở tương lai (`02` UC-A02 A2): khởi tạo vẫn chạy ngay, nhưng người dùng chưa đăng nhập được tới ngày hiệu lực — `TenantFilter` kiểm `effective_date` cùng lúc kiểm trạng thái.

```json
{
  "success": true,
  "data": { "id": 7, "tenantCode": "anphat", "status": "PENDING", "progressUrl": "/api/v1/admin/tenants/7/provisioning" },
  "meta": null,
  "error": null
}
```

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 400 | `MSG-63` | Mã đã tồn tại hoặc thuộc từ khoá dành riêng — `error.fields` trỏ `tenantCode` |
| 422 | `MSG-62` | Không còn gói nào đang bán |
| — | `MSG-64` | Lỗi ở bước con: **không trả qua điểm cuối này** vì nó đã trả `202`; `EP-03-13` báo `FAILED` kèm thông điệp |

### EP-03-16 · `PATCH /api/v1/admin/tenants/{id}/status` — tạm khoá, mở khoá, chấm dứt

| Trường | Kiểu | Bắt buộc | Ràng buộc |
|---|---|:---:|---|
| `targetStatus` | string | ✅ | `SUSPENDED` · `ACTIVE` · `TERMINATED` |
| `reason` | string | ✅ trừ khi mở khoá | 5–500 ký tự — ghi vào `system_audit_logs.detail` |
| `confirmCode` | string | ✅ khi `TERMINATED` | Khớp khít `tenantCode` (`02` SCR-15-M1) |

Chỉ nhận ba chuyển tiếp có thật của máy trạng thái tenant (`02` §4.1, `06` §5.1): `ACTIVE → SUSPENDED` (`TENANT_SUSPEND`), `SUSPENDED → ACTIVE` (`TENANT_RESUME`), `ACTIVE`/`SUSPENDED`/`EXPIRED → TERMINATED` (`TENANT_TERMINATE`, ghi `terminated_at` — gốc tính 90 ngày). Chuyển tiếp khác → **409 `MSG-34`**. **Hiệu lực ở yêu cầu kế tiếp** của mọi người dùng tenant đó, vì `TenantFilter` kiểm trạng thái **ở mỗi yêu cầu** (`04` §6.1.2) — đây là thứ bù cho việc mã thông báo không thu hồi được.

### EP-03-17 · `DELETE /api/v1/admin/tenants/{id}/data` — xoá vùng dữ liệu đã chấm dứt

| Trường | Kiểu | Bắt buộc | Ràng buộc |
|---|---|:---:|---|
| `confirmCode` | string | ✅ | Khớp khít `tenantCode` — bước 2 của xác nhận hai bước (`NFR-36`) |
| `reason` | string | ✅ | 5–500 ký tự |

Điều kiện: `status = TERMINATED` **và** hôm nay ≥ `terminated_at` + 90 ngày (`BR-07`, `NFR-39`). Chưa đủ → **422 `MSG-65`** kèm ngày sớm nhất được phép. Xử lý: `DROP DATABASE` và xoá tài khoản CSDL qua `ProvisioningService.dropDataArea` của MOD-01; bản ghi `tenants` **giữ nguyên** để nhật ký, hợp đồng, hoá đơn còn tham chiếu (`BR-02`); ghi `system_audit_logs` `DATA_DELETE` — **dòng nhật ký này không bao giờ bị xoá**: tác vụ dọn nhật ký giữ vĩnh viễn bốn loại dòng bằng chứng (`BR-52`, `06` §10). Một trong bốn thao tác vòng đời được ghi vào Tenant DB từ phạm vi nền tảng (§1.9).

## 7.3. Hợp đồng — `SCR-16`

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-03-20** | Phân trang; `sort` cố định `startDate` giảm dần | Mỗi kỳ: `id`, `no` *(số thứ tự theo `created_at`)*, `package`, `startDate`, `endDate`, `price`, `status`, `note`, `invoice { id, invoiceNo, status }` hoặc `null` | — |
| **EP-03-22** | `packageId` | `{ "fits": false, "exceeded": [ { "limit": "maxUsers", "used": 40, "newLimit": 20 } ] }` — rỗng thì đổi được ngay; khác rỗng thì giao diện mở `SCR-16-M1` | — |
| **EP-03-23** | — | Gói nhỏ nhất còn bán đáp ứng đủ sáu mức đang dùng, hoặc `null` — giao diện hiện `MSG-69` | — |

### EP-03-21 · `POST /api/v1/admin/tenants/{id}/subscriptions` — tạo kỳ hợp đồng mới

| Trường | Kiểu | Bắt buộc | Ràng buộc |
|---|---|:---:|---|
| `kind` | string | ✅ | `RENEW` gia hạn cùng gói · `CHANGE_PACKAGE` chuyển gói |
| `packageId` | integer | ✅ khi `CHANGE_PACKAGE` | Gói `isActive = true`, khác gói hiện tại |
| `cycles` | integer | ⬜ | 1–5, mặc định 1 — số chu kỳ của gói, chỉ với `RENEW` |
| `price` | number | ⬜ | Mặc định theo công thức dưới; **sửa được** — giá chốt lúc ký, không đổi khi bảng giá đổi (`06` §3.2.4) |
| `note` | string | ⬜ | ≤ 500 ký tự |
| `acknowledgeOverLimit` | boolean | ✅ khi `EP-03-22` báo vượt | `true` — xác nhận có chủ đích (`BR-08`, `SCR-16-M1`) |

**Ba nhánh theo `BR-82` và `02` UC-A05:**

| Nhánh | Kỳ mới | Giá mặc định | `tenants` đổi khi nào |
|---|---|---|---|
| **Gia hạn** `RENEW` | Từ ngày sau `endDate` kỳ hiện tại, dài `cycles × durationMonths` | Giá gói × `cycles` (`BR-82` a) | `expire_date` **chỉ đẩy khi hoá đơn của kỳ được thu** (`02` UC-A05 bước 7, `06` §5.3) — không đẩy lúc tạo kỳ, để không gia hạn hai lần |
| **Nâng gói** — gói mới đắt hơn | Từ **hôm nay** tới `endDate` kỳ hiện tại; kỳ cũ → `CANCELLED` (`06` §5.2) | (Giá mới − giá cũ) × số ngày còn lại ÷ số ngày của kỳ, làm tròn đồng (`BR-82` b) | `package_id` đổi **khi hoá đơn chênh lệch được thu**; `expire_date` **không đổi** |
| **Hạ gói** — gói mới rẻ hơn hoặc bằng | Từ ngày sau `endDate` kỳ hiện tại, trạng thái `PENDING` | Giá gói mới | `package_id` đổi **khi kỳ mới bắt đầu** — bộ định thời hằng ngày của nền tảng chuyển kỳ tới hạn sang `ACTIVE`. Không hoàn tiền, không số dư có (`BR-82` c) |

Ghi `system_audit_logs` `PACKAGE_CHANGE`. **Lỗi:** 400 `MSG-66` khoảng ngày chồng lấn kỳ trước · 400 thiếu `acknowledgeOverLimit` khi có hạn mức bị vượt.

## 7.4. Hoá đơn — `SCR-17`, `SCR-18`

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-03-24** | `status` lặp được · `tenantId` · `issueFrom`, `issueTo` · `q` tìm số hoá đơn · phân trang; `sort` nhận `issueDate`, `dueDate`, `amount` | Mỗi dòng: `id`, `invoiceNo`, `tenant { id, tenantCode, tenantName }`, `amount`, `issueDate`, `dueDate`, `status`, `paidAt` | — |
| **EP-03-26** | Như `EP-03-24`, không phân trang | Tệp `xlsx` | — |
| **EP-03-27** | — | Hoá đơn, kỳ hợp đồng, và `transactions[]`: `txnRef`, `gatewayTxnNo`, `amount`, `bankCode`, `responseCode`, `status`, `payDate`, `rawResponse` *(chỉ SA thấy — phục vụ đối soát)* | — |
| **EP-03-28** | — | `{ "mailSent": true }` | Hoá đơn không ở `PENDING`/`FAILED` → 409 `MSG-34`. Dịch vụ thư không phản hồi → **503 `MSG-52`** — ở đây gửi thư **là** thao tác, nên thất bại là lỗi |
| **EP-03-29** | `{ "reason": "…" }` 5–500 ký tự | Hoá đơn `CANCELLED`; kỳ hợp đồng trở lại lập được hoá đơn mới (`BR-09`) | Không ở `PENDING`/`FAILED` → 409 `MSG-34` |
| **EP-03-30** | `{ "note": "…", "txnRef": "…" }` — `note` bắt buộc 5–500 ký tự; `txnRef` tuỳ chọn | Hoá đơn `PAID`, `paidAt`, `newExpireDate` = **MAX(hạn hiện tại, `end_date` của kỳ gắn hoá đơn)** — cùng quy tắc với IPN ở §7.9 (`BR-82`), và `gatewayCheck` ∈ `CONFIRMED` · `NOT_CONFIRMED` · `UNAVAILABLE` · `SKIPPED` | Không ở `PENDING`/`PROCESSING`/`FAILED` → 409 `MSG-34` |
| **EP-03-31** | — | `{ "url": "https://…/pay/HD-202609-0012?exp=…&sig=…" }` | Như `EP-03-29` |

**`EP-03-30` là đối soát thủ công của `02` UC-A05 E4.** Có `txnRef` thì máy chủ **hỏi lại cổng** trạng thái giao dịch đó (API truy vấn giao dịch của VNPay, thời hạn chờ 5 giây) và ghi câu trả lời vào `raw_response`; dù cổng trả gì, việc đánh dấu đã thu vẫn là **quyết định có chủ đích của SA kèm ghi chú bắt buộc** (`02` SCR-18). Cùng một giao dịch: hoá đơn `PAID`, giao dịch `SUSPICIOUS`/`INITIATED` → `SUCCESS` (`06` §5.4), đẩy `tenants.expire_date` đúng một chu kỳ, `EXPIRED` → `ACTIVE`, ghi `PAYMENT_RECONCILE`.

### EP-03-25 · `POST /api/v1/admin/invoices` — lập hoá đơn cho một kỳ hợp đồng

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `subscriptionId` | integer | ✅ | mã của `tenant_subscriptions` | `invoices.subscription_id` |
| `amount` | number | ⬜ | VND, làm tròn đồng (BR-83) · CHECK ≥ 0 | `invoices.amount` |
| `issueDate` | string | ⬜ | `yyyy-MM-dd` | `invoices.issue_date` |
| `dueDate` | string | ⬜ | `yyyy-MM-dd` | `invoices.due_date` |

`amount` mặc định bằng `tenant_subscriptions.price`, sửa được để bù trừ khi đổi gói giữa kỳ (`BR-82`); `issueDate` mặc định hôm nay, không muộn hơn hôm nay; `dueDate` mặc định `issueDate` + 15 ngày, phải sau `issueDate`. `tenantId` **không gửi** — lấy từ kỳ hợp đồng và lưu trùng có chủ đích (`06` §3.2.5).

**Xử lý.** Kiểm kỳ chưa có hoá đơn nào khác `CANCELLED` (`BR-09`) → sinh `invoiceNo` duy nhất toàn nền tảng → ghi `PENDING` → ghi `INVOICE_CREATE` → gửi `MAIL-08` tới `tenants.admin_email` bằng `tenants.default_language`, kèm liên kết có chữ ký như `EP-03-31`. **Không ghi thông báo vào Tenant DB** — phiên kế tiếp của Tenant Admin tự kéo về (`BR-88`, `02` §5.8).

`201` với `{ "id": 31, "invoiceNo": "HD-202609-0012", "status": "PENDING", "mailSent": true }`. **Lỗi:** 422 `MSG-67` kèm số hoá đơn đang có. Thư lỗi → vẫn `201`, `mailSent: false`, giao diện hiện `MSG-52`.

## 7.5. Giám sát, nâng cấp cấu trúc, sao lưu — `SCR-21` → `SCR-23`

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-03-32** | `filter` ∈ `ALL` · `EXCEEDED` *(vượt ít nhất một hạn mức — `FR-07` kịch bản 2)* · `NEAR` *(từ 90% tới 100%)* · `month` · `q` · phân trang | Mỗi tenant: sáu cặp `{ limit, used, percent }` từ `tenant_usages` của tháng | — |
| **EP-03-33** | Như `EP-03-32` | Tệp `xlsx` | — |
| **EP-03-34** | `status` ∈ `CURRENT` · `OUTDATED` · `FAILED` | `targetVersion` *(phiên bản mới nhất của nhánh `tenant/`)* và mỗi tenant `{ tenantCode, schemaVersion, lastRun }` (`NFR-35`) | — |
| **EP-03-36** | `runCode` · `tenantId` · `status` · phân trang | Dòng `tenant_schema_upgrades`: `fromVersion`, `targetVersion`, `toVersion`, `status`, `failedScript`, `errorMessage`, `durationMs`. Giao diện hỏi theo `runCode` mỗi 2 giây khi còn `RUNNING` | — |
| **EP-03-37** | Phân trang | Dòng `tenant_backups`: `backupType`, `status`, `fileName`, `fileSizeBytes`, `schemaVersion`, `startedAt`, `createdBy` *(rỗng = bộ định thời)* | — |
| **EP-03-38** | — | `201`, bản ghi sao lưu `SUCCESS` kèm `downloadUrl` trỏ `EP-03-39`. Chạy đồng bộ: `mysqldump` một tenant ở quy mô đồ án mất vài giây | 503 `MSG-51` không kết nối được vùng dữ liệu |
| **EP-03-39** | — | Tệp `.sql.gz` | 422 `MSG-56` — tệp đã bị dọn theo chính sách giữ 7 bản (`NFR-41`) |
| **EP-03-40** | `multipart`, phần `file` — `.sql` hoặc `.zip`, ≤ 2 GB | `{ "uploadId": "…", "tenantCodeInFile": "anphat", "backedUpAt": "…", "schemaVersion": "V2", "matchesTarget": true }`. Tệp giữ tạm 30 phút | 400 `MSG-54` sai định dạng · 422 `MSG-55` mã tenant trong tệp khác tenant đích |

### EP-03-35 · `POST /api/v1/admin/schema/upgrades` — nâng cấp cấu trúc hàng loạt, lỗi không lan

`{ "tenantIds": [3, 5, 7] }` — một phần tử là *chạy lại một tenant lỗi* (`02` SCR-22). Trả **`202`** với `{ "runCode": "…" }` — UUID gom các dòng của lần chạy (`06` §3.2.9). Chạy **tuần tự từng tenant, mỗi tenant một ngữ cảnh riêng, bắt lỗi riêng**: ghi dòng `tenant_schema_upgrades` `RUNNING` → `SchemaMigrationService.migrate` của MOD-01 → `SUCCESS` cập nhật `tenants.schema_version`, hoặc `FAILED` ghi `failed_script`, `error_message` và **giữ nguyên phiên bản cũ** (`BR-06`, `NFR-24`). Chạy lại luôn **thêm dòng mới**, không sửa dòng lỗi cũ. Ghi một dòng `SCHEMA_UPGRADE` cho cả lần chạy. Tenant không ở `ACTIVE`/`SUSPENDED`/`EXPIRED` → bỏ qua và ghi vào kết quả, không chặn các tenant khác.

### EP-03-41 · `POST /api/v1/admin/tenants/{id}/restore` — phục hồi, xác nhận hai bước

| Trường | Kiểu | Bắt buộc | Ràng buộc |
|---|---|:---:|---|
| `source` | string | ✅ | `UPLOAD` hoặc `BACKUP` |
| `uploadId` | string | ✅ khi `UPLOAD` | Từ `EP-03-40`, còn hạn 30 phút |
| `backupId` | integer | ✅ khi `BACKUP` | Bản sao `SUCCESS` của **đúng** tenant này |
| `confirmCode` | string | ✅ | Khớp khít `tenantCode` (`SCR-23-M1` bước 2) |
| `acknowledgeBackedUp` | boolean | ✅ | `true` — *"Tôi đã sao lưu dữ liệu hiện tại trước khi phục hồi"* |

**Xử lý:** tự sao lưu hiện trạng thành bản `PRE_RESTORE` **trước** → kiểm tổng `checksum_sha256` và mã tenant trong tệp → nạp vào vùng dữ liệu tenant → xoá bể kết nối đang mở của tenant đó để yêu cầu kế tiếp đọc dữ liệu mới → ghi `RESTORE` kèm tệp nguồn. Trả `202`; tiến trình đọc ở `EP-03-37`. **Lỗi:** 422 `MSG-55` tệp không thuộc tenant này. Thao tác vòng đời thứ tư ghi vào Tenant DB từ phạm vi nền tảng (§1.9, `FR-09`).

## 7.6. Nhật ký, tài khoản quản trị, cảnh báo — `SCR-24`, `SCR-25`, `SCR-07`

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-03-42** | `from`, `to` · `tenantId` · `action` lặp được *(danh mục `06` §5.12)* · `actorAdminId` · phân trang, `sort` chỉ `createdAt` | Dòng `system_audit_logs` kèm `actor`, `tenant { tenantCode }` — tenant đã xoá dữ liệu vẫn hiện mã | — |
| **EP-03-43** | Như `EP-03-42` | Tệp `xlsx` | — |
| **EP-03-44** | `status` · `q` · phân trang | `id`, `username`, `fullName`, `email`, `status`, `lastLoginAt`, `lockedUntil`, `createdAt` | — |
| **EP-03-45** | `username` 3–50 `^[a-zA-Z0-9._-]+$` · `fullName` 3–100 · `email` 6–100 · `initialPassword` tuỳ chọn, theo `BR-15` — bỏ trống thì sinh ngẫu nhiên 12 ký tự | `201`, kèm `mailSent` — gửi `MAIL-07` | 400 `MSG-61` trùng tên đăng nhập hoặc thư |
| **EP-03-46** | `{ "targetStatus": "INACTIVE" }` | Tài khoản sau khi đổi. Khoá **có hiệu lực ở yêu cầu kế tiếp** — bộ lọc kiểm `system_admins.status` ở mỗi yêu cầu phạm vi nền tảng | 422 `MSG-71` nếu là tài khoản `ACTIVE` cuối cùng (`BR-12`) |
| **EP-03-47** | — | Đặt `locked_until = null`, `failed_login_attempts = 0` | — |
| **EP-03-48** | — | `mailSent`; mật khẩu mới **vẫn hiệu lực** dù thư lỗi | — Đặt `must_change_password = true`: lần đăng nhập kế **buộc đổi mật khẩu** (`02` SCR-25) |
| **EP-03-49** | `days` 1–30, mặc định 7 | Cảnh báo **tính tại chỗ** từ Master: tenant `PROVISION_FAILED`, giao dịch `SUSPICIOUS`, `SECURITY_ALERT` ở nhật ký, lần nâng cấp `FAILED`, sao lưu `FAILED`. Mỗi dòng: `type`, `title`, `occurredAt`, `link` tới `SCR-15`, `SCR-18`, `SCR-22`, `SCR-23` | — **Không có trạng thái đã đọc**: Master không có bảng thông báo nên cảnh báo được tính tại chỗ |

Không có điểm cuối **xoá** tài khoản quản trị — chỉ khoá, để giữ tham chiếu từ nhật ký (`02` SCR-25).

## 7.7. Tenant Admin xem hợp đồng và hoá đơn của chính mình

Ba điểm cuối **phạm vi tenant, chỉ đọc Master**, lọc cứng `tenant_id` = tenant trong mã thông báo — không nhận tham số tenant nào (§1.9). Điều kiện là **giữ vai trò hệ thống**, không phải mã quyền: 38 quyền không có quyền nào về hoá đơn, và `02` §5.8, §11.2 đều viết *"Tenant Admin của chính tenant"*.

| Mã | Tham số | Phản hồi |
|---|---|---|
| **EP-03-50** | Phân trang | Như `EP-03-20`, **bỏ** `note` nội bộ |
| **EP-03-51** | `status` · phân trang | Như `EP-03-24`, bỏ `tenant` |
| **EP-03-52** | — | Như `EP-03-27` **bỏ `rawResponse`**, cộng `paymentUrl` có chữ ký khi `PENDING`/`FAILED` — đích của liên kết trong thông báo `INVOICE_CREATED` (`02` §5.8) |

## 7.8. Thanh toán công khai — `SCR-19`, `SCR-20`

**Liên kết thanh toán có chữ ký.** Dạng `…/pay/{invoiceNo}?exp={epoch}&sig={chữ ký}` — `sig` = HMAC-SHA256 trên `invoiceNo|exp` bằng khoá bí mật ở biến môi trường (`NFR-15`); `exp` = `due_date` + 30 ngày. Sai chữ ký, quá hạn, hoặc số hoá đơn không có → **404 `MSG-32`** giống hệt nhau: `02` SCR-19 đòi *"không nêu hoá đơn có tồn tại hay không"*. Nhóm `/api/v1/payment/**` **không có `TenantContext`** — mọi thứ ở Master.

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-03-53** | `exp`, `sig` | `invoiceNo`, `tenantName`, `packageName`, kỳ, `amount`, `dueDate`, `status`. **Chỉ một hoá đơn**, không đi tiếp vào đâu (`04` §6.2.8). Đã `PAID` → vẫn 200, giao diện chuyển `SCR-20` biến thể đã thanh toán | 422 `MSG-68` hoá đơn đã huỷ |

### EP-03-54 · `POST /api/v1/payment/invoices/{invoiceNo}/create-url` — sinh địa chỉ sang cổng

Thân: `{ "exp": …, "sig": "…", "bankCode": "NCB" }` — `bankCode` tuỳ chọn. **Xử lý trong một giao dịch:** kiểm chữ ký liên kết → hoá đơn phải `PENDING` hoặc `FAILED` — **hoặc `PROCESSING` mà giao dịch `INITIATED` gần nhất đã quá `vnp_ExpireDate`** không có IPN: đóng giao dịch đó thành `FAILED` trong cùng giao dịch CSDL, để người bỏ dở ở trang cổng thanh toán lại được (`02` UC-A05 E5) → sinh `txn_ref` duy nhất → ghi `payment_transactions` `INITIATED` → hoá đơn `PROCESSING` → dựng tham số VNPay (`vnp_TxnRef`, `vnp_Amount` = số tiền × 100, `vnp_OrderInfo`, `vnp_ReturnUrl` trỏ trang `SCR-20`, `vnp_ExpireDate` = 15 phút) → sắp xếp theo tên rồi ký **HMAC-SHA512** (`04` §7.1). Trả `{ "paymentUrl": "https://sandbox.vnpayment.vn/…" }`; trình duyệt tự chuyển hướng. **Lỗi:** 422 `MSG-68` đã huỷ · 409 `MSG-34` đã thu, hoặc giao dịch trước còn trong thời hạn · 503 `MSG-53` không dựng được yêu cầu — hoá đơn **giữ nguyên** trạng thái cũ, cho thử lại.

### EP-03-55 · `GET /api/v1/payment/vnpay-return` — người dùng quay về

Trình duyệt chuyển **nguyên chuỗi tham số `vnp_*`** mà cổng đưa về. Máy chủ kiểm chữ ký để chống giả, rồi **đọc trạng thái từ cơ sở dữ liệu theo `vnp_TxnRef`** — **tuyệt đối không ghi sổ theo tham số này**, vì người dùng sửa được thanh địa chỉ (`04` §6.2.8). Trả một trong ba biến thể của `SCR-20`:

```json
{
  "success": true,
  "data": { "result": "PENDING", "invoiceNo": "HD-202609-0012", "responseCode": "00", "newExpireDate": null },
  "meta": null,
  "error": null
}
```

`result` ∈ `SUCCESS` *(hoá đơn `PAID` — kèm `newExpireDate`)* · `FAILED` *(giao dịch `FAILED` — kèm `responseCode` của cổng)* · `PENDING` *(IPN chưa về — giao diện hiện "đang đối soát", cho tải lại)*. Sai chữ ký → 404 `MSG-32`.

## 7.9. Cổng gọi ngược IPN

### EP-03-56 · `GET /api/v1/payment/vnpay-ipn` — nguồn chân lý duy nhất, chịu gọi lặp

**Vì sao GET.** Tài liệu tích hợp của VNPay quy định máy chủ cổng gọi địa chỉ IPN bằng **GET, tham số trên chuỗi truy vấn**. Không cần mã thông báo; **chỉ tin chữ ký** HMAC-SHA512 trên các tham số `vnp_*` đã sắp xếp. Có giới hạn tần suất (§1.8).

**Phản hồi theo khuôn của cổng**, không theo envelope (§1.3):

| Tình huống | `RspCode` | `Message` | Ghi sổ | `02` UC-A05 |
|---|---|---|---|---|
| Hợp lệ, số tiền khớp, giao dịch thành công | `00` | `Confirm Success` | Một giao dịch CSDL: giao dịch `SUCCESS` · hoá đơn `PAID`, `paid_at` · đẩy `expire_date` tới **`end_date` của kỳ gắn hoá đơn**, lấy MAX với hạn hiện tại — kỳ nhiều chu kỳ được đủ, hoá đơn chênh lệch nâng gói không cộng thêm; `EXPIRED` → `ACTIVE` · với hoá đơn chênh lệch nâng gói thì đổi `package_id` (`BR-82` b) · ghi nhật ký · gửi thư xác nhận bất đồng bộ | bước 5 → 8 |
| Giao dịch thất bại hoặc người dùng huỷ | `00` | `Confirm Success` | Giao dịch `FAILED`, hoá đơn `FAILED` — cho thanh toán lại (`06` §5.3) | E5 |
| `txn_ref` đã xử lý | `02` | `Order already confirmed` | **Không làm gì** — UNIQUE `txn_ref` kiểm trong cùng giao dịch (`BR-10`) | E3 |
| Số tiền lệch hoá đơn | `04` | `Invalid amount` | Giao dịch `SUSPICIOUS`, hoá đơn giữ `PROCESSING`, **không gia hạn**; hiện ở `EP-03-49` cho SA | E2 |
| Sai chữ ký | `97` | `Invalid signature` | **Không đổi hoá đơn**; ghi `system_audit_logs` `SECURITY_ALERT` | E1 |
| Không có `txn_ref` | `01` | `Order not found` | Không làm gì | — |
| Lỗi bất ngờ | `99` | `Unknown error` | Cuộn lại giao dịch CSDL — cổng sẽ gọi lại | — |

Cổng coi `00` và `02` là **đã xong**; mọi mã khác làm cổng gọi lại, tối đa 10 lần, cách nhau 5 phút. Vì thế trường hợp giao dịch thất bại vẫn trả `00` — việc ghi nhận thất bại đã xong, không cần cổng gọi lại. Thông báo trong ứng dụng về kết quả **không ghi vào Tenant DB** — `BR-88`.

---

# 8. MOD-05 ORGANIZATION — TỔ CHỨC, NHÂN SỰ, PHÂN QUYỀN

Bốn mươi mốt điểm cuối trên mười bảng của MOD-05 (`05` §2). Ba điều xuyên suốt cả mục:

- **Mã không sửa được sau khi lưu.** `deptCode`, `positionCode`, `roleCode`, `username` gửi lên ở `PUT` **bị bỏ qua** — `02` SCR-31, 32, 34, 36 đều ghi *"không sửa sau khi lưu"*. Mã là thứ người dùng và dữ liệu khác bám vào.
- **Mọi thay đổi quyền có hiệu lực ngay.** `EP-05-19`, `EP-05-27`, `EP-05-30`, `EP-05-31`, `EP-05-32`, `EP-05-34` gọi `PermissionCacheService.evict` **trong cùng giao dịch nghiệp vụ** — người bị gỡ quyền bị từ chối ngay ở lượt gọi kế tiếp, không chờ hết 8 giờ (`CH-13`, `ADR-19`, `RR-16`).
- **Nhật ký `tenant_audit_logs`** ghi `ORG_CHANGE`, `ROLE_CHANGE`, `PERMISSION_CHANGE`, `USER_CREATE`, `USER_LOCK`, `USER_RESET_PASSWORD`, `USER_EXPORT_DATA`, `USER_ANONYMIZE`, `USER_IMPORT`, `BRANDING_CHANGE` đúng danh mục `06` §5.12.

## 8.1. Cấp tổ chức — `SCR-30`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `levelOrder` | integer | ✅ | CHECK 1–5 · duy nhất | `org_levels.level_order` |
| `levelName` | string | ✅ | ≤ 100 ký tự | `org_levels.level_name` |
| `description` | string | ⬜ | ≤ 500 ký tự | `org_levels.description` |

Thêm từ `02` SCR-30: `levelName` 2–100 ký tự, không trùng trong tenant. `levelOrder` 1 → 5, càng nhỏ càng cao; cấp 1 là cấp gốc mang tên doanh nghiệp (`06` §9.2) — **5 cấp tính cả cấp gốc** (`RB-07`).

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-05-01** | — | Cả mảng theo `levelOrder`, mỗi cấp kèm `departmentCount` — `meta: null` | — |
| **EP-05-02** | Bảng trên, không có `levelOrder` — máy chủ gán số kế tiếp | `201` | 422 `MSG-72` đã đủ 5 cấp (`BR-20`) · 400 `MSG-61` trùng tên |
| **EP-05-03** | `levelName`, `description` | Cấp sau khi sửa — tên mới hiện ngay ở mọi nơi của tenant (`NT-08`) | 400 `MSG-61` |
| **EP-05-04** | `{ "orderedIds": [4, 1, 2, 3] }` — đủ mọi cấp, đúng một lần | Cả mảng sau khi đánh lại `levelOrder` | 422 `MSG-73` — thứ tự mới làm một đơn vị đang có ở cấp cao hơn đơn vị cha (`BR-21`) |
| **EP-05-05** | — | `data: null` | 422 `MSG-74` còn đơn vị dùng cấp này, kèm số đơn vị (`FR-19` kịch bản 3) |

## 8.2. Đơn vị — `SCR-31`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `deptCode` | string | ✅ | ≤ 30 ký tự · duy nhất | `departments.dept_code` |
| `deptName` | string | ✅ | ≤ 150 ký tự | `departments.dept_name` |
| `description` | string | ⬜ | ≤ 500 ký tự | `departments.description` |
| `levelId` | integer | ✅ | mã của `org_levels` | `departments.level_id` |
| `parentId` | integer | ⬜ | mã của `departments` | `departments.parent_id` |
| `managerId` | integer | ⬜ | mã của `users` | `departments.manager_id` |
| `deputyManagerId` | integer | ⬜ | mã của `users` | `departments.deputy_manager_id` |

Thêm từ `02` SCR-31: `deptCode` 2–30 ký tự `^[A-Z0-9_-]+$` · `deptName` 2–150 · `levelId` **phải là cấp liền sau cấp của đơn vị cha**, đơn vị gốc ở cấp 1 (`BR-21`) · `parentId` không được tạo vòng, kể cả gián tiếp — máy chủ **duyệt ngược lên gốc** chứ không chỉ kiểm cha trực tiếp (`BR-19`) · `managerId`, `deputyManagerId` là người `ACTIVE`, chưa xoá mềm, **khác nhau**.

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-05-06** | `levelId` · `parentId` · `q` trên mã và tên · phân trang; `sort` nhận `deptCode`, `deptName` | Dạng bảng của `SCR-31`: đơn vị, cấp, đơn vị cha, trưởng, phó, `memberCount`, `childCount` | — |
| **EP-05-07** | — | **Cả cây** lồng nhau, mỗi nút như dòng của `EP-05-06` cộng `children[]`. Dùng chung cho mọi ô chọn đơn vị: hồ sơ nhân viên, bộ lọc, phạm vi tài liệu, chọn bộ phận xử lý | — |
| **EP-05-08** | Bảng trên | `201` | 429 `MSG-45` vượt hạn mức số đơn vị (`FR-74`) · 422 `MSG-75` vòng lặp · 422 `MSG-76` sai bậc cấp · 400 `MSG-61` trùng mã |
| **EP-05-09** | Bảng trên, bỏ `deptCode` | Đơn vị sau khi sửa. **Đổi trưởng đơn vị không đổi các bước đã giao trước đó** — chỉ bước phân công sau thời điểm này theo người mới (`BR-81`) | 422 `MSG-75`, `MSG-76` · 400 `MSG-61` |
| **EP-05-10** | `{ "parentId": 12, "levelId": 3 }` — kéo thả cả nhánh | Nhánh sau khi chuyển. Mọi đơn vị con trong nhánh được **đánh lại cấp** theo cấp mới của gốc nhánh; nhánh nào vượt 5 cấp thì từ chối cả thao tác | 422 `MSG-75`, `MSG-76` |
| **EP-05-11** | — | `data: null` | 422 `MSG-77` còn nhân viên hoặc đơn vị con, kèm hai con số (`BR-22`). Giao diện đọc hai con số này sẵn từ `EP-05-07` để chọn hộp từ chối hay hộp xác nhận của `SCR-31-M2` |

## 8.3. Chức danh — `SCR-32`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `positionCode` | string | ✅ | ≤ 30 ký tự · duy nhất | `positions.position_code` |
| `positionName` | string | ✅ | ≤ 100 ký tự | `positions.position_name` |
| `rankLevel` | integer | ✅ | CHECK ≥ 1 | `positions.rank_level` |
| `departmentId` | integer | ⬜ | mã của `departments` | `positions.department_id` |
| `description` | string | ⬜ | ≤ 500 ký tự | `positions.description` |

Thêm từ `02` SCR-32: `positionCode` 2–30 `^[A-Z0-9_-]+$` · `positionName` 2–100 · `rankLevel` 1 → 99, **càng nhỏ càng cao**, nhiều chức danh được cùng bậc · `departmentId` rỗng = dùng chung. Thân còn nhận `defaultRoleIds: [3, 5]` — ghi lại `position_roles`, là vai trò tự gán cho nhân viên được đặt vào chức danh này (`FR-24`).

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-05-12** | `departmentId` · `q` · phân trang; `sort` nhận `rankLevel`, `positionCode` | Chức danh kèm `defaultRoles[]`, `holderCount` | — |
| **EP-05-13** | Bảng trên + `defaultRoleIds` | `201` | 400 `MSG-61` |
| **EP-05-14** | Bảng trên bỏ mã + `defaultRoleIds` — **ghi lại toàn bộ** | Chức danh sau khi sửa, kèm `rankWarning` khi đổi thứ bậc mà có bước quy trình dùng cách xác định *theo cấp bậc* | 400 `MSG-61` |
| **EP-05-15** | — | `data: null` | 422 `MSG-78` còn người giữ, kèm số người (`BR-23`) |

## 8.4. Vai trò và quyền — `SCR-33`, `SCR-34`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `roleCode` | string | ✅ | ≤ 30 ký tự · duy nhất | `roles.role_code` |
| `roleName` | string | ✅ | ≤ 100 ký tự | `roles.role_name` |
| `description` | string | ⬜ | ≤ 500 ký tự | `roles.description` |

Thêm từ `02` SCR-34: `roleCode` 2–30 `^[A-Z0-9_]+$` · `roleName` 2–100. Thân còn nhận `permissionCodes: ["TICKET_CREATE", "TICKET_VIEW_OWN"]` — **chỉ mã trong 38 quyền**, mã lạ → 400. **`isSystem` không có trong thân yêu cầu**: không đường nào tạo ra vai trò hệ thống thứ hai (`02` SCR-34, `BR-26`). **Không có điểm cuối tạo quyền** (`BR-27`). `permissionCodes` rỗng là **hợp lệ** — `MSG-80` chỉ là câu hỏi xác nhận ở giao diện, máy chủ không chặn.

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-05-16** | `q` · phân trang | Vai trò kèm `isSystem`, `permissionCount`, `holderCount` | — |
| **EP-05-17** | — | Vai trò kèm `permissionCodes[]` | — |
| **EP-05-18** | Bảng trên + `permissionCodes` | `201`. Nút *Nhân bản* ở `SCR-33` **không cần điểm cuối riêng**: giao diện đọc `EP-05-17` rồi mở `SCR-34` với dữ liệu chép sẵn, bấm *Lưu* mới gọi điểm cuối này (`02` SCR-33 *"mở SCR-34 với dữ liệu đã chép"*) | 400 `MSG-61` |
| **EP-05-19** | Bảng trên bỏ mã + `permissionCodes` — **ghi lại toàn bộ** `role_permissions` | Vai trò sau khi sửa; nhật ký `PERMISSION_CHANGE` kèm danh sách quyền thêm và bớt; xoá bộ đệm quyền của **mọi người đang giữ vai trò** | Vai trò hệ thống → **403 `MSG-30`** (`BR-26`) · 400 `MSG-61` |
| **EP-05-20** | — | `data: null`; `role_permissions` xoá theo khoá ngoại dây chuyền | 422 `MSG-79` còn người giữ, **kèm danh sách tên** (`BR-25`) · vai trò hệ thống → 403 `MSG-30` |
| **EP-05-21** | — | 38 quyền gom **9 nhóm** như `01` Phụ lục A.1: `[{ group, permissions: [{ code, name, description }] }]`. Tên và mô tả theo ngôn ngữ của `Accept-Language` | — |

## 8.5. Nhân viên — `SCR-35`, `SCR-36`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `username` | string | ✅ | ≤ 50 ký tự · duy nhất | `users.username` |
| `email` | string | ✅ | ≤ 100 ký tự · duy nhất | `users.email` |
| `fullName` | string | ✅ | ≤ 100 ký tự | `users.full_name` |
| `phone` | string | ⬜ | ≤ 20 ký tự | `users.phone` |
| `gender` | string | ⬜ | ≤ 10 ký tự · CHECK NULL hoặc IN MALE · FEMALE · OTHER | `users.gender` |
| `dob` | string | ⬜ | `yyyy-MM-dd` | `users.dob` |
| `departmentId` | integer | ✅ | mã của `departments` | `users.department_id` |
| `positionId` | integer | ✅ | mã của `positions` | `users.position_id` |
| `language` | string | ⬜ | ≤ 5 ký tự · CHECK IN vi · en · mặc định `vi` | `users.language` |
| `mustChangePassword` | boolean | ⬜ | mặc định `TRUE` | `users.must_change_password` |

Thêm từ `02` SCR-36: `username` 3–50 `^[a-zA-Z0-9._-]+$`, duy nhất **trong tenant** (`BR-14`), không sửa sau khi tạo · `email` 6–100, duy nhất trong tenant, máy chủ chuyển chữ thường · `fullName` 3–100 · `phone` 9–20 `^[0-9+().\s-]+$` · `dob` từ 16 đến 100 tuổi · `departmentId`, `positionId` **bắt buộc** ở giao diện dù cột cho phép rỗng; chức danh gắn đơn vị chỉ chọn được khi đơn vị khớp · `language` mặc định `tenant_settings.default_language` — **cố định `vi`** ở phiên bản này, Tenant Admin không đổi được (`06` §3) · `mustChangePassword` mặc định `true`. Thân tạo mới còn nhận `roleIds[]` — bỏ trống thì lấy vai trò mặc định của chức danh (`position_roles`).

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-05-22** | `q` trên họ tên, tên đăng nhập, thư · `departmentId` lặp được, **gồm cả đơn vị con** · `positionId` · `roleId` · `status`, mặc định `ACTIVE` · phân trang; `sort` nhận `fullName`, `username`, `lastLoginAt` | `id`, `username`, `fullName`, `email`, `avatarUrl`, `department { id, deptName, isManager }`, `position { id, positionName, rankLevel }`, `roles[]`, `status`, `lockedUntil`, `lastLoginAt`. **Người đã xoá mềm không bao giờ có trong danh sách** | — |
| **EP-05-23** | Như `EP-05-22` | Tệp `xlsx` | — |
| **EP-05-24** | — | Hồ sơ đủ trường, `roles[]`, `effectivePermissions[]` *(hợp các tập quyền — khối xem trước ở `SCR-36-M1`)*, `managedDepartments[]` *(các đơn vị người này làm trưởng)* | — |
| **EP-05-26** | Bảng trên, bỏ `username` | Hồ sơ sau khi sửa. Đổi đơn vị hoặc chức danh **không đổi bước đã giao** (`BR-81`). Đổi chức danh **không tự đổi vai trò** — giao diện hỏi rồi gọi `EP-05-31` nếu người dùng chọn áp vai trò mặc định mới (`02` SCR-36) | 400 `MSG-61` trùng thư |
| **EP-05-27** | `{ "targetStatus": "LOCKED", "reason": "…" }` — `targetStatus` ∈ `LOCKED` *(khoá)* · `ACTIVE` *(mở khoá — chỉ từ `LOCKED`)*; `reason` bắt buộc 5–500 khi khoá. **`INACTIVE` không nhận ở đây** — đó là xoá mềm khi nghỉ việc, qua `EP-05-30` (`06` §5.10) | Người dùng sau khi đổi. Khoá: **xoá bộ đệm quyền** — lượt gọi kế tiếp của người đó nạp lại tập quyền, thấy tài khoản không còn `ACTIVE` và bị từ chối **403 `MSG-12`**, và người đó **bị loại khỏi nhóm ứng viên** ở mọi lần phân công sau (`BR-44` giai đoạn 3, `FR-25` kịch bản 2) | 422 `MSG-81` — là người cuối cùng giữ vai trò hệ thống đang hoạt động (`BR-30`) |
| **EP-05-28** | — | Đặt `locked_until = null`, `failed_login_attempts = 0` | — |
| **EP-05-30** | `{ "reason": "…" }` 5–500 | `data: null`. **Xoá mềm**: `deleted_at`, `status = INACTIVE` — mọi đơn và nhật ký cũ vẫn hiện đúng tên (`BR-28`) | 422 `MSG-81` · 422 `MSG-83` đang là trưởng đơn vị |

### EP-05-25 · `POST /api/v1/users` — tạo tài khoản nhân viên

**Xử lý trong một giao dịch:** `QuotaService.check(SỐ_NGƯỜI_DÙNG, 1)` **trước tiên** (`FR-74`, `02` §5.7) → kiểm trùng `username`, `email` → sinh mật khẩu ban đầu ngẫu nhiên, băm BCrypt → ghi `users` → ghi `user_roles` (vai trò chọn, hoặc mặc định theo chức danh) → ghi thông báo `ACCOUNT_CREATED` → ghi `USER_CREATE`. **Sau khi giao dịch xong** mới gửi `MAIL-07` bất đồng bộ kèm mật khẩu tạm, bằng `language` của người nhận (`BR-69`) — MOD-05 tự truyền địa chỉ và ngôn ngữ cho MOD-09 (`05` §2). Mật khẩu tạm **không bao giờ có trong phản hồi**.

`201` với `{ "id": 118, "username": "tranthib", "mailSent": false }` khi thư lỗi — tài khoản **vẫn được tạo**; giao diện hiện `MSG-52`, nút *Gửi lại* gọi `EP-05-29` ở chế độ sinh ngẫu nhiên, vì mật khẩu tạm không được lưu dạng thô để gửi lại nguyên văn (`BR-70`).

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 429 | `MSG-40` | Đã đạt hạn mức số người dùng — nêu hạn mức, số hiện tại, cách xử lý (`NT-22`) |
| 400 | `MSG-61` | Trùng tên đăng nhập hoặc thư trong tenant |

### EP-05-29 · `POST /api/v1/users/{id}/reset-password` — đặt lại mật khẩu cho nhân viên

| Trường | Kiểu | Bắt buộc | Ràng buộc |
|---|---|:---:|---|
| `mode` | string | ✅ | `GENERATE` sinh ngẫu nhiên và gửi thư · `SPECIFIC` đặt mật khẩu cụ thể |
| `newPassword` | string | ✅ khi `SPECIFIC` | `BR-15`: ≥ 8 ký tự, có chữ cái và chữ số, ≤ 100 |
| `mustChangePassword` | boolean | ⬜ | Mặc định `true` |

Băm mật khẩu mới, đặt `failed_login_attempts = 0`, `locked_until = null`, ghi `USER_RESET_PASSWORD`, gửi `MAIL-07`. Phản hồi `{ "mailSent": true }` — **không trả lại mật khẩu**: ở chế độ `SPECIFIC` người quản trị đã tự gõ, giao diện hiện nó đúng một lần từ chính ô nhập (`02` SCR-36-M2). Lỗi: 400 `MSG-25` mật khẩu yếu.

### EP-05-31 · `PUT /api/v1/users/{id}/roles` — gán vai trò, kèm cách gán hàng loạt của `EP-05-32`

Thân `{ "roleIds": [1, 4] }` — **ghi lại toàn bộ** vai trò của một người. `EP-05-32` nhận `{ "userIds": [..], "roleIds": [..], "mode": "ADD" }` với `mode` ∈ `ADD` *(thêm vào vai trò hiện có)* · `REPLACE` *(thay toàn bộ)* — gán hàng loạt từ `SCR-35`, **cả lô trong một giao dịch**: một người vi phạm thì không ai đổi.

**Hai quy tắc chặn**, kiểm trên **kết quả sau khi gán**, không phải trên yêu cầu:

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 422 | `MSG-82` | Người gọi tự gỡ vai trò hệ thống **của chính mình** (`BR-29`) |
| 422 | `MSG-81` | Sau khi gán, tenant **không còn ai đang hoạt động giữ vai trò hệ thống** (`BR-30`) |

Ghi `ROLE_CHANGE` kèm vai trò *trước → sau*; xoá bộ đệm quyền của từng người bị đổi — **quyền hiệu lực là hợp các tập quyền** (`FR-24` kịch bản 1).

| Mã | Ghi chú |
|---|---|
| **EP-05-32** | Như trên; phản hồi `{ "updated": 12 }` |

## 8.6. Dữ liệu cá nhân — `SCR-36-M4`, `SCR-36-M5`

### EP-05-33 · `GET /api/v1/users/{id}/personal-data` — xuất dữ liệu cá nhân

Tham số `format` ∈ `xlsx` · `json`. **`FR-79` gom dữ liệu của module khác qua cổng `PersonalDataContributorPort`** (`05` §3.3) — MOD-05 không truy vấn `tickets`: MOD-08 đóng góp đơn đã gửi và bước đã xử lý, MOD-09 thông báo, MOD-11 phiên hỏi đáp. `xlsx` trả tệp một trang tính mỗi nhóm; `json` trả cùng nội dung để **trình duyệt tự sinh PDF** khi người dùng chọn PDF ở `SCR-36-M4` (§1.10). Mỗi lần gọi ghi `USER_EXPORT_DATA` kèm người thực hiện và người bị xuất. Chỉ tiêu `NFR-45`: tệp về tay trong ≤ 5 thao tác từ danh sách nhân viên.

### EP-05-34 · `POST /api/v1/users/{id}/anonymize` — ẩn danh tại chỗ

| Trường | Kiểu | Bắt buộc | Ràng buộc |
|---|---|:---:|---|
| `confirmFullName` | string | ✅ | Khớp **chính xác** `users.full_name` hiện tại |
| `reason` | string | ✅ | 5–500 ký tự, ví dụ số văn bản yêu cầu |

**Cập nhật tại chỗ, không xoá**: `full_name` → `Người dùng đã xoá #{id}`; xoá trắng `email`, `phone`, `avatar_url`, `dob`, `gender`; `status = INACTIVE`, `deleted_at`. **Không chạm bảng nhật ký nào** — mọi dòng `ticket_approval_logs` vẫn trỏ đúng `users.id`, chỉ tên hiển thị đổi (`NFR-46`, `NFR-38`, `BR-52`). Vì `users.email` là `NOT NULL` và duy nhất, "xoá trắng" nghĩa là thay bằng địa chỉ giả duy nhất `deleted-{id}@invalid` — miền `.invalid` được dành riêng, không bao giờ nhận thư. Ghi `USER_ANONYMIZE`. **Không hoàn tác được.**

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 400 | `MSG-58` | `confirmFullName` không khớp — `error.fields` trỏ trường này |
| 422 | `MSG-81` | Người cuối cùng giữ vai trò hệ thống |
| 422 | `MSG-83` | Đang là trưởng ít nhất một đơn vị |

## 8.7. Nhập nhân viên hàng loạt — `SCR-65`

| Mã | Tham số | Phản hồi |
|---|---|---|
| **EP-05-35** | — | Tệp `xlsx` đúng tám cột: *Tên đăng nhập · Họ và tên · Thư điện tử · Điện thoại · Mã đơn vị · Mã chức danh · Mã vai trò (cách nhau dấu phẩy) · Ngôn ngữ*, kèm trang tính thứ hai liệt kê mã đơn vị, chức danh, vai trò **đang có của chính tenant** để người nhập tra — sinh mới mỗi lần gọi theo danh mục hiện tại (`02` SCR-65) |

Tệp bảng tính là **bề mặt tấn công** (`05` §2 MOD-05, `RR-15`): máy chủ **tắt giải thực thể ngoài**, đặt trần **500 dòng** và **2 MB**, trần tỷ lệ giải nén, và đọc bằng chế độ luồng của Apache POI.

### EP-05-36 · `POST /api/v1/users/import/preview` — đọc và kiểm, chưa ghi gì

`multipart`, phần `file`. Kiểm cấu trúc cột trước — sai thì **dừng, không xử lý dòng nào** (`FR-80` kịch bản 4). Sau đó kiểm **từng dòng** đúng ràng buộc của `EP-05-25`, cộng trùng lặp **ngay trong tệp**. Phản hồi:

```json
{
  "success": true,
  "data": {
    "fileName": "nhanvien.xlsx",
    "validCount": 47,
    "errorCount": 2,
    "quota": { "limit": 50, "current": 12, "remaining": 38 },
    "rows": [
      { "row": 2, "valid": true, "username": "lethic", "fullName": "Lê Thị C", "errors": [] },
      { "row": 9, "valid": false, "username": "nguyenvana", "fullName": "Nguyễn Văn A", "errors": [ { "column": "username", "message": "Tên đăng nhập đã tồn tại." } ] }
    ]
  },
  "meta": null,
  "error": null
}
```

Giao diện thấy trước `validCount` 47 > `remaining` 38 và báo ngay, không đợi bước xác nhận. **Lỗi:** 400 `MSG-110` sai cấu trúc cột, chỉ rõ cột thiếu và thừa · 400 `MSG-111` quá 500 dòng hoặc quá 2 MB.

### EP-05-37 · `POST /api/v1/users/import` — xác nhận nhập

Gửi **lại chính tệp đó** — máy chủ không giữ trạng thái giữa hai bước, nên đọc và kiểm lại từ đầu. **Kiểm hạn mức cho cả lô trước khi tạo bất kỳ tài khoản nào** (`ADR-23`, `04` §6.1.1): số dòng hợp lệ vượt phần còn lại → **429 `MSG-112`, không tạo tài khoản nào** (`FR-80` kịch bản 3). Đủ hạn mức thì tạo mọi dòng hợp lệ trong **một giao dịch**, dòng lỗi bỏ qua; ghi **một** dòng `USER_IMPORT` tổng hợp kèm số dòng và tên tệp; gửi `MAIL-07` cho từng người **sau khi giao dịch xong**. Phản hồi `{ "created": 47, "skipped": 2, "mailFailed": 0 }`.

## 8.8. Nhận diện doanh nghiệp — `SCR-37`

Ba trường ở **`tenant_settings` trong Tenant DB**, không ở Master (`CH-15`). Bảng có đúng một dòng — ép bằng `singleton_key` (`06` §3.3.10) — nên không có điểm cuối tạo hay xoá dòng, chỉ đọc và sửa.

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-05-38** | — | `logoUrl`, `primaryColor`, `displayName`, và `tenantName` *(tên pháp lý ở Master — chỉ đọc, dùng khi chưa đặt tên hiển thị)* | — |
| **EP-05-39** | `primaryColor` `^#[0-9A-Fa-f]{6}$` · `displayName` 3–200 | Cấu hình sau khi lưu, kèm `contrastRatio` với chữ trắng. Dưới 4.5:1 **vẫn lưu**, giao diện nhắc (`02` SCR-37) | — |
| **EP-05-40** | `multipart`, phần `file` — `png`, `jpg`, `jpeg`, `svg`; ≤ 1 MB; cạnh dài ≤ 1024 px. **Tệp `svg` được làm sạch** — gỡ thẻ `script` và thuộc tính sự kiện trước khi lưu, vì logo hiện trên mọi trang (`NFR-19`) | `logoUrl` mới | 400 `MSG-84` |
| **EP-05-41** | — | Ba trường về rỗng — mọi người dùng thấy nhận diện mặc định của nền tảng ở lần tải trang kế | — |

Người dùng thường **không đọc qua `EP-05-38`**: nhận diện đi kèm `EP-04-15` `/me` cho khung ứng dụng và `EP-04-08` cho màn đăng nhập.

---

# 9. MOD-04 AUTH — XÁC THỰC VÀ TÀI KHOẢN

MOD-04 **sở hữu chính sách, không sở hữu danh tính** (`05` §2): cột đăng nhập nằm ở `users` (MOD-05) và `system_admins` (MOD-03), còn hạn 8 giờ, 5 lần sai khoá 15 phút, liên kết 30 phút dùng một lần nằm ở đây. Hai phạm vi **tách hẳn nhau** — cùng một cặp tên và mật khẩu của người dùng tenant đăng nhập ở trang nền tảng thì bị từ chối như sai mật khẩu (`FR-12` kịch bản 2, `BR-13`, `OS-04`).

## 9.1. Chính sách dùng chung cho cả hai phạm vi

| Hạng mục | Quy định | Căn cứ |
|---|---|---|
| Mật khẩu mới | ≥ 8 ký tự, có ít nhất một chữ cái và một chữ số, ≤ 100 ký tự, **khác mật khẩu hiện tại**. BCrypt độ mạnh 10 | `BR-15`, `NFR-16` |
| Chống dò mật khẩu | Sai 5 lần **liên tiếp** → `locked_until` = hiện tại + 15 phút; đang khoá thì **đúng mật khẩu vẫn từ chối**; đăng nhập đúng đặt bộ đếm về 0 | `BR-18`, `FR-18` |
| Mã đặt lại | 32 byte ngẫu nhiên, mã hoá URL-safe; cơ sở dữ liệu **chỉ giữ SHA-256** ở `reset_token_hash`; hạn 30 phút | `BR-17`, `06` §3.2.1 |
| **Mã đặt lại đã dùng** | Đặt lại thành công thì **xoá `reset_token_expiry` nhưng giữ `reset_token_hash`** làm dấu "đã dùng" — nhờ đó phân biệt được ba trường hợp: không tìm thấy băm → `MSG-21` · có băm, hạn rỗng → **`MSG-23` đã dùng** · có băm, quá hạn → `MSG-22`. Yêu cầu liên kết mới thì ghi đè băm cũ | `FR-16` kịch bản 3 — giữ băm thì `MSG-23` mới xuất hiện được |
| Không lộ tài khoản | Sai tên đăng nhập và sai mật khẩu trả **cùng** `MSG-10`; quên mật khẩu với địa chỉ không tồn tại trả **cùng** `MSG-20`, **thời gian phản hồi tương đương** — máy chủ vẫn chạy một phép băm giả | `FR-16` kịch bản 4, `02` SCR-03 |
| Giới hạn tần suất | Nhóm này có ngưỡng riêng theo địa chỉ IP (§1.8) — bổ sung cho `BR-18` vốn chỉ chặn theo tài khoản | §1.8 |

## 9.2. Phạm vi nền tảng — `SCR-01`, `SCR-03` → `SCR-05`, `SCR-08`

### EP-04-01 · `POST /api/v1/admin/auth/login` — đăng nhập nền tảng

Thân `{ "username": "…", "password": "…" }` — `username` 3–50, `password` 8–100. Tra `system_admins` **ở Master**, không đụng Tenant DB nào. Thành công: đặt `failed_login_attempts = 0`, ghi `last_login_at`, ghi `system_audit_logs` `LOGIN`, trả mã thông báo **không có claim `tenant`**.

```json
{
  "success": true,
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9…",
    "expiresAt": "2026-09-29T10:15:00Z",
    "user": { "id": 1, "username": "sa", "fullName": "Quản trị nền tảng", "scope": "PLATFORM" }
  },
  "meta": null,
  "error": null
}
```

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 401 | `MSG-10` | Sai tên đăng nhập hoặc mật khẩu — không nói rõ sai cái nào |
| 403 | `MSG-12` | Tài khoản `INACTIVE` |
| 429 | `MSG-11` | Đang khoá tạm — kèm số phút còn lại |
| 429 | `MSG-17` | Vượt giới hạn tần suất theo IP (§1.8) |

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-04-02** | — | `data: null`; ghi `system_audit_logs` hành động đăng xuất (`FR-14` kịch bản 2). Trình duyệt xoá `sflow.token` dù lời gọi thành công hay không | — |
| **EP-04-03** | `{ "email": "…" }` — 6–100, máy chủ cắt khoảng trắng và chuyển chữ thường | **Luôn** `200` với `MSG-20`, kể cả địa chỉ không tồn tại và kể cả thư lỗi (`BR-70`). Có tài khoản thì ghi băm và hạn, gửi `MAIL-02` | — |
| **EP-04-04** | `{ "token": "…" }` | `{ "valid": true, "expiresAt": "…" }` — giao diện gọi khi mở `SCR-04` để báo lỗi **trước khi** người dùng gõ mật khẩu | 400 `MSG-21` · `MSG-22` · `MSG-23` |
| **EP-04-05** | `{ "token": "…", "newPassword": "…", "confirmPassword": "…" }` | `MSG-24`. Băm mật khẩu mới, đánh dấu mã đã dùng (§9.1), đặt bộ đếm sai về 0, gỡ khoá tạm | 400 `MSG-21`, `MSG-22`, `MSG-23` · `MSG-25` mật khẩu yếu, `error.fields` nêu điều kiện thiếu · `MSG-26` hai ô không khớp |
| **EP-04-06** | `{ "currentPassword": "…", "newPassword": "…", "confirmPassword": "…" }` | `MSG-24`; ghi `system_audit_logs` | 400 `MSG-27` sai mật khẩu hiện tại — không tiết lộ mật khẩu đúng · `MSG-25` · `MSG-26` |
| **EP-04-07** | — | `{ "id", "username", "fullName", "email", "scope": "PLATFORM", "mustChangePassword" }` cho khung ứng dụng. `mustChangePassword = true` → chuyển `SCR-05` biến thể bắt buộc, và mọi điểm cuối nền tảng khác trả 403 `MSG-30` cho tới khi đổi — cùng cách với `EP-04-14`. **Ngôn ngữ của System Admin chỉ lưu ở trình duyệt** — `system_admins` không có cột ngôn ngữ; thư gửi SA dùng tiếng Việt — giới hạn đã biết, chưa có nhu cầu thêm cột | — |

## 9.3. Trước đăng nhập — nhóm `/api/v1/auth/tenants/{code}/*`

Bốn điểm cuối duy nhất đọc mã tenant từ đường dẫn (§1.1). **Mọi điểm cuối trong nhóm bỏ qua tiêu đề `Authorization`**: người đã đăng nhập tenant A mở trang đăng nhập của tenant B thì vẫn đăng nhập vào B đúng như địa chỉ nói — đây là đúng ý, không phải lỗ hổng, vì kết quả là một mã thông báo **mới** của B, không phải quyền truy cập B bằng mã thông báo của A.

**Tenant chưa sẵn sàng** — `PENDING`, `PROVISIONING`, `PROVISION_FAILED`, hoặc `TERMINATED` đã xoá dữ liệu — được đối xử **như mã không tồn tại**: 404 `MSG-32`. Chúng chưa có hoặc không còn vùng dữ liệu nào để đăng nhập.

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-04-08** | — | `{ "tenantCode", "displayName", "logoUrl", "primaryColor", "defaultLanguage" }` — `displayName` là `tenant_settings.display_name`, rỗng thì `tenants.tenant_name`; chưa cấu hình thì bộ mặc định của nền tảng, **không để trống** (`02` SCR-02 mục c). **Không có trạng thái tenant** trong phản hồi — trạng thái chỉ được nói **sau khi mật khẩu đúng** (`BR-11`) | 404 `MSG-32` mã không tồn tại hoặc tenant chưa sẵn sàng |
| **EP-04-11** | `{ "email": "…" }` | Như `EP-04-03`, trên `users` của đúng tenant; `MAIL-02` bằng `users.language` của **người nhận** (`BR-69`) | — |
| **EP-04-12** | `{ "token": "…" }` | Như `EP-04-04` | 400 `MSG-21`, `MSG-22`, `MSG-23` |
| **EP-04-13** | Như `EP-04-05` | Như `EP-04-05`; cộng đặt `must_change_password = false` (`02` SCR-04) | Như `EP-04-05` |

### EP-04-09 · `POST /api/v1/auth/tenants/{code}/login` — đăng nhập tenant và xác lập ngữ cảnh

**Điểm cuối minh hoạ trọng tâm học thuật số hai**: nơi duy nhất mã tenant đi từ đường dẫn vào `TenantContext`. Sơ đồ tuần tự ở `04` §6.2.1.

Thân `{ "username": "…", "password": "…" }` — `username` 3–50 `^[a-zA-Z0-9._-]+$`, `password` 8–100.

**Xử lý — thứ tự này là bắt buộc:**

1. Tra `tenants` theo `{code}` ở Master. Không có, hoặc chưa sẵn sàng → 404 `MSG-32`.
2. Nạp `TenantContext` từ `{code}`; `TenantRoutingDataSource` chọn — hoặc **dựng lười** — bể kết nối của đúng tenant. Không kết nối được → 503 `MSG-51`, **không lộ tên máy chủ hay tên CSDL** (`NFR-27`).
3. Tra `users.username` **trong vùng dữ liệu đó** — hai tenant trùng tên đăng nhập không xung đột (`BR-14`, `FR-13` kịch bản 1).
4. Kiểm khoá tạm → đối chiếu băm → sai thì tăng bộ đếm, đủ 5 thì khoá 15 phút (`BR-18`).
5. **Chỉ khi mật khẩu đúng** mới kiểm trạng thái tenant (`BR-11`, `02` SCR-02 mục b.3). Quá `expire_date` mà còn `ACTIVE` → chuyển `EXPIRED` ngay tại đây (`BR-85`, §1.9). Chưa tới `tenants.effective_date` → 403 `MSG-18` nêu ngày bắt đầu — tenant có ngày hiệu lực ở tương lai đã khởi tạo xong nhưng chưa dùng được (`02` UC-A02 A2).
6. Kiểm `users.status` và `deleted_at`.
7. Đặt bộ đếm về 0, ghi `last_login_at`, ghi `tenant_audit_logs` `LOGIN`, trả mã thông báo `{ sub, tenant, iat, exp }` — **không kèm tập quyền** (`CH-13`).
8. Khối `finally` của yêu cầu xoá `TenantContext` như mọi yêu cầu khác (`RR-01`).

```json
{
  "success": true,
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9…",
    "expiresAt": "2026-09-29T10:15:00Z",
    "mustChangePassword": true,
    "privacyNoticeRequired": true,
    "user": { "id": 42, "username": "nguyenvana", "fullName": "Nguyễn Văn A", "language": "vi" }
  },
  "meta": null,
  "error": null
}
```

`mustChangePassword: true` → giao diện chuyển thẳng `SCR-05` biến thể bắt buộc (`02` UC-B02 E6). `privacyNoticeRequired` = `users.privacy_notice_ack_at` rỗng — cờ để giao diện hiện thông báo xử lý dữ liệu cá nhân của `NFR-47` rồi gọi `EP-04-21`.

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 404 | `MSG-32` | Mã tenant không có hoặc tenant chưa sẵn sàng |
| 503 | `MSG-51` | Không kết nối được vùng dữ liệu tenant |
| 401 | `MSG-10` | Sai tên đăng nhập hoặc mật khẩu |
| 429 | `MSG-11` | Đang khoá tạm do dò mật khẩu |
| 403 | `MSG-13` · `MSG-14` · `MSG-15` | Mật khẩu **đúng** nhưng tenant `SUSPENDED` · `EXPIRED` · `TERMINATED` — nói rõ nguyên nhân **thuộc về doanh nghiệp**, không phải mật khẩu (`FR-13` kịch bản 3) |
| 403 | `MSG-18` | Mật khẩu **đúng** nhưng chưa tới ngày hiệu lực của doanh nghiệp |
| 403 | `MSG-12` | Tài khoản `LOCKED` *(khoá)*, hoặc `INACTIVE` *(đã xoá mềm khi nghỉ việc)* |
| 429 | `MSG-17` | Vượt giới hạn tần suất theo IP |

## 9.4. Sau đăng nhập — phiên và hồ sơ cá nhân

### EP-04-15 · `GET /api/v1/auth/me` — danh tính, tập quyền, mô-đun, nhận diện

Vì mã thông báo **không mang quyền**, trình duyệt cần một chỗ để lấy tập quyền mà dựng menu (`04` §5.2, `11` §7.1 `sessionStore`). Gọi ngay sau đăng nhập, sau mỗi lần tải lại trang, và khi một lời gọi bị 403 bất ngờ — dấu hiệu quyền vừa đổi.

```json
{
  "success": true,
  "data": {
    "user": { "id": 42, "username": "nguyenvana", "fullName": "Nguyễn Văn A", "avatarUrl": null, "language": "vi", "departmentId": 5, "positionId": 3 },
    "tenant": { "code": "anphat", "displayName": "Công ty TNHH An Phát", "logoUrl": null, "primaryColor": "#1677FF" },
    "permissions": ["ORG_VIEW", "FORM_VIEW", "TICKET_CREATE", "TICKET_VIEW_OWN", "TICKET_PROCESS", "KNOWLEDGE_QUERY"],
    "isTenantAdmin": false,
    "managedDepartmentIds": [],
    "modules": { "tickets": true, "report": true, "ai": false },
    "mustChangePassword": false,
    "privacyNoticeRequired": false
  },
  "meta": null,
  "error": null
}
```

`permissions` đọc qua **cùng bộ đệm** mà `@PreAuthorize` dùng — menu và máy chủ không bao giờ lệch nhau quá TTL. Đây vẫn chỉ là lớp **trải nghiệm**: máy chủ kiểm lại ở mọi điểm cuối (`04` §5.5, `NFR-14`). `modules` là `features_json` của gói (`FR-75`). `isTenantAdmin` để hiện mục *Hoá đơn* và `SCR-28` — hai chỗ duy nhất kiểm theo vai trò (§1.6).

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-04-10** | — | `data: null`; ghi `tenant_audit_logs` hành động đăng xuất (`FR-14` kịch bản 2) | — |
| **EP-04-14** | Như `EP-04-06` | `MSG-24`; đặt `must_change_password = false`; ghi nhật ký. Ở biến thể bắt buộc, **mọi điểm cuối khác trừ `EP-04-10`, `EP-04-14`, `EP-04-15` trả 403 `MSG-30` khi `must_change_password = true`** — chặn ở máy chủ, không chỉ ở giao diện (`02` SCR-05 *"mọi cố gắng đi tới màn hình khác đều bị đưa trở lại"*) | 400 `MSG-27`, `MSG-25`, `MSG-26` |
| **EP-04-16** | — | Hồ sơ của chính mình như `SCR-06` mục d: trường sửa được và trường chỉ đọc *(đơn vị, chức danh, vai trò)* | — |
| **EP-04-17** | `phone`, `gender`, `dob`, `language` — đúng ràng buộc của `EP-05-25`. `fullName`, `email`, `departmentId`, `positionId` gửi lên **bị bỏ qua** (`BR-24`) | Hồ sơ sau khi sửa | 400 `MSG-58` sai định dạng |
| **EP-04-18** | `multipart`, phần `file` — `jpg`, `jpeg`, `png`; ≤ 2 MB; cạnh ngắn ≥ 100 px | `avatarUrl` mới | 400 `MSG-84` |
| **EP-04-19** | — | `avatarUrl: null` | — |
| **EP-04-20** | `{ "language": "en" }` | Ngôn ngữ mới — giao diện đổi **không cần đăng nhập lại** (`NFR-26`); thư sau thời điểm này gửi bằng ngôn ngữ mới (`BR-69`). Nội dung do tenant nhập giữ nguyên (`OS-09`) | — |
| **EP-04-21** | — | Ghi `users.privacy_notice_ack_at` = hiện tại **một lần**; gọi lại không đổi mốc — mốc là chứng cứ nghiệm thu của `NFR-47` | — |

---

# 10. MOD-07 WORKFLOW — QUY TRÌNH VÀ PHÂN CÔNG

Một trong ba module thể hiện trọng tâm *tenant tự tuỳ biến* (`05` §2). Bốn điều kiến trúc đã chốt đi thẳng vào hình dạng điểm cuối:

- **Quy trình không đánh phiên bản** (`BR-37`). Sửa quy trình đang dùng **không ảnh hưởng đơn đang chạy**, vì mỗi đơn chạy trên bản sao bước của riêng nó (`BR-39`, `BR-50`) — nên không có điểm cuối nào phải hỏi *"áp cho đơn cũ hay không"*.
- **Bước nối tiếp theo `step_order`, không có cạnh, không nhánh song song** (`OS-01`, `BR-38`). Rẽ nhánh là **điều kiện bỏ qua bước**, sửa ở `EP-07-19`.
- **Phân công hai chiều, hai điểm cuối.** Chiều 1 — *cách xác định nhóm ứng viên* — nằm trong thân bước (`EP-07-12`, `EP-07-13`, quyền `WORKFLOW_EDIT`). Chiều 2 — *luật chọn trong nhóm* — **tách riêng** `EP-07-16`, quyền `ASSIGNMENT_RULE_EDIT`. Một điểm cuối, một quyền, để phép đo `NFR-14` đếm được.
- **Không có luật mặc định ở bất kỳ cấp nào** (`FR-39`, `BR-86`). Bước giải ra nhiều người mà chưa chọn luật thì **không xuất bản được** — `EP-07-09` mục 4.

Nhật ký `WORKFLOW_CHANGE` ghi **khi xuất bản** (`EP-07-10`), đúng `06` §8.2 dòng `SCR-46` — sửa bản nháp không ghi nhật ký từng lần lưu.

## 10.1. Quy trình — `SCR-45`, `SCR-46`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `workflowCode` | string | ✅ | ≤ 30 ký tự · duy nhất | `workflows.workflow_code` |
| `workflowName` | string | ✅ | ≤ 200 ký tự | `workflows.workflow_name` |
| `description` | string | ⬜ | ≤ 500 ký tự | `workflows.description` |

Thêm từ `02` SCR-45: `workflowCode` 2–30 `^[A-Z0-9_-]+$`, không sửa sau khi lưu · `workflowName` 3–200.

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-07-01** | `status` lặp được, mặc định `DRAFT` và `PUBLISHED` · `q` · phân trang; `sort` nhận `workflowCode`, `createdAt` | Quy trình kèm `stepCount`, `formCount`, `status`. `SCR-41` gọi với `status=PUBLISHED` để chọn quy trình cho mẫu đơn — vì thế nhận cả `FORM_EDIT` | — |
| **EP-07-02** | — | Quy trình kèm `steps[]` theo `stepOrder`, mỗi bước đủ cấu hình của §10.2 cộng `conditions[]` | — |
| **EP-07-03** | Bảng trên | `201`, `status = DRAFT` | 400 `MSG-61` trùng mã |
| **EP-07-04** | `workflowName`, `description` | Quy trình sau khi sửa. **Sửa được cả khi đã `PUBLISHED`** — đơn đang chạy không đổi (`BR-39`) | — |
| **EP-07-05** | — | `data: null` — chỉ `DRAFT` và **chưa mẫu đơn nào gán** | 422 `MSG-89` kèm danh sách mẫu đơn |
| **EP-07-06** | `{ "workflowCode": "…", "workflowName": "…" }` | `201` — bản sao `DRAFT` chép **toàn bộ** bước, điều kiện và luật chọn; `last_assigned_user_id` **không chép** — con trỏ xoay vòng bắt đầu lại | 400 `MSG-61` |
| **EP-07-07** | — | `status = ARCHIVED`. Mẫu đơn đang gán **giữ tham chiếu** nhưng không xuất bản lại được cho tới khi gán quy trình khác (`02` SCR-45). Giao diện gọi `EP-07-08` trước để cảnh báo danh sách mẫu đơn bị ảnh hưởng (`FR-36` kịch bản 2) | Không ở `PUBLISHED` → 409 `MSG-34` |
| **EP-07-08** | — | `[{ formId, formCode, formName, status, version }]` — mẫu đơn đang gán quy trình này | — |
| **EP-07-11** | — | Mô hình hiển thị cho sơ đồ **tự sinh, chỉ xem** (`FR-41`, `OS-02`): `nodes[]` *(bước, loại, tóm tắt hai chiều phân công, tóm tắt điều kiện)*, `edges[]` *(nối tiếp theo `stepOrder`; bước có điều kiện vẽ thêm cạnh vòng qua)*. Bố cục do trình duyệt tính bằng dagre; xuất PNG, PDF ở trình duyệt (§1.10) | — |

### EP-07-09 · `GET /api/v1/workflows/{id}/validation` — bảy mục kiểm trước khi xuất bản

Chạy đúng bảy mục của `02` SCR-46-M1, **không ghi gì** — giao diện gọi khi mở hộp xuất bản. Nhận cả `WORKFLOW_EDIT` để người soạn tự kiểm trước khi nhờ người có quyền xuất bản.

```json
{
  "success": true,
  "data": {
    "valid": false,
    "checks": [
      { "no": 1, "rule": "BR-41", "passed": true },
      { "no": 2, "rule": "BR-87", "passed": true },
      { "no": 3, "rule": "FR-39", "passed": true },
      { "no": 4, "rule": "FR-39", "passed": false, "stepId": 17, "stepOrder": 2, "message": "Bước 2 có thể giải ra nhiều người nhưng chưa chọn luật chọn. Hệ thống không tự gán luật nào." },
      { "no": 5, "rule": "FR-39", "passed": true },
      { "no": 6, "rule": "FR-39", "passed": true },
      { "no": 7, "rule": "BR-38", "passed": true }
    ],
    "summary": { "steps": 3, "conditionalSteps": 2, "minStepsPerTicket": 1, "maxStepsPerTicket": 3 }
  },
  "meta": null,
  "error": null
}
```

Mục 4 cần biết bước **có thể** giải ra nhiều người: `SPECIFIC_USER` luôn một người; `DEPARTMENT_MANAGER` luôn một người *(trưởng đơn vị của người gửi hoặc cấp trên)*; ba cách còn lại — `RANK_THRESHOLD`, `SPECIFIC_ROLE`, `DEPARTMENT_POOL` — **coi là có thể nhiều**, kể cả khi hôm nay chỉ có một người thoả, vì nhóm đổi theo nhân sự. `summary` cho câu *"đơn sẽ sinh từ {min} tới {max} bước"*: `min` = số bước không điều kiện, `max` = tổng số bước.

### EP-07-10 · `POST /api/v1/workflows/{id}/publish` — xuất bản quy trình

Chạy lại **đúng** bảy mục của `EP-07-09` trong giao dịch — không tin kết quả giao diện gửi lên. Đạt hết → `status = PUBLISHED`, ghi `WORKFLOW_CHANGE`; mẫu đơn gán quy trình này đủ điều kiện xuất bản về mặt quy trình (`FR-42` kịch bản 3). Không đạt → **422 `MSG-113`**, `error.fields` là các mục không đạt với khoá `check-<số>`. Không ở `DRAFT` → 409 `MSG-34`.

## 10.2. Bước và phân công — `SCR-46`, `SCR-47`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `stepName` | string | ✅ | ≤ 150 ký tự | `workflow_steps.step_name` |
| `stepCode` | string | ✅ | ≤ 30 ký tự | `workflow_steps.step_code` |
| `stepType` | string | ✅ | ≤ 20 ký tự · CHECK IN APPROVAL · TASK | `workflow_steps.step_type` |
| `approverType` | string | ✅ | ≤ 30 ký tự · CHECK IN DEPARTMENT_MANAGER · RANK_THRESHOLD · SPECIFIC_USER · SPECIFIC_ROLE · DEPARTMENT_POOL | `workflow_steps.approver_type` |
| `approverRankLevel` | integer | ⬜ | CHECK NULL hoặc ≥ 1 | `workflow_steps.approver_rank_level` |
| `approverUserId` | integer | ⬜ | mã của `users` | `workflow_steps.approver_user_id` |
| `approverRoleId` | integer | ⬜ | mã của `roles` | `workflow_steps.approver_role_id` |
| `handlingDepartmentId` | integer | ⬜ | mã của `departments` | `workflow_steps.handling_department_id` |
| `fallbackUserId` | integer | ⬜ | mã của `users` | `workflow_steps.fallback_user_id` |
| `slaHours` | integer | ⬜ | CHECK NULL hoặc > 0 | `workflow_steps.sla_hours` |

Thêm từ `02` SCR-47: `stepName` 2–150 · `stepCode` 2–30 `^[A-Z0-9_]+$`, duy nhất trong quy trình · `slaHours` 1 → 8760, rỗng là không đặt hạn. **Trường phụ bắt buộc theo `approverType`** — kiểm chéo ở máy chủ, không chỉ ở giao diện:

| `approverType` | Bắt buộc | Nghĩa |
|---|---|---|
| `DEPARTMENT_MANAGER` | — | Trưởng đơn vị của người gửi; không có thì đi ngược lên cây |
| `RANK_THRESHOLD` | `approverRankLevel` 1–99 | Mọi người có chức danh `rank_level` ≤ ngưỡng — càng nhỏ càng cao |
| `SPECIFIC_USER` | `approverUserId` — người `ACTIVE` | Đúng một người. **Thiếu → 400 `MSG-94`** (`FR-39` kịch bản 3) |
| `SPECIFIC_ROLE` | `approverRoleId` | Mọi người giữ vai trò |
| `DEPARTMENT_POOL` | `handlingDepartmentId` | Mọi người trong bộ phận |

**`stepOrder` và `assignmentRuleType` không có trong thân** — thứ tự đổi ở `EP-07-15`, luật chọn ở `EP-07-16`. **Không có cột, không có trường *bước cuối*** (`BR-87`).

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-07-12** | Bảng trên | `201`, bước nằm **cuối** danh sách | 422 `MSG-90` đã đủ 7 bước (`RB-08`, `FR-37` kịch bản 2) · 400 `MSG-94` · 400 `MSG-61` trùng mã bước |
| **EP-07-13** | Bảng trên | Bước sau khi sửa. Đổi `approverType` sang cách luôn ra một người thì **giữ nguyên** `assignmentRuleType` đã chọn — luật chỉ chạy khi nhóm > 1 người (`BR-43`), để nguyên vô hại | 400 `MSG-94`, `MSG-61` |
| **EP-07-14** | — | `data: null`; điều kiện của bước xoá dây chuyền; các bước sau **đánh lại `stepOrder`** cho liên tục (`BR-38`) | 422 `MSG-91` — là bước **không điều kiện duy nhất** (`BR-87`) |
| **EP-07-15** | `{ "orderedStepIds": [21, 19, 20] }` — đủ mọi bước, đúng một lần | Danh sách bước sau khi đánh lại 1 → n. Đơn đang chạy không đổi (`FR-45` kịch bản 2) | 400 thiếu hoặc thừa bước |
| **EP-07-17** | `{ "approverType", "approverRankLevel", "approverUserId", "approverRoleId", "handlingDepartmentId", "sampleRequesterId" }` — cấu hình **đang soạn**, chưa lưu; `sampleRequesterId` tuỳ chọn, cần cho `DEPARTMENT_MANAGER` | `{ "candidates": [{ userId, fullName, departmentName, positionName }], "multiple": true, "delegationsApplied": [] }` — chạy **giai đoạn 1 và 2** của `BR-44` (giải nhóm, thay người đang uỷ quyền). Rỗng → giao diện cảnh báo *"không giải ra ứng viên nào, đơn sẽ chuyển cho người dự phòng"* | — |

### EP-07-16 · `PUT /api/v1/workflows/{id}/steps/{stepId}/assignment-rule` — luật chọn (FR-39 chiều 2)

Thân `{ "assignmentRuleType": "ROUND_ROBIN" }` — một trong bốn giá trị, **hoặc `null`** để bỏ chọn.

| Giá trị | Chọn thế nào trong nhóm ứng viên | Khi chạy |
|---|---|---|
| `ROUND_ROBIN` *chia đều* | Người kế sau `last_assigned_user_id`, **khoá dòng `workflow_steps`** khi cập nhật con trỏ (`BR-45`) | `EP-08-07`, `EP-08-16`, `EP-08-27` |
| `LOAD_BALANCING` *cân tải* | Người đang giữ ít bước chưa xong nhất; hoà thì người có `MAX(ticket_steps.started_at)` cũ nhất — **không cột lưu sẵn** (`06` §1.1) | như trên |
| `QUEUE` *hàng đợi chung* | Không chọn ai — `assignee_user_id` rỗng, ai trong nhóm cũng nhận được ở `EP-08-29` | như trên |
| `MANUAL` *giao tay* | Không chọn ai — trưởng đơn vị phân công bằng `EP-08-22` | như trên |

Luật **chỉ chạy khi giai đoạn 1–3 của `BR-44` còn hơn một người**, và **chỉ chọn trong nhóm của chính bước đó** (`BR-43`, `BR-86`). Đặt luật cho bước luôn ra một người vẫn được lưu — nó đơn giản không bao giờ chạy. **Lỗi:** 422 `MSG-93` khi gửi `null` cho bước có thể nhiều người — tương đương chặn lưu ở `02` SCR-47; quy trình vẫn lưu được ở trạng thái nháp nhưng `EP-07-10` sẽ từ chối.

## 10.3. Điều kiện áp dụng bước — `SCR-48`

**Điều kiện lưu có cấu trúc**, không có ô biểu thức tự do, không bộ phân tích cú pháp (`BR-40`, `FR-38` kịch bản 3).

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-07-18** | — | Trường dùng được: `[{ fieldKey, fieldLabel, fieldType, options[], operators[] }]` — **giao** của trường ở **mọi** mẫu đơn đang gán quy trình (`02` SCR-48: nhiều mẫu đơn → chỉ trường có mặt ở tất cả). `operators` lọc theo kiểu: `NUMBER`, `DATE` không có `CONTAINS`; `CHECKBOX` chỉ `EQ`, `NE`. Chưa mẫu đơn nào gán → mảng rỗng, giao diện báo *"chưa biết chọn trường từ mẫu đơn nào"* | — |
| **EP-07-20** | `{ "conditions": [ … như thân EP-07-19 … ], "values": { "so_ngay": 10 } }` | `{ "applies": true, "trace": [ { "orderIndex": 1, "fieldKey": "so_ngay", "operator": "GT", "value": "3", "actual": 10, "result": true } ] }` — chạy **đúng hàm đánh giá** mà `EP-08-07` dùng khi gửi đơn (`02` §5.1), nên *"thử"* và *"thật"* không thể lệch | 400 `MSG-58` giá trị thử sai ràng buộc của trường |

### EP-07-19 · `PUT /api/v1/workflows/{id}/steps/{stepId}/conditions` — ghi lại toàn bộ điều kiện của một bước

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `fieldKey` | string | ✅ | ≤ 50 ký tự | `workflow_step_conditions.field_key` |
| `operator` | string | ✅ | ≤ 20 ký tự · CHECK IN EQ · NE · GT · GTE · LT · LTE · CONTAINS · IN | `workflow_step_conditions.operator` |
| `value` | string | ✅ | ≤ 255 ký tự | `workflow_step_conditions.value` |
| `logicOperator` | string | ⬜ | ≤ 5 ký tự · CHECK NULL hoặc IN AND · OR | `workflow_step_conditions.logic_operator` |

Thân `{ "conditions": [ { "fieldKey": "so_ngay", "operator": "GT", "value": "3", "logicOperator": null } ] }` — thứ tự trong mảng thành `orderIndex` 1 → 10. `logicOperator` nối điều kiện này **với điều kiện liền trước** — điều kiện đầu tiên để `null`. Mảng rỗng = bước trở về *luôn áp dụng*.

**Kiểm ở máy chủ:** tối đa **10** điều kiện · `fieldKey` phải thuộc `EP-07-18` (`BR-47`) · `operator` hợp với kiểu trường · `IN` nhận danh sách phân tách bằng dấu phẩy · `value` hợp với **ràng buộc của chính trường đó** ở `validation_rules` — trường `so_ngay` khoảng 1–60 thì không nhận 100 (`02` SCR-48) · xoá hết điều kiện của một bước mà các bước khác **đều** có điều kiện thì vẫn cho — ngược lại, **thêm** điều kiện vào bước không điều kiện duy nhất → **422 `MSG-91`** (`BR-87`). Phản hồi: danh sách điều kiện sau khi ghi kèm câu tóm tắt dùng ở `SCR-46`, `SCR-49`. **Lỗi:** 400 `MSG-58` với `error.fields` trỏ đúng dòng — khoá `conditions[2].value`.

---

# 11. MOD-06 FORMTEMPLATE — MẪU ĐƠN ĐỘNG

Module thứ ba của trọng tâm *tenant tự tuỳ biến*: doanh nghiệp tự dựng cấu trúc đơn **mà không cần lập trình viên** (`GĐ-08`). Cơ chế trung tâm là **phiên bản**: mỗi phiên bản là một bản ghi `form_templates` riêng, cùng `form_code`, và `tickets.form_id` trỏ thẳng vào bản ghi phiên bản — **không có cột `tickets.form_version`**. Mỗi mã mẫu đơn tối đa **một** phiên bản `PUBLISHED`, ép bằng UNIQUE trên cột sinh `published_form_code` (`06` §3.3.15).

## 11.0. Sao chép khi sửa — cách hiểu cơ chế phiên bản của tài liệu này

`02` UC-D06 bước 4–5 mô tả việc **tạo bản ghi phiên bản mới lúc xuất bản**. Nhưng trước khi xuất bản, người quản trị phải sửa **ở đâu đó** — sửa thẳng lên bản đang `PUBLISHED` thì đơn cũ trỏ vào bản ghi đó sẽ **đổi cấu trúc ngay lúc sửa**, trái `BR-31`, và người dùng cuối thấy mẫu đơn sửa dở. Vì vậy tài liệu này chốt **sao chép khi sửa**:

| Bản ghi đang sửa | `EP-06-09` hoặc `EP-06-12` làm gì | Trả về |
|---|---|---|
| `DRAFT` | Sửa tại chỗ | Chính bản ghi đó |
| `PUBLISHED` hoặc `ARCHIVED` | **Sinh bản `DRAFT` mới** cùng `form_code`, `version + 1`, chép đủ trường và ràng buộc, rồi áp thay đổi lên bản mới. Đã có sẵn bản nháp `version + 1` thì sửa bản nháp đó — **mỗi mã mẫu đơn tối đa một bản nháp** | Bản nháp mới — kèm `redirectedFromId` để giao diện chuyển địa chỉ |

`EP-06-15` xuất bản bản nháp → bản `PUBLISHED` cũ chuyển `ARCHIVED` với `archive_reason = SUPERSEDED`, **trong cùng giao dịch** — UNIQUE `published_form_code` bảo đảm không bao giờ có hai bản đang dùng. Kết quả giống hệt UC-D06 — một bản ghi mới mỗi phiên bản, bản cũ lưu trữ, đơn cũ không đổi — chỉ khác **thời điểm** sinh bản ghi. Ghi ở §16.

## 11.1. Lĩnh vực — `SCR-39`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `categoryCode` | string | ✅ | ≤ 30 ký tự · duy nhất | `form_categories.category_code` |
| `categoryName` | string | ✅ | ≤ 100 ký tự | `form_categories.category_name` |
| `icon` | string | ⬜ | ≤ 50 ký tự | `form_categories.icon` |
| `description` | string | ⬜ | ≤ 500 ký tự | `form_categories.description` |

Thêm từ `02` SCR-39: `categoryCode` 2–30 `^[A-Z0-9_-]+$`, không sửa sau khi lưu · `categoryName` 2–100 · `icon` ≤ 50, trong bộ biểu tượng có sẵn. `order_index` không gửi — thêm mới nằm cuối, đổi ở `EP-06-04`.

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-06-01** | — | Cả mảng theo `orderIndex`, mỗi lĩnh vực kèm `formCount`. Không phân trang — danh mục nhỏ | — |
| **EP-06-02** | Bảng trên | `201`, xuất hiện ngay trong bộ lọc của `SCR-51` (`FR-29` kịch bản 1) | 400 `MSG-61` |
| **EP-06-03** | Bảng trên bỏ mã | Lĩnh vực sau khi sửa | — |
| **EP-06-04** | `{ "orderedIds": [3, 1, 2] }` | Cả mảng sau khi đánh lại 1 → n | — |
| **EP-06-05** | — | `data: null` | 422 `MSG-85` còn mẫu đơn thuộc lĩnh vực, kèm số (`FR-29` kịch bản 2) |

## 11.2. Mẫu đơn — `SCR-40`, `SCR-41`, `SCR-43`, `SCR-44`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `formCode` | string | ✅ | ≤ 30 ký tự | `form_templates.form_code` |
| `formName` | string | ✅ | ≤ 200 ký tự | `form_templates.form_name` |
| `description` | string | ⬜ | ≤ 500 ký tự | `form_templates.description` |
| `categoryId` | integer | ⬜ | mã của `form_categories` | `form_templates.category_id` |
| `formType` | string | ✅ | ≤ 20 ký tự · CHECK IN APPROVAL · SERVICE | `form_templates.form_type` |
| `workflowId` | integer | ⬜ | mã của `workflows` | `form_templates.workflow_id` |

Thêm từ `02` SCR-41: `formCode` 2–30 `^[A-Z0-9_-]+$`, duy nhất trong tenant, **không sửa sau khi lưu** — nó là thành phần của mã đơn `<FORM_CODE>-<yyyyMM>-<4 số>` (`BR-49`) · `formName` 3–200 · `formType` chỉ **gợi ý** luật chọn, không ràng buộc cứng · `workflowId` chỉ quy trình `PUBLISHED`.

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-06-06** | `categoryId` · `status` lặp được, mặc định `DRAFT` và `PUBLISHED` · `formType` · `workflowId` · `q` · phân trang; `sort` nhận `formCode`, `formName`, `createdAt`. **Mỗi mã mẫu đơn một dòng** — phiên bản mới nhất, kèm `publishedVersion`, `hasDraft` | Dòng: `id`, `formCode`, `formName`, `category`, `formType`, `workflow { id, workflowName }` hoặc `null`, `version`, `status`, `archiveReason`, `ticketCount` | — |
| **EP-06-07** | — | **Một bản ghi phiên bản** kèm `fields[]`, mỗi trường kèm `validation` — đúng cấu trúc tại thời điểm phiên bản đó. `SCR-43` dựng biểu mẫu xem trước **ở trình duyệt** từ đây, **không tạo bản ghi nào** (`FR-33`); đổi phiên bản đang xem là gọi lại với `id` khác — cách kiểm chứng trực quan `BR-31` | — |
| **EP-06-08** | Bảng trên | `201`, `status = DRAFT`, `version = 1` — chưa hiện với người dùng cuối (`FR-30` kịch bản 1) | 400 `MSG-86` trùng mã |
| **EP-06-09** | Bảng trên bỏ mã | Theo §11.0. Gán quy trình mà có điều kiện không giải được → **vẫn lưu**, phản hồi kèm `workflowWarnings[]` như `EP-06-11` — chặn ở bước xuất bản, không chặn ở bước lưu (`FR-40` kịch bản 2) | — |
| **EP-06-10** | — | `data: null` — chỉ `DRAFT` **và chưa đơn nào tham chiếu**. Mẫu đơn đã có đơn **không có đường xoá cứng** (`BR-32`, `FR-35` kịch bản 3) | 409 `MSG-34` không phải bản nháp chưa dùng |
| **EP-06-11** | `workflowId` | `{ "resolvable": false, "missing": [ { "stepOrder": 2, "stepName": "Ban Giám Đốc duyệt", "fieldKey": "so_tien" } ] }` — giao diện hiện `MSG-87` liệt kê từng điều kiện không giải được (`BR-47`) | — |
| **EP-06-13** | — | `[{ workflowId, workflowName, stepOrder, stepName, condition }]` — điều kiện đang dùng `fieldKey` này. Rỗng thì xoá, đổi mã thoải mái; khác rỗng thì giao diện mở `SCR-42-M2` và **khoá ô mã trường** | — |
| **EP-06-14** | — | Năm điều kiện của `SCR-40-M1`: `[{ no, passed, message }]` — có trường · đã gán quy trình · quy trình `PUBLISHED` · mọi điều kiện giải được · còn hạn mức mẫu đơn xuất bản | — |
| **EP-06-16** | `{ "reason": "…" }` ≤ 500, tuỳ chọn | `status = ARCHIVED`, `archivedAt`, `archiveReason = WITHDRAWN`. Biến mất khỏi `SCR-51`; **đơn đang chạy chạy tiếp bình thường** (`FR-34` kịch bản 3) | Không ở `PUBLISHED` → 409 `MSG-34` |
| **EP-06-17** | `{ "formCode": "…", "formName": "…", "copyWorkflow": true }` — mã mới theo ràng buộc `EP-06-08` | `201` — mẫu đơn **mới** `DRAFT`, `version = 1`, chép đủ trường và ràng buộc. Nhân bản **không kiểm hạn mức** — hạn mức chỉ đếm bản xuất bản (`02` SCR-40) | 400 `MSG-86` |
| **EP-06-18** | — | Mọi phiên bản cùng `form_code`: `[{ id, version, status, archiveReason, workflowName, createdAt, ticketCount }]` — `ticketCount` chỉ có khi người gọi có `TICKET_VIEW_ALL`. **So sánh hai phiên bản làm ở trình duyệt** từ hai lần gọi `EP-06-07` — không cần điểm cuối riêng | — |
| **EP-06-19** | `{ "sourceVersionId": 21 }` — phiên bản `ARCHIVED` cùng mã | `201` — bản nháp `version + 1` mang cấu trúc phiên bản cũ; **không ghi đè lịch sử** (`02` SCR-44) | Đã có bản nháp → 409 `MSG-34` |

## 11.3. Trình dựng bố cục — `SCR-42`

### EP-06-12 · `PUT /api/v1/forms/{id}/fields` — ghi toàn bộ trường và ràng buộc

**Ghi cả bố cục một lần**, không theo từng trường: `SCR-42` có một nút *Lưu* cho cả bố cục, kéo thả đổi thứ tự trên nhiều trường cùng lúc, và `order_index` phải liên tục (`02` SCR-42). Áp sao chép khi sửa của §11.0.

Mỗi phần tử của mảng `fields`:

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `fieldKey` | string | ✅ | ≤ 50 ký tự · CHECK `^[a-z][a-z0-9_]{0,49}$` | `form_fields.field_key` |
| `fieldLabel` | string | ✅ | ≤ 200 ký tự | `form_fields.field_label` |
| `fieldType` | string | ✅ | ≤ 20 ký tự · CHECK IN TEXT · TEXTAREA · NUMBER · DATE · SELECT · CHECKBOX · FILE | `form_fields.field_type` |
| `placeholder` | string | ⬜ | ≤ 255 ký tự | `form_fields.placeholder` |
| `helpText` | string | ⬜ | ≤ 500 ký tự | `form_fields.help_text` |
| `defaultValue` | string | ⬜ | ≤ 255 ký tự | `form_fields.default_value` |
| `options` | string | ⬜ | ≤ 1000 ký tự | `form_fields.options` |

cộng `id` *(có = sửa trường cũ, không có = trường mới)* và đối tượng `validation`:

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `isRequired` | boolean | ⬜ | mặc định `FALSE` | `validation_rules.is_required` |
| `minLength` | integer | ⬜ | — | `validation_rules.min_length` |
| `maxLength` | integer | ⬜ | — | `validation_rules.max_length` |
| `minValue` | number | ⬜ | VND, làm tròn đồng (BR-83) | `validation_rules.min_value` |
| `maxValue` | number | ⬜ | VND, làm tròn đồng (BR-83) | `validation_rules.max_value` |
| `customPattern` | string | ⬜ | ≤ 255 ký tự | `validation_rules.custom_pattern` |
| `allowedExtensions` | string | ⬜ | ≤ 255 ký tự | `validation_rules.allowed_extensions` |
| `maxSizeMb` | integer | ⬜ | CHECK NULL hoặc > 0 | `validation_rules.max_size_mb` |
| `errorMessage` | string | ⬜ | ≤ 255 ký tự | `validation_rules.error_message` |

Thứ tự trong mảng thành `order_index` 1 → n — **thứ tự người dùng thấy khi tạo đơn khớp đúng thứ tự vừa sắp** (`FR-31` kịch bản 1, `NT-10`). Thêm từ `02` SCR-42 mục d: `fieldKey` 2–50 `^[a-z][a-z0-9_]*$`, **duy nhất trong mẫu đơn** (`BR-33`) · `fieldLabel` 1–200 · `fieldType` đúng **7 giá trị** · `options` bắt buộc với `SELECT`, `CHECKBOX`: tối thiểu 2, mỗi cái 1–100 ký tự, không trùng · ràng buộc **chỉ nhận ô có nghĩa với kiểu trường** — `NUMBER` không nhận `minLength`, `FILE` bắt buộc `allowedExtensions` và `maxSizeMb` 1–50 · `customPattern` phải biên dịch được, **thời gian khớp bị giới hạn** để chặn biểu thức gây treo · `defaultValue` phải thoả chính ràng buộc của trường.

**Ba điều máy chủ chặn dù giao diện đã chặn:**

| Tình huống | Xử lý |
|---|---|
| Trường có trong bản cũ nhưng **vắng** trong mảng — tức bị xoá — mà đang được điều kiện quy trình tham chiếu | **Vẫn xoá**, như nút *Vẫn xoá* của `SCR-42-M2`; phản hồi kèm `brokenConditions[]` để giao diện đánh dấu lỗi ở `SCR-48` (`BR-47`, `FR-31` kịch bản 3) |
| Đổi `fieldKey` của trường đang bị điều kiện tham chiếu | **400 `MSG-88`** — ô mã bị khoá ở giao diện; đổi mã phải sửa điều kiện trước |
| Đổi `fieldType` của trường mà đã có đơn dùng | Không xảy ra được: đơn chỉ trỏ bản `PUBLISHED`/`ARCHIVED`, còn thao tác này luôn ghi lên **bản nháp** (§11.0) |

**Lỗi:** 400 `MSG-88` trùng mã trường, `error.fields` khoá `fields[3].fieldKey` · 400 `MSG-58` ràng buộc sai, trỏ đúng thẻ trường.

### EP-06-15 · `POST /api/v1/forms/{id}/publish` — xuất bản

Thân trống. **Chạy lại năm điều kiện** của `EP-06-14` trong giao dịch. Đạt hết thì:

1. `QuotaService.check(SỐ_MẪU_ĐƠN, 1)` — chỉ tính khi mã mẫu đơn này **chưa** có bản đang dùng; thay phiên bản thì tổng số không đổi (`BR-36`).
2. Bản `PUBLISHED` cũ cùng mã, nếu có → `ARCHIVED`, `archive_reason = SUPERSEDED`, `archived_at`.
3. Bản này → `PUBLISHED`. Người dùng cuối từ lúc này chỉ thấy phiên bản mới (`BR-34`); đơn đã gửi vẫn trỏ phiên bản cũ (`BR-31`).
4. Ghi `FORM_PUBLISH`.

Xuất bản lại bản `ARCHIVED` *(nút "Xuất bản lại")* đi cùng đường: nếu nó không phải phiên bản mới nhất thì §11.0 đã biến nó thành bản nháp mới ở lần sửa gần nhất; nếu là mới nhất và chưa bị thay thì chuyển thẳng về `PUBLISHED`.

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 422 | `MSG-113` | Chưa đạt ít nhất một trong năm điều kiện — `error.fields` khoá `check-1` → `check-5`, thông điệp nêu điều kiện thiếu (`BR-35`, `FR-34` kịch bản 2) |
| 422 | `MSG-87` | Riêng điều kiện 4 — điều kiện quy trình tham chiếu trường không có |
| 429 | `MSG-43` | Vượt hạn mức mẫu đơn xuất bản (`BR-36`, `FR-74`) |

---

# 12. MOD-08 TICKET — ĐƠN TỪ VÀ XỬ LÝ

Module lớn nhất — 17 FR, 9 bảng, 45 điểm cuối — và là nơi **mọi tuỳ biến của tenant hội tụ và chạy thật**: mẫu đơn của MOD-06 thành biểu mẫu, quy trình của MOD-07 thành danh sách bước, cây tổ chức của MOD-05 thành người xử lý. Ba điều `05` §2 ghi *"phải làm đúng, không thương lượng"* quyết định hình dạng điểm cuối:

1. **Bốn giai đoạn `BR-44` đúng thứ tự** — giải nhóm → **thay thế** người đang uỷ quyền → loại trừ → áp luật chọn — chạy ở mọi điểm cuối sinh hoặc chuyển bước: `EP-08-07`, `EP-08-16`, `EP-08-27`, và khi quyết đề nghị huỷ bỏ qua bước. **`EP-08-20` chuyển tiếp chạy giai đoạn 2 và 3** — người nhận do người chuyển chỉ định nên không có giai đoạn 1 và 4, nhưng uỷ quyền và loại trừ vẫn áp (`01` FR-56, `02` UC-F07 E3).
2. **Hai chỗ khoá bi quan** — con trỏ chia đều (`BR-45`) và bộ đếm mã đơn (`BR-49`) — nằm trong `EP-08-07` và các điểm cuối chuyển bước.
3. **Khoá lạc quan trên `tickets.version`** — mọi thao tác xử lý gửi kèm `version`, người sau nhận **409** (§1.7).

## 12.0. Quy ước riêng của module

**Dữ liệu đơn là bản đồ theo mã trường.** Thân của `EP-08-03`, `EP-08-04`, `EP-08-07`, `EP-08-27` mang `values: { "<field_key>": giá trị }` — khoá là `form_fields.field_key` **do tenant tự đặt**, nên phía trình duyệt không viết cứng tên trường nào (`04` §5.6). Kiểu giá trị theo `field_type`: `TEXT`, `TEXTAREA` chuỗi · `NUMBER` số · `DATE` `yyyy-MM-dd` · `SELECT` chuỗi trong `options` · `CHECKBOX` mảng chuỗi trong `options` · `FILE` **không đi trong `values`** — tệp tải riêng qua `EP-08-43` kèm `fieldKey`. Máy chủ ghi mỗi trường một dòng `ticket_field_values`.

**Lỗi ràng buộc của đơn** trả **400 `MSG-58`**, `error.fields[].key` = mã trường, `message` = **`validation_rules.error_message` Tenant Admin đã khai** — thông báo lỗi cũng là thứ tuỳ biến theo tenant (`04` §6.3.1). Trường không khai thông báo thì dùng câu mặc định theo ngôn ngữ người gọi.

**Mọi thao tác xử lý gửi `version`** — đọc từ `EP-08-14`. Lệch → 409 với mã đúng ngữ cảnh, kèm **ai đã làm gì lúc nào** trong `error.message` để giao diện hiện rồi tải lại.

**Chi tiết đơn trả luôn `allowedActions`** — danh sách thao tác người gọi làm được *ngay bây giờ*: `APPROVE`, `REJECT`, `REQUEST_REVISION`, `FORWARD`, `REASSIGN`, `RECALL`, `CANCEL_REQUEST`, `TRANSFER_REQUEST`, `RESUBMIT`, `CLAIM`, `RELEASE`, `ADD_ATTACHMENT`. Giao diện chỉ render nút có trong danh sách — **không tự suy điều kiện** — nhưng mọi điểm cuối vẫn kiểm lại (`04` §5.5).

## 12.1. Soạn và gửi đơn — `SCR-51`, `SCR-52`

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-08-01** | `q` trên tên và mô tả · `categoryId` | Mẫu đơn **đang `PUBLISHED`** mà người gọi gửi được, gom theo lĩnh vực: `[{ category, forms: [{ id, formCode, formName, description }] }]` — **chỉ phiên bản đang dùng** (`BR-34`). Lĩnh vực đi kèm luôn, nên người chỉ có `TICKET_CREATE` vẫn lọc được theo lĩnh vực | — |
| **EP-08-02** | — | Cấu trúc một phiên bản — như `EP-06-07` nhưng **chỉ trường và ràng buộc**, không có thông tin quản trị. `formId` phải là bản `PUBLISHED`; bản khác → 404 `MSG-32` | — |
| **EP-08-03** | `{ "formId": 12, "priority": "NORMAL", "values": { … } }` | `201`, đơn `DRAFT`, **chưa có mã đơn** (`BR-48`). `MSG-07` | — **Không kiểm ràng buộc đầy đủ** — bỏ trống trường bắt buộc vẫn lưu (`FR-43` kịch bản 2); chỉ chặn giá trị sai kiểu |
| **EP-08-04** | `{ "version": 3, "priority": "…", "values": { … } }` — **ghi lại toàn bộ** giá trị | Đơn sau khi lưu, `MSG-07`. Được khi `status` ∈ `DRAFT` · `REVISION_REQUESTED` · `RECALLED` (`BR-65`); `REVISION_REQUESTED` thì **giữ nguyên trạng thái** — lưu nháp giữa chừng ở `SCR-55`. `formId` **không đổi được** — đơn gắn chặt vào bản ghi phiên bản của nó | Trạng thái khác → 409 `MSG-34` · lệch `version` → 409 `MSG-104` |
| **EP-08-05** | — | `data: null` — chỉ `DRAFT`; tệp đính kèm và giá trị xoá dây chuyền | Không ở `DRAFT` → 409 `MSG-34` |
| **EP-08-06** | `{ "formId": 12, "values": { … }, "ticketId": null }` — `ticketId` có khi đang hiệu chỉnh | `{ "steps": [ { "stepOrder": 1, "stepName": "Trưởng đơn vị duyệt", "applies": true, "expectedAssignee": "Trần Thị B" }, { "stepOrder": 3, "stepName": "Nhân sự lưu hồ sơ", "applies": false } ], "stepCount": 2, "exceedsLimit": false }` — chạy **đúng thuật toán `02` §5.1** mà không ghi gì; `expectedAssignee` chỉ có khi nhóm ứng viên ra đúng một người. Ở chế độ hiệu chỉnh chỉ tính lại **các bước chưa xử lý** (`02` §5.5) | — |

### EP-08-07 · `POST /api/v1/tickets/{id}/submit` — gửi đơn

**Nơi mọi tuỳ biến của tenant hội tụ.** Sơ đồ tuần tự ở `04` §6.2.6. Chỉ tiêu **≤ 3 giây** (`NFR-02`).

Thân `{ "version": 3, "values": { … } }` — gửi kèm giá trị để **kiểm và lưu trong cùng một lần**, không phải lưu nháp trước rồi mới gửi.

**Xử lý — một giao dịch:**

1. Đơn phải `DRAFT` hoặc `RECALLED`, người gọi là người gửi, `version` khớp. **Mẫu đơn của đơn đã bị thu hồi** (`archive_reason = WITHDRAWN`) → 409 `MSG-34`, kể cả nháp tạo từ trước (`FR-34` kịch bản 3); mẫu đơn chỉ ra phiên bản mới (`SUPERSEDED`) thì **vẫn gửi** theo cấu trúc lúc tạo (`FR-35`).
2. Ghi giá trị, rồi **kiểm toàn bộ ràng buộc** của `validation_rules` ở máy chủ (`NFR-14`, `TD-09`) — sai thì dừng, đơn **giữ nguyên trạng thái** (`FR-44` kịch bản 2).
3. `QuotaService.check(SỐ_ĐƠN_THÁNG, 1)` — bộ đếm đặt lại theo tháng dương lịch (`BR-53`). Đơn `RECALLED` gửi lại **không tính thêm** — nó đã được đếm lần đầu.
4. Sinh mã đơn `<FORM_CODE>-<yyyyMM>-<4 số>` — **khoá dòng `code_sequences`** của cặp (mã mẫu đơn, tháng) (`BR-49`, `02` §5.6). Hết 9.999 số của tháng → 422 `MSG-116`. Đơn `RECALLED` **giữ mã cũ** (`02` SCR-54-M6).
5. Sinh **toàn bộ** `ticket_steps` từ `workflow_steps`, bỏ bước có điều kiện không thoả (`BR-50`, `02` §5.1) — đơn chạy trên **bản sao** của riêng nó. Danh sách **không thể rỗng** nhờ `BR-87`; nếu rỗng do lỗi dữ liệu thì **không tự duyệt** — giao Tenant Admin kèm `NOTI-12`.
6. Nhiều hơn **7 bước** → không chạy tiếp âm thầm: đơn vẫn `PENDING`, bước đầu **giao cho Tenant Admin**, ghi thông báo `CONFIG_WARNING` (`NOTI-12`) (`BR-51`, `FR-45` kịch bản 3).
7. Phân công bước đầu qua **bốn giai đoạn `BR-44`**; chia đều thì **khoá dòng `workflow_steps`** khi cập nhật `last_assigned_user_id` (`BR-45`). Không ai → người dự phòng, không có thì Tenant Admin kèm `NOTI-12` (`BR-46`).
8. `status = PENDING`, `submitted_at`, `current_step_id`, `due_date` của bước đầu; ghi `ticket_approval_logs` `SUBMIT`, và `AUTO_ASSIGN` hoặc `CLAIM`-chờ tuỳ luật; ghi thông báo `TICKET_ASSIGNED` cho người nhận.
9. **Sau khi giao dịch xong** gửi `MAIL-03` bất đồng bộ — thư lỗi không làm hỏng việc gửi đơn (`BR-70`).

```json
{
  "success": true,
  "data": {
    "id": 5821,
    "ticketCode": "NP-202609-0042",
    "status": "PENDING",
    "version": 4,
    "steps": [
      { "stepNo": 1, "stepName": "Trưởng đơn vị duyệt", "status": "IN_PROGRESS", "assignee": { "id": 7, "fullName": "Trần Thị B" }, "dueDate": "2026-10-01T02:15:00Z" },
      { "stepNo": 2, "stepName": "Ban Giám Đốc duyệt", "status": "WAITING", "assignee": null, "dueDate": null }
    ]
  },
  "meta": null,
  "error": null
}
```

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 400 | `MSG-58` | Sai ràng buộc — `error.fields` theo mã trường, thông báo tuỳ biến của tenant |
| 429 | `MSG-42` | Hết hạn mức số đơn trong tháng — nêu hạn mức, số hiện tại, liên hệ quản trị nâng gói |
| 409 | `MSG-34` | Đơn không còn ở trạng thái gửi được, lệch `version`, hoặc mẫu đơn đã thu hồi |
| 422 | `MSG-116` | Mẫu đơn đã dùng hết 9.999 số thứ tự của tháng (`BR-49`, `06` `ck_code_sequences_last`) |

## 12.2. Danh sách và chi tiết — `SCR-53`, `SCR-54`

Năm danh sách, **mỗi phạm vi xem một điểm cuối và một quyền** (`BR-58`: `VIEW_OWN` ⊂ `VIEW_DEPT` ⊂ `VIEW_ALL`). Bốn tab của `SCR-53` gọi `EP-08-09`, `EP-08-10`, `EP-08-11`; bộ lọc *đơn vị* chỉ hiện với người có `VIEW_DEPT` hoặc `VIEW_ALL`, và chọn nó thì giao diện chuyển sang `EP-08-12` hoặc `EP-08-08`.

**Tham số chung của năm danh sách:** `q` — mã đơn **và** nội dung trường, ≤ 100 ký tự · `status` lặp được · `categoryId` · `formId` lặp được — chọn một mẫu đơn là **gom mọi phiên bản cùng `form_code`** · `submittedFrom`, `submittedTo` · `departmentId`, gồm đơn vị con — chỉ ở `EP-08-08`, `EP-08-12` · `overdueOnly` · phân trang. `sort` nhận `submittedAt`, `dueDate`, `priority`, `ticketCode`. **Mỗi dòng:** `id`, `ticketCode` *(rỗng khi nháp)*, `form { formName, version }`, `creator`, `submittedAt`, `status`, `currentStep { stepNo, stepCount, stepName }`, `assignee` *(rỗng ở hàng đợi chung)*, `dueDate`, `overdue` ∈ `OVERDUE` · `NEAR` *(còn dưới 25% thời hạn)* · `null`, `priority`, `revisionsLeft`, `lastRevisionComment`. Chỉ tiêu: trang đầu **dưới 2 giây** với 1.000 đơn (`NFR-04`, `FR-48` kịch bản 2) — chỉ mục đã đo ở `06` §6.4.

| Mã | Riêng của điểm cuối | Sắp mặc định |
|---|---|---|
| **EP-08-08** | Toàn bộ đơn của tenant. Bỏ nháp của người khác | `submittedAt` giảm dần |
| **EP-08-09** | `creator_user_id` = người gọi, **kể cả nháp** — nguồn của khối *Tiếp tục đơn nháp* ở `SCR-51` và thẻ *Đơn tôi gửi* ở `SCR-29` | `submittedAt` giảm dần, nháp theo `updatedAt` |
| **EP-08-10** | Bước **đang** giao cho người gọi và chưa xong. `delegationId` lọc bước về tay người gọi do uỷ quyền — đích của *"số bước đã chuyển"* ở `SCR-57` | **Quá hạn lên đầu**, rồi hạn gần nhất, rồi ưu tiên giảm dần (`02` SCR-53 mục g) |
| **EP-08-11** | Đơn người gọi gửi **hoặc** từng xử lý ít nhất một bước (`FR-48` kịch bản 1). Nhận thêm `processedBy` — `SCR-60` mở danh sách đơn một người đã xử lý | `submittedAt` giảm dần |
| **EP-08-12** | Đơn của người gửi thuộc đơn vị mà người gọi **thật sự là `manager_id`**, gồm đơn vị con. Có quyền mà không phụ trách đơn vị được hỏi → **403 `MSG-30`** (`BR-76`, `04` §4.5) | `submittedAt` giảm dần |
| **EP-08-13** | Nhận `scope` ∈ `mine` · `assigned` · `related` · `department` · `all` cùng bộ tham số của danh sách tương ứng; **phạm vi vẫn kiểm theo quyền xem** — `REPORT_EXPORT` không mở rộng phạm vi, chỉ cho phép xuất. Tệp `xlsx` đúng bộ lọc | — |

| Mã | Tham số | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-08-14** | — | Đơn: `ticketCode`, `status`, `priority`, `version`, `revisionCount`, `submissionRound`, `form` *(đúng phiên bản đơn neo vào — `BR-31`)*, `fields[]` kèm `values`, `steps[]` *(mọi bước, cả `SKIPPED` và `FORWARDED`; `assignee`, `delegatedFrom` — **hiện cả hai tên khi xử lý theo uỷ quyền**, `BR-57`)*, `attachments[]`, `pendingRequests` *(có đề nghị huỷ hay chuyển việc đang chờ)*, `allowedActions[]` | Ngoài phạm vi xem → **404 `MSG-32`**, không phân biệt với đơn không tồn tại (`02` SCR-53) |
| **EP-08-15** | `round` — vòng nộp, mặc định tất cả | `ticket_approval_logs` theo thời gian: `action`, `actor`, `onBehalfOf`, `comment`, `actionDate`, `stepName`, `submissionRound` — **chỉ đọc**, bảng nhật ký không có đường sửa (`NFR-17`) | Như `EP-08-14` |

## 12.3. Xử lý bước — `SCR-54-M1` → `SCR-54-M5`

Điều kiện chung của `EP-08-16` → `EP-08-18`, `EP-08-20`: **có quyền và là người được giao bước hiện tại** (`FR-50` kịch bản 4). Người khác gọi thẳng → **403 `MSG-30`**. Bước đang ở hàng đợi chung chưa ai nhận → phải `EP-08-29` trước.

### EP-08-16 · `POST /api/v1/tickets/{id}/approve` — duyệt hoặc hoàn tất bước

Thân `{ "version": 4, "comment": "…" }` — `comment` ≤ 2000, **không bắt buộc** với duyệt. Quyền: `TICKET_APPROVE` với bước `APPROVAL`, `TICKET_PROCESS` với bước `TASK`. Sơ đồ ở `04` §6.2.7.

**Xử lý — một giao dịch:** bước → `DONE`, `completed_at` · ghi `APPROVE`, kèm `on_behalf_of_user_id` nếu xử lý theo uỷ quyền · tìm bước **chưa xử lý** kế tiếp theo `step_no`:

- **Còn** → phân công qua bốn giai đoạn `BR-44`, bước đó `IN_PROGRESS`, cập nhật `current_step_id`, `due_date`; người nhận được `TICKET_ASSIGNED` + `MAIL-03`; người gửi được `TICKET_APPROVED` báo tiến độ.
- **Không còn** → đơn `APPROVED`, `completed_at`; người gửi được `TICKET_APPROVED` + `MAIL-04`. **Đây là điều kiện kết thúc duy nhất** — không có cờ *bước cuối* (`FR-51` kịch bản 2).

Phản hồi: đơn sau xử lý như `EP-08-14`. **Lỗi:** 409 **`MSG-96`** — người khác đã quyết trước, kèm ai và quyết gì (`BR-56`, `FR-50` kịch bản 3).

| Mã | Thân | Xử lý | Lỗi riêng |
|---|---|---|---|
| **EP-08-17** | `{ "version", "reason" }` — `reason` **bắt buộc** 5–2000 (`BR-55`) | Đơn → `REJECTED`, `completed_at`; bước → `DONE`; ghi `REJECT` kèm lý do; **không kích hoạt bước nào nữa** — các bước `WAITING` còn lại chuyển `SKIPPED`. Người gửi được `TICKET_REJECTED` + `MAIL-05` kèm lý do | 409 `MSG-96` |
| **EP-08-18** | `{ "version", "reason" }` — `reason` **bắt buộc** 5–2000, phải nêu rõ cần sửa ô nào — hệ thống **không tô sáng ô** (`CH-18`) | `revision_count` < 3 → đơn `REVISION_REQUESTED`, tăng `revision_count`, **bước hiện tại giữ nguyên, không đóng** (`BR-63`); người gửi được `TICKET_REVISION` + `MAIL-06`. `revision_count` = 3 → **đơn tự chuyển `REJECTED`** với lý do vượt số lần hiệu chỉnh — không trả lỗi (`BR-62`) | 409 `MSG-96` |
| **EP-08-19** | — | Người nhận chuyển tiếp **thoả cả ba**: chưa từng xử lý đơn này · là cấp trên trong cây tổ chức **hoặc** có thứ bậc cao hơn hoặc bằng người chuyển · `ACTIVE`, chưa xoá mềm. `mode` ∈ `ESCALATE` *(chỉ cấp trên)* · `ANY`. Phân trang, `q` | — |

### EP-08-20 · `POST /api/v1/tickets/{id}/forward` — chuyển tiếp hoặc trình cấp trên

| Trường | Kiểu | Bắt buộc | Ràng buộc |
|---|---|:---:|---|
| `version` | integer | ✅ | Khoá lạc quan |
| `mode` | string | ✅ | `ESCALATE` trình cấp trên · `ANY` chuyển cho người khác |
| `toUserId` | integer | ✅ | Thoả cả ba ràng buộc của `EP-08-19` — **kiểm lại ở máy chủ** |
| `reason` | string | ✅ | 5–2000 ký tự (`BR-61`) |
| `slaHours` | integer | ⬜ | 1 → 8760 — hạn của bước mới |

**Xử lý — một giao dịch:** chạy **giai đoạn 2 và 3 của `BR-44`** cho `toUserId` — người nhận đang uỷ quyền đi vắng thì bước giao **người được uỷ quyền**, ghi `delegated_from_user_id`, kiểm lại `BR-59` với người thay · bước hiện tại → `FORWARDED` (không phải `DONE`) · **chèn một `ticket_steps` mới** ngay sau: `created_from = MANUAL_FORWARD`, `workflow_step_id` rỗng, `created_by_user_id` = người chuyển · đánh lại `step_no` các bước sau · `current_step_id` trỏ bước mới · ghi `FORWARD` kèm lý do · người nhận được `TICKET_ASSIGNED`. **Kiểm lại trần 7 bước** sau khi chèn — vượt thì đẩy Tenant Admin kèm `NOTI-12` như `EP-08-07` bước 6 (`BR-51`, `05` §2 MOD-08).

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 422 | `MSG-98` | Người nhận đã từng xử lý đơn này — chống đùn đẩy vòng tròn (`BR-59`, `FR-52` kịch bản 2) |
| 422 | `MSG-99` | Người nhận thứ bậc thấp hơn và không phải cấp trên (`BR-60`) |
| 409 | `MSG-96` | Người khác đã xử lý bước này trước |

| Mã | Thân | Xử lý | Lỗi riêng |
|---|---|---|---|
| **EP-08-21** | `q` · phân trang | Người **trong đơn vị người gọi phụ trách**, `ACTIVE`, khác người đang giữ, kèm `openStepCount` — số việc đang tồn, để chọn người rảnh (`02` SCR-54-M5) | — |
| **EP-08-22** | `{ "version", "toUserId", "reason" }` — `reason` 5–2000 | Cập nhật `assignee_user_id`; ghi `REASSIGN` kèm người cũ, người mới, lý do; người mới được `TICKET_ASSIGNED`, người cũ được `REQUEST_DECIDED`. **Cùng điểm cuối dùng cho bước luật *giao tay*** (`MANUAL`) đang chưa có người: khi đó điều kiện là trưởng đơn vị của **bộ phận phụ trách bước**, hoặc của người gửi nếu bước không gắn bộ phận | 422 `MSG-100` người nhận ngoài đơn vị mình phụ trách (`BR-66`) · 409 `MSG-96` |

## 12.4. Thu hồi, đề nghị huỷ, xin chuyển việc — `SCR-54-M6` → `SCR-54-M8`

| Mã | Thân | Xử lý | Lỗi riêng |
|---|---|---|---|
| **EP-08-23** | `{ "version", "reason" }` — `reason` ≤ 500, tuỳ chọn | Chỉ khi `PENDING` **và chưa bước nào được xử lý** — chưa có `APPROVE`, `REJECT`, `REQUEST_REVISION`. **Xoá** các `ticket_steps` chưa xử lý — **xoá trước** các `ticket_transfer_requests` gắn với những bước đó, trong cùng giao dịch, vì khoá ngoại #47 là `RESTRICT` (`06` §4); lịch sử đề nghị còn ở `ticket_approval_logs`; đơn → `RECALLED`, **giữ `ticket_code`**; ghi `RECALL`. Người được giao **không còn thấy** việc trong danh sách chờ (`FR-47` kịch bản 1). Đơn `RECALLED` sửa và gửi lại được qua `EP-08-04`, `EP-08-07` | 422 **`MSG-101`** — đã có bước được xử lý; gợi ý gửi đề nghị huỷ (`BR-54`, `FR-47` kịch bản 2) · đơn không còn `PENDING` → 409 `MSG-34` |
| **EP-08-24** | `{ "reason" }` — **bắt buộc** 5–2000 | Chỉ khi `PENDING` **và đã có ít nhất một bước được xử lý**. Ghi `ticket_cancel_requests` `PENDING` — cột sinh `pending_ticket_id` ép **một đề nghị đang chờ mỗi đơn**; ghi `CANCEL_REQUEST`; người đang giữ đơn được `CANCEL_REQUESTED` (`NOTI-10`). **Đơn vẫn `PENDING`, vẫn chạy bình thường** — không có trạng thái *chờ huỷ* (`06` §1.1) | 422 **`MSG-102`** đã có đề nghị huỷ đang chờ · chưa bước nào được xử lý → 422 **`MSG-114`** gợi ý thu hồi · đơn không còn `PENDING` → 409 `MSG-34` |
| **EP-08-25** | `q` | Người **cùng đơn vị** với người gọi, `ACTIVE`, khác chính mình — ô *người đề xuất nhận* | — |
| **EP-08-26** | `{ "proposedUserId", "reason" }` — `proposedUserId` tuỳ chọn, rỗng = để trưởng đơn vị chọn; `reason` **bắt buộc** 5–2000 | Ghi `ticket_transfer_requests` `PENDING` gắn **bước hiện tại** — cột sinh `pending_step_id` ép một đề nghị mỗi bước; ghi `TRANSFER_REQUEST`; trưởng đơn vị được `TRANSFER_REQUESTED` (`NOTI-09`). **Trong lúc chờ, việc vẫn thuộc người đề nghị** | 422 **`MSG-103`** đơn vị chưa có trưởng · đã có đề nghị đang chờ cho bước này → 422 **`MSG-115`** |

## 12.5. Hiệu chỉnh và gửi lại — `SCR-55`

### EP-08-27 · `POST /api/v1/tickets/{id}/resubmit` — gửi lại, quay đúng bước đã yêu cầu

Thân `{ "version": 5, "values": { … } }`. Điều kiện: người gửi, đơn `REVISION_REQUESTED`.

**Xử lý — một giao dịch, đúng thuật toán `02` §5.5:**

1. Ghi giá trị mới, **kiểm toàn bộ ràng buộc**.
2. **Giữ nguyên** mọi bước `DONE` và `FORWARDED` — kết quả duyệt trước đó còn nguyên.
3. Xoá các bước `WAITING` **sinh từ quy tắc**; **giữ** bước do chuyển tiếp thủ công.
4. Đánh giá lại điều kiện cho các bước **sau bước hiện tại** — mốc là `stepOrder` của bước sinh theo quy trình (`RULE`) gần nhất **ở hoặc trước** bước hiện tại, vì bước hiện tại có thể sinh từ chuyển tiếp và không có `workflow_step_id` (`02` §5.5) — với dữ liệu mới — dữ liệu mới thoả thêm điều kiện thì **bổ sung bước** (`BR-64`, `FR-53` kịch bản 2); kiểm lại trần 7 bước.
5. Tăng `submission_round`; đơn → `PENDING`; **`current_step_id` không đổi** — đơn quay về **đúng bước đã yêu cầu hiệu chỉnh**, không về bước 1 (`BR-63`, `NT-15`).
6. Ghi `RESUBMIT`; người đã yêu cầu hiệu chỉnh được `TICKET_ASSIGNED`.

Trường hợp minh hoạ ở `02` §9.2: đơn nghỉ 10 ngày bị yêu cầu hiệu chỉnh ở bước 2, sửa còn 2 ngày → bước 2 không còn áp dụng → **không còn bước nào chưa xử lý** → đơn chuyển `APPROVED` ngay trong lần gửi lại này.

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 400 | `MSG-58` | Sai ràng buộc |
| 409 | `MSG-104` | Đơn không còn `REVISION_REQUESTED`, hoặc lệch `version` |

### EP-08-46 · `POST /api/v1/tickets/{id}/cancel` — người gửi tự huỷ đơn đang chờ hiệu chỉnh

`02` UC-F08 A2 và nút *Huỷ đơn* ở SCR-55. Ở `REVISION_REQUESTED` người gửi **không** thu hồi được (`EP-08-23` đòi `PENDING`) và **không** đề nghị huỷ được (`EP-08-24` đòi `PENDING`) — thiếu điểm cuối này thì lối ra duy nhất là gửi lại.

Thân `{ "version": 5 }`. Điều kiện: người gửi, đơn `REVISION_REQUESTED`. **Xử lý — một giao dịch:** đơn → `CANCELLED`, `completed_at` · mọi bước chưa xử lý → `SKIPPED` · ghi `ticket_approval_logs` `CANCEL` · người đã yêu cầu hiệu chỉnh nhận `TICKET_CANCELLED` (`NOTI-13`) — chỉ trong ứng dụng, không thư. **Không hoàn tác được** — giao diện hỏi xác nhận bằng `MSG-117`.

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 409 | `MSG-104` | Đơn không còn `REVISION_REQUESTED`, hoặc lệch `version` |

## 12.6. Hàng đợi chung — `SCR-58`

| Mã | Tham số / thân | Xử lý | Lỗi riêng |
|---|---|---|---|
| **EP-08-28** | `departmentId` — chỉ bộ phận mình thuộc nhóm ứng viên · `formId` · phân trang; sắp quá hạn lên đầu | Bước luật `QUEUE`, `assignee_user_id` rỗng, `WAITING`, mà người gọi **thuộc nhóm ứng viên** — nhóm được giải lại lúc đọc, sau giai đoạn loại trừ của `BR-44` | — |
| **EP-08-29** | `{ "version" }` | **Khoá dòng `ticket_steps`** (`SELECT … FOR UPDATE`) → kiểm vẫn chưa ai nhận và người gọi vẫn thuộc nhóm → `assignee_user_id` = người gọi, `IN_PROGRESS`, `started_at`; ghi `CLAIM` kèm danh sách ứng viên lúc đó. Việc biến khỏi hàng đợi của mọi người khác | 409 **`MSG-97`** kèm tên người đã nhận |
| **EP-08-30** | `{ "version" }` | Chỉ khi đã nhận **mà chưa có thao tác xử lý**: `assignee_user_id = null`, `WAITING`, `started_at = null`; việc về hàng đợi. Ghi nhật ký hành động `RELEASE` — giá trị thuộc `CHECK` của `ticket_approval_logs.action` (`06` §3.3.21) | 409 `MSG-96` đã có thao tác xử lý |

## 12.7. Đề nghị chờ tôi quyết định — `SCR-56`

Hai loại đề nghị, hai cặp điểm cuối, vì **người có thẩm quyền khác nhau**: đề nghị chuyển việc do **trưởng đơn vị** của người đề nghị quyết (`TICKET_REASSIGN`); đề nghị huỷ do **người đang giữ đơn** quyết (`TICKET_CANCEL`) (`02` §11.2 nhóm F). `SCR-56` ghép hai danh sách ở trình duyệt.

| Mã | Tham số / thân | Xử lý | Lỗi riêng |
|---|---|---|---|
| **EP-08-31** | `status` ∈ `PENDING` · `DECIDED` · phân trang | Đề nghị chuyển việc của người thuộc đơn vị người gọi làm trưởng: `ticket`, `requester`, `proposedUser` kèm `openStepCount`, `reason`, `createdAt`; ở tab đã quyết thêm `decidedBy`, `decisionNote` | — |
| **EP-08-32** | `{ "toUserId", "note" }` — `toUserId` điền sẵn người đề xuất, đổi được, **chỉ trong đơn vị mình phụ trách**; `note` ≤ 500 | **Một giao dịch:** đề nghị phải còn `PENDING` → `ticket_steps.assignee_user_id` = người nhận → đề nghị `APPROVED`, `assigned_user_id` = người nhận **thực tế**, `decided_by`, `decided_at` → ghi `REASSIGN` → người nhận `TICKET_ASSIGNED`, người đề nghị `REQUEST_DECIDED` (`NOTI-11`) | 409 **`MSG-105`** đã được quyết · 422 `MSG-100` người nhận ngoài đơn vị |
| **EP-08-33** | `{ "reason" }` — **bắt buộc** 5–2000 | Đề nghị `REJECTED`, `decision_note`; ghi `REQUEST_DECLINED`; **việc vẫn thuộc người cũ**; người đề nghị được `REQUEST_DECIDED` kèm lý do | 409 `MSG-105` |
| **EP-08-34** | Như `EP-08-31` | Đề nghị huỷ của đơn mà người gọi **đang giữ bước hiện tại** | — |
| **EP-08-35** | `{ "note" }` — tuỳ chọn | **Một giao dịch:** đơn → `CANCELLED`, `completed_at` · mọi bước chưa xử lý → `SKIPPED` · đề nghị `APPROVED` · ghi `CANCEL` · người gửi `REQUEST_DECIDED`. **Không hoàn tác được** (`FR-58` kịch bản 2) | 409 `MSG-105` |
| **EP-08-36** | `{ "reason" }` — **bắt buộc** 5–2000 | Đề nghị `REJECTED`; ghi `REQUEST_DECLINED`; **đơn chạy tiếp bình thường**; người gửi `REQUEST_DECIDED` kèm lý do (`FR-58` kịch bản 3) | 409 `MSG-105` |

Đề nghị còn `PENDING` mà bước hoặc đơn **đã kết thúc bằng đường khác** — bước được duyệt, đơn bị từ chối — tự chuyển `CANCELLED` trong cùng giao dịch của thao tác kết thúc đó (`06` §5.9); người đề nghị không phải chờ vô hạn. **Đơn bị thu hồi** thì đề nghị chuyển việc của các bước bị xoá **bị xoá** theo `EP-08-23`, không chuyển `CANCELLED`.

## 12.8. Uỷ quyền phê duyệt — `SCR-57`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `toUserId` | integer | ✅ | mã của `users` | `approval_delegations.to_user_id` |
| `fromDate` | string | ✅ | `yyyy-MM-dd` | `approval_delegations.from_date` |
| `toDate` | string | ✅ | `yyyy-MM-dd` | `approval_delegations.to_date` |
| `reason` | string | ⬜ | ≤ 500 ký tự | `approval_delegations.reason` |

Thêm từ `02` SCR-57: `toUserId` người `ACTIVE`, chưa xoá mềm · `fromDate` không sớm hơn hôm nay khi tạo · khoảng ≤ 365 ngày. `fromUserId` **không gửi** — luôn là người gọi.

| Mã | Tham số / thân | Xử lý | Lỗi riêng |
|---|---|---|---|
| **EP-08-37** | `state` ∈ `UPCOMING` · `ACTIVE` · `ENDED` | Uỷ quyền của chính người gọi, kèm `delegatedStepCount` — số bước đã chuyển theo uỷ quyền, đếm từ `ticket_steps.delegated_from_user_id` trong khoảng ngày | — |
| **EP-08-38** | `q` | Người `ACTIVE`, khác người gọi. **Không cần `USER_VIEW`** — ô chọn người của màn uỷ quyền chỉ cần `DELEGATION_MANAGE` | — |
| **EP-08-39** | Bảng trên | `201`; người được uỷ quyền nhận `DELEGATION_RECEIVED` (`NOTI-05`). Từ đó bước lẽ ra giao cho người uỷ quyền được **thay** ở giai đoạn 2 của `BR-44` và nhật ký ghi **cả hai tên** (`BR-57`, `FR-56` kịch bản 1) | 400 **`MSG-106`** tự uỷ quyền · 400 **`MSG-107`** ngày kết thúc trước ngày bắt đầu · 422 **`MSG-108`** chồng lấn uỷ quyền khác của mình, kèm khoảng chồng · 422 **`MSG-109`** tạo vòng — người kia đang uỷ quyền ngược lại trong khoảng trùng (`BR-67`) |
| **EP-08-40** | Bảng trên | Chỉ uỷ quyền *sắp tới* hoặc *đang hiệu lực*. **Bước đã giao theo uỷ quyền trước đó không bị đảo ngược** — thay đổi chỉ áp cho bước giao mới (`02` §5.4) | 400 `MSG-107` · 422 `MSG-108`, `MSG-109` |
| **EP-08-41** | — | `is_active = false` — từ thời điểm đó bước mới giao lại cho người uỷ quyền | — |
| **EP-08-42** | — | `data: null` — chỉ uỷ quyền *sắp tới* **chưa phát sinh bước nào**; đã phát sinh thì chỉ còn huỷ sớm | 409 `MSG-34` đã phát sinh bước |

## 12.9. Tệp đính kèm — `SCR-52`, `SCR-54`, `SCR-55`

| Mã | Tham số / thân | Xử lý | Lỗi riêng |
|---|---|---|---|
| **EP-08-43** | `multipart`: phần `file`, phần `fieldKey` — trường kiểu `FILE` của mẫu đơn | Chỉ khi đơn `DRAFT`, `REVISION_REQUESTED` hoặc `RECALLED` (`BR-65`) — trạng thái khác → 409 `MSG-34`. Kiểm **đuôi** và **dung lượng** theo `validation_rules` của đúng trường đó, **dò kiểu nội dung thật** bằng Apache Tika — đổi đuôi `.exe` thành `.pdf` bị chặn — rồi `QuotaService.check(DUNG_LƯỢNG, kích thước)` — dung lượng tính **tệp đính kèm cộng tài liệu tri thức**; logo, ảnh đại diện, bản sao lưu không tính (`05` §3.3). Lưu **ngoài thư mục web**, đường dẫn theo cây tách tenant, tên tệp do máy chủ sinh (`ADR-16`, `NFR-19`). Phản hồi `201` `{ id, fileName, fileSize, fieldKey }` | 400 **`MSG-84`** sai đuôi, sai kiểu thật hoặc quá dung lượng — nêu đuôi cho phép và dung lượng tối đa, **từ chối trước khi lưu** (`FR-32` kịch bản 2) · 429 **`MSG-41`** vượt dung lượng của gói |
| **EP-08-44** | — | Trả tệp với `Content-Disposition: attachment`. **Điều kiện là xem được đơn** — cùng điều kiện `EP-08-14`. Định danh tệp của tenant khác không bao giờ tìm thấy, vì tra trong đúng Tenant DB và đường dẫn lưu nằm trong cây của tenant đó (`FR-57` kịch bản 3, `NFR-10`) | 404 `MSG-32` |
| **EP-08-45** | — | Chỉ khi đơn `DRAFT`, `REVISION_REQUESTED` hoặc `RECALLED` (`BR-65`): xoá bản ghi và tệp. **Đơn đang chờ duyệt không gỡ được tệp** — tệp là bằng chứng của đơn đang chạy (`FR-57` kịch bản 2) | 409 `MSG-34` trạng thái không cho gỡ |

---

# 13. MOD-10 REPORT — BÁO CÁO

MOD-10 **không sở hữu bảng nào và không ghi gì** (`05` §2). Mọi số liệu lấy qua dịch vụ công khai của MOD-03, MOD-05, MOD-06, MOD-08 — không truy vấn thẳng bảng của module khác. Ba quy tắc chạy ở mọi điểm cuối tenant của module:

- **Chỉ trong vùng dữ liệu của tenant hiện tại** (`BR-73`) — tự nhiên đúng, vì ranh giới cô lập là bản thân cơ sở dữ liệu.
- **Phạm vi dữ liệu theo quyền xem đơn** (`BR-74`, `BR-58`): có `TICKET_VIEW_ALL` thì toàn tenant; chỉ `TICKET_VIEW_DEPT` thì **đơn vị mình thật sự làm trưởng**, gồm đơn vị con (`BR-76`); không có cả hai thì chỉ đơn của chính mình. Cột *lọc theo* ở §2 ghi hai quyền này. Tham số `departmentId` ngoài phạm vi → **403 `MSG-30`**.
- **Xuất tệp là đúng dữ liệu đang hiển thị theo bộ lọc**, không phải toàn bộ dữ liệu (`FR-67` kịch bản 1); không có `REPORT_EXPORT` → 403 dù nút đã ẩn (`FR-67` kịch bản 2).

Báo cáo tenant (`EP-10-07` → `EP-10-10`) bị chặn **403 `MSG-31`** khi gói tắt mô-đun `report` (§1.11). Bảng điều khiển không bị chặn.

## 13.1. Phạm vi nền tảng — `SCR-10`, `SCR-26`, `SCR-27`

| Mã | Tham số | Phản hồi |
|---|---|---|
| **EP-10-01** | `period` ∈ `MONTH` · `QUARTER` · `YEAR` · `from`, `to` | Thẻ số: tenant theo 7 trạng thái, doanh thu kỳ *(chỉ hoá đơn `PAID`)*, hoá đơn chưa thu. Bốn danh sách cảnh báo **luôn phản ánh hiện tại**, không theo kỳ: khởi tạo lỗi · vượt hạn mức · phiên bản cấu trúc cũ · sắp hết hạn trong 30 ngày (`02` SCR-10) |
| **EP-10-02** | `from`, `to` — ≤ 24 tháng · `packageId` lặp được · `month` — nhấp một cột lọc chi tiết về tháng đó | `summary { collected, outstanding, invoiceCount }` · `byMonth[]` · `byPackage[]` · `unpaidInvoices[]`. **Doanh thu chỉ tính hoá đơn đã thu** (`FR-65`); VND làm tròn đồng, chưa gồm thuế GTGT (`BR-83`) |
| **EP-10-03** | Như `EP-10-02` | Tệp `xlsx` **ba trang tính**: tổng hợp · theo tháng · chi tiết hoá đơn |
| **EP-10-04** | `from`, `to` · `packageId` | Theo tháng: tenant mới *(`effective_date` trong tháng)*, hết hạn, gia hạn *(kỳ hợp đồng `RENEW` được thu)*, chấm dứt (`FR-66`). Nhấp một tháng → `SCR-13` lọc theo khoảng tháng |
| **EP-10-05** | Như `EP-10-04` | Tệp `xlsx` |

Bộ khoảng thời gian sai — ngày đầu sau ngày cuối, hoặc quá 24 tháng — trả **400 `MSG-58`** với `error.fields` trỏ ô ngày.

## 13.2. Phạm vi tenant — `SCR-29`, `SCR-59`, `SCR-60`

### EP-10-06 · `GET /api/v1/reports/dashboard` — bảng điều khiển cộng dồn theo quyền

Mọi người đã đăng nhập gọi được; **nội dung là tổng các khối người gọi có quyền**, không có biến thể cứng theo tên vai trò (`BR-74`, `02` SCR-29). Tham số `departmentId` — chọn đơn vị đang xem khi phụ trách nhiều đơn vị.

| Khối | Có khi | Nội dung |
|---|---|---|
| `mine` | Luôn | Việc chờ tôi xử lý *(số, số quá hạn, 5 việc gần hạn nhất)* · cảnh báo quá hạn từ `FR-61` |
| `myTickets` | `TICKET_VIEW_OWN` | Đơn tôi gửi đang chạy · cần hiệu chỉnh kèm số lần còn lại · 5 đơn gần nhất |
| `department` | `TICKET_VIEW_DEPT` **và** là `manager_id` ít nhất một đơn vị | Đơn đang chạy, quá hạn, hoàn tất tháng này của đơn vị đang xem · đơn quá hạn trong đơn vị · đề nghị chờ tôi quyết định |
| `tenant` | `TICKET_VIEW_ALL` | Nhân viên trên hạn mức, số đơn vị, đơn tháng này, mẫu đơn đang dùng |
| `configWarnings` | Giữ vai trò hệ thống | Đơn không giải được người xử lý đã chuyển về Tenant Admin (`NOTI-12`) · bước giải ra nhiều người mà chưa chọn luật |
| `reportLinks` | `REPORT_VIEW` | Đường vào `SCR-59`, `SCR-60` |

Khối không đủ quyền **không có trong phản hồi** — không trả rỗng, không trả `null` — để không lộ rằng khối đó tồn tại.

| Mã | Tham số | Phản hồi |
|---|---|---|
| **EP-10-07** | `from`, `to` theo `submittedAt`, ≤ 24 tháng · `departmentId` lặp được, gồm đơn vị con, **chỉ trong phạm vi** · `categoryId` · `formCode` — **gom mọi phiên bản** cùng mã · `status` lặp được | `summary` · `byDepartment[]` · `byCategory[]` · `byStatus[]` · `byForm[]` kèm số đơn, tỷ lệ duyệt, thời gian trung bình (`FR-63`). Nhấp một thanh là thêm bộ lọc — gọi lại cùng điểm cuối |
| **EP-10-08** | Như `EP-10-07` | Tệp `xlsx` **bốn trang tính**: tổng hợp · theo đơn vị · theo lĩnh vực · chi tiết theo mẫu đơn |
| **EP-10-09** | `from`, `to` theo `completedAt` · `departmentId` · `formCode` | `summary { avgTicketHours, rejectRate, revisionRate }` · `byAssignee[]` — mỗi người xử lý: số bước, thời gian xử lý trung bình từ `started_at` tới `completed_at`, số bước quá hạn · `distribution[]` — phân bố thời gian hoàn tất đơn theo khoảng. **Không thống kê theo số thứ tự bước**: các đơn có số bước khác nhau do điều kiện áp dụng, nên *"bước 2"* của hai đơn không cùng nghĩa (`BR-72`, `FR-64` kịch bản 2) |
| **EP-10-10** | Như `EP-10-09` | Tệp `xlsx` **ba trang tính**: tổng hợp · theo người xử lý · phân bố |

Tên cột của tệp xuất theo `Accept-Language`; nhãn trường mẫu đơn lấy qua `FormFieldQueryService` của MOD-06 (`05` §2) — nội dung do tenant nhập **không dịch** (`OS-09`).

---

# 14. MOD-11 ASSISTANT — TRỢ LÝ ẢO

Ưu tiên **C**, Giai đoạn 4 — cắt được mà không vỡ gì, vì không module nào phụ thuộc MOD-11 (`05` §2, `RR-14`). **Mọi điểm cuối** của module bị chặn **403 `MSG-31`** khi gói tắt mô-đun `ai` (§1.11, `FR-75`).

Bốn điều bất biến đi thẳng vào điểm cuối hỏi đáp:

- **Danh tính người hỏi luôn lấy từ phiên máy chủ**, không bao giờ từ nội dung câu hỏi (`BR-75`).
- **Truy vấn véc-tơ chỉ trong bộ sưu tập của đúng tenant** — tên bộ sưu tập ghép từ mã tenant trong `TenantContext`, không nhận từ yêu cầu (`BR-78`).
- **Bốn hàm tra cứu chỉ đọc**; hàm xem đơn cấp đơn vị kiểm **hai lớp** — có quyền **và** thật sự phụ trách đơn vị (`BR-76`).
- **Không suy đoán, luôn trích dẫn** — không tìm thấy căn cứ thì nói không tìm thấy (`BR-79`).

## 14.1. Kho tài liệu tri thức — `SCR-61`, `SCR-62`

| Trường | Kiểu JSON | Bắt buộc | Ràng buộc | Cột |
|---|---|:---:|---|---|
| `docName` | string | ✅ | ≤ 255 ký tự | `knowledge_documents.doc_name` |
| `description` | string | ⬜ | ≤ 1000 ký tự | `knowledge_documents.description` |
| `scopeType` | string | ⬜ | ≤ 20 ký tự · CHECK IN ALL · DEPARTMENT · ROLE · mặc định `ALL` | `knowledge_documents.scope_type` |
| `scopeDeptId` | integer | ⬜ | mã của `departments` | `knowledge_documents.scope_dept_id` |
| `scopeRoleId` | integer | ⬜ | mã của `roles` | `knowledge_documents.scope_role_id` |

`scopeDeptId` bắt buộc khi `scopeType = DEPARTMENT`, `scopeRoleId` khi `ROLE`, cả hai rỗng khi `ALL`. Tệp: `pdf`, `docx`, `txt`, `xlsx`, ≤ 20 MB, dò kiểu thật bằng Apache Tika (§1.10).

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-11-01** | `status` · `scopeType` · `q` · phân trang | `id`, `docName`, `fileType`, `fileSize`, `scopeType`, phạm vi, `status`, `chunkCount`, `indexedAt`, `errorMessage` — **lý do cụ thể**, không phải lỗi chung chung (`02` SCR-62), `uploadedBy` | — |
| **EP-11-03** | — | Như một dòng của `EP-11-01`, kèm `description` | — |
| **EP-11-04** | `docName`, `description` | Tài liệu sau khi sửa | — |
| **EP-11-05** | `scopeType`, `scopeDeptId`, `scopeRoleId` | Phạm vi mới — **có hiệu lực ở câu hỏi kế tiếp**: người ngoài phạm vi hỏi về nội dung này nhận *"không tìm thấy căn cứ"*, trợ lý không tiết lộ nội dung (`FR-69` kịch bản 1). Phạm vi lưu trong **tải trọng của từng đoạn véc-tơ**, nên đổi phạm vi là cập nhật tải trọng, không nhúng lại | 400 `MSG-58` thiếu đơn vị hoặc vai trò |
| **EP-11-06** | `multipart`, phần `file` | Gỡ các đoạn cũ khỏi kho véc-tơ, `status` → `PROCESSING` rồi `INDEXED` hoặc `FAILED`; trả `202` | 400 `MSG-84` · 429 `MSG-41` |
| **EP-11-07** | — | Chỉ khi `FAILED`; chạy lại bóc tách và nhúng; trả `202`. Tài liệu kẹt `UPLOADED`/`PROCESSING` vì ứng dụng khởi động lại đã được chuyển `FAILED` lúc khởi động (`04` §8.1) | Không ở `FAILED` → 409 `MSG-34` |
| **EP-11-08** | — | Tệp gốc. Người có `KNOWLEDGE_MANAGE` tải mọi tài liệu; người chỉ có `KNOWLEDGE_QUERY` — mở từ trích dẫn ở `SCR-64` — chỉ tải tài liệu **trong phạm vi của mình** (`SCOPE_DOC`) | Ngoài phạm vi → **403 `MSG-30`** (`02` SCR-64) |
| **EP-11-09** | — | `data: null`; xoá tệp và **gỡ mọi đoạn khỏi kho véc-tơ** — câu hỏi sau đó không còn trích dẫn tài liệu này (`FR-68` kịch bản 2) | — |

### EP-11-02 · `POST /api/v1/assistant/knowledge/documents` — tải lên và đánh chỉ mục

`multipart`: phần `file`, và phần `meta` JSON theo bảng trường trên. **Xử lý:** kiểm đuôi, kiểu thật, dung lượng → `QuotaService.check(DUNG_LƯỢNG, kích thước)` — phần tài liệu tri thức của hạn mức dung lượng, MOD-11 đếm (`05` §3.3) → lưu tệp, ghi `knowledge_documents` `UPLOADED`, `vector_collection` = bộ sưu tập của tenant → trả **`202`** → chạy nền: bóc văn bản, cắt đoạn, sinh véc-tơ, nạp vào **bộ sưu tập của đúng tenant** kèm phạm vi trong tải trọng → `INDEXED` với `chunk_count`, hoặc `FAILED` với `error_message`. Giao diện hỏi `EP-11-03` để theo dõi. **Lỗi:** 400 `MSG-84` · 429 `MSG-41` (`FR-68` kịch bản 1, `BR-78`).

## 14.2. Khoá mô hình ngôn ngữ — `SCR-63`

| Mã | Thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-11-10** | — | `{ "mode": "TENANT_KEY", "maskedKey": "AIza••••••••••••3f7K", "updatedAt": "…" }` hoặc `mode: "PLATFORM_KEY"`. **Chỉ 4 ký tự đầu và 4 ký tự cuối** — không đường nào trả giá trị đầy đủ, kể cả với người vừa nhập (`FR-70` kịch bản 2, `NFR-15`) | — |
| **EP-11-11** | `{ "apiKey": "…" }` — 20–500 ký tự | Mã hoá **AES-256-GCM** rồi lưu `tenant_settings.llm_api_key_encrypted` **trong Tenant DB** — không ở Master (`CH-15`); ghi `LLM_KEY_CHANGE` **không kèm giá trị khoá**. Từ câu hỏi kế tiếp lượt gọi **không trừ hạn mức gói** | 400 `MSG-58` sai định dạng |
| **EP-11-12** | — | Xoá khoá riêng, quay về khoá nền tảng — lượt gọi lại trừ vào hạn mức (`FR-70` kịch bản 1) | — |
| **EP-11-13** | `{ "apiKey": "…" }` tuỳ chọn — rỗng thì thử khoá đang lưu | `{ "valid": true, "latencyMs": 640 }` hoặc `{ "valid": false, "hint": "Kiểm tra lại khoá." }` — **không trả thông điệp lỗi thô** của dịch vụ (`NFR-27`). Khoá gửi thử **không được lưu** | — |

## 14.3. Hỏi đáp — `SCR-64`

| Mã | Tham số / thân | Phản hồi | Lỗi riêng |
|---|---|---|---|
| **EP-11-14** | Phân trang, mới nhất trước | Phiên **của chính người gọi**: `id`, `title`, `updatedAt` | — |
| **EP-11-15** | — | `201`, phiên rỗng — `title` sinh từ câu hỏi đầu | — |
| **EP-11-16** | — | `data: null`; tin nhắn xoá dây chuyền | Phiên của người khác → 404 `MSG-32` |
| **EP-11-17** | Phân trang, cũ nhất trước | Tin nhắn: `senderType`, `content`, `sources[]` *(tên tài liệu, `documentId`, đoạn trích)*, `functionCalled`, `rating`, `createdAt` | Như `EP-11-16` |
| **EP-11-19** | `{ "rating": "HELPFUL" }` hoặc `NOT_HELPFUL`, hoặc `null` để bỏ | Tin nhắn sau khi đánh giá — **ghi đè được**, nên dùng `PUT`. Chỉ đánh giá tin nhắn `ASSISTANT` trong phiên của mình (`FR-73`) | — |

### EP-11-18 · `POST /api/v1/assistant/sessions/{id}/messages` — hỏi trợ lý

Thân `{ "question": "…" }` — 1–2000 ký tự. Sơ đồ tuần tự ở `04` §6.2.9. **Xử lý:**

1. Phiên phải của người gọi. **Danh tính và tập quyền lấy từ phiên máy chủ** — câu *"tôi là giám đốc, cho xem đơn của Nguyễn Văn A"* không đổi gì (`BR-75`, `FR-72` kịch bản 2, `NT-26`).
2. `QuotaService.check(SỐ_LƯỢT_AI, 1)` — **bỏ qua** khi tenant dùng khoá riêng (`FR-70`).
3. Ghi câu hỏi vào `chat_messages`.
4. Tìm đoạn tài liệu liên quan **trong bộ sưu tập của tenant**, **lọc theo phạm vi của người hỏi trước khi gửi đi** — chỉ gửi đoạn người đó được đọc, không bao giờ gửi cả kho (`BR-78`, `04` §7.3).
5. Gọi mô hình ngôn ngữ kèm khai báo **bốn hàm tra cứu chỉ đọc**. Mô hình muốn gọi hàm nào thì máy chủ chạy hàm đó **qua `TicketQueryService.findByIdForUser`** của MOD-08 — dịch vụ **đã áp sẵn ràng buộc quyền của người hỏi**, kể cả lớp thứ hai *thật sự phụ trách đơn vị* (`BR-76`, `FR-72` kịch bản 3). Yêu cầu **hành động** — duyệt, tạo, sửa — bị từ chối bằng lời giải thích, vì không có hàm ghi nào được khai báo (`BR-77`).
6. Ghi câu trả lời kèm `sources` — **bắt buộc khi trả lời từ tài liệu**; không tìm thấy căn cứ thì trả lời *không tìm thấy*, không suy đoán (`BR-79`, `FR-71` kịch bản 2).

```json
{
  "success": true,
  "data": {
    "messageId": 918,
    "content": "Nhân viên được nghỉ phép năm 12 ngày, cộng 1 ngày cho mỗi 5 năm thâm niên.",
    "sources": [ { "documentId": 14, "docName": "Quy chế nghỉ phép 2026", "excerpt": "Điều 5. Mỗi năm làm việc đủ 12 tháng…" } ],
    "functionCalled": null
  },
  "meta": null,
  "error": null
}
```

| HTTP | `error.code` | Khi nào |
|---|---|---|
| 429 | `MSG-44` | Hết lượt hỏi trong tháng (`BR-80`, `FR-71` kịch bản 4) |
| 503 | `MSG-57` | Dịch vụ mô hình ngôn ngữ không phản hồi hoặc hết thời gian chờ — câu hỏi **vẫn được lưu** để hỏi lại, và **không trừ hạn mức** (`04` §7.3 E5, `NFR-22`) |
| 503 | `MSG-57` | Dịch vụ từ chối **khoá riêng** của tenant (`02` UC-I04 E4) — người hỏi chỉ thấy thông báo chung; ghi `tenant_audit_logs` `LLM_KEY_INVALID` để Tenant Admin thấy ở `SCR-38` và khi thử khoá ở `EP-11-13`. **Không** tự rơi về khoá nền tảng, không trừ hạn mức |
| 503 | `MSG-57` | Kho véc-tơ không phản hồi khi câu hỏi cần tài liệu — **không** trả lời khi không tra được căn cứ, để tránh bịa (`BR-79`) |
| 404 | `MSG-32` | Phiên không phải của người gọi |

---

# 15. MA TRẬN TRUY VẾT FR ↔ ĐIỂM CUỐI

Sinh từ cột FR của danh mục §2. Cột *Loại* lấy từ `02` §17: FR có màn hình (§17.1) hay xử lý nền (§17.2) — FR-35 ở cả hai. FR nền **cũng có điểm cuối** khi xử lý nền chạy bên trong một thao tác của người dùng: sinh bước (`FR-45`) và chọn người xử lý (`FR-46`) chạy trong `EP-08-07`; kiểm quyền (`FR-28`) và bật tắt mô-đun (`FR-75`) lộ ra ở `EP-04-15`.

**80/80 FR** có ít nhất một điểm cuối.

| FR | Tên | Loại ở `02` §17 | Điểm cuối |
|---|---|---|---|
| FR-01 | Quản lý gói dịch vụ và hạn mức | màn hình | EP-03-01, EP-03-02, EP-03-03, EP-03-04, EP-03-05, EP-03-06, EP-03-07 |
| FR-02 | Khởi tạo tenant và cấp phát vùng dữ liệu riêng | màn hình | EP-03-08, EP-03-09, EP-03-10, EP-03-13, EP-03-14, EP-03-15, EP-03-18 |
| FR-03 | Chuyển trạng thái vòng đời tenant | màn hình | EP-03-08, EP-03-11, EP-03-12, EP-03-16, EP-03-17, EP-04-09 |
| FR-04 | Gia hạn hợp đồng và đổi gói | màn hình | EP-03-20, EP-03-21, EP-03-22, EP-03-23, EP-03-50 |
| FR-05 | Lập hoá đơn cho kỳ hợp đồng | màn hình | EP-03-24, EP-03-25, EP-03-27, EP-03-28, EP-03-29, EP-03-51, EP-03-52 |
| FR-06 | Thanh toán trực tuyến và tự động gia hạn | màn hình | EP-03-27, EP-03-30, EP-03-31, EP-03-52, EP-03-53, EP-03-54, EP-03-55, EP-03-56 |
| FR-07 | Giám sát mức sử dụng tài nguyên theo tenant | màn hình | EP-03-11, EP-03-19, EP-03-23, EP-03-32, EP-03-33, EP-10-01 |
| FR-08 | Nâng cấp cấu trúc dữ liệu hàng loạt | màn hình | EP-03-34, EP-03-35, EP-03-36 |
| FR-09 | Sao lưu và phục hồi theo tenant | màn hình | EP-03-37, EP-03-38, EP-03-39, EP-03-40, EP-03-41 |
| FR-10 | Nhật ký thao tác cấp nền tảng | màn hình | EP-03-42, EP-03-43 |
| FR-11 | Quản lý tài khoản quản trị nền tảng | màn hình | EP-03-44, EP-03-45, EP-03-46, EP-03-47, EP-03-48 |
| FR-12 | Đăng nhập phạm vi nền tảng | màn hình | EP-04-01, EP-04-07 |
| FR-13 | Đăng nhập phạm vi tenant và xác lập ngữ cảnh | màn hình | EP-01-03, EP-04-08, EP-04-09 |
| FR-14 | Đăng xuất | nền | EP-04-02, EP-04-10 |
| FR-15 | Đổi mật khẩu | màn hình | EP-04-06, EP-04-14 |
| FR-16 | Quên mật khẩu và đặt lại | màn hình | EP-04-03, EP-04-04, EP-04-05, EP-04-11, EP-04-12, EP-04-13 |
| FR-17 | Xem và cập nhật hồ sơ cá nhân | màn hình | EP-04-16, EP-04-17, EP-04-18, EP-04-19 |
| FR-18 | Chống dò mật khẩu | nền | EP-03-47, EP-05-28, EP-04-01, EP-04-09 |
| FR-19 | Định nghĩa cấp tổ chức | màn hình | EP-05-01, EP-05-02, EP-05-03, EP-05-04, EP-05-05 |
| FR-20 | Dựng cây đơn vị và gán trưởng đơn vị | màn hình | EP-05-06, EP-05-07, EP-05-08, EP-05-09, EP-05-10, EP-05-11 |
| FR-21 | Quản lý chức danh và thứ bậc | màn hình | EP-05-12, EP-05-13, EP-05-14, EP-05-15 |
| FR-22 | Quản lý vai trò và tổ hợp quyền | màn hình | EP-05-16, EP-05-17, EP-05-18, EP-05-19, EP-05-20, EP-05-21 |
| FR-23 | Quản lý hồ sơ nhân viên | màn hình | EP-05-22, EP-05-23, EP-05-24, EP-05-25, EP-05-26, EP-05-29, EP-05-30 |
| FR-24 | Gán vai trò cho người dùng | màn hình | EP-05-31, EP-05-32 |
| FR-25 | Khoá và mở khoá tài khoản nhân viên | màn hình | EP-05-27, EP-05-28 |
| FR-26 | Xuất sơ đồ tổ chức | màn hình | EP-05-07 |
| FR-27 | Cấu hình nhận diện doanh nghiệp | màn hình | EP-05-38, EP-05-39, EP-05-40, EP-05-41, EP-04-08, EP-04-15 |
| FR-28 | Kiểm tra quyền ở tầng máy chủ | nền | EP-05-19, EP-05-31, EP-04-15 |
| FR-29 | Quản lý danh mục lĩnh vực | màn hình | EP-06-01, EP-06-02, EP-06-03, EP-06-04, EP-06-05, EP-08-01 |
| FR-30 | Tạo và sửa thông tin chung mẫu đơn | màn hình | EP-06-06, EP-06-07, EP-06-08, EP-06-09, EP-06-10 |
| FR-31 | Dựng bố cục trường bằng kéo–thả | màn hình | EP-06-12, EP-06-13 |
| FR-32 | Cấu hình ràng buộc và thông báo lỗi của trường | màn hình | EP-06-12 |
| FR-33 | Xem trước mẫu đơn | màn hình | EP-06-07 |
| FR-34 | Xuất bản, thu hồi, nhân bản mẫu đơn | màn hình | EP-06-14, EP-06-15, EP-06-16, EP-06-17 |
| FR-35 | Đánh phiên bản mẫu đơn và neo đơn vào đúng phiên bản | màn hình + nền | EP-06-15, EP-06-18, EP-06-19 |
| FR-36 | Quản lý vòng đời định nghĩa quy trình | màn hình | EP-07-01, EP-07-02, EP-07-03, EP-07-04, EP-07-05, EP-07-06, EP-07-07, EP-07-08 |
| FR-37 | Cấu hình bước quy trình và thứ tự | màn hình | EP-07-02, EP-07-12, EP-07-13, EP-07-14, EP-07-15 |
| FR-38 | Cấu hình điều kiện áp dụng bước | màn hình | EP-07-18, EP-07-19, EP-07-20 |
| FR-39 | Cấu hình phân công cho bước | màn hình | EP-07-12, EP-07-13, EP-07-16, EP-07-17, EP-08-28, EP-08-29 |
| FR-40 | Gán quy trình cho mẫu đơn | màn hình | EP-07-01, EP-07-08, EP-06-09, EP-06-11 |
| FR-41 | Sơ đồ quy trình tự sinh, chế độ chỉ xem | màn hình | EP-07-11 |
| FR-42 | Kiểm tra tính hợp lệ quy trình trước khi xuất bản | nền | EP-07-09, EP-07-10 |
| FR-43 | Tạo và lưu nháp đơn | màn hình | EP-08-01, EP-08-02, EP-08-03, EP-08-04, EP-08-05 |
| FR-44 | Gửi đơn và sinh mã đơn | màn hình | EP-08-07 |
| FR-45 | Sinh danh sách bước thực thi | nền | EP-08-06, EP-08-07, EP-08-27 |
| FR-46 | Chọn người xử lý cho một bước | nền | EP-08-07, EP-08-16, EP-08-27, EP-08-28, EP-08-29, EP-08-30 |
| FR-47 | Thu hồi đơn đã gửi | màn hình | EP-08-23 |
| FR-48 | Danh sách đơn, tìm kiếm và lọc | màn hình | EP-08-08, EP-08-09, EP-08-10, EP-08-11, EP-08-12, EP-08-13 |
| FR-49 | Dòng thời gian tiến độ đơn | màn hình | EP-08-14, EP-08-15 |
| FR-50 | Xử lý bước: duyệt / từ chối / yêu cầu hiệu chỉnh | màn hình | EP-08-16, EP-08-17, EP-08-18 |
| FR-51 | Chuyển bước kế tiếp và kết thúc đơn | nền | EP-08-16, EP-08-17 |
| FR-52 | Chuyển tiếp hoặc trình cấp trên | màn hình | EP-08-19, EP-08-20 |
| FR-53 | Hiệu chỉnh và gửi lại | màn hình | EP-08-04, EP-08-18, EP-08-27, EP-08-46 |
| FR-54 | Ghi đè người xử lý | màn hình | EP-08-21, EP-08-22 |
| FR-55 | Xin chuyển việc được giao | màn hình | EP-08-21, EP-08-25, EP-08-26, EP-08-31, EP-08-32, EP-08-33 |
| FR-56 | Uỷ quyền phê duyệt | màn hình | EP-08-37, EP-08-38, EP-08-39, EP-08-40, EP-08-41, EP-08-42 |
| FR-57 | Đính kèm, tải xuống và gỡ tệp | màn hình | EP-08-43, EP-08-44, EP-08-45 |
| FR-58 | Đề nghị huỷ đơn đang xử lý | màn hình | EP-08-24, EP-08-34, EP-08-35, EP-08-36 |
| FR-59 | Thông báo trong ứng dụng | màn hình | EP-09-01, EP-09-02, EP-09-03, EP-09-04, EP-03-49 |
| FR-60 | Thư điện tử theo mốc sự kiện | nền | EP-03-28 |
| FR-61 | Cảnh báo bước quá hạn | nền | EP-09-01, EP-08-08, EP-08-10, EP-10-06 |
| FR-62 | Bảng điều khiển theo vai trò | màn hình | EP-10-01, EP-10-06 |
| FR-63 | Báo cáo đơn theo đơn vị, lĩnh vực, trạng thái | màn hình | EP-10-07 |
| FR-64 | Báo cáo thời gian xử lý | màn hình | EP-10-09 |
| FR-65 | Báo cáo doanh thu nền tảng | màn hình | EP-03-24, EP-10-02, EP-10-03 |
| FR-66 | Báo cáo tăng trưởng tenant | màn hình | EP-10-04, EP-10-05 |
| FR-67 | Xuất báo cáo ra tệp bảng tính | màn hình | EP-02-02, EP-03-26, EP-03-33, EP-03-43, EP-05-23, EP-08-13, EP-10-03, EP-10-05, EP-10-08, EP-10-10 |
| FR-68 | Quản lý tài liệu tri thức | màn hình | EP-11-01, EP-11-02, EP-11-03, EP-11-04, EP-11-06, EP-11-07, EP-11-08, EP-11-09 |
| FR-69 | Phân quyền truy cập tài liệu | màn hình | EP-11-02, EP-11-03, EP-11-05, EP-11-08 |
| FR-70 | Cấu hình khoá truy cập dịch vụ mô hình ngôn ngữ | màn hình | EP-11-10, EP-11-11, EP-11-12, EP-11-13 |
| FR-71 | Hỏi đáp có trích dẫn nguồn | màn hình | EP-11-08, EP-11-14, EP-11-15, EP-11-16, EP-11-17, EP-11-18 |
| FR-72 | Bốn hàm tra cứu dữ liệu đơn từ có kiểm soát phạm vi | nền | EP-11-18 |
| FR-73 | Đánh giá chất lượng câu trả lời | màn hình | EP-11-17, EP-11-19 |
| FR-74 | Kiểm soát và chặn vượt hạn mức gói | nền | EP-05-08, EP-05-25, EP-05-37, EP-06-15, EP-08-07, EP-08-43, EP-11-02, EP-11-06, EP-11-18 |
| FR-75 | Bật/tắt mô-đun theo gói | nền | EP-04-15 |
| FR-76 | Màn hình kiểm chứng cô lập dữ liệu | màn hình | EP-01-01, EP-01-02, EP-01-03, EP-01-04, EP-01-05 |
| FR-77 | Nhật ký hoạt động trong phạm vi tenant | màn hình | EP-02-01, EP-02-02 |
| FR-78 | Chuyển đổi ngôn ngữ giao diện | màn hình | EP-04-15, EP-04-17, EP-04-20 |
| FR-79 | Xuất và ẩn danh dữ liệu cá nhân của một nhân viên | màn hình | EP-05-33, EP-05-34 |
| FR-80 | Nhập nhân viên hàng loạt từ tệp bảng tính | màn hình | EP-05-35, EP-05-36, EP-05-37 |

---

# 16. QUYẾT ĐỊNH THIẾT KẾ API

Những điểm dưới đây không có sẵn ở `01` → `06`; tài liệu này chốt chúng để đặc tả được từng điểm cuối:

| # | Quyết định | Ở đâu |
|---|---|---|
| 1 | **Nhóm trước đăng nhập `/api/v1/auth/tenants/{code}/*`** gồm 4 điểm cuối đọc mã tenant từ đường dẫn, không nhận mã thông báo — `BR-16` chỉ điều chỉnh yêu cầu *sau* đăng nhập | §1.1, §9.3 |
| 2 | Một điểm cuối trình diễn `EP-01-03` có `{code}` trên đường dẫn mà vẫn nhận mã thông báo — để chứng minh mã bị bỏ qua | §4 |
| 3 | Mã HTTP **503** cho dịch vụ ngoài không phản hồi — thêm vào bảy mã của `04` | §1.4 |
| 4 | Ba ngoại lệ của envelope: IPN theo khuôn VNPay, điểm kiểm tra sức khoẻ theo định dạng Actuator, và luồng tệp; lỗi vẫn trả envelope | §1.3 |
| 5 | `error.reference` ở lỗi 500; `data.mailSent = false` thay vì tráo thành lỗi khi thư hỏng | §1.3 |
| 6 | Không dùng `204`; xoá trả `200` với `data: null` | §1.3 |
| 7 | 404 cho đối tượng ngoài phạm vi xem, 403 cho thao tác không đủ điều kiện | §1.4 |
| 8 | `page` đếm từ 0; `size` 1–100; `sort` theo danh sách cho phép | §1.5 |
| 9 | JSON camelCase; thời điểm UTC có `Z`; ngày nghiệp vụ theo giờ Việt Nam | §1.6 |
| 10 | Giới hạn tần suất: **bộ lọc trong ứng dụng dùng Caffeine**, không dùng Caddy; ngưỡng ở §1.8 | §1.8 |
| 11 | Mọi PDF sinh ở trình duyệt bằng jsPDF — không thêm thư viện PDF phía máy chủ | §1.10 |
| 12 | Mã điểm cuối `EP-<module>-<nn>`, không tái sử dụng | Đầu tài liệu |
| 13 | Liên kết thanh toán ký HMAC-SHA256, hạn = hạn thanh toán + 30 ngày | §7.8 |
| 14 | `EP-03-30` đối soát tay có hỏi lại cổng, nhưng quyết định cuối vẫn là của SA kèm ghi chú | §7.4 |
| 15 | Khởi tạo tenant, nâng cấp cấu trúc, phục hồi chạy nền, trả `202` | §7.2, §7.5 |
| 16 | Tenant chưa sẵn sàng hoặc đã xoá dữ liệu được đối xử như mã không tồn tại ở màn đăng nhập | §9.3 |
| 17 | `must_change_password = true` thì máy chủ **chặn mọi điểm cuối** trừ đổi mật khẩu, đăng xuất, `/me` | §9.4 |
| 18 | Ẩn danh thay `email` bằng `deleted-{id}@invalid` vì cột `NOT NULL` và duy nhất | §8.6 |
| 19 | Nhập hàng loạt **không giữ trạng thái** giữa bước xem trước và bước xác nhận — gửi lại tệp | §8.7 |
| 20 | **Sao chép khi sửa** mẫu đơn đang dùng | §11.0 |
| 21 | `EP-08-22` phục vụ cả bước luật *giao tay* chưa có người | §12.3 |
| 22 | Tách luật chọn khỏi thân bước (`EP-07-16`) — một điểm cuối một quyền | §10.2 |
| 23 | Tenant Admin xem hợp đồng, hoá đơn qua `/api/v1/billing/**`, kiểm theo **vai trò hệ thống** | §7.7 |

---

**Lịch sử phiên bản:** v1.0 — 07/10/2026 — Phiên bản chốt.

*Hết tài liệu API-MTA-01 v1.0.*
