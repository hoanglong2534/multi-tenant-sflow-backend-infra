# TÀI LIỆU ĐẶC TẢ THIẾT KẾ VÀ ĐẶC TẢ MÀN HÌNH

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Tài liệu Đặc tả thiết kế và Đặc tả màn hình (Software Design Specification + Screen Specification) — SPEC-MTA-01 |
| **Phiên bản** | v1.0 |
| **Ngày** | 07/10/2026 |
| **Trạng thái** | Approved |

> **Tài liệu này gồm hai phần.**
>
> **Phần I — Thiết kế kỹ thuật (mục 1 → 9).** Trả lời *"hệ thống chạy như thế nào"*: định tuyến dữ liệu theo tenant, luồng use case, máy trạng thái, thuật toán nghiệp vụ, danh sách 41 thực thể dữ liệu. Yêu cầu gốc ở `docs/01-requirements.md`.
>
> **Phần II — Đặc tả màn hình (mục 10 → 17).** Trả lời *"người dùng nhìn thấy gì và bấm được gì"*: 65 màn hình và 31 popup, mỗi màn hình có bảng trường kèm ràng buộc cụ thể và nguồn dữ liệu, bảng hành động, trạng thái màn hình, điều hướng. Viết đủ chi tiết để lập trình viên code và người kiểm thử viết kịch bản mà **không phải hỏi lại**.
>
> **Quy ước về công nghệ.** Phần I nêu tên thành phần kỹ thuật vì đó là bản chất của thiết kế. **Phần II cố ý không nhắc framework, thư viện hay điểm cuối** — nó mô tả hành vi quan sát được trên màn hình. Lựa chọn công nghệ nằm ở `docs/03-tech-stack.md`, đặc tả điểm cuối ở `docs/07-api-specification.md`.

---

## MỤC LỤC

### PHẦN I — THIẾT KẾ KỸ THUẬT

1. [Giới thiệu](#1-giới-thiệu)
2. [Kiến trúc hệ thống](#2-kiến-trúc-hệ-thống)
3. [Đặc tả use case chi tiết](#3-đặc-tả-use-case-chi-tiết)
4. [Máy trạng thái](#4-máy-trạng-thái)
5. [Thuật toán nghiệp vụ](#5-thuật-toán-nghiệp-vụ)
6. [Đặc tả cơ sở dữ liệu](#6-đặc-tả-cơ-sở-dữ-liệu)
7. [Đặc tả giao diện lập trình](#7-đặc-tả-giao-diện-lập-trình)
8. [Bảng truy vết thiết kế](#8-bảng-truy-vết-thiết-kế)
9. [Phụ lục kỹ thuật](#9-phụ-lục-kỹ-thuật)

### PHẦN II — ĐẶC TẢ MÀN HÌNH

10. [Đối tượng sử dụng](#10-đối-tượng-sử-dụng)
11. [Ma trận phân quyền](#11-ma-trận-phân-quyền)
12. [Sitemap và luồng điều hướng](#12-sitemap-và-luồng-điều-hướng)
13. [Danh sách màn hình tổng hợp](#13-danh-sách-màn-hình-tổng-hợp)
14. [Đặc tả chi tiết từng màn hình](#14-đặc-tả-chi-tiết-từng-màn-hình)
15. [Danh mục thông báo chung](#15-danh-mục-thông-báo-chung)
16. [Mẫu thư và thông báo hệ thống](#16-mẫu-thư-và-thông-báo-hệ-thống)
17. [Ma trận truy vết FR ↔ màn hình](#17-ma-trận-truy-vết-fr--màn-hình)

---

# PHẦN I — THIẾT KẾ KỸ THUẬT

---

# 1. GIỚI THIỆU

## 1.1. Mục đích

Phần I mô tả **cách hệ thống được thiết kế để đáp ứng** các yêu cầu đã nêu trong `docs/01-requirements.md`. Đối tượng đọc là nhóm phát triển, giảng viên hướng dẫn và Hội đồng chấm.

## 1.2. Phạm vi đặc tả

| Nội dung | Mức chi tiết |
|---|---|
| Kiến trúc đa người thuê, định tuyến dữ liệu, khởi tạo tenant | Đặc tả đầy đủ, kèm mã giả |
| 12 use case có luồng phức tạp | Đặc tả đầy đủ: luồng chính, luồng thay thế, luồng ngoại lệ |
| Các use case thao tác dữ liệu đơn giản | Đặc tả rút gọn theo khuôn mẫu chung ở mục 3.2 |
| Máy trạng thái của 5 đối tượng chính | Đặc tả đầy đủ |
| 8 thuật toán nghiệp vụ lõi | Đặc tả đầy đủ, kèm mã giả |
| 41 thực thể dữ liệu | Danh sách và vai trò; đặc tả bảng ở `06-database-design.md` |
| Giao diện lập trình | Đặc tả ở `07-api-specification.md` |
| **Giao diện người dùng** | **Không thuộc Phần I — xem Phần II, mục 10 → 17** |

---

# 2. KIẾN TRÚC HỆ THỐNG

## 2.1. Kiến trúc tổng thể

Kiểu kiến trúc, các tầng và các container đặc tả ở `04-architecture.md` §1.2 *(sơ đồ phân tầng)* và §3.1 *(C4 mức 2)*; ngăn xếp công nghệ ở `03-tech-stack.md` §3. Mục 2.2 dưới đây đặc tả cơ chế định tuyến dữ liệu theo tenant — phần lõi của kiến trúc đa người thuê.

## 2.2. Cơ chế định tuyến dữ liệu theo tenant

### 2.2.1. Các thành phần

| Thành phần | Trách nhiệm |
|---|---|
| `TenantContext` | Giữ mã tenant của yêu cầu hiện tại trong biến cục bộ theo luồng (`ThreadLocal`) |
| `JwtAuthFilter` | Giải mã mã thông báo, lấy danh tính (`sub`, `tenant`). **Tập quyền không nằm trong mã thông báo** — tra từ Tenant DB ở mỗi yêu cầu qua bộ đệm có xoá tường minh (CH-13, `ADR-19`) |
| `TenantFilter` | Lấy mã tenant từ mã thông báo, nạp vào `TenantContext`, **luôn xoá ở khối `finally`** |
| `TenantRoutingDataSource` | Kế thừa `AbstractRoutingDataSource`, phương thức chọn khoá trả về mã tenant hiện tại |
| `TenantDataSourceRegistry` | Quản lý tập hợp các bể kết nối theo mã tenant |
| `TenantResolver` | Xác định tenant theo thứ tự ưu tiên: mã thông báo → tên miền con → đường dẫn |

### 2.2.2. Mã giả — bộ lọc tenant

```
class TenantFilter:
    doFilter(request, response, chain):
        try:
            tenantCode = TenantResolver.resolve(request)
            if tenantCode != null:
                tenant = masterTenantRepo.findByCode(tenantCode)
                if tenant == null:
                    return 404 "Tenant không tồn tại"
                if tenant.status not in [ACTIVE]:
                    return 403 "Tenant đang ở trạng thái " + tenant.status
                TenantContext.set(tenantCode)
            chain.doFilter(request, response)
        finally:
            TenantContext.clear()        # BẮT BUỘC: tránh rò rỉ sang yêu cầu sau
```

> **Điểm rủi ro số một của toàn kiến trúc:** máy chủ ứng dụng dùng lại luồng xử lý giữa các yêu cầu. Nếu quên xoá `TenantContext`, yêu cầu tiếp theo có thể được phục vụ bằng cơ sở dữ liệu của tenant trước đó. Khối `finally` là bắt buộc, không phải tuỳ chọn, và phải có kiểm thử riêng cho tình huống này.

### 2.2.3. Mã giả — sổ đăng ký nguồn dữ liệu

```
class TenantDataSourceRegistry:
    pools: ConcurrentMap<String, HikariDataSource>
    lastUsed: ConcurrentMap<String, Instant>

    get(tenantCode):
        lastUsed.put(tenantCode, now())
        return pools.computeIfAbsent(tenantCode, code -> {
            tenant = masterTenantRepo.findByCode(code)
            config = new HikariConfig()
            config.jdbcUrl  = "jdbc:mysql://" + tenant.dbHost + ":" + tenant.dbPort
                              + "/" + tenant.dbName
            config.username = tenant.dbUser
            config.password = CryptoUtil.decrypt(tenant.dbPasswordEncrypted)
            config.maximumPoolSize = 3          # RB-06
            config.minimumIdle     = 0
            config.idleTimeout     = 5 phút
            return new HikariDataSource(config)
        })

    # Tác vụ nền chạy mỗi 10 phút
    evictIdle():
        for (code, time) in lastUsed:
            if now() - time > 30 phút:
                pools.remove(code).close()
                lastUsed.remove(code)
```

### 2.2.4. Định tuyến tenant

Bốn nhóm đường dẫn và nguồn xác định tenant của từng nhóm đặc tả ở `07-api-specification.md` §1.1. Nguyên tắc: chỉ nhóm trước đăng nhập đọc mã tenant từ đường dẫn; sau khi đăng nhập, mã tenant **chỉ lấy từ mã thông báo**, nên người dùng sửa đường dẫn sang tenant khác vẫn không truy cập được.

## 2.3. Quản lý phiên bản cấu trúc cơ sở dữ liệu

Hai nhánh Flyway tách hẳn nhau: `db/migration/master/` chạy **một lần** lúc ứng dụng khởi động; `db/migration/tenant/` chạy **cho từng tenant** khi khởi tạo hoặc nâng cấp. Hai nhánh không dùng chung tệp nào (NFR-34). **Danh sách tệp và nội dung DDL nằm ở `06-database-design.md` §10.1, §11** — mỗi nhánh `V1__init.sql` và một tệp seed `V2__…`.

Sau mỗi lần chạy, hệ thống cập nhật phiên bản cấu trúc hiện tại vào bản ghi tenant để phục vụ UC-A07.

## 2.4. Mô hình bảo mật

Năm lớp bảo mật — xác thực bằng mã thông báo chỉ mang danh tính, kiểm tra quyền tại tầng điều khiển, cô lập bằng định tuyến nguồn dữ liệu, kiểm tra hai lớp cho dữ liệu cấp đơn vị, mã hoá khi lưu — được quyết định ở `03-tech-stack.md` `ADR-15`, `ADR-19`, `TD-19` và đặc tả cơ chế ở `04-architecture.md` §4.1, §6.1.2.

---

# 3. ĐẶC TẢ USE CASE CHI TIẾT

## 3.1. Ký hiệu

Mỗi use case gồm: tác nhân, tiền điều kiện, hậu điều kiện, luồng chính, luồng thay thế, luồng ngoại lệ, quy tắc nghiệp vụ liên quan.

## 3.2. Khuôn mẫu cho use case thao tác dữ liệu đơn giản

Các use case dạng thêm – sửa – xoá – xem danh sách (UC-A01, UC-A10, UC-C02, UC-C03, UC-C05, UC-D01, UC-D02, UC-E01, UC-I01 …) đều theo khuôn mẫu sau, nên không đặc tả riêng từng cái:

| Bước | Nội dung |
|---|---|
| 1 | Người dùng mở màn hình danh sách. Hệ thống kiểm tra quyền xem tương ứng |
| 2 | Hệ thống truy vấn trên cơ sở dữ liệu của tenant hiện tại, trả về có phân trang |
| 3 | Người dùng chọn thêm mới hoặc sửa. Hệ thống kiểm tra quyền chỉnh sửa |
| 4 | Người dùng nhập dữ liệu, hệ thống kiểm tra ràng buộc ở cả phía trình duyệt và phía máy chủ |
| 5 | Hệ thống kiểm tra hạn mức của gói dịch vụ nếu đối tượng có hạn mức |
| 6 | Hệ thống lưu, ghi nhật ký nếu thuộc nhóm thao tác nhạy cảm, hiển thị thông báo thành công |
| **Ngoại lệ** | Vi phạm ràng buộc dữ liệu → hiển thị lỗi tại đúng ô nhập; trùng khoá duy nhất → báo rõ trường bị trùng; vượt hạn mức → báo hạn mức hiện tại và mức đang dùng; đối tượng đang được tham chiếu → từ chối xoá, liệt kê nơi đang dùng |

## 3.3. UC-A02 — Khởi tạo tenant

| | |
|---|---|
| **Tác nhân** | System Admin |
| **Tiền điều kiện** | Đã đăng nhập nền tảng. Đã có ít nhất một gói dịch vụ đang bán |
| **Hậu điều kiện** | Tenant ở trạng thái đang hoạt động, có cơ sở dữ liệu riêng, có tài khoản quản trị, đã gửi thư kích hoạt |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Chọn "Tạo doanh nghiệp mới" | Hiển thị biểu mẫu |
| 2 | Nhập tên doanh nghiệp, mã tenant, mã số thuế, thư điện tử quản trị, điện thoại, địa chỉ; chọn gói; chọn ngày hiệu lực | |
| 3 | Gửi | Kiểm tra mã tenant chưa tồn tại và đúng định dạng (chữ thường, số, dấu gạch ngang, 3–30 ký tự) |
| 4 | | Tạo bản ghi tenant, trạng thái **chờ khởi tạo**, sinh thông số kết nối: tên CSDL `tenant_<mã>`, sinh mật khẩu ngẫu nhiên, mã hoá rồi lưu |
| 5 | | Chuyển trạng thái **đang khởi tạo**. Thực thi `CREATE DATABASE tenant_<mã>` |
| 6 | | Tạo tài khoản CSDL riêng, cấp quyền **chỉ trên đúng cơ sở dữ liệu đó** |
| 7 | | Chạy toàn bộ migration nhánh tenant |
| 8 | | Nạp 38 quyền hệ thống; tạo vai trò hệ thống "Quản trị doanh nghiệp" với toàn bộ quyền; tạo hai vai trò mẫu "Quản lý" và "Nhân viên" |
| 9 | | Tạo cấp tổ chức mặc định và đơn vị gốc mang tên doanh nghiệp |
| 10 | | Tạo tài khoản quản trị đầu tiên, sinh mật khẩu ngẫu nhiên, gán vai trò hệ thống |
| 11 | | Tạo bản ghi hợp đồng cho kỳ đầu tiên |
| 12 | | Chuyển trạng thái **đang hoạt động**, ghi phiên bản cấu trúc |
| 13 | | Gửi thư kích hoạt kèm địa chỉ đăng nhập, tên đăng nhập, mật khẩu tạm và yêu cầu đổi mật khẩu lần đầu |
| 14 | | Ghi nhật ký hệ thống, hiển thị kết quả |

**Luồng thay thế**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| A1 | System Admin nhập sẵn thông tin quản trị đầu tiên | Dùng thông tin đó thay vì sinh tự động ở bước 10 |
| A2 | Ngày hiệu lực ở tương lai | **Khởi tạo vẫn chạy ngay** và tenant chuyển *đang hoạt động*, để System Admin chuẩn bị dữ liệu trước; người dùng **chưa đăng nhập được** tới ngày hiệu lực — mật khẩu đúng thì nhận MSG-18 nêu ngày bắt đầu. Không cần bộ định thời kích hoạt |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Mã tenant đã tồn tại | Báo lỗi tại ô nhập, không tạo gì |
| E2 | Lỗi ở bước 5, 6 hoặc 7 | Chuyển trạng thái **khởi tạo thất bại**, ghi thông điệp lỗi, **xoá cơ sở dữ liệu đã tạo dở** nếu có, ghi nhật ký. System Admin xem được lý do và chạy lại |
| E3 | Lỗi ở bước 8 đến 11 | Giữ trạng thái **khởi tạo thất bại**, giữ nguyên cơ sở dữ liệu. Hành động "chạy lại" bỏ qua các bước đã xong |
| E4 | Gửi thư thất bại ở bước 13 | **Không** coi là lỗi khởi tạo. Tenant vẫn hoạt động. Hiển thị cảnh báo và cho phép gửi lại thư |

> **Ghi chú thiết kế:** các bước 4 đến 12 trải trên hai cơ sở dữ liệu khác nhau và có cả thao tác quản trị cơ sở dữ liệu, nên **không thể gói trong một giao dịch duy nhất**. Vì vậy thiết kế dùng mô hình máy trạng thái có thể chạy lại: mỗi bước ghi nhận tiến độ, hành động "chạy lại" tiếp tục từ điểm dừng thay vì làm lại từ đầu.

## 3.4. UC-B02 — Đăng nhập tenant

| | |
|---|---|
| **Tác nhân** | Người dùng nội bộ |
| **Tiền điều kiện** | Tenant đang hoạt động, tài khoản đang hoạt động |
| **Hậu điều kiện** | Người dùng nhận mã thông báo chứa mã người dùng và mã tenant; tập quyền tra ở mỗi yêu cầu (CH-13) |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Truy cập địa chỉ đăng nhập có mã tenant | Tra bản ghi tenant trong Master DB |
| 2 | | Hiển thị tên và nhận diện doanh nghiệp. **Chưa** nói trạng thái tenant — trước khi xác thực không được phân biệt *mã sai* với *tenant tồn tại nhưng không dùng được* (SCR-02 mục b) |
| 3 | Nhập tên đăng nhập và mật khẩu | |
| 4 | | Đặt mã tenant vào ngữ cảnh, kết nối cơ sở dữ liệu tương ứng |
| 5 | | Tìm người dùng theo tên đăng nhập, đối chiếu mật khẩu băm |
| 6 | | Kiểm tra trạng thái tài khoản và số lần đăng nhập sai. **Mật khẩu đúng** thì mới kiểm trạng thái tenant và ngày hiệu lực — xem E2 |
| 7 | | Nạp toàn bộ quyền từ các vai trò được gán, hợp nhất thành một tập — trả kèm phản hồi để giao diện dựng menu, **không** đưa vào mã thông báo |
| 8 | | Sinh mã thông báo chứa: mã người dùng, mã tenant, thời hạn 8 giờ (CH-13) |
| 9 | | Đặt lại bộ đếm đăng nhập sai, ghi thời điểm đăng nhập, ghi nhật ký |
| 10 | | Trả về mã thông báo và thông tin hiển thị |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Mã tenant không tồn tại hoặc chưa sẵn sàng | Báo địa chỉ không hợp lệ |
| E2 | **Mật khẩu đúng** mà tenant tạm khoá / hết hạn / đã chấm dứt, hoặc chưa tới ngày hiệu lực | Báo đúng trạng thái doanh nghiệp (BR-11, FR-13 kịch bản 3; MSG-18 cho ngày hiệu lực), không cấp mã thông báo. Thông điệp phải phân biệt được với lỗi sai tài khoản. Kiểm **sau** bước 5, không trước khi nhập mật khẩu |
| E3 | Sai tên đăng nhập hoặc mật khẩu | Tăng bộ đếm sai, báo thông điệp chung "Thông tin đăng nhập không đúng" — không tiết lộ tài khoản có tồn tại hay không |
| E4 | Sai 5 lần liên tiếp | Khoá tạm 15 phút, báo rõ thời gian còn lại |
| E5 | Tài khoản bị khoá hoặc đã xoá mềm | Báo tài khoản không hoạt động, hướng dẫn liên hệ quản trị doanh nghiệp |
| E6 | Người dùng chưa đổi mật khẩu lần đầu | Đăng nhập thành công nhưng buộc chuyển tới màn hình đổi mật khẩu trước khi làm việc khác |

## 3.5. UC-C01 — Định nghĩa cấp tổ chức

| | |
|---|---|
| **Tác nhân** | Người dùng có quyền định nghĩa cấp tổ chức |
| **Tiền điều kiện** | Đã đăng nhập tenant |
| **Hậu điều kiện** | Danh sách cấp tổ chức được lưu, dùng làm ràng buộc khi dựng cây phòng ban |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Mở màn hình cấu hình cơ cấu | Hiển thị danh sách cấp hiện có, sắp theo thứ tự |
| 2 | Thêm cấp: nhập tên cấp, chọn vị trí trong thứ tự | |
| 3 | Lưu | Kiểm tra: tên không trùng, tổng số cấp không quá 5 |
| 4 | | Lưu, đánh lại số thứ tự liên tục từ 1 |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Đã có 5 cấp | Từ chối, báo giới hạn |
| E2 | Xoá cấp đang có đơn vị sử dụng | Từ chối, liệt kê các đơn vị đang ở cấp đó |
| E3 | Chèn cấp vào giữa khi cây đã có dữ liệu | Cảnh báo cấu trúc cây sẽ không còn hợp lệ; yêu cầu xác nhận và tự động đẩy cấp của các đơn vị bên dưới xuống một bậc |

## 3.6. UC-D06 — Xuất bản mẫu đơn có phiên bản

| | |
|---|---|
| **Tác nhân** | Người dùng có quyền xuất bản mẫu đơn |
| **Tiền điều kiện** | Mẫu đơn có ít nhất một trường và đã gán quy trình |
| **Hậu điều kiện** | Phiên bản mới ở trạng thái đã xuất bản; phiên bản trước chuyển sang lưu trữ; các đơn cũ không bị ảnh hưởng |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Chọn "Xuất bản" trên mẫu đơn đang soạn | Kiểm tra: có ít nhất một trường; có gán quy trình; mọi trường được điều kiện quy trình tham chiếu đều còn tồn tại |
| 2 | | Kiểm tra hạn mức số mẫu đơn đã xuất bản |
| 3 | | Nếu chưa từng xuất bản: đặt trạng thái đã xuất bản, phiên bản giữ nguyên 1 |
| 4 | | Nếu đã có phiên bản đang xuất bản: **tạo bản ghi mẫu đơn mới** với cùng mã, số phiên bản tăng 1 |
| 5 | | Nhân bản toàn bộ trường và ràng buộc sang bản ghi mới |
| 6 | | Chuyển phiên bản cũ sang trạng thái lưu trữ |
| 7 | | Ghi nhật ký, thông báo thành công |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Mẫu đơn chưa có trường nào | Từ chối, nêu rõ lý do |
| E2 | Chưa gán quy trình | Từ chối, gợi ý chọn quy trình |
| E3 | Điều kiện của quy trình tham chiếu tới mã trường không còn tồn tại | Từ chối, liệt kê các mã trường bị thiếu |
| E4 | Vượt hạn mức số mẫu đơn của gói | Từ chối, hiển thị hạn mức và số đang dùng |

> **Ghi chú thiết kế:** vì mỗi phiên bản là một bản ghi riêng và đơn tham chiếu thẳng vào bản ghi phiên bản, việc mở lại đơn cũ luôn cho đúng cấu trúc cũ mà không cần lưu ảnh chụp dữ liệu.

## 3.7. UC-F02 — Gửi đơn

| | |
|---|---|
| **Tác nhân** | Người dùng có quyền tạo đơn |
| **Tiền điều kiện** | Đơn ở trạng thái nháp, mẫu đơn còn hiệu lực |
| **Hậu điều kiện** | Đơn có mã, có danh sách bước thực thi, bước đầu tiên đã được giao, các bên liên quan đã nhận thông báo |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Chọn "Gửi đơn" | Kiểm tra toàn bộ ràng buộc của từng trường theo cấu hình |
| 2 | | Kiểm tra hạn mức số đơn trong tháng |
| 3 | | Sinh mã đơn theo định dạng quy định, dùng bảng sinh số có khoá để tránh trùng |
| 4 | | **Sinh danh sách bước thực thi** — thuật toán 5.1 |
| 5 | | Danh sách **không thể rỗng** nhờ BR-87 — mọi đường sửa quy trình đều giữ ít nhất một bước không điều kiện. Nếu vẫn rỗng do lỗi dữ liệu: **không tự duyệt**, giao Tenant Admin kèm NOTI-12 |
| 6 | | **Giải người xử lý cho bước đầu tiên** — thuật toán 5.2 và 5.3 |
| 7 | | Cập nhật đơn: trạng thái chờ xử lý, bước hiện tại, thời điểm gửi, hạn xử lý |
| 8 | | Ghi nhật ký hành động gửi |
| 9 | | Gửi thông báo trong ứng dụng và thư cho người xử lý bước đầu |
| 10 | | Hiển thị mã đơn và dòng thời gian |

**Luồng thay thế**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| A1 | Không có bước nào áp dụng *(nhánh phòng thủ — không xảy ra được nhờ BR-87)* | Không tự duyệt; giao Tenant Admin kèm cảnh báo cấu hình NOTI-12 |
| A2 | Người xử lý bước đầu đang uỷ quyền | Giao cho người được uỷ quyền, ghi rõ trong nhật ký — thuật toán 5.4 |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Có trường vi phạm ràng buộc | Giữ nguyên trạng thái nháp, đánh dấu từng ô sai kèm thông báo lỗi đã cấu hình |
| E2 | Vượt hạn mức số đơn trong tháng | Từ chối, hiển thị hạn mức và số đã dùng |
| E3 | Mẫu đơn đã bị rút khỏi sử dụng *(thu hồi — `WITHDRAWN`)* sau khi người dùng mở màn hình, kể cả đơn nháp tạo từ trước | Từ chối với MSG-34, đề nghị chọn mẫu đơn khác (FR-34 kịch bản 3). Nháp của **phiên bản cũ** khi mẫu chỉ ra phiên bản mới (`SUPERSEDED`) thì **vẫn gửi được** theo cấu trúc lúc tạo (FR-35) |
| E4 | Không giải được người xử lý cho bước đầu | Giao cho người dự phòng; nếu không có thì giao cho quản trị doanh nghiệp và ghi cảnh báo cấu hình. **Đơn vẫn được gửi thành công** — không để người dùng gánh lỗi cấu hình |
| E5 | Lỗi khi gửi thông báo | Đơn vẫn gửi thành công, ghi nhật ký lỗi gửi; thư lỗi được **tác vụ nền tự gửi lại** — tối đa 3 lần trong 24 giờ (BR-70) |

## 3.8. UC-F06 — Xử lý đơn

| | |
|---|---|
| **Tác nhân** | Người đang được giao bước hiện tại |
| **Tiền điều kiện** | Đơn đang chờ xử lý, người dùng là người được giao bước hiện tại hoặc là người được uỷ quyền |
| **Hậu điều kiện** | Bước hiện tại được đóng, đơn chuyển bước hoặc kết thúc, các bên liên quan được thông báo |

**Luồng chính — Duyệt hoặc hoàn tất**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Mở đơn được giao | Hiển thị nội dung đơn ở chế độ chỉ đọc, dòng thời gian, các nút hành động theo quyền |
| 2 | Chọn "Duyệt", nhập ý kiến (không bắt buộc) | Kiểm tra người dùng đúng là người được giao bước hiện tại |
| 3 | | Đóng bước hiện tại, ghi thời điểm hoàn tất |
| 4 | | Ghi nhật ký: hành động, người thực hiện, thời điểm, ý kiến |
| 5 | | Tìm bước tiếp theo chưa xử lý trong danh sách |
| 6 | | Nếu còn bước: giải người xử lý, cập nhật bước hiện tại, tính hạn xử lý, gửi thông báo |
| 7 | | Nếu hết bước: đơn chuyển sang đã duyệt, ghi thời điểm kết thúc, thông báo cho người gửi |

**Luồng chính — Từ chối**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Chọn "Từ chối", nhập lý do | Kiểm tra lý do không được để trống |
| 2 | | Đóng bước hiện tại, đơn chuyển sang bị từ chối, ghi thời điểm kết thúc |
| 3 | | **Đánh dấu toàn bộ các bước chưa xử lý là bỏ qua** |
| 4 | | Ghi nhật ký, thông báo cho người gửi kèm lý do |

**Luồng chính — Yêu cầu hiệu chỉnh**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Chọn "Yêu cầu hiệu chỉnh", nhập nội dung cần sửa | Kiểm tra lý do không để trống |
| 2 | | Đếm số lần hiệu chỉnh. **Lần thứ 4** → đơn tự chuyển *Bị từ chối* kèm lý do vượt số lần cho phép (BR-62), bỏ qua bước 3–4; SCR-54-M3 đã cảnh báo đỏ trước khi xác nhận |
| 3 | | Đơn chuyển sang chờ hiệu chỉnh. **Bước hiện tại giữ nguyên, không đóng** — để đơn quay lại đúng bước này |
| 4 | | Ghi nhật ký, mở khoá mẫu đơn cho người gửi, thông báo kèm nội dung yêu cầu |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Người dùng không phải người được giao bước hiện tại | Từ chối, báo không có thẩm quyền ở bước này |
| E2 | Đơn đã bị thu hồi hoặc đã kết thúc bởi người khác | Báo trạng thái đơn đã thay đổi, tải lại màn hình |
| E3 | Hai người cùng có thẩm quyền xử lý đồng thời | Người thao tác trước thắng. Người sau nhận thông báo đơn đã được xử lý. Thực hiện bằng khoá lạc quan trên bản ghi đơn |
| E4 | Đã yêu cầu hiệu chỉnh 3 lần, người xử lý yêu cầu lần thứ 4 | Đơn tự chuyển *Bị từ chối* (BR-62) — không trả lỗi. Người gửi nhận NOTI-03 |
| E5 | Người xử lý bước tiếp theo không giải được | Giao cho người dự phòng hoặc quản trị doanh nghiệp, ghi cảnh báo. Đơn không bị kẹt |

## 3.9. UC-F07 — Chuyển tiếp hoặc trình cấp trên

| | |
|---|---|
| **Tác nhân** | Người đang giữ đơn, có quyền chuyển tiếp |
| **Tiền điều kiện** | Đơn đang chờ xử lý, người dùng là người được giao bước hiện tại |
| **Hậu điều kiện** | Một bước mới được chèn vào sau bước hiện tại và được giao cho người nhận |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Chọn "Chuyển tiếp / Trình cấp trên" | Hiển thị danh sách người có thể nhận: cấp trên trong cây tổ chức và người có thứ bậc chức danh cao hơn hoặc bằng (BR-60) |
| 2 | Chọn người nhận, nhập lý do bắt buộc | Kiểm tra: người nhận chưa từng xử lý đơn này; tổng số bước chưa vượt 7 |
| 3 | | Đóng bước hiện tại với trạng thái đã chuyển tiếp |
| 4 | | **Chèn một bước mới** ngay sau bước hiện tại, đánh dấu nguồn gốc là chuyển tiếp thủ công, ghi người tạo bước |
| 5 | | Giao bước mới cho người nhận, tính hạn xử lý theo mặc định |
| 6 | | Ghi nhật ký kèm lý do, thông báo cho người nhận và người gửi đơn |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Người nhận đã từng xử lý đơn này | Từ chối, nêu rõ lý do chống đùn đẩy vòng tròn |
| E2 | Đã đạt 7 bước | Từ chối chuyển tiếp. Đơn tự chuyển lên quản trị doanh nghiệp kèm cảnh báo quy trình bất thường |
| E3 | Người nhận đang uỷ quyền | Giao cho người được uỷ quyền, ghi rõ cả hai tên |
| E4 | Không nhập lý do | Từ chối gửi |

## 3.10. UC-F08 — Hiệu chỉnh và gửi lại

| | |
|---|---|
| **Tác nhân** | Người gửi đơn |
| **Tiền điều kiện** | Đơn ở trạng thái chờ hiệu chỉnh |
| **Hậu điều kiện** | Đơn quay lại đúng bước đã yêu cầu hiệu chỉnh, số vòng nộp tăng 1 |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Mở đơn bị yêu cầu hiệu chỉnh | Hiển thị nội dung yêu cầu và mẫu đơn ở chế độ sửa được |
| 2 | Sửa dữ liệu, chọn "Gửi lại" | Kiểm tra lại toàn bộ ràng buộc |
| 3 | | Tăng số vòng nộp lên 1 |
| 4 | | **Tính lại các bước chưa xử lý** — thuật toán 5.5. Các bước đã xử lý giữ nguyên kết quả |
| 5 | | Đơn chuyển lại trạng thái chờ xử lý, bước hiện tại vẫn là bước đã yêu cầu hiệu chỉnh |
| 6 | | Ghi nhật ký hành động gửi lại, thông báo cho người đã yêu cầu hiệu chỉnh |

**Luồng thay thế**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| A1 | Dữ liệu sửa làm thay đổi kết quả điều kiện | Các bước chưa xử lý được tính lại: bước không còn thoả điều kiện bị bỏ qua, bước mới thoả điều kiện được chèn thêm |
| A2 | Người gửi quyết định huỷ thay vì sửa | Nút *Huỷ đơn* ở SCR-55, xác nhận MSG-117. Đơn chuyển sang đã huỷ, các bước chưa xử lý chuyển *bỏ qua*, ghi nhật ký `CANCEL`, gửi **NOTI-13** cho người đã yêu cầu hiệu chỉnh |

## 3.11. UC-F11 — Uỷ quyền phê duyệt

| | |
|---|---|
| **Tác nhân** | Người dùng có quyền thiết lập uỷ quyền |
| **Tiền điều kiện** | Đã đăng nhập |
| **Hậu điều kiện** | Trong khoảng thời gian uỷ quyền, các bước lẽ ra giao cho người uỷ quyền sẽ chuyển sang người được uỷ quyền |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Mở màn hình uỷ quyền | Hiển thị các uỷ quyền hiện có |
| 2 | Chọn người thay thế, khoảng ngày, lý do | |
| 3 | Lưu | Kiểm tra: người thay thế đang hoạt động, khác chính mình; khoảng ngày hợp lệ; không tạo vòng uỷ quyền; không chồng lấn với uỷ quyền khác đang hiệu lực |
| 4 | | Lưu, thông báo cho người được uỷ quyền |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Người thay thế đang uỷ quyền ngược lại cho mình trong cùng khoảng thời gian | Từ chối, nêu rõ nguy cơ vòng uỷ quyền |
| E2 | Đã có uỷ quyền chồng lấn thời gian | Từ chối, hiển thị uỷ quyền đang xung đột |
| E3 | Ngày kết thúc trước ngày bắt đầu | Từ chối |

> **Ghi chú thiết kế:** uỷ quyền **chỉ tác động tới các bước được giao mới**. Các bước đã giao trước khi uỷ quyền có hiệu lực vẫn thuộc về người cũ, để tránh xáo trộn công việc đang xử lý dở.

## 3.12. UC-A05 — Lập hoá đơn và thu tiền

| | |
|---|---|
| **Tác nhân** | System Admin, Tenant Admin, cổng thanh toán |
| **Tiền điều kiện** | Tenant có hợp đồng ở kỳ cần thu |
| **Hậu điều kiện** | Hoá đơn ở trạng thái đã thanh toán, ngày hết hạn của tenant được gia hạn |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | System Admin chọn tenant, lập hoá đơn cho kỳ | Sinh số hoá đơn, tính số tiền theo giá gói và chu kỳ, trạng thái chờ thanh toán |
| 2 | | Gửi thư cho địa chỉ quản trị của tenant kèm liên kết thanh toán |
| 3 | Tenant Admin mở liên kết, chọn thanh toán | Sinh yêu cầu thanh toán, ký theo quy định của cổng, chuyển hướng người dùng sang cổng |
| 4 | Tenant Admin hoàn tất trên cổng | |
| 5 | Cổng thanh toán gọi ngược về hệ thống | Kiểm tra chữ ký, đối chiếu mã giao dịch và số tiền |
| 6 | | Ghi bản ghi giao dịch, cập nhật hoá đơn sang đã thanh toán |
| 7 | | Đẩy ngày hết hạn của tenant tới **ngày kết thúc của kỳ hợp đồng gắn với hoá đơn** — lấy giá trị lớn hơn giữa hạn hiện tại và ngày đó, nên kỳ nhiều chu kỳ được đủ và hoá đơn chênh lệch nâng gói không cộng thêm (BR-82, FR-06 kịch bản 1); nếu tenant đang hết hạn thì kích hoạt lại |
| 8 | | Ghi nhật ký, gửi thư xác nhận |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Chữ ký không hợp lệ | Ghi nhật ký cảnh báo bảo mật, bỏ qua, **không** cập nhật hoá đơn |
| E2 | Số tiền không khớp | Ghi giao dịch với trạng thái nghi vấn, không gia hạn, báo System Admin |
| E3 | Cổng gọi ngược nhiều lần cho cùng một giao dịch | Xử lý **một lần duy nhất**: kiểm tra mã giao dịch đã ghi nhận chưa trước khi cập nhật |
| E4 | Người dùng thanh toán xong nhưng cổng không gọi ngược được | System Admin đối soát thủ công ở SCR-18: đánh dấu đã thu cho hoá đơn *chờ thanh toán*, *đang xử lý* hoặc *thất bại*, đẩy hạn theo bước 7 |
| E5 | Thanh toán thất bại, bị huỷ, hoặc người dùng bỏ dở ở trang cổng | Giao dịch và hoá đơn chuyển **thất bại**, cho phép thanh toán lại. Bỏ dở không có kết quả: qua thời hạn giao dịch 15 phút, lần bấm *Thanh toán* kế tiếp tự đóng giao dịch cũ thành thất bại rồi tạo giao dịch mới |

## 3.13. UC-I04 — Hỏi đáp với trợ lý ảo

| | |
|---|---|
| **Tác nhân** | Người dùng có quyền sử dụng trợ lý |
| **Tiền điều kiện** | Gói dịch vụ có bật mô-đun trợ lý; chưa vượt hạn mức lượt gọi |
| **Hậu điều kiện** | Câu hỏi và câu trả lời được lưu vào phiên hội thoại |

**Luồng chính**

| # | Tác nhân | Hệ thống |
|---|---|---|
| 1 | Nhập câu hỏi | Kiểm tra gói có bật mô-đun và hạn mức lượt gọi |
| 2 | | Lấy danh tính người hỏi **từ phiên máy chủ**, không lấy từ nội dung câu hỏi |
| 3 | | Gửi câu hỏi tới mô hình ngôn ngữ kèm khai báo bốn chức năng tra cứu được phép gọi |
| 4 | | Nếu mô hình yêu cầu tra cứu dữ liệu: thực thi chức năng tương ứng, **áp toàn bộ ràng buộc quyền của người hỏi**, trả kết quả về cho mô hình |
| 5 | | Nếu là câu hỏi về tài liệu: tạo véc-tơ cho câu hỏi, tìm trong kho tri thức của **đúng tenant hiện tại**, lọc theo phạm vi tài liệu mà người hỏi được phép xem, lấy các đoạn liên quan nhất |
| 6 | | Sinh câu trả lời kèm trích dẫn nguồn |
| 7 | | Lưu câu hỏi và câu trả lời, tăng bộ đếm lượt gọi |
| 8 | | Hiển thị câu trả lời kèm liên kết tới tài liệu gốc |

**Luồng ngoại lệ**

| Mã | Điều kiện | Xử lý |
|---|---|---|
| E1 | Người dùng yêu cầu xem dữ liệu của người khác | Chức năng tra cứu vẫn chỉ trả dữ liệu trong phạm vi quyền của người hỏi. Trợ lý trả lời rằng không có quyền truy cập thông tin đó |
| E2 | Không tìm thấy căn cứ trong tài liệu | Trả lời là không tìm thấy thông tin. **Không suy đoán, không bịa** |
| E3 | Vượt hạn mức lượt gọi | Từ chối, hiển thị hạn mức và thông tin liên hệ quản trị doanh nghiệp |
| E4 | Khoá truy cập mô hình không hợp lệ | Báo lỗi cấu hình cho quản trị doanh nghiệp, không hiển thị chi tiết kỹ thuật cho người dùng thường |
| E5 | Dịch vụ mô hình ngôn ngữ không phản hồi | Báo tạm thời không khả dụng, **không** trừ hạn mức |

---

# 4. MÁY TRẠNG THÁI

## 4.1. Trạng thái tenant

```
        tạo mới
           │
           ▼
   ┌───────────────┐   bắt đầu khởi tạo   ┌────────────────┐
   │ CHỜ KHỞI TẠO  │─────────────────────>│ ĐANG KHỞI TẠO  │<────────────────┐
   └───────────────┘                      └───────┬────────┘                 │
                                    thành công    │    lỗi · khởi động lại   │
                                   ┌──────────────┘    └──────────┐          │ chạy lại
                                   ▼                              ▼          │
                        ┌─────────────────────┐            ┌──────────────┐  │
              ┌────────>│    ĐANG HOẠT ĐỘNG   │<───┐       │ KHỞI TẠO LỖI │──┘
              │         └──┬───────┬───────┬──┘    │       └──────────────┘
     mở khoá  │  tạm khoá  │       │       │quá hạn│ thanh toán gia hạn
              │            ▼       │       ▼       │
              │      ┌───────────┐ │ ┌───────────┐ │
              └──────┤ TẠM KHOÁ  │ │ │  HẾT HẠN  ├─┘
                     └─────┬─────┘ │ └─────┬─────┘
                  chấm dứt │       │       │
                           ▼       ▼       ▼
                         ┌───────────────────┐   sau 90 ngày, xác nhận 2 bước
                         │    ĐÃ CHẤM DỨT    │────────────────────> xoá CSDL
                         └───────────────────┘
```

| Trạng thái | Đăng nhập được? | Dữ liệu | Ghi chú |
|---|---|---|---|
| Chờ khởi tạo | Không | Chưa có | Vừa tạo, chưa chạy khởi tạo. Ngày hiệu lực ở tương lai **không** giữ tenant ở đây — xem UC-A02 A2 |
| Đang khởi tạo | Không | Đang tạo | Trạng thái tạm. Ứng dụng khởi động lại giữa chừng thì tác vụ lúc khởi động chuyển sang *khởi tạo lỗi* |
| Khởi tạo lỗi | Không | Có thể dở dang | System Admin chạy lại được |
| Đang hoạt động | Có *(từ ngày hiệu lực)* | Đầy đủ | Chấm dứt được thẳng, không bắt buộc tạm khoá trước |
| Tạm khoá | **Không** | **Giữ nguyên** | Vi phạm hợp đồng hoặc theo yêu cầu |
| Hết hạn | **Không** | **Giữ nguyên** | Tự chuyển khi quá ngày hết hạn |
| Đã chấm dứt | Không | Giữ tối thiểu 90 ngày | Không xoá tự động |

## 4.2. Trạng thái đơn

```
 ┌────────────┐           ┌─────────┐
 │ ĐÃ THU HỒI │           │  NHÁP   │
 └──┬─────▲───┘           └────┬────┘
    │     │ thu hồi            │ gửi đơn
    │     │ (chưa bước nào     ▼
    │     │  được xử lý) ┌─────────────┐
    │     └──────────────┤ CHỜ XỬ LÝ   │◀──── gửi lại ────┐
    │                    │             │                  │
    └─── sửa, gửi lại ──▶│             │                  │
                         └──────┬──────┘                  │
                                │                         │
      ┌───────────┬─────────────┼──────────────┬──────────┼────────┐
      │           │             │              │          │        │
 duyệt hết    từ chối      yêu cầu        đề nghị huỷ   quá 3 lần  │
 các bước                  hiệu chỉnh     được chấp     hiệu chỉnh │
      │           │             │          thuận        (BR-62)    │
      ▼           ▼             ▼             ▼            ▼       │
┌──────────┐┌──────────┐┌──────────────┐┌──────────┐┌──────────┐   │
│ ĐÃ DUYỆT ││BỊ TỪ CHỐI││CHỜ HIỆU CHỈNH││  ĐÃ HUỶ  ││BỊ TỪ CHỐI│   │
└──────────┘└──────────┘└──┬────────┬──┘└──────────┘└──────────┘   │
                           │        │                              │
                           └────────┼──────────────────────────────┘
                                    │ người gửi huỷ
                                    ▼
                              ┌──────────┐
                              │  ĐÃ HUỶ  │
                              └──────────┘
```

**Bảng chuyển trạng thái đầy đủ** — mọi chuyển tiếp đều phải có một dòng ở đây:

| Từ | Sự kiện | Sang | Căn cứ |
|---|---|---|---|
| Nháp | Người gửi bấm gửi, qua hết kiểm tra ràng buộc | Chờ xử lý | FR-44 |
| Chờ xử lý | Người gửi thu hồi **khi chưa bước nào được xử lý** | **Đã thu hồi** *(kèm bản ghi nhật ký `RECALL`; giữ mã đơn đã sinh; xoá các bước chưa xử lý — trong cùng giao dịch, **xoá trước** các đề nghị chuyển việc gắn với những bước đó; lịch sử đề nghị vẫn còn ở nhật ký phê duyệt)* | FR-47, BR-54, CH-17 |
| Đã thu hồi | Người gửi sửa rồi gửi lại, qua hết kiểm tra ràng buộc | Chờ xử lý *(sinh lại danh sách bước như khi gửi đơn nháp; giữ mã đơn đã sinh)* | FR-44, FR-45, CH-17 |
| Chờ xử lý | Bước cuối cùng còn lại của đơn được duyệt | Đã duyệt | FR-51 |
| Chờ xử lý | Một bước bị từ chối | Bị từ chối | FR-50, FR-51 |
| Chờ xử lý | Người xử lý yêu cầu hiệu chỉnh, `revision_count` ≤ 3 | Chờ hiệu chỉnh | FR-50, BR-62 |
| Chờ xử lý | Người xử lý yêu cầu hiệu chỉnh **lần thứ 4** | **Bị từ chối** *(tự động, lý do vượt số lần cho phép)* | **BR-62**, FR-53 kịch bản 3 |
| Chờ xử lý | Người gửi đề nghị huỷ **và** người đang giữ đơn chấp thuận | **Đã huỷ** | **FR-58**, BR-54 |
| Chờ xử lý | Người gửi đề nghị huỷ **và** người đang giữ đơn từ chối | Chờ xử lý *(không đổi)* | FR-58 kịch bản 3 |
| Chờ hiệu chỉnh | Người gửi sửa rồi gửi lại | Chờ xử lý *(quay về đúng bước đã yêu cầu)* | FR-53, BR-63 |
| Chờ hiệu chỉnh | Người gửi tự huỷ đơn *(nút ở SCR-55)* | Đã huỷ *(bước chưa xử lý → bỏ qua; NOTI-13 cho người đã yêu cầu hiệu chỉnh)* | UC-F08 A2, FR-53 |

| Trạng thái | Người gửi sửa được? | Hành động khả dụng |
|---|---|---|
| Nháp | Có | Sửa, gửi, xoá |
| Đã thu hồi | **Có** | Sửa, gửi lại. **Không xoá được** — đơn đã có nhật ký phê duyệt, và nhật ký chặn xoá đơn (`06` §4.3, NFR-38) |
| Chờ xử lý | Không | Người xử lý: duyệt / từ chối / yêu cầu hiệu chỉnh / chuyển tiếp. Người gửi: **thu hồi** nếu chưa bước nào được xử lý, hoặc **đề nghị huỷ** nếu đã có bước được xử lý (FR-58) |
| Chờ hiệu chỉnh | **Có** | Người gửi: sửa và gửi lại, hoặc huỷ |
| Đã duyệt | Không | Chỉ xem, tải về |
| Bị từ chối | Không | Chỉ xem. Muốn tiếp tục thì tạo đơn mới |
| Đã huỷ | Không | Chỉ xem |

> **Điều kiện kết thúc là duy nhất.** Đơn chuyển sang *đã duyệt* khi **không còn `ticket_steps` nào chưa xử lý** — không có cờ đánh dấu *bước cuối* trên `workflow_steps`. Vì danh sách bước được sinh riêng cho từng đơn theo điều kiện áp dụng (thuật toán §5.1), bước cuối cùng của mỗi đơn là khác nhau: đơn nghỉ 2 ngày kết thúc ở bước 1, đơn nghỉ 45 ngày kết thúc ở bước 3 *(`01-requirements.md` Phụ lục E.1, FR-51, NT-13)*. Rủi ro *đơn không sinh được bước nào* được chặn từ lúc xuất bản quy trình bằng **BR-87**.

## 4.3. Trạng thái bước thực thi

| Trạng thái | Ý nghĩa |
|---|---|
| Chờ tới lượt | Bước đã được sinh nhưng chưa tới lượt xử lý |
| Đang xử lý | Bước hiện tại, đã giao cho người xử lý |
| Hoàn tất | Người xử lý đã quyết |
| Đã chuyển tiếp | Người xử lý chuyển cho người khác, một bước mới được chèn sau bước này |
| Bỏ qua | Điều kiện không thoả mãn, hoặc đơn kết thúc sớm do bị từ chối |

## 4.4. Trạng thái mẫu đơn và quy trình

| Trạng thái | Người dùng chọn được? | Sửa được? |
|---|---|---|
| Nháp | Không | Có |
| Đã xuất bản | Có | Sửa sẽ sinh phiên bản mới (mẫu đơn) hoặc chỉ ảnh hưởng đơn mới (quy trình) |
| Lưu trữ | Không | Không. Giữ lại vì còn đơn tham chiếu |

## 4.5. Trạng thái hoá đơn

| Trạng thái | Ý nghĩa |
|---|---|
| Chờ thanh toán | Đã lập, đã gửi thư |
| Đang xử lý | Người dùng đã chuyển sang cổng thanh toán, chưa có kết quả. Quá thời hạn giao dịch mà không có kết quả → lần thanh toán kế tiếp chuyển *thất bại* rồi mở giao dịch mới |
| Đã thanh toán | Đã nhận kết quả hợp lệ, **hoặc System Admin đối soát tay** từ *chờ thanh toán*, *đang xử lý*, *thất bại* (SCR-18); đã gia hạn |
| Thất bại | Giao dịch không thành công, cho phép thanh toán lại |
| Đã huỷ | System Admin huỷ hoá đơn |

---

# 5. THUẬT TOÁN NGHIỆP VỤ

## 5.1. Sinh danh sách bước thực thi khi gửi đơn

**Đầu vào:** đơn, dữ liệu người dùng đã điền, quy trình được gán cho mẫu đơn
**Đầu ra:** danh sách bước thực thi đã lưu

```
function sinhDanhSachBuoc(ticket):
    workflow = ticket.formTemplate.workflow
    danhSachBuoc = []
    soThuTu = 0

    for buocDinhNghia in workflow.steps sắp xếp theo stepOrder:

        # Đánh giá điều kiện áp dụng
        if không thoaDieuKien(buocDinhNghia, ticket.fieldValues):
            continue                       # bỏ qua bước này

        soThuTu = soThuTu + 1
        buocThucThi = new TicketStep(
            ticket        = ticket,
            stepNo        = soThuTu,
            workflowStep  = buocDinhNghia,
            stepName      = buocDinhNghia.stepName,
            createdFrom   = RULE,
            status        = CHỜ_TỚI_LƯỢT
        )
        danhSachBuoc.add(buocThucThi)

    lưu danhSachBuoc
    return danhSachBuoc


function thoaDieuKien(buoc, duLieu):
    dieuKien = buoc.conditions sắp xếp theo orderIndex
    if dieuKien rỗng:
        return true                        # không có điều kiện thì luôn áp dụng

    ketQua = null
    for dk in dieuKien:
        giaTri = duLieu[dk.fieldKey]
        motVe  = soSanh(giaTri, dk.operator, dk.value, kieuTruong(dk.fieldKey))

        if ketQua == null:
            ketQua = motVe
        else if toanTuTruoc == VÀ:
            ketQua = ketQua AND motVe
        else:
            ketQua = ketQua OR motVe
        toanTuTruoc = dk.logicOperator

    return ketQua


function soSanh(giaTri, toanTu, nguong, kieu):
    # Ép kiểu theo kiểu trường trước khi so sánh
    switch kieu:
        SỐ:     a = parseDecimal(giaTri);  b = parseDecimal(nguong)
        NGÀY:   a = parseDate(giaTri);     b = parseDate(nguong)
        khác:   a = giaTri;                b = nguong

    switch toanTu:
        BẰNG:        return a == b
        KHÁC:        return a != b
        LỚN_HƠN:     return a > b
        LỚN_BẰNG:    return a >= b
        NHỎ_HƠN:     return a < b
        NHỎ_BẰNG:    return a <= b
        CHỨA:        return a.contains(b)
        THUỘC:       return b.split(",").contains(a)
```

> **Ghi chú thiết kế:** vì danh sách bước được sinh **một lần lúc gửi** và lưu thành bản ghi riêng, việc sửa quy trình sau đó không ảnh hưởng tới đơn đang chạy. Đây là lý do quy trình **không cần cơ chế đánh phiên bản**, khác với mẫu đơn.

## 5.2. Giải người xử lý của một bước

**Đầu vào:** bước thực thi, đơn
**Đầu ra:** danh sách ứng viên

```
function giaiUngVien(buoc, ticket):
    dinhNghia = buoc.workflowStep
    nguoiGui  = ticket.creator

    # Bước do chuyển tiếp thủ công tạo ra: người nhận đã được chỉ định
    if buoc.createdFrom == MANUAL_FORWARD:
        return [buoc.assigneeUser]

    switch dinhNghia.approverType:

        THEO_CÂY_TỔ_CHỨC:
            donVi = nguoiGui.department
            while donVi != null:
                truongDonVi = donVi.manager
                if truongDonVi != null
                   AND truongDonVi != nguoiGui              # bỏ qua chính mình
                   AND truongDonVi chưa xử lý ticket này:   # tránh duyệt hai lần
                    return [truongDonVi]
                donVi = donVi.parent                        # leo lên cấp trên
            return []                                       # tới gốc vẫn không thấy

        THEO_CẤP_BẬC:
            return tất cả user có position.rankLevel <= dinhNghia.approverRankLevel

        CHỈ_ĐỊNH_CỐ_ĐỊNH:
            return [dinhNghia.approverUser]

        THEO_VAI_TRÒ:
            return tất cả user được gán role = dinhNghia.approverRole

        THEO_PHÒNG_BAN:                                     # dùng cho bước thực hiện
            return tất cả user thuộc dinhNghia.handlingDepartment


function chonNguoiXuLy(buoc, ticket):
    # ---- Giai đoạn 1: giải nhóm ứng viên (FR-39 chiều 1) ----
    ungVien = giaiUngVien(buoc, ticket)

    # ---- Giai đoạn 2: THAY THẾ người đang uỷ quyền đi vắng ----
    # Phải chạy TRƯỚC giai đoạn 3. Nếu lọc trước thì một bước chỉ có
    # đúng một ứng viên đang đi vắng sẽ ra nhóm rỗng và rơi vào duPhong(),
    # khiến uỷ quyền không bao giờ có hiệu lực — BR-44, BR-57, NT-17.
    ungVien = ungVien.map(u -> apUyQuyen(u))                # thuật toán 5.4
    ungVien = ungVien.loạiTrùng()                           # hai người cùng uỷ quyền cho một người

    # ---- Giai đoạn 3: LOẠI TRỪ người không hợp lệ — BR-44 ----
    # Chạy SAU giai đoạn 2, nếu không thì người được uỷ quyền có thể
    # chính là người gửi đơn và người gửi sẽ tự duyệt đơn của mình.
    ungVien = ungVien.lọc(u ->
        u.status == ĐANG_HOẠT_ĐỘNG
        AND u.deletedAt == null
        AND u != ticket.creator
        AND u chưa xử lý ticket này                         # chống đùn đẩy vòng tròn
    )

    if ungVien rỗng:
        return duPhong(buoc)                                # E4 của UC-F02

    if ungVien.size == 1:
        return ungVien[0]                                   # BR-43: không gọi luật chọn

    # ---- Giai đoạn 4: áp luật chọn (FR-39 chiều 2) ----
    return apDungLuatChon(buoc, ungVien)                    # thuật toán 5.3


function duPhong(buoc):
    if buoc.workflowStep.fallbackUser != null:
        return buoc.workflowStep.fallbackUser
    ghiCanhBaoCauHinh(buoc)            # NOTI-12 CONFIG_WARNING tới Tenant Admin (BR-46)
    return quanTriDoanhNghiep()
```

> **Bốn giai đoạn này phải chạy đúng thứ tự** — đây là điểm dễ cài sai nhất của toàn hệ thống, và là nội dung của **BR-44**. Hai chỗ nghịch với trực giác:
>
> - **Thay thế trước, loại trừ sau.** Người đang uỷ quyền đi vắng **không bị loại** mà **bị thay**. Loại trước thì bước *một người cụ thể* hoặc *theo cây tổ chức* — vốn luôn giải ra đúng một người — sẽ ra nhóm rỗng ngay khi người đó đi vắng, và đơn rơi về Tenant Admin thay vì về người được uỷ quyền.
> - **Vẫn phải lọc sau khi thay.** Nếu A uỷ quyền cho chính người gửi đơn, giai đoạn 3 sẽ loại người gửi ra và bước rơi tiếp về `duPhong()`. Người gửi không bao giờ tự xử lý đơn của mình (FR-46 kịch bản 5).

## 5.3. Áp dụng luật chọn *(FR-39 chiều 2)*

> Chỉ được gọi khi bước giải ra **nhiều hơn một** ứng viên, và chỉ chọn **trong nhóm ứng viên đó** (BR-43, BR-86).
>
> Luật chọn khai **ở mức bước, và chỉ ở mức bước**. Không có luật mặc định toàn cục, cũng **không có luật mặc định theo đơn vị** — FR-39 chặn xuất bản quy trình cho tới khi Tenant Admin khai xong cho từng bước có thể giải ra nhiều người.

```
function apDungLuatChon(buoc, ungVien):
    dinhNghia = buoc.workflowStep

    switch dinhNghia.assignmentRuleType:

        GIAO_TAY:                        # MANUAL
            # Không tự giao. Trưởng đơn vị nhìn nhóm ứng viên rồi phân công tay.
            buoc.candidatePool = ungVien
            buoc.assignee      = null
            return null

        CHIA_ĐỀU:                        # Round-Robin
            # Khoá dòng workflow_steps để hai đơn gửi cùng lúc không rơi vào một người
            khoa      = khoaVaDoc(dinhNghia)     # SELECT ... FOR UPDATE
            danhSach  = ungVien sắp xếp theo id
            viTri     = danhSach.indexOf(khoa.lastAssignedUser)
            nguoiChon = danhSach[(viTri + 1) % danhSach.size]
            khoa.lastAssignedUser = nguoiChon
            lưu khoa
            return nguoiChon

        CÂN_TẢI:                         # Load-Balancing
            for u in ungVien:
                u.soViecTonDong = đếm TicketStep
                                  where assignee = u
                                  and status in [CHỜ_TỚI_LƯỢT, ĐANG_XỬ_LÝ]
            # Ít việc nhất; hoà thì ưu tiên người lâu chưa được giao nhất.
            # lanGiaoGanNhat = MAX(ticket_steps.started_at) của u — SUY RA, không lưu cột (06 §1.1)
            return ungVien.min(theo soViecTonDong, rồi theo lanGiaoGanNhat)

        HÀNG_ĐỢI_CHUNG:
            # Không giao cho ai cụ thể. Mọi ứng viên đều thấy và tự nhận.
            buoc.candidatePool = ungVien
            buoc.assignee      = null
            return null

        khác:
            return ungVien[0]
```

**Bảng đối chiếu hai chiều với loại đơn** — dùng để *gợi ý* khi cấu hình, không phải ràng buộc:

| Loại mẫu đơn | Chiều 1 nên dùng | Chiều 2 nên dùng | Vì sao |
|---|---|---|---|
| Đơn phê duyệt (nghỉ phép, tạm ứng, công tác) | Theo cây tổ chức · theo cấp bậc · một người cụ thể | Thường **không cần** — hai trong ba cách trên giải ra đúng một người | Người duyệt phải là người có quan hệ quản lý hoặc thẩm quyền với người gửi |
| Yêu cầu dịch vụ (hỗ trợ kỹ thuật, cấp thiết bị, văn phòng phẩm) | Theo bộ phận · theo vai trò | Chia đều · cân tải · hàng đợi chung | Bất kỳ ai trong bộ phận phụ trách đều xử lý được |
| Việc cần người quản lý cân nhắc từng trường hợp | Theo bộ phận | Giao tay | Hệ thống chỉ liệt kê ứng viên, quyết định thuộc về con người |

> Hệ thống **không ép và không tự gán** luật chọn ở bất kỳ cấp nào. Việc phân loại mẫu đơn thành *đơn phê duyệt* hay *yêu cầu dịch vụ* chỉ dùng để **gợi ý** tổ hợp phù hợp khi cấu hình, giúp giảm sai sót.

## 5.4. Áp dụng uỷ quyền

```
function apUyQuyen(nguoiDuocGiao):
    uyQuyen = tìm ApprovalDelegation
              where fromUser  = nguoiDuocGiao
              and   isActive  = true
              and   hôm nay nằm trong [fromDate, toDate]

    if uyQuyen == null:
        return nguoiDuocGiao

    nguoiThay = uyQuyen.toUser
    if nguoiThay.status != ĐANG_HOẠT_ĐỘNG:
        return nguoiDuocGiao          # người thay không dùng được thì giữ nguyên

    ghiNhan(buoc.delegatedFrom = nguoiDuocGiao)
    return nguoiThay
```

**Quy tắc bổ sung:**
- Uỷ quyền chỉ áp dụng cho các bước **được giao mới**, không tác động tới bước đã giao trước đó.
- Không truy đuổi nhiều tầng: nếu người được uỷ quyền cũng đang uỷ quyền cho người thứ ba, hệ thống **dừng ở tầng một** để tránh vòng lặp.
- Nhật ký ghi cả hai tên: người thực hiện và người được thay mặt.

## 5.5. Tính lại các bước sau khi hiệu chỉnh

```
function tinhLaiBuocSauHieuChinh(ticket):
    buocDaXuLy    = ticket.steps.lọc(s -> s.status in [HOÀN_TẤT, ĐÃ_CHUYỂN_TIẾP])
    buocHienTai   = ticket.currentStep
    workflow      = ticket.formTemplate.workflow

    # Xoá các bước chưa xử lý sinh từ quy trình.
    # GIỮ LẠI các bước do chuyển tiếp thủ công — đó là quyết định của con người.
    xoá ticket.steps.lọc(s -> s.status == CHỜ_TỚI_LƯỢT
                          and s.createdFrom == RULE)

    # Sinh lại phần còn lại theo dữ liệu mới.
    # Mốc là stepOrder của bước sinh từ quy trình (RULE) gần nhất ở hoặc trước bước hiện tại:
    # bước hiện tại có thể sinh từ chuyển tiếp (MANUAL_FORWARD), khi đó workflowStep rỗng.
    buocMoc = ticket.steps.lọc(s -> s.createdFrom == RULE and s.stepNo <= buocHienTai.stepNo)
                          .maxTheo(stepNo)
    moc     = buocMoc.workflowStep.stepOrder if buocMoc != rỗng else 0
    soThuTu = buocHienTai.stepNo
    for buocDinhNghia in workflow.steps where stepOrder > moc:
        if thoaDieuKien(buocDinhNghia, ticket.fieldValues):
            soThuTu = soThuTu + 1
            tạo TicketStep mới với status = CHỜ_TỚI_LƯỢT

    ticket.submissionRound = ticket.submissionRound + 1
    ticket.status          = CHỜ_XỬ_LÝ
    # Bước hiện tại KHÔNG đổi — đơn quay lại đúng người đã yêu cầu hiệu chỉnh
```

## 5.6. Sinh mã đơn không trùng

```
function sinhMaDon(formTemplate):
    kyHieu = yyyyMM hiện tại
    khoa   = formTemplate.formCode + "-" + kyHieu

    # Khoá bi quan để hai yêu cầu đồng thời không lấy cùng một số
    bảnGhi = SELECT * FROM code_sequences WHERE seq_key = khoa FOR UPDATE
    if bảnGhi == null:
        bảnGhi = INSERT code_sequences(seq_key = khoa, last_number = 0)

    bảnGhi.lastNumber = bảnGhi.lastNumber + 1
    lưu bảnGhi

    return khoa + "-" + định dạng 4 chữ số(bảnGhi.lastNumber)
    # Ví dụ: NGHIPHEP-202609-0042
```

Bảng bộ đếm là **`code_sequences`** (`06` §3.3.24). Ràng buộc `last_number ≤ 9999` ở chính cơ sở dữ liệu: tháng nào một mẫu đơn vượt 9999 đơn thì báo lỗi, không sinh mã sai định dạng của BR-49.

## 5.7. Kiểm tra hạn mức gói dịch vụ

```
function kiemTraHanMuc(loaiHanMuc, soLuongThem = 1):
    tenant  = Master.tenants.find(TenantContext.get())
    goi     = tenant.package
    hienTai = dem(loaiHanMuc)

    switch loaiHanMuc:
        SỐ_NGƯỜI_DÙNG:    hanMuc = goi.maxUsers
        SỐ_PHÒNG_BAN:     hanMuc = goi.maxDepartments
        DUNG_LƯỢNG:       hanMuc = goi.storageLimitGb * 1024   # rỗng giữ nguyên rỗng
        SỐ_MẪU_ĐƠN:       hanMuc = goi.maxFormTemplates
        SỐ_ĐƠN_THÁNG:     hanMuc = goi.maxTicketsPerMonth
        SỐ_LƯỢT_AI:       hanMuc = goi.maxAiCallsPerMonth

    if hanMuc == null:
        return                            # rỗng = không giới hạn (06 §3.2.2, BR-84)

    if hienTai + soLuongThem > hanMuc:
        throw LoiVuotHanMuc(loaiHanMuc, hienTai, hanMuc)


function kiemTraModule(maModule):
    goi = tenant.package
    if not goi.features[maModule]:
        throw LoiKhongCoQuyenModule(maModule)
```

Kết quả đếm được ghi vào bảng số liệu sử dụng theo tháng để phục vụ UC-A06 mà không phải đếm lại mỗi lần xem.

## 5.8. Sinh thông báo cho sự kiện phát sinh ở phạm vi nền tảng

**Bài toán.** Hoá đơn nằm ở **Master DB** — nhà vận hành nền tảng sở hữu. Thông báo trong ứng dụng nằm ở **Tenant DB**. `BR-68` bắt buộc mọi thông báo đều phải có bản trong ứng dụng, nên không thể chỉ gửi thư. Nhưng nếu để System Admin ghi thẳng vào Tenant DB thì một nghiệp vụ thường nhật sẽ mở đường ghi xuyên hai vùng dữ liệu.

**Cách giải — tenant tự kéo** *(BR-88, CH-23)*. Không ai ghi từ ngoài vào. Chính **phiên làm việc của tenant** — vốn đã ở trong phạm vi tenant và đã kết nối đúng vùng dữ liệu — tự đi tra Master DB rồi ghi thông báo vào vùng dữ liệu của mình.

```
# Chạy một lần cho mỗi mã thông báo, ngay sau khi TenantFilter xác lập ngữ cảnh.
# Máy chủ không giữ phiên: "một lần" = đệm Caffeine theo khoá (tenant, sub, iat);
# chạy lặp cũng vô hại vì có chống trùng (04 §4.3)
function dongBoThongBaoNenTang(nguoiDung):
    if không phải quản trị doanh nghiệp(nguoiDung):
        return                                   # chỉ Tenant Admin quan tâm hoá đơn

    maTenant = TenantContext.get()

    # Đọc từ Master — CHỈ ĐỌC, và chỉ đúng tenant của mình
    hoaDonMoi = Master.invoices
                .where(tenantCode = maTenant)
                .where(status in [PENDING, FAILED])

    # Số hoá đơn đã sinh thông báo, đọc từ chính Tenant DB
    daBao = Tenant.notifications
            .where(type = INVOICE_CREATED)
            .map(n -> n.refCode)

    for hd in hoaDonMoi where hd.invoiceNo not in daBao:
        Tenant.notifications.insert(
            userId  = nguoiDung.id,
            type    = INVOICE_CREATED,
            refCode = hd.invoiceNo,               # chuỗi, KHÔNG phải khoá ngoại
            title   = "Hoá đơn " + hd.invoiceNo,
            link    = "/hoa-don/" + hd.invoiceNo
        )
```

**Ba điều bảo đảm:**

| Điều | Vì sao đạt |
|---|---|
| Không có đường ghi từ phạm vi nền tảng vào vùng dữ liệu tenant | Lệnh `insert` chạy trong phiên của tenant, dưới `TenantContext` của chính tenant đó |
| Không truy cập chéo tenant | Câu truy vấn Master lọc cứng theo `maTenant` lấy từ mã thông báo, không lấy từ tham số người dùng gửi lên (BR-16, NFR-11) |
| Không sinh trùng | Đối chiếu `refCode` với số hoá đơn; chạy lại bao nhiêu lần cũng cho cùng kết quả |

**Đánh đổi đã chấp nhận:** thông báo xuất hiện ở **lần truy cập kế tiếp** chứ không tức thì. Chấp nhận được vì Tenant Admin phải đăng nhập mới xem được thông báo. Thư điện tử vẫn gửi ngay lúc lập hoá đơn nên không ai bị chậm tin.

> **Cùng một lối nghĩ với `BR-85`**, vốn đã quy định tenant hết hạn **tự chuyển trạng thái khi có người thuộc tenant đó truy cập**, cố ý không phụ thuộc tác vụ nền. Đây là lần thứ hai tài liệu dùng khuôn *"tenant tự kéo thay vì nền tảng tự đẩy"*, và là khuôn nên dùng cho mọi sự kiện xuyên hai vùng dữ liệu về sau.

---

# 6. ĐẶC TẢ CƠ SỞ DỮ LIỆU

Mô hình dữ liệu gồm **41 bảng** — Master DB 10, Tenant DB 31. Đặc tả đầy đủ từng bảng *(cột, kiểu, ràng buộc, khoá ngoại, chỉ mục, script tạo bảng)* nằm ở `06-database-design.md`; mục này liệt kê các thực thể và vai trò của chúng để Phần I và Phần II dẫn chiếu.

## 6.1. Quy ước chung

Quy ước đầy đủ ở `06` §3.1. Ba quy ước cần nhớ khi đọc Phần II:

- Tên bảng `snake_case` **số nhiều** (`ticket_steps`); tên cột và khoá ngoại số ít (`ticket_id`).
- Kiểu liệt kê lưu dạng chuỗi, đọc được trực tiếp trong cơ sở dữ liệu; danh mục giá trị ở §9.1.
- **Chỉ `users` xoá mềm** bằng cột `deleted_at`; bảng khác dùng trạng thái (`ARCHIVED`, `INACTIVE`, `TERMINATED`) hoặc khoá ngoại `RESTRICT`.

## 6.2. Master DB — 10 bảng

| Bảng | Vai trò | Đặc tả |
|---|---|---|
| `system_admins` | Tài khoản quản trị nền tảng (System Admin). Không đi qua RBAC của tenant | `06` §3.2.1 |
| `service_packages` | Gói dịch vụ và 6 hạn mức có thực thi (FR-01, FR-74, BR-84) | `06` §3.2.2 |
| `tenants` | Doanh nghiệp thuê và thông số định tuyến tới CSDL riêng — **bảng được tra ở mọi yêu cầu** | `06` §3.2.3 |
| `tenant_subscriptions` | Hợp đồng theo kỳ (FR-04) | `06` §3.2.4 |
| `invoices` | Hoá đơn kỳ hợp đồng (FR-05) | `06` §3.2.5 |
| `payment_transactions` | Giao dịch qua cổng thanh toán (FR-06) | `06` §3.2.6 |
| `tenant_usages` | Ảnh chụp mức sử dụng theo tháng (FR-07, §5.7) | `06` §3.2.7 |
| `system_audit_logs` | Nhật ký thao tác cấp nền tảng — **chỉ ghi thêm** (FR-10, BR-52, NFR-17) | `06` §3.2.8 |
| `tenant_schema_upgrades` | Kết quả **từng tenant trong từng lần** nâng cấp cấu trúc (FR-08, BR-06, SCR-22) | `06` §3.2.9 |
| `tenant_backups` | Bản ghi sao lưu theo tenant (FR-09, NFR-41, SCR-23) | `06` §3.2.10 |

## 6.3. Tenant DB — 31 bảng

**Không bảng nào có cột `tenant_id`** — bản thân cơ sở dữ liệu đã là ranh giới cô lập.

| Bảng | Nhóm | Vai trò | Đặc tả |
|---|---|---|---|
| `org_levels` | Tổ chức và phân quyền | Định nghĩa cấp tổ chức, tối đa 5 (FR-19) | `06` §3.3.1 |
| `departments` | Tổ chức và phân quyền | Cây đơn vị tự tham chiếu (FR-20) | `06` §3.3.2 |
| `positions` | Tổ chức và phân quyền | Chức danh có thứ bậc (FR-21) | `06` §3.3.3 |
| `users` | Tổ chức và phân quyền | Tài khoản kiêm hồ sơ nhân viên. **Không có cột vai trò** | `06` §3.3.4 |
| `roles` | Tổ chức và phân quyền | Vai trò do tenant tự tạo (FR-22) | `06` §3.3.5 |
| `permissions` | Tổ chức và phân quyền | Danh mục **38 quyền cố định**, nạp khi khởi tạo tenant (RB-11, BR-27) | `06` §3.3.6 |
| `role_permissions` | Tổ chức và phân quyền | Bảng nối vai trò – quyền (n–n) | `06` §3.3.7 |
| `user_roles` | Tổ chức và phân quyền | Bảng nối người dùng – vai trò (n–n) | `06` §3.3.8 |
| `position_roles` | Tổ chức và phân quyền | Vai trò gán mặc định theo chức danh | `06` §3.3.9 |
| `tenant_settings` | Tổ chức và phân quyền | Cấu hình do Tenant Admin tự quản — **đúng một dòng** (CH-15, FR-27, FR-70) | `06` §3.3.10 |
| `form_categories` | Mẫu đơn | Lĩnh vực mẫu đơn (FR-29) | `06` §3.3.11 |
| `form_templates` | Mẫu đơn | Mẫu đơn — **mỗi phiên bản là một bản ghi** (FR-30, FR-34, FR-35) | `06` §3.3.15 |
| `form_fields` | Mẫu đơn | Trường của một phiên bản mẫu đơn (FR-31) | `06` §3.3.16 |
| `validation_rules` | Mẫu đơn | Ràng buộc của trường — **1–1** với `form_fields` (FR-32) | `06` §3.3.17 |
| `workflows` | Quy trình | Định nghĩa quy trình — **không đánh phiên bản** (FR-36) | `06` §3.3.12 |
| `workflow_steps` | Quy trình | Bước **định nghĩa**, nối tiếp theo `step_order`; phân công hai chiều (FR-37, FR-39) | `06` §3.3.13 |
| `workflow_step_conditions` | Quy trình | Điều kiện áp dụng bước, **có cấu trúc** — không chuỗi biểu thức tự do (FR-38) | `06` §3.3.14 |
| `tickets` | Đơn từ | Đơn từ (FR-43 → FR-58) | `06` §3.3.18 |
| `ticket_steps` | Đơn từ | Bước **thể hiện** của từng đơn — sinh sẵn khi gửi (FR-45) | `06` §3.3.19 |
| `ticket_field_values` | Đơn từ | Giá trị người dùng điền (dạng EAV có kiểm soát) | `06` §3.3.20 |
| `ticket_approval_logs` | Đơn từ | Nhật ký phê duyệt — **chỉ ghi thêm, giữ vĩnh viễn** (FR-49, NFR-17, NFR-38) | `06` §3.3.21 |
| `ticket_attachments` | Đơn từ | Tệp đính kèm — tải xuống **qua API có kiểm quyền** (FR-57, ADR-16) | `06` §3.3.22 |
| `approval_delegations` | Đơn từ | Uỷ quyền phê duyệt theo khoảng ngày (FR-56) | `06` §3.3.23 |
| `notifications` | Đơn từ | Thông báo trong ứng dụng; cờ gửi lại thư (FR-59, FR-60) | `06` §3.3.27 |
| `tenant_audit_logs` | Đơn từ | Nhật ký hoạt động trong tenant — **chỉ ghi thêm** (FR-77, NFR-17) | `06` §3.3.28 |
| `code_sequences` | Đơn từ | Bộ đếm sinh mã đơn — **khoá bi quan** (FR-44, BR-49, §5.6) | `06` §3.3.24 |
| `ticket_transfer_requests` | Đơn từ | Đề nghị chuyển việc — trưởng đơn vị quyết (FR-55, UC-F10) | `06` §3.3.25 |
| `ticket_cancel_requests` | Đơn từ | Đề nghị huỷ đơn đang xử lý — người giữ đơn quyết (FR-58, BR-54, CH-05) | `06` §3.3.26 |
| `knowledge_documents` | Trợ lý ảo | Tài liệu tri thức (FR-68, FR-69) | `06` §3.3.29 |
| `chat_sessions` | Trợ lý ảo | Phiên hỏi đáp (FR-71) | `06` §3.3.30 |
| `chat_messages` | Trợ lý ảo | Tin nhắn trong phiên (FR-71, FR-72, FR-73) | `06` §3.3.31 |

## 6.4. Khoá ngoại và hành vi khi xoá

74 quan hệ khoá ngoại — 13 ở Master DB, 61 ở Tenant DB — cùng hành vi khi xoá và lý do: `06` §4.

## 6.5. Chỉ mục

Chỉ mục khai báo, truy vấn mà mỗi chỉ mục phục vụ và kết quả kiểm chứng bằng `EXPLAIN`: `06` §6.

---

# 7. ĐẶC TẢ GIAO DIỆN LẬP TRÌNH

Quy ước chung, danh mục 244 điểm cuối, đặc tả chi tiết theo module và truy vết FR ↔ điểm cuối nằm ở `07-api-specification.md`.

---

# 8. BẢNG TRUY VẾT THIẾT KẾ

## 8.1. Truy vết use case — thực thể — màn hình

> Cột **Màn hình** dùng mã `SCR-xx` của Phần II. Ma trận truy vết đầy đủ theo chiều FR ↔ màn hình nằm ở **mục 17**.

| Use case | Thực thể chính | Màn hình |
|---|---|---|
| UC-A01 | `service_packages` | SCR-11, SCR-12 |
| UC-A02 | `tenants`, `tenant_subscriptions`, toàn bộ bảng Tenant DB | SCR-14, SCR-15 |
| UC-A03 | `tenants` | SCR-13, SCR-15 |
| UC-A04 | `tenant_subscriptions`, `tenants` | SCR-16 |
| UC-A05 | `invoices`, `payment_transactions`, `tenants` | SCR-17, SCR-18, SCR-19, SCR-20 |
| UC-A06 | `tenant_usages` | SCR-21 |
| UC-A07 | `tenants.schema_version`, `tenant_schema_upgrades` | SCR-22 |
| UC-A08 | `tenant_backups` *(bản sao lưu là thao tác mức cơ sở dữ liệu; bảng lưu lịch sử và thông tin tệp)* | SCR-23 |
| UC-A09 | `system_audit_logs` | SCR-24 |
| UC-A10 | `system_admins` | SCR-25 |
| UC-B01, UC-B02 | `system_admins`, `users`, `user_roles`, `role_permissions` | SCR-01, SCR-02 |
| UC-B03, UC-B04 | `users`, `system_admins` | SCR-08, SCR-05 |
| UC-B05 | `users.reset_token_hash`, `system_admins.reset_token_hash` | SCR-03, SCR-04 |
| UC-B06 | `users` | SCR-06 |
| UC-C01 | `org_levels` | SCR-30 |
| UC-C02, UC-C08 | `departments` | SCR-31 |
| UC-C03 | `positions` | SCR-32 |
| UC-C04 | `roles`, `permissions`, `role_permissions` | SCR-33, SCR-34 |
| UC-C05, UC-C06, UC-C07 | `users`, `user_roles`, `position_roles` | SCR-35, SCR-36 |
| UC-C09 | `tenant_settings.logo_url`, `tenant_settings.primary_color` | SCR-37 |
| UC-D01 | `form_categories` | SCR-39 |
| UC-D02 … UC-D06 | `form_templates`, `form_fields`, `validation_rules` | SCR-40, SCR-41, SCR-42, SCR-43, SCR-44 |
| UC-E01 … UC-E03 | `workflows`, `workflow_steps`, `workflow_step_conditions` | SCR-45, SCR-46, SCR-47, SCR-48 |
| UC-E04 | `workflow_steps` *(cột `assignment_rule_type`, `last_assigned_user_id`)* | SCR-47 |
| UC-E05 | `form_templates.workflow_id` | SCR-41 |
| UC-E06 | `workflow_steps` (chỉ đọc) | SCR-49 |
| UC-F01, UC-F02 | `tickets`, `ticket_field_values`, `ticket_steps`, `ticket_approval_logs`, `code_sequences` | SCR-51, SCR-52 |
| UC-F03 | `tickets`, `ticket_approval_logs`, `ticket_cancel_requests` | SCR-54-M6, SCR-54-M7, SCR-56 |
| UC-F04, UC-F05 | `tickets`, `ticket_steps`, `ticket_approval_logs` | SCR-53, SCR-54 |
| UC-F06, UC-F07 | `tickets`, `ticket_steps`, `ticket_approval_logs` | SCR-54-M1 → M4 |
| UC-F08 | `tickets`, `ticket_steps`, `ticket_field_values` | SCR-55 |
| UC-F09, UC-F10 | `ticket_steps`, `ticket_approval_logs`, `ticket_transfer_requests` | SCR-54-M5, SCR-54-M8, SCR-56 |
| UC-F11 | `approval_delegations` | SCR-57 |
| UC-F12 | `ticket_attachments` | SCR-52, SCR-54 |
| UC-G01, UC-G03 | `notifications` | SCR-07, SCR-29, SCR-53 |
| UC-G02 | — *(không có thực thể riêng — thư là kênh đi ra ngoài; cờ gửi lại nằm trên `notifications` của UC-G01)* | — *(không có màn hình — người dùng đọc thư ở hộp thư của mình; mọi sự kiện đều có bản trong ứng dụng theo BR-68)* |
| UC-H01 | `tickets`, `ticket_steps`, `tenants`, `invoices` | SCR-10, SCR-29 |
| UC-H02 … UC-H06 | `tickets`, `ticket_steps`, `invoices`, `tenants` | SCR-26, SCR-27, SCR-59, SCR-60 |
| UC-I01, UC-I02, UC-I03 | `knowledge_documents`, `tenant_settings.llm_api_key_encrypted` | SCR-61, SCR-62, SCR-63 |
| UC-I04, UC-I05 | `chat_sessions`, `chat_messages` | SCR-64 |

## 8.2. Truy vết yêu cầu phi chức năng — thiết kế

| Yêu cầu | Thiết kế đáp ứng |
|---|---|
| NFR-10 Cô lập tuyệt đối | Mục 2.2 — định tuyến nguồn dữ liệu; không có cột phân biệt tenant trong Tenant DB |
| NFR-11 Mã tenant từ máy chủ | Mục 2.2.4 — chỉ nhóm trước đăng nhập đọc mã tenant từ đường dẫn |
| NFR-15 Mã hoá khi lưu | `tenants.db_password_encrypted` *(Master)*, `tenant_settings.llm_api_key_encrypted` *(Tenant)* |
| NFR-14 Kiểm tra quyền ở máy chủ | Chú thích kiểm tra quyền tại tầng điều khiển (`04` §4.1, `03` `ADR-19`) |
| NFR-13 Kiểm chứng cô lập | Điểm cuối `/api/t/system/isolation-check` |
| NFR-05 Giới hạn kết nối | Mục 2.2.3 — kích thước bể kết nối bằng 3 |
| NFR-06 Giải phóng kết nối | Mục 2.2.3 — tác vụ nền thu hồi bể nhàn rỗi |
| NFR-34 Quản lý phiên bản cấu trúc | Mục 2.3 — hai nhánh migration |
| NFR-24 Cô lập sự cố theo tenant | UC-A07 — nâng cấp từng tenant độc lập, lỗi không lan (BR-06) |
| NFR-49 Thêm luật chọn | Mục 5.3 — mỗi luật là một nhánh độc lập |
| NFR-50 Đổi cách định tuyến | Mục 2.2.1 — bộ xác định tenant theo thứ tự ưu tiên |

## 8.3. Truy vết quy tắc nghiệp vụ — nơi thực thi

| Quy tắc | Nơi thực thi |
|---|---|
| BR-01 Mã tenant không đổi | Tầng nghiệp vụ, chặn cập nhật khi trạng thái khác chờ khởi tạo |
| BR-05 Khởi tạo có thể chạy lại | Máy trạng thái tenant, mục 4.1 |
| BR-16 Tin mã thông báo, không tin URL | `TenantFilter`, mục 2.2.2 |
| BR-19 Chống vòng lặp cây | Kiểm tra khi lưu đơn vị, duyệt ngược lên gốc |
| BR-29 Không tự gỡ quyền mình | Tầng nghiệp vụ quản lý vai trò |
| BR-31 Đơn cũ giữ cấu trúc cũ | `tickets.form_id` trỏ bản ghi phiên bản |
| BR-43 Chỉ gọi luật khi nhiều ứng viên | Thuật toán 5.2 |
| BR-86 Luật chỉ chạy trong nhóm ứng viên | Thuật toán 5.3 |
| BR-39 Sửa quy trình không ảnh hưởng đơn đang chạy | Thuật toán 5.1 — sinh bản sao bước lúc gửi |
| BR-63 Quay lại đúng bước | Thuật toán 5.5 — không đổi bước hiện tại |
| BR-59 Chống đùn đẩy vòng tròn | UC-F07 luồng ngoại lệ E1 |
| BR-56 Một người xử lý là đủ | Khoá lạc quan trên `tickets.version`, UC-F06 ngoại lệ E3 |
| BR-52 Nhật ký chỉ ghi thêm | Không cung cấp điểm cuối sửa hay xoá nhật ký |
| BR-75 Danh tính từ máy chủ | UC-I04 bước 2 |
| BR-76 Kiểm tra hai lớp | UC-I04 bước 4 |

---

# 9. PHỤ LỤC KỸ THUẬT

## 9.1. Tổng hợp kiểu liệt kê

```
// MASTER DATABASE
AdminStatus        { ACTIVE, INACTIVE }
TenantStatus       { PENDING, PROVISIONING, PROVISION_FAILED, ACTIVE,
                     SUSPENDED, EXPIRED, TERMINATED }
SubscriptionStatus { PENDING, ACTIVE, EXPIRED, CANCELLED }
InvoiceStatus      { PENDING, PROCESSING, PAID, FAILED, CANCELLED }
PaymentStatus      { INITIATED, SUCCESS, FAILED, SUSPICIOUS }
UpgradeStatus      { RUNNING, SUCCESS, FAILED }
BackupType         { SCHEDULED, MANUAL, PRE_RESTORE }
BackupStatus       { RUNNING, SUCCESS, FAILED, PURGED }

// NGƯỜI DÙNG VÀ TỔ CHỨC
UserStatus         { ACTIVE, INACTIVE, LOCKED }
Gender             { MALE, FEMALE, OTHER }

// MẪU ĐƠN
FormType           { APPROVAL, SERVICE }
FormStatus         { DRAFT, PUBLISHED, ARCHIVED }
ArchiveReason      { WITHDRAWN, SUPERSEDED }
FieldType          { TEXT, TEXTAREA, NUMBER, DATE, SELECT, CHECKBOX, FILE }

// QUY TRÌNH
WorkflowStatus     { DRAFT, PUBLISHED, ARCHIVED }
StepType           { APPROVAL, TASK }
// FR-39 chieu 1 - cach xac dinh NHOM UNG VIEN (5 gia tri)
ApproverType       { DEPARTMENT_MANAGER, RANK_THRESHOLD, SPECIFIC_USER,
                     SPECIFIC_ROLE, DEPARTMENT_POOL }
// FR-39 chieu 2 - luat CHON trong nhom, chi chay khi nhom > 1 nguoi
AssignmentRuleType { MANUAL, ROUND_ROBIN, LOAD_BALANCING, QUEUE }
ConditionOperator  { EQ, NE, GT, GTE, LT, LTE, CONTAINS, IN }
LogicOperator      { AND, OR }

// ĐƠN TỪ
TicketStatus       { DRAFT, PENDING, REVISION_REQUESTED, APPROVED,
                     REJECTED, CANCELLED, RECALLED }
TicketStepStatus   { WAITING, IN_PROGRESS, DONE, FORWARDED, SKIPPED }
StepCreatedFrom    { RULE, MANUAL_FORWARD, DELEGATION }
Priority           { LOW, NORMAL, HIGH, URGENT }
ApprovalAction     { SUBMIT, RESUBMIT, APPROVE, REJECT, REQUEST_REVISION,
                     FORWARD, REASSIGN, RECALL, CANCEL, AUTO_ASSIGN,
                     CLAIM, TRANSFER_REQUEST, CANCEL_REQUEST,
                     REQUEST_DECLINED, RELEASE }
// De nghi chuyen viec va de nghi huy don dung chung
RequestStatus      { PENDING, APPROVED, REJECTED, CANCELLED }

// THÔNG BÁO - anh xa 1-1 voi NOTI-01 -> NOTI-13 (muc 16.3)
NotificationType   { TICKET_ASSIGNED, TICKET_APPROVED, TICKET_REJECTED,
                     TICKET_REVISION, TICKET_OVERDUE, DELEGATION_RECEIVED,
                     ACCOUNT_CREATED, INVOICE_CREATED,
                     TRANSFER_REQUESTED, CANCEL_REQUESTED,
                     REQUEST_DECIDED, CONFIG_WARNING,
                     TICKET_CANCELLED }

// TRỢ LÝ ẢO
DocStatus          { UPLOADED, PROCESSING, INDEXED, FAILED }
DocScopeType       { ALL, DEPARTMENT, ROLE }
SenderType         { USER, ASSISTANT }
MessageRating      { HELPFUL, NOT_HELPFUL }
```

## 9.2. Ví dụ minh hoạ — đơn xin nghỉ 10 ngày

**Cấu hình quy trình "Xin nghỉ phép":**

| Thứ tự | Tên bước | Loại | Điều kiện | Chiều 1 — cách xác định nhóm ứng viên | Chiều 2 — luật chọn |
|---|---|---|---|---|---|
| 1 | Trưởng đơn vị duyệt | Phê duyệt | *(không có)* | `DEPARTMENT_MANAGER` — theo cây tổ chức | — *(luôn ra 1 người)* |
| 2 | Ban Giám Đốc duyệt | Phê duyệt | `soNgayNghi > 3` | `RANK_THRESHOLD` — mức 2 | `ROUND_ROBIN` — chia đều |
| 3 | Nhân sự lưu hồ sơ | Thực hiện | `soNgayNghi > 30` | `SPECIFIC_ROLE` — vai trò *Nhân sự* | `LOAD_BALANCING` — cân tải |

Quy trình này **không có bước nào được đánh dấu là bước cuối**. Quy trình hợp lệ vì bước 1 không gắn điều kiện, nên mọi đơn luôn sinh ít nhất một bước (BR-87).


**Diễn biến khi ông Nguyễn Văn A (phòng Kinh doanh) xin nghỉ 10 ngày:**

| Thời điểm | Sự kiện | Dữ liệu sinh ra |
|---|---|---|
| Gửi đơn | Đánh giá điều kiện: bước 1 áp dụng, bước 2 áp dụng (10 > 3), bước 3 bỏ qua (10 ≤ 30) | `tickets` mã `NP-202609-0042`; 2 bản ghi `ticket_steps` |
| | Giải bước 1: trưởng phòng Kinh doanh là bà Trần Thị B | `ticket_steps` 1 giao cho bà B, trạng thái đang xử lý |
| | | `ticket_approval_logs`: hành động gửi |
| Bà B duyệt | Đóng bước 1, chuyển bước 2 | `ticket_steps` 1 hoàn tất |
| | Giải bước 2: những người có thứ bậc ≤ 2 gồm ông C và ông D | Hai ứng viên → gọi luật chọn của bước (chiều 2) |
| | Luật *chia đều* chọn ông C; con trỏ xoay vòng ghi vào `workflow_steps.last_assigned_user_id` dưới khoá dòng | `ticket_steps` 2 giao cho ông C |
| Ông C yêu cầu hiệu chỉnh | Bước 2 **không đóng**, đơn về chờ hiệu chỉnh | `revision_count` = 1 |
| Ông A sửa còn 2 ngày, gửi lại | Tính lại bước chưa xử lý: 2 ≤ 3 nên bước 2 **không còn áp dụng** | `ticket_steps` 2 bị xoá |
| | Không còn bước nào chưa xử lý | Đơn chuyển sang **đã duyệt** — đây là điều kiện kết thúc duy nhất (§4.2, FR-51) |
| | | `submission_round` = 2; thông báo cho ông A |

Ví dụ này minh hoạ đồng thời: điều kiện bỏ qua bước, giải nhóm ứng viên theo cây tổ chức, luật chọn khi nhóm có nhiều hơn một người, luồng hiệu chỉnh, việc tính lại bước khi dữ liệu thay đổi, và **điều kiện kết thúc tính theo từng đơn** chứ không theo định nghĩa quy trình.

---

*Hết Phần I.*

---
---

# PHẦN II — ĐẶC TẢ MÀN HÌNH

> Phần này trả lời câu hỏi **"người dùng nhìn thấy gì, bấm được gì, và hệ thống phản hồi ra sao"**. Mọi màn hình truy vết về ít nhất một FR của `docs/01-requirements.md`; FR chỉ có xử lý nền được ghi rõ "không có màn hình" kèm mô tả trigger ở **mục 17.2**.
>
> Phần này **không nêu framework, thư viện hay điểm cuối**. Khi cần biết một hành động được hiện thực thế nào, tra Phần I (mục 3, 5, 7).

---

# 10. ĐỐI TƯỢNG SỬ DỤNG

## 10.1. Ba actor của Hệ thống

> Mô tả actor ở `docs/01-requirements.md` §4.2. Bảng dưới chỉ ghi các đặc điểm chi phối thiết kế giao diện: mỗi actor cần gì trên màn hình, chịu được mức phức tạp nào, dùng trên thiết bị gì. Số màn hình mỗi actor dùng được ở §13.5.

| | **System Admin** | **Tenant Admin** | **Người dùng nội bộ** |
|---|---|---|---|
| **Nguồn quyền hạn** | Tài khoản `system_admins`, không qua RBAC | Vai trò hệ thống `is_system = true`, đủ 38 quyền | Tổ hợp quyền từ các vai trò được gán qua `user_roles` |
| **Tần suất sử dụng** | Hằng ngày, phiên ngắn 5–15 phút | Dày đặc trong 2–4 tuần thiết lập ban đầu, sau đó vài lần mỗi tháng | Hằng ngày hoặc vài lần mỗi tuần, phiên 2–5 phút |
| **Thiết bị chính** | Máy tính để bàn, màn hình rộng | Máy tính để bàn | **Điện thoại chiếm tỷ trọng lớn** (NFR-30) |
| **Chịu được màn hình dày số liệu?** | Có | Vừa phải | Không |
| **Ngôn ngữ giao diện** | Thuật ngữ kỹ thuật chấp nhận được: *vùng dữ liệu*, *phiên bản cấu trúc*, *hạn mức* | Ngôn ngữ nghiệp vụ, tránh thuật ngữ kỹ thuật | Ngôn ngữ nghiệp vụ thuần tuý, **tuyệt đối không lộ thông tin kỹ thuật nội bộ** (NFR-27) |

> ⚠️ **Hệ thống không có actor cứng "Manager" và "Staff".** Ba vai trò *Quản trị doanh nghiệp · Quản lý · Nhân viên* ở Phụ lục A của `01-requirements.md` chỉ là **dữ liệu mẫu khởi tạo sẵn**; tenant sửa hoặc xoá tuỳ ý (trừ vai trò đầu tiên). Vì vậy **không màn hình nào được viết theo kiểu "màn hình của Manager"** — mọi điều kiện hiển thị đều phát biểu theo **mã quyền** (`TICKET_APPROVE`, `ORG_EDIT`…) hoặc theo **vị trí quản lý** (`departments.manager_id`). Đây là hai chiều độc lập, xem `01-requirements.md` §2.3.

## 10.2. Persona

Ba persona dưới đây là công cụ thiết kế, không phải actor mới. Chúng cụ thể hoá "người dùng nội bộ" thành ba tình huống sử dụng khác nhau.

### P-01 — Chị Hương, Trưởng phòng Hành chính–Nhân sự · vai *Tenant Admin*

| | |
|---|---|
| **Bối cảnh** | 38 tuổi, công ty 120 người. Là người ký hợp đồng dịch vụ và là người phải dựng xong hệ thống trong 3 tuần đầu |
| **Thạo** | Excel, Word, phần mềm chấm công. Chưa từng dùng công cụ cấu hình quy trình nào |
| **Nhu cầu chính** | Dựng cây tổ chức đúng như sơ đồ công ty · chuyển 6 loại đơn giấy đang dùng thành mẫu đơn điện tử · cấu hình đúng chuỗi người duyệt hiện hành |
| **Việc khó nhất** | Cấu hình **điều kiện áp dụng bước** (nghỉ trên 3 ngày thì Giám đốc mới phải duyệt) và **luật chọn người xử lý**. Đây là lý do BR-40 buộc điều kiện lưu có cấu trúc *trường / toán tử / giá trị*, không cho gõ biểu thức |
| **Điều làm chị bỏ cuộc** | Màn hình bắt gõ cú pháp · thông báo lỗi kiểu kỹ thuật · không xem trước được kết quả trước khi xuất bản |
| **Thiết kế đáp ứng** | SCR-42 kéo–thả trường · SCR-43 xem trước · SCR-48 ba ô chọn thay vì ô gõ · SCR-49 sơ đồ tự sinh · SCR-46-M1 liệt kê rõ điều kiện còn thiếu trước khi xuất bản |
| **Tần suất** | 2–3 giờ mỗi ngày trong 3 tuần đầu; sau đó khoảng 30 phút mỗi tuần |

### P-02 — Anh Tuấn, Trưởng phòng Kinh doanh · vai *người duyệt kiêm trưởng đơn vị*

| | |
|---|---|
| **Bối cảnh** | 45 tuổi, quản lý 18 nhân viên, đi công tác thường xuyên |
| **Nhu cầu chính** | Duyệt nhanh trên điện thoại giữa hai cuộc họp · biết việc nào sắp quá hạn · khi đi vắng thì đơn không bị kẹt |
| **Hai chiều quyền** | *Quyền hạn*: có `TICKET_APPROVE`, `TICKET_VIEW_DEPT`, `TICKET_REASSIGN`, `DELEGATION_MANAGE`. *Vị trí quản lý*: là `departments.manager_id` của Phòng Kinh doanh → đơn của 18 nhân viên định tuyến về anh theo luật *theo cây tổ chức* |
| **Điều làm anh khó chịu** | Phải mở máy tính mới duyệt được · không biết đơn đã nằm ở mình bao lâu · duyệt nhầm vì không thấy đủ thông tin đơn |
| **Thiết kế đáp ứng** | SCR-53 tab *chờ tôi xử lý* có số đếm và dấu quá hạn · SCR-54 hiển thị đủ dữ liệu đơn trên cùng màn hình với nút duyệt · SCR-57 khai uỷ quyền trước khi đi công tác · ba màn hình SCR-53, SCR-54, SCR-54-M1 bắt buộc dùng tốt trên điện thoại (NFR-30) |
| **Tần suất** | 3–8 lần mỗi ngày, mỗi lần dưới 1 phút |

### P-03 — Em Linh, Nhân viên Kinh doanh · vai *người gửi đơn*

| | |
|---|---|
| **Bối cảnh** | 24 tuổi, mới vào công ty 2 tháng, chưa từng dùng hệ thống nội bộ nào |
| **Nhu cầu chính** | Gửi được đơn xin nghỉ mà không phải hỏi ai · biết đơn đang nằm ở ai và bao giờ xong |
| **Chỉ tiêu đo được** | Người dùng mới gửi được đơn đầu tiên trong **≤ 5 thao tác và ≤ 3 phút**, đạt với 4/5 người thử (NFR-29) |
| **Điều làm em bối rối** | Không biết chọn loại đơn nào · điền xong bị báo lỗi mà không hiểu sai chỗ nào · gửi rồi không biết tiếp theo ra sao |
| **Thiết kế đáp ứng** | SCR-51 duyệt mẫu đơn theo lĩnh vực kèm mô tả ngắn · SCR-52 lỗi hiển thị ngay dưới từng ô kèm thông báo do Tenant Admin tự soạn (FR-32) · SCR-54 dòng thời gian cho thấy đơn đang ở bước nào, ai giữ, giữ bao lâu |
| **Tần suất** | 1–4 lần mỗi tháng, hầu hết trên điện thoại |

## 10.3. Hệ quả thiết kế rút ra từ ba persona

| # | Hệ quả | Áp dụng cho màn hình |
|---|---|---|
| 1 | Ba màn hình phải dùng tốt trên điện thoại ở độ rộng 360 px | SCR-53, SCR-54, SCR-54-M1 → M4 |
| 2 | Không màn hình nào của người dùng cuối được hiện tên bảng, mã lỗi kỹ thuật, hay định danh nội bộ | Toàn bộ nhóm F, và SCR-09 |
| 3 | Mọi màn hình cấu hình của Tenant Admin phải có đường xem trước hoặc kiểm tra trước khi xuất bản | SCR-42 → SCR-43 · SCR-46 → SCR-46-M1 · SCR-47 → SCR-49 |
| 4 | Thông báo chặn vì hạn mức phải nêu **hạn mức, số hiện tại và cách xử lý**, không được là lỗi kỹ thuật chung chung (NT-22) | MSG-40 → MSG-45 |
| 5 | Hai chiều *quyền hạn* và *vị trí quản lý* không được gộp trên giao diện | SCR-34 (quyền) tách khỏi SCR-31 (trưởng đơn vị) |

---

# 11. MA TRẬN PHÂN QUYỀN

## 11.1. Quy ước đọc

| Ký hiệu | Nghĩa |
|---|---|
| **X** | Xem — mở được màn hình, đọc được dữ liệu |
| **T** | Thêm — tạo bản ghi mới |
| **S** | Sửa — cập nhật bản ghi đã có |
| **D** | Xoá — xoá cứng hoặc xoá mềm |
| **P** | Duyệt / quyết định — hành động làm đổi trạng thái nghiệp vụ (duyệt, từ chối, xuất bản, khoá, chấm dứt, thu tiền) |
| **—** | Không truy cập |
| **⚙** | Chỉ khi được giao việc ở bước đó, hoặc chỉ trong phạm vi đơn vị mình phụ trách |

> **Ba cột vai trò tenant là *dữ liệu mẫu*, không phải ràng buộc cứng của Hệ thống** (FR-22, `01-requirements.md` Phụ lục A.3). Cột có giá trị ràng buộc thật là cột **Quyền yêu cầu** — đó là điều kiện Hệ thống kiểm tra ở tầng máy chủ (FR-28). Một tenant hoàn toàn có thể tạo vai trò *"Kế toán trưởng"* chỉ gồm 6 quyền, và người giữ vai trò đó sẽ thấy đúng 6 chức năng tương ứng.

## 11.2. Ma trận Role × Chức năng

### A — Quản trị nền tảng

| Chức năng | Màn hình | Quyền yêu cầu | System Admin | Quản trị DN | Quản lý | Nhân viên |
|---|---|---|:---:|:---:|:---:|:---:|
| Gói dịch vụ và hạn mức | SCR-11, SCR-12 | Tài khoản SA | X T S P | — | — | — |
| Khởi tạo doanh nghiệp | SCR-14 | Tài khoản SA | T | — | — | — |
| Vòng đời doanh nghiệp | SCR-13, SCR-15 | Tài khoản SA | X S P D | — | — | — |
| Hợp đồng, gia hạn, đổi gói | SCR-16 | Tài khoản SA | X T P | — | — | — |
| Hoá đơn | SCR-17, SCR-18 | Tài khoản SA | X T P | — | — | — |
| Hợp đồng và hoá đơn của chính doanh nghiệp | SCR-66 | Vai trò hệ thống Tenant Admin | — | X | — | — |
| Thanh toán hoá đơn | SCR-19, SCR-20 | Tenant Admin của chính tenant | X | P | — | — |
| Giám sát tài nguyên | SCR-21 | Tài khoản SA | X | — | — | — |
| Nâng cấp cấu trúc dữ liệu | SCR-22 | Tài khoản SA | X P | — | — | — |
| Sao lưu và phục hồi | SCR-23 | Tài khoản SA | X T P | — | — | — |
| Nhật ký nền tảng | SCR-24 | Tài khoản SA | X | — | — | — |
| Tài khoản quản trị nền tảng | SCR-25 | Tài khoản SA | X T S P | — | — | — |

> Hoá đơn và hợp đồng: Tenant Admin **chỉ xem** hợp đồng và hoá đơn của chính tenant mình — ở **SCR-66**, không ở SCR-16 → SCR-18 của System Admin — và thực hiện thanh toán. Không tạo, không sửa, không huỷ.

### B — Xác thực và tài khoản

| Chức năng | Màn hình | Quyền yêu cầu | System Admin | Quản trị DN | Quản lý | Nhân viên |
|---|---|---|:---:|:---:|:---:|:---:|
| Đăng nhập nền tảng | SCR-01 | — | X | — | — | — |
| Đăng nhập tenant | SCR-02 | — | — | X | X | X |
| Đăng xuất | SCR-08 | Đã đăng nhập | X | X | X | X |
| Đổi mật khẩu của mình | SCR-05 | Đã đăng nhập | S | S | S | S |
| Quên và đặt lại mật khẩu | SCR-03, SCR-04 | — | S | S | S | S |
| Hồ sơ cá nhân | SCR-06 | Đã đăng nhập | — | X S | X S | X S |
| Đổi ngôn ngữ giao diện | SCR-06, SCR-08 | Đã đăng nhập | S | S | S | S |

> Ở SCR-06, hai trường **đơn vị** và **chức danh** luôn ở chế độ chỉ đọc với mọi vai trò — sửa được chúng là thẩm quyền của `USER_EDIT` trên màn hình SCR-36 (BR-24).

### C — Cơ cấu tổ chức và phân quyền

| Chức năng | Màn hình | Quyền yêu cầu | System Admin | Quản trị DN | Quản lý | Nhân viên |
|---|---|---|:---:|:---:|:---:|:---:|
| Cấp tổ chức | SCR-30 | `ORG_LEVEL_EDIT` / `ORG_VIEW` | — | X T S D | X | X |
| Cây đơn vị và trưởng đơn vị | SCR-31 | `ORG_EDIT` / `ORG_VIEW` | — | X T S D | X | X |
| Xuất sơ đồ tổ chức | SCR-31 | `ORG_VIEW` | — | X | X | X |
| Danh mục chức danh | SCR-32 | `POSITION_EDIT` / `POSITION_VIEW` | — | X T S D | X | — |
| Vai trò và tổ hợp quyền | SCR-33, SCR-34 | `ROLE_EDIT` / `ROLE_VIEW` | — | X T S D | — | — |
| Hồ sơ nhân viên | SCR-35, SCR-36 | `USER_CREATE`, `USER_EDIT` / `USER_VIEW` | — | X T S D | X | — |
| Gán vai trò cho người dùng | SCR-36-M1 | `ROLE_EDIT` | — | S | — | — |
| Khoá và mở khoá tài khoản | SCR-35-M1 | `USER_LOCK` | — | P | — | — |
| Đặt lại mật khẩu cho nhân viên | SCR-36-M2 | `USER_RESET_PASSWORD` | — | P | — | — |
| Nhập nhân viên hàng loạt | SCR-65 | `USER_CREATE` | — | T | — | — |
| Xuất dữ liệu cá nhân của nhân viên | SCR-36-M4 | `USER_EDIT` | — | X | — | — |
| Ẩn danh dữ liệu cá nhân của nhân viên | SCR-36-M5 | `USER_EDIT` | — | P | — | — |
| Nhận diện doanh nghiệp | SCR-37 | `BRANDING_EDIT` | — | X S | — | — |
| Nhật ký hoạt động tenant | SCR-38 | `AUDIT_VIEW` | — | X | — | — |
| Kiểm chứng cô lập dữ liệu | SCR-28 | Tài khoản SA / Tenant Admin | X | X | — | — |

> **Vai trò hệ thống không sửa được.** Trên SCR-33 và SCR-34, bản ghi có `roles.is_system = true` hiển thị biểu tượng khoá; nút Sửa, nút Xoá và ô chọn quyền đều bị vô hiệu hoá, đồng thời bị chặn ở tầng máy chủ (BR-26). **Không tồn tại chức năng tạo quyền mới** với bất kỳ vai trò nào (BR-27).

### D — Mẫu đơn động

| Chức năng | Màn hình | Quyền yêu cầu | System Admin | Quản trị DN | Quản lý | Nhân viên |
|---|---|---|:---:|:---:|:---:|:---:|
| Danh mục lĩnh vực | SCR-39 | `CATEGORY_EDIT` | — | X T S D | X | X |
| Thông tin chung mẫu đơn | SCR-40, SCR-41 | `FORM_CREATE`, `FORM_EDIT` / `FORM_VIEW` | — | X T S | X | X |
| Dựng bố cục và ràng buộc trường | SCR-42 | `FORM_EDIT` | — | X T S D | — | — |
| Xem trước mẫu đơn | SCR-43 | `FORM_VIEW` | — | X | X | — |
| Xuất bản mẫu đơn | SCR-40-M1 | `FORM_PUBLISH` | — | P | — | — |
| Thu hồi, lưu trữ mẫu đơn | SCR-40-M2 | `FORM_ARCHIVE` | — | P | — | — |
| Nhân bản mẫu đơn | SCR-40-M3 | `FORM_CREATE` | — | T | — | — |
| Lịch sử phiên bản mẫu đơn | SCR-44 | `FORM_VIEW` | — | X | X | — |

### E — Quy trình và phân công

| Chức năng | Màn hình | Quyền yêu cầu | System Admin | Quản trị DN | Quản lý | Nhân viên |
|---|---|---|:---:|:---:|:---:|:---:|
| Vòng đời quy trình | SCR-45, SCR-46 | `WORKFLOW_EDIT` / `WORKFLOW_VIEW` | — | X T S D | X | — |
| Cấu hình bước quy trình | SCR-47 | `WORKFLOW_EDIT` | — | X T S D | X | — |
| Điều kiện áp dụng bước | SCR-48 | `WORKFLOW_EDIT` | — | X T S D | X | — |
| Luật chọn của bước *(FR-39 chiều 2)* | SCR-47 | `ASSIGNMENT_RULE_EDIT` | — | X S | — | — |
| Xuất bản quy trình | SCR-46-M1 | `WORKFLOW_PUBLISH` | — | P | — | — |
| Gán quy trình cho mẫu đơn | SCR-41 | `FORM_EDIT` | — | S | — | — |
| Sơ đồ quy trình | SCR-49 | `WORKFLOW_VIEW` | — | X | X | — |

### F — Đơn từ và xử lý

| Chức năng | Màn hình | Quyền yêu cầu | System Admin | Quản trị DN | Quản lý | Nhân viên |
|---|---|---|:---:|:---:|:---:|:---:|
| Chọn mẫu đơn, soạn và lưu nháp | SCR-51, SCR-52 | `TICKET_CREATE` | — | X T S D | X T S D | X T S D |
| Gửi đơn | SCR-52 | `TICKET_CREATE` | — | P | P | P |
| Xem đơn của mình | SCR-53, SCR-54 | `TICKET_VIEW_OWN` | — | X | X | X |
| Xem đơn của đơn vị mình phụ trách | SCR-53, SCR-54 | `TICKET_VIEW_DEPT` | — | X | X ⚙ | — |
| Xem toàn bộ đơn trong tenant | SCR-53, SCR-54 | `TICKET_VIEW_ALL` | — | X | — | — |
| Duyệt, từ chối, yêu cầu hiệu chỉnh | SCR-54-M1, M2, M3 | `TICKET_APPROVE` | — | P ⚙ | P ⚙ | — |
| Thực hiện bước xử lý | SCR-54-M1 | `TICKET_PROCESS` | — | P ⚙ | P ⚙ | P ⚙ |
| Chuyển tiếp, trình cấp trên | SCR-54-M4 | `TICKET_FORWARD` | — | P ⚙ | P ⚙ | — |
| Ghi đè người xử lý | SCR-54-M5 | `TICKET_REASSIGN` | — | P ⚙ | P ⚙ | — |
| Thu hồi đơn của mình | SCR-54-M6 | `TICKET_CREATE` và là người gửi | — | P | P | P |
| Đề nghị huỷ đơn của mình | SCR-54-M7 | `TICKET_CANCEL` | — | T | T | T |
| Quyết định đề nghị huỷ | SCR-56-M1, M2 | `TICKET_CANCEL` và đang giữ đơn | — | P ⚙ | P ⚙ | P ⚙ |
| Xin chuyển việc được giao | SCR-54-M8 | Được giao bước đó | — | T | T | T |
| Quyết định đề nghị chuyển việc | SCR-56-M1, M2 | `TICKET_REASSIGN` | — | P ⚙ | P ⚙ | — |
| Hiệu chỉnh và gửi lại | SCR-55 | Là người gửi đơn | — | S P | S P | S P |
| Uỷ quyền phê duyệt | SCR-57 | `DELEGATION_MANAGE` | — | X T S D | X T S D | — |
| Nhận việc từ hàng đợi chung | SCR-58 | `TICKET_PROCESS` và thuộc nhóm ứng viên | — | P ⚙ | P ⚙ | P ⚙ |
| Đính kèm và tải tệp | SCR-52, SCR-54 | `TICKET_CREATE` hoặc xem được đơn | — | T X D | T X D | T X D |

> **Hai lớp kiểm tra bắt buộc với `TICKET_VIEW_DEPT`** (BR-76): có quyền **và** thật sự là `departments.manager_id` của đơn vị đang xem. Thiếu một trong hai là từ chối. Áp dụng cho SCR-53, SCR-54, SCR-29, SCR-59 và cả hàm tra cứu của trợ lý ảo (FR-72).
>
> **Ký hiệu ⚙ ở cột duyệt** nghĩa là: có quyền vẫn chưa đủ, phải là người được giao bước hiện tại (`ticket_steps.assignee_user_id`). Người khác gọi thẳng chức năng duyệt sẽ bị từ chối ở tầng máy chủ (FR-50 kịch bản 4).

### G, H, I — Thông báo, báo cáo, trợ lý ảo

| Chức năng | Màn hình | Quyền yêu cầu | System Admin | Quản trị DN | Quản lý | Nhân viên |
|---|---|---|:---:|:---:|:---:|:---:|
| Thông báo trong ứng dụng | SCR-07 | Đã đăng nhập | X S | X S | X S | X S |
| Bảng điều khiển | SCR-10, SCR-29 | Đã đăng nhập; nội dung theo quyền | X | X | X ⚙ | X ⚙ |
| Báo cáo đơn theo đơn vị, lĩnh vực | SCR-59 | `REPORT_VIEW` | — | X | X ⚙ | — |
| Báo cáo thời gian xử lý | SCR-60 | `REPORT_VIEW` | — | X | X ⚙ | — |
| Báo cáo doanh thu nền tảng | SCR-26 | Tài khoản SA | X | — | — | — |
| Báo cáo tăng trưởng tenant | SCR-27 | Tài khoản SA | X | — | — | — |
| Xuất báo cáo ra tệp bảng tính | SCR-26, 27, 59, 60 | `REPORT_EXPORT` / Tài khoản SA | X | X | X | — |
| Kho tài liệu tri thức | SCR-61, SCR-62 | `KNOWLEDGE_MANAGE` | — | X T S D | — | — |
| Phân quyền tài liệu | SCR-62 | `KNOWLEDGE_MANAGE` | — | S | — | — |
| Khoá truy cập mô hình ngôn ngữ | SCR-63 | `KNOWLEDGE_MANAGE` | — | X S | — | — |
| Hỏi đáp trợ lý ảo | SCR-64 | `KNOWLEDGE_QUERY` và gói bật mô-đun | — | X T | X T | X T |
| Đánh giá câu trả lời | SCR-64 | `KNOWLEDGE_QUERY` | — | S | S | S |

> **Mô-đun ngoài gói bị chặn hai lớp** (FR-75, NT-23): menu không xuất hiện trên SCR-08, **và** lời gọi thẳng bị từ chối — người dùng thấy SCR-09 với lý do *"gói dịch vụ không bao gồm mô-đun này"*.

## 11.3. Đối chiếu 38 quyền với màn hình

| Nhóm quyền | Mã quyền | Màn hình sử dụng |
|---|---|---|
| **Tổ chức** | `ORG_VIEW` | SCR-31, SCR-30, SCR-36 |
| | `ORG_EDIT` | SCR-31, SCR-31-M1, SCR-31-M2 |
| | `ORG_LEVEL_EDIT` | SCR-30 |
| | `POSITION_VIEW` | SCR-32, SCR-36 |
| | `POSITION_EDIT` | SCR-32 |
| **Nhân sự** | `USER_VIEW` | SCR-35, SCR-36, SCR-31, SCR-47 |
| | `USER_CREATE` | SCR-36 |
| | `USER_EDIT` | SCR-36 |
| | `USER_LOCK` | SCR-35-M1 |
| | `USER_RESET_PASSWORD` | SCR-36-M2 |
| **Phân quyền** | `ROLE_VIEW` | SCR-33, SCR-34, SCR-36 |
| | `ROLE_EDIT` | SCR-33, SCR-34, SCR-36-M1 |
| **Mẫu đơn** | `CATEGORY_EDIT` | SCR-39 |
| | `FORM_VIEW` | SCR-40, SCR-41, SCR-43, SCR-44, SCR-51 |
| | `FORM_CREATE` | SCR-41, SCR-40-M3 |
| | `FORM_EDIT` | SCR-41, SCR-42, SCR-42-M1 |
| | `FORM_PUBLISH` | SCR-40-M1 |
| | `FORM_ARCHIVE` | SCR-40-M2 |
| **Quy trình** | `WORKFLOW_VIEW` | SCR-45, SCR-46, SCR-49 |
| | `WORKFLOW_EDIT` | SCR-46, SCR-47, SCR-48 |
| | `WORKFLOW_PUBLISH` | SCR-46-M1 |
| | `ASSIGNMENT_RULE_EDIT` | SCR-47 |
| **Đơn từ** | `TICKET_CREATE` | SCR-51, SCR-52, SCR-54-M6 |
| | `TICKET_VIEW_OWN` | SCR-53, SCR-54, SCR-29 |
| | `TICKET_VIEW_DEPT` | SCR-53, SCR-54, SCR-29, SCR-59 |
| | `TICKET_VIEW_ALL` | SCR-53, SCR-54, SCR-59, SCR-60 |
| | `TICKET_APPROVE` | SCR-54-M1, M2, M3 |
| | `TICKET_PROCESS` | SCR-54-M1, SCR-58 |
| | `TICKET_FORWARD` | SCR-54-M4 |
| | `TICKET_REASSIGN` | SCR-54-M5, SCR-56 |
| | `TICKET_CANCEL` | SCR-54-M7, SCR-56 |
| | `DELEGATION_MANAGE` | SCR-57 |
| **Báo cáo** | `REPORT_VIEW` | SCR-29, SCR-59, SCR-60 |
| | `REPORT_EXPORT` | SCR-59, SCR-60 |
| **Trợ lý ảo** | `KNOWLEDGE_MANAGE` | SCR-61, SCR-62, SCR-63 |
| | `KNOWLEDGE_QUERY` | SCR-64 |
| **Hệ thống** | `AUDIT_VIEW` | SCR-38 |
| | `BRANDING_EDIT` | SCR-37 |

**Đủ 38/38 quyền, mỗi quyền có ít nhất một màn hình sử dụng.** Đây là điều kiện để mỗi quyền có một điểm kiểm tra tương ứng ở tầng máy chủ (NFR-14) — cũng chính là lý do tenant không được tạo quyền mới (BR-27).

---

# 12. SITEMAP VÀ LUỒNG ĐIỀU HƯỚNG

## 12.1. Hai phạm vi tách biệt

Hệ thống có **hai cây điều hướng hoàn toàn độc lập**, không có đường đi nào nối chúng lại. Đây là hệ quả trực tiếp của nguyên tắc cô lập dữ liệu và của quyết định loại bỏ chức năng đăng nhập hỗ trợ (OS-04).

```mermaid
flowchart LR
    subgraph PLATFORM["PHẠM VI NỀN TẢNG — Master DB"]
        L1["SCR-01 Đăng nhập nền tảng"] --> H1["SCR-10 Bảng điều khiển nền tảng"]
    end

    subgraph TENANT["PHẠM VI TENANT — Tenant DB riêng của từng doanh nghiệp"]
        L2["SCR-02 Đăng nhập tenant"] --> H2["SCR-29 Bảng điều khiển tenant"]
    end

    PLATFORM -. "KHÔNG có đường đi
    (OS-04: không đăng nhập hỗ trợ)" .- TENANT
```

> Ngoại lệ duy nhất là **SCR-19 Trang thanh toán hoá đơn**: Tenant Admin mở từ liên kết trong thư, trang thuộc phạm vi nền tảng nhưng phục vụ người dùng tenant. Trang này chỉ đọc đúng một hoá đơn theo mã hợp lệ, không cho đi tiếp vào bất cứ màn hình quản trị nào.

## 12.2. Sitemap phạm vi nền tảng — System Admin

```mermaid
flowchart TD
    A01["SCR-01 Đăng nhập nền tảng"]
    A03["SCR-03 Quên mật khẩu"]
    A04["SCR-04 Đặt lại mật khẩu"]
    A10["SCR-10 Bảng điều khiển nền tảng"]

    A01 --> A10
    A01 -.-> A03 --> A04 --> A01

    A10 --> M1["Gói dịch vụ"]
    A10 --> M2["Doanh nghiệp"]
    A10 --> M3["Tài chính"]
    A10 --> M4["Vận hành"]
    A10 --> M5["Báo cáo"]
    A10 --> M6["Hệ thống"]

    M1 --> S11["SCR-11 Danh sách gói"] --> S12["SCR-12 Tạo và sửa gói"]

    M2 --> S13["SCR-13 Danh sách doanh nghiệp"]
    S13 --> S14["SCR-14 Khởi tạo doanh nghiệp"]
    S13 --> S15["SCR-15 Chi tiết doanh nghiệp"]
    S15 --> S16["SCR-16 Hợp đồng, gia hạn, đổi gói"]
    S15 --> S17

    M3 --> S17["SCR-17 Danh sách hoá đơn"] --> S18["SCR-18 Chi tiết hoá đơn"]

    M4 --> S21["SCR-21 Giám sát tài nguyên"]
    M4 --> S22["SCR-22 Nâng cấp cấu trúc dữ liệu"]
    M4 --> S23["SCR-23 Sao lưu và phục hồi"]
    M4 --> S28["SCR-28 Kiểm chứng cô lập dữ liệu"]

    M5 --> S26["SCR-26 Báo cáo doanh thu"]
    M5 --> S27["SCR-27 Báo cáo tăng trưởng tenant"]

    M6 --> S24["SCR-24 Nhật ký nền tảng"]
    M6 --> S25["SCR-25 Tài khoản quản trị nền tảng"]
    M6 --> S05["SCR-05 Đổi mật khẩu"]

    S21 -.-> S15
    S13 -.-> S21
```

## 12.3. Sitemap phạm vi tenant — Tenant Admin

Sơ đồ dưới đây là **toàn bộ menu khi người dùng có đủ 38 quyền**. Với vai trò khác, mỗi mục menu chỉ hiện khi người dùng có quyền tương ứng ở mục 11.3 và mô-đun nằm trong gói dịch vụ (FR-75).

```mermaid
flowchart TD
    B02["SCR-02 Đăng nhập tenant"] --> B29["SCR-29 Bảng điều khiển tenant"]
    B02 -.-> B03["SCR-03 Quên mật khẩu"] --> B04["SCR-04 Đặt lại mật khẩu"] --> B02
    B02 -.-> B05["SCR-05 Đổi mật khẩu bắt buộc lần đầu"] --> B29

    B29 --> N1["Tổ chức"]
    B29 --> N2["Mẫu đơn"]
    B29 --> N3["Quy trình"]
    B29 --> N4["Đơn từ"]
    B29 --> N5["Báo cáo"]
    B29 --> N6["Trợ lý ảo"]
    B29 --> N7["Hệ thống"]

    N1 --> C30["SCR-30 Cấp tổ chức"]
    N1 --> C31["SCR-31 Sơ đồ tổ chức"]
    N1 --> C32["SCR-32 Chức danh"]
    N1 --> C33["SCR-33 Vai trò"] --> C34["SCR-34 Cấu hình vai trò và quyền"]
    N1 --> C35["SCR-35 Nhân viên"] --> C36["SCR-36 Hồ sơ nhân viên"]

    N2 --> D39["SCR-39 Danh mục lĩnh vực"]
    N2 --> D40["SCR-40 Danh sách mẫu đơn"]
    D40 --> D41["SCR-41 Thông tin chung mẫu đơn"]
    D41 --> D42["SCR-42 Trình dựng bố cục"]
    D42 --> D43["SCR-43 Xem trước"]
    D40 --> D44["SCR-44 Lịch sử phiên bản"]

    N3 --> E45["SCR-45 Danh sách quy trình"] --> E46["SCR-46 Cấu hình quy trình"]
    E46 --> E47["SCR-47 Cấu hình chi tiết bước"] --> E48["SCR-48 Điều kiện áp dụng bước"]
    E46 --> E49["SCR-49 Sơ đồ quy trình"]

    N4 --> F53["SCR-53 Danh sách đơn"]
    N4 --> F56["SCR-56 Đề nghị chờ tôi quyết định"]
    N4 --> F57["SCR-57 Uỷ quyền phê duyệt"]

    N5 --> H59["SCR-59 Báo cáo đơn"]
    N5 --> H60["SCR-60 Báo cáo thời gian xử lý"]

    N6 --> I61["SCR-61 Kho tài liệu tri thức"] --> I62["SCR-62 Tải lên và phân quyền"]
    N6 --> I63["SCR-63 Khoá mô hình ngôn ngữ"]
    N6 --> I64["SCR-64 Hỏi đáp trợ lý ảo"]

    N7 --> G37["SCR-37 Nhận diện doanh nghiệp"]
    N7 --> G38["SCR-38 Nhật ký hoạt động tenant"]
    N7 --> G28["SCR-28 Kiểm chứng cô lập dữ liệu"]
    N7 --> G66["SCR-66 Hợp đồng và hoá đơn"] -.-> P19["SCR-19 Trang thanh toán hoá đơn"]

    D41 -. "chọn quy trình áp dụng" .-> E45
    E48 -. "chỉ chọn được trường
    của mẫu đơn đã gán" .-> D42
```

## 12.4. Sitemap người dùng nội bộ

Người dùng nội bộ chỉ thấy phần menu tương ứng quyền được gán. Sơ đồ dưới là trường hợp phổ biến nhất: có `TICKET_CREATE`, `TICKET_VIEW_OWN`, `TICKET_PROCESS`, `KNOWLEDGE_QUERY`, cộng thêm `TICKET_APPROVE` và `TICKET_VIEW_DEPT` nếu là trưởng đơn vị.

```mermaid
flowchart TD
    U02["SCR-02 Đăng nhập tenant"] --> U29["SCR-29 Bảng điều khiển"]

    U29 --> U51["SCR-51 Chọn mẫu đơn"]
    U29 --> U53["SCR-53 Danh sách đơn"]
    U29 --> U07["SCR-07 Trung tâm thông báo"]
    U29 --> U06["SCR-06 Hồ sơ cá nhân"]
    U29 --> U64["SCR-64 Hỏi đáp trợ lý ảo"]

    U51 --> U52["SCR-52 Soạn đơn"]
    U52 -- "Lưu nháp" --> U53
    U52 -- "Gửi đơn" --> U54["SCR-54 Chi tiết đơn"]

    U53 --> T1["Tab: đơn tôi gửi"]
    U53 --> T2["Tab: chờ tôi xử lý"]
    U53 --> T3["Tab: liên quan tới tôi"]
    T1 --> U54
    T2 --> U54
    T3 --> U54

    U54 --> U55["SCR-55 Hiệu chỉnh và gửi lại"] --> U54
    U54 -.-> U52

    U07 -. "nhấp thông báo" .-> U54

    subgraph OPT["Chỉ hiện khi có quyền tương ứng"]
        U56["SCR-56 Đề nghị chờ tôi quyết định"]
        U57["SCR-57 Uỷ quyền phê duyệt"]
        U58["SCR-58 Hàng đợi việc chung"]
    end
    U29 --> OPT
    U58 -- "Nhận việc" --> U54
```

## 12.5. Luồng gửi và duyệt đơn xuyên màn hình

Đây là luồng nghiệp vụ quan trọng nhất của Hệ thống, đi qua 7 màn hình và 4 xử lý nền.

```mermaid
flowchart TD
    START(["Nhân viên cần gửi một yêu cầu"]) --> S51["SCR-51 Chọn mẫu đơn
    chỉ thấy phiên bản đã xuất bản mới nhất"]
    S51 --> S52["SCR-52 Soạn đơn
    biểu mẫu dựng động theo form_fields"]

    S52 -- "Lưu nháp" --> DRAFT["Trạng thái DRAFT
    chưa có mã đơn (BR-48)"]
    DRAFT -.-> S52

    S52 -- "Gửi đơn" --> V{"Đủ ràng buộc?"}
    V -- "Không" --> ERR["Hiện lỗi từng trường
    đơn giữ nguyên DRAFT"] --> S52
    V -- "Có" --> LIMIT{"Còn hạn mức
    số đơn tháng này?"}
    LIMIT -- "Hết" --> MSG40["MSG-42 chặn vì hạn mức"] --> S52

    LIMIT -- "Còn" --> BG1[["Nền FR-44: sinh mã đơn
    FORMCODE-yyyyMM-0000"]]
    BG1 --> BG2[["Nền FR-45: sinh toàn bộ ticket_steps,
    bỏ qua bước có điều kiện không thoả"]]
    BG2 --> BG3[["Nền FR-46: giải nhóm ứng viên,
    áp luật chọn, áp uỷ quyền"]]
    BG3 --> Q{"Luật hàng đợi
    chung?"}

    Q -- "Có" --> S58["SCR-58 Hàng đợi việc chung
    assignee rỗng, ai cũng tự nhận được"]
    Q -- "Không" --> ASSIGN["Bước ticket_steps giao cho một người"]
    S58 -- "Nhận việc" --> ASSIGN

    ASSIGN --> NOTI[["Nền FR-59, FR-60:
    thông báo trong ứng dụng + thư"]]
    NOTI --> S53["SCR-53 tab chờ tôi xử lý
    của người được giao"]
    S53 --> S54["SCR-54 Chi tiết đơn
    và dòng thời gian"]

    S54 --> ACT{"Người giữ bước chọn"}
    ACT -- "Duyệt" --> BG4[["Nền FR-51: chuyển bước kế
    hoặc kết thúc đơn"]]
    ACT -- "Từ chối
    (bắt buộc lý do)" --> REJ["Đơn REJECTED
    các bước sau không kích hoạt"]
    ACT -- "Yêu cầu hiệu chỉnh
    (bắt buộc lý do)" --> REV{"Đã hiệu chỉnh
    đủ 3 lần?"}
    ACT -- "Chuyển tiếp
    (bắt buộc lý do)" --> FWD["Tạo bước mới
    chống đùn đẩy vòng tròn BR-59"] --> ASSIGN

    REV -- "Chưa" --> S55["SCR-55 Hiệu chỉnh và gửi lại"]
    REV -- "Rồi" --> REJ2["Tự chuyển REJECTED
    lý do vượt số lần cho phép (BR-62)"]
    S55 --> BG5[["Nền FR-53: tính lại các bước
    chưa xử lý; bước hiện tại KHÔNG đổi"]] --> S54

    BG4 --> LAST{"Còn bước
    chưa xử lý?"}
    LAST -- "Còn" --> BG3
    LAST -- "Hết" --> DONE["Đơn APPROVED
    người gửi nhận thông báo kết quả"]
```

---

# 13. DANH SÁCH MÀN HÌNH TỔNG HỢP

## 13.1. Quy ước mã màn hình

| Nội dung | Quy ước |
|---|---|
| **Mã màn hình** | `SCR-01` → `SCR-66`, cấp tuần tự và **không tái sử dụng**; dãy số có chỗ ngắt và một số mã nằm ngoài thứ tự nhóm *(SCR-65 ở nhóm C, SCR-66 ở nhóm A)* |
| **Mã popup / modal** | `SCR-xx-Mn`, ví dụ `SCR-54-M3`. Chỉ popup **có logic nghiệp vụ riêng** mới được cấp mã; hộp xác nhận thuần tuý dùng `MSG-xx` ở mục 15 |
| **Loại màn hình** | List · Form · Detail · Dashboard · Builder · Diagram · Chat · Layout |
| **Role** | SA = System Admin · TA = Tenant Admin · NDNB = Người dùng nội bộ |
| **Mức đặc tả** | **Đầy đủ** = viết đủ 8 mục a→h · **Rút gọn** = theo Khuôn CRUD chuẩn ở mục 13.4 |

## 13.2. Bảng liệt kê 65 màn hình

### Nhóm 0 — Chung và xác thực

| ID | Tên màn hình | Role | FR liên quan | Chức năng chính | Loại | Mức |
|---|---|---|---|---|---|---|
| SCR-01 | Đăng nhập nền tảng | SA | FR-12, FR-18 | Xác thực trên Master DB, tách hoàn toàn khỏi luồng tenant | Form | Đầy đủ |
| SCR-02 | Đăng nhập tenant | TA, NDNB | FR-13, FR-18, FR-03 | Xác định tenant từ địa chỉ, phân biệt rõ lỗi mật khẩu với trạng thái doanh nghiệp | Form | Đầy đủ |
| SCR-03 | Quên mật khẩu | Tất cả | FR-16 | Gửi liên kết đặt lại; thông báo giống nhau dù địa chỉ thư có tồn tại hay không | Form | Rút gọn |
| SCR-04 | Đặt lại mật khẩu | Tất cả | FR-16 | Mở từ liên kết hạn 30 phút, dùng một lần | Form | Rút gọn |
| SCR-05 | Đổi mật khẩu | Tất cả | FR-15 | Gồm biến thể bắt buộc đổi ở lần đăng nhập đầu | Form | Rút gọn |
| SCR-06 | Hồ sơ cá nhân | TA, NDNB | FR-17, FR-78 | Sửa điện thoại, ảnh, ngôn ngữ; đơn vị và chức danh chỉ đọc | Form | Rút gọn |
| SCR-07 | Trung tâm thông báo | Tất cả | FR-59, FR-61 | Danh sách, số chưa đọc, nhấp mở thẳng đối tượng liên quan | List | Đầy đủ |
| SCR-08 | Khung ứng dụng và thanh điều hướng | Tất cả | FR-78, FR-75, FR-27, FR-14, FR-59 | Menu theo quyền và theo mô-đun của gói, chuông thông báo, đổi ngôn ngữ, đăng xuất, nhận diện tenant | Layout | Đầy đủ |
| SCR-09 | Trang trạng thái hệ thống | Tất cả | FR-28, FR-75, FR-74, FR-13 | Không đủ quyền · không tìm thấy · mô-đun ngoài gói · vượt hạn mức · doanh nghiệp bị khoá | Detail | Đầy đủ |

### Nhóm A — Quản trị nền tảng

| ID | Tên màn hình | Role | FR liên quan | Chức năng chính | Loại | Mức |
|---|---|---|---|---|---|---|
| SCR-10 | Bảng điều khiển nền tảng | SA | FR-62, FR-07 | Số tenant theo trạng thái, doanh thu tháng, tenant sắp hết hạn, tenant vượt hạn mức | Dashboard | Đầy đủ |
| SCR-11 | Danh sách gói dịch vụ | SA | FR-01 | Lọc đang bán và ngừng bán, số hợp đồng đang tham chiếu | List | Rút gọn |
| SCR-12 | Tạo và sửa gói dịch vụ | SA | FR-01 | 6 hạn mức, bật tắt mô-đun, giá, chu kỳ thuê | Form | Đầy đủ |
| SCR-13 | Danh sách doanh nghiệp | SA | FR-03, FR-02 | Lọc theo trạng thái vòng đời, gói, ngày hết hạn | List | Đầy đủ |
| SCR-14 | Khởi tạo doanh nghiệp | SA | FR-02 | Nhập thông tin và chọn gói, cấp phát vùng dữ liệu, hiển thị tiến trình từng bước | Form | Đầy đủ |
| SCR-15 | Chi tiết doanh nghiệp | SA | FR-03, FR-02, FR-07 | Năm tab: thông tin · kết nối dữ liệu · hợp đồng · hoá đơn · mức sử dụng | Detail | Đầy đủ |
| SCR-16 | Hợp đồng, gia hạn và đổi gói | SA | FR-04 | Tạo kỳ hợp đồng mới, không ghi đè lịch sử | Form | Đầy đủ |
| SCR-17 | Danh sách hoá đơn | SA | FR-05, FR-65 | Lọc theo trạng thái thu tiền, kỳ, doanh nghiệp | List | Đầy đủ |
| SCR-18 | Chi tiết hoá đơn và giao dịch | SA | FR-05, FR-06 | Thông tin hoá đơn kèm lịch sử các lần thử thanh toán | Detail | Đầy đủ |
| SCR-19 | Trang thanh toán hoá đơn | TA | FR-06 | Mở từ liên kết trong thư, chuyển sang dịch vụ thanh toán | Form | Đầy đủ |
| SCR-66 | Hợp đồng và hoá đơn của doanh nghiệp | TA | FR-04, FR-05, FR-06 | Tenant Admin xem kỳ hợp đồng và hoá đơn của chính doanh nghiệp, mở trang thanh toán | List | Đầy đủ |
| SCR-20 | Kết quả thanh toán | TA | FR-06 | Thành công · thất bại · đang đối soát | Detail | Rút gọn |
| SCR-21 | Giám sát tài nguyên theo tenant | SA | FR-07 | Sáu hạn mức đặt cạnh mức đã dùng, đánh dấu từ 90% và đã vượt | List | Đầy đủ |
| SCR-22 | Nâng cấp cấu trúc dữ liệu | SA | FR-08 | Phiên bản từng tenant, chạy hàng loạt, kết quả từng tenant, lỗi không lan | List | Đầy đủ |
| SCR-23 | Sao lưu và phục hồi | SA | FR-09 | Xuất bản sao, phục hồi có xác nhận hai bước | List | Đầy đủ |
| SCR-24 | Nhật ký nền tảng | SA | FR-10 | Lọc theo thời gian, doanh nghiệp, loại thao tác; chỉ đọc | List | Rút gọn |
| SCR-25 | Tài khoản quản trị nền tảng | SA | FR-11 | Tạo, khoá, đặt lại mật khẩu; chặn tự khoá tài khoản cuối cùng | List | Rút gọn |
| SCR-26 | Báo cáo doanh thu nền tảng | SA | FR-65, FR-67 | Theo gói và theo tháng, đã thu và chưa thu, xuất tệp bảng tính | Dashboard | Đầy đủ |
| SCR-27 | Báo cáo tăng trưởng tenant | SA | FR-66, FR-67 | Tenant mới, hết hạn, gia hạn theo tháng | Dashboard | Rút gọn |
| SCR-28 | Kiểm chứng cô lập dữ liệu | SA, TA | FR-76 | Hiển thị vùng dữ liệu đang phục vụ và trình diễn truy cập chéo bị từ chối | Detail | Đầy đủ |

### Nhóm C — Tổ chức, phân quyền, hệ thống tenant

| ID | Tên màn hình | Role | FR liên quan | Chức năng chính | Loại | Mức |
|---|---|---|---|---|---|---|
| SCR-29 | Bảng điều khiển tenant | TA, NDNB | FR-62, FR-61 | Ba biến thể nội dung theo quyền: nhân viên · trưởng đơn vị · quản trị doanh nghiệp | Dashboard | Đầy đủ |
| SCR-30 | Cấu hình cấp tổ chức | TA | FR-19 | Khai tên và thứ tự tối đa 5 cấp, chặn xoá cấp đang có đơn vị | List | Đầy đủ |
| SCR-31 | Sơ đồ tổ chức | TA | FR-20, FR-26 | Cây đơn vị, gán trưởng và phó đơn vị, xuất tệp hình hoặc PDF | Diagram | Đầy đủ |
| SCR-32 | Danh mục chức danh | TA | FR-21 | Mã, tên, thứ bậc dạng số, đơn vị áp dụng | List | Rút gọn |
| SCR-33 | Danh sách vai trò | TA | FR-22 | Vai trò hệ thống hiển thị khoá, số người đang giữ | List | Rút gọn |
| SCR-34 | Cấu hình vai trò và quyền | TA | FR-22 | Chọn tổ hợp trong 38 quyền gom theo 9 nhóm; không có nút tạo quyền mới | Form | Đầy đủ |
| SCR-35 | Danh sách nhân viên | TA | FR-23, FR-25 | Lọc theo đơn vị, chức danh, trạng thái; khoá và mở khoá | List | Đầy đủ |
| SCR-36 | Hồ sơ nhân viên | TA | FR-23, FR-24 | Tab thông tin và tab vai trò, đặt lại mật khẩu, xoá mềm | Form | Đầy đủ |
| SCR-37 | Nhận diện doanh nghiệp | TA | FR-27 | Logo, màu chủ đạo, tên hiển thị, xem trước tức thời | Form | Rút gọn |
| SCR-38 | Nhật ký hoạt động tenant | TA | FR-77 | Lọc theo thời gian, người thực hiện, loại thao tác; chỉ đọc | List | Rút gọn |

### Nhóm D — Mẫu đơn động

| ID | Tên màn hình | Role | FR liên quan | Chức năng chính | Loại | Mức |
|---|---|---|---|---|---|---|
| SCR-39 | Danh mục lĩnh vực | TA | FR-29 | Mã, tên, biểu tượng, thứ tự; chặn xoá khi có mẫu đơn tham chiếu | List | Rút gọn |
| SCR-40 | Danh sách mẫu đơn | TA | FR-30, FR-34, FR-35 | Lọc theo lĩnh vực, trạng thái, phiên bản; xuất bản, thu hồi, nhân bản | List | Đầy đủ |
| SCR-41 | Thông tin chung mẫu đơn | TA | FR-30, FR-40 | Mã, tên, mô tả, lĩnh vực, loại mẫu đơn, quy trình áp dụng | Form | Đầy đủ |
| SCR-42 | Trình dựng bố cục mẫu đơn | TA | FR-31, FR-32 | Kéo thả 7 kiểu trường, cấu hình ràng buộc và thông báo lỗi tuỳ biến | Builder | Đầy đủ |
| SCR-43 | Xem trước mẫu đơn | TA | FR-33 | Hiển thị đúng như người dùng cuối thấy, không tạo bản ghi nào | Form | Đầy đủ |
| SCR-44 | Lịch sử phiên bản mẫu đơn | TA | FR-35 | Danh sách phiên bản, số đơn neo vào từng phiên bản, so sánh cấu trúc | List | Đầy đủ |

### Nhóm E — Quy trình và phân công

| ID | Tên màn hình | Role | FR liên quan | Chức năng chính | Loại | Mức |
|---|---|---|---|---|---|---|
| SCR-45 | Danh sách quy trình | TA | FR-36 | Lọc theo trạng thái, số mẫu đơn đang tham chiếu | List | Rút gọn |
| SCR-46 | Cấu hình quy trình — danh sách bước | TA | FR-36, FR-37, FR-42 | Sắp thứ tự bước tối đa 7, kiểm tra hợp lệ trước khi xuất bản | Form | Đầy đủ |
| SCR-47 | Cấu hình chi tiết bước | TA | FR-37, FR-39 | Loại bước, cách xác định người xử lý, luật chọn, người dự phòng, thời hạn | Form | Đầy đủ |
| SCR-48 | Cấu hình điều kiện áp dụng bước | TA | FR-38 | Ba ô *trường · toán tử · giá trị* nối bằng VÀ hoặc HOẶC | Form | Đầy đủ |
| SCR-49 | Sơ đồ quy trình | TA | FR-41 | Tự sinh từ danh sách bước và điều kiện, chỉ xem | Diagram | Đầy đủ |

### Nhóm F — Đơn từ và xử lý

| ID | Tên màn hình | Role | FR liên quan | Chức năng chính | Loại | Mức |
|---|---|---|---|---|---|---|
| SCR-51 | Chọn mẫu đơn | NDNB | FR-43 | Duyệt theo lĩnh vực, tìm theo tên; chỉ thấy phiên bản đã xuất bản mới nhất | List | Đầy đủ |
| SCR-52 | Soạn đơn và sửa nháp | NDNB | FR-43, FR-44, FR-57 | Biểu mẫu dựng động; lưu nháp không kiểm ràng buộc, gửi thì kiểm đủ | Form | Đầy đủ |
| SCR-53 | Danh sách đơn | NDNB | FR-48, FR-61 | Ba tab: tôi gửi · chờ tôi xử lý · liên quan tới tôi; đánh dấu quá hạn | List | Đầy đủ |
| SCR-54 | Chi tiết đơn và dòng thời gian | NDNB | FR-49, FR-50, FR-52, FR-54, FR-57, FR-47, FR-58, FR-55 | Dữ liệu đơn và tiến độ từng bước; 8 hành động xử lý | Detail | Đầy đủ |
| SCR-55 | Hiệu chỉnh và gửi lại | NDNB | FR-53 | Sửa đơn bị trả về, hiện số lần còn lại, cảnh báo bước sẽ được tính lại | Form | Đầy đủ |
| SCR-56 | Đề nghị chờ tôi quyết định | NDNB | FR-55, FR-58 | Gộp đề nghị chuyển việc và đề nghị huỷ đơn | List | Đầy đủ |
| SCR-57 | Uỷ quyền phê duyệt | NDNB | FR-56 | Khai khoảng vắng mặt và người thay, chặn chồng lấn và vòng uỷ quyền | List | Đầy đủ |
| SCR-58 | Hàng đợi việc chung | NDNB | FR-39, FR-46 | Việc chưa có chủ của bước dùng luật hàng đợi, tự nhận việc | List | Đầy đủ |

### Nhóm H và I — Báo cáo tenant và trợ lý ảo

| ID | Tên màn hình | Role | FR liên quan | Chức năng chính | Loại | Mức |
|---|---|---|---|---|---|---|
| SCR-59 | Báo cáo đơn theo đơn vị, lĩnh vực, trạng thái | TA | FR-63, FR-67 | Lọc theo khoảng thời gian, xuất tệp bảng tính đúng bộ lọc đang hiển thị | Dashboard | Đầy đủ |
| SCR-60 | Báo cáo thời gian xử lý | TA | FR-64, FR-67 | Trung bình toàn đơn và theo người xử lý, tỷ lệ từ chối, tỷ lệ hiệu chỉnh | Dashboard | Đầy đủ |
| SCR-61 | Kho tài liệu tri thức | TA | FR-68 | Danh sách tài liệu, trạng thái đánh chỉ mục, lý do lỗi | List | Rút gọn |
| SCR-62 | Tải lên và phân quyền tài liệu | TA | FR-68, FR-69 | Tệp, mô tả, phạm vi truy cập theo đơn vị hoặc vai trò | Form | Đầy đủ |
| SCR-63 | Cấu hình khoá mô hình ngôn ngữ | TA | FR-70 | Khoá riêng của tenant hiển thị dạng che, mặc định dùng khoá nền tảng | Form | Rút gọn |
| SCR-64 | Hỏi đáp trợ lý ảo | NDNB | FR-71, FR-72, FR-73 | Hội thoại kèm trích dẫn nguồn, đánh giá hữu ích, chặn khi hết hạn mức | Chat | Đầy đủ |
| SCR-65 | Nhập nhân viên hàng loạt | TA | FR-80 | Tải tệp mẫu, tải lên, xem trước từng dòng kèm lỗi, xác nhận tạo tài khoản | Form | Đầy đủ |

## 13.3. Danh mục popup và modal có mã riêng

| Mã | Tên | Màn hình cha | FR |
|---|---|---|---|
| SCR-12-M1 | Xác nhận ngừng bán gói dịch vụ | SCR-12 | FR-01 |
| SCR-15-M1 | Đổi trạng thái vòng đời doanh nghiệp | SCR-15 | FR-03 |
| SCR-15-M2 | Chạy lại khởi tạo bị lỗi | SCR-15 | FR-02 |
| SCR-15-M3 | Xoá dữ liệu doanh nghiệp đã chấm dứt | SCR-15 | FR-03 |
| SCR-16-M1 | Cảnh báo hiện trạng vượt hạn mức gói mới | SCR-16 | FR-04 |
| SCR-17-M1 | Lập hoá đơn cho kỳ hợp đồng | SCR-17 | FR-05 |
| SCR-23-M1 | Xác nhận hai bước trước khi phục hồi | SCR-23 | FR-09 |
| SCR-31-M1 | Thêm và sửa đơn vị | SCR-31 | FR-20 |
| SCR-31-M2 | Xác nhận xoá đơn vị | SCR-31 | FR-20 |
| SCR-35-M1 | Khoá và mở khoá tài khoản | SCR-35 | FR-25 |
| SCR-36-M1 | Gán vai trò cho người dùng | SCR-36 | FR-24 |
| SCR-36-M2 | Đặt lại mật khẩu cho nhân viên | SCR-36 | FR-23 |
| SCR-36-M3 | Xác nhận xoá mềm nhân viên | SCR-36 | FR-23 |
| SCR-36-M4 | Xuất dữ liệu cá nhân của một nhân viên | SCR-36 | FR-79 |
| SCR-36-M5 | Ẩn danh dữ liệu cá nhân của một nhân viên | SCR-36 | FR-79 |
| SCR-40-M1 | Xuất bản mẫu đơn | SCR-40 | FR-34 |
| SCR-40-M2 | Thu hồi hoặc lưu trữ mẫu đơn | SCR-40 | FR-34 |
| SCR-40-M3 | Nhân bản mẫu đơn | SCR-40 | FR-34 |
| SCR-42-M1 | Thuộc tính và ràng buộc của trường | SCR-42 | FR-31, FR-32 |
| SCR-42-M2 | Cảnh báo trường đang bị điều kiện tham chiếu | SCR-42 | FR-31 |
| SCR-46-M1 | Kết quả kiểm tra hợp lệ trước khi xuất bản | SCR-46 | FR-42 |
| SCR-54-M1 | Duyệt hoặc hoàn tất bước | SCR-54 | FR-50 |
| SCR-54-M2 | Từ chối đơn | SCR-54 | FR-50 |
| SCR-54-M3 | Yêu cầu hiệu chỉnh | SCR-54 | FR-50 |
| SCR-54-M4 | Chuyển tiếp hoặc trình cấp trên | SCR-54 | FR-52 |
| SCR-54-M5 | Ghi đè người xử lý | SCR-54 | FR-54 |
| SCR-54-M6 | Thu hồi đơn | SCR-54 | FR-47 |
| SCR-54-M7 | Đề nghị huỷ đơn | SCR-54 | FR-58 |
| SCR-54-M8 | Xin chuyển việc được giao | SCR-54 | FR-55 |
| SCR-56-M1 | Chấp thuận đề nghị | SCR-56 | FR-55, FR-58 |
| SCR-56-M2 | Từ chối đề nghị kèm lý do | SCR-56 | FR-55, FR-58 |

**Tổng: 31 popup có mã riêng.**

## 13.4. Khuôn CRUD chuẩn

> Áp dụng cho mọi màn hình đánh dấu **Rút gọn** ở mục 13.2. Các màn hình đó chỉ viết mục **a**, **d**, **e** và **h**; ba mục **b**, **c**, **f**, **g** lấy theo khuôn dưới đây, và chỉ ghi lại phần **ngoại lệ** nếu có.

**b. Điều kiện truy cập chuẩn**

1. Đã đăng nhập, mã thông báo còn hiệu lực.
2. Có quyền xem tương ứng ghi ở mục a. Không có → SCR-09 với thông điệp MSG-30.
3. Mô-đun chứa màn hình nằm trong gói dịch vụ của tenant (FR-75). Không có → SCR-09 với MSG-31.
4. Tenant ở trạng thái `ACTIVE`. Trạng thái khác → bị chặn ngay từ SCR-02 (BR-11).

**c. Bố cục chuẩn**

```
┌──────────────────────────────────────────────────────────────┐
│ SCR-08  Thanh điều hướng · nhận diện tenant · 🔔 · 🌐 · 👤   │
├──────────────────────────────────────────────────────────────┤
│  Đường dẫn phân cấp  ›  Tên màn hình                         │
│                                                              │
│  [ 🔍 Tìm theo mã hoặc tên   ]  [Bộ lọc ▾]      [+ Thêm mới]│
├──────────────────────────────────────────────────────────────┤
│  □ │ Mã     │ Tên            │ … │ Trạng thái │ Thao tác    │
│  □ │ ...    │ ...            │   │  ●  Hiệu lực│ ✏  🗑        │
│  □ │ ...    │ ...            │   │  ○  Ngừng   │ ✏  🗑        │
├──────────────────────────────────────────────────────────────┤
│  Tổng N bản ghi          ‹ 1 2 3 ›        [20 ▾] dòng/trang │
└──────────────────────────────────────────────────────────────┘
```

Biểu mẫu Thêm và Sửa mở dưới dạng panel trượt bên phải hoặc hộp thoại giữa màn hình; nút **Lưu** và **Huỷ** neo ở đáy panel, luôn nhìn thấy khi cuộn.

**f. Trạng thái màn hình chuẩn**

| Trạng thái | Hiển thị |
|---|---|
| **Đang tải** | Khung xương của bảng, giữ nguyên chiều cao để bố cục không nhảy. Quá 10 giây → chuyển sang trạng thái lỗi kèm nút *Thử lại* |
| **Rỗng do chưa có dữ liệu** | Hình minh hoạ nhạt, một câu mô tả màn hình dùng để làm gì, và nút hành động chính. Ví dụ: *"Chưa có chức danh nào. Khai chức danh để xác định người xử lý theo cấp bậc."* |
| **Rỗng do bộ lọc** | *"Không có bản ghi nào khớp bộ lọc hiện tại."* kèm nút **Xoá bộ lọc** — khác hẳn trạng thái trên |
| **Lỗi tải dữ liệu** | MSG-50 kèm nút *Thử lại*; giữ nguyên bộ lọc người dùng đã chọn |
| **Lỗi dữ liệu nhập** | **MSG-58** ở đầu biểu mẫu kèm lỗi dưới từng ô máy chủ trả về; giữ nguyên dữ liệu đã nhập |
| **Lỗi khi ghi** | **MSG-59** kèm mã tham chiếu để báo hỗ trợ; dữ liệu đã nhập giữ nguyên, không ghi dở dang |
| **Đối tượng vừa đổi trạng thái** | Người khác vừa đổi trạng thái bản ghi nên thao tác không còn áp dụng → **MSG-34**, tải lại bản ghi |
| **Không có quyền xem** | Không render bảng. Chuyển sang SCR-09 với MSG-30 |
| **Chỉ có quyền xem, không có quyền sửa** | Bảng hiển thị bình thường; nút *Thêm mới*, *Sửa*, *Xoá* **không render** (không phải vô hiệu hoá) |

**g. Phân trang, sắp xếp, tìm kiếm chuẩn**

| Nội dung | Quy ước |
|---|---|
| Phân trang | Mặc định 20 dòng mỗi trang; chọn được 20 / 50 / 100. Số trang hiển thị ở đáy bảng |
| Sắp xếp | Nhấp tiêu đề cột để đảo chiều; mặc định theo cột thứ tự hiển thị nếu có, nếu không thì theo ngày tạo giảm dần |
| Tìm kiếm | Một ô duy nhất, tìm đồng thời trên **mã** và **tên**, không phân biệt hoa thường và không phân biệt dấu. Áp dụng sau 400 ms kể từ lần gõ cuối |
| Bộ lọc | Hiện dưới dạng thẻ có thể gỡ từng cái; số bộ lọc đang bật hiển thị cạnh nút *Bộ lọc* |
| Giữ trạng thái | Bộ lọc, trang hiện tại và thứ tự sắp xếp được giữ khi người dùng mở một bản ghi rồi quay lại |

## 13.5. Thống kê

**Theo role** *(đếm theo cột **Role** của bảng 13.2; một màn hình dùng chung bởi nhiều role được đếm ở mỗi role)*

| Role | Số màn hình | Danh sách |
|---|---|---|
| **System Admin** | **24** | SCR-01, 03, 04, 05, 07, 08, 09, 10, 11, 12, 13, 14, 15, 16, 17, 18, 21, 22, 23, 24, 25, 26, 27, 28 |
| **Tenant Admin** | **39** | SCR-02, 03, 04, 05, 06, 07, 08, 09, 19, 20, 28, **65**, **66**, và toàn bộ nhóm C (29→38), D (39→44), E (45→49), H (59, 60), I (61→63) |
| **Người dùng nội bộ** | **18** | SCR-02, 03, 04, 05, 06, 07, 08, 09, 29, 51, 52, 53, 54, 55, 56, 57, 58, 64 |

> ⚠️ **Cách đọc con số của Tenant Admin.** Cột *Role* ở bảng 13.2 ghi **actor chủ đạo** của màn hình, không phải danh sách đầy đủ người truy cập được. Vai trò *Quản trị doanh nghiệp* giữ **đủ 38 quyền**, trong đó có `TICKET_CREATE`, `TICKET_VIEW_ALL`, `TICKET_PROCESS`… nên **Tenant Admin truy cập được cả 9 màn hình ghi Role = NDNB** (SCR-51 → SCR-58 và SCR-64). Tính theo quyền thực tế: **Tenant Admin dùng được 48/65 màn hình**. Điều kiện hiển thị thật của từng nút luôn phát biểu theo **mã quyền**, không theo tên vai trò — xem mục 11.2.
>
> Ba con số 24 · 39 · 18 **không cộng lại thành 65** vì 6 màn hình dùng chung cả ba role (SCR-03, 04, 05, 07, 08, 09) — mỗi màn thừa 2 lượt đếm — cộng thêm 4 màn hình dùng chung đúng hai role: **SCR-28** (SA và TA) và **SCR-02, SCR-06, SCR-29** (TA và NDNB). Phép kiểm: 24 + 39 + 18 = 81; 81 − 65 = 16 = 6×2 + 4×1. Các màn hình nhóm F (SCR-51 → SCR-58) ở bảng 13.2 chỉ ghi Role = NDNB, không tính vào cột Tenant Admin.

**Theo loại màn hình**

| Loại | Số lượng | Màn hình |
|---|---|---|
| List | 25 | Danh sách có lọc và phân trang |
| Form | 23 | Biểu mẫu nhập liệu |
| Detail | 6 | SCR-09, 15, 18, 20, 28, 54 |
| Dashboard | 6 | SCR-10, 26, 27, 29, 59, 60 |
| Diagram | 2 | SCR-31 sơ đồ tổ chức · SCR-49 sơ đồ quy trình |
| Builder | 1 | SCR-42 trình dựng bố cục mẫu đơn |
| Chat | 1 | SCR-64 hỏi đáp trợ lý ảo |
| Layout | 1 | SCR-08 khung ứng dụng dùng chung |
| **Tổng** | **65** | Cộng thêm **31 popup** có mã riêng |

**Theo mức đặc tả**

| Mức | Số lượng | Màn hình |
|---|---|---|
| **Đầy đủ 8 mục a→h** | **48** | Toàn bộ màn hình còn lại |
| **Rút gọn theo Khuôn CRUD chuẩn** *(mục 13.4)* | **17** | SCR-03, 04, 05, 06, 11, 20, 24, 25, 27, 32, 33, 37, 38, 39, 45, 61, 63 |

> Màn hình mức **Rút gọn** vẫn viết đủ mục **a** (thông tin chung), **d** (bảng trường dữ liệu), **e** (bảng hành động) và **h** (điều hướng). Bốn mục **b, c, f, g** lấy theo Khuôn CRUD chuẩn ở mục 13.4, và mỗi màn hình ghi rõ phần **ngoại lệ** của riêng nó.

**Theo phân hệ và giai đoạn triển khai** *(đối chiếu lộ trình 5 giai đoạn ở `01-requirements.md` Phụ lục C.2)*

| Phân hệ | Số màn hình | Ưu tiên chủ đạo |
|---|---|---|
| 0 — Chung và xác thực | 9 | M |
| A — Quản trị nền tảng | 20 | M, một phần S *(gồm SCR-66 của Tenant Admin)* |
| C — Tổ chức và phân quyền | 11 | M |
| D — Mẫu đơn động | 6 | M |
| E — Quy trình và phân công | 5 | M, riêng SCR-49 là C |
| F — Đơn từ và xử lý | 8 | M, riêng SCR-56 và SCR-58 là S |
| H — Báo cáo tenant | 2 | S |
| I — Trợ lý ảo | 4 | C — giai đoạn cuối |

---

# 14. ĐẶC TẢ CHI TIẾT TỪNG MÀN HÌNH

## 14.0. Quy ước đọc mục này

| Nội dung | Quy ước |
|---|---|
| **Cột "Bắt buộc"** | ✅ bắt buộc · ⬜ tuỳ chọn · 🔒 chỉ đọc |
| **Cột "Nguồn dữ liệu"** | Tên bảng và cột theo `06` §3. Giá trị tính toán ghi *(dẫn xuất)* |
| **Cột "Validation"** | Ghi đủ: độ dài nhỏ nhất và lớn nhất · biểu thức định dạng · khoảng giá trị · ràng buộc duy nhất · ràng buộc liên trường |
| **Mã thông báo** | `MSG-xx` tra ở mục 15 · `MAIL-xx` và `NOTI-xx` tra ở mục 16 |
| **Màn hình mức Rút gọn** | Chỉ viết mục a, d, e, h. Các mục b, c, f, g lấy theo **Khuôn CRUD chuẩn** ở mục 13.4, phần ngoại lệ được ghi rõ |
| **Độ rộng tối thiểu** | Mọi màn hình hoạt động đúng từ 1280 px. Các màn hình đánh dấu 📱 phải hoạt động đúng từ 360 px (NFR-30) |

---

## 14.1. NHÓM 0 — CHUNG VÀ XÁC THỰC

---

### SCR-01 — Đăng nhập nền tảng

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-01 |
| **Tên** | Đăng nhập nền tảng |
| **Role truy cập** | System Admin |
| **Quyền yêu cầu** | Không — đây là cửa vào |
| **FR / UC** | FR-12, FR-18 · UC-B01 |
| **Mục đích** | Xác thực quản trị viên nền tảng trên Master DB. **Luồng hoàn toàn tách biệt** với đăng nhập tenant: hai tập tài khoản nằm ở hai vùng dữ liệu khác nhau (BR-13) |

**b. Điều kiện truy cập**

1. Không yêu cầu đăng nhập trước.
2. Truy cập tại địa chỉ riêng của trang quản trị nền tảng, **không chứa mã tenant**.
3. Nếu phiên đăng nhập nền tảng còn hiệu lực → chuyển thẳng tới SCR-10.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────┐
│                                                      │
│                  [Logo nền tảng]                     │
│              QUẢN TRỊ NỀN TẢNG                       │
│                                                      │
│   Tên đăng nhập                                      │
│   ┌────────────────────────────────────────────┐     │
│   └────────────────────────────────────────────┘     │
│   Mật khẩu                                           │
│   ┌────────────────────────────────────┬─────┐       │
│   └────────────────────────────────────┴ 👁  ┘       │
│                                                      │
│   ⚠ [Vùng thông báo lỗi — MSG-10 / MSG-11]          │
│                                                      │
│   ┌────────────────────────────────────────────┐     │
│   │              ĐĂNG NHẬP                     │     │
│   └────────────────────────────────────────────┘     │
│                                    Quên mật khẩu?    │
│                                                      │
│   🌐 Tiếng Việt ▾                                    │
└──────────────────────────────────────────────────────┘
```

Một cột, canh giữa, rộng tối đa 420 px. **Không có** liên kết đăng ký, không có liên kết sang khu vực tenant — nhấn mạnh bằng hình ảnh rằng đây là hai thế giới tách biệt.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tên đăng nhập | Ô nhập một dòng | ✅ | Chuỗi | 3–50 ký tự; `^[a-zA-Z0-9._-]+$`; cắt khoảng trắng đầu cuối | Rỗng | `system_admins.username` |
| Mật khẩu | Ô nhập mật khẩu có nút hiện/ẩn | ✅ | Chuỗi | 8–100 ký tự; không kiểm tra độ mạnh ở đây, chỉ kiểm khi đặt mật khẩu | Rỗng | `system_admins.password_hash` *(đối chiếu, không hiển thị)* |
| Ngôn ngữ | Danh sách chọn | ⬜ | Liệt kê | `vi` hoặc `en` | `vi` | Lưu ở trình duyệt, chưa đăng nhập nên chưa có hồ sơ |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Đăng nhập** | Luôn hiện; vô hiệu hoá khi một trong hai ô trống | Đối chiếu tài khoản trên Master DB; kiểm tra `status = ACTIVE` và `locked_until` | Vào SCR-10; ghi `system_audit_logs` hành động `LOGIN`; cập nhật `last_login_at` | Sai tài khoản hoặc mật khẩu → **MSG-10** (không nói rõ sai cái nào); tài khoản `INACTIVE` → **MSG-12**; đang khoá tạm → **MSG-11** kèm số phút còn lại |
| **Nhấn Enter trong ô mật khẩu** | Luôn | Như nút Đăng nhập | | |
| **Quên mật khẩu?** | Luôn | Chuyển SCR-03 ở chế độ phạm vi nền tảng | Mở SCR-03 | — |
| **Hiện/ẩn mật khẩu** | Luôn | Đổi kiểu hiển thị ô mật khẩu | | |
| *(Nền)* **Đếm số lần sai** | Sau mỗi lần xác thực thất bại | `failed_login_attempts + 1`; đủ 5 lần → đặt `locked_until` = hiện tại + 15 phút. Đăng nhập đúng → đặt lại bộ đếm về 0 (FR-18) | | |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang xác thực | Nút chuyển sang trạng thái đang xử lý, vô hiệu hoá cả hai ô nhập, không cho bấm lần hai |
| Rỗng | Không áp dụng |
| Lỗi kết nối máy chủ | **MSG-50** dưới biểu mẫu, giữ nguyên tên đăng nhập đã gõ, xoá ô mật khẩu |
| Không có quyền | Không áp dụng — đây là cửa vào |
| Vượt giới hạn tần suất | **MSG-17** — đếm ngược theo số giây máy chủ trả về, khoá nút tới khi hết đếm rồi tự bật lại |
| Tài khoản người dùng tenant gõ nhầm vào đây | **MSG-10** như mọi trường hợp sai khác. **Không được** gợi ý *"tài khoản này thuộc doanh nghiệp X"* — làm vậy là tiết lộ sự tồn tại của tenant (BR-13) |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng**

| Chiều | Màn hình |
|---|---|
| **Đến từ** | Địa chỉ trực tiếp · SCR-04 sau khi đặt lại mật khẩu thành công · SCR-08 sau khi đăng xuất khỏi phạm vi nền tảng |
| **Đi tới** | SCR-10 khi thành công · SCR-03 khi quên mật khẩu |

---

### SCR-02 — Đăng nhập tenant 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-02 |
| **Tên** | Đăng nhập tenant |
| **Role truy cập** | Tenant Admin, Người dùng nội bộ |
| **Quyền yêu cầu** | Không |
| **FR / UC** | FR-13, FR-18, FR-03 · UC-B02 |
| **Mục đích** | Xác định tenant từ địa chỉ, kết nối đúng vùng dữ liệu, xác thực người dùng và cấp mã thông báo **chứa mã tenant**; tập quyền tra lại ở mỗi yêu cầu, không nằm trong mã thông báo (CH-13). Đây là **ngoại lệ duy nhất** trong toàn Hệ thống được phép đọc mã tenant từ địa chỉ; sau bước này mã tenant chỉ lấy từ mã thông báo (BR-16, mục 2.2.4) |

**b. Điều kiện truy cập**

1. Không yêu cầu đăng nhập trước.
2. Địa chỉ phải chứa **mã tenant hợp lệ**. Mã không tồn tại → SCR-09 với MSG-32; **không được** phân biệt *"mã sai"* với *"tenant tồn tại nhưng đã chấm dứt"* trước khi xác thực.
3. Trạng thái tenant được kiểm tra **sau khi mật khẩu đúng** (BR-11) — xem mục e.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────┐
│              [Logo doanh nghiệp]                     │
│              CÔNG TY TNHH AN PHÁT                    │
│              anphat                                  │
│                                                      │
│   Tên đăng nhập                                      │
│   ┌────────────────────────────────────────────┐     │
│   └────────────────────────────────────────────┘     │
│   Mật khẩu                                           │
│   ┌────────────────────────────────────┬─────┐       │
│   └────────────────────────────────────┴ 👁  ┘       │
│                                                      │
│   ⚠ [MSG-10 / MSG-11 / MSG-13 / MSG-14 / MSG-15]    │
│                                                      │
│   ┌────────────────────────────────────────────┐     │
│   │              ĐĂNG NHẬP                     │     │
│   └────────────────────────────────────────────┘     │
│                                    Quên mật khẩu?    │
│   🌐 Tiếng Việt ▾                                    │
└──────────────────────────────────────────────────────┘
```

Logo, tên và màu chủ đạo lấy theo nhận diện của đúng tenant trong địa chỉ (FR-27). Chưa cấu hình nhận diện → dùng bộ mặc định của nền tảng, **không để trống**.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã tenant | 🔒 đọc từ địa chỉ, hiển thị dưới tên doanh nghiệp | 🔒 | Chuỗi | 3–30 ký tự; `^[a-z0-9][a-z0-9-]*$` | Từ địa chỉ | `tenants.tenant_code` |
| Tên doanh nghiệp | 🔒 nhãn | 🔒 | Chuỗi | — | — | `tenants.tenant_name` |
| Tên đăng nhập | Ô nhập một dòng | ✅ | Chuỗi | 3–50 ký tự; `^[a-zA-Z0-9._-]+$`. **Chỉ duy nhất trong phạm vi tenant** — hai tenant được phép có cùng tên đăng nhập (BR-14) | Rỗng | `users.username` |
| Mật khẩu | Ô nhập mật khẩu | ✅ | Chuỗi | 8–100 ký tự | Rỗng | `users.password_hash` *(đối chiếu)* |
| Ngôn ngữ | Danh sách chọn | ⬜ | Liệt kê | `vi` hoặc `en` | `vi` — cố định ở phiên bản này, như `tenant_settings.default_language` | Sau khi đăng nhập lấy theo `users.language` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Đăng nhập** | Luôn; vô hiệu khi ô trống | 1. Tra tenant theo mã · 2. Kết nối đúng vùng dữ liệu · 3. Đối chiếu tài khoản · 4. **Sau khi mật khẩu đúng** mới kiểm trạng thái tenant | Cấp mã thông báo chứa mã tenant; `users.must_change_password = true` → SCR-05; ngược lại → SCR-29. Ghi `tenant_audit_logs` hành động `LOGIN` | Sai tài khoản/mật khẩu → **MSG-10**; tài khoản `LOCKED` → **MSG-12**; đang khoá tạm do dò mật khẩu → **MSG-11**; tenant `SUSPENDED` → **MSG-13**; tenant `EXPIRED` → **MSG-14**; tenant `TERMINATED` → **MSG-15**; chưa tới `tenants.effective_date` → **MSG-18** nêu ngày bắt đầu |
| **Quên mật khẩu?** | Luôn | Chuyển SCR-03 kèm mã tenant hiện tại | Mở SCR-03 | — |
| *(Nền)* **Chống dò mật khẩu** | Sau mỗi lần thất bại | Như SCR-01, áp trên `users.failed_login_attempts` và `users.locked_until` (FR-18) | | |
| *(Nền)* **Tự chuyển tenant hết hạn** | Khi có người truy cập | Ngày hiện tại vượt `tenants.expire_date` → trạng thái chuyển `EXPIRED` trước khi trả kết quả (BR-85) | | |

> **Điểm bắt buộc phân biệt.** MSG-13, MSG-14, MSG-15 nêu rõ nguyên nhân **thuộc về trạng thái doanh nghiệp**, không phải sai mật khẩu (BR-11, FR-13 kịch bản 3). Nếu gộp chung vào MSG-10, người dùng sẽ đi đổi mật khẩu vô ích và Tenant Admin không biết phải liên hệ gia hạn.

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang xác thực | Như SCR-01 |
| Mã tenant không tồn tại | SCR-09 với **MSG-32**, dùng nhận diện mặc định của nền tảng |
| Lỗi kết nối vùng dữ liệu tenant | **MSG-51** — *"Không kết nối được tới dữ liệu doanh nghiệp. Vui lòng thử lại sau."* Không hiển thị bất kỳ thông tin kỹ thuật nào về máy chủ hay tên cơ sở dữ liệu (NFR-27) |
| Vượt giới hạn tần suất | **MSG-17** — đếm ngược theo số giây máy chủ trả về, khoá nút tới khi hết đếm rồi tự bật lại |
| Không có quyền | Không áp dụng |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng**

| Chiều | Màn hình |
|---|---|
| **Đến từ** | Địa chỉ trực tiếp · liên kết trong thư thông báo tài khoản (MAIL-07) · SCR-04 · SCR-08 sau khi đăng xuất |
| **Đi tới** | SCR-29 khi thành công · SCR-05 khi buộc đổi mật khẩu lần đầu · SCR-03 khi quên mật khẩu · SCR-09 khi mã tenant sai |

---

### SCR-03 — Quên mật khẩu *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-03 |
| **Role truy cập** | Tất cả, chưa đăng nhập |
| **FR / UC** | FR-16 · UC-B05 |
| **Mục đích** | Nhận địa chỉ thư và gửi liên kết đặt lại mật khẩu **có thời hạn, dùng một lần**. Dùng chung cho cả hai phạm vi; phạm vi được xác định bởi màn hình gọi tới |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Phạm vi | 🔒 ẩn | 🔒 | Liệt kê | `PLATFORM` hoặc `TENANT` | Theo màn hình gọi tới | — |
| Mã tenant | 🔒 nhãn, chỉ hiện khi phạm vi là tenant | 🔒 | Chuỗi | — | Từ SCR-02 | `tenants.tenant_code` |
| Địa chỉ thư điện tử | Ô nhập | ✅ | Chuỗi | 6–100 ký tự; định dạng thư điện tử hợp lệ; cắt khoảng trắng; chuyển chữ thường | Rỗng | `users.email` hoặc `system_admins.email` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Gửi liên kết đặt lại** | Luôn | Sinh mã ngẫu nhiên, **chỉ lưu bản băm** vào `reset_token_hash` — mã thô chỉ nằm trong liên kết của thư; đặt `reset_token_expiry` = hiện tại + 30 phút, gửi **MAIL-02** | **MSG-20** — *"Nếu địa chỉ này có trong Hệ thống, chúng tôi đã gửi liên kết đặt lại mật khẩu. Vui lòng kiểm tra hộp thư."* | Dịch vụ thư lỗi → vẫn hiển thị **MSG-20**, ghi nhật ký lỗi gửi thư (BR-70) |
| **Quay lại đăng nhập** | Luôn | Về SCR-01 hoặc SCR-02 theo phạm vi | | |

> ⚠️ **Địa chỉ thư không tồn tại vẫn hiển thị đúng MSG-20 đó** (FR-16 kịch bản 4). Hiển thị *"địa chỉ không tồn tại"* sẽ cho phép người ngoài dò xem ai có tài khoản trong Hệ thống. Thời gian phản hồi của hai trường hợp phải tương đương nhau.

**Ngoại lệ so với Khuôn CRUD chuẩn:** không có bảng, không phân trang. Trạng thái *đang gửi* khoá nút trong 5 giây để tránh gửi liên tiếp. Vượt giới hạn tần suất → **MSG-17**, đếm ngược theo số giây máy chủ trả về rồi tự bật lại nút.

**h. Điều hướng** — Đến từ SCR-01, SCR-02. Đi tới SCR-01 hoặc SCR-02; người dùng mở SCR-04 từ liên kết trong thư.

---

### SCR-04 — Đặt lại mật khẩu *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-04 |
| **Role truy cập** | Tất cả, mở bằng liên kết trong thư |
| **FR / UC** | FR-16 · UC-B05 |
| **Mục đích** | Đặt mật khẩu mới bằng mã dùng một lần |

**Điều kiện truy cập *(ngoại lệ so với khuôn chuẩn)*:** địa chỉ phải chứa mã đặt lại hợp lệ. Mã sai → **MSG-21**; quá 30 phút → **MSG-22**; đã dùng rồi → **MSG-23**. Cả ba trường hợp đều hiện nút *Yêu cầu liên kết mới* dẫn về SCR-03. Vượt giới hạn tần suất → **MSG-17** đếm ngược rồi tự bật lại nút.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã đặt lại | 🔒 ẩn | 🔒 | Chuỗi | Bản băm của mã phải khớp `reset_token_hash` còn hiệu lực | Từ địa chỉ | `users.reset_token_hash` / `system_admins.reset_token_hash` |
| Mật khẩu mới | Ô nhập mật khẩu kèm thanh đo độ mạnh | ✅ | Chuỗi | **≥ 8 ký tự, có ít nhất một chữ cái và một chữ số** (BR-15); tối đa 100 ký tự; không trùng mật khẩu hiện tại | Rỗng | `users.password_hash` |
| Xác nhận mật khẩu mới | Ô nhập mật khẩu | ✅ | Chuỗi | Phải trùng khít ô trên | Rỗng | — |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Đặt mật khẩu mới** | Luôn; vô hiệu khi chưa đủ ràng buộc | Băm mật khẩu, xoá `reset_token_expiry` và **giữ `reset_token_hash` làm dấu đã dùng** — mở lại liên kết báo đúng **MSG-23** thay vì MSG-21 (FR-16 kịch bản 3), đặt `failed_login_attempts = 0` và `locked_until = null`, đặt `must_change_password = false` | **MSG-24** rồi chuyển SCR-01 hoặc SCR-02 sau 3 giây; ghi nhật ký | Mật khẩu không đủ mạnh → **MSG-25** nêu rõ điều kiện còn thiếu; hai ô không khớp → **MSG-26** |

**h. Điều hướng** — Đến từ liên kết trong MAIL-02. Đi tới SCR-01 hoặc SCR-02; SCR-03 khi mã hết hạn.

---

### SCR-05 — Đổi mật khẩu *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-05 |
| **Role truy cập** | Tất cả, đã đăng nhập |
| **FR / UC** | FR-15 · UC-B04 |
| **Mục đích** | Người dùng tự đổi mật khẩu. Có **hai biến thể**: (1) chủ động đổi từ menu tài khoản, (2) **bắt buộc đổi** khi `users.must_change_password = true` ở lần đăng nhập đầu |

**Ngoại lệ so với khuôn chuẩn:** ở biến thể bắt buộc, màn hình hiện toàn màn hình, **không có** nút Huỷ, **không có** thanh điều hướng SCR-08, và mọi cố gắng đi tới màn hình khác đều bị đưa trở lại đây.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mật khẩu hiện tại | Ô nhập mật khẩu | ✅ | Chuỗi | 8–100 ký tự; phải khớp mật khẩu đang lưu | Rỗng | `users.password_hash` *(đối chiếu)* |
| Mật khẩu mới | Ô nhập mật khẩu kèm thanh đo độ mạnh | ✅ | Chuỗi | **≥ 8 ký tự, có ít nhất một chữ cái và một chữ số** (BR-15); ≤ 100 ký tự; khác mật khẩu hiện tại | Rỗng | `users.password_hash` |
| Xác nhận mật khẩu mới | Ô nhập mật khẩu | ✅ | Chuỗi | Trùng khít ô trên | Rỗng | — |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Đổi mật khẩu** | Luôn | Đối chiếu mật khẩu cũ, băm mật khẩu mới, đặt `must_change_password = false` | **MSG-24**; biến thể bắt buộc → chuyển SCR-29; biến thể chủ động → ở lại kèm thông báo | Sai mật khẩu cũ → **MSG-27**, **không** tiết lộ mật khẩu đúng là gì; không đủ mạnh → **MSG-25**; hai ô mật khẩu mới không khớp → **MSG-26** |
| **Huỷ** | Chỉ ở biến thể chủ động | Quay lại màn hình trước | | |

**h. Điều hướng** — Đến từ SCR-08 menu tài khoản, hoặc tự động từ SCR-02 khi buộc đổi. Đi tới màn hình trước đó hoặc SCR-29.

---

### SCR-06 — Hồ sơ cá nhân *(Rút gọn)* 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-06 |
| **Role truy cập** | Tenant Admin, Người dùng nội bộ |
| **Quyền yêu cầu** | Chỉ cần đã đăng nhập |
| **FR / UC** | FR-17, FR-78 · UC-B06 |
| **Mục đích** | Xem thông tin cá nhân và cập nhật **các trường được phép sửa**. Đơn vị và chức danh thuộc thẩm quyền của `USER_EDIT` trên SCR-36, ở đây luôn chỉ đọc (BR-24) |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Ảnh đại diện | Tải tệp kèm khung xem trước | ⬜ | Tệp | Đuôi `jpg`, `jpeg`, `png`; tối đa 2 MB; cạnh ngắn ≥ 100 px | Chữ cái đầu của họ tên trên nền màu | `users.avatar_url` |
| Tên đăng nhập | Nhãn | 🔒 | Chuỗi | — | — | `users.username` |
| Họ và tên | Ô nhập | 🔒 | Chuỗi | — | — | `users.full_name` |
| Địa chỉ thư điện tử | Nhãn | 🔒 | Chuỗi | — | — | `users.email` |
| Số điện thoại | Ô nhập | ⬜ | Chuỗi | 9–20 ký tự; `^[0-9+().\s-]+$` | Giá trị hiện tại | `users.phone` |
| Giới tính | Danh sách chọn | ⬜ | Liệt kê | `MALE`, `FEMALE`, `OTHER` | Giá trị hiện tại | `users.gender` |
| Ngày sinh | Chọn ngày | ⬜ | Ngày | Từ 16 đến 100 tuổi tính tới hôm nay | Giá trị hiện tại | `users.dob` |
| Đơn vị | Nhãn | 🔒 | Chuỗi | — | — | `departments.dept_name` qua `users.department_id` |
| Chức danh | Nhãn | 🔒 | Chuỗi | — | — | `positions.position_name` qua `users.position_id` |
| Vai trò đang giữ | Danh sách thẻ, chỉ đọc | 🔒 | Danh sách | — | — | `roles.role_name` qua `user_roles` |
| Ngôn ngữ giao diện | Danh sách chọn | ✅ | Liệt kê | `vi` hoặc `en` | `users.language` | `users.language` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lưu thay đổi** | Khi có ít nhất một trường đổi | Cập nhật các trường được phép sửa | **MSG-01**; hiển thị giá trị mới ngay | Sai định dạng → lỗi hiện dưới đúng ô đó |
| **Đổi ngôn ngữ** | Luôn | Cập nhật `users.language` và áp dụng **ngay lập tức** | Toàn bộ nhãn và thông báo chuyển ngôn ngữ **không cần đăng nhập lại** (FR-78, NFR-26). Nội dung do tenant nhập giữ nguyên ngôn ngữ gốc (OS-09) | — |
| **Đổi mật khẩu** | Luôn | Chuyển SCR-05 | | |
| **Xoá ảnh đại diện** | Khi đã có ảnh | Đặt `avatar_url = null` | Quay về hiển thị chữ cái đầu | — |

**h. Điều hướng** — Đến từ SCR-08 menu tài khoản. Đi tới SCR-05.

---

### SCR-07 — Trung tâm thông báo 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-07 |
| **Tên** | Trung tâm thông báo |
| **Role truy cập** | Tất cả, đã đăng nhập |
| **Quyền yêu cầu** | Chỉ cần đã đăng nhập; chỉ thấy thông báo của chính mình |
| **FR / UC** | FR-59, FR-61 · UC-G01, UC-G03 |
| **Mục đích** | Một nơi duy nhất để người dùng biết có việc gì liên quan tới mình. **Mọi sự kiện có gửi thư đều phải có bản thông báo ở đây**; thư điện tử chỉ là kênh bổ sung (BR-68) |

**b. Điều kiện truy cập**

1. Đã đăng nhập.
2. Không cần quyền nào — nhưng chỉ đọc được bản ghi có `notifications.user_id` bằng chính mình.
3. Có ở cả hai phạm vi: người dùng tenant xem thông báo nghiệp vụ, System Admin xem cảnh báo nền tảng.

**c. Bố cục**

Hai hình thái dùng chung một nguồn dữ liệu:

*Bảng thả xuống từ chuông trên SCR-08* — 10 thông báo mới nhất.

```
        🔔 (7)
        ┌─────────────────────────────────────────────┐
        │ Thông báo            [Đánh dấu tất cả đã đọc]│
        ├─────────────────────────────────────────────┤
        │ ● 📥 Bạn được giao xử lý đơn NP-202609-0042 │
        │      Nguyễn Văn A · 5 phút trước            │
        │ ● ⏰ Đơn TU-202609-0007 sắp quá hạn         │
        │      Còn 3 giờ · 1 giờ trước                │
        │ ○ ✅ Đơn NP-202609-0039 đã được duyệt       │
        │      Trần Thị B · hôm qua                   │
        ├─────────────────────────────────────────────┤
        │            Xem tất cả thông báo →           │
        └─────────────────────────────────────────────┘
```

*Trang đầy đủ SCR-07* — danh sách có bộ lọc, phân trang, đánh dấu hàng loạt. Dòng chưa đọc có nền nhạt và chấm tròn đặc ở đầu dòng.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Biểu tượng loại | Biểu tượng | 🔒 | Liệt kê | 13 giá trị của `NotificationType` | — | `notifications.type` |
| Tiêu đề | Nhãn đậm | 🔒 | Chuỗi | ≤ 200 ký tự | — | `notifications.title` |
| Nội dung | Nhãn, cắt sau 2 dòng ở bảng thả xuống | 🔒 | Chuỗi | ≤ 1000 ký tự | — | `notifications.content` |
| Thời điểm | Nhãn, dạng tương đối dưới 7 ngày rồi chuyển sang ngày giờ cụ thể | 🔒 | Ngày giờ | — | — | `notifications.created_at` |
| Đã đọc | Chấm tròn ở đầu dòng | 🔒 | Luận lý | — | `false` | `notifications.is_read` |
| Đối tượng liên quan | Toàn dòng có thể nhấp | 🔒 | Chuỗi | Rỗng thì dòng không nhấp được | — | `notifications.link` |
| Bộ lọc loại | Danh sách chọn nhiều | ⬜ | Liệt kê | Trong 13 giá trị `NotificationType` | Tất cả | `notifications.type` |
| Bộ lọc trạng thái đọc | Nhóm nút chọn | ⬜ | Liệt kê | Tất cả · Chưa đọc · Đã đọc | Tất cả | `notifications.is_read` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Nhấp vào một thông báo** | Khi `link` khác rỗng | Đặt `is_read = true`, mở đối tượng liên quan | Mở thẳng SCR-54 với đúng đơn, hoặc màn hình tương ứng; số chưa đọc giảm 1 | Đối tượng đã bị xoá hoặc không còn quyền xem → **MSG-33**, thông báo vẫn được đánh dấu đã đọc |
| **Đánh dấu đã đọc** | Trên dòng chưa đọc, khi rê chuột | Đặt `is_read = true` | Dòng đổi kiểu hiển thị, số chưa đọc giảm | — |
| **Đánh dấu tất cả đã đọc** | Khi số chưa đọc > 0 | Đặt `is_read = true` cho toàn bộ thông báo của người dùng | Chỉ báo chuông về 0 | — |
| **Xem tất cả thông báo** | Trên bảng thả xuống | Mở SCR-07 | | |
| *(Nền)* **Cập nhật số chưa đọc** | Liên tục khi đang mở ứng dụng | Đếm `notifications` của người dùng có `is_read = false` | Chỉ báo trên chuông của SCR-08 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Ba dòng khung xương |
| Rỗng do chưa có thông báo | *"Chưa có thông báo nào. Khi có đơn cần bạn xử lý, thông báo sẽ hiện ở đây."* |
| Rỗng do bộ lọc | *"Không có thông báo nào khớp bộ lọc."* kèm nút **Xoá bộ lọc** |
| Lỗi tải | **MSG-50** kèm nút *Thử lại*; chỉ báo trên chuông giữ giá trị cũ |
| Không có quyền | Không áp dụng |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | 20 dòng mỗi trang trên trang đầy đủ; bảng thả xuống lấy 10 dòng mới nhất, không phân trang |
| Sắp xếp | Cố định theo `created_at` giảm dần. **Không cho người dùng đổi** — thông báo mới nhất luôn ở trên |
| Tìm kiếm | Không có ô tìm kiếm; thay bằng hai bộ lọc loại và trạng thái đọc |

**h. Điều hướng**

| Chiều | Màn hình |
|---|---|
| **Đến từ** | Chuông trên SCR-08 ở mọi màn hình |
| **Đi tới** | SCR-54 (phần lớn thông báo nghiệp vụ) · SCR-53 · SCR-56 · SCR-15 và SCR-18 với thông báo nền tảng · SCR-09 khi đối tượng không còn truy cập được |

---

### SCR-08 — Khung ứng dụng và thanh điều hướng 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-08 |
| **Tên** | Khung ứng dụng và thanh điều hướng |
| **Role truy cập** | Tất cả, đã đăng nhập |
| **FR / UC** | FR-78, FR-75, FR-27, FR-14, FR-59 · UC-B03 |
| **Mục đích** | Không phải một trang độc lập mà là **khung bao mọi màn hình sau khi đăng nhập**. Đặc tả riêng vì ba hành vi quan trọng sống ở đây: dựng menu theo quyền và theo gói dịch vụ, đổi ngôn ngữ tức thời, và áp nhận diện của đúng tenant |

**b. Điều kiện truy cập** — Đã đăng nhập. Không bao bọc SCR-01 → SCR-04, SCR-19, SCR-20, và không bao bọc SCR-05 ở biến thể bắt buộc đổi mật khẩu.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ [Logo tenant] CÔNG TY AN PHÁT       🔍   🔔(7)  🌐 VI ▾  👤 Hương ▾│
├──────────┬───────────────────────────────────────────────────────┤
│ 🏠 Tổng  │                                                       │
│    quan  │                                                       │
│          │                                                       │
│ 🏢 Tổ    │          [ Nội dung màn hình con ]                    │
│  chức  ▾ │                                                       │
│ 📄 Mẫu   │                                                       │
│  đơn   ▾ │                                                       │
│ ⚙ Quy    │                                                       │
│  trình ▾ │                                                       │
│ 📋 Đơn   │                                                       │
│  từ    ▾ │                                                       │
│ 📊 Báo   │                                                       │
│  cáo   ▾ │                                                       │
│ 🤖 Trợ   │                                                       │
│  lý ảo   │                                                       │
│ 🔧 Hệ    │                                                       │
│ thống  ▾ │                                                       │
└──────────┴───────────────────────────────────────────────────────┘
```

Dưới 768 px: menu bên thu thành nút ba gạch, mở ra dạng ngăn kéo phủ lên nội dung. Chuông và menu tài khoản luôn nhìn thấy.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Logo doanh nghiệp | Hình | 🔒 | Tệp | — | Logo nền tảng khi tenant chưa cấu hình | `tenant_settings.logo_url` |
| Tên hiển thị doanh nghiệp | Nhãn | 🔒 | Chuỗi | ≤ 200 ký tự | — | `tenants.tenant_name` |
| Màu chủ đạo | Biến giao diện | 🔒 | Chuỗi | Mã màu 6 chữ số thập lục phân | Màu mặc định nền tảng | `tenant_settings.primary_color` |
| Số thông báo chưa đọc | Chỉ báo số trên chuông | 🔒 | Số | 0–99, vượt 99 hiển thị `99+` | 0 | Đếm `notifications` có `is_read = false` *(dẫn xuất)* |
| Ngôn ngữ hiện tại | Danh sách chọn | ✅ | Liệt kê | `vi` hoặc `en` | `users.language` | `users.language` |
| Tên người dùng | Nhãn | 🔒 | Chuỗi | — | — | `users.full_name` |
| Danh sách mục menu | Cây menu | 🔒 | Danh sách | Chỉ render mục mà người dùng **có quyền** và **mô-đun nằm trong gói** | — | Tập quyền trong mã thông báo + `service_packages.features_json` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Dựng menu** | Ngay sau đăng nhập và sau mỗi lần đổi quyền | Với mỗi mục menu, đối chiếu quyền yêu cầu ở mục 11.3 và mô-đun trong gói | Mục không đủ điều kiện **không được render** — khác với vô hiệu hoá | — |
| **Chuông thông báo** | Luôn | Mở bảng thả xuống của SCR-07 | | |
| **Đổi ngôn ngữ** | Luôn | Cập nhật `users.language`, áp dụng ngay | Toàn bộ nhãn đổi ngôn ngữ **không đăng nhập lại** (NFR-26). Dữ liệu do tenant nhập giữ nguyên (OS-09) | — |
| **Menu tài khoản → Hồ sơ cá nhân** | Phạm vi tenant | Mở SCR-06 | | |
| **Menu tài khoản → Đổi mật khẩu** | Luôn | Mở SCR-05 | | |
| **Menu tài khoản → Đăng xuất** | Luôn | Huỷ mã thông báo phía trình duyệt, ghi nhật ký hành động đăng xuất | Về SCR-01 hoặc SCR-02. **Mọi thao tác quay lại trang trước đều yêu cầu đăng nhập lại** (FR-14) | — |
| *(Nền)* **Mã thông báo hết hạn** | Khi máy chủ từ chối vì hết hạn | Xoá mã thông báo, giữ địa chỉ đang xem | Về màn hình đăng nhập kèm **MSG-16**; đăng nhập lại thì quay đúng màn hình đang dở | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải lần đầu | Khung xương của thanh điều hướng và menu bên; **không** hiện menu rỗng rồi mới điền, tránh nhấp nháy |
| Không có mục menu nào | Chỉ xảy ra khi vai trò bị gỡ hết quyền. Hiện màn hình trống kèm *"Tài khoản của bạn hiện chưa được cấp quyền truy cập chức năng nào. Vui lòng liên hệ quản trị viên doanh nghiệp."* |
| Lỗi tải nhận diện tenant | Dùng nhận diện mặc định của nền tảng, không chặn người dùng làm việc |

**g. Phân trang, sắp xếp, tìm kiếm** — ô tìm kiếm toàn cục trên thanh điều hướng tìm theo **mã đơn**; kết quả mở thẳng SCR-54. Phạm vi tìm giới hạn đúng những đơn người dùng được xem theo `TICKET_VIEW_*`.

**h. Điều hướng** — Bao mọi màn hình từ SCR-06 trở đi. Đi tới mọi màn hình theo menu, SCR-05, SCR-06, SCR-07.

---

### SCR-09 — Trang trạng thái hệ thống 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-09 |
| **Tên** | Trang trạng thái hệ thống |
| **Role truy cập** | Tất cả |
| **FR / UC** | FR-28, FR-75, FR-74, FR-13 · *(xuyên suốt)* |
| **Mục đích** | Một màn hình duy nhất cho mọi tình huống *"không đi tiếp được"*. Đặc tả riêng vì đây là nơi trực tiếp thể hiện hai nguyên tắc: kiểm tra quyền ở tầng máy chủ (FR-28) và không lộ thông tin kỹ thuật nội bộ (NFR-27) |

**b. Điều kiện truy cập** — Không có. Màn hình được hệ thống chủ động chuyển tới.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────┐
│                                                      │
│                      🔒                              │
│                                                      │
│              Bạn không có quyền                      │
│              truy cập chức năng này                  │
│                                                      │
│   Chức năng "Quản lý vai trò" yêu cầu quyền          │
│   Xem vai trò và tập quyền. Vui lòng liên hệ         │
│   quản trị viên doanh nghiệp nếu bạn cần quyền này.  │
│                                                      │
│   ┌──────────────┐  ┌──────────────────┐            │
│   │  Quay lại    │  │  Về trang chủ    │            │
│   └──────────────┘  └──────────────────┘            │
│                                                      │
│   Mã tham chiếu: A7F2-3C91  (chỉ để báo hỗ trợ)     │
└──────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Loại trạng thái | 🔒 nội bộ | 🔒 | Liệt kê | 7 giá trị ở bảng mục e | — | — |
| Biểu tượng | Biểu tượng | 🔒 | — | — | Theo loại | — |
| Tiêu đề | Nhãn | 🔒 | Chuỗi | ≤ 80 ký tự, **ngôn ngữ nghiệp vụ** | Theo loại | — |
| Mô tả | Đoạn văn | 🔒 | Chuỗi | ≤ 300 ký tự; nêu rõ **nguyên nhân** và **cách xử lý**; không chứa tên bảng, tên cột, dấu vết ngăn xếp | Theo loại | — |
| Tên chức năng bị chặn | Nhãn trong mô tả | 🔒 | Chuỗi | Tên hiển thị của chức năng, không phải mã quyền kỹ thuật | — | Nhãn menu tương ứng |
| Mã tham chiếu | Nhãn nhỏ | 🔒 | Chuỗi | 8 ký tự thập lục phân, sinh ngẫu nhiên mỗi lần xảy ra | — | Ghi kèm vào nhật ký để đối chiếu khi người dùng báo lỗi |

**e. Bảng hành động — bảy tình huống**

| Loại | Kích hoạt khi | Thông điệp | Nút hiển thị |
|---|---|---|---|
| **Không đủ quyền** | Máy chủ từ chối vì thiếu quyền (FR-28) | **MSG-30** | Quay lại · Về trang chủ |
| **Mô-đun ngoài gói** | Gói dịch vụ không bật mô-đun (FR-75, NT-23) | **MSG-31** — nêu rõ *"gói dịch vụ không bao gồm mô-đun này"* và gợi ý liên hệ nâng gói | Về trang chủ |
| **Không tìm thấy** | Đối tượng không tồn tại, **hoặc thuộc tenant khác** | **MSG-32** | Quay lại · Về trang chủ |
| **Vượt hạn mức** | Thao tác ghi bị chặn vì hạn mức (FR-74) | **MSG-40** → **MSG-45** tuỳ loại hạn mức, nêu đủ *hạn mức · số hiện tại · cách xử lý* (NT-22) | Quay lại |
| **Doanh nghiệp bị khoá hoặc hết hạn** | Trạng thái tenant khác `ACTIVE` khi đang có phiên | **MSG-13** / **MSG-14** / **MSG-15** | Đăng nhập lại |
| **Đối tượng không còn truy cập được** | Mở thông báo cũ trỏ tới đơn đã bị xoá | **MSG-33** | Về danh sách thông báo |
| **Lỗi máy chủ** | Sự cố ngoài dự kiến | **MSG-50** | Thử lại · Về trang chủ |

> ⚠️ **Không tìm thấy và không đủ quyền phải trả về cùng một thông điệp khi đối tượng thuộc tenant khác.** Nếu phân biệt hai trường hợp, người dùng tenant A có thể dò được định danh nào tồn tại ở tenant B (NT-02, FR-76 kịch bản 2).

**f. Trạng thái màn hình** — chính màn hình này **là** tập trạng thái lỗi của toàn hệ thống.

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng**

| Chiều | Màn hình |
|---|---|
| **Đến từ** | Bất kỳ màn hình nào khi máy chủ từ chối · SCR-02 khi mã tenant sai · SCR-07 khi đối tượng không còn |
| **Đi tới** | Màn hình trước đó · SCR-10 hoặc SCR-29 tuỳ phạm vi · SCR-01 hoặc SCR-02 khi phải đăng nhập lại |

---

## 14.2. NHÓM A — QUẢN TRỊ NỀN TẢNG

> Toàn bộ nhóm này thuộc **phạm vi nền tảng**, thao tác trên Master DB. Người dùng duy nhất là System Admin, xác thực qua SCR-01. Không màn hình nào trong nhóm này đọc được dữ liệu nghiệp vụ bên trong vùng dữ liệu của tenant — đó là ranh giới của quyết định OS-04.

---

### SCR-10 — Bảng điều khiển nền tảng

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-10 |
| **Role truy cập** | System Admin |
| **Quyền yêu cầu** | Tài khoản System Admin đang hoạt động |
| **FR / UC** | FR-62, FR-07 · UC-H01 |
| **Mục đích** | Màn hình đầu tiên sau khi đăng nhập nền tảng. Trả lời ba câu hỏi trong 5 giây: *có tenant nào đang hỏng không · tháng này thu được bao nhiêu · tenant nào sắp hết hạn* |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng. Không có điều kiện dữ liệu.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│  Tổng quan nền tảng                        Kỳ: Tháng 9/2026 ▾   │
├──────────────────────────────────────────────────────────────────┤
│ ┌────────────┐┌────────────┐┌────────────┐┌────────────┐        │
│ │ Doanh      ││ Đang hoạt  ││ Doanh thu  ││ Hoá đơn    │        │
│ │ nghiệp: 14 ││ động: 11   ││ 45.000.000 ││ chưa thu: 3│        │
│ │ +2 tháng   ││ 2 khoá     ││ +12% so    ││ 8.500.000 đ│        │
│ │ này        ││ 1 hết hạn  ││ tháng trước││            │        │
│ └────────────┘└────────────┘└────────────┘└────────────┘        │
├──────────────────────────────────────────────┬───────────────────┤
│  ⚠ CẦN XỬ LÝ NGAY                            │ TENANT SẮP HẾT    │
│  ● 1 doanh nghiệp khởi tạo lỗi               │ HẠN (30 ngày)     │
│    → minhlong · lỗi ở bước nạp dữ liệu nền   │ · anphat  12 ngày │
│  ● 2 doanh nghiệp vượt hạn mức               │ · bacviet 21 ngày │
│    → anphat 52/50 người · vietsun 6.2/5 GB   │ · hoangha 28 ngày │
│  ● 1 doanh nghiệp ở phiên bản cấu trúc cũ    │                   │
├──────────────────────────────────────────────┴───────────────────┤
│  Biểu đồ doanh thu 12 tháng gần nhất                             │
│  Biểu đồ số doanh nghiệp theo gói dịch vụ                        │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Kỳ báo cáo | Chọn tháng | ⬜ | Chuỗi | Định dạng `yyyy-MM`; không vượt tháng hiện tại; không sớm hơn tháng tạo tenant đầu tiên | Tháng hiện tại | `tenant_usages.period_month` |
| Tổng số doanh nghiệp | Thẻ số | 🔒 | Số | — | — | Đếm `tenants` *(dẫn xuất)* |
| Số mới trong kỳ | Nhãn phụ | 🔒 | Số | — | — | Đếm `tenants` theo `created_at` trong kỳ *(dẫn xuất)* |
| Số theo từng trạng thái | Thẻ số kèm chú giải | 🔒 | Số | — | — | Đếm `tenants` nhóm theo `status` *(dẫn xuất)* |
| Doanh thu trong kỳ | Thẻ số | 🔒 | Số thập phân | Đơn vị VND, làm tròn tới đồng (BR-83) | — | Tổng `invoices.amount` có `status = PAID` và `paid_at` trong kỳ *(dẫn xuất)* |
| So với kỳ trước | Nhãn phụ kèm mũi tên | 🔒 | Phần trăm | Một chữ số thập phân | — | *(dẫn xuất)* |
| Hoá đơn chưa thu | Thẻ số kèm tổng tiền | 🔒 | Số | — | — | Đếm và tổng `invoices` có `status IN (PENDING, PROCESSING, FAILED)` *(dẫn xuất)* |
| Danh sách khởi tạo lỗi | Danh sách nhấp được | 🔒 | Danh sách | — | — | `tenants` có `status = PROVISION_FAILED`, hiện `provision_error` rút gọn |
| Danh sách vượt hạn mức | Danh sách nhấp được | 🔒 | Danh sách | Đánh dấu cảnh báo từ **90%**, đánh dấu vượt khi > 100% | — | So `tenant_usages` với `service_packages` *(dẫn xuất)* |
| Danh sách phiên bản cấu trúc cũ | Danh sách nhấp được | 🔒 | Danh sách | — | — | `tenants.schema_version` khác phiên bản mới nhất |
| Doanh nghiệp sắp hết hạn | Danh sách nhấp được | 🔒 | Danh sách | Trong vòng 30 ngày tới, sắp xếp tăng dần theo số ngày còn lại | — | `tenants.expire_date` |
| Biểu đồ doanh thu 12 tháng | Biểu đồ cột | 🔒 | Chuỗi số | — | — | `invoices` nhóm theo tháng `paid_at` *(dẫn xuất)* |
| Biểu đồ doanh nghiệp theo gói | Biểu đồ tròn | 🔒 | Chuỗi số | — | — | Đếm `tenants` nhóm theo `package_id` *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Đổi kỳ báo cáo** | Luôn | Tính lại toàn bộ số liệu theo kỳ mới | Các thẻ số và biểu đồ cập nhật; danh sách cảnh báo **không đổi** vì luôn phản ánh hiện tại | — |
| **Nhấp một dòng khởi tạo lỗi** | Khi danh sách khác rỗng | Mở SCR-15 tab thông tin của tenant đó | Mở SCR-15 | Tenant đã bị xoá → **MSG-32** |
| **Nhấp một dòng vượt hạn mức** | Khi danh sách khác rỗng | Mở SCR-21 đã lọc sẵn theo tenant đó | Mở SCR-21 | — |
| **Nhấp một dòng phiên bản cũ** | Khi danh sách khác rỗng | Mở SCR-22 đã chọn sẵn tenant đó | Mở SCR-22 | — |
| **Nhấp một dòng sắp hết hạn** | Khi danh sách khác rỗng | Mở SCR-16 của tenant đó | Mở SCR-16 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương cho từng thẻ và từng biểu đồ, tải song song. Thẻ nào xong hiện trước, không chờ cả trang |
| Rỗng — chưa có tenant nào | Toàn bộ thẻ số hiện 0; khu cảnh báo thay bằng *"Chưa có doanh nghiệp nào. Bắt đầu bằng cách khởi tạo doanh nghiệp đầu tiên."* kèm nút dẫn tới SCR-14 |
| Rỗng — không có cảnh báo | Khu *Cần xử lý ngay* hiện dấu tích và dòng *"Không có vấn đề nào cần xử lý."* Đây là trạng thái tốt, không phải trạng thái rỗng buồn bã |
| Lỗi tải một khối | Chỉ khối đó hiện **MSG-50** kèm nút *Thử lại*; các khối khác vẫn hiển thị bình thường |
| Không có quyền | Không áp dụng — mọi System Admin đều xem được |

**g. Phân trang, sắp xếp, tìm kiếm** — các danh sách cảnh báo hiển thị tối đa 5 dòng kèm liên kết *Xem tất cả* dẫn sang màn hình chuyên trách.

**h. Điều hướng**

| Chiều | Màn hình |
|---|---|
| **Đến từ** | SCR-01 sau khi đăng nhập · mục *Tổng quan* trên SCR-08 |
| **Đi tới** | SCR-13, SCR-14, SCR-15, SCR-16, SCR-17, SCR-21, SCR-22, SCR-26 |

---

### SCR-11 — Danh sách gói dịch vụ *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-11 · **Role** System Admin · **FR / UC** FR-01 · UC-A01 |
| **Mục đích** | Quản lý danh mục gói dịch vụ đang bán và đã ngừng bán. Gói là tổ hợp *6 hạn mức + danh sách mô-đun + giá + chu kỳ* |

**d. Bảng trường dữ liệu** *(cột hiển thị trên bảng)*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã gói | Nhãn | 🔒 | Chuỗi | — | — | `service_packages.package_code` |
| Tên gói | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `service_packages.package_name` |
| Giá | Nhãn canh phải | 🔒 | Số thập phân | Định dạng VND có dấu phân cách hàng nghìn | — | `service_packages.price` |
| Chu kỳ | Nhãn | 🔒 | Số | Hiển thị *"N tháng"* | — | `service_packages.duration_months` |
| Người dùng tối đa | Nhãn | 🔒 | Số | — | — | `service_packages.max_users` |
| Đơn vị tối đa | Nhãn | 🔒 | Số | — | — | `service_packages.max_departments` |
| Dung lượng | Nhãn | 🔒 | Số | Hiển thị *"N GB"* | — | `service_packages.storage_limit_gb` |
| Mô-đun được bật | Nhóm thẻ nhỏ | 🔒 | Danh sách | — | — | `service_packages.features_json` |
| Số doanh nghiệp đang dùng | Nhãn | 🔒 | Số | — | — | Đếm `tenants` theo `package_id` *(dẫn xuất)* |
| Số hợp đồng tham chiếu | Nhãn | 🔒 | Số | — | — | Đếm `tenant_subscriptions` theo `package_id` *(dẫn xuất)* |
| Trạng thái | Chỉ báo tròn | 🔒 | Luận lý | `true` → *Đang bán* · `false` → *Ngừng bán* | — | `service_packages.is_active` |
| Bộ lọc trạng thái | Nhóm nút chọn | ⬜ | Liệt kê | Tất cả · Đang bán · Ngừng bán | Đang bán | `service_packages.is_active` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tạo gói mới** | Luôn | Mở SCR-12 ở chế độ tạo | Mở SCR-12 | — |
| **Sửa** | Trên mỗi dòng | Mở SCR-12 ở chế độ sửa | Mở SCR-12 | — |
| **Ngừng bán** | Khi `is_active = true` | Mở SCR-12-M1 | Đặt `is_active = false`; gói biến mất khỏi danh sách chọn ở SCR-14 và SCR-16, **nhưng tenant đang dùng vẫn hoạt động bình thường** | — |
| **Bán lại** | Khi `is_active = false` | Đặt `is_active = true` | **MSG-01** | — |
| **Xoá** | Khi **số hợp đồng tham chiếu = 0** | Xoá bản ghi | **MSG-03** | Có hợp đồng tham chiếu → **MSG-60** nêu rõ số hợp đồng, chỉ cho phép ngừng bán (BR-03) |

**Ngoại lệ so với Khuôn CRUD chuẩn:** nút *Xoá* chỉ render khi không có hợp đồng nào tham chiếu; mọi trường hợp khác nút này không xuất hiện, thay bằng nút *Ngừng bán*.

**h. Điều hướng** — Đến từ SCR-08. Đi tới SCR-12, SCR-12-M1.

---

### SCR-12 — Tạo và sửa gói dịch vụ

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-12 · **Role** System Admin · **FR / UC** FR-01 · UC-A01 |
| **Mục đích** | Khai đầy đủ một gói dịch vụ. Đây là nơi **6 hạn mức được thực thi** ra đời — mọi lần chặn ở FR-74 đều đối chiếu về các con số khai ở đây |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng. Ở chế độ sửa, gói phải tồn tại.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Gói dịch vụ  ›  Tạo gói mới                                      │
├──────────────────────────────────────────────────────────────────┤
│ ── THÔNG TIN CHUNG ──────────────────────────────────────────    │
│ Mã gói *      [__________]   Tên gói *  [____________________]   │
│ Mô tả         [________________________________________________] │
│                                                                  │
│ ── HẠN MỨC ĐƯỢC THỰC THI ────────────────────────────────────    │
│ Số người dùng tối đa *      [____]                               │
│ Số đơn vị tối đa *          [____]                               │
│ Dung lượng lưu trữ (GB) *   [____]                               │
│ Số mẫu đơn xuất bản *       [____]                               │
│ Số đơn mỗi tháng *          [____]                               │
│ Số lượt gọi trợ lý/tháng *  [____]                               │
│                                                                  │
│ ── THÔNG SỐ CHỈ GHI TRÊN HỢP ĐỒNG ───────────────────────────    │
│ ℹ Hai thông số dưới đây KHÔNG được thực thi ở tầng kỹ thuật      │
│ Số nhân CPU   [____]      RAM (MB)   [______]                    │
│                                                                  │
│ ── MÔ-ĐUN ĐƯỢC BẬT ──────────────────────────────────────────    │
│ ☑ Đơn từ và quy trình (bắt buộc)   ☑ Báo cáo   ☐ Trợ lý ảo      │
│                                                                  │
│ ── GIÁ VÀ CHU KỲ ────────────────────────────────────────────    │
│ Giá một chu kỳ (VND) *  [__________]   Chu kỳ (tháng) * [__]     │
│ ☑ Đang bán                                                       │
│                                          [Huỷ]  [Lưu gói]        │
└──────────────────────────────────────────────────────────────────┘
```

Ba thông số CPU, RAM và ghi chú kèm theo là **có chủ ý** — chúng trả lời trực tiếp câu hỏi chất vấn ở OS-08: gói có ghi CPU/RAM nhưng đó là cam kết thương mại, không phải giới hạn kỹ thuật.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã gói | Ô nhập | ✅ | Chuỗi | 2–30 ký tự; `^[A-Z0-9_]+$`; **duy nhất toàn nền tảng**; **không sửa được sau khi lưu lần đầu** | Rỗng | `service_packages.package_code` |
| Tên gói | Ô nhập | ✅ | Chuỗi | 3–100 ký tự | Rỗng | `service_packages.package_name` |
| Mô tả | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `service_packages.description` |
| Số người dùng tối đa | Ô nhập số, kèm hộp kiểm *Không giới hạn* | ⬜ | Số nguyên | 1 → 10.000; **để trống = không giới hạn** (BR-84) | 20 | `service_packages.max_users` |
| Số đơn vị tối đa | Ô nhập số, kèm hộp kiểm *Không giới hạn* | ⬜ | Số nguyên | 1 → 1.000; **để trống = không giới hạn** (BR-84) | 10 | `service_packages.max_departments` |
| Dung lượng lưu trữ | Ô nhập số kèm hậu tố *GB*, kèm hộp kiểm *Không giới hạn* | ⬜ | Số nguyên | 1 → 1.000; **để trống = không giới hạn** (BR-84) | 5 | `service_packages.storage_limit_gb` |
| Số mẫu đơn xuất bản | Ô nhập số, kèm hộp kiểm *Không giới hạn* | ⬜ | Số nguyên | 1 → 500; **để trống = không giới hạn** (BR-84) | 10 | `service_packages.max_form_templates` |
| Số đơn mỗi tháng | Ô nhập số, kèm hộp kiểm *Không giới hạn* | ⬜ | Số nguyên | 1 → 1.000.000; **để trống = không giới hạn** (BR-84) | 500 | `service_packages.max_tickets_per_month` |
| Số lượt gọi trợ lý mỗi tháng | Ô nhập số, kèm hộp kiểm *Không giới hạn* | ⬜ | Số nguyên | 0 → 1.000.000. Giá trị **0** hợp lệ khi mô-đun trợ lý ảo tắt; **để trống = không giới hạn** (BR-84) | 0 | `service_packages.max_ai_calls_per_month` |
| Số nhân CPU | Ô nhập số | ⬜ | Số nguyên | 1 → 64. Có chú thích *"chỉ ghi trên hợp đồng, không thực thi kỹ thuật"* (OS-08) | Rỗng | `service_packages.cpu_limit_cores` |
| RAM | Ô nhập số kèm hậu tố *MB* | ⬜ | Số nguyên | 256 → 262.144. Cùng chú thích như trên | Rỗng | `service_packages.ram_limit_mb` |
| Mô-đun được bật | Nhóm hộp kiểm | ✅ | Danh sách | Mô-đun *Đơn từ và quy trình* luôn bật và không bỏ chọn được. Bật trợ lý ảo mà để *số lượt gọi* bằng 0 → bị chặn | Đơn từ, Báo cáo | `service_packages.features_json` |
| Giá một chu kỳ | Ô nhập số kèm hậu tố *VND* | ✅ | Số thập phân | ≥ 0; ≤ 999.999.999.999,99; làm tròn tới đồng (BR-83); giá 0 hợp lệ cho gói dùng thử | 0 | `service_packages.price` |
| Chu kỳ thuê | Ô nhập số kèm hậu tố *tháng* | ✅ | Số nguyên | 1 → 60 | 12 | `service_packages.duration_months` |
| Đang bán | Hộp kiểm | ✅ | Luận lý | — | `true` | `service_packages.is_active` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lưu gói** | Luôn; vô hiệu khi còn lỗi ràng buộc | Kiểm tra mã duy nhất, kiểm tra ràng buộc liên trường, ghi bản ghi | **MSG-01**; về SCR-11; gói đang bán xuất hiện ngay trong danh sách chọn của SCR-14 và SCR-16 | Mã đã tồn tại → **MSG-61**; trường sai ràng buộc → lỗi hiện dưới đúng ô |
| **Huỷ** | Luôn | Có thay đổi chưa lưu → hỏi xác nhận **MSG-70** | Về SCR-11 | — |
| **Giảm hạn mức ở chế độ sửa** | Khi gói đang có tenant sử dụng | Đối chiếu mức dùng hiện tại của mọi tenant đang dùng gói này | Có tenant vượt hạn mức mới → hiện cảnh báo liệt kê tên tenant và số hiện tại, **yêu cầu xác nhận có chủ đích** trước khi lưu (tinh thần BR-08) | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải ở chế độ sửa | Khung xương biểu mẫu |
| Đang lưu | Nút chuyển trạng thái xử lý, khoá toàn bộ ô nhập |
| Rỗng | Không áp dụng |
| Lỗi tải | **MSG-50** kèm nút *Thử lại* |
| Gói đã bị xoá bởi phiên khác | **MSG-32** rồi về SCR-11 |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng** — Đến từ SCR-11. Đi tới SCR-11, SCR-12-M1.

---

#### SCR-12-M1 — Xác nhận ngừng bán gói dịch vụ

| | |
|---|---|
| **Mở từ** | SCR-11 nút *Ngừng bán* · SCR-12 khi bỏ chọn *Đang bán* |
| **FR** | FR-01 · BR-03 |
| **Nội dung** | *"Ngừng bán gói **{tên gói}**? Gói sẽ không còn xuất hiện khi khởi tạo doanh nghiệp mới hoặc đổi gói. **{N} doanh nghiệp** đang dùng gói này vẫn hoạt động bình thường và không bị ảnh hưởng."* |
| **Trường** | Không có ô nhập |
| **Hành động** | **Ngừng bán** → đặt `is_active = false`, hiện MSG-01 · **Huỷ** → đóng, không đổi gì |

---

### SCR-13 — Danh sách doanh nghiệp

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-13 · **Role** System Admin · **FR / UC** FR-03, FR-02 · UC-A03 |
| **Mục đích** | Điểm vào của toàn bộ công việc quản trị tenant. Hiển thị trạng thái vòng đời của từng doanh nghiệp và làm nổi bật các trạng thái cần can thiệp |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Doanh nghiệp                                    [+ Khởi tạo mới] │
├──────────────────────────────────────────────────────────────────┤
│ [🔍 Mã hoặc tên doanh nghiệp]  [Trạng thái ▾] [Gói ▾] [Hết hạn ▾]│
│ Đang lọc:  ⊗ Trạng thái: Khởi tạo lỗi                            │
├──────────────────────────────────────────────────────────────────┤
│ Mã      │ Tên doanh nghiệp │ Gói    │ Người │ Hết hạn  │ Trạng thái│
│ anphat  │ Công ty An Phát  │ Nâng   │ 52/50 │ 12 ngày  │ ● Hoạt động│
│         │                  │ cao    │ ⚠     │ ⚠        │           │
│ minhlong│ TNHH Minh Long   │ Cơ bản │  —    │    —     │ ✕ Khởi tạo│
│         │                  │        │       │          │   lỗi     │
│ vietsun │ CP Việt Sun      │ Cơ bản │ 18/20 │ 88 ngày  │ ⏸ Tạm khoá│
├──────────────────────────────────────────────────────────────────┤
│ Tổng 14 doanh nghiệp            ‹ 1 ›            [20 ▾] dòng/trang│
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã doanh nghiệp | Nhãn đơn cách | 🔒 | Chuỗi | — | — | `tenants.tenant_code` |
| Tên doanh nghiệp | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `tenants.tenant_name` |
| Gói đang dùng | Nhãn | 🔒 | Chuỗi | — | — | `service_packages.package_name` qua `tenants.package_id` |
| Số người dùng trên hạn mức | Nhãn dạng *hiện tại/hạn mức* | 🔒 | Chuỗi | Đánh dấu cảnh báo từ 90%, đánh dấu vượt khi > 100% | — | `tenant_usages.user_count` so `service_packages.max_users` *(dẫn xuất)* |
| Ngày hết hạn | Nhãn kèm số ngày còn lại | 🔒 | Ngày | Còn ≤ 30 ngày → hiển thị cảnh báo; đã qua → hiển thị *Đã hết hạn* | — | `tenants.expire_date` |
| Trạng thái | Thẻ trạng thái có màu | 🔒 | Liệt kê | 7 giá trị `TenantStatus` | — | `tenants.status` |
| Lý do khởi tạo lỗi | Chú giải khi rê chuột | 🔒 | Chuỗi | Chỉ hiện khi `status = PROVISION_FAILED` | — | `tenants.provision_error` |
| Phiên bản cấu trúc | Cột ẩn, bật được | 🔒 | Chuỗi | Khác phiên bản mới nhất → đánh dấu | — | `tenants.schema_version` |
| Ô tìm kiếm | Ô nhập | ⬜ | Chuỗi | ≤ 100 ký tự; tìm trên mã và tên, không phân biệt hoa thường và dấu | Rỗng | `tenants.tenant_code`, `tenants.tenant_name` |
| Bộ lọc trạng thái | Danh sách chọn nhiều | ⬜ | Liệt kê | Trong 7 giá trị `TenantStatus` | Tất cả | `tenants.status` |
| Bộ lọc gói | Danh sách chọn nhiều | ⬜ | Tham chiếu | Trong danh sách gói hiện có | Tất cả | `tenants.package_id` |
| Bộ lọc hết hạn | Danh sách chọn | ⬜ | Liệt kê | Tất cả · Trong 7 ngày · Trong 30 ngày · Đã hết hạn | Tất cả | `tenants.expire_date` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Khởi tạo mới** | Luôn | Mở SCR-14 | Mở SCR-14 | Không còn gói nào đang bán → **MSG-62** kèm nút dẫn sang SCR-12 |
| **Nhấp tên doanh nghiệp** | Luôn | Mở SCR-15 | Mở SCR-15 | — |
| **Tạm khoá** | Khi `status = ACTIVE` | Mở SCR-15-M1 | Xem SCR-15-M1 | — |
| **Mở khoá** | Khi `status = SUSPENDED` | Mở SCR-15-M1 | Xem SCR-15-M1 | — |
| **Chạy lại khởi tạo** | Khi `status = PROVISION_FAILED` | Mở SCR-15-M2 | Xem SCR-15-M2 | — |
| **Gia hạn** | Khi `status IN (ACTIVE, EXPIRED)` | Mở SCR-16 | Mở SCR-16 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương bảng 5 dòng |
| Rỗng — chưa có doanh nghiệp | *"Chưa có doanh nghiệp nào trên nền tảng. Khởi tạo doanh nghiệp đầu tiên để bắt đầu."* kèm nút **Khởi tạo mới** |
| Rỗng do bộ lọc | *"Không có doanh nghiệp nào khớp bộ lọc."* kèm nút **Xoá bộ lọc** |
| Lỗi tải | **MSG-50** kèm nút *Thử lại*, giữ nguyên bộ lọc |
| Không có quyền | Không áp dụng |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | 20 / 50 / 100 dòng, mặc định 20 |
| Sắp xếp | Mặc định: **doanh nghiệp cần can thiệp lên trước** — `PROVISION_FAILED`, rồi `EXPIRED`, rồi vượt hạn mức, rồi sắp hết hạn, cuối cùng theo `created_at` giảm dần. Nhấp tiêu đề cột để đổi |
| Tìm kiếm | Một ô, tìm trên `tenant_code` và `tenant_name`, áp dụng sau 400 ms |
| Giữ trạng thái | Bộ lọc và trang được giữ khi quay lại từ SCR-15 |

**h. Điều hướng** — Đến từ SCR-08, SCR-10. Đi tới SCR-14, SCR-15, SCR-16, SCR-21.

---

### SCR-14 — Khởi tạo doanh nghiệp

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-14 · **Role** System Admin · **FR / UC** FR-02 · UC-A02 |
| **Mục đích** | Tạo mới một tenant trọn vẹn: cấp phát vùng dữ liệu riêng, dựng cấu trúc, nạp dữ liệu nền (38 quyền, 3 vai trò — vai trò hệ thống và 2 vai trò mẫu), tạo tài khoản Tenant Admin đầu tiên và gửi thư kích hoạt. **Đây là màn hình thể hiện rõ nhất trọng tâm học thuật của đề tài** |

**b. Điều kiện truy cập**

1. Đã đăng nhập phạm vi nền tảng.
2. **Phải còn ít nhất một gói dịch vụ đang bán.** Không còn → **MSG-62**.

**c. Bố cục** — Ba bước tuần tự, có thanh tiến trình ở đầu.

```
┌──────────────────────────────────────────────────────────────────┐
│ Doanh nghiệp › Khởi tạo mới                                      │
│  ①  Thông tin ────── ②  Gói dịch vụ ────── ③  Khởi tạo          │
├──────────────────────────────────────────────────────────────────┤
│  BƯỚC 1 — THÔNG TIN DOANH NGHIỆP                                 │
│  Mã doanh nghiệp *  [anphat________]  ✓ Mã hợp lệ và chưa dùng   │
│  ℹ Mã này là khoá định tuyến tới vùng dữ liệu riêng và           │
│    KHÔNG SỬA ĐƯỢC sau khi kích hoạt                              │
│  Tên doanh nghiệp * [Công ty TNHH An Phát___________________]    │
│  Mã số thuế         [0312345678__]                               │
│  Thư điện tử quản trị * [admin@anphat.vn____]                    │
│  ℹ Tài khoản Tenant Admin đầu tiên sẽ gửi tới địa chỉ này        │
│  Điện thoại  [__________]   Địa chỉ [_____________________]      │
│                                              [Tiếp tục →]        │
└──────────────────────────────────────────────────────────────────┘
```

Bước 3 hiển thị tiến trình theo từng bước con, cập nhật liên tục:

```
┌──────────────────────────────────────────────────────────────────┐
│  BƯỚC 3 — ĐANG KHỞI TẠO                                          │
│  ✓ Ghi bản ghi doanh nghiệp                          0,2 giây    │
│  ✓ Cấp phát vùng dữ liệu riêng  anphat_db            3,1 giây    │
│  ✓ Dựng cấu trúc — 31 bảng                           8,4 giây    │
│  ⟳ Nạp dữ liệu nền — 38 quyền, 3 vai trò...                     │
│  ○ Tạo tài khoản quản trị đầu tiên                               │
│  ○ Gửi thư kích hoạt                                             │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã doanh nghiệp | Ô nhập kèm kiểm tra tức thời | ✅ | Chuỗi | 3–30 ký tự; `^[a-z0-9][a-z0-9-]*$`; **duy nhất toàn nền tảng**; không thuộc danh sách từ khoá dành riêng (`www`, `api`, `admin`, `app`, `system`); kiểm tra trùng ngay khi rời ô | Rỗng | `tenants.tenant_code` |
| Tên doanh nghiệp | Ô nhập | ✅ | Chuỗi | 3–200 ký tự | Rỗng | `tenants.tenant_name` |
| Mã số thuế | Ô nhập | ⬜ | Chuỗi | 10 hoặc 13 ký tự số, cho phép một dấu gạch nối; `^[0-9]{10}(-[0-9]{3})?$` | Rỗng | `tenants.tax_code` |
| Thư điện tử quản trị | Ô nhập | ✅ | Chuỗi | 6–100 ký tự; định dạng thư hợp lệ; chuyển chữ thường | Rỗng | `tenants.admin_email` |
| Điện thoại | Ô nhập | ⬜ | Chuỗi | 9–20 ký tự; `^[0-9+().\s-]+$` | Rỗng | `tenants.phone` |
| Địa chỉ | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `tenants.address` |
| Gói dịch vụ | Danh sách thẻ chọn một | ✅ | Tham chiếu | Chỉ hiện gói có `is_active = true` (FR-01 kịch bản 3); mỗi thẻ hiện đủ 6 hạn mức, mô-đun, giá, chu kỳ | Không chọn sẵn | `service_packages.id` |
| Ngày có hiệu lực | Chọn ngày | ✅ | Ngày | Không sớm hơn hôm nay; không muộn hơn 90 ngày tới | Hôm nay | `tenants.effective_date` |
| Ngày hết hạn | Nhãn tính tự động | 🔒 | Ngày | = ngày hiệu lực + `duration_months` của gói | Tính tự động | `tenants.expire_date` |
| Ngôn ngữ thư nền tảng gửi doanh nghiệp | Danh sách chọn | ✅ | Liệt kê | `vi` hoặc `en` | `vi` | `tenants.default_language` *(ngôn ngữ thư nền tảng gửi doanh nghiệp — **khác** ngôn ngữ mặc định của người dùng mới, cố định `vi` ở `tenant_settings.default_language`)* |
| Tên đăng nhập quản trị đầu tiên | Ô nhập | ✅ | Chuỗi | 3–50 ký tự; `^[a-zA-Z0-9._-]+$` | `admin` | `users.username` trong vùng dữ liệu mới |
| Họ tên quản trị đầu tiên | Ô nhập | ✅ | Chuỗi | 3–100 ký tự | Rỗng | `users.full_name` trong vùng dữ liệu mới |
| Điều khoản xử lý dữ liệu cá nhân | Khối chữ cố định ở bước 2, kèm ô xác nhận | ✅ | Hộp kiểm | Nội dung: *"Doanh nghiệp là **bên kiểm soát** dữ liệu cá nhân của người lao động của mình; nhà vận hành nền tảng là **bên xử lý** dữ liệu theo uỷ quyền (Nghị định 13/2023/NĐ-CP)."* Phải tích ô *Doanh nghiệp đã đồng ý điều khoản này trong hợp đồng dịch vụ* mới bật nút **Xác nhận khởi tạo** (NFR-44) | Chưa tích | — *(không lưu; chỉ tiêu NFR-44 đo sự có mặt của điều khoản trên màn hình)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Kiểm tra mã** | Tự động khi rời ô mã | Tra bảng tenant | Hiện dấu tích và *"Mã hợp lệ và chưa dùng"* | Đã tồn tại → **MSG-63**, chặn sang bước 2 **trước khi cấp phát bất cứ tài nguyên nào** (BR-01) |
| **Tiếp tục** | Ở bước 1 và 2 | Kiểm tra ràng buộc của bước hiện tại | Sang bước kế | Lỗi hiện dưới từng ô |
| **Quay lại** | Ở bước 2 và 3 khi chưa bấm khởi tạo | Về bước trước, giữ nguyên dữ liệu đã nhập | | |
| **Xác nhận khởi tạo** | Ở bước 2, **đã tích ô xác nhận điều khoản** | Chạy tuần tự 6 bước con, cập nhật tiến trình | **Trong vòng 60 giây** (FR-02) có: vùng dữ liệu riêng mang mã tenant · đủ 31 bảng · 38 quyền và 3 vai trò · một tài khoản Tenant Admin · một thư **MAIL-01** đã gửi. Trạng thái tenant chuyển `ACTIVE` — **kể cả khi ngày hiệu lực ở tương lai**; người dùng chỉ đăng nhập được từ ngày đó (UC-A02 A2) | Lỗi ở bước bất kỳ → trạng thái `PROVISION_FAILED`, ghi `tenants.provision_error` nêu rõ bước lỗi, **không để lại dữ liệu dở dang có thể dùng nhầm** (BR-05). Hiện **MSG-64** kèm hai nút *Chạy lại* và *Xoá dấu vết* |
| **Xem doanh nghiệp vừa tạo** | Sau khi thành công | Mở SCR-15 | Mở SCR-15 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang khởi tạo | Danh sách 6 bước con với ba ký hiệu: đã xong kèm thời gian · đang chạy · chưa tới. **Không được** chỉ hiện một vòng xoay chung — người dùng cần biết đang kẹt ở đâu |
| Khởi tạo lỗi | Bước lỗi hiện dấu ✕ kèm thông điệp cụ thể; các bước sau giữ nguyên ký hiệu chưa tới |
| Rỗng — không còn gói đang bán | Chặn ngay ở bước 1 với **MSG-62** |
| Lỗi tải danh sách gói | **MSG-50** kèm nút *Thử lại* |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng** — Đến từ SCR-13, SCR-10. Đi tới SCR-15 khi thành công, SCR-13 khi huỷ.

---

### SCR-15 — Chi tiết doanh nghiệp

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-15 · **Role** System Admin · **FR / UC** FR-03, FR-02, FR-07 · UC-A03, UC-A06 |
| **Mục đích** | Trang hồ sơ đầy đủ của một tenant, gom 5 khía cạnh vào 5 tab, và là nơi thực hiện mọi chuyển trạng thái vòng đời |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng; tenant tồn tại. Tenant đã bị xoá → **MSG-32**.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Doanh nghiệp › Công ty TNHH An Phát        ● Hoạt động           │
│ anphat · Gói Nâng cao · Hết hạn 29/09/2026 (còn 12 ngày)         │
│                     [Gia hạn] [Tạm khoá] [⋯]                     │
├──────────────────────────────────────────────────────────────────┤
│ [Thông tin] [Kết nối dữ liệu] [Hợp đồng] [Hoá đơn] [Mức sử dụng] │
├──────────────────────────────────────────────────────────────────┤
│                    (nội dung tab đang chọn)                      │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

*Tab 1 — Thông tin*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã doanh nghiệp | Nhãn | 🔒 | Chuỗi | **Không sửa được sau khi kích hoạt** (BR-A01) | — | `tenants.tenant_code` |
| Tên doanh nghiệp | Ô nhập | ⬜ | Chuỗi | 3–200 ký tự | Giá trị hiện tại | `tenants.tenant_name` |
| Mã số thuế | Ô nhập | ⬜ | Chuỗi | `^[0-9]{10}(-[0-9]{3})?$` | Giá trị hiện tại | `tenants.tax_code` |
| Thư điện tử quản trị | Ô nhập | ⬜ | Chuỗi | Định dạng thư hợp lệ; ≤ 100 ký tự | Giá trị hiện tại | `tenants.admin_email` |
| Điện thoại | Ô nhập | ⬜ | Chuỗi | 9–20 ký tự | Giá trị hiện tại | `tenants.phone` |
| Địa chỉ | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Giá trị hiện tại | `tenants.address` |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | 7 giá trị `TenantStatus` | — | `tenants.status` |
| Lý do khởi tạo lỗi | Khối cảnh báo | 🔒 | Chuỗi | Chỉ hiện khi `status = PROVISION_FAILED` | — | `tenants.provision_error` |
| Ngày tạo | Nhãn | 🔒 | Ngày giờ | — | — | `tenants.created_at` |
| Ngày có hiệu lực | Nhãn | 🔒 | Ngày | — | — | `tenants.effective_date` |
| Ngày hết hạn | Nhãn kèm số ngày còn lại | 🔒 | Ngày | — | — | `tenants.expire_date` |
| Mốc chấm dứt | Nhãn | 🔒 | Ngày giờ | Chỉ hiện khi `status = TERMINATED`; kèm *"được phép xoá dữ liệu từ ngày …"* = mốc + 90 ngày | — | `tenants.terminated_at` |
| Ngôn ngữ mặc định | Danh sách chọn | ⬜ | Liệt kê | `vi` hoặc `en` | Giá trị hiện tại | `tenants.default_language` |

*Tab 2 — Kết nối dữ liệu*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Máy chủ dữ liệu | Nhãn | 🔒 | Chuỗi | — | — | `tenants.db_host` |
| Cổng | Nhãn | 🔒 | Số | — | — | `tenants.db_port` |
| Tên vùng dữ liệu | Nhãn đơn cách | 🔒 | Chuỗi | — | — | `tenants.db_name` |
| Tài khoản truy cập | Nhãn | 🔒 | Chuỗi | — | — | `tenants.db_user` |
| Mật khẩu truy cập | Nhãn che hoàn toàn `••••••••` | 🔒 | Chuỗi | **Không bao giờ hiển thị giá trị thật, kể cả với System Admin** (NFR-15) | — | `tenants.db_password_encrypted` |
| Phiên bản cấu trúc | Nhãn kèm chỉ báo | 🔒 | Chuỗi | Khác phiên bản mới nhất → đánh dấu và hiện nút dẫn sang SCR-22 | — | `tenants.schema_version` |
| Trạng thái kết nối | Chỉ báo kèm nút *Kiểm tra* | 🔒 | Liệt kê | Kết nối được · Không kết nối được | — | *(dẫn xuất — thử mở kết nối)* |

*Tab 5 — Mức sử dụng* — Sáu thanh tiến trình, mỗi thanh một hạn mức.

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Kỳ thống kê | Chọn tháng | ⬜ | Chuỗi | `yyyy-MM` | Tháng hiện tại | `tenant_usages.period_month` |
| Số người dùng | Thanh tiến trình kèm nhãn *hiện tại/hạn mức* | 🔒 | Số | Cảnh báo từ 90%, báo vượt khi > 100% | — | `tenant_usages.user_count` / `service_packages.max_users` |
| Số đơn vị | Thanh tiến trình | 🔒 | Số | Như trên | — | `tenant_usages.department_count` / `max_departments` |
| Dung lượng đã dùng | Thanh tiến trình, đơn vị MB đổi sang GB khi hiển thị | 🔒 | Số | Như trên | — | `tenant_usages.storage_used_mb` / `storage_limit_gb` |
| Số mẫu đơn đã xuất bản | Thanh tiến trình | 🔒 | Số | Như trên | — | `tenant_usages.form_template_count` / `max_form_templates` |
| Số đơn trong kỳ | Thanh tiến trình | 🔒 | Số | Như trên | — | `tenant_usages.ticket_count` / `max_tickets_per_month` |
| Số lượt gọi trợ lý trong kỳ | Thanh tiến trình | 🔒 | Số | Như trên; hạn mức 0 → hiện *"Gói không bao gồm mô-đun trợ lý ảo"* | — | `tenant_usages.ai_call_count` / `max_ai_calls_per_month` |
| Cập nhật lần cuối | Nhãn | 🔒 | Ngày giờ | — | — | `tenant_usages.updated_at` |

*Tab 3 — Hợp đồng* và *Tab 4 — Hoá đơn* nhúng lại bảng của SCR-16 và SCR-17, đã lọc sẵn theo tenant hiện tại.

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lưu thông tin** | Tab 1, khi có thay đổi | Cập nhật các trường được phép sửa | **MSG-01** | Sai ràng buộc → lỗi dưới từng ô |
| **Gia hạn** | `status IN (ACTIVE, EXPIRED)` | Mở SCR-16 | Mở SCR-16 | — |
| **Tạm khoá** | `status = ACTIVE` | Mở SCR-15-M1 | Xem SCR-15-M1 | — |
| **Mở khoá** | `status = SUSPENDED` | Mở SCR-15-M1 | Xem SCR-15-M1 | — |
| **Chấm dứt** | `status IN (ACTIVE, SUSPENDED, EXPIRED)` | Mở SCR-15-M1 | Xem SCR-15-M1 | — |
| **Chạy lại khởi tạo** | `status = PROVISION_FAILED` | Mở SCR-15-M2 | Xem SCR-15-M2 | — |
| **Xoá dữ liệu** | `status = TERMINATED` | Mở SCR-15-M3 | Xem SCR-15-M3 | Chưa đủ 90 ngày → **MSG-65** kèm ngày sớm nhất được phép (BR-07) |
| **Kiểm tra kết nối** | Tab 2 | Thử mở kết nối tới vùng dữ liệu | Hiện *Kết nối được* kèm thời gian phản hồi | Hiện *Không kết nối được* kèm gợi ý kiểm tra máy chủ. **Không hiển thị thông điệp lỗi thô của hệ quản trị dữ liệu** |
| **Sao lưu ngay** | Tab 2 | Chuyển SCR-23 đã chọn sẵn tenant này | Mở SCR-23 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương phần đầu trang và tab đang chọn |
| Rỗng — tab Hợp đồng chưa có kỳ nào | *"Chưa có kỳ hợp đồng nào."* kèm nút **Tạo kỳ hợp đồng** |
| Rỗng — tab Hoá đơn chưa có hoá đơn | *"Chưa lập hoá đơn cho kỳ hợp đồng nào."* kèm nút **Lập hoá đơn** |
| Rỗng — tab Mức sử dụng chưa có số liệu kỳ này | *"Chưa có số liệu cho kỳ đã chọn."* |
| Lỗi tải một tab | Chỉ tab đó hiện **MSG-50**, phần đầu trang vẫn hiển thị |
| Tenant khởi tạo lỗi | Khối cảnh báo màu nổi bật ngay dưới phần đầu trang với **MSG-64** nêu bước lỗi, kèm hai nút *Chạy lại* và *Xoá dấu vết*. Tab Kết nối dữ liệu và Mức sử dụng hiển thị rỗng |
| Không kết nối được vùng dữ liệu của tenant | Tab Kết nối dữ liệu hiện **MSG-51**; các tab đọc từ Master DB vẫn hiển thị |

**g. Phân trang, sắp xếp, tìm kiếm** — áp dụng cho bảng nhúng ở tab 3 và 4, theo Khuôn CRUD chuẩn.

**h. Điều hướng** — Đến từ SCR-13, SCR-10, SCR-14, SCR-21. Đi tới SCR-16, SCR-17, SCR-22, SCR-23, và ba popup SCR-15-M1 → M3.

---

#### SCR-15-M1 — Đổi trạng thái vòng đời doanh nghiệp

| | |
|---|---|
| **Mở từ** | SCR-13 và SCR-15 |
| **FR** | FR-03 · BR-07, BR-11 |
| **Ba biến thể** | Tạm khoá · Mở khoá · Chấm dứt |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Lý do | Ô nhập nhiều dòng | ✅ với *Tạm khoá* và *Chấm dứt*, ⬜ với *Mở khoá* | 5–500 ký tự | `system_audit_logs.detail` |
| Gõ lại mã doanh nghiệp | Ô nhập | ✅ chỉ với *Chấm dứt* | Phải khớp khít `tenants.tenant_code` | — |

| Biến thể | Nội dung | Kết quả |
|---|---|---|
| **Tạm khoá** | *"Tạm khoá **{tên}**? Người dùng của doanh nghiệp sẽ không đăng nhập được. **Dữ liệu giữ nguyên, không mất gì.** Có thể mở khoá bất cứ lúc nào."* | `status = SUSPENDED`; mọi lần đăng nhập tiếp theo bị từ chối với **MSG-13**; ghi nhật ký `TENANT_SUSPEND` |
| **Mở khoá** | *"Mở khoá **{tên}**? Người dùng sẽ đăng nhập lại được ngay."* | `status = ACTIVE`; người dùng thấy đủ dữ liệu như trước khi khoá |
| **Chấm dứt** | Cảnh báo nền đỏ: *"Chấm dứt **{tên}**? Người dùng mất quyền truy cập vĩnh viễn. Dữ liệu được giữ **tối thiểu 90 ngày** kể từ hôm nay, sau đó mới có thể xoá thủ công. Gõ lại mã doanh nghiệp để xác nhận."* | `status = TERMINATED`; ghi `terminated_at` |

---

#### SCR-15-M2 — Chạy lại khởi tạo bị lỗi

| | |
|---|---|
| **Mở từ** | SCR-13, SCR-15, SCR-10 · **FR** FR-02 · BR-05 |
| **Nội dung** | Hiển thị lại toàn bộ 6 bước con với trạng thái của lần chạy trước, đánh dấu rõ bước lỗi và thông điệp `tenants.provision_error` |
| **Hành động** | **Chạy lại từ bước lỗi** → tiếp tục từ bước hỏng, các bước đã xong không làm lại · **Xoá dấu vết và bắt đầu lại** → dọn sạch tài nguyên dở dang rồi chạy từ đầu, yêu cầu gõ lại mã doanh nghiệp để xác nhận |
| **Kết quả** | Thành công → `status = ACTIVE`, gửi **MAIL-01**. Thất bại lần nữa → giữ `PROVISION_FAILED`, cập nhật `provision_error` |

---

#### SCR-15-M3 — Xoá dữ liệu doanh nghiệp đã chấm dứt

| | |
|---|---|
| **Mở từ** | SCR-15 · **FR** FR-03 · BR-07 |
| **Điều kiện hiển thị** | `status = TERMINATED` **và** hôm nay ≥ `terminated_at` + 90 ngày. Chưa đủ → nút bị vô hiệu hoá kèm chú giải nêu ngày sớm nhất được phép |
| **Nội dung** | Cảnh báo nền đỏ, hai bước xác nhận (NFR-36): bước 1 liệt kê những gì sẽ mất — *N người dùng · N đơn · N tài liệu · toàn bộ nhật ký phê duyệt*; bước 2 yêu cầu gõ lại mã doanh nghiệp |
| **Trường** | *Gõ lại mã doanh nghiệp* — bắt buộc, phải khớp khít · *Lý do* — bắt buộc, 5–500 ký tự |
| **Kết quả** | Xoá vùng dữ liệu; ghi `system_audit_logs` hành động `DATA_DELETE` kèm lý do. **Bản ghi nhật ký này không bị xoá** (BR-52) |

---

### SCR-16 — Hợp đồng, gia hạn và đổi gói

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-16 · **Role** System Admin · **FR / UC** FR-04 · UC-A04 |
| **Mục đích** | Xem lịch sử kỳ hợp đồng và tạo kỳ mới. Nguyên tắc chi phối: **mỗi lần gia hạn hoặc đổi gói tạo một bản ghi mới, không bao giờ ghi đè kỳ cũ** |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng; tenant tồn tại và `status IN (ACTIVE, SUSPENDED, EXPIRED)`.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Doanh nghiệp › An Phát › Hợp đồng            [+ Tạo kỳ mới]      │
├──────────────────────────────────────────────────────────────────┤
│ LỊCH SỬ KỲ HỢP ĐỒNG                                              │
│ Kỳ │ Gói      │ Từ ngày    │ Đến ngày   │ Giá        │ Trạng thái│
│ 2  │ Nâng cao │ 30/09/2025 │ 29/09/2026 │ 24.000.000 │ ● Hiệu lực│
│ 1  │ Cơ bản   │ 30/09/2024 │ 29/09/2025 │  9.600.000 │ ○ Hết hạn │
├──────────────────────────────────────────────────────────────────┤
│ TẠO KỲ MỚI                                                       │
│ ○ Gia hạn gói hiện tại (Nâng cao)                                │
│ ● Chuyển sang gói khác:  [Doanh nghiệp ▾]                        │
│                                                                  │
│ ⚠ CẢNH BÁO HẠN MỨC                                               │
│   Doanh nghiệp đang có 52 người dùng.                            │
│   Gói Doanh nghiệp cho phép tối đa 500 → không vấn đề.           │
│                                                                  │
│ Từ ngày * [30/09/2026]  Số chu kỳ * [1 ▾]  Đến ngày [29/09/2027] │
│ Giá chốt * [96.000.000]  Ghi chú [Nâng cấp theo yêu cầu KH____]  │
│                                          [Huỷ]  [Tạo kỳ mới]     │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Số thứ tự kỳ | Nhãn | 🔒 | Số | — | — | *(dẫn xuất — đếm theo `created_at`)* |
| Gói của kỳ | Nhãn | 🔒 | Chuỗi | — | — | `service_packages.package_name` qua `tenant_subscriptions.package_id` |
| Từ ngày | Nhãn / Chọn ngày | ✅ | Ngày | Không sớm hơn ngày kết thúc của kỳ liền trước | Ngày kết thúc kỳ hiện tại + 1 | `tenant_subscriptions.start_date` |
| Số chu kỳ | Danh sách chọn | ✅ | Số nguyên | 1 → 5 chu kỳ của gói (BR-82 a); chỉ hiện khi *Gia hạn gói hiện tại* hoặc *Chuyển sang gói khác* có hiệu lực từ kỳ kế tiếp — nâng gói giữa kỳ luôn là kỳ hiện tại, không chọn | 1 | — *(không lưu riêng; quyết định `end_date` và giá)* |
| Đến ngày | Nhãn tính tự động | 🔒 | Ngày | = *Từ ngày* + *Số chu kỳ* × `duration_months` của gói đã chọn; phải lớn hơn *Từ ngày* | Tính tự động | `tenant_subscriptions.end_date` |
| Giá chốt | Ô nhập số kèm hậu tố *VND* | ✅ | Số thập phân | ≥ 0; ≤ 999.999.999.999,99; **điền sẵn theo giá gói × số chu kỳ nhưng sửa được** — giá chốt tại thời điểm ký không đổi khi bảng giá thay đổi | Giá gói × số chu kỳ | `tenant_subscriptions.price` |
| Trạng thái kỳ | Thẻ trạng thái | 🔒 | Liệt kê | 4 giá trị `SubscriptionStatus` | `PENDING` | `tenant_subscriptions.status` |
| Ghi chú | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `tenant_subscriptions.note` |
| Kiểu tạo kỳ | Nhóm nút chọn một | ✅ | Liệt kê | *Gia hạn gói hiện tại* hoặc *Chuyển sang gói khác* | Gia hạn gói hiện tại | — |
| Gói mới | Danh sách chọn | ✅ khi chọn *Chuyển sang gói khác* | Tham chiếu | Chỉ gói có `is_active = true`; khác gói hiện tại | Không chọn sẵn | `tenant_subscriptions.package_id` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Chọn gói mới** | Khi chọn *Chuyển sang gói khác* | Đối chiếu mức dùng hiện tại của tenant với 6 hạn mức của gói mới | Không vượt → hiện khối xác nhận màu trung tính. Có vượt → mở **SCR-16-M1** | — |
| **Tạo kỳ mới** | Luôn ở khối tạo | Ghi bản ghi `tenant_subscriptions` mới theo **BR-82**: gia hạn → kỳ nối tiếp dài *Số chu kỳ* chu kỳ, `tenants.expire_date` **chỉ đẩy khi hoá đơn của kỳ được thu**, tới `end_date` của kỳ (UC-A05 bước 7); nâng gói → `tenants.package_id` đổi **khi hoá đơn chênh lệch được thu**; hạ gói → đổi **từ kỳ kế tiếp**. Ghi nhật ký `PACKAGE_CHANGE` | **MSG-01**; bảng lịch sử có thêm một dòng, **kỳ cũ giữ nguyên nguyên vẹn** (FR-04 kịch bản 1) | Ngày chồng lấn kỳ trước → **MSG-66**; giá âm → lỗi dưới ô |
| **Lập hoá đơn cho kỳ này** | Trên mỗi dòng chưa có hoá đơn | Mở SCR-17-M1 | Xem SCR-17-M1 | Kỳ đã có hoá đơn chưa huỷ → **MSG-67** kèm liên kết tới hoá đơn đã có (BR-09) |
| **Xem hoá đơn của kỳ** | Khi kỳ đã có hoá đơn | Mở SCR-18 | Mở SCR-18 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương bảng lịch sử |
| Rỗng — chưa có kỳ nào | Chỉ xảy ra với tenant khởi tạo lỗi. Hiện *"Chưa có kỳ hợp đồng nào."* kèm nút **Tạo kỳ mới** |
| Lỗi tải | **MSG-50** kèm nút *Thử lại* |
| Không còn gói nào đang bán | Khối *Chuyển sang gói khác* bị vô hiệu hoá kèm chú giải; vẫn gia hạn gói hiện tại được |

**g. Phân trang, sắp xếp, tìm kiếm** — bảng lịch sử sắp xếp cố định theo `start_date` giảm dần, không phân trang vì số kỳ nhỏ.

**h. Điều hướng** — Đến từ SCR-13, SCR-15 tab Hợp đồng, SCR-10. Đi tới SCR-17, SCR-18, SCR-16-M1, SCR-17-M1.

---

#### SCR-16-M1 — Cảnh báo hiện trạng vượt hạn mức gói mới

| | |
|---|---|
| **Mở từ** | SCR-16 khi chọn gói mới có hạn mức thấp hơn mức đang dùng · **FR** FR-04 · BR-08 |
| **Nội dung** | Bảng ba cột liệt kê **từng hạn mức bị vượt**: *Hạn mức · Đang dùng · Gói mới cho phép*. Ví dụ: *Số người dùng · 40 · 20 → vượt 20*. Kèm câu: *"Sau khi đổi gói, doanh nghiệp sẽ không thêm được người dùng mới cho tới khi giảm xuống dưới hạn mức. Dữ liệu hiện có không bị xoá."* |
| **Trường** | *Tôi hiểu và vẫn muốn đổi gói* — hộp kiểm bắt buộc |
| **Hành động** | **Vẫn đổi gói** → chỉ bật khi đã tích hộp kiểm; quay về SCR-16 với gói mới đã chọn · **Chọn gói khác** → đóng, quay lại danh sách chọn gói |

---

### SCR-17 — Danh sách hoá đơn

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-17 · **Role** System Admin *(Tenant Admin chỉ xem hoá đơn của chính mình)* · **FR / UC** FR-05, FR-65 · UC-A05 |
| **Mục đích** | Theo dõi công nợ: hoá đơn nào đã thu, hoá đơn nào quá hạn thanh toán, và lập hoá đơn cho kỳ hợp đồng chưa có |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng.

**c. Bố cục** — Bốn thẻ tổng hợp ở đầu (*Đã thu trong kỳ · Chưa thu · Quá hạn · Thất bại*), dưới là bảng danh sách theo Khuôn CRUD chuẩn.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Số hoá đơn | Nhãn đơn cách, nhấp được | 🔒 | Chuỗi | Duy nhất toàn nền tảng | — | `invoices.invoice_no` |
| Doanh nghiệp | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `tenants.tenant_name` qua `invoices.tenant_id` |
| Kỳ hợp đồng | Nhãn | 🔒 | Chuỗi | Hiển thị *từ ngày – đến ngày* | — | `tenant_subscriptions.start_date`, `end_date` |
| Số tiền | Nhãn canh phải | 🔒 | Số thập phân | Định dạng VND | — | `invoices.amount` |
| Ngày lập | Nhãn | 🔒 | Ngày | — | — | `invoices.issue_date` |
| Hạn thanh toán | Nhãn kèm cảnh báo khi quá hạn | 🔒 | Ngày | `status` chưa thu và hôm nay > `due_date` → hiển thị **Quá hạn N ngày** | — | `invoices.due_date` |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | 5 giá trị `InvoiceStatus` | — | `invoices.status` |
| Mốc thanh toán | Nhãn | 🔒 | Ngày giờ | Chỉ hiện khi `status = PAID` | — | `invoices.paid_at` |
| Bộ lọc trạng thái | Danh sách chọn nhiều | ⬜ | Liệt kê | Trong 5 giá trị `InvoiceStatus` | Tất cả | `invoices.status` |
| Bộ lọc doanh nghiệp | Ô tìm có gợi ý | ⬜ | Tham chiếu | — | Tất cả | `invoices.tenant_id` |
| Bộ lọc khoảng thời gian | Chọn khoảng ngày | ⬜ | Ngày | Ngày đầu ≤ ngày cuối; khoảng ≤ 24 tháng | Tháng hiện tại | `invoices.issue_date` |
| Chỉ hiện quá hạn | Hộp kiểm | ⬜ | Luận lý | — | `false` | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lập hoá đơn** | Luôn | Mở SCR-17-M1 | Xem SCR-17-M1 | — |
| **Nhấp số hoá đơn** | Luôn | Mở SCR-18 | Mở SCR-18 | — |
| **Gửi lại thư thanh toán** | Khi `status IN (PENDING, FAILED)` | Gửi lại **MAIL-08** tới `tenants.admin_email` | **MSG-04** | Dịch vụ thư lỗi → **MSG-52**, ghi nhật ký, cho thử lại |
| **Huỷ hoá đơn** | Khi `status IN (PENDING, FAILED)` | Hỏi xác nhận kèm ô lý do bắt buộc | `status = CANCELLED`; kỳ hợp đồng trở lại trạng thái lập được hoá đơn mới | Hoá đơn đã `PAID` → nút không render |
| **Đánh dấu đã thu thủ công** | Khi `status IN (PENDING, FAILED)` | Hỏi xác nhận, bắt nhập ghi chú đối soát | `status = PAID`, ghi `paid_at`; **đẩy `tenants.expire_date`** đúng một chu kỳ của gói | — |
| **Xuất danh sách** | Luôn | Xuất tệp bảng tính đúng bộ lọc đang hiển thị (FR-67) | Tải tệp về | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương 4 thẻ và bảng |
| Rỗng — chưa có hoá đơn | *"Chưa lập hoá đơn nào. Lập hoá đơn cho một kỳ hợp đồng để bắt đầu thu tiền."* kèm nút **Lập hoá đơn** |
| Rỗng do bộ lọc | *"Không có hoá đơn nào khớp bộ lọc."* kèm nút **Xoá bộ lọc** |
| Lỗi tải | **MSG-50** kèm nút *Thử lại* |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | 20 / 50 / 100 dòng |
| Sắp xếp | Mặc định: hoá đơn **quá hạn lên đầu**, rồi theo `issue_date` giảm dần |
| Tìm kiếm | Theo số hoá đơn và tên doanh nghiệp |

**h. Điều hướng** — Đến từ SCR-08, SCR-10, SCR-15 tab Hoá đơn, SCR-16. Đi tới SCR-18, SCR-15, SCR-17-M1.

---

#### SCR-17-M1 — Lập hoá đơn cho kỳ hợp đồng

| | |
|---|---|
| **Mở từ** | SCR-17, SCR-16, SCR-15 tab Hoá đơn · **FR** FR-05 · BR-09 |

| Trường | Control | Bắt buộc | Validation | Mặc định | Nguồn |
|---|---|:---:|---|---|---|
| Doanh nghiệp | Ô tìm có gợi ý | ✅ | Chỉ tenant có kỳ hợp đồng chưa lập hoá đơn | Từ màn hình gọi tới | `invoices.tenant_id` |
| Kỳ hợp đồng | Danh sách chọn | ✅ | **Chỉ hiện kỳ chưa có hoá đơn ở trạng thái khác `CANCELLED`** | Kỳ mới nhất đủ điều kiện | `invoices.subscription_id` |
| Số hoá đơn | Nhãn sinh tự động | 🔒 | Duy nhất toàn nền tảng | Sinh khi lưu | `invoices.invoice_no` |
| Số tiền | Ô nhập số | ✅ | ≥ 0; điền sẵn theo `tenant_subscriptions.price`, sửa được để xử lý bù trừ khi đổi gói giữa kỳ (BR-82) | Giá kỳ hợp đồng | `invoices.amount` |
| Ngày lập | Chọn ngày | ✅ | Không muộn hơn hôm nay | Hôm nay | `invoices.issue_date` |
| Hạn thanh toán | Chọn ngày | ✅ | Phải sau *Ngày lập*; mặc định + 15 ngày | Ngày lập + 15 | `invoices.due_date` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Lập hoá đơn** | Sinh số hoá đơn duy nhất, ghi bản ghi `status = PENDING`, gửi **MAIL-08** kèm liên kết thanh toán tới `tenants.admin_email` | **MSG-05**; hoá đơn xuất hiện ở SCR-17 trạng thái *Chưa thu* | Kỳ đã có hoá đơn chưa huỷ → **MSG-67** kèm liên kết tới hoá đơn đó (BR-09). Dịch vụ thư lỗi → hoá đơn **vẫn được lập**, hiện **MSG-52**, cho gửi lại (BR-70) |
| **Huỷ** | Đóng, không ghi gì | | |

---

### SCR-18 — Chi tiết hoá đơn và giao dịch

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-18 · **Role** System Admin · **FR / UC** FR-05, FR-06 · UC-A05 |
| **Mục đích** | Đối soát một hoá đơn: thông tin hoá đơn, **toàn bộ các lần thử thanh toán** kèm mã kết quả do dịch vụ trả về, và nội dung gọi ngược thô để tra khi có tranh chấp |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng; hoá đơn tồn tại.

**c. Bố cục** — Hai khối: thông tin hoá đơn ở trên, lịch sử giao dịch dạng bảng ở dưới; mỗi dòng giao dịch mở rộng được để xem nội dung thô.

**d. Bảng trường dữ liệu**

*Khối hoá đơn*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Số hoá đơn | Nhãn lớn | 🔒 | Chuỗi | — | — | `invoices.invoice_no` |
| Doanh nghiệp | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `tenants.tenant_name` |
| Mã số thuế | Nhãn | 🔒 | Chuỗi | — | — | `tenants.tax_code` |
| Kỳ hợp đồng | Nhãn | 🔒 | Chuỗi | — | — | `tenant_subscriptions.start_date`, `end_date` |
| Gói dịch vụ | Nhãn | 🔒 | Chuỗi | — | — | `service_packages.package_name` |
| Số tiền | Nhãn lớn | 🔒 | Số thập phân | VND, làm tròn tới đồng, **chưa gồm thuế GTGT** (BR-83) | — | `invoices.amount` |
| Ngày lập | Nhãn | 🔒 | Ngày | — | — | `invoices.issue_date` |
| Hạn thanh toán | Nhãn | 🔒 | Ngày | — | — | `invoices.due_date` |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | 5 giá trị `InvoiceStatus` | — | `invoices.status` |
| Mốc thanh toán thành công | Nhãn | 🔒 | Ngày giờ | Chỉ hiện khi `PAID` | — | `invoices.paid_at` |

*Khối giao dịch*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã giao dịch hệ thống | Nhãn đơn cách | 🔒 | Chuỗi | **Duy nhất** — cơ sở chống ghi nhận hai lần khi dịch vụ gọi ngược lặp (BR-10) | — | `payment_transactions.txn_ref` |
| Mã giao dịch của dịch vụ | Nhãn đơn cách | 🔒 | Chuỗi | Rỗng khi dịch vụ chưa phản hồi | — | `payment_transactions.gateway_txn_no` |
| Số tiền giao dịch | Nhãn | 🔒 | Số thập phân | — | — | `payment_transactions.amount` |
| Ngân hàng | Nhãn | 🔒 | Chuỗi | — | — | `payment_transactions.bank_code` |
| Mã kết quả | Nhãn | 🔒 | Chuỗi | — | — | `payment_transactions.response_code` |
| Trạng thái giao dịch | Thẻ trạng thái | 🔒 | Liệt kê | 4 giá trị `PaymentStatus`; `SUSPICIOUS` hiển thị nổi bật | — | `payment_transactions.status` |
| Thời điểm theo dịch vụ | Nhãn | 🔒 | Ngày giờ | — | — | `payment_transactions.pay_date` |
| Thời điểm khởi tạo | Nhãn | 🔒 | Ngày giờ | — | — | `payment_transactions.created_at` |
| Nội dung dịch vụ trả về | Khối văn bản gập mở được | 🔒 | Chuỗi | Chỉ System Admin xem được; dùng để đối soát | Gập sẵn | `payment_transactions.raw_response` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Gửi lại thư thanh toán** | `status IN (PENDING, FAILED)` | Gửi lại **MAIL-08** | **MSG-04** | **MSG-52** |
| **Sao chép liên kết thanh toán** | `status IN (PENDING, FAILED)` | Sao chép liên kết SCR-19 vào bộ nhớ tạm | **MSG-06** | — |
| **Đánh dấu đã thu thủ công** | `status IN (PENDING, PROCESSING, FAILED)` — *đang xử lý* là đúng ca cổng không gọi ngược hoặc số tiền lệch (UC-A05 E2, E4) | Hỏi xác nhận kèm ghi chú đối soát bắt buộc | `status = PAID`, ghi `paid_at`, **đẩy `tenants.expire_date` tới `end_date` của kỳ gắn với hoá đơn** — lấy giá trị lớn hơn với hạn hiện tại (BR-82) | Trạng thái vừa đổi → **MSG-34** |
| **Huỷ hoá đơn** | `status IN (PENDING, FAILED)` | Hỏi xác nhận kèm lý do bắt buộc | `status = CANCELLED` | — |
| **Mở rộng một giao dịch** | Luôn | Hiện `raw_response` | | |
| *(Nền)* **Nhận gọi ngược từ dịch vụ thanh toán** | Khi dịch vụ gọi về | Xác thực chữ ký; hợp lệ và chưa xử lý → `invoices.status = PAID`, ghi `payment_transactions`, đẩy `tenants.expire_date` tới `end_date` của kỳ gắn với hoá đơn | Trạng thái cập nhật, SCR-18 hiển thị giao dịch mới | Chữ ký sai → **không đổi trạng thái hoá đơn**, ghi giao dịch `SUSPICIOUS` kèm nhật ký cảnh báo (BR-10). Gọi lần hai cùng một `txn_ref` → bỏ qua, **không đẩy ngày hết hạn hai lần** |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương hai khối |
| Rỗng — chưa có giao dịch nào | *"Chưa có lần thử thanh toán nào. Doanh nghiệp chưa mở liên kết thanh toán."* |
| Có giao dịch `SUSPICIOUS` | Khối cảnh báo ở đầu trang: *"Có N lần gọi ngược không hợp lệ cho hoá đơn này. Trạng thái hoá đơn không bị thay đổi."* Giao dịch nghi vấn **giữ nguyên làm bằng chứng**; System Admin xác minh với cổng rồi dùng *Đánh dấu đã thu thủ công* nếu tiền đã về — không có nút đánh dấu giao dịch sai |
| Lỗi tải | **MSG-50** |

**g. Phân trang, sắp xếp, tìm kiếm** — bảng giao dịch sắp xếp theo `created_at` giảm dần, không phân trang.

**h. Điều hướng** — Đến từ SCR-17, SCR-16, SCR-15 tab Hoá đơn. Đi tới SCR-15, SCR-19.

---

### SCR-19 — Trang thanh toán hoá đơn 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-19 · **Role** Tenant Admin · **FR / UC** FR-06 · UC-A05 |
| **Mục đích** | Trang duy nhất thuộc phạm vi nền tảng mà người dùng tenant truy cập được. Hiển thị một hoá đơn và chuyển sang dịch vụ thanh toán bên ngoài |

**b. Điều kiện truy cập**

1. Mở bằng **liên kết có mã hợp lệ** trong thư MAIL-08, hoặc từ **SCR-66** trong khu quản trị tenant.
2. Hoá đơn phải ở trạng thái `PENDING` hoặc `FAILED`, hoặc `PROCESSING` mà giao dịch gần nhất đã quá thời hạn 15 phút không có kết quả. Đã `PAID` → chuyển SCR-20 biến thể *đã thanh toán*. Đã `CANCELLED` → **MSG-68**.
3. **Trang này chỉ đọc đúng một hoá đơn.** Không có menu, không có đường đi tiếp vào bất kỳ màn hình quản trị nền tảng nào — đây là ranh giới bắt buộc.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────┐
│           [Logo nền tảng]                            │
│           THANH TOÁN HOÁ ĐƠN DỊCH VỤ                 │
├──────────────────────────────────────────────────────┤
│  Số hoá đơn      HD-202609-0014                      │
│  Doanh nghiệp    Công ty TNHH An Phát                │
│  Gói dịch vụ     Nâng cao · 12 tháng                 │
│  Kỳ hợp đồng     30/09/2026 – 29/09/2027             │
│  Ngày lập        17/09/2026                          │
│  Hạn thanh toán  02/10/2026   (còn 15 ngày)          │
│  ──────────────────────────────────────────────      │
│  SỐ TIỀN PHẢI THANH TOÁN        24.000.000 VND       │
│  (Chưa bao gồm thuế GTGT)                            │
│                                                      │
│  Chọn ngân hàng:  [ Tất cả ngân hàng nội địa   ▾ ]  │
│                                                      │
│  ┌────────────────────────────────────────────┐      │
│  │        TIẾN HÀNH THANH TOÁN                │      │
│  └────────────────────────────────────────────┘      │
│  🔒 Bạn sẽ được chuyển sang cổng thanh toán.         │
│     Hệ thống không lưu thông tin thẻ của bạn.        │
└──────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã truy cập hoá đơn | 🔒 ẩn, đọc từ địa chỉ | 🔒 | Chuỗi | Phải khớp một hoá đơn tồn tại; mã sai → **MSG-32** | Từ địa chỉ | `invoices.invoice_no` kèm mã ký |
| Số hoá đơn | Nhãn | 🔒 | Chuỗi | — | — | `invoices.invoice_no` |
| Doanh nghiệp | Nhãn | 🔒 | Chuỗi | — | — | `tenants.tenant_name` |
| Gói dịch vụ và chu kỳ | Nhãn | 🔒 | Chuỗi | — | — | `service_packages.package_name`, `duration_months` |
| Kỳ hợp đồng | Nhãn | 🔒 | Chuỗi | — | — | `tenant_subscriptions.start_date`, `end_date` |
| Ngày lập | Nhãn | 🔒 | Ngày | — | — | `invoices.issue_date` |
| Hạn thanh toán | Nhãn kèm số ngày còn lại | 🔒 | Ngày | Quá hạn → hiển thị *Quá hạn N ngày* nhưng **vẫn cho thanh toán** | — | `invoices.due_date` |
| Số tiền phải thanh toán | Nhãn lớn | 🔒 | Số thập phân | VND, làm tròn tới đồng, ghi rõ *chưa gồm thuế GTGT* (BR-83, CH-08) | — | `invoices.amount` |
| Ngân hàng | Danh sách chọn | ⬜ | Chuỗi | Trong danh sách dịch vụ thanh toán hỗ trợ; để trống nghĩa là chọn ở cổng | Rỗng | `payment_transactions.bank_code` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tiến hành thanh toán** | `status IN (PENDING, FAILED)`, hoặc `PROCESSING` đã quá thời hạn giao dịch | Hoá đơn đang `PROCESSING` quá hạn → đóng giao dịch `INITIATED` cũ thành `FAILED` trong cùng lượt ghi *(UC-A05 E5)*. Sinh `txn_ref` **duy nhất**, ghi `payment_transactions` trạng thái `INITIATED`, đặt `invoices.status = PROCESSING`, chuyển người dùng sang dịch vụ thanh toán | Người dùng rời hệ thống sang cổng thanh toán | Không tạo được yêu cầu → **MSG-53**, giữ nguyên trạng thái hoá đơn, cho thử lại; giao dịch trước còn trong thời hạn → **MSG-34** |
| **Tải hoá đơn dạng PDF** | Luôn | Sinh tệp từ dữ liệu hoá đơn | Tải tệp về | — |
| *(Nền)* **Nhận kết quả từ dịch vụ** | Sau khi người dùng hoàn tất ở cổng | Xác thực chữ ký, đối chiếu `txn_ref` | Chuyển SCR-20 | Xem SCR-18 mục e |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương khối thông tin hoá đơn |
| Hoá đơn đã thanh toán | Chuyển SCR-20 biến thể *đã thanh toán trước đó*, kèm mốc `paid_at` |
| Hoá đơn đã huỷ | **MSG-68** — *"Hoá đơn này đã được huỷ. Vui lòng liên hệ bộ phận hỗ trợ."* |
| Mã truy cập sai hoặc hết hạn | **MSG-32**. **Không nêu** hoá đơn có tồn tại hay không |
| Đang chuyển sang cổng | Nút chuyển trạng thái xử lý kèm dòng *"Đang chuyển sang cổng thanh toán, vui lòng không đóng trang"* |
| Vượt giới hạn tần suất | **MSG-17** — đếm ngược theo số giây máy chủ trả về, khoá nút tới khi hết đếm rồi tự bật lại |
| Lỗi tải | **MSG-50** |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng** — Đến từ liên kết trong MAIL-08 · **SCR-66** trong khu quản trị tenant · SCR-18 nút sao chép liên kết. Đi tới dịch vụ thanh toán bên ngoài, rồi quay về SCR-20.

---

### SCR-66 — Hợp đồng và hoá đơn của doanh nghiệp

> Tenant Admin xem được hợp đồng và hoá đơn của doanh nghiệp mình và mở được trang thanh toán (FR-05 kịch bản 1, FR-06). SCR-16, SCR-17, SCR-18 chỉ dành cho System Admin; màn hình này đặt cạnh SCR-19 vì cùng nghiệp vụ.

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-66 · **Role** Tenant Admin · **Quyền** vai trò hệ thống *Quản trị doanh nghiệp* — không gắn mã quyền nào trong 38 quyền, vì đây là dữ liệu hợp đồng giữa doanh nghiệp và nhà vận hành, không phải dữ liệu nghiệp vụ tenant tự phân quyền · **FR / UC** FR-04, FR-05, FR-06 · UC-A05 |
| **Mục đích** | Tenant Admin xem các kỳ hợp đồng và hoá đơn **của chính doanh nghiệp mình**, và mở trang thanh toán SCR-19 cho hoá đơn chưa thu. **Chỉ đọc** — không tạo, không sửa, không huỷ kỳ hay hoá đơn (§11.2 nhóm A) |

**b. Điều kiện truy cập**

1. Đã đăng nhập phạm vi tenant và giữ vai trò hệ thống *Quản trị doanh nghiệp*. Không giữ → SCR-09 với **MSG-30**.
2. Dữ liệu **luôn lọc theo doanh nghiệp của người đang đăng nhập**; màn hình không có ô chọn doanh nghiệp, và không có cách nào xem hợp đồng hay hoá đơn của doanh nghiệp khác.
3. Không phụ thuộc mô-đun của gói — doanh nghiệp nào cũng có hợp đồng và hoá đơn.

**c. Bố cục** — Hai tab trên cùng một trang, phần đầu trang hiện hạn sử dụng hiện tại.

```
┌──────────────────────────────────────────────────────────────────┐
│ SCR-08  Thanh điều hướng                                         │
├──────────────────────────────────────────────────────────────────┤
│ Hệ thống › Hợp đồng và hoá đơn                                   │
│ Gói hiện tại: Nâng cao · Hạn sử dụng tới 29/09/2027              │
│ [ Hợp đồng ]  [ Hoá đơn (1 chưa thanh toán) ]                    │
├──────────────────────────────────────────────────────────────────┤
│ Số hoá đơn     │ Kỳ hợp đồng           │ Số tiền    │ Trạng thái  │
│ HD-202609-0014 │ 30/09/2026–29/09/2027 │ 24.000.000 │ ● Chờ TT    │
│                                         [Thanh toán] [Tải PDF]   │
│ HD-202509-0007 │ 30/09/2025–29/09/2026 │ 24.000.000 │ ✓ Đã TT     │
├──────────────────────────────────────────────────────────────────┤
│  Tổng N hoá đơn                 ‹ 1 2 ›         [20 ▾] dòng/trang │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Gói hiện tại | Nhãn | 🔒 | Chuỗi | — | — | `service_packages.package_name` qua `tenants.package_id` |
| Hạn sử dụng | Nhãn | 🔒 | Ngày | — | — | `tenants.expire_date` |
| *Tab Hợp đồng* — Kỳ | Nhãn | 🔒 | Số | — | — | *(dẫn xuất — đếm theo `start_date`)* |
| Gói của kỳ | Nhãn | 🔒 | Chuỗi | — | — | `service_packages.package_name` qua `tenant_subscriptions.package_id` |
| Từ ngày · Đến ngày | Nhãn | 🔒 | Ngày | — | — | `tenant_subscriptions.start_date`, `tenant_subscriptions.end_date` |
| Giá chốt | Nhãn | 🔒 | Số thập phân | VND | — | `tenant_subscriptions.price` |
| Trạng thái kỳ | Thẻ trạng thái | 🔒 | Liệt kê | 4 giá trị `SubscriptionStatus` | — | `tenant_subscriptions.status` |
| *Tab Hoá đơn* — Số hoá đơn | Nhãn, nhấp để mở rộng | 🔒 | Chuỗi | — | — | `invoices.invoice_no` |
| Kỳ hợp đồng của hoá đơn | Nhãn | 🔒 | Chuỗi | — | — | `tenant_subscriptions.start_date`, `tenant_subscriptions.end_date` qua `invoices.subscription_id` |
| Số tiền | Nhãn | 🔒 | Số thập phân | VND, ghi rõ *chưa gồm thuế GTGT* (BR-83) | — | `invoices.amount` |
| Ngày lập · Hạn thanh toán | Nhãn | 🔒 | Ngày | Quá hạn → *Quá hạn N ngày* | — | `invoices.issue_date`, `invoices.due_date` |
| Trạng thái hoá đơn | Thẻ trạng thái | 🔒 | Liệt kê | 5 giá trị `InvoiceStatus` | — | `invoices.status` |
| Ngày thu | Nhãn | 🔒 | Ngày giờ | Chỉ hiện khi đã thu | — | `invoices.paid_at` |
| Bộ lọc trạng thái hoá đơn | Danh sách chọn nhiều | ⬜ | Liệt kê | Trong 5 giá trị `InvoiceStatus` | Tất cả | `invoices.status` |

> **Không hiển thị:** ghi chú nội bộ của kỳ hợp đồng (`tenant_subscriptions.note`) và nội dung thô cổng thanh toán trả về — hai thứ đó chỉ dành cho System Admin ở SCR-16, SCR-18.

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Chuyển tab** | Luôn | Tải danh sách của tab | Hiện danh sách | **MSG-50** kèm *Thử lại* |
| **Thanh toán** | Hoá đơn `status IN (PENDING, FAILED)`, hoặc `PROCESSING` mà giao dịch gần nhất đã quá thời hạn 15 phút | Mở SCR-19 bằng liên kết có chữ ký của đúng hoá đơn đó | Mở SCR-19 | Trạng thái hoá đơn vừa đổi → **MSG-34**, tải lại danh sách |
| **Tải hoá đơn dạng PDF** | Luôn trên mỗi dòng hoá đơn | Sinh tệp từ dữ liệu hoá đơn | Tải tệp về | — |
| **Mở rộng một hoá đơn** | Luôn | Hiện kỳ hợp đồng, ngày lập, hạn, ngày thu | | |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương phần đầu trang và bảng của tab đang chọn |
| Rỗng — chưa có hoá đơn | *"Chưa có hoá đơn nào. Hoá đơn mới sẽ được gửi tới thư điện tử quản trị và hiện ở đây."* |
| Rỗng do bộ lọc | Như Khuôn CRUD chuẩn §13.4 |
| Lỗi tải | **MSG-50** kèm nút *Thử lại* |
| Không có quyền | SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm** — Tab Hoá đơn theo Khuôn CRUD chuẩn §13.4, mặc định sắp `issue_date` giảm dần. Tab Hợp đồng sắp `start_date` giảm dần, không phân trang vì số kỳ nhỏ. Không có ô tìm kiếm.

**h. Điều hướng**

| Chiều | Màn hình |
|---|---|
| **Đến từ** | SCR-08 menu *Hệ thống* |
| **Đi tới** | SCR-19 khi bấm *Thanh toán* |

---

### SCR-20 — Kết quả thanh toán *(Rút gọn)* 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-20 · **Role** Tenant Admin · **FR / UC** FR-06 · UC-A05 |
| **Mục đích** | Trang dịch vụ thanh toán trả người dùng về. Cho biết kết quả và bước tiếp theo |

**Ngoại lệ so với khuôn chuẩn:** không có bảng, không có menu. Trạng thái màn hình chính là ba biến thể ở bảng dưới.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã giao dịch | 🔒 đọc từ địa chỉ trả về | 🔒 | Chuỗi | Phải khớp một `payment_transactions` | — | `payment_transactions.txn_ref` |
| Kết quả | Biểu tượng lớn kèm tiêu đề | 🔒 | Liệt kê | Thành công · Thất bại · Đang đối soát | — | `payment_transactions.status` |
| Số hoá đơn | Nhãn | 🔒 | Chuỗi | — | — | `invoices.invoice_no` |
| Số tiền | Nhãn | 🔒 | Số thập phân | — | — | `payment_transactions.amount` |
| Mã giao dịch của dịch vụ | Nhãn đơn cách | 🔒 | Chuỗi | — | — | `payment_transactions.gateway_txn_no` |
| Thời điểm | Nhãn | 🔒 | Ngày giờ | — | — | `payment_transactions.pay_date` |
| Ngày hết hạn mới | Nhãn nổi bật | 🔒 | Ngày | Chỉ hiện ở biến thể thành công | — | `tenants.expire_date` |

**e. Bảng hành động — ba biến thể**

| Biến thể | Điều kiện | Nội dung | Nút |
|---|---|---|---|
| **Thành công** | Gọi ngược hợp lệ, `invoices.status = PAID` | ✅ *"Thanh toán thành công. Dịch vụ của doanh nghiệp đã được gia hạn tới **{ngày hết hạn mới}**."* | Về trang quản trị · Tải hoá đơn |
| **Thất bại** | `payment_transactions.status = FAILED` | ✕ *"Giao dịch không thành công. Tiền chưa bị trừ khỏi tài khoản của bạn. Bạn có thể thử lại."* Kèm mã kết quả do dịch vụ trả về | Thử lại → SCR-19 · Về trang quản trị |
| **Đang đối soát** | Người dùng quay về nhưng dịch vụ chưa gọi ngược | ⏳ *"Chúng tôi đang xác nhận giao dịch với ngân hàng. Kết quả sẽ được cập nhật trong vài phút và gửi tới thư của bạn."* | Tải lại trang · Về trang quản trị |

> **Trạng thái hoá đơn không bao giờ được quyết định bởi tham số trên địa chỉ trả về**, mà chỉ bởi lời gọi ngược đã xác thực chữ ký (BR-10). Trang này chỉ *hiển thị* trạng thái đang có trong cơ sở dữ liệu.

**h. Điều hướng** — Đến từ dịch vụ thanh toán. Đi tới SCR-19 khi thử lại, SCR-29 khi về khu quản trị tenant.

---

### SCR-21 — Giám sát tài nguyên theo tenant

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-21 · **Role** System Admin · **FR / UC** FR-07 · UC-A06 |
| **Mục đích** | Một bảng duy nhất cho thấy **6 hạn mức của mọi tenant đặt cạnh mức đã dùng**. Là cơ sở để bán thêm gói và để phát hiện sớm tenant sắp bị chặn thao tác |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Giám sát tài nguyên              Kỳ: [2026-09 ▾]   [Xuất tệp]    │
├──────────────────────────────────────────────────────────────────┤
│ [🔍 Tên doanh nghiệp] [Gói ▾] [● Tất cả ○ Sắp chạm ○ Đã vượt]   │
├──────────────────────────────────────────────────────────────────┤
│ Doanh    │ Gói    │ Người  │ Đơn vị│ Dung  │ Mẫu  │ Đơn   │ Trợ │
│ nghiệp   │        │ dùng   │       │ lượng │ đơn  │ /tháng│ lý  │
│ An Phát  │ Nâng   │ 52/50  │ 12/30 │2.1/20 │ 9/30 │340/2000│12/500│
│          │ cao    │ 🔴104% │  40%  │  11%  │ 30%  │  17%  │  2% │
│ Việt Sun │ Cơ bản │ 18/20  │  6/10 │6.2/5  │ 8/10 │ 89/500│  — │
│          │        │ 🟠 90% │  60%  │🔴124% │ 80%  │  18%  │     │
│ Bắc Việt │ Cơ bản │  9/20  │  3/10 │0.8/5  │ 4/10 │ 45/500│  — │
│          │        │  45%   │  30%  │  16%  │ 40%  │   9%  │     │
├──────────────────────────────────────────────────────────────────┤
│ 🔴 Đã vượt: 2 doanh nghiệp   🟠 Sắp chạm (≥90%): 1               │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Kỳ thống kê | Chọn tháng | ⬜ | Chuỗi | `yyyy-MM`; không vượt tháng hiện tại | Tháng hiện tại | `tenant_usages.period_month` |
| Doanh nghiệp | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `tenants.tenant_name` |
| Gói | Nhãn | 🔒 | Chuỗi | — | — | `service_packages.package_name` |
| Số người dùng | Ô kép *đã dùng/hạn mức* kèm phần trăm | 🔒 | Chuỗi | Dưới 90% bình thường · từ **90%** cảnh báo 🟠 · trên 100% vượt 🔴 | — | `tenant_usages.user_count` / `service_packages.max_users` |
| Số đơn vị | Như trên | 🔒 | Chuỗi | Như trên | — | `tenant_usages.department_count` / `max_departments` |
| Dung lượng | Như trên, đổi MB sang GB khi hiển thị | 🔒 | Chuỗi | Như trên | — | `tenant_usages.storage_used_mb` / `storage_limit_gb` |
| Số mẫu đơn xuất bản | Như trên | 🔒 | Chuỗi | Như trên | — | `tenant_usages.form_template_count` / `max_form_templates` |
| Số đơn trong kỳ | Như trên | 🔒 | Chuỗi | Như trên | — | `tenant_usages.ticket_count` / `max_tickets_per_month` |
| Số lượt gọi trợ lý | Như trên | 🔒 | Chuỗi | Hạn mức 0 → hiển thị `—` nghĩa là gói không có mô-đun | — | `tenant_usages.ai_call_count` / `max_ai_calls_per_month` |
| Cập nhật lần cuối | Cột ẩn, bật được | 🔒 | Ngày giờ | — | — | `tenant_usages.updated_at` |
| Bộ lọc mức sử dụng | Nhóm nút chọn một | ⬜ | Liệt kê | Tất cả · Sắp chạm (≥ 90%) · Đã vượt | Tất cả | *(dẫn xuất)* |
| Bộ lọc gói | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `tenants.package_id` |
| Ô tìm kiếm | Ô nhập | ⬜ | Chuỗi | ≤ 100 ký tự | Rỗng | `tenants.tenant_name`, `tenants.tenant_code` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lọc "Đã vượt"** | Luôn | Chỉ giữ tenant vượt **ít nhất một** trong 6 hạn mức | Bảng chỉ còn các tenant đó (FR-07 kịch bản 2) | — |
| **Lọc "Sắp chạm"** | Luôn | Chỉ giữ tenant có ít nhất một hạn mức đạt từ 90% tới 100% | Bảng lọc tương ứng | — |
| **Nhấp tên doanh nghiệp** | Luôn | Mở SCR-15 tab Mức sử dụng | Mở SCR-15 | — |
| **Đề xuất nâng gói** | Khi dòng có ít nhất một hạn mức vượt | Mở SCR-16 với kiểu *Chuyển sang gói khác*, gợi ý gói nhỏ nhất đáp ứng đủ mức dùng hiện tại | Mở SCR-16 | Không gói nào đủ → **MSG-69** |
| **Xuất tệp** | Luôn | Xuất bảng tính đúng bộ lọc đang hiển thị (FR-67) | Tải tệp về | — |
| *(Nền)* **Cập nhật số liệu sử dụng** | Sau mỗi thao tác có đếm hạn mức | Ghi vào `tenant_usages` của kỳ hiện tại để không phải đếm lại mỗi lần xem (mục 5.7) | | |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương bảng |
| Rỗng — chưa có tenant | *"Chưa có doanh nghiệp nào để giám sát."* |
| Rỗng do bộ lọc *Đã vượt* | ✅ *"Không có doanh nghiệp nào vượt hạn mức."* — trạng thái tốt, hiển thị tích xanh chứ không phải hình rỗng |
| Rỗng — chưa có số liệu kỳ đã chọn | *"Chưa có số liệu cho kỳ {yyyy-MM}."* kèm nút chuyển về tháng hiện tại |
| Lỗi tải | **MSG-50** |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | 20 / 50 / 100 dòng |
| Sắp xếp | Mặc định: **tỷ lệ sử dụng cao nhất trong 6 hạn mức, giảm dần** — tenant nguy cấp nhất lên đầu. Nhấp tiêu đề từng cột để sắp theo cột đó |
| Tìm kiếm | Theo tên và mã doanh nghiệp |

**h. Điều hướng** — Đến từ SCR-08, SCR-10, SCR-13. Đi tới SCR-15, SCR-16.

---

### SCR-22 — Nâng cấp cấu trúc dữ liệu

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-22 · **Role** System Admin · **FR / UC** FR-08 · UC-A07 |
| **Mục đích** | Đưa cấu trúc lưu trữ của nhiều vùng dữ liệu tenant lên phiên bản mới. **Nguyên tắc sống còn: một tenant lỗi không được làm hỏng các tenant còn lại** (BR-06) |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Nâng cấp cấu trúc dữ liệu                                        │
│ Phiên bản mới nhất của mã nguồn:  V12                            │
├──────────────────────────────────────────────────────────────────┤
│ Tổng 14 doanh nghiệp · 11 đã ở V12 · 3 cần nâng cấp              │
│ [☑ Chọn tất cả cần nâng cấp]            [▶ Chạy nâng cấp (3)]    │
├──────────────────────────────────────────────────────────────────┤
│ ☑ │ Doanh nghiệp │ Hiện tại │ Đích │ Trạng thái lần chạy        │
│ ☑ │ An Phát      │ V10      │ V12  │ —                          │
│ ☑ │ Việt Sun     │ V11      │ V12  │ ✓ V11 → V12 · 2,4 giây     │
│ ☑ │ Bắc Việt     │ V10      │ V12  │ ✕ Lỗi ở bước V11: cột       │
│   │              │          │      │   'sla_hours' đã tồn tại   │
│   │ Hoàng Hà     │ V12      │ —    │ Đã ở phiên bản mới nhất    │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Phiên bản mới nhất | Nhãn | 🔒 | Chuỗi | — | — | Phiên bản cao nhất trong bộ kịch bản nâng cấp của mã nguồn |
| Ô chọn dòng | Hộp kiểm | ⬜ | Luận lý | Chỉ bật được với tenant có phiên bản thấp hơn bản mới nhất **và** trạng thái `ACTIVE` hoặc `SUSPENDED` | Không chọn | — |
| Doanh nghiệp | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `tenants.tenant_name` |
| Phiên bản hiện tại | Nhãn | 🔒 | Chuỗi | Rỗng nghĩa là tenant chưa khởi tạo xong | — | `tenants.schema_version` |
| Phiên bản đích | Nhãn | 🔒 | Chuỗi | = phiên bản mới nhất | — | *(dẫn xuất)* |
| Trạng thái lần chạy | Ô kết quả | 🔒 | Chuỗi | Ba giá trị: chưa chạy · thành công kèm *trước → sau* và thời gian · lỗi kèm **bước lỗi và thông điệp cụ thể** | — | Dòng `tenant_schema_upgrades` mới nhất của doanh nghiệp: `status`, `from_version` → `to_version`, `duration_ms`; khi lỗi thêm `failed_script`, `error_message`. Chưa có dòng nào → *chưa chạy* *(`06` §3.2.9)* |
| Bộ lọc | Nhóm nút chọn một | ⬜ | Liệt kê | Tất cả · Cần nâng cấp · Đã mới nhất · Lần chạy trước bị lỗi | Cần nâng cấp | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Chọn tất cả cần nâng cấp** | Khi có ít nhất một tenant cần nâng cấp | Tích mọi dòng đủ điều kiện | | |
| **Chạy nâng cấp** | Khi đã chọn ít nhất một dòng | Hỏi xác nhận liệt kê tên tenant sẽ chạy; sau đó chạy **tuần tự từng tenant, mỗi tenant độc lập**, cập nhật kết quả ngay khi xong từng cái | Mỗi dòng hiện phiên bản **trước và sau** kèm thời gian; `tenants.schema_version` cập nhật; mỗi tenant ghi một dòng `tenant_schema_upgrades`; ghi `system_audit_logs` `SCHEMA_UPGRADE` | **Tenant lỗi giữ nguyên phiên bản cũ và hiện thông điệp lỗi cụ thể; các tenant còn lại vẫn được nâng cấp thành công** (BR-06, FR-08 kịch bản 2) |
| **Chạy lại một tenant lỗi** | Trên dòng có kết quả lỗi | Chạy lại riêng tenant đó — **ghi một dòng `tenant_schema_upgrades` mới**, không sửa dòng lỗi cũ | Cập nhật kết quả dòng đó | Lỗi lần nữa → cập nhật thông điệp mới |
| **Xem chi tiết lỗi** | Trên dòng có kết quả lỗi | Mở khối gập chứa thông điệp đầy đủ và tên bước kịch bản bị hỏng | | |
| **Nhấp tên doanh nghiệp** | Luôn | Mở SCR-15 tab Kết nối dữ liệu | | |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang chạy | Mỗi dòng có chỉ báo riêng: chờ · đang chạy · xong · lỗi. **Không dùng một thanh tiến trình chung** — người dùng cần biết đang ở tenant nào. Nút *Chạy nâng cấp* bị khoá tới khi xong |
| Rỗng — mọi tenant đã mới nhất | ✅ *"Tất cả doanh nghiệp đã ở phiên bản cấu trúc mới nhất (V12)."* |
| Rỗng do bộ lọc | *"Không có doanh nghiệp nào khớp bộ lọc."* |
| Lỗi tải | **MSG-50** |
| Có tenant đang khởi tạo lỗi | Dòng đó hiển thị mờ, không chọn được, kèm chú giải *"Doanh nghiệp chưa khởi tạo xong"* |

**g. Phân trang, sắp xếp, tìm kiếm** — sắp xếp mặc định: tenant cần nâng cấp lên trước, trong đó phiên bản cũ nhất lên đầu. Không phân trang khi dưới 100 tenant.

**h. Điều hướng** — Đến từ SCR-08, SCR-10, SCR-15 tab Kết nối dữ liệu. Đi tới SCR-15.

---

### SCR-23 — Sao lưu và phục hồi

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-23 · **Role** System Admin · **FR / UC** FR-09 · UC-A08 |
| **Mục đích** | Xuất bản sao dữ liệu của một tenant thành tệp tải về, và phục hồi một tenant từ tệp bản sao. **Đây là màn hình nguy hiểm nhất của hệ thống** — phục hồi là thao tác ghi đè không đảo ngược được |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng; tenant phải đã khởi tạo xong (`status` khác `PENDING`, `PROVISIONING`, `PROVISION_FAILED`).

**c. Bố cục** — Hai khối tách bạch bằng màu: khối *Sao lưu* trung tính ở trên, khối *Phục hồi* viền cảnh báo ở dưới.

**d. Bảng trường dữ liệu**

*Khối sao lưu*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Doanh nghiệp | Ô tìm có gợi ý | ✅ | Tham chiếu | Chỉ tenant đã khởi tạo xong | Từ màn hình gọi tới | `tenants.id` |
| Lịch sử sao lưu | Bảng | 🔒 | Danh sách | — | — | `tenant_backups` của doanh nghiệp *(`06` §3.2.10)* |
| Thời điểm sao lưu | Nhãn | 🔒 | Ngày giờ | — | — | `tenant_backups.started_at` |
| Người thực hiện | Nhãn | 🔒 | Chuỗi | — | — | `system_admins.full_name` qua `tenant_backups.created_by_admin_id` — rỗng với bản sao lưu tự động hằng ngày |
| Kích thước tệp | Nhãn | 🔒 | Số | — | — | `tenant_backups.file_size_bytes` |

*Khối phục hồi*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Doanh nghiệp đích | Ô tìm có gợi ý | ✅ | Tham chiếu | Chỉ tenant đã khởi tạo xong | Rỗng | `tenants.id` |
| Tệp bản sao | Tải tệp | ✅ | Tệp | Đuôi `sql` hoặc `zip`; tối đa 2 GB; **phải là bản sao của đúng tenant đích** — mã tenant trong tệp phải khớp | Rỗng | — |
| Thông tin đọc được từ tệp | Khối chỉ đọc | 🔒 | Chuỗi | Hiện mã tenant, thời điểm sao lưu, phiên bản cấu trúc trong tệp | — | *(dẫn xuất — đọc phần đầu tệp)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Sao lưu ngay** | Khi đã chọn doanh nghiệp | Xuất toàn bộ vùng dữ liệu của tenant thành tệp | Tải tệp về; ghi một dòng `tenant_backups` loại `MANUAL` và `system_audit_logs` hành động `BACKUP` kèm thời điểm và người thực hiện (FR-09 kịch bản 1) | Không kết nối được vùng dữ liệu → **MSG-51** |
| **Chọn tệp bản sao** | Ở khối phục hồi | Đọc phần đầu tệp, hiển thị mã tenant và thời điểm | Hiện khối thông tin đọc được | Tệp không đúng định dạng → **MSG-54**; mã tenant trong tệp khác tenant đích → **MSG-55**, chặn phục hồi |
| **Phục hồi** | Khi đã chọn tenant đích và tệp hợp lệ | Mở SCR-23-M1 | Xem SCR-23-M1 | — |
| **Tải lại bản sao cũ** | Trên dòng lịch sử | Tải lại tệp đã sao lưu trước đó | Tải tệp về | Tệp đã bị dọn theo chính sách giữ 7 bản gần nhất (NFR-41) → **MSG-56** |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang sao lưu | Thanh tiến trình kèm dòng *"Đang xuất dữ liệu, không đóng trang"*; khoá nút |
| Đang phục hồi | Thanh tiến trình, khoá **toàn bộ** màn hình, kèm cảnh báo *"Doanh nghiệp tạm thời không truy cập được trong lúc phục hồi"* |
| Rỗng — chưa sao lưu lần nào | *"Chưa có bản sao nào cho doanh nghiệp này."* |
| Lỗi | **MSG-50**; thao tác phục hồi thất bại giữa chừng → cảnh báo nổi bật kèm hướng dẫn liên hệ, ghi nhật ký đầy đủ |

**g. Phân trang, sắp xếp, tìm kiếm** — bảng lịch sử sắp xếp theo thời điểm giảm dần, hiển thị tối đa 7 bản gần nhất.

**h. Điều hướng** — Đến từ SCR-08, SCR-15 tab Kết nối dữ liệu. Đi tới SCR-23-M1.

---

#### SCR-23-M1 — Xác nhận hai bước trước khi phục hồi

| | |
|---|---|
| **Mở từ** | SCR-23 · **FR** FR-09 · NFR-36 |
| **Bước 1** | Nền cảnh báo đỏ. *"Phục hồi sẽ **GHI ĐÈ TOÀN BỘ** dữ liệu hiện tại của **{tên doanh nghiệp}** bằng dữ liệu tại thời điểm **{thời điểm sao lưu}**. Mọi thay đổi sau thời điểm đó sẽ **mất vĩnh viễn**."* Kèm bảng so sánh: dữ liệu hiện tại có *N người dùng · N đơn · N tài liệu*; bản sao có *N người dùng · N đơn · N tài liệu* |
| **Bước 2** | Ô nhập: **gõ lại khít mã doanh nghiệp**. Hộp kiểm bắt buộc: *"Tôi đã sao lưu dữ liệu hiện tại trước khi phục hồi."* |
| **Hành động** | **Phục hồi** — chỉ bật khi cả hai điều kiện thoả · **Huỷ** |
| **Kết quả** | Thành công → dữ liệu khớp thời điểm sao lưu (FR-09 kịch bản 2); ghi `system_audit_logs` hành động khôi phục kèm tệp nguồn và người thực hiện. Thất bại → thông điệp cụ thể, ghi nhật ký |

---

### SCR-24 — Nhật ký nền tảng *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-24 · **Role** System Admin · **FR / UC** FR-10 · UC-A09 |
| **Mục đích** | Tra cứu mọi thao tác nhạy cảm ở phạm vi nền tảng. Bảng **chỉ ghi thêm** — trên toàn màn hình **không tồn tại** nút Sửa hay Xoá, và cũng không có chức năng nào ở tầng máy chủ làm được việc đó (BR-52, NFR-17, FR-10 kịch bản 2) |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Thời điểm | Nhãn | 🔒 | Ngày giờ | Hiển thị tới giây | — | `system_audit_logs.created_at` |
| Người thực hiện | Nhãn | 🔒 | Chuỗi | Rỗng nghĩa là thao tác do hệ thống tự chạy | — | `system_admins.full_name` qua `actor_admin_id` |
| Loại thao tác | Thẻ | 🔒 | Liệt kê | 17 giá trị: `LOGIN`, `LOGOUT`, `TENANT_CREATE`, `TENANT_SUSPEND`, `TENANT_RESUME`, `TENANT_TERMINATE`, `PACKAGE_CHANGE`, `INVOICE_CREATE`, `PAYMENT_RECONCILE`, `SECURITY_ALERT`, `SCHEMA_UPGRADE`, `BACKUP`, `RESTORE`, `DATA_DELETE`, `ADMIN_CREATE`, `ADMIN_LOCK`, `LOG_PURGE` *(danh mục đầy đủ ở `06` §5.12)* | — | `system_audit_logs.action` |
| Doanh nghiệp bị tác động | Nhãn, nhấp được | 🔒 | Chuỗi | Rỗng với thao tác không gắn tenant | — | `tenants.tenant_name` qua `system_audit_logs.tenant_id` |
| Đối tượng | Nhãn | 🔒 | Chuỗi | — | — | `system_audit_logs.target_type`, `target_id` |
| Nội dung thay đổi | Khối gập mở, hiển thị **trước → sau** | 🔒 | Chuỗi | — | — | `system_audit_logs.detail` |
| Địa chỉ truy cập | Cột ẩn, bật được | 🔒 | Chuỗi | — | — | `system_audit_logs.ip_address` |
| Bộ lọc khoảng thời gian | Chọn khoảng ngày | ⬜ | Ngày | Ngày đầu ≤ ngày cuối; khoảng ≤ 12 tháng | 7 ngày gần nhất | `system_audit_logs.created_at` |
| Bộ lọc doanh nghiệp | Ô tìm có gợi ý | ⬜ | Tham chiếu | — | Tất cả | `system_audit_logs.tenant_id` |
| Bộ lọc loại thao tác | Danh sách chọn nhiều | ⬜ | Liệt kê | Trong các giá trị trên | Tất cả | `system_audit_logs.action` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Mở rộng một dòng** | Luôn | Hiện `detail` dạng *trước → sau* | | |
| **Nhấp tên doanh nghiệp** | Khi dòng có tenant | Mở SCR-15 | | Tenant đã bị xoá → nhãn không nhấp được, **dòng nhật ký vẫn giữ nguyên** |
| **Xuất tệp** | Luôn | Xuất bảng tính đúng bộ lọc | Tải tệp về | — |
| **Sửa / Xoá** | **Không bao giờ hiển thị** | — | — | — |

**Ngoại lệ so với Khuôn CRUD chuẩn:** không có nút *Thêm mới*, *Sửa*, *Xoá*. Sắp xếp cố định theo `created_at` giảm dần. Không có ô tìm kiếm tự do, chỉ có ba bộ lọc. Thời hạn lưu tối thiểu 12 tháng (NFR-42, CH-11).

**h. Điều hướng** — Đến từ SCR-08. Đi tới SCR-15.

---

### SCR-25 — Tài khoản quản trị nền tảng *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-25 · **Role** System Admin · **FR / UC** FR-11 · UC-A10 |
| **Mục đích** | Quản lý chính các tài khoản System Admin. Ràng buộc quan trọng nhất: **không bao giờ để nền tảng mất hết quyền quản trị** |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tên đăng nhập | Ô nhập | ✅ | Chuỗi | 3–50 ký tự; `^[a-zA-Z0-9._-]+$`; **duy nhất**; không sửa được sau khi tạo | Rỗng | `system_admins.username` |
| Họ và tên | Ô nhập | ✅ | Chuỗi | 3–100 ký tự | Rỗng | `system_admins.full_name` |
| Địa chỉ thư điện tử | Ô nhập | ✅ | Chuỗi | 6–100 ký tự; định dạng thư hợp lệ; **duy nhất** | Rỗng | `system_admins.email` |
| Mật khẩu ban đầu | Ô nhập mật khẩu kèm nút sinh ngẫu nhiên | ✅ khi tạo mới | Chuỗi | ≥ 8 ký tự, có ít nhất một chữ cái và một chữ số (BR-15) | Sinh ngẫu nhiên 12 ký tự | `system_admins.password_hash` |
| Trạng thái | Chỉ báo | 🔒 | Liệt kê | `ACTIVE` hoặc `INACTIVE` | `ACTIVE` | `system_admins.status` |
| Lần đăng nhập gần nhất | Nhãn | 🔒 | Ngày giờ | Rỗng nghĩa là chưa đăng nhập lần nào | — | `system_admins.last_login_at` |
| Đang bị khoá tạm tới | Nhãn | 🔒 | Ngày giờ | Chỉ hiện khi còn hiệu lực | — | `system_admins.locked_until` |
| Ngày tạo | Nhãn | 🔒 | Ngày giờ | — | — | `system_admins.created_at` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tạo tài khoản** | Luôn | Ghi bản ghi `status = ACTIVE`, gửi **MAIL-07** kèm mật khẩu ban đầu | **MSG-01**; tài khoản đăng nhập được ngay vào phạm vi nền tảng | Tên đăng nhập hoặc thư trùng → **MSG-61** |
| **Khoá tài khoản** | Khi `status = ACTIVE` **và** tài khoản này không phải System Admin đang hoạt động cuối cùng | Đặt `status = INACTIVE`; huỷ mọi phiên đang mở của tài khoản đó | **MSG-01** | Là tài khoản hoạt động cuối cùng → **MSG-71**, từ chối để tránh mất hoàn toàn quyền quản trị nền tảng (BR-12) |
| **Mở khoá tài khoản** | Khi `status = INACTIVE` | Đặt `status = ACTIVE` | **MSG-01** | — |
| **Gỡ khoá tạm** | Khi `locked_until` còn hiệu lực | Đặt `locked_until = null`, `failed_login_attempts = 0` | **MSG-01** | — |
| **Đặt lại mật khẩu** | Luôn | Sinh mật khẩu mới, đặt buộc đổi ở lần đăng nhập kế, gửi **MAIL-07** | **MSG-02** | Dịch vụ thư lỗi → **MSG-52**, mật khẩu mới **vẫn có hiệu lực** |
| **Xoá** | **Không bao giờ hiển thị** — chỉ khoá, để giữ tham chiếu từ nhật ký | — | — | — |

**Ngoại lệ so với Khuôn CRUD chuẩn:** không có nút Xoá. Nút *Khoá* trên chính dòng của mình bị vô hiệu hoá kèm chú giải *"Không thể tự khoá tài khoản đang đăng nhập"*.

**h. Điều hướng** — Đến từ SCR-08. Không đi tới màn hình nào khác.

---

### SCR-26 — Báo cáo doanh thu nền tảng

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-26 · **Role** System Admin · **FR / UC** FR-65, FR-67 · UC-H04, UC-H06 |
| **Mục đích** | Trả lời: tháng này thu được bao nhiêu, gói nào bán chạy, còn bao nhiêu chưa thu. **Doanh thu chỉ tính trên hoá đơn đã thu** (FR-65) |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi nền tảng.

**c. Bố cục** — Thanh bộ lọc ở đầu · bốn thẻ số · biểu đồ cột doanh thu theo tháng · biểu đồ tròn theo gói · bảng chi tiết hoá đơn chưa thu ở cuối.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Khoảng thời gian | Chọn khoảng ngày kèm nút nhanh | ✅ | Ngày | Ngày đầu ≤ ngày cuối; khoảng ≤ 36 tháng. Nút nhanh: *Tháng này · Quý này · Năm nay · 12 tháng gần nhất* | 12 tháng gần nhất | `invoices.paid_at` với doanh thu, `invoices.issue_date` với công nợ |
| Lọc theo gói | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `tenant_subscriptions.package_id` |
| Tổng doanh thu | Thẻ số lớn | 🔒 | Số thập phân | VND; **chỉ cộng hoá đơn có `status = PAID`** | — | Tổng `invoices.amount` *(dẫn xuất)* |
| Số hoá đơn đã thu | Thẻ số | 🔒 | Số | — | — | Đếm `invoices` có `status = PAID` *(dẫn xuất)* |
| Tổng chưa thu | Thẻ số | 🔒 | Số thập phân | Cộng hoá đơn `PENDING`, `PROCESSING`, `FAILED` | — | Tổng `invoices.amount` *(dẫn xuất)* |
| Số hoá đơn quá hạn | Thẻ số cảnh báo | 🔒 | Số | Chưa thu **và** hôm nay > `due_date` | — | *(dẫn xuất)* |
| Doanh thu theo tháng | Biểu đồ cột | 🔒 | Chuỗi số | Nhóm theo tháng của `paid_at` | — | *(dẫn xuất)* |
| Doanh thu theo gói | Biểu đồ tròn kèm bảng số | 🔒 | Chuỗi số | Nhóm theo gói của kỳ hợp đồng | — | *(dẫn xuất)* |
| Bảng hoá đơn chưa thu | Bảng | 🔒 | Danh sách | Mỗi dòng: doanh nghiệp · số hoá đơn · số tiền · hạn thanh toán · số ngày quá hạn | — | `invoices`, `tenants` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Áp dụng bộ lọc** | Luôn | Tính lại toàn bộ số liệu | Các thẻ, biểu đồ và bảng cập nhật đồng thời | Khoảng thời gian không hợp lệ → lỗi dưới ô chọn ngày |
| **Xuất tệp bảng tính** | Luôn | Xuất **đúng dữ liệu đang hiển thị theo bộ lọc**, không phải toàn bộ dữ liệu (FR-67 kịch bản 1) | Tải tệp về gồm 3 trang tính: tổng hợp · theo tháng · chi tiết hoá đơn | — |
| **Nhấp một cột trên biểu đồ tháng** | Luôn | Lọc bảng chi tiết về đúng tháng đó | Bảng bên dưới thu hẹp theo tháng | — |
| **Nhấp một dòng hoá đơn chưa thu** | Luôn | Mở SCR-18 | Mở SCR-18 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương cho từng thẻ và biểu đồ, tải song song |
| Rỗng — chưa có hoá đơn nào trong khoảng | *"Không có hoá đơn nào trong khoảng thời gian đã chọn."* kèm nút mở rộng khoảng |
| Rỗng — không có hoá đơn chưa thu | ✅ *"Không có công nợ. Toàn bộ hoá đơn trong kỳ đã được thanh toán."* |
| Lỗi tải một khối | Chỉ khối đó hiện **MSG-50** |

**g. Phân trang, sắp xếp, tìm kiếm** — bảng hoá đơn chưa thu: 20 dòng mỗi trang, mặc định sắp theo số ngày quá hạn giảm dần.

**h. Điều hướng** — Đến từ SCR-08, SCR-10. Đi tới SCR-18, SCR-15.

---

### SCR-27 — Báo cáo tăng trưởng tenant *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-27 · **Role** System Admin · **FR / UC** FR-66, FR-67 · UC-H05, UC-H06 |
| **Mục đích** | Theo dõi sức khoẻ kinh doanh của nền tảng: bao nhiêu doanh nghiệp mới, bao nhiêu rời đi, bao nhiêu gia hạn |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Khoảng thời gian | Chọn khoảng tháng | ✅ | Chuỗi | `yyyy-MM`; ngày đầu ≤ ngày cuối; ≤ 36 tháng | 12 tháng gần nhất | — |
| Tenant mới trong kỳ | Thẻ số kèm biểu đồ cột theo tháng | 🔒 | Số | — | — | Đếm `tenants` theo tháng của `created_at` *(dẫn xuất)* |
| Tenant hết hạn trong kỳ | Thẻ số kèm biểu đồ | 🔒 | Số | — | — | Đếm `tenants` có `status = EXPIRED` và `expire_date` trong kỳ *(dẫn xuất)* |
| Tenant chấm dứt trong kỳ | Thẻ số kèm biểu đồ | 🔒 | Số | — | — | Đếm `tenants` theo tháng của `terminated_at` *(dẫn xuất)* |
| Tenant gia hạn trong kỳ | Thẻ số kèm biểu đồ | 🔒 | Số | Đếm kỳ hợp đồng mới **không phải kỳ đầu tiên** của tenant | — | Đếm `tenant_subscriptions` *(dẫn xuất)* |
| Tỷ lệ giữ chân | Thẻ phần trăm | 🔒 | Phần trăm | = tenant gia hạn ÷ tenant tới hạn trong kỳ; mẫu số bằng 0 → hiển thị `—` | — | *(dẫn xuất)* |
| Bảng chi tiết theo tháng | Bảng | 🔒 | Danh sách | Mỗi dòng: tháng · mới · hết hạn · chấm dứt · gia hạn · tổng đang hoạt động cuối tháng | — | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Áp dụng bộ lọc** | Luôn | Tính lại số liệu | Thẻ, biểu đồ, bảng cập nhật | Khoảng không hợp lệ → lỗi dưới ô |
| **Xuất tệp bảng tính** | Luôn | Xuất đúng dữ liệu đang hiển thị (FR-67) | Tải tệp về | — |
| **Nhấp một tháng** | Luôn | Mở SCR-13 đã lọc theo khoảng tháng đó | Mở SCR-13 | — |

**Ngoại lệ so với khuôn chuẩn:** trạng thái rỗng khi chưa đủ dữ liệu hiển thị *"Chưa đủ dữ liệu để dựng biểu đồ tăng trưởng. Cần ít nhất 2 tháng hoạt động."*

**h. Điều hướng** — Đến từ SCR-08, SCR-10. Đi tới SCR-13.

---

### SCR-28 — Kiểm chứng cô lập dữ liệu

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-28 |
| **Tên** | Kiểm chứng cô lập dữ liệu |
| **Role truy cập** | System Admin · Tenant Admin |
| **Quyền yêu cầu** | Tài khoản System Admin, hoặc vai trò Tenant Admin của chính tenant đang đăng nhập |
| **FR / UC** | FR-76 · *(NT-01 → NT-03, NFR-13)* |
| **Mục đích** | **Màn hình phục vụ trực tiếp trọng tâm học thuật của đề tài.** Cô lập dữ liệu phải *chứng minh được*, không chỉ khẳng định trong tài liệu. Màn hình này cho phép trình diễn trực quan ba điều trước Hội đồng: (1) phiên hiện tại đang phục vụ đúng vùng dữ liệu nào, (2) truy cập chéo sang tenant khác bị từ chối, (3) hai tenant dùng trùng mã và trùng tên đăng nhập vẫn không xung đột |

**b. Điều kiện truy cập**

1. Đã đăng nhập ở một trong hai phạm vi.
2. Tenant Admin chỉ thấy phần kiểm chứng của **chính tenant mình**; System Admin thấy thêm phần đối chiếu nhiều tenant.
3. Không phụ thuộc gói dịch vụ — đây là chức năng nền tảng, luôn bật.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Kiểm chứng cô lập dữ liệu                                        │
├──────────────────────────────────────────────────────────────────┤
│ ① VÙNG DỮ LIỆU ĐANG PHỤC VỤ PHIÊN NÀY                           │
│   Mã doanh nghiệp trong mã thông báo   anphat                    │
│   Vùng dữ liệu đang kết nối            anphat_db                 │
│   Người dùng của phiên                 nguyenvana                │
│   Số kết nối đang mở cho tenant này    2 / 3                     │
│   Kết luận                             ✓ KHỚP                    │
│                                                                  │
│ ② THỬ TRUY CẬP CHÉO SANG DOANH NGHIỆP KHÁC                      │
│   Nhập một định danh bất kỳ thuộc doanh nghiệp khác:             │
│   Loại đối tượng [Đơn từ ▾]   Định danh [ 5821 ]  [▶ Thử]       │
│   ┌────────────────────────────────────────────────────────┐    │
│   │ Kết quả:  ✕ KHÔNG TÌM THẤY                             │    │
│   │ Truy vấn đã chạy trên vùng dữ liệu: anphat_db          │    │
│   │ Hệ thống KHÔNG hề kết nối tới vùng dữ liệu khác.       │    │
│   │ Không có dữ liệu nào của doanh nghiệp khác được trả về.│    │
│   └────────────────────────────────────────────────────────┘    │
│                                                                  │
│ ③ THỬ SỬA MÃ DOANH NGHIỆP TRÊN ĐỊA CHỈ                          │
│   Mã trên địa chỉ  [ minhlong ]          [▶ Gọi lại]            │
│   Kết quả: Hệ thống vẫn phục vụ dữ liệu của anphat,             │
│            vì ngữ cảnh lấy từ mã thông báo, không từ địa chỉ.    │
│                                                                  │
│ ④ ĐỐI CHIẾU TRÙNG TÊN GIỮA HAI DOANH NGHIỆP  (chỉ System Admin) │
│   Mã đơn vị 'KD' tồn tại ở:  anphat ✓   minhlong ✓               │
│   Tên đăng nhập 'nguyenvana' tồn tại ở: anphat ✓  minhlong ✓     │
│   → Hai bên cùng tồn tại, không xung đột, không bên nào          │
│     nhìn thấy bên kia.                                           │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã doanh nghiệp trong mã thông báo | Nhãn | 🔒 | Chuỗi | — | — | Ngữ cảnh tenant của phiên hiện tại |
| Vùng dữ liệu đang kết nối | Nhãn đơn cách | 🔒 | Chuỗi | Phải khớp với mã doanh nghiệp ở trên | — | `tenants.db_name` |
| Người dùng của phiên | Nhãn | 🔒 | Chuỗi | — | — | `users.username` |
| Số kết nối đang mở | Nhãn dạng *hiện tại/tối đa* | 🔒 | Chuỗi | Tối đa **3 kết nối mỗi tenant** (mục 2.2.3) | — | *(dẫn xuất từ bể kết nối)* |
| Kết luận đối chiếu | Thẻ kết quả | 🔒 | Liệt kê | Khớp · **Không khớp** — trường hợp không khớp là sự cố nghiêm trọng, hiển thị nền đỏ và ghi nhật ký cảnh báo | — | *(dẫn xuất)* |
| Loại đối tượng để thử | Danh sách chọn | ✅ | Liệt kê | Đơn từ · Người dùng · Đơn vị · Mẫu đơn · Tài liệu tri thức | Đơn từ | — |
| Định danh để thử | Ô nhập số | ✅ | Số nguyên | 1 → 9.999.999.999 | Rỗng | — |
| Mã doanh nghiệp giả lập trên địa chỉ | Ô nhập | ✅ ở khối ③ | Chuỗi | 3–30 ký tự; `^[a-z0-9][a-z0-9-]*$`; phải khác mã của phiên hiện tại | Rỗng | — |
| Mã đơn vị để đối chiếu trùng | Ô nhập | ⬜ | Chuỗi | ≤ 30 ký tự | `KD` | `departments.dept_code` |
| Tên đăng nhập để đối chiếu trùng | Ô nhập | ⬜ | Chuỗi | ≤ 50 ký tự | Rỗng | `users.username` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tải trạng thái phiên** | Tự động khi mở màn hình | Đọc ngữ cảnh tenant, tên vùng dữ liệu đang kết nối, số kết nối đang mở | Khối ① hiển thị đầy đủ, kết luận **KHỚP** (NT-03) | Không khớp → nền đỏ, thông điệp *"Phát hiện sai lệch ngữ cảnh"*, ghi nhật ký mức cảnh báo |
| **Thử truy cập chéo** | Khối ② | Chạy truy vấn thật trên vùng dữ liệu của phiên hiện tại với định danh vừa nhập | Định danh thuộc tenant khác → trả **không tìm thấy**, kèm giải thích *truy vấn đã chạy trên vùng dữ liệu nào* và khẳng định **không hề kết nối sang vùng khác** (NT-02, FR-76 kịch bản 2) | Định danh tình cờ tồn tại trong chính tenant này → hiển thị đối tượng đó kèm ghi chú *"Định danh này thuộc chính doanh nghiệp của bạn"* |
| **Gọi lại với mã doanh nghiệp khác trên địa chỉ** | Khối ③ | Gửi lại một yêu cầu đọc dữ liệu với mã doanh nghiệp giả lập trên địa chỉ, giữ nguyên mã thông báo | **Hệ thống vẫn phục vụ dữ liệu của tenant trong mã thông báo** (BR-16, NFR-11, FR-13 kịch bản 2). Hiển thị cạnh nhau: mã trên địa chỉ · mã trong mã thông báo · vùng dữ liệu thực sự dùng | — |
| **Đối chiếu trùng tên** | Khối ④, chỉ System Admin | Tra cùng một mã đơn vị và tên đăng nhập ở nhiều tenant | Liệt kê tenant nào có, tenant nào không; kết luận **cùng tồn tại, không xung đột** (NT-01) | — |
| **Xuất biên bản kiểm chứng** | Luôn | Sinh tệp PDF ghi lại kết quả 4 khối kèm thời điểm | Tải tệp về — dùng làm minh chứng khi báo cáo và bảo vệ | — |

> ⚠️ **Khối ② không bao giờ được trả về dữ liệu thật của tenant khác, kể cả ở dạng thông điệp lỗi.** Thông điệp phải giống hệt trường hợp định danh không tồn tại. Nếu phân biệt *"không tồn tại"* với *"tồn tại nhưng thuộc doanh nghiệp khác"*, chính màn hình chứng minh cô lập lại trở thành công cụ dò dữ liệu xuyên tenant.

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương khối ① |
| Đang chạy phép thử | Nút chuyển trạng thái xử lý; kết quả hiện kèm thời gian chạy |
| Rỗng | Không áp dụng — khối ① luôn có nội dung |
| Lỗi | **MSG-50** ở khối gặp lỗi; các khối khác vẫn dùng được |
| Không có quyền | Người dùng tenant không giữ vai trò Tenant Admin → SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng** — Đến từ SCR-08 mục *Hệ thống* ở cả hai phạm vi. Không đi tới màn hình nào khác.

---

## 14.3. NHÓM C — TỔ CHỨC, PHÂN QUYỀN VÀ HỆ THỐNG TENANT

> Toàn bộ nhóm này thao tác trên **vùng dữ liệu riêng của một tenant**. Không bảng nào ở đây có cột phân biệt tenant — ranh giới cô lập là bản thân vùng dữ liệu (mục 6.3). Mọi màn hình đều dựng menu và kiểm tra quyền theo mục 11.3.

---

### SCR-29 — Bảng điều khiển tenant 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-29 · **Role** Tenant Admin, Người dùng nội bộ · **FR / UC** FR-62, FR-61 · UC-H01 |
| **Quyền yêu cầu** | Chỉ cần đã đăng nhập. **Nội dung thay đổi theo quyền và theo vị trí quản lý**, không theo một danh sách vai trò cứng (BR-74) |
| **Mục đích** | Màn hình đầu tiên sau khi đăng nhập tenant. Mỗi người thấy đúng nhóm số liệu tương ứng quyền của mình, **không hơn** |

**b. Điều kiện truy cập** — Đã đăng nhập phạm vi tenant; tenant `ACTIVE`; nếu `must_change_password = true` thì bị chặn ở SCR-05 trước.

**c. Bố cục — ba biến thể cộng dồn**

Bảng điều khiển được dựng theo **nguyên tắc cộng dồn**: mỗi khối chỉ render khi người dùng có quyền tương ứng. Một người vừa có `TICKET_VIEW_OWN` vừa có `TICKET_VIEW_DEPT` sẽ thấy cả hai nhóm khối.

*Biến thể 1 — người dùng chỉ có `TICKET_VIEW_OWN`*

```
┌──────────────────────────────────────────────────────────────────┐
│  Chào buổi sáng, Linh                          [+ Tạo đơn mới]   │
├──────────────────────────────────────────────────────────────────┤
│ ┌───────────────┐┌───────────────┐┌───────────────┐             │
│ │ Chờ tôi xử lý ││ Đơn tôi gửi   ││ Cần hiệu chỉnh│             │
│ │       2       ││ đang chạy: 3  ││       1       │             │
│ │ 🔴 1 quá hạn  ││               ││               │             │
│ └───────────────┘└───────────────┘└───────────────┘             │
├──────────────────────────────────────────────────────────────────┤
│  VIỆC CHỜ TÔI XỬ LÝ                            Xem tất cả →      │
│  🔴 NGHIPHEP-202609-0042 · Nguyễn Văn A · quá hạn 1 ngày         │
│  ⏰ TAMUNG-202609-0007   · Trần Thị B   · còn 3 giờ             │
├──────────────────────────────────────────────────────────────────┤
│  ĐƠN TÔI GỬI GẦN ĐÂY                           Xem tất cả →      │
│  NGHIPHEP-202609-0051 · Chờ Trưởng phòng duyệt · 2 ngày          │
│  TAMUNG-202609-0012   · ⚠ Cần hiệu chỉnh (còn 2 lần)            │
└──────────────────────────────────────────────────────────────────┘
```

*Biến thể 2 — cộng thêm khi có `TICKET_VIEW_DEPT` và là trưởng đơn vị*

```
├──────────────────────────────────────────────────────────────────┤
│  ĐƠN VỊ TÔI PHỤ TRÁCH — Phòng Kinh doanh (18 người)              │
│ ┌───────────────┐┌───────────────┐┌───────────────┐             │
│ │ Đơn đang chạy ││ Quá hạn       ││ Hoàn tất tháng│             │
│ │      14       ││ 🔴  3         ││ này: 27       │             │
│ └───────────────┘└───────────────┘└───────────────┘             │
│  Đơn quá hạn trong đơn vị:                                       │
│  🔴 TAMUNG-202609-0009 · đang ở Lê Văn C · quá 2 ngày            │
├──────────────────────────────────────────────────────────────────┤
│  ĐỀ NGHỊ CHỜ TÔI QUYẾT ĐỊNH                    Xem tất cả →      │
│  · Lê Văn C xin chuyển việc NGHIPHEP-202609-0038                 │
└──────────────────────────────────────────────────────────────────┘
```

*Biến thể 3 — cộng thêm khi có `TICKET_VIEW_ALL` và các quyền cấu hình*

```
├──────────────────────────────────────────────────────────────────┤
│  TOÀN DOANH NGHIỆP                                               │
│ ┌──────────┐┌──────────┐┌──────────┐┌──────────┐               │
│ │ Nhân viên││ Đơn vị   ││ Đơn tháng││ Mẫu đơn  │               │
│ │  52/50 🔴││   12     ││ này: 340 ││ đang bán:│               │
│ │          ││          ││          ││    9     │               │
│ └──────────┘└──────────┘└──────────┘└──────────┘               │
│  ⚠ CẢNH BÁO CẤU HÌNH                                             │
│  · 1 đơn không giải được người xử lý, đã chuyển về bạn           │
│  · 2 quy trình còn bước chưa chọn luật chọn                      │
│  · Hạn mức người dùng đã vượt: 52/50 → liên hệ nâng gói          │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu | Điều kiện hiển thị |
|---|---|:---:|---|---|---|---|---|
| Lời chào kèm tên | Nhãn | 🔒 | Chuỗi | Đổi theo giờ trong ngày | — | `users.full_name` | Luôn |
| Chờ tôi xử lý | Thẻ số nhấp được | 🔒 | Số | — | — | Đếm `ticket_steps` có `assignee_user_id` = tôi và `status IN (WAITING, IN_PROGRESS)` *(dẫn xuất)* | Luôn |
| Số quá hạn trong đó | Nhãn phụ cảnh báo | 🔒 | Số | `ticket_steps.due_date` < hiện tại | — | *(dẫn xuất)* | Khi > 0 |
| Đơn tôi gửi đang chạy | Thẻ số nhấp được | 🔒 | Số | — | — | Đếm `tickets` có `creator_user_id` = tôi và `status = PENDING` *(dẫn xuất)* | `TICKET_VIEW_OWN` |
| Đơn cần tôi hiệu chỉnh | Thẻ số nhấp được | 🔒 | Số | — | — | Đếm `tickets` có `creator_user_id` = tôi và `status = REVISION_REQUESTED` *(dẫn xuất)* | `TICKET_VIEW_OWN` |
| Danh sách việc chờ xử lý | Danh sách 5 dòng | 🔒 | Danh sách | Quá hạn lên đầu | — | `ticket_steps`, `tickets` | Luôn |
| Danh sách đơn tôi gửi gần đây | Danh sách 5 dòng | 🔒 | Danh sách | Sắp theo `submitted_at` giảm dần | — | `tickets` | `TICKET_VIEW_OWN` |
| Tên đơn vị phụ trách | Nhãn kèm số nhân viên | 🔒 | Chuỗi | Nhiều đơn vị → hiện danh sách chọn để đổi đơn vị đang xem | — | `departments.dept_name` với `manager_id` = tôi | `TICKET_VIEW_DEPT` **và** là `departments.manager_id` |
| Đơn đang chạy trong đơn vị | Thẻ số nhấp được | 🔒 | Số | Phạm vi giới hạn trong **các đơn vị tôi thực sự phụ trách** (BR-76) | — | *(dẫn xuất)* | Như trên |
| Đơn quá hạn trong đơn vị | Thẻ số cảnh báo | 🔒 | Số | — | — | *(dẫn xuất)* | Như trên |
| Đơn hoàn tất trong tháng | Thẻ số | 🔒 | Số | — | — | Đếm `tickets` có `completed_at` trong tháng *(dẫn xuất)* | Như trên |
| Đề nghị chờ tôi quyết định | Danh sách nhấp được | 🔒 | Danh sách | — | — | `ticket_transfer_requests` và `ticket_cancel_requests` có `status = PENDING` mà tôi là người quyết — xem SCR-56 | `TICKET_REASSIGN` hoặc `TICKET_CANCEL` |
| Tổng số nhân viên trên hạn mức | Thẻ số kèm cảnh báo | 🔒 | Chuỗi | Cảnh báo từ 90%, báo vượt trên 100% | — | Đếm `users` có `deleted_at` rỗng so `service_packages.max_users` *(dẫn xuất)* | `USER_VIEW` |
| Tổng số đơn vị | Thẻ số | 🔒 | Số | — | — | Đếm `departments` *(dẫn xuất)* | `ORG_VIEW` |
| Số đơn trong tháng trên hạn mức | Thẻ số | 🔒 | Chuỗi | Như trên | — | *(dẫn xuất)* | `TICKET_VIEW_ALL` |
| Số mẫu đơn đã xuất bản | Thẻ số | 🔒 | Số | — | — | Đếm `form_templates` có `status = PUBLISHED` *(dẫn xuất)* | `FORM_VIEW` |
| Cảnh báo cấu hình | Danh sách cảnh báo | 🔒 | Danh sách | Ba loại: đơn không giải được người xử lý đã chuyển về Tenant Admin (BR-46) · quy trình còn bước chưa chọn luật chọn (FR-39) · hạn mức đã vượt (FR-74) | — | *(dẫn xuất)* | Vai trò Tenant Admin |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tạo đơn mới** | `TICKET_CREATE` | Mở SCR-51 | Mở SCR-51 | Hết hạn mức số đơn tháng → **MSG-42** |
| **Nhấp thẻ *Chờ tôi xử lý*** | Luôn | Mở SCR-53 tab *chờ tôi xử lý* | Mở SCR-53 | — |
| **Nhấp thẻ *Đơn tôi gửi*** | `TICKET_VIEW_OWN` | Mở SCR-53 tab *đơn tôi gửi* | Mở SCR-53 | — |
| **Nhấp thẻ *Cần hiệu chỉnh*** | `TICKET_VIEW_OWN` | Mở SCR-53 đã lọc `status = REVISION_REQUESTED` | Mở SCR-53 | — |
| **Nhấp một dòng đơn** | Luôn | Mở SCR-54 | Mở SCR-54 | Không còn quyền xem → **MSG-30** |
| **Nhấp cảnh báo *đơn không giải được người xử lý*** | Tenant Admin | Mở SCR-54 của đơn đó | Mở SCR-54 | — |
| **Nhấp cảnh báo *bước chưa chọn luật*** | Tenant Admin | Mở SCR-46 của quy trình đó | Mở SCR-46 | — |
| **Đổi đơn vị đang xem** | Khi phụ trách nhiều hơn một đơn vị | Tính lại khối *Đơn vị tôi phụ trách* | Khối cập nhật | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương từng khối, tải song song; khối nào xong hiện trước |
| Rỗng — người dùng mới, chưa có gì | Khối hướng dẫn: *"Chào mừng bạn. Bắt đầu bằng cách tạo đơn đầu tiên."* kèm nút **Tạo đơn mới** |
| Rỗng — không có việc chờ xử lý | ✅ *"Bạn không có việc nào đang chờ. Tốt!"* |
| Rỗng — tenant chưa cấu hình xong | Chỉ với Tenant Admin: danh sách việc cần làm có đánh dấu tiến độ — *khai cấp tổ chức · dựng cây đơn vị · khai chức danh · tạo mẫu đơn · tạo quy trình · thêm nhân viên*, mỗi mục dẫn thẳng tới màn hình tương ứng |
| Lỗi tải một khối | Chỉ khối đó hiện **MSG-50** kèm nút *Thử lại* |
| Không có quyền nào | Xem SCR-08 mục f |

**g. Phân trang, sắp xếp, tìm kiếm** — mỗi danh sách hiển thị tối đa 5 dòng kèm liên kết *Xem tất cả*. Không phân trang tại chỗ.

**h. Điều hướng** — Đến từ SCR-02, SCR-05, mục *Tổng quan* trên SCR-08. Đi tới SCR-51, SCR-53, SCR-54, SCR-56, SCR-46, SCR-35.

---

### SCR-30 — Cấu hình cấp tổ chức

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-30 · **Role** Tenant Admin · **Quyền** `ORG_LEVEL_EDIT` để sửa, `ORG_VIEW` để xem · **FR / UC** FR-19 · UC-C01 |
| **Mục đích** | Khai tên và thứ tự các bậc của cây tổ chức. **Đây là màn hình đầu tiên một tenant mới phải làm** — chưa khai cấp thì chưa dựng được cây đơn vị. Mỗi tenant tự quyết định số cấp và tên gọi, **tối đa 5 cấp** (BR-20) |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `ORG_VIEW` để mở, có `ORG_LEVEL_EDIT` để sửa.
2. Không có điều kiện dữ liệu — màn hình hoạt động cả khi chưa khai cấp nào.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Tổ chức › Cấp tổ chức                        [+ Thêm cấp]        │
│ ℹ Mỗi doanh nghiệp tự đặt tên và số cấp. Tối đa 5 cấp.           │
├──────────────────────────────────────────────────────────────────┤
│ ⠿ │ Thứ tự │ Tên cấp     │ Mô tả              │ Đơn vị │ Thao tác│
│ ⠿ │   1    │ Khối        │ Cấp cao nhất       │   2    │ ✏  🗑   │
│ ⠿ │   2    │ Phòng ban   │                    │   7    │ ✏  🗑   │
│ ⠿ │   3    │ Bộ phận     │                    │   3    │ ✏  🗑   │
│ ⠿ │   4    │ Nhóm        │                    │   0    │ ✏  🗑   │
├──────────────────────────────────────────────────────────────────┤
│ Đã dùng 4/5 cấp                                                  │
│                                                                  │
│ XEM TRƯỚC CẤU TRÚC                                               │
│   Khối  →  Phòng ban  →  Bộ phận  →  Nhóm                        │
└──────────────────────────────────────────────────────────────────┘
```

Kéo thả biểu tượng ⠿ để đổi thứ tự cấp. Khối *Xem trước cấu trúc* cập nhật ngay khi thứ tự đổi.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Thứ tự | Ô nhập số, hoặc kéo thả | ✅ | Số nguyên | 1 → 5; **duy nhất trong tenant**; càng nhỏ càng cao (`06` §3.3.1) | Số kế tiếp chưa dùng | `org_levels.level_order` |
| Tên cấp | Ô nhập | ✅ | Chuỗi | 2–100 ký tự; không trùng tên cấp khác trong cùng tenant | Rỗng | `org_levels.level_name` |
| Mô tả | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `org_levels.description` |
| Số đơn vị đang dùng cấp này | Nhãn | 🔒 | Số | — | — | Đếm `departments` theo `level_id` *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Thêm cấp** | `ORG_LEVEL_EDIT` **và** số cấp hiện tại < 5 | Mở biểu mẫu thêm | Cấp mới xuất hiện cuối danh sách; **MSG-01** | Đã đủ 5 cấp → nút bị vô hiệu hoá kèm chú giải **MSG-72**; cố gọi thẳng → từ chối ở tầng máy chủ (BR-20, FR-19 kịch bản 2) |
| **Sửa** | `ORG_LEVEL_EDIT` | Mở biểu mẫu sửa | **MSG-01**; tên cấp mới hiển thị ngay trên SCR-31 và mọi nơi khác của tenant này (NT-08) | Trùng tên hoặc trùng thứ tự → **MSG-61** |
| **Kéo thả đổi thứ tự** | `ORG_LEVEL_EDIT` | Tính lại `level_order` cho toàn bộ cấp | **MSG-01**; khối xem trước cập nhật | Đổi thứ tự làm cấp cha thấp hơn cấp con của đơn vị đang có → **MSG-73**, chặn lưu |
| **Xoá** | `ORG_LEVEL_EDIT` **và** số đơn vị dùng cấp này = 0 | Hỏi xác nhận rồi xoá | **MSG-03** | Còn đơn vị dùng cấp này → **MSG-74** nêu rõ số đơn vị, yêu cầu chuyển hết đơn vị sang cấp khác trước (FR-19 kịch bản 3) |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương bảng |
| Rỗng — chưa khai cấp nào | Khối hướng dẫn nổi bật: *"Chưa khai cấp tổ chức nào. Cấp tổ chức là các bậc trong sơ đồ công ty bạn, ví dụ Phòng ban → Bộ phận → Nhóm. Hãy khai ít nhất một cấp trước khi dựng cây đơn vị."* kèm nút **Thêm cấp** và nút **Dùng bộ gợi ý 3 cấp** |
| Lỗi tải | **MSG-50** |
| Chỉ có `ORG_VIEW` | Bảng hiển thị bình thường; ba nút *Thêm cấp*, *Sửa*, *Xoá* **không render**; kéo thả bị tắt |

**g. Phân trang, sắp xếp, tìm kiếm** — không phân trang, không tìm kiếm; tối đa 5 dòng. Sắp xếp cố định theo `level_order` tăng dần.

**h. Điều hướng** — Đến từ SCR-08, SCR-29 khối hướng dẫn thiết lập. Đi tới SCR-31.

---

### SCR-31 — Sơ đồ tổ chức

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-31 · **Role** Tenant Admin · **Quyền** `ORG_EDIT` để sửa, `ORG_VIEW` để xem · **FR / UC** FR-20, FR-26 · UC-C02, UC-C08 |
| **Mục đích** | Dựng và xem cây đơn vị, gán trưởng đơn vị. **Trưởng đơn vị là *vị trí quản lý*, không phải một vai trò trong hệ phân quyền** — đây là chiều quyết định *đơn của ai thì ai duyệt*, độc lập với chiều *được bấm nút nào* (§2.3 của tài liệu yêu cầu) |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `ORG_VIEW`.
2. **Phải đã khai ít nhất một cấp tổ chức** ở SCR-30. Chưa khai → chặn thêm đơn vị kèm liên kết dẫn sang SCR-30.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Tổ chức › Sơ đồ tổ chức     [⊞ Cây] [⊟ Bảng]   [Xuất ▾] [+ Đơn vị]│
├──────────────────────────────────────────────────────────────────┤
│ [🔍 Tên hoặc mã đơn vị]                    [Mở rộng tất cả]      │
├──────────────────────────────────────────────────────────────────┤
│ ▾ 🏢 Khối Kinh doanh              KKD    Khối      12 người      │
│   │  👤 Trưởng: Nguyễn Văn A                       ✏  🗑          │
│   ▾ 🏢 Phòng Kinh doanh          PKD    Phòng ban  8 người       │
│     │  👤 Trưởng: Trần Thị B · Phó: Lê Văn C       ✏  🗑          │
│     ▸ 🏢 Bộ phận Bán lẻ          BPBL   Bộ phận    3 người       │
│     ▸ 🏢 Bộ phận Bán buôn        BPBB   Bộ phận    2 người       │
│   ▾ 🏢 Phòng Marketing           PMK    Phòng ban  4 người       │
│        ⚠ Chưa gán trưởng đơn vị                 ✏  🗑            │
│ ▾ 🏢 Khối Hỗ trợ                 KHT    Khối      9 người        │
└──────────────────────────────────────────────────────────────────┘
```

Đơn vị **chưa gán trưởng** hiển thị cảnh báo — đây là lỗi cấu hình thường gặp nhất khiến cách xác định người xử lý *theo cây tổ chức* không giải được người xử lý (BR-46).

**d. Bảng trường dữ liệu** *(biểu mẫu thêm và sửa ở SCR-31-M1)*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã đơn vị | Ô nhập | ✅ | Chuỗi | 2–30 ký tự; `^[A-Z0-9_-]+$`; **duy nhất trong tenant**; không sửa sau khi lưu | Rỗng | `departments.dept_code` |
| Tên đơn vị | Ô nhập | ✅ | Chuỗi | 2–150 ký tự | Rỗng | `departments.dept_name` |
| Mô tả chức năng | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `departments.description` |
| Cấp tổ chức | Danh sách chọn | ✅ | Tham chiếu | Chỉ trong danh mục ở SCR-30. **Phải là cấp liền sau cấp của đơn vị cha**; đơn vị gốc phải ở cấp 1 (BR-21) | Cấp liền sau cấp của đơn vị cha | `departments.level_id` |
| Đơn vị cha | Cây chọn | ⬜ | Tham chiếu | Rỗng nghĩa là đơn vị gốc. **Không được tạo vòng lặp, kể cả gián tiếp qua nhiều cấp** (BR-19). Không được chọn chính nó | Đơn vị đang chọn trên cây | `departments.parent_id` |
| Trưởng đơn vị | Ô tìm người có gợi ý | ⬜ | Tham chiếu | Chỉ nhân viên có `status = ACTIVE` và `deleted_at` rỗng. Một người được làm trưởng nhiều đơn vị | Rỗng | `departments.manager_id` |
| Phó đơn vị | Ô tìm người có gợi ý | ⬜ | Tham chiếu | Như trên; **phải khác trưởng đơn vị** | Rỗng | `departments.deputy_manager_id` |
| Số nhân viên trực thuộc | Nhãn | 🔒 | Số | — | — | Đếm `users` theo `department_id` *(dẫn xuất)* |
| Số đơn vị con | Nhãn | 🔒 | Số | — | — | Đếm `departments` theo `parent_id` *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Thêm đơn vị** | `ORG_EDIT` | Mở SCR-31-M1 | Đơn vị mới xuất hiện đúng vị trí trên cây | Vượt hạn mức số đơn vị của gói → **MSG-45** (FR-74) |
| **Sửa** | `ORG_EDIT` | Mở SCR-31-M1 ở chế độ sửa | **MSG-01**; nếu đổi trưởng đơn vị, **các bước đã phân công trước đó không đổi**, chỉ bước phân công mới mới theo người mới | Tạo vòng lặp → **MSG-75**; sai bậc cấp → **MSG-76** |
| **Xoá** | `ORG_EDIT` | Mở SCR-31-M2 | **MSG-03** | Còn nhân viên hoặc còn đơn vị con → **MSG-77** nêu rõ số nhân viên và số đơn vị con phải điều chuyển trước (BR-22) |
| **Kéo thả đổi đơn vị cha** | `ORG_EDIT` | Cập nhật `parent_id` và `level_id` cho nhánh được kéo | **MSG-01**; cây vẽ lại | Tạo vòng lặp hoặc sai bậc cấp → hoàn tác thao tác kéo, hiện **MSG-75** hoặc **MSG-76** |
| **Chuyển chế độ Cây / Bảng** | Luôn | Đổi cách hiển thị, giữ nguyên bộ lọc | | |
| **Mở rộng / thu gọn tất cả** | Chế độ cây | | | |
| **Xuất sơ đồ** | `ORG_VIEW` | Sinh tệp PNG hoặc PDF của cây | Tải tệp về; **chữ đọc được khi in khổ A4** (FR-26) | Cây quá lớn → tự chia trang, cảnh báo số trang |
| **Nhấp số nhân viên** | `USER_VIEW` | Mở SCR-35 đã lọc theo đơn vị đó | Mở SCR-35 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương ba dòng cây |
| Rỗng — chưa khai cấp tổ chức | *"Cần khai cấp tổ chức trước khi dựng cây đơn vị."* kèm nút dẫn sang SCR-30. Nút *Thêm đơn vị* bị vô hiệu hoá |
| Rỗng — đã khai cấp nhưng chưa có đơn vị | *"Chưa có đơn vị nào. Bắt đầu bằng đơn vị cấp cao nhất, ví dụ toàn công ty hoặc một khối."* kèm nút **Thêm đơn vị** |
| Rỗng do tìm kiếm | *"Không tìm thấy đơn vị nào."* kèm nút **Xoá tìm kiếm** |
| Lỗi tải | **MSG-50** |
| Chỉ có `ORG_VIEW` | Cây hiển thị đầy đủ; nút *Thêm*, *Sửa*, *Xoá* không render; kéo thả tắt; nút *Xuất sơ đồ* vẫn hiện |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | Chế độ cây không phân trang. Chế độ bảng: 20 / 50 / 100 dòng |
| Sắp xếp | Cây sắp theo tên trong từng nhánh. Bảng cho sắp theo mã, tên, cấp, số nhân viên |
| Tìm kiếm | Tìm trên mã và tên đơn vị; chế độ cây **tự mở rộng tới nút khớp** và làm nổi bật |
| Bộ lọc | Cấp tổ chức · *chỉ hiện đơn vị chưa gán trưởng* |

**h. Điều hướng** — Đến từ SCR-08, SCR-30, SCR-29. Đi tới SCR-35, SCR-36, SCR-31-M1, SCR-31-M2.

---

#### SCR-31-M1 — Thêm và sửa đơn vị

| | |
|---|---|
| **Mở từ** | SCR-31 · **FR** FR-20 · BR-19, BR-21, BR-22 |
| **Trường** | Toàn bộ bảng trường ở mục d của SCR-31 |
| **Kiểm tra khi lưu** | 1. Mã duy nhất trong tenant · 2. Cấp phải là **cấp liền sau** cấp của đơn vị cha (BR-21) · 3. Không tạo vòng lặp — duyệt ngược lên gốc để kiểm, không chỉ kiểm cha trực tiếp (BR-19) · 4. Trưởng và phó phải khác nhau · 5. Chưa vượt hạn mức số đơn vị của gói |
| **Hành động** | **Lưu** → ghi bản ghi, đóng, cây vẽ lại, **MSG-01** · **Lưu và thêm tiếp** → giữ mở, xoá trắng biểu mẫu, giữ nguyên đơn vị cha đã chọn · **Huỷ** → có thay đổi chưa lưu thì hỏi **MSG-70** |

---

#### SCR-31-M2 — Xác nhận xoá đơn vị

| | |
|---|---|
| **Mở từ** | SCR-31 · **FR** FR-20 · BR-22 |
| **Khi còn ràng buộc** | Không phải hộp xác nhận mà là **hộp từ chối**: *"Không xoá được đơn vị **{tên}** vì còn **{N} nhân viên** và **{M} đơn vị con**. Hãy điều chuyển hết sang đơn vị khác trước."* Kèm hai liên kết: *Xem danh sách nhân viên* → SCR-35 đã lọc, và *Xem đơn vị con* → SCR-31 đã mở nhánh. Chỉ có nút **Đã hiểu** |
| **Khi không còn ràng buộc** | *"Xoá đơn vị **{tên}**? Thao tác này không hoàn tác được. Các đơn cũ đã đi qua đơn vị này vẫn giữ nguyên lịch sử."* Nút **Xoá** và **Huỷ** |

---

### SCR-32 — Danh mục chức danh *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-32 · **Role** Tenant Admin · **Quyền** `POSITION_EDIT` để sửa, `POSITION_VIEW` để xem · **FR / UC** FR-21 · UC-C03 |
| **Mục đích** | Khai danh mục chức danh kèm **thứ bậc dạng số**. Thứ bậc là căn cứ cho cách xác định người xử lý *theo cấp bậc* (FR-39) và cho quy tắc chuyển tiếp lên trên (BR-60) |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã chức danh | Ô nhập | ✅ | Chuỗi | 2–30 ký tự; `^[A-Z0-9_-]+$`; **duy nhất trong tenant**; không sửa sau khi lưu | Rỗng | `positions.position_code` |
| Tên chức danh | Ô nhập | ✅ | Chuỗi | 2–100 ký tự | Rỗng | `positions.position_name` |
| Thứ bậc | Ô nhập số kèm chú thích | ✅ | Số nguyên | 1 → 99; **càng nhỏ càng cao**. Chú thích ngay dưới ô: *"Bậc 1 là cao nhất, ví dụ Giám đốc. Thứ bậc dùng cho cách xác định người xử lý theo cấp bậc."* Cho phép nhiều chức danh cùng bậc | 5 | `positions.rank_level` |
| Đơn vị áp dụng | Cây chọn | ⬜ | Tham chiếu | Rỗng nghĩa là **dùng chung toàn doanh nghiệp** | Rỗng | `positions.department_id` |
| Mô tả | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `positions.description` |
| Số nhân viên đang giữ | Nhãn | 🔒 | Số | — | — | Đếm `users` theo `position_id` *(dẫn xuất)* |
| Vai trò gán mặc định | Danh sách thẻ chọn nhiều | ⬜ | Tham chiếu | Trong danh sách vai trò của tenant. Nhân viên được đặt vào chức danh này sẽ **tự được gán các vai trò này** (FR-24) | Rỗng | `position_roles.role_id` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Thêm chức danh** | `POSITION_EDIT` | Mở biểu mẫu | **MSG-01** | Mã trùng → **MSG-61** |
| **Sửa** | `POSITION_EDIT` | Mở biểu mẫu sửa | **MSG-01**. Đổi thứ bậc → cảnh báo nếu có bước quy trình đang dùng luật *theo cấp bậc* với ngưỡng liên quan | — |
| **Xoá** | `POSITION_EDIT` **và** số nhân viên đang giữ = 0 | Hỏi xác nhận rồi xoá | **MSG-03** | Còn nhân viên giữ chức danh → **MSG-78** nêu rõ số nhân viên (BR-23) |
| **Nhấp số nhân viên** | `USER_VIEW` | Mở SCR-35 đã lọc theo chức danh | Mở SCR-35 | — |

**Ngoại lệ so với Khuôn CRUD chuẩn:** bảng có thêm **khối xem trước thang bậc** ở cuối, xếp toàn bộ chức danh theo `rank_level` tăng dần để Tenant Admin nhìn thấy ngay thứ tự thẩm quyền mình vừa khai. Sắp xếp mặc định theo `rank_level` tăng dần.

**h. Điều hướng** — Đến từ SCR-08. Đi tới SCR-35, SCR-33.

---

### SCR-33 — Danh sách vai trò *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-33 · **Role** Tenant Admin · **Quyền** `ROLE_EDIT` để sửa, `ROLE_VIEW` để xem · **FR / UC** FR-22 · UC-C04 |
| **Mục đích** | Danh sách các vai trò do tenant tự tạo. **Tenant tự do tạo vai trò và tổ hợp quyền, nhưng không tạo được quyền mới** — danh mục 38 quyền do Hệ thống định nghĩa sẵn (BR-27) |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã vai trò | Nhãn | 🔒 | Chuỗi | — | — | `roles.role_code` |
| Tên vai trò | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `roles.role_name` |
| Mô tả | Nhãn cắt sau một dòng | 🔒 | Chuỗi | — | — | `roles.description` |
| Vai trò hệ thống | Biểu tượng khoá 🔒 | 🔒 | Luận lý | `true` → không sửa, không xoá, không gỡ quyền (BR-26) | — | `roles.is_system` |
| Số quyền | Nhãn dạng *N/38* | 🔒 | Số | — | — | Đếm `role_permissions` theo `role_id` *(dẫn xuất)* |
| Số người đang giữ | Nhãn, nhấp được | 🔒 | Số | — | — | Đếm `user_roles` theo `role_id` *(dẫn xuất)* |
| Ngày tạo | Cột ẩn, bật được | 🔒 | Ngày giờ | — | — | `roles.created_at` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tạo vai trò** | `ROLE_EDIT` | Mở SCR-34 ở chế độ tạo | Mở SCR-34 | — |
| **Sửa** | `ROLE_EDIT` **và** `is_system = false` | Mở SCR-34 ở chế độ sửa | Mở SCR-34 | `is_system = true` → nút không render; gọi thẳng → từ chối ở tầng máy chủ (BR-26) |
| **Nhân bản** | `ROLE_EDIT` | Tạo vai trò mới với cùng tập quyền, tên thêm hậu tố *(bản sao)* | Mở SCR-34 với dữ liệu đã chép | — |
| **Xoá** | `ROLE_EDIT` **và** `is_system = false` **và** số người đang giữ = 0 | Hỏi xác nhận rồi xoá | **MSG-03** | Còn người giữ → **MSG-79** kèm **danh sách tên người đang giữ** và liên kết mở SCR-35 đã lọc (BR-25) |
| **Nhấp số người đang giữ** | `USER_VIEW` | Mở SCR-35 đã lọc theo vai trò | Mở SCR-35 | — |
| **Tạo quyền mới** | **Không bao giờ hiển thị** — mỗi quyền phải có một điểm kiểm tra tương ứng trong mã nguồn (BR-27, FR-22 kịch bản 4) | — | — | — |

**Ngoại lệ so với Khuôn CRUD chuẩn:** dòng vai trò hệ thống hiển thị biểu tượng khoá và nền nhạt; nút *Sửa* và *Xoá* trên dòng đó không render. Trạng thái rỗng không xảy ra — tenant mới luôn có sẵn 3 vai trò mẫu (Phụ lục A.2 của tài liệu yêu cầu).

**h. Điều hướng** — Đến từ SCR-08, SCR-32. Đi tới SCR-34, SCR-35.

---

### SCR-34 — Cấu hình vai trò và quyền

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-34 · **Role** Tenant Admin · **Quyền** `ROLE_VIEW` để xem, `ROLE_EDIT` để sửa · **FR / UC** FR-22 · UC-C04 |
| **Mục đích** | Chọn tổ hợp quyền cho một vai trò từ danh mục **38 quyền cố định**. Đây là màn hình thể hiện rõ nhất tính *tuỳ biến theo tenant* — mỗi doanh nghiệp tự dựng hệ vai trò của riêng mình mà không cần lập trình viên |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `ROLE_VIEW` để mở màn hình *(xem tập quyền — `01` Phụ lục A.1)*; chế độ sửa cần thêm `ROLE_EDIT`.
2. Ở chế độ sửa, vai trò phải tồn tại và có `is_system = false`. Vai trò hệ thống → mở ở **chế độ chỉ xem** kèm dải thông báo giải thích vì sao không sửa được.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Tổ chức › Vai trò › Kế toán trưởng                               │
├──────────────────────────────────────────────────────────────────┤
│ Mã vai trò * [KE_TOAN_TRUONG]   Tên * [Kế toán trưởng_________]  │
│ Mô tả [Duyệt các đơn tài chính và xem báo cáo________________]   │
├──────────────────────────────────────────────────────────────────┤
│ TẬP QUYỀN                              Đã chọn 6/38  [Xoá chọn]  │
│ [🔍 Tìm quyền]                                                   │
│                                                                  │
│ ▾ ☐ Tổ chức                                              0/5     │
│     ☐ Xem cây tổ chức          ☐ Thêm, sửa, xoá đơn vị          │
│     ☐ Định nghĩa cấp tổ chức   ☐ Xem danh mục chức danh         │
│     ☐ Quản lý chức danh                                          │
│ ▾ ☑ Đơn từ                                              4/11     │
│     ☑ Tạo và gửi đơn           ☑ Xem đơn của chính mình          │
│     ☐ Xem đơn của đơn vị       ☐ Xem toàn bộ đơn                │
│     ☑ Duyệt, từ chối, yêu cầu hiệu chỉnh                        │
│     ☑ Thực hiện bước xử lý     ☐ Chuyển tiếp, trình cấp trên    │
│     ☐ Ghi đè người xử lý       ☐ Huỷ đơn                        │
│     ☐ Thiết lập uỷ quyền phê duyệt                              │
│ ▾ ☑ Báo cáo                                              2/2     │
│     ☑ Xem báo cáo              ☑ Xuất báo cáo ra tệp            │
│ ▸ ☐ Nhân sự 0/5   ▸ ☐ Phân quyền 0/2   ▸ ☐ Mẫu đơn 0/6          │
│ ▸ ☐ Quy trình 0/4  ▸ ☐ Trợ lý ảo 0/2   ▸ ☐ Hệ thống 0/2        │
├──────────────────────────────────────────────────────────────────┤
│ ℹ Danh mục quyền do Hệ thống định nghĩa. Doanh nghiệp không      │
│   tạo thêm quyền mới, nhưng tự do kết hợp 38 quyền này.          │
│                                    [Huỷ]  [Lưu vai trò]          │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã vai trò | Ô nhập | ✅ | Chuỗi | 2–30 ký tự; `^[A-Z0-9_]+$`; **duy nhất trong tenant**; không sửa sau khi lưu | Sinh gợi ý từ tên | `roles.role_code` |
| Tên vai trò | Ô nhập | ✅ | Chuỗi | 2–100 ký tự | Rỗng | `roles.role_name` |
| Mô tả | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `roles.description` |
| Vai trò hệ thống | 🔒 ẩn | 🔒 | Luận lý | **Luôn `false` với vai trò do tenant tạo.** Không có ô nào trên giao diện đặt được giá trị này | `false` | `roles.is_system` |
| Ô tìm quyền | Ô nhập | ⬜ | Chuỗi | ≤ 100 ký tự; tìm trên tên hiển thị của quyền, không phân biệt hoa thường và dấu | Rỗng | `permissions.perm_name` |
| Nhóm quyền | Khối gập mở kèm hộp kiểm nhóm | ⬜ | Danh sách | 9 nhóm theo `permissions.module`; tích hộp kiểm nhóm = chọn toàn bộ quyền trong nhóm | Gập sẵn trừ nhóm đã có quyền được chọn | `permissions.module` |
| Từng quyền | Hộp kiểm kèm tên hiển thị | ⬜ | Luận lý | Hiển thị **tên nghiệp vụ** (*"Duyệt, từ chối, yêu cầu hiệu chỉnh"*), không hiển thị mã kỹ thuật `TICKET_APPROVE` trừ khi rê chuột | Không chọn | `role_permissions` giữa `roles.id` và `permissions.id` |
| Số quyền đã chọn | Nhãn dạng *N/38* | 🔒 | Số | — | 0 | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lưu vai trò** | `ROLE_EDIT` **và** `is_system = false` | Ghi `roles`, ghi lại toàn bộ `role_permissions` | **MSG-01**; về SCR-33. Người được gán vai trò này **chỉ truy cập đúng các chức năng đã chọn**, các chức năng khác bị chặn ở cả giao diện lẫn tầng máy chủ (FR-22 kịch bản 1, NT-09) | Mã trùng → **MSG-61**; chưa chọn quyền nào → **MSG-80** hỏi xác nhận *"Vai trò không có quyền nào. Người được gán sẽ không truy cập được chức năng nào. Vẫn lưu?"* |
| **Tích hộp kiểm nhóm** | Luôn | Chọn hoặc bỏ chọn toàn bộ quyền trong nhóm | Bộ đếm cập nhật | — |
| **Tìm quyền** | Luôn | Lọc danh sách quyền, tự mở rộng nhóm có kết quả | Danh sách thu hẹp, từ khớp được làm nổi bật | Không kết quả → *"Không có quyền nào khớp."* |
| **Xoá chọn** | Khi đã chọn ít nhất một quyền | Bỏ chọn toàn bộ | Bộ đếm về 0 | — |
| **Huỷ** | Luôn | Có thay đổi chưa lưu → **MSG-70** | Về SCR-33 | — |
| **Sửa vai trò hệ thống** | **Không bao giờ** | — | — | Mọi thao tác sửa tên, gỡ quyền hoặc xoá đều bị từ chối (BR-26, FR-22 kịch bản 2) |
| **Tạo quyền mới** | **Không bao giờ hiển thị** | — | — | — |
| *(Nền)* **Hiệu lực với phiên đang mở** | Sau khi lưu | Quyền mới **có hiệu lực ngay ở tầng máy chủ** với người đang đăng nhập `[GIẢ ĐỊNH — CH-13]` | Người bị gỡ quyền thao tác tiếp sẽ bị từ chối | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương biểu mẫu và 9 nhóm quyền |
| Chế độ xem vai trò hệ thống | Dải thông báo ở đầu: *"Đây là vai trò hệ thống, giữ đủ 38 quyền và không sửa được. Vai trò này bảo đảm doanh nghiệp luôn còn ít nhất một người quản trị đầy đủ."* Mọi hộp kiểm bị vô hiệu hoá, nút *Lưu* không render |
| Rỗng | Không áp dụng — 38 quyền luôn có sẵn sau khi khởi tạo tenant |
| Lỗi tải danh mục quyền | **MSG-50**; không cho lưu |
| Không có `ROLE_VIEW` | SCR-09 với **MSG-30** |
| Có `ROLE_VIEW`, không có `ROLE_EDIT` | Toàn bộ ô chỉ đọc; nút *Lưu vai trò* không render *(theo khuôn SCR-36)* |

**g. Phân trang, sắp xếp, tìm kiếm** — không phân trang; 38 quyền gom trong 9 nhóm gập mở được. Thứ tự nhóm cố định theo mục 11.3.

**h. Điều hướng** — Đến từ SCR-33. Đi tới SCR-33, SCR-35.

---

### SCR-35 — Danh sách nhân viên

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-35 · **Role** Tenant Admin · **Quyền** `USER_VIEW` để xem, `USER_CREATE` và `USER_EDIT` để sửa, `USER_LOCK` để khoá · **FR / UC** FR-23, FR-25 · UC-C05, UC-C07 |
| **Mục đích** | Danh sách toàn bộ nhân viên của doanh nghiệp, kèm đơn vị, chức danh, vai trò và trạng thái tài khoản. Là nơi kiểm soát **hạn mức số người dùng** của gói |

**b. Điều kiện truy cập** — Đã đăng nhập; có `USER_VIEW`.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Tổ chức › Nhân viên          52/50 người 🔴      [+ Thêm nhân viên]│
│ ⚠ Đã vượt hạn mức số người dùng của gói Nâng cao (50).           │
│   Không thêm được tài khoản mới. Liên hệ nâng gói.               │
├──────────────────────────────────────────────────────────────────┤
│ [🔍 Tên, tên đăng nhập, thư]  [Đơn vị ▾][Chức danh ▾][Vai trò ▾] │
│                                          [Trạng thái ▾]          │
├──────────────────────────────────────────────────────────────────┤
│ │ Họ tên        │ Đơn vị     │ Chức danh │ Vai trò    │ Trạng thái│
│ │ Nguyễn Văn A  │ Khối KD    │ Giám đốc  │ Quản trị DN│ ● Hoạt động│
│ │ nguyenvana    │            │ (bậc 1)   │            │           │
│ │ Trần Thị B    │ Phòng KD   │ Trưởng    │ Quản lý    │ ● Hoạt động│
│ │ tranthib      │ 👤 Trưởng  │ phòng (2) │            │           │
│ │ Lê Văn C      │ BP Bán lẻ  │ Nhân viên │ Nhân viên  │ ⏸ Đã khoá │
│ │ levanc        │            │ (bậc 3)   │            │           │
└──────────────────────────────────────────────────────────────────┘
```

Biểu tượng 👤 cạnh tên đơn vị cho biết người này là **trưởng đơn vị** đó — nhắc rằng đây là *vị trí quản lý*, khác với cột *Vai trò* vốn là *quyền hạn*.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Ảnh đại diện | Hình tròn nhỏ | 🔒 | Tệp | — | Chữ cái đầu trên nền màu | `users.avatar_url` |
| Họ và tên | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `users.full_name` |
| Tên đăng nhập | Nhãn phụ đơn cách | 🔒 | Chuỗi | — | — | `users.username` |
| Địa chỉ thư | Cột ẩn, bật được | 🔒 | Chuỗi | — | — | `users.email` |
| Đơn vị | Nhãn kèm biểu tượng trưởng đơn vị | 🔒 | Chuỗi | Rỗng → hiển thị *"Chưa gán"* và đánh dấu cảnh báo | — | `departments.dept_name` qua `users.department_id`; biểu tượng khi `departments.manager_id` = người này |
| Chức danh | Nhãn kèm thứ bậc | 🔒 | Chuỗi | Rỗng → *"Chưa gán"* | — | `positions.position_name`, `positions.rank_level` |
| Vai trò | Nhóm thẻ nhỏ | 🔒 | Danh sách | Quá 2 vai trò → hiển thị 2 thẻ và *+N* | — | `roles.role_name` qua `user_roles` |
| Trạng thái | Chỉ báo tròn | 🔒 | Liệt kê | `ACTIVE`, `INACTIVE`, `LOCKED` | — | `users.status` |
| Đang khoá tạm | Biểu tượng kèm chú giải | 🔒 | Ngày giờ | Chỉ hiện khi `locked_until` còn hiệu lực | — | `users.locked_until` |
| Lần đăng nhập gần nhất | Cột ẩn, bật được | 🔒 | Ngày giờ | Rỗng → *"Chưa đăng nhập"* | — | `users.last_login_at` |
| Ô tìm kiếm | Ô nhập | ⬜ | Chuỗi | ≤ 100 ký tự; tìm trên họ tên, tên đăng nhập, thư; không phân biệt hoa thường và dấu | Rỗng | `users.full_name`, `username`, `email` |
| Bộ lọc đơn vị | Cây chọn nhiều | ⬜ | Tham chiếu | Chọn đơn vị cha → bao gồm cả đơn vị con | Tất cả | `users.department_id` |
| Bộ lọc chức danh | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `users.position_id` |
| Bộ lọc vai trò | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `user_roles.role_id` |
| Bộ lọc trạng thái | Danh sách chọn nhiều | ⬜ | Liệt kê | `ACTIVE`, `INACTIVE`, `LOCKED` | `ACTIVE` | `users.status` |
| Số người trên hạn mức | Nhãn ở phần đầu trang | 🔒 | Chuỗi | Cảnh báo từ 90%, báo vượt trên 100% | — | Đếm `users` có `deleted_at` rỗng so `service_packages.max_users` *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Thêm nhân viên** | `USER_CREATE` | Kiểm hạn mức trước, rồi mở SCR-36 | Mở SCR-36 | Đã đạt hạn mức → **MSG-40** nêu rõ *hạn mức · số hiện tại · cách xử lý* (FR-23 kịch bản 3, NT-22) |
| **Nhấp họ tên** | `USER_VIEW` | Mở SCR-36 | Mở SCR-36 | — |
| **Khoá tài khoản** | `USER_LOCK` **và** `status = ACTIVE` | Mở SCR-35-M1 | Xem SCR-35-M1 | Là người duy nhất giữ vai trò Tenant Admin → **MSG-81** (BR-30) |
| **Mở khoá tài khoản** | `USER_LOCK` **và** `status = LOCKED` *(`INACTIVE` là nhân viên đã nghỉ việc — xoá mềm, không mở khoá)* | Mở SCR-35-M1 | Xem SCR-35-M1 | — |
| **Gỡ khoá tạm** | `USER_LOCK` **và** `locked_until` còn hiệu lực | Đặt `locked_until = null`, `failed_login_attempts = 0` | **MSG-01** | — |
| **Đặt lại mật khẩu** | `USER_RESET_PASSWORD` | Mở SCR-36-M2 | Xem SCR-36-M2 | — |
| **Gán vai trò hàng loạt** | `ROLE_EDIT` **và** đã chọn ít nhất một dòng | Mở SCR-36-M1 ở chế độ nhiều người | Vai trò được gán cho mọi người đã chọn; **MSG-01** | — |
| **Xuất danh sách** | `USER_VIEW` | Xuất bảng tính đúng bộ lọc đang hiển thị | Tải tệp về | — |
| **Nhập từ tệp bảng tính** | `USER_CREATE` | Mở **SCR-65** | Mở SCR-65 | Đã đạt hạn mức số người dùng → **MSG-40**, không mở màn hình |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương bảng |
| Rỗng — chỉ có tài khoản quản trị đầu tiên | *"Doanh nghiệp mới có 1 tài khoản. Thêm nhân viên để họ gửi và xử lý đơn."* kèm nút **Thêm nhân viên** và nút **Nhập từ tệp bảng tính** |
| Rỗng do bộ lọc | *"Không có nhân viên nào khớp bộ lọc."* kèm nút **Xoá bộ lọc** |
| Đã vượt hạn mức | Dải cảnh báo ở đầu trang; nút *Thêm nhân viên* bị vô hiệu hoá kèm chú giải **MSG-40** |
| Lỗi tải | **MSG-50** |
| Chỉ có `USER_VIEW` | Bảng hiển thị đầy đủ; các nút *Thêm*, *Khoá*, *Đặt lại mật khẩu*, *Gán vai trò* không render |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | 20 / 50 / 100 dòng |
| Sắp xếp | Mặc định theo họ tên tăng dần theo thứ tự chữ cái tiếng Việt. Nhấp tiêu đề để sắp theo đơn vị, chức danh, trạng thái, lần đăng nhập gần nhất |
| Tìm kiếm | Một ô, tìm trên họ tên, tên đăng nhập và thư, áp dụng sau 400 ms |
| Bộ lọc | Bốn bộ lọc, hiển thị dạng thẻ gỡ được; giữ nguyên khi quay lại từ SCR-36 |

**h. Điều hướng** — Đến từ SCR-08, SCR-31, SCR-32, SCR-33, SCR-29. Đi tới SCR-36, SCR-35-M1, SCR-36-M1, SCR-36-M2.

---

#### SCR-35-M1 — Khoá và mở khoá tài khoản

| | |
|---|---|
| **Mở từ** | SCR-35, SCR-36 · **FR** FR-25 · BR-30, BR-44 |

| Biến thể | Nội dung | Trường | Kết quả |
|---|---|---|---|
| **Khoá** | *"Khoá tài khoản **{họ tên}**? Người này sẽ không đăng nhập được nữa. **Toàn bộ đơn cũ và nhật ký phê duyệt của họ vẫn tra cứu được đầy đủ.** Người bị khoá cũng sẽ bị loại khỏi danh sách ứng viên khi phân công bước mới."* | *Lý do* — bắt buộc, 5–500 ký tự | `users.status = LOCKED` *(khoá tạm ngừng truy cập, mở lại được; `INACTIVE` dành cho xoá mềm khi nghỉ việc — SCR-36-M3)*; huỷ mọi phiên đang mở; ghi `tenant_audit_logs` hành động `USER_LOCK`. **Người bị khoá bị loại khỏi nhóm ứng viên** ở mọi lần phân công sau đó (BR-44, FR-25 kịch bản 2) |
| **Mở khoá** | *"Mở khoá tài khoản **{họ tên}**? Người này đăng nhập lại được ngay."* | *Lý do* — tuỳ chọn | `users.status = ACTIVE` |

> **Cảnh báo bổ sung khi người bị khoá đang giữ việc.** Nếu người này đang là `assignee_user_id` của một hoặc nhiều `ticket_steps` chưa xong, hộp thoại liệt kê các đơn đó và nhắc: *"{N} đơn đang chờ người này xử lý. Sau khi khoá, hãy dùng chức năng ghi đè người xử lý để chuyển sang người khác."* Khoá **vẫn thực hiện được** — đơn không tự chuyển, tránh việc khoá tài khoản làm đổi kết quả phân công ngoài ý muốn.

---

### SCR-36 — Hồ sơ nhân viên

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-36 · **Role** Tenant Admin · **Quyền** `USER_CREATE` khi tạo, `USER_EDIT` khi sửa, `USER_VIEW` khi xem · **FR / UC** FR-23, FR-24 · UC-C05, UC-C06 |
| **Mục đích** | Tạo và sửa hồ sơ một nhân viên, gán đơn vị, chức danh và vai trò. **Đây là nơi duy nhất gán được hai chiều quyền cho một người**: vai trò quyết định *được bấm nút nào*, đơn vị quyết định *đơn của họ đi về đâu* |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `USER_VIEW` để mở, `USER_EDIT` để sửa.
2. Chế độ tạo mới: **phải còn hạn mức số người dùng** của gói. Hết → chặn ngay từ SCR-35 với MSG-40.
3. Chế độ sửa: nhân viên tồn tại và `deleted_at` rỗng.

**c. Bố cục** — Hai tab: *Thông tin* và *Vai trò và quyền*.

```
┌──────────────────────────────────────────────────────────────────┐
│ Nhân viên › Trần Thị B                    ● Hoạt động            │
│                        [Đặt lại mật khẩu] [Khoá tài khoản] [⋯]   │
├──────────────────────────────────────────────────────────────────┤
│ [Thông tin]  [Vai trò và quyền]                                  │
├──────────────────────────────────────────────────────────────────┤
│ ── TÀI KHOẢN ────────────────────────────────────────────────    │
│  (ảnh)   Tên đăng nhập * [tranthib_____] (không sửa được)        │
│          Thư điện tử *   [b.tran@anphat.vn_______________]       │
│ ── THÔNG TIN CÁ NHÂN ────────────────────────────────────────    │
│ Họ và tên * [Trần Thị B__________]  Điện thoại [0912345678]      │
│ Giới tính [Nữ ▾]                    Ngày sinh  [15/03/1985]      │
│ ── VỊ TRÍ TRONG TỔ CHỨC ─────────────────────────────────────    │
│ Đơn vị *    [Phòng Kinh doanh ▾]                                 │
│ Chức danh * [Trưởng phòng (bậc 2) ▾]                             │
│ ℹ Người này đang là TRƯỞNG của Phòng Kinh doanh.                 │
│   Đơn của 8 nhân viên trong phòng sẽ định tuyến về đây khi       │
│   bước dùng luật "theo cây tổ chức".  [Đổi trưởng đơn vị →]      │
│                                    [Huỷ]  [Lưu]                  │
└──────────────────────────────────────────────────────────────────┘
```

Khối chú thích về vị trí trưởng đơn vị là **có chủ ý**: nó cho Tenant Admin thấy hệ quả định tuyến ngay tại chỗ, thay vì phải suy luận từ hai màn hình khác nhau.

**d. Bảng trường dữ liệu**

*Tab 1 — Thông tin*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Ảnh đại diện | Tải tệp kèm xem trước | ⬜ | Tệp | `jpg`, `jpeg`, `png`; ≤ 2 MB | Chữ cái đầu trên nền màu | `users.avatar_url` |
| Tên đăng nhập | Ô nhập | ✅ | Chuỗi | 3–50 ký tự; `^[a-zA-Z0-9._-]+$`; **duy nhất trong tenant** — hai tenant khác nhau được dùng trùng (BR-14); **không sửa sau khi tạo** | Gợi ý sinh từ họ tên | `users.username` |
| Địa chỉ thư điện tử | Ô nhập | ✅ | Chuỗi | 6–100 ký tự; định dạng thư hợp lệ; **duy nhất trong tenant**; chuyển chữ thường | Rỗng | `users.email` |
| Họ và tên | Ô nhập | ✅ | Chuỗi | 3–100 ký tự | Rỗng | `users.full_name` |
| Số điện thoại | Ô nhập | ⬜ | Chuỗi | 9–20 ký tự; `^[0-9+().\s-]+$` | Rỗng | `users.phone` |
| Giới tính | Danh sách chọn | ⬜ | Liệt kê | `MALE`, `FEMALE`, `OTHER` | Rỗng | `users.gender` |
| Ngày sinh | Chọn ngày | ⬜ | Ngày | Từ 16 đến 100 tuổi tính tới hôm nay | Rỗng | `users.dob` |
| Đơn vị | Cây chọn | ✅ | Tham chiếu | Chỉ đơn vị đang tồn tại | Rỗng | `users.department_id` |
| Chức danh | Danh sách chọn | ✅ | Tham chiếu | Chức danh có `department_id` rỗng dùng chung; chức danh gắn đơn vị chỉ chọn được khi đơn vị khớp | Rỗng | `users.position_id` |
| Ngôn ngữ giao diện | Danh sách chọn | ✅ | Liệt kê | `vi` hoặc `en` | `tenant_settings.default_language` — cố định `vi` ở phiên bản này | `users.language` |
| Buộc đổi mật khẩu lần đầu | Hộp kiểm | ✅ | Luận lý | — | `true` khi tạo mới | `users.must_change_password` |
| Trạng thái | Chỉ báo | 🔒 | Liệt kê | `ACTIVE`, `INACTIVE`, `LOCKED` | `ACTIVE` | `users.status` |
| Đang là trưởng đơn vị của | Khối chú thích | 🔒 | Danh sách | Chỉ hiện khi người này là `manager_id` của ít nhất một đơn vị | — | `departments.manager_id` *(dẫn xuất)* |

*Tab 2 — Vai trò và quyền*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Vai trò được gán | Danh sách thẻ gỡ được | ⬜ | Danh sách | Gán được nhiều vai trò; **quyền hiệu lực là hợp của các tập quyền** (FR-24 kịch bản 1) | Vai trò mặc định theo chức danh | `user_roles.role_id` |
| Nguồn gán | Nhãn phụ trên mỗi thẻ | 🔒 | Chuỗi | *Gán trực tiếp* hoặc *Mặc định theo chức danh* | — | `user_roles` và `position_roles` |
| Quyền hiệu lực | Danh sách chỉ đọc gom theo 9 nhóm | 🔒 | Danh sách | Hợp của toàn bộ quyền từ các vai trò đã gán, khử trùng lặp | — | *(dẫn xuất từ `role_permissions`)* |
| Tổng số quyền hiệu lực | Nhãn dạng *N/38* | 🔒 | Số | — | — | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lưu** *(chế độ tạo)* | `USER_CREATE` | Kiểm hạn mức lần nữa; sinh mật khẩu ban đầu; ghi `users`; gán vai trò mặc định theo chức danh; gửi **MAIL-07** | **MSG-01**; tài khoản được tạo và **một thư thông báo tài khoản đã gửi** (FR-23 kịch bản 1) | Hết hạn mức → **MSG-40**; tên đăng nhập hoặc thư trùng → **MSG-61**; dịch vụ thư lỗi → tài khoản **vẫn được tạo**, hiện **MSG-52**, cho gửi lại (BR-70) |
| **Lưu** *(chế độ sửa)* | `USER_EDIT` | Cập nhật bản ghi | **MSG-01** | Sai ràng buộc → lỗi dưới từng ô |
| **Đổi chức danh** | `USER_EDIT` | Đối chiếu `position_roles` của chức danh mới | Hỏi: *"Chức danh mới có bộ vai trò mặc định {danh sách}. Áp dụng thay cho vai trò hiện tại, hay giữ nguyên?"* | — |
| **Đổi trưởng đơn vị** | `ORG_EDIT` | Mở SCR-31-M1 của đơn vị tương ứng | Mở SCR-31-M1 | — |
| **Gán vai trò** | `ROLE_EDIT` | Mở SCR-36-M1 | Xem SCR-36-M1 | — |
| **Đặt lại mật khẩu** | `USER_RESET_PASSWORD` | Mở SCR-36-M2 | Xem SCR-36-M2 | — |
| **Khoá tài khoản** | `USER_LOCK` | Mở SCR-35-M1 | Xem SCR-35-M1 | — |
| **Xoá nhân viên** | `USER_EDIT` | Mở SCR-36-M3 | Xem SCR-36-M3 | — |
| **Xuất dữ liệu cá nhân** | `USER_EDIT` | Mở SCR-36-M4 | Xem SCR-36-M4 | — |
| **Ẩn danh dữ liệu cá nhân** | `USER_EDIT` | Mở SCR-36-M5 | Xem SCR-36-M5 | Là người duy nhất giữ vai trò Tenant Admin → **MSG-81**; là trưởng của ít nhất một đơn vị → **MSG-83** |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương biểu mẫu |
| Rỗng — chưa khai đơn vị hoặc chức danh | Ô *Đơn vị* hoặc *Chức danh* hiện *"Chưa khai. Khai trước tại màn hình Sơ đồ tổ chức / Danh mục chức danh."* kèm liên kết; **chặn lưu** vì cả hai đều bắt buộc |
| Rỗng — chưa gán vai trò nào | Tab 2 hiện *"Chưa gán vai trò nào. Người này đăng nhập được nhưng chưa truy cập được chức năng nào."* kèm nút **Gán vai trò** |
| Lỗi tải | **MSG-50** |
| Chỉ có `USER_VIEW` | Toàn bộ ô chuyển chế độ chỉ đọc; các nút hành động không render |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng; danh sách quyền hiệu lực ở tab 2 gom theo 9 nhóm, gập mở được.

**h. Điều hướng** — Đến từ SCR-35, SCR-31. Đi tới SCR-35, SCR-31-M1, và năm popup SCR-36-M1 → M5.

---

#### SCR-36-M1 — Gán vai trò cho người dùng

| | |
|---|---|
| **Mở từ** | SCR-36 tab 2 · SCR-35 khi gán hàng loạt · **FR** FR-24 · BR-29, BR-30 |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Người được gán | Nhãn, hoặc danh sách tên khi gán hàng loạt | 🔒 | — | `users.full_name` |
| Vai trò | Danh sách chọn nhiều kèm ô tìm | ✅ | Trong danh sách vai trò của tenant; hiện số quyền của mỗi vai trò | `user_roles.role_id` |
| Xem trước quyền hiệu lực | Khối chỉ đọc | 🔒 | Cập nhật ngay khi tích chọn: hợp của các tập quyền, khử trùng lặp | *(dẫn xuất)* |
| Chế độ gán hàng loạt | Nhóm nút chọn | ✅ khi gán nhiều người | *Thêm vào vai trò hiện có* hoặc *Thay thế toàn bộ vai trò hiện có* | — |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Gán** | Ghi lại `user_roles`; ghi `tenant_audit_logs` hành động `ROLE_CHANGE` kèm thay đổi trước–sau | **MSG-01**; quyền hiệu lực là **hợp** của các tập quyền | Tự gỡ vai trò Tenant Admin của chính mình → **MSG-82**, từ chối (BR-29). Gỡ vai trò Tenant Admin của **người cuối cùng còn giữ** → **MSG-81**, từ chối (BR-30) |

---

#### SCR-36-M2 — Đặt lại mật khẩu cho nhân viên

| | |
|---|---|
| **Mở từ** | SCR-35, SCR-36 · **FR** FR-23 · quyền `USER_RESET_PASSWORD` (CH-04) |

| Trường | Control | Bắt buộc | Validation | Mặc định |
|---|---|:---:|---|---|
| Cách đặt lại | Nhóm nút chọn | ✅ | *Sinh mật khẩu ngẫu nhiên và gửi thư* hoặc *Đặt mật khẩu cụ thể* | Sinh ngẫu nhiên |
| Mật khẩu mới | Ô nhập mật khẩu kèm nút sao chép | ✅ khi chọn đặt cụ thể | ≥ 8 ký tự, có ít nhất một chữ cái và một chữ số (BR-15) | Rỗng |
| Buộc đổi ở lần đăng nhập kế | Hộp kiểm | ✅ | — | `true` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Đặt lại** | Băm mật khẩu mới; đặt `must_change_password` theo lựa chọn; đặt `failed_login_attempts = 0`, `locked_until = null`; gửi **MAIL-07** | **MSG-02**. Chọn *đặt cụ thể* → hiển thị mật khẩu một lần kèm nút sao chép và cảnh báo *"Chỉ hiển thị một lần"* | Dịch vụ thư lỗi → mật khẩu **vẫn có hiệu lực**, hiện **MSG-52** |

---

#### SCR-36-M3 — Xác nhận xoá mềm nhân viên

| | |
|---|---|
| **Mở từ** | SCR-36 · **FR** FR-23 · BR-28 |
| **Nội dung** | *"Xoá nhân viên **{họ tên}**? Tài khoản sẽ không đăng nhập được và không còn xuất hiện trong danh sách. **Mọi đơn và nhật ký phê duyệt cũ vẫn hiển thị đúng tên người này.**"* Kèm thống kê: *đã gửi N đơn · đã xử lý M bước · đang giữ K việc chưa xong* |
| **Trường** | *Lý do* — bắt buộc, 5–500 ký tự |
| **Chặn khi** | Là người duy nhất giữ vai trò Tenant Admin → **MSG-81** · Là `departments.manager_id` của ít nhất một đơn vị → **MSG-83** yêu cầu gán trưởng đơn vị khác trước |
| **Kết quả** | `users.deleted_at` = thời điểm xoá, `status = INACTIVE`. **Xoá mềm, không xoá cứng** — mọi tham chiếu lịch sử giữ nguyên (BR-28, FR-23 kịch bản 2) |

---

#### SCR-36-M4 — Xuất dữ liệu cá nhân của một nhân viên

| | |
|---|---|
| **Mở từ** | SCR-36 · **FR** FR-79 · UC-C05 mở rộng · NFR-45 · CH-09 |
| **Mục đích** | Đáp ứng quyền *truy cập và sao chép dữ liệu cá nhân* theo **Nghị định 13/2023/NĐ-CP**. Tenant Admin kết xuất toàn bộ dữ liệu cá nhân đang lưu về một người thành tệp tải về |
| **Quyền** | `USER_EDIT` |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Người được xuất | Nhãn | 🔒 | Họ tên và tên đăng nhập, lấy từ hồ sơ đang mở | `users.full_name` |
| Nội dung sẽ xuất | Danh sách chỉ đọc | 🔒 | Liệt kê từng nhóm: thông tin định danh · thông tin liên hệ · đơn vị và chức danh · vai trò được gán · danh sách đơn đã gửi · danh sách bước đã xử lý | *(dẫn xuất)* |
| Định dạng tệp | Nhóm nút chọn một | ✅ | Bảng tính hoặc PDF | — |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Xuất tệp** | Kết xuất dữ liệu cá nhân của đúng người đó trong **phạm vi tenant hiện tại**; ghi `tenant_audit_logs` hành động xuất dữ liệu cá nhân kèm người thực hiện và người bị xuất | Nhận được tệp tải về trong **≤ 5 thao tác** kể từ màn hình danh sách nhân viên (NFR-45) | Không có `USER_EDIT` → từ chối ở tầng máy chủ (FR-28) |

> Thao tác này **chỉ đọc**, không đổi dữ liệu nào. Nhưng vẫn ghi nhật ký, vì biết *ai đã trích xuất dữ liệu cá nhân của ai* là một yêu cầu của chính nghị định.

---

#### SCR-36-M5 — Ẩn danh dữ liệu cá nhân của một nhân viên

| | |
|---|---|
| **Mở từ** | SCR-36 · **FR** FR-79 · UC-C05 mở rộng · NFR-46, NFR-28 · BR-52, NFR-38 · CH-09 |
| **Mục đích** | Đáp ứng quyền *xoá dữ liệu cá nhân* mà **không phá chứng cứ nghiệp vụ**. Hệ thống thay dữ liệu cá nhân bằng định danh vô danh, nhưng giữ nguyên toàn bộ nhật ký phê duyệt |
| **Quyền** | `USER_EDIT` |

**Vì sao ẩn danh chứ không xoá.** Một người làm 3 năm có thể đã duyệt hàng trăm đơn. Xoá thật thì từng ấy dòng nhật ký mất tên người duyệt, doanh nghiệp mất căn cứ đối chứng — mà **BR-52** và **NFR-38** đã chốt nhật ký là chỉ-ghi-thêm, lưu vĩnh viễn trong vòng đời tenant. Ẩn danh giải được cả hai phía.

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Cảnh báo | Khối nổi bật | 🔒 | *"Thao tác này **không thể hoàn tác**."* Kèm bảng hai cột liệt kê rõ **cái gì mất** và **cái gì giữ lại** | — |
| Sẽ bị xoá trắng | Danh sách chỉ đọc | 🔒 | Họ tên *(thay bằng định danh vô danh)* · thư điện tử · điện thoại · ảnh đại diện · ngày sinh | `users.*` |
| Sẽ giữ nguyên | Danh sách chỉ đọc | 🔒 | Toàn bộ **{N} bản ghi nhật ký phê duyệt** · **{M} đơn đã gửi** · mọi bước đã xử lý — vẫn truy vết được bằng mã định danh nội bộ | `ticket_approval_logs`, `tickets`, `ticket_steps` |
| Gõ lại họ tên để xác nhận | Ô nhập | ✅ | Phải khớp **chính xác** họ tên của người bị ẩn danh | — |
| Lý do | Ô nhập nhiều dòng | ✅ | 5–500 ký tự, ví dụ số văn bản yêu cầu của người lao động | `tenant_audit_logs` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Xác nhận ẩn danh** | Ghi đè `users.full_name` thành định danh vô danh dạng `Người dùng đã xoá #{id}`; xoá trắng các trường liên hệ và ảnh; đặt `status = INACTIVE`, `deleted_at` = thời điểm ẩn danh; **không chạm vào bảng nhật ký nào**; ghi `tenant_audit_logs` kèm người thực hiện, người bị ẩn danh và lý do | Hồ sơ hiển thị định danh vô danh; mở lại một đơn cũ vẫn thấy đủ dòng thời gian, chỉ khác là tên người xử lý đã vô danh (NFR-46) | Gõ sai họ tên xác nhận → chặn · Là người duy nhất giữ vai trò Tenant Admin → **MSG-81** · Là `departments.manager_id` của ít nhất một đơn vị → **MSG-83** |

> **Không có đường hoàn tác.** Đây thuộc nhóm thao tác phá huỷ của **NFR-28**, nên bắt buộc có bước gõ lại họ tên — cùng cơ chế mà NFR-36 dùng cho thao tác xoá dữ liệu tenant ở phạm vi nền tảng.

---

### SCR-65 — Nhập nhân viên hàng loạt từ tệp bảng tính

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-65 · **Role** Tenant Admin · **Quyền** `USER_CREATE` · **FR / UC** FR-80 · UC-C05 mở rộng · CH-21 |
| **Mục đích** | Tạo nhiều tài khoản nhân viên cùng lúc từ một tệp bảng tính, thay cho việc nhập tay từng người. Là việc đầu tiên Tenant Admin phải làm khi doanh nghiệp mới lên hệ thống |
| **Loại** | Form · **Mức đặc tả** Đầy đủ |

**b. Điều kiện truy cập**

1. Đã đăng nhập phạm vi tenant; có `USER_CREATE`.
2. Tenant còn dư hạn mức số người dùng — hết hạn mức thì lối vào ở SCR-35 hiện **MSG-40** và không mở được màn hình này (FR-74).

**c. Bố cục** — ba bước hiển thị tuần tự trên cùng một màn hình, có thanh tiến trình: **Tải tệp mẫu → Tải lên và xem trước → Xác nhận**.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tải tệp mẫu | Nút tải về | 🔒 | Tệp | Tệp mẫu có sẵn dòng tiêu đề đúng thứ tự cột và **một dòng ví dụ**; các cột tham chiếu *(đơn vị, chức danh)* kèm danh sách giá trị hợp lệ của chính tenant này | — | *(sinh từ `departments`, `positions`)* |
| Tệp tải lên | Vùng kéo thả kèm nút chọn | ✅ | Tệp | `xlsx` hoặc `csv`; ≤ 2 MB; **≤ 500 dòng** một lần | Rỗng | — |
| Số dòng đọc được | Nhãn | 🔒 | Số | Hiện ngay sau khi đọc tệp | — | *(dẫn xuất)* |
| Hạn mức còn lại | Nhãn | 🔒 | Số | Dạng *"Gói của bạn còn {K} suất người dùng"*; **{K} < số dòng hợp lệ → cảnh báo đỏ** | — | *(dẫn xuất từ gói ở Master)* |
| Bảng xem trước | Bảng có phân trang | 🔒 | — | Mỗi dòng của tệp là một hàng, kèm **cột trạng thái**: ✅ hợp lệ · ✕ lỗi kèm lý do cụ thể. Dòng lỗi tô nền cảnh báo | — | *(dẫn xuất)* |
| Cách xử lý dòng lỗi | Nhóm nút chọn một | ✅ | Liệt kê | *Bỏ qua dòng lỗi, nhập phần còn lại* · *Huỷ toàn bộ, không nhập dòng nào* | *Bỏ qua dòng lỗi* | — |
| Gửi thư thông báo tài khoản | Hộp kiểm | ✅ | Luận lý | Bật thì mỗi người được tạo nhận một thư thông báo tài khoản như FR-23 | `true` | — |

**Các lỗi được kiểm trên từng dòng:** thiếu ô bắt buộc · tên đăng nhập trùng người đã có trong tenant · tên đăng nhập trùng một dòng khác trong chính tệp · thư điện tử sai định dạng · thư điện tử trùng · đơn vị không tồn tại trong cây tổ chức · chức danh không có trong danh mục · vai trò không tồn tại.

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tải tệp mẫu** | `USER_CREATE` | Sinh tệp mẫu theo danh mục hiện tại của tenant | Tải tệp về | — |
| **Tải lên** | `USER_CREATE` | Đọc tệp, kiểm cấu trúc cột, kiểm từng dòng, **chưa ghi gì vào cơ sở dữ liệu** | Hiện bảng xem trước kèm tổng kết *"{X} dòng hợp lệ · {Y} dòng lỗi"* | Sai cấu trúc cột → **MSG-110** chỉ rõ cột thiếu hoặc thừa, không xử lý dòng nào (FR-80 kịch bản 4). Quá 500 dòng hoặc quá 2 MB → **MSG-111** |
| **Xác nhận nhập** | Có ít nhất một dòng hợp lệ | Kiểm hạn mức **một lần nữa** rồi tạo tài khoản trong **một giao dịch**; gửi thư thông báo nếu được bật; ghi `tenant_audit_logs` một bản ghi tổng hợp kèm số dòng và tên tệp | **MSG-01** kèm tổng kết *"Đã tạo {X} tài khoản"*; về SCR-35 với bộ lọc hiện người vừa tạo | Số dòng hợp lệ **vượt hạn mức còn lại** → **MSG-112** nêu rõ hạn mức, số hiện tại và số dòng trong tệp; **không tạo tài khoản nào** (FR-80 kịch bản 3, FR-74) |
| **Huỷ** | Luôn | Có tệp đã tải lên → **MSG-70** | Về SCR-35 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Chưa tải tệp | Khối hướng dẫn 3 bước kèm nút **Tải tệp mẫu** nổi bật. Ghi rõ *"Chưa có gì được tạo cho tới khi bạn bấm Xác nhận"* |
| Đang đọc tệp | Thanh tiến trình kèm số dòng đã đọc |
| Đọc xong, mọi dòng hợp lệ | Dải xanh *"{X}/{X} dòng hợp lệ. Sẵn sàng nhập."* |
| Đọc xong, có dòng lỗi | Dải cảnh báo *"{Y} dòng có lỗi."* kèm nút **Chỉ xem dòng lỗi** và nút **Tải về danh sách dòng lỗi** để sửa ngoài rồi tải lên lại |
| Vượt hạn mức | Dải đỏ chặn, nút *Xác nhận nhập* vô hiệu hoá, kèm liên kết xem gói dịch vụ hiện tại |
| Lỗi tải | **MSG-50** |
| Chỉ có `USER_VIEW` | Màn hình không render; lối vào ở SCR-35 cũng không hiện |

**g. Phân trang, sắp xếp, tìm kiếm** — bảng xem trước phân trang 50 dòng, sắp xếp mặc định theo **số dòng trong tệp** để đối chiếu được với tệp gốc. Lọc nhanh theo *chỉ dòng lỗi*.

**h. Điều hướng** — Đến từ SCR-35. Đi tới SCR-35 sau khi nhập xong hoặc huỷ.

---

### SCR-37 — Nhận diện doanh nghiệp *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-37 · **Role** Tenant Admin · **Quyền** `BRANDING_EDIT` · **FR / UC** FR-27 · UC-C09 |
| **Mục đích** | Đặt logo, màu chủ đạo và tên hiển thị của doanh nghiệp. Mỗi tenant chỉ thấy nhận diện của chính mình (FR-27 kịch bản 2) |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Logo | Tải tệp kèm khung xem trước | ⬜ | Tệp | `png`, `jpg`, `jpeg`, `svg`; ≤ 1 MB; cạnh dài ≤ 1024 px; tỷ lệ khuyến nghị 3:1 | Logo mặc định của nền tảng | `tenant_settings.logo_url` |
| Màu chủ đạo | Bộ chọn màu kèm ô nhập mã | ⬜ | Chuỗi | `^#[0-9A-Fa-f]{6}$`; **độ tương phản với chữ trắng phải ≥ 4.5:1**, không đạt thì cảnh báo (NFR-31) | Màu mặc định của nền tảng | `tenant_settings.primary_color` |
| Tên hiển thị | Ô nhập | ⬜ | Chuỗi | 3–200 ký tự | `tenants.tenant_name` *(chỉ đọc, dùng khi chưa đặt tên hiển thị)* | `tenant_settings.display_name` |
| Xem trước | Khối chỉ đọc | 🔒 | — | Mô phỏng thanh điều hướng SCR-08 và màn hình đăng nhập SCR-02 với nhận diện đang chọn | — | *(dẫn xuất)* |

> Ba trường trên nằm ở `tenant_settings` **trong vùng dữ liệu của chính tenant** (`06` §3.3.10, CH-15), nên Tenant Admin sửa được mà **không cần đường ghi nào sang Master DB** (BR-88). Tên pháp lý `tenants.tenant_name` ở Master chỉ được đọc để làm giá trị mặc định.

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tải logo lên** | `BRANDING_EDIT` | Kiểm đuôi tệp, kích thước, dung lượng | Khối xem trước cập nhật ngay | Sai đuôi hoặc quá dung lượng → **MSG-84** nêu rõ đuôi cho phép và dung lượng tối đa |
| **Chọn màu** | `BRANDING_EDIT` | Kiểm độ tương phản | Xem trước cập nhật | Tương phản dưới 4.5:1 → cảnh báo *"Màu này khó đọc với chữ trắng"*, **vẫn cho lưu** nhưng có nhắc |
| **Lưu** | `BRANDING_EDIT` | Ghi ba trường | **MSG-01**; mọi người dùng của tenant thấy nhận diện mới ở lần tải trang kế tiếp | — |
| **Khôi phục mặc định** | Khi đã tuỳ biến | Hỏi xác nhận rồi đặt lại ba trường về rỗng | **MSG-01**; quay về nhận diện nền tảng | — |

**Ngoại lệ so với khuôn chuẩn:** không có bảng, không phân trang. Trạng thái rỗng chính là trạng thái dùng nhận diện mặc định của nền tảng, hiển thị bình thường chứ không phải trạng thái thiếu dữ liệu.

**h. Điều hướng** — Đến từ SCR-08 mục *Hệ thống*. Không đi tới màn hình nào khác.

---

### SCR-38 — Nhật ký hoạt động tenant *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-38 · **Role** Tenant Admin · **Quyền** `AUDIT_VIEW` · **FR / UC** FR-77 · *(CH-03)* |
| **Mục đích** | Tra cứu thao tác nhạy cảm **trong phạm vi một tenant**: đăng nhập, thay đổi vai trò và quyền, khoá tài khoản, xuất bản mẫu đơn và quy trình, xoá dữ liệu. Là căn cứ đối chứng nội bộ khi có tranh chấp |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Thời điểm | Nhãn | 🔒 | Ngày giờ | Hiển thị tới giây | — | `tenant_audit_logs.created_at` |
| Người thực hiện | Nhãn kèm ảnh nhỏ | 🔒 | Chuỗi | Rỗng nghĩa là hệ thống tự chạy | — | `users.full_name` qua `actor_user_id` |
| Loại thao tác | Thẻ | 🔒 | Liệt kê | 16 giá trị: `LOGIN`, `LOGOUT`, `USER_CREATE`, `USER_IMPORT`, `USER_LOCK`, `USER_RESET_PASSWORD`, `USER_EXPORT_DATA`, `USER_ANONYMIZE`, `ROLE_CHANGE`, `PERMISSION_CHANGE`, `ORG_CHANGE`, `FORM_PUBLISH`, `WORKFLOW_CHANGE`, `BRANDING_CHANGE`, `LLM_KEY_CHANGE`, `LOG_PURGE` *(danh mục đầy đủ ở `06` §5.12)* | — | `tenant_audit_logs.action` |
| Đối tượng bị tác động | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `tenant_audit_logs.target_type`, `target_id` |
| Nội dung thay đổi | Khối gập mở, dạng **trước → sau** | 🔒 | Chuỗi | — | — | `tenant_audit_logs.detail` |
| Địa chỉ truy cập | Cột ẩn, bật được | 🔒 | Chuỗi | — | — | `tenant_audit_logs.ip_address` |
| Bộ lọc khoảng thời gian | Chọn khoảng ngày | ⬜ | Ngày | Ngày đầu ≤ ngày cuối; khoảng ≤ 12 tháng | 7 ngày gần nhất | `tenant_audit_logs.created_at` |
| Bộ lọc người thực hiện | Ô tìm người có gợi ý | ⬜ | Tham chiếu | — | Tất cả | `tenant_audit_logs.actor_user_id` |
| Bộ lọc loại thao tác | Danh sách chọn nhiều | ⬜ | Liệt kê | Trong các giá trị trên | Tất cả | `tenant_audit_logs.action` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Mở rộng một dòng** | Luôn | Hiện `detail` dạng *trước → sau*. Ví dụ với `ROLE_CHANGE`: *"Trần Thị B: Nhân viên → Nhân viên, Quản lý"* | | |
| **Nhấp đối tượng bị tác động** | Khi đối tượng còn tồn tại | Mở màn hình tương ứng | Mở SCR-36, SCR-40, SCR-45… | Đối tượng đã bị xoá → nhãn không nhấp được, **dòng nhật ký vẫn giữ nguyên** |
| **Xuất tệp** | `AUDIT_VIEW` | Xuất bảng tính đúng bộ lọc | Tải tệp về | — |
| **Sửa / Xoá** | **Không bao giờ hiển thị** | — | — | — |

**Ngoại lệ so với Khuôn CRUD chuẩn:** không có nút *Thêm mới*, *Sửa*, *Xoá* — bảng chỉ ghi thêm (BR-52). Sắp xếp cố định theo `created_at` giảm dần. Không có ô tìm kiếm tự do. **Chỉ thấy nhật ký của tenant mình** (FR-77 kịch bản 3) — điều này được bảo đảm bởi chính ranh giới vùng dữ liệu, không bởi một điều kiện lọc. Không có `AUDIT_VIEW` → SCR-09 với **MSG-30** (FR-77 kịch bản 2).

**h. Điều hướng** — Đến từ SCR-08 mục *Hệ thống*. Đi tới SCR-36, SCR-40, SCR-45, SCR-31.

---

## 14.4. NHÓM D — MẪU ĐƠN ĐỘNG

> Nhóm này hiện thực hoá khả năng **thêm một loại đơn mới mà không sửa mã nguồn** — một trong bốn vấn đề đặt ra ở §1.3 của tài liệu yêu cầu. Hai bất biến chi phối toàn nhóm: `form_templates` **có** đánh phiên bản, và `tickets.form_id` trỏ thẳng vào bản ghi phiên bản nên **đơn cũ mở lại vẫn đúng cấu trúc cũ** (BR-31, BR-32).

---

### SCR-39 — Danh mục lĩnh vực *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-39 · **Role** Tenant Admin · **Quyền** `CATEGORY_EDIT` · **FR / UC** FR-29 · UC-D01 |
| **Mục đích** | Khai các nhóm phân loại mẫu đơn (Nhân sự, Tài chính, Hành chính, Công nghệ thông tin…). Người dùng cuối duyệt mẫu đơn theo lĩnh vực ở SCR-51 |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã lĩnh vực | Ô nhập | ✅ | Chuỗi | 2–30 ký tự; `^[A-Z0-9_-]+$`; **duy nhất trong tenant**; không sửa sau khi lưu | Rỗng | `form_categories.category_code` |
| Tên lĩnh vực | Ô nhập | ✅ | Chuỗi | 2–100 ký tự | Rỗng | `form_categories.category_name` |
| Biểu tượng | Bộ chọn biểu tượng | ⬜ | Chuỗi | Trong bộ biểu tượng có sẵn; ≤ 50 ký tự | Biểu tượng thư mục mặc định | `form_categories.icon` |
| Thứ tự hiển thị | Ô nhập số, hoặc kéo thả | ✅ | Số nguyên | 1 → 999 | Số kế tiếp | `form_categories.order_index` |
| Mô tả | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `form_categories.description` |
| Số mẫu đơn thuộc lĩnh vực | Nhãn, nhấp được | 🔒 | Số | — | — | Đếm `form_templates` theo `category_id` *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Thêm lĩnh vực** | `CATEGORY_EDIT` | Mở biểu mẫu | **MSG-01**; lĩnh vực xuất hiện ngay trong bộ lọc của SCR-51 (FR-29 kịch bản 1) | Mã trùng → **MSG-61** |
| **Sửa** | `CATEGORY_EDIT` | Mở biểu mẫu sửa | **MSG-01** | — |
| **Kéo thả đổi thứ tự** | `CATEGORY_EDIT` | Tính lại `order_index` | **MSG-01**; thứ tự đổi ngay ở SCR-51 | — |
| **Xoá** | `CATEGORY_EDIT` **và** số mẫu đơn = 0 | Hỏi xác nhận rồi xoá | **MSG-03** | Còn mẫu đơn tham chiếu → **MSG-85** nêu rõ số mẫu đơn (FR-29 kịch bản 2) |
| **Nhấp số mẫu đơn** | `FORM_VIEW` | Mở SCR-40 đã lọc theo lĩnh vực | Mở SCR-40 | — |

**Ngoại lệ so với Khuôn CRUD chuẩn:** sắp xếp cố định theo `order_index` tăng dần, đổi bằng kéo thả. Trạng thái rỗng: *"Chưa khai lĩnh vực nào. Lĩnh vực giúp nhân viên tìm đúng loại đơn cần gửi, ví dụ Nhân sự, Tài chính, Hành chính."* kèm nút **Dùng bộ gợi ý 4 lĩnh vực**.

**h. Điều hướng** — Đến từ SCR-08. Đi tới SCR-40.

---

### SCR-40 — Danh sách mẫu đơn

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-40 · **Role** Tenant Admin · **Quyền** `FORM_VIEW` để xem, `FORM_CREATE`/`FORM_EDIT`/`FORM_PUBLISH`/`FORM_ARCHIVE` cho từng hành động · **FR / UC** FR-30, FR-34, FR-35 · UC-D02, UC-D06 |
| **Mục đích** | Quản lý vòng đời toàn bộ mẫu đơn: nháp → xuất bản → thu hồi/lưu trữ, và nhân bản. Kiểm soát **hạn mức số mẫu đơn xuất bản** của gói |

**b. Điều kiện truy cập** — Đã đăng nhập; có `FORM_VIEW`.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Mẫu đơn                     9/30 đã xuất bản    [+ Tạo mẫu đơn]  │
├──────────────────────────────────────────────────────────────────┤
│ [🔍 Mã hoặc tên]  [Lĩnh vực ▾] [Trạng thái ▾] [Loại mẫu ▾]       │
├──────────────────────────────────────────────────────────────────┤
│ Mã  │ Tên mẫu đơn    │ Lĩnh vực│ Quy trình   │ PB │ Trạng thái   │
│ NP  │ Xin nghỉ phép  │ Nhân sự │ Duyệt 2 cấp │ v3 │ ● Đang dùng  │
│     │ 12 trường · 248 đơn đã tạo              │    │ ✏ 📄 ⧉ ⏸    │
│ TU  │ Đề nghị tạm ứng│ Tài     │ Duyệt 3 cấp │ v1 │ ● Đang dùng  │
│     │ 8 trường · 37 đơn                       │    │ ✏ 📄 ⧉ ⏸    │
│ CTB │ Yêu cầu cấp    │ CNTT    │ ⚠ Chưa gán  │ —  │ ○ Nháp       │
│     │ thiết bị · 6 trường                     │    │ ✏ 📄 ⧉ 🗑    │
│ DLC │ Đăng ký làm    │ Nhân sự │ Duyệt 1 cấp │ v2 │ ⊘ Đã thu hồi │
│     │ thêm giờ                                │    │ ✏ 📄 ⧉      │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã mẫu đơn | Nhãn đơn cách | 🔒 | Chuỗi | **Giữ nguyên qua các phiên bản**; là thành phần của mã đơn (BR-49) | — | `form_templates.form_code` |
| Tên mẫu đơn | Nhãn, nhấp được | 🔒 | Chuỗi | — | — | `form_templates.form_name` |
| Mô tả | Nhãn phụ cắt một dòng | 🔒 | Chuỗi | — | — | `form_templates.description` |
| Lĩnh vực | Thẻ kèm biểu tượng | 🔒 | Chuỗi | Rỗng → *"Chưa phân loại"* | — | `form_categories.category_name` qua `category_id` |
| Loại mẫu đơn | Thẻ | 🔒 | Liệt kê | `APPROVAL` → *Đơn phê duyệt* · `SERVICE` → *Yêu cầu dịch vụ* | — | `form_templates.form_type` |
| Quy trình áp dụng | Nhãn, nhấp được | 🔒 | Chuỗi | Rỗng → cảnh báo *"Chưa gán quy trình"* — chặn xuất bản (BR-35) | — | `workflows.workflow_name` qua `form_templates.workflow_id` |
| Phiên bản hiện hành | Nhãn dạng *vN* | 🔒 | Số | — | 1 | `form_templates.version` |
| Số trường | Nhãn phụ | 🔒 | Số | — | — | Đếm `form_fields` theo `form_id` *(dẫn xuất)* |
| Số đơn đã tạo | Nhãn phụ, nhấp được | 🔒 | Số | Cộng dồn qua **mọi phiên bản** của mã mẫu đơn này | — | Đếm `tickets` *(dẫn xuất)* |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | `DRAFT` → *Nháp* · `PUBLISHED` → *Đang dùng* · `ARCHIVED` → *Đã thu hồi / Lưu trữ* | `DRAFT` | `form_templates.status` |
| Người thiết kế | Cột ẩn, bật được | 🔒 | Chuỗi | — | — | `users.full_name` qua `form_templates.created_by` |
| Ngày tạo phiên bản | Cột ẩn, bật được | 🔒 | Ngày giờ | — | — | `form_templates.created_at` |
| Số mẫu đơn xuất bản trên hạn mức | Nhãn ở phần đầu trang | 🔒 | Chuỗi | Cảnh báo từ 90%, báo vượt trên 100% | — | Đếm `form_templates` có `status = PUBLISHED` so `service_packages.max_form_templates` *(dẫn xuất)* |
| Ô tìm kiếm | Ô nhập | ⬜ | Chuỗi | ≤ 100 ký tự; tìm trên mã và tên | Rỗng | `form_code`, `form_name` |
| Bộ lọc lĩnh vực | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `form_templates.category_id` |
| Bộ lọc trạng thái | Danh sách chọn nhiều | ⬜ | Liệt kê | 3 giá trị `FormStatus` | `DRAFT` và `PUBLISHED` | `form_templates.status` |
| Bộ lọc loại mẫu | Nhóm nút chọn | ⬜ | Liệt kê | Tất cả · Đơn phê duyệt · Yêu cầu dịch vụ | Tất cả | `form_templates.form_type` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tạo mẫu đơn** | `FORM_CREATE` | Mở SCR-41 ở chế độ tạo | Mẫu đơn mới ở trạng thái **nháp**, chưa hiện với người dùng cuối (FR-30 kịch bản 1) | — |
| **Sửa** ✏ | `FORM_EDIT` | Mở SCR-41 | Mở SCR-41 | — |
| **Dựng bố cục** 📄 | `FORM_EDIT` | Mở SCR-42 | Mở SCR-42 | — |
| **Nhân bản** ⧉ | `FORM_CREATE` | Mở SCR-40-M3 | Xem SCR-40-M3 | Vượt hạn mức khi bản sao được xuất bản → chỉ chặn lúc xuất bản, không chặn lúc nhân bản |
| **Xuất bản** | `FORM_PUBLISH` **và** `status = DRAFT` | Mở SCR-40-M1 | Xem SCR-40-M1 | — |
| **Thu hồi** ⏸ | `FORM_ARCHIVE` **và** `status = PUBLISHED` | Mở SCR-40-M2 | Xem SCR-40-M2 | — |
| **Xuất bản lại** | `FORM_PUBLISH` **và** `status = ARCHIVED` | Mở SCR-40-M1 | Mẫu đơn trở lại `PUBLISHED` | Vượt hạn mức → **MSG-43** |
| **Xem lịch sử phiên bản** | `FORM_VIEW` **và** `version > 1` | Mở SCR-44 | Mở SCR-44 | — |
| **Xoá** 🗑 | `FORM_EDIT` **và** `status = DRAFT` **và** chưa có đơn nào tham chiếu | Hỏi xác nhận rồi xoá | **MSG-03** | Đã có đơn tham chiếu → **không tồn tại chức năng xoá cứng**, nút không render, chỉ có chuyển sang lưu trữ (BR-32, FR-35 kịch bản 3) |
| **Nhấp số đơn đã tạo** | `TICKET_VIEW_ALL` | Mở SCR-53 đã lọc theo mẫu đơn | Mở SCR-53 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương bảng |
| Rỗng — chưa có mẫu đơn nào | Khối hướng dẫn: *"Chưa có mẫu đơn nào. Mẫu đơn là khuôn định nghĩa các thông tin nhân viên phải khai khi gửi một loại đơn. Bắt đầu từ loại đơn dùng nhiều nhất, ví dụ Xin nghỉ phép."* kèm nút **Tạo mẫu đơn** và nút **Dùng 3 mẫu đơn gợi ý** |
| Rỗng do bộ lọc | *"Không có mẫu đơn nào khớp bộ lọc."* kèm nút **Xoá bộ lọc** |
| Đã vượt hạn mức xuất bản | Dải cảnh báo ở đầu trang; nút *Xuất bản* trên mọi dòng bị vô hiệu hoá kèm chú giải **MSG-43** |
| Lỗi tải | **MSG-50** |
| Chỉ có `FORM_VIEW` | Bảng hiển thị đầy đủ; mọi nút hành động không render trừ *Xem lịch sử phiên bản* |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | 20 / 50 / 100 dòng |
| Sắp xếp | Mặc định: mẫu đơn **đang dùng lên trước**, trong đó số đơn đã tạo giảm dần; rồi tới nháp, rồi tới đã thu hồi |
| Tìm kiếm | Theo mã và tên mẫu đơn |
| Bộ lọc | Lĩnh vực · trạng thái · loại mẫu, hiển thị dạng thẻ gỡ được |

**h. Điều hướng** — Đến từ SCR-08, SCR-39, SCR-38. Đi tới SCR-41, SCR-42, SCR-44, SCR-45, SCR-53, và ba popup SCR-40-M1 → M3.

---

#### SCR-40-M1 — Xuất bản mẫu đơn

| | |
|---|---|
| **Mở từ** | SCR-40, SCR-41, SCR-42, SCR-43 · **FR** FR-34 · BR-35, BR-36 |
| **Kiểm tra trước khi cho xuất bản** | 1. **Có ít nhất một trường** · 2. **Đã gán quy trình** · 3. Quy trình đã gán phải ở trạng thái `PUBLISHED` · 4. Mọi điều kiện của quy trình tham chiếu được tới trường có thật trong mẫu đơn này (BR-47) · 5. Chưa vượt hạn mức số mẫu đơn xuất bản của gói |
| **Khi đủ điều kiện** | *"Xuất bản mẫu đơn **{tên}**? Nhân viên sẽ chọn được mẫu đơn này để gửi đơn ngay sau khi xuất bản."* Kèm tóm tắt: *N trường · quy trình {tên} · M bước*. Nút **Xuất bản** và **Huỷ** |
| **Khi thiếu điều kiện** | Hộp từ chối liệt kê **từng điều kiện còn thiếu** kèm liên kết sửa: *"✕ Mẫu đơn chưa có trường nào → Dựng bố cục"*, *"✕ Chưa gán quy trình → Chọn quy trình"* (BR-35, FR-34 kịch bản 2). Chỉ có nút **Đã hiểu** |
| **Khi vượt hạn mức** | **MSG-43** — nêu rõ hạn mức, số hiện tại và gợi ý thu hồi bớt mẫu đơn hoặc nâng gói (BR-36, FR-74) |
| **Khi máy chủ từ chối** | Điều kiện đổi giữa lúc mở hộp và lúc bấm *Xuất bản* — ví dụ quy trình vừa bị đổi — → **MSG-113** kèm danh sách từng mục chưa đạt |
| **Kết quả** | `status = PUBLISHED`. **Nếu mẫu đơn đã từng xuất bản và có thay đổi cấu trúc** → sinh bản ghi phiên bản mới với `version + 1`, phiên bản cũ chuyển `ARCHIVED`; đơn cũ vẫn trỏ vào bản ghi phiên bản của nó (BR-31). Ghi `tenant_audit_logs` hành động `FORM_PUBLISH` |

---

#### SCR-40-M2 — Thu hồi hoặc lưu trữ mẫu đơn

| | |
|---|---|
| **Mở từ** | SCR-40 · **FR** FR-34 |
| **Nội dung** | *"Thu hồi mẫu đơn **{tên}**? Nhân viên sẽ **không tạo được đơn mới** từ mẫu này. **{N} đơn đang chạy vẫn tiếp tục chạy bình thường** và vẫn hiển thị đúng cấu trúc hiện tại."* (FR-34 kịch bản 3) |
| **Trường** | *Lý do* — tuỳ chọn, ≤ 500 ký tự |
| **Kết quả** | `status = ARCHIVED`, `archived_at` = thời điểm thu hồi, `archive_reason = WITHDRAWN`. Mẫu đơn biến mất khỏi SCR-51; đơn đang chạy không bị ảnh hưởng. Lưu trữ do có phiên bản mới thay thì ghi `archive_reason = SUPERSEDED` — hai trường hợp phân biệt được ở SCR-40, SCR-44 |

---

#### SCR-40-M3 — Nhân bản mẫu đơn

| | |
|---|---|
| **Mở từ** | SCR-40 · **FR** FR-34 |

| Trường | Control | Bắt buộc | Validation | Mặc định |
|---|---|:---:|---|---|
| Mã mẫu đơn mới | Ô nhập | ✅ | 2–30 ký tự; `^[A-Z0-9_-]+$`; **duy nhất trong tenant** (BR-49) | Mã gốc + `_COPY` |
| Tên mẫu đơn mới | Ô nhập | ✅ | 3–200 ký tự | Tên gốc + *(bản sao)* |
| Chép theo | Nhóm hộp kiểm | ✅ | *Toàn bộ trường và ràng buộc* (luôn bật, không tắt được) · *Quy trình đã gán* (tuỳ chọn) | Cả hai bật |

| Hành động | Kết quả |
|---|---|
| **Nhân bản** | Tạo `form_templates` mới `status = DRAFT`, `version = 1`; chép toàn bộ `form_fields` và `validation_rules`; mở SCR-42 của bản sao. **MSG-01** |

---

### SCR-41 — Thông tin chung mẫu đơn

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-41 · **Role** Tenant Admin · **Quyền** `FORM_CREATE` khi tạo, `FORM_EDIT` khi sửa · **FR / UC** FR-30, FR-40 · UC-D02, UC-E05 |
| **Mục đích** | Khai thông tin nhận dạng của mẫu đơn và **gán quy trình áp dụng**. Gán quy trình nằm ở đây chứ không ở màn hình quy trình, vì đây là chiều *một mẫu đơn dùng một quy trình*, còn một quy trình dùng lại được cho nhiều mẫu đơn (FR-36) |

**b. Điều kiện truy cập** — Đã đăng nhập; có `FORM_CREATE` hoặc `FORM_EDIT`. Chế độ sửa: mẫu đơn tồn tại.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Mẫu đơn › Xin nghỉ phép                        ● Đang dùng · v3  │
│ ① Thông tin ── ② Bố cục trường ── ③ Xem trước ── ④ Xuất bản     │
├──────────────────────────────────────────────────────────────────┤
│ Mã mẫu đơn *  [NP______]  ℹ Là thành phần của mã đơn:            │
│                              NP-202609-0042                      │
│ Tên mẫu đơn * [Xin nghỉ phép________________________]            │
│ Mô tả ngắn    [Dùng cho nghỉ phép năm, nghỉ việc riêng______]    │
│ Lĩnh vực      [Nhân sự ▾]                                        │
│                                                                  │
│ Loại mẫu đơn *  ● Đơn phê duyệt      ○ Yêu cầu dịch vụ          │
│   ℹ Loại mẫu đơn chỉ dùng để GỢI Ý luật chọn phù hợp             │
│     khi cấu hình quy trình. Không ràng buộc cứng.                │
│                                                                  │
│ ── QUY TRÌNH ÁP DỤNG ────────────────────────────────────────    │
│ [Duyệt 2 cấp (3 bước) ▾]                [Xem sơ đồ →]           │
│ ✓ Cả 2 điều kiện của quy trình tham chiếu được trường có thật    │
│   trong mẫu đơn này.                                             │
│                                          [Huỷ]  [Lưu]            │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã mẫu đơn | Ô nhập kèm xem trước mã đơn | ✅ | Chuỗi | 2–30 ký tự; `^[A-Z0-9_-]+$`; **duy nhất trong tenant** (BR-49, FR-30 kịch bản 2); **không sửa sau khi lưu** vì là thành phần của mã đơn | Rỗng | `form_templates.form_code` |
| Tên mẫu đơn | Ô nhập | ✅ | Chuỗi | 3–200 ký tự | Rỗng | `form_templates.form_name` |
| Mô tả ngắn | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự. Hiển thị cho người dùng cuối ở SCR-51 để họ chọn đúng loại đơn | Rỗng | `form_templates.description` |
| Lĩnh vực | Danh sách chọn | ⬜ | Tham chiếu | Trong danh mục ở SCR-39. Rỗng → mẫu đơn nằm ở nhóm *Chưa phân loại* | Rỗng | `form_templates.category_id` |
| Loại mẫu đơn | Nhóm nút chọn một | ✅ | Liệt kê | `APPROVAL` hoặc `SERVICE`. Chú thích rõ: **chỉ để gợi ý luật chọn**, không ràng buộc cứng (mục 5.3) | `APPROVAL` | `form_templates.form_type` |
| Quy trình áp dụng | Danh sách chọn kèm ô tìm | ⬜ | Tham chiếu | Chỉ quy trình có `status = PUBLISHED`. Mỗi lựa chọn hiện tên và số bước | Rỗng | `form_templates.workflow_id` |
| Kết quả đối chiếu điều kiện | Khối thông báo | 🔒 | — | Đối chiếu mọi `workflow_step_conditions.field_key` của quy trình với `form_fields.field_key` của mẫu đơn này | — | *(dẫn xuất)* |
| Phiên bản hiện hành | Nhãn | 🔒 | Số | — | 1 | `form_templates.version` |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | 3 giá trị `FormStatus` | `DRAFT` | `form_templates.status` |
| Người thiết kế | Nhãn | 🔒 | Chuỗi | — | Người đang đăng nhập | `form_templates.created_by` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lưu** | `FORM_CREATE` hoặc `FORM_EDIT` | Ghi bản ghi | **MSG-01**; chế độ tạo → chuyển thẳng sang SCR-42 để dựng bố cục | Mã trùng → **MSG-86**: *"Mã mẫu đơn {mã} đã tồn tại. Mã mẫu đơn là thành phần của mã đơn nên phải duy nhất."* (BR-49) |
| **Chọn quy trình** | `FORM_EDIT` | Đối chiếu từng điều kiện của quy trình với danh sách trường của mẫu đơn | Đủ trường → hiện dấu tích và câu xác nhận | Thiếu trường → cảnh báo **MSG-87** liệt kê **từng điều kiện không giải được**, ví dụ *"Bước 2 có điều kiện `so_tien > 5000000` nhưng mẫu đơn này không có trường `so_tien`"* (BR-47, FR-40 kịch bản 2). Vẫn cho lưu nhưng **chặn xuất bản** |
| **Xem sơ đồ quy trình** | Khi đã chọn quy trình | Mở SCR-49 | Mở SCR-49 | — |
| **Tạo quy trình mới** | `WORKFLOW_EDIT` | Mở SCR-45 rồi quay lại | Mở SCR-45 | — |
| **Sang bước dựng bố cục** | Sau khi lưu | Mở SCR-42 | Mở SCR-42 | — |
| **Huỷ** | Luôn | Có thay đổi chưa lưu → **MSG-70** | Về SCR-40 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương biểu mẫu |
| Rỗng — chưa có quy trình nào để chọn | Ô *Quy trình áp dụng* hiện *"Chưa có quy trình nào đã xuất bản. Tạo quy trình trước khi xuất bản mẫu đơn."* kèm liên kết sang SCR-45. Vẫn lưu được mẫu đơn ở trạng thái nháp |
| Rỗng — chưa khai lĩnh vực | Ô *Lĩnh vực* hiện *"Chưa khai lĩnh vực"* kèm liên kết sang SCR-39. Không chặn lưu vì lĩnh vực là tuỳ chọn |
| Sửa mẫu đơn đã xuất bản | Dải thông báo: *"Mẫu đơn này đang được dùng. Thay đổi cấu trúc sẽ sinh phiên bản mới khi xuất bản lại. **{N} đơn đã tạo theo phiên bản v{k} vẫn giữ nguyên cấu trúc cũ.**"* (BR-31) |
| Lỗi tải | **MSG-50** |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng** — Đến từ SCR-40. Đi tới SCR-42, SCR-45, SCR-49, SCR-40.

---

### SCR-42 — Trình dựng bố cục mẫu đơn

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-42 · **Role** Tenant Admin · **Quyền** `FORM_EDIT` · **FR / UC** FR-31, FR-32 · UC-D03, UC-D04 |
| **Mục đích** | Dựng danh sách trường của mẫu đơn bằng **kéo–thả**, hỗ trợ đủ **7 kiểu trường**, và khai ràng buộc kèm thông báo lỗi tuỳ biến cho từng trường. Đây là màn hình khó nhất với persona P-01 (chị Hương) — phải cấu hình được logic mà không viết một dòng mã nào |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `FORM_EDIT`.
2. Mẫu đơn tồn tại. Mẫu đơn `PUBLISHED` vẫn sửa được, nhưng có dải cảnh báo rằng thay đổi sẽ sinh phiên bản mới khi xuất bản lại.

**c. Bố cục** — Ba cột.

```
┌───────────────┬──────────────────────────────┬──────────────────┐
│ KIỂU TRƯỜNG   │  BỐ CỤC MẪU ĐƠN              │ THUỘC TÍNH       │
│ (kéo sang →)  │  Xin nghỉ phép · v3          │ TRƯỜNG ĐANG CHỌN │
├───────────────┼──────────────────────────────┼──────────────────┤
│ 🅣 Văn bản    │ ⠿ Loại nghỉ phép *           │ Nhãn hiển thị *  │
│   ngắn        │   Danh sách chọn · loai_nghi │ [Số ngày nghỉ__] │
│ 📄 Văn bản    │                       ✏  🗑  │ Mã trường *      │
│   dài         │ ⠿ Số ngày nghỉ *      ← đang │ [so_ngay______]  │
│ 🔢 Số         │   Số · so_ngay        chọn   │ ⚠ Đang được 2    │
│ 📅 Ngày       │   ⚠ 2 điều kiện quy    ✏  🗑 │   điều kiện quy  │
│ ☰ Danh sách   │     trình tham chiếu         │   trình tham     │
│   chọn        │ ⠿ Từ ngày *                  │   chiếu          │
│ ☑ Hộp kiểm    │   Ngày · tu_ngay      ✏  🗑  │ Kiểu: Số         │
│ 📎 Tệp đính   │ ⠿ Đến ngày *                 │ ☑ Bắt buộc nhập  │
│   kèm         │   Ngày · den_ngay     ✏  🗑  │ Nhỏ nhất [1]     │
│               │ ⠿ Lý do                      │ Lớn nhất [60]    │
│               │   Văn bản dài · ly_do ✏  🗑  │ Thông báo lỗi    │
│               │ ⠿ Tệp đính kèm               │ tuỳ biến:        │
│               │   Tệp · file_dinh_kem ✏  🗑  │ [Số ngày nghỉ  ] │
│               │                              │ [phải từ 1 đến ] │
│               │ ┌──────────────────────────┐ │ [60 ngày.      ] │
│               │ │  Kéo kiểu trường vào đây │ │                  │
│               │ └──────────────────────────┘ │ [Áp dụng]        │
├───────────────┴──────────────────────────────┴──────────────────┤
│ 6 trường · Mã trường duy nhất ✓      [Xem trước] [Lưu] [Xuất bản]│
└─────────────────────────────────────────────────────────────────┘
```

Trường đang được điều kiện quy trình tham chiếu hiển thị cảnh báo ngay trên thẻ — để Tenant Admin biết trước hệ quả trước khi sửa hoặc xoá.

**d. Bảng trường dữ liệu** *(thuộc tính của một trường, cột phải hoặc SCR-42-M1)*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Kiểu trường | Nhãn, đặt khi kéo thả | 🔒 | Liệt kê | Đúng **7 giá trị**: `TEXT`, `TEXTAREA`, `NUMBER`, `DATE`, `SELECT`, `CHECKBOX`, `FILE`. **Không sửa được sau khi đã có đơn dùng trường này** | Theo kiểu đã kéo | `form_fields.field_type` |
| Nhãn hiển thị | Ô nhập | ✅ | Chuỗi | 1–200 ký tự | Tên kiểu trường | `form_fields.field_label` |
| Mã trường | Ô nhập | ✅ | Chuỗi | 2–50 ký tự; `^[a-z][a-z0-9_]*$`; **duy nhất trong một mẫu đơn** (BR-33, FR-31 kịch bản 2); **không sửa khi đang được điều kiện quy trình tham chiếu** | Sinh gợi ý từ nhãn, bỏ dấu, chuyển gạch dưới | `form_fields.field_key` |
| Thứ tự | Đặt bằng kéo thả | ✅ | Số nguyên | 1 → 999; liên tục, tính lại sau mỗi lần kéo | Cuối danh sách | `form_fields.order_index` |
| Gợi ý trong ô nhập | Ô nhập | ⬜ | Chuỗi | ≤ 255 ký tự | Rỗng | `form_fields.placeholder` |
| Chú thích dưới ô | Ô nhập | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `form_fields.help_text` |
| Giá trị điền sẵn | Ô nhập, kiểu đổi theo kiểu trường | ⬜ | Chuỗi | ≤ 255 ký tự; phải hợp lệ với chính ràng buộc của trường | Rỗng | `form_fields.default_value` |
| Danh sách lựa chọn | Bảng nhập nhiều dòng, kéo thả đổi thứ tự | ✅ với `SELECT` và `CHECKBOX` | Chuỗi | Tối thiểu 2 lựa chọn; mỗi lựa chọn 1–100 ký tự; không trùng nhau; tổng ≤ 1000 ký tự | Rỗng | `form_fields.options` |
| Bắt buộc nhập | Hộp kiểm | ⬜ | Luận lý | — | `false` | `validation_rules.is_required` |
| Độ dài tối thiểu | Ô nhập số | ⬜ | Số nguyên | Chỉ với `TEXT`, `TEXTAREA`; 0 → 65535; ≤ độ dài tối đa | Rỗng | `validation_rules.min_length` |
| Độ dài tối đa | Ô nhập số | ⬜ | Số nguyên | Như trên; ≥ độ dài tối thiểu | Rỗng | `validation_rules.max_length` |
| Giá trị nhỏ nhất | Ô nhập số hoặc chọn ngày | ⬜ | Số thập phân | Với `NUMBER` là giá trị; với `DATE` là mốc ngày sớm nhất; ≤ giá trị lớn nhất | Rỗng | `validation_rules.min_value` |
| Giá trị lớn nhất | Ô nhập số hoặc chọn ngày | ⬜ | Số thập phân | Như trên; ≥ giá trị nhỏ nhất | Rỗng | `validation_rules.max_value` |
| Biểu thức định dạng | Ô nhập kèm ô thử | ⬜ | Chuỗi | ≤ 255 ký tự; phải là biểu thức hợp lệ; có ô nhập thử để kiểm ngay tại chỗ. Kèm 4 mẫu sẵn: *số điện thoại · thư điện tử · mã số thuế · chỉ chữ và số* | Rỗng | `validation_rules.custom_pattern` |
| Đuôi tệp cho phép | Ô nhập nhiều thẻ | ✅ với `FILE` | Chuỗi | Mỗi đuôi 1–10 ký tự chữ thường; ≤ 255 ký tự tổng; gợi ý sẵn `pdf`, `docx`, `xlsx`, `jpg`, `png` | `pdf` | `validation_rules.allowed_extensions` |
| Dung lượng tối đa mỗi tệp | Ô nhập số kèm hậu tố *MB* | ✅ với `FILE` | Số nguyên | 1 → 50 | 5 | `validation_rules.max_size_mb` |
| Thông báo lỗi tuỳ biến | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 255 ký tự. **Đây là câu người dùng cuối sẽ thấy khi nhập sai** — nếu để trống, Hệ thống dùng câu mặc định | Rỗng | `validation_rules.error_message` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Kéo một kiểu trường vào bố cục** | `FORM_EDIT` | Tạo trường mới với mã sinh tự động, mở cột thuộc tính | Trường xuất hiện đúng vị trí thả | — |
| **Kéo thả đổi thứ tự trường** | `FORM_EDIT` | Tính lại `order_index` cho toàn bộ trường | **Thứ tự hiển thị khi người dùng tạo đơn khớp đúng thứ tự vừa sắp** (FR-31 kịch bản 1, NT-10) | — |
| **Chọn một trường** | Luôn | Nạp thuộc tính vào cột phải | | |
| **Sửa thuộc tính** ✏ | `FORM_EDIT` | Mở SCR-42-M1 ở chế độ hộp thoại, dùng khi màn hình hẹp | | |
| **Đổi mã trường** | `FORM_EDIT` **và** trường chưa bị điều kiện tham chiếu | Kiểm tính duy nhất trong mẫu đơn | **MSG-01** | Trùng mã → **MSG-88** (BR-33). Đang bị điều kiện tham chiếu → ô bị khoá kèm chú giải nêu tên bước và điều kiện |
| **Xoá trường** 🗑 | `FORM_EDIT` | Kiểm tham chiếu từ `workflow_step_conditions` | Không bị tham chiếu → xoá ngay, **MSG-03** | Đang bị tham chiếu → mở **SCR-42-M2** cảnh báo trước khi cho xoá (BR-47, FR-31 kịch bản 3) |
| **Nhân bản trường** | `FORM_EDIT` | Chép trường kèm toàn bộ ràng buộc, mã thêm hậu tố số | Trường mới nằm ngay dưới trường gốc | — |
| **Xem trước** | `FORM_VIEW` | Mở SCR-43 | Mở SCR-43 | Chưa có trường nào → nút bị vô hiệu hoá |
| **Lưu** | `FORM_EDIT` | Ghi `form_fields` và `validation_rules` | **MSG-01** | Có trường thiếu ràng buộc bắt buộc → lỗi hiện trên đúng thẻ trường đó |
| **Xuất bản** | `FORM_PUBLISH` | Mở SCR-40-M1 | Xem SCR-40-M1 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương ba cột |
| Rỗng — chưa có trường nào | Vùng thả hiện lớn giữa màn hình: *"Kéo một kiểu trường từ cột bên trái vào đây để bắt đầu."* kèm gợi ý *"Mẫu đơn xin nghỉ phép thường có: loại nghỉ · số ngày · từ ngày · đến ngày · lý do."* |
| Chưa chọn trường nào | Cột phải hiện *"Chọn một trường ở giữa để xem và sửa thuộc tính."* |
| Đang sửa mẫu đơn đã xuất bản | Dải cảnh báo: *"Mẫu đơn đang được dùng. Thay đổi sẽ sinh phiên bản v{n+1} khi xuất bản lại. {N} đơn cũ giữ nguyên cấu trúc v{n}."* |
| Có thay đổi chưa lưu | Chỉ báo *"Có thay đổi chưa lưu"* cạnh nút Lưu; rời màn hình → **MSG-70** |
| Lỗi tải | **MSG-50** |
| Chỉ có `FORM_VIEW` | Bố cục hiển thị chỉ đọc; cột kiểu trường và cột thuộc tính ẩn; kéo thả tắt |

**g. Phân trang, sắp xếp, tìm kiếm** — không phân trang. Khi mẫu đơn có nhiều hơn 15 trường, cột giữa có ô tìm nhanh theo nhãn và mã trường.

**h. Điều hướng** — Đến từ SCR-40, SCR-41. Đi tới SCR-43, SCR-40, SCR-42-M1, SCR-42-M2, SCR-40-M1.

---

#### SCR-42-M1 — Thuộc tính và ràng buộc của trường

| | |
|---|---|
| **Mở từ** | SCR-42 · **FR** FR-31, FR-32 · UC-D04 |
| **Nội dung** | Chứa đúng bảng trường ở mục d của SCR-42, chia hai phần: *Hiển thị* (nhãn, mã, gợi ý, chú thích, giá trị điền sẵn, danh sách lựa chọn) và *Ràng buộc* (bắt buộc, độ dài, khoảng giá trị, định dạng, đuôi tệp, dung lượng, thông báo lỗi tuỳ biến) |
| **Đặc điểm** | **Phần ràng buộc đổi theo kiểu trường** — chỉ hiện ô có nghĩa với kiểu đó. Ví dụ `NUMBER` hiện *giá trị nhỏ nhất/lớn nhất*, không hiện *độ dài*; `FILE` hiện *đuôi tệp/dung lượng*, không hiện cả hai nhóm trên |
| **Khối thử** | Ô nhập thử ngay trong hộp thoại: Tenant Admin gõ giá trị mẫu, thấy ngay thông báo lỗi tuỳ biến của mình — không phải mở SCR-43 mới kiểm được |
| **Hành động** | **Áp dụng** → cập nhật trường, đóng hộp thoại · **Huỷ** → bỏ thay đổi |

---

#### SCR-42-M2 — Cảnh báo trường đang bị điều kiện tham chiếu

| | |
|---|---|
| **Mở từ** | SCR-42 khi xoá hoặc đổi mã một trường đang bị tham chiếu · **FR** FR-31 · BR-47 |
| **Nội dung** | *"Trường **{nhãn}** (mã `{mã}`) đang được **{N} điều kiện quy trình** tham chiếu:"* kèm bảng liệt kê **từng điều kiện**: *Quy trình · Bước · Điều kiện*. Ví dụ: *"Duyệt 2 cấp · Bước 2 Ban Giám Đốc duyệt · `so_ngay > 3`"* |
| **Cảnh báo** | *"Nếu xoá trường này, các điều kiện trên sẽ không giải được. Đơn gửi sau đó có thể sinh sai số bước."* |
| **Hành động** | **Vẫn xoá** → xoá trường; các điều kiện liên quan được đánh dấu lỗi ở SCR-48 · **Sửa điều kiện trước** → mở SCR-48 của bước đầu tiên trong danh sách · **Huỷ** |

---

### SCR-43 — Xem trước mẫu đơn

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-43 · **Role** Tenant Admin · **Quyền** `FORM_VIEW` · **FR / UC** FR-33 · UC-D05 |
| **Mục đích** | Hiển thị mẫu đơn **đúng như người dùng cuối sẽ thấy ở SCR-52**, cho phép nhập thử để kiểm ràng buộc và thông báo lỗi tuỳ biến, **nhưng không tạo bất kỳ bản ghi nào** |

**b. Điều kiện truy cập** — Đã đăng nhập; có `FORM_VIEW`; mẫu đơn có ít nhất một trường.

**c. Bố cục** — Dải thông báo chế độ xem trước ở trên cùng, dưới là biểu mẫu dựng đúng như SCR-52.

```
┌──────────────────────────────────────────────────────────────────┐
│ 👁 CHẾ ĐỘ XEM TRƯỚC — không có đơn nào được tạo  [Quay lại sửa]  │
│    Đang xem: Xin nghỉ phép v3 (nháp)     [📱 Xem trên điện thoại]│
├──────────────────────────────────────────────────────────────────┤
│  Loại nghỉ phép *          [Nghỉ phép năm ▾]                     │
│  Số ngày nghỉ *            [100_______]                          │
│  ⚠ Số ngày nghỉ phải từ 1 đến 60 ngày.   ← thông báo tuỳ biến   │
│  Từ ngày *                 [__/__/____]                          │
│  Đến ngày *                [__/__/____]                          │
│  Lý do                     [_________________________]           │
│  Tệp đính kèm              [Chọn tệp] pdf, tối đa 5 MB           │
│                                                                  │
│                              [Lưu nháp]  [Gửi đơn]               │
│                              ↑ hai nút này bị vô hiệu hoá        │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu** — Dựng động từ `form_fields` và `validation_rules` của mẫu đơn đang xem, giống hệt SCR-52. Không có trường riêng nào của màn hình này ngoài hai ô điều khiển:

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Chế độ hiển thị | Nhóm nút chọn | ⬜ | Liệt kê | *Máy tính* hoặc *Điện thoại* — mô phỏng độ rộng 360 px | Máy tính | — |
| Phiên bản đang xem | Danh sách chọn | ⬜ | Tham chiếu | Trong các phiên bản của mã mẫu đơn này | Phiên bản hiện hành | `form_templates.version` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Nhập thử một trường** | Luôn | Chạy đúng bộ ràng buộc đã khai | Sai ràng buộc → hiện **đúng thông báo lỗi tuỳ biến mà Tenant Admin đã khai** (FR-33 kịch bản 1) | — |
| **Lưu nháp / Gửi đơn** | Hiển thị nhưng **luôn vô hiệu hoá** | — | — | Kèm chú giải *"Đây là chế độ xem trước. Không có đơn nào được tạo."* (FR-33) |
| **Chuyển sang xem trên điện thoại** | Luôn | Thu khung xem về 360 px | Bố cục sắp lại theo một cột | — |
| **Đổi phiên bản đang xem** | Khi mẫu đơn có nhiều hơn một phiên bản | Nạp cấu trúc của phiên bản đã chọn | Biểu mẫu vẽ lại theo cấu trúc phiên bản đó — đây là cách kiểm chứng trực quan BR-31 | — |
| **Quay lại sửa** | `FORM_EDIT` | Về SCR-42, giữ nguyên trường đang chọn | Mở SCR-42 | — |
| **Xuất bản** | `FORM_PUBLISH` | Mở SCR-40-M1 | Xem SCR-40-M1 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương biểu mẫu |
| Rỗng — mẫu đơn chưa có trường | *"Mẫu đơn chưa có trường nào để xem trước."* kèm nút **Dựng bố cục** dẫn sang SCR-42 |
| Lỗi tải | **MSG-50** |
| Không có `FORM_VIEW` | SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng** — Đến từ SCR-42, SCR-40. Đi tới SCR-42, SCR-40-M1.

---

### SCR-44 — Lịch sử phiên bản mẫu đơn

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-44 · **Role** Tenant Admin · **Quyền** `FORM_VIEW` · **FR / UC** FR-35 · UC-D06 |
| **Mục đích** | **Màn hình chứng minh trực quan bất biến BR-31**: mỗi lần sửa một mẫu đơn đã xuất bản sinh một phiên bản mới, đơn đã nộp neo vào đúng phiên bản của nó, và mở lại đơn cũ vẫn thấy đúng cấu trúc cũ. Là màn hình nên demo trước Hội đồng |

**b. Điều kiện truy cập** — Đã đăng nhập; có `FORM_VIEW`; mẫu đơn tồn tại.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Mẫu đơn › Xin nghỉ phép › Lịch sử phiên bản                      │
├──────────────────────────────────────────────────────────────────┤
│ PB │ Trạng thái   │ Ngày tạo   │ Người tạo │ Trường│ Đơn neo vào │
│ v3 │ ● Đang dùng  │ 10/09/2026 │ Chị Hương │  6    │ 42 đơn      │
│    │ [Xem trước] [So sánh với v2]                               │
│ v2 │ ⊘ Lưu trữ    │ 02/08/2026 │ Chị Hương │  5    │ 156 đơn     │
│    │ [Xem trước] [So sánh với v1]                               │
│ v1 │ ⊘ Lưu trữ    │ 15/06/2026 │ Chị Hương │  4    │ 50 đơn      │
│    │ [Xem trước]                                                │
├──────────────────────────────────────────────────────────────────┤
│ SO SÁNH v2 → v3                                                  │
│ + Thêm trường  Tệp đính kèm  (file_dinh_kem · Tệp)              │
│ ~ Sửa ràng buộc  Số ngày nghỉ: lớn nhất 30 → 60                 │
│ ~ Sửa nhãn  Ghi chú → Lý do                                      │
│ − Không có trường nào bị xoá                                     │
│ ℹ 156 đơn tạo theo v2 vẫn hiển thị đúng 5 trường của v2.        │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Số phiên bản | Nhãn dạng *vN* | 🔒 | Số | — | — | `form_templates.version` |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | `PUBLISHED` → *Đang dùng* · `ARCHIVED` → *Lưu trữ* · `DRAFT` → *Nháp* | — | `form_templates.status` |
| Ngày tạo phiên bản | Nhãn | 🔒 | Ngày giờ | — | — | `form_templates.created_at` |
| Người tạo | Nhãn | 🔒 | Chuỗi | — | — | `users.full_name` qua `created_by` |
| Số trường | Nhãn | 🔒 | Số | — | — | Đếm `form_fields` theo `form_id` *(dẫn xuất)* |
| Số đơn neo vào phiên bản | Nhãn, nhấp được | 🔒 | Số | Đếm đơn có `form_id` trỏ **đúng bản ghi phiên bản này** — không phải đếm theo mã mẫu đơn | — | Đếm `tickets` theo `form_id` *(dẫn xuất)* |
| Quy trình áp dụng của phiên bản | Cột ẩn, bật được | 🔒 | Chuỗi | — | — | `workflows.workflow_name` qua `workflow_id` |
| Chọn hai phiên bản để so sánh | Hai danh sách chọn | ⬜ | Tham chiếu | Hai phiên bản phải khác nhau | Hai phiên bản mới nhất | `form_templates.id` |

*Khối so sánh*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Trường được thêm | Danh sách có dấu `+` | 🔒 | Danh sách | — | — | So `form_fields` giữa hai phiên bản *(dẫn xuất)* |
| Trường bị xoá | Danh sách có dấu `−` | 🔒 | Danh sách | — | — | *(dẫn xuất)* |
| Trường bị sửa | Danh sách có dấu `~`, ghi **trước → sau** | 🔒 | Danh sách | So từng thuộc tính: nhãn, kiểu, thứ tự, và mọi ràng buộc | — | So `form_fields` và `validation_rules` *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Xem trước một phiên bản** | `FORM_VIEW` | Mở SCR-43 với đúng phiên bản đó | Hiển thị **cấu trúc đúng như tại thời điểm phiên bản được xuất bản** | — |
| **So sánh hai phiên bản** | Khi có từ 2 phiên bản | Tính khác biệt về trường và ràng buộc | Khối so sánh hiển thị ba nhóm thêm, xoá, sửa | — |
| **Nhấp số đơn neo vào** | `TICKET_VIEW_ALL` | Mở SCR-53 đã lọc theo đúng bản ghi phiên bản | Mở SCR-53 | — |
| **Khôi phục về phiên bản cũ** | `FORM_EDIT` **và** phiên bản đó `ARCHIVED` | Chép cấu trúc của phiên bản cũ vào bản nháp mới; hỏi xác nhận | Tạo bản nháp `version + 1` với cấu trúc của phiên bản cũ. **Không ghi đè lịch sử** | — |
| **Xoá một phiên bản** | **Không bao giờ hiển thị** | — | — | Không tồn tại chức năng xoá cứng mẫu đơn hay phiên bản mẫu đơn (BR-32, FR-35 kịch bản 3) |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương bảng |
| Chỉ có một phiên bản | Bảng một dòng; khối so sánh thay bằng *"Mẫu đơn mới có 1 phiên bản. Khi bạn sửa và xuất bản lại, phiên bản mới sẽ được tạo và các đơn cũ vẫn giữ nguyên cấu trúc cũ."* |
| Lỗi tải | **MSG-50** |
| Không có `FORM_VIEW` | SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm** — sắp xếp cố định theo `version` giảm dần; không phân trang.

**h. Điều hướng** — Đến từ SCR-40. Đi tới SCR-43, SCR-53, SCR-42.

---

## 14.5. NHÓM E — QUY TRÌNH VÀ PHÂN CÔNG

> Bốn bất biến chi phối toàn nhóm này. **Một:** `workflows` **không** đánh phiên bản — khi gửi đơn, Hệ thống sinh sẵn toàn bộ `ticket_steps` nên đơn chạy trên bản sao của riêng nó, sửa quy trình không ảnh hưởng đơn đang chạy (BR-39, BR-50). **Hai:** các bước **nối tiếp nhau theo `step_order`**, rẽ nhánh thể hiện bằng *điều kiện bỏ qua bước*, không có bảng cạnh và không có nhánh song song (OS-01, BR-38). **Ba:** điều kiện lưu **có cấu trúc** *trường / toán tử / giá trị*, không có ô nhập biểu thức tự do (BR-40). **Bốn:** luật chọn **chỉ chạy khi một bước giải ra nhiều hơn một ứng viên**, và chỉ chọn trong nhóm ứng viên của chính bước đó (BR-43).

---

### SCR-45 — Danh sách quy trình *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-45 · **Role** Tenant Admin · **Quyền** `WORKFLOW_VIEW` để xem, `WORKFLOW_EDIT` để sửa · **FR / UC** FR-36 · UC-E01 |
| **Mục đích** | Quản lý vòng đời định nghĩa quy trình. **Quy trình định nghĩa độc lập với mẫu đơn và dùng lại được cho nhiều mẫu đơn** (FR-36 kịch bản 1) |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã quy trình | Ô nhập / Nhãn | ✅ | Chuỗi | 2–30 ký tự; `^[A-Z0-9_-]+$`; **duy nhất trong tenant**; không sửa sau khi lưu | Rỗng | `workflows.workflow_code` |
| Tên quy trình | Ô nhập / Nhãn nhấp được | ✅ | Chuỗi | 3–200 ký tự | Rỗng | `workflows.workflow_name` |
| Mô tả | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `workflows.description` |
| Số bước | Nhãn | 🔒 | Số | Tối đa 7 (BR-51) | — | Đếm `workflow_steps` theo `workflow_id` *(dẫn xuất)* |
| Số mẫu đơn đang tham chiếu | Nhãn, nhấp được | 🔒 | Số | — | — | Đếm `form_templates` theo `workflow_id` *(dẫn xuất)* |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | `DRAFT` → *Nháp* · `PUBLISHED` → *Đang dùng* · `ARCHIVED` → *Lưu trữ* | `DRAFT` | `workflows.status` |
| Người thiết kế | Cột ẩn, bật được | 🔒 | Chuỗi | — | — | `users.full_name` qua `workflows.created_by` |
| Ngày tạo | Cột ẩn, bật được | 🔒 | Ngày giờ | — | — | `workflows.created_at` |
| Bộ lọc trạng thái | Danh sách chọn nhiều | ⬜ | Liệt kê | 3 giá trị `WorkflowStatus` | `DRAFT` và `PUBLISHED` | `workflows.status` |

> **Không có cột phiên bản.** `workflows` cố ý không đánh phiên bản (`06` §3.3.12). Nếu màn hình này hiện cột phiên bản thì đã sai thiết kế.

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tạo quy trình** | `WORKFLOW_EDIT` | Ghi bản ghi `status = DRAFT`, mở SCR-46 | Mở SCR-46 để thêm bước | Mã trùng → **MSG-61** |
| **Sửa** | `WORKFLOW_EDIT` | Mở SCR-46 | Mở SCR-46 | — |
| **Nhân bản** | `WORKFLOW_EDIT` | Chép toàn bộ bước, điều kiện và luật chọn sang quy trình mới `status = DRAFT` | Mở SCR-46 của bản sao | — |
| **Xuất bản** | `WORKFLOW_PUBLISH` **và** `status = DRAFT` | Mở SCR-46-M1 | Xem SCR-46-M1 | — |
| **Lưu trữ** | `WORKFLOW_EDIT` **và** `status = PUBLISHED` | Hỏi xác nhận; **cảnh báo liệt kê danh sách mẫu đơn bị ảnh hưởng** trước khi thực hiện (FR-36 kịch bản 2) | `status = ARCHIVED`; mẫu đơn đang gán vẫn giữ tham chiếu nhưng **không xuất bản lại được** cho tới khi gán quy trình khác | — |
| **Xem sơ đồ** | `WORKFLOW_VIEW` | Mở SCR-49 | Mở SCR-49 | Quy trình chưa có bước → nút vô hiệu hoá |
| **Xoá** | `WORKFLOW_EDIT` **và** `status = DRAFT` **và** số mẫu đơn tham chiếu = 0 | Hỏi xác nhận rồi xoá | **MSG-03** | Còn mẫu đơn tham chiếu → **MSG-89** kèm danh sách mẫu đơn |
| **Nhấp số mẫu đơn tham chiếu** | `FORM_VIEW` | Mở SCR-40 đã lọc theo quy trình | Mở SCR-40 | — |

**Ngoại lệ so với Khuôn CRUD chuẩn:** trạng thái rỗng hiển thị *"Chưa có quy trình nào. Quy trình định nghĩa chuỗi người mà một đơn phải đi qua. Một quy trình dùng lại được cho nhiều mẫu đơn."* kèm nút **Tạo quy trình** và nút **Dùng 3 quy trình gợi ý** (ba quy trình mẫu ở Phụ lục E của tài liệu yêu cầu). Sắp xếp mặc định: đang dùng lên trước, rồi theo số mẫu đơn tham chiếu giảm dần.

**h. Điều hướng** — Đến từ SCR-08, SCR-41, SCR-38. Đi tới SCR-46, SCR-49, SCR-40.

---

### SCR-46 — Cấu hình quy trình: danh sách bước

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-46 · **Role** Tenant Admin · **Quyền** `WORKFLOW_EDIT`, `WORKFLOW_PUBLISH` để xuất bản · **FR / UC** FR-36, FR-37, FR-42 · UC-E01, UC-E02 |
| **Mục đích** | Khai chuỗi bước của một quy trình và sắp thứ tự. **Tối đa 7 bước** (BR-51). Trên màn hình này **không tồn tại chức năng tạo nhánh song song** — đây là quyết định có chủ ý ở OS-01, không phải thiếu sót |

**b. Điều kiện truy cập** — Đã đăng nhập; có `WORKFLOW_VIEW` để mở, `WORKFLOW_EDIT` để sửa; quy trình tồn tại.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Quy trình › Duyệt nghỉ phép 2 cấp              ○ Nháp            │
│ Mã QT_NGHIPHEP · 2 mẫu đơn đang dùng     [Sơ đồ] [Xuất bản]      │
├──────────────────────────────────────────────────────────────────┤
│ CÁC BƯỚC — nối tiếp nhau theo thứ tự      3/7 bước  [+ Thêm bước]│
│                                                                  │
│ ⠿ ① Trưởng đơn vị duyệt                    Phê duyệt    24 giờ  │
│     Người xử lý: Trưởng đơn vị của người gửi                    │
│     Điều kiện: (luôn áp dụng)                        ✏ ⚙ 🗑     │
│     ↓                                                            │
│ ⠿ ② Ban Giám Đốc duyệt                     Phê duyệt    48 giờ  │
│     Người xử lý: Chức danh bậc ≤ 2 · luật Chia đều              │
│     Điều kiện: so_ngay > 3                           ✏ ⚙ 🗑     │
│     ↓                                                            │
│ ⠿ ③ Nhân sự lưu hồ sơ            ☑ BƯỚC CUỐI  Thực hiện  72 giờ │
│     Người xử lý: Bộ phận Nhân sự · luật Cân tải                 │
│     Điều kiện: (luôn áp dụng)                        ✏ ⚙ 🗑     │
│                                                                  │
│ ℹ Rẽ nhánh được thể hiện bằng điều kiện bỏ qua bước, không bằng │
│   nhánh song song. Xem ba ví dụ ở phần mô tả quy trình mẫu.      │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu** *(mức quy trình; thuộc tính từng bước ở SCR-47)*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã quy trình | Nhãn | 🔒 | Chuỗi | — | — | `workflows.workflow_code` |
| Tên quy trình | Ô nhập tại chỗ | ✅ | Chuỗi | 3–200 ký tự | — | `workflows.workflow_name` |
| Mô tả | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 500 ký tự | — | `workflows.description` |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | 3 giá trị `WorkflowStatus` | `DRAFT` | `workflows.status` |
| Thứ tự bước | Đặt bằng kéo thả | ✅ | Số nguyên | 1 → 7; liên tục, tính lại sau mỗi lần kéo; **duy nhất trong quy trình** | Cuối danh sách | `workflow_steps.step_order` |
| Tên bước | Nhãn, nhấp được | ✅ | Chuỗi | 2–150 ký tự | — | `workflow_steps.step_name` |
| Loại bước | Thẻ | ✅ | Liệt kê | `APPROVAL` → *Phê duyệt* · `TASK` → *Thực hiện* | `APPROVAL` | `workflow_steps.step_type` |
| Tóm tắt người xử lý | Nhãn phụ | 🔒 | Chuỗi | Dựng từ **cả hai chiều**: cách xác định nhóm ứng viên và luật chọn của bước | — | `workflow_steps.approver_type`, `workflow_steps.assignment_rule_type` và các cột liên quan |
| Tóm tắt điều kiện | Nhãn phụ | 🔒 | Chuỗi | Không có điều kiện → hiển thị *"(luôn áp dụng)"* | — | `workflow_step_conditions` *(dẫn xuất)* |
| Thời hạn xử lý | Nhãn phụ | ⬜ | Số | Rỗng → *"không đặt hạn"* | Rỗng | `workflow_steps.sla_hours` |
| Số bước trên giới hạn | Nhãn dạng *N/7* | 🔒 | Số | Đạt 7 → nút *Thêm bước* vô hiệu hoá | — | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Thêm bước** | `WORKFLOW_EDIT` **và** số bước < 7 | Mở SCR-47 ở chế độ tạo | Bước mới nằm cuối danh sách | Đã đủ 7 bước → nút vô hiệu hoá kèm chú giải **MSG-90**; gọi thẳng → từ chối ở tầng máy chủ (BR-51, FR-37 kịch bản 2) |
| **Sửa bước** ✏ | `WORKFLOW_EDIT` | Mở SCR-47 | Mở SCR-47 | — |
| **Cấu hình điều kiện** ⚙ | `WORKFLOW_EDIT` | Mở SCR-48 | Mở SCR-48 | Quy trình chưa được mẫu đơn nào gán → cảnh báo *"Chưa biết chọn trường từ mẫu đơn nào"*, xem SCR-48 mục f |
| **Kéo thả đổi thứ tự** | `WORKFLOW_EDIT` | Tính lại `step_order` cho toàn bộ bước | **MSG-01**; sơ đồ ở SCR-49 vẽ lại. Đơn đang chạy **không bị ảnh hưởng** vì chạy trên bản sao bước của riêng nó (BR-50, FR-45 kịch bản 2) | — |
| **Xoá bước** 🗑 | `WORKFLOW_EDIT` | Hỏi xác nhận; nêu rõ nếu bước có điều kiện đính kèm | Bước và điều kiện của nó bị xoá; thứ tự các bước còn lại tính lại | Là bước **không điều kiện duy nhất** của quy trình → **MSG-91**: phải còn ít nhất một bước luôn áp dụng (BR-87) |
| **Xem sơ đồ** | `WORKFLOW_VIEW` | Mở SCR-49 | Mở SCR-49 | — |
| **Xuất bản** | `WORKFLOW_PUBLISH` | Mở SCR-46-M1 | Xem SCR-46-M1 | — |
| **Tạo nhánh song song** | **Không bao giờ hiển thị** | — | — | Không tồn tại chức năng này (OS-01, BR-38, FR-37 kịch bản 3) |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương danh sách bước |
| Rỗng — chưa có bước nào | Khối hướng dẫn: *"Quy trình chưa có bước nào. Mỗi bước là một người hoặc một nhóm người mà đơn phải đi qua. Các bước chạy nối tiếp nhau theo thứ tự."* kèm nút **Thêm bước** |
| Thiếu điều kiện xuất bản | Dải cảnh báo ở đầu liệt kê từng điều kiện còn thiếu, cập nhật ngay khi Tenant Admin sửa xong: *"✕ Mọi bước đều có điều kiện — có đơn sẽ không sinh được bước nào"*, *"✕ Bước 2 chưa chọn luật chọn"* |
| Sửa quy trình đang được dùng | Dải thông báo: *"Quy trình này đang được {N} mẫu đơn dùng và có {M} đơn đang chạy. **Thay đổi ở đây không ảnh hưởng đơn đang chạy** — mỗi đơn chạy trên bản sao bước của riêng nó."* (BR-50) |
| Lỗi tải | **MSG-50** |
| Chỉ có `WORKFLOW_VIEW` | Danh sách bước hiển thị đầy đủ; nút *Thêm*, *Sửa*, *Xoá*, *Xuất bản* không render; kéo thả tắt |

**g. Phân trang, sắp xếp, tìm kiếm** — không phân trang, tối đa 7 bước. Sắp xếp cố định theo `step_order` tăng dần, đổi bằng kéo thả.

**h. Điều hướng** — Đến từ SCR-45, SCR-41, SCR-29. Đi tới SCR-47, SCR-48, SCR-49, SCR-46-M1.

---

#### SCR-46-M1 — Kết quả kiểm tra hợp lệ trước khi xuất bản

| | |
|---|---|
| **Mở từ** | SCR-46, SCR-45 · **FR** FR-42 · BR-41, BR-87 |
| **Mục đích** | Kiểm trước các điều kiện khiến **đơn không sinh được bước nào** hoặc **không bao giờ được phân công** — đây là cách hệ thống bảo vệ Tenant Admin khỏi một lỗi cấu hình mà họ không thể tự nhận ra |

| # | Kiểm tra | Căn cứ | Thông điệp khi không đạt |
|---|---|---|---|
| 1 | Quy trình có ít nhất một bước | BR-41 | *"✕ Quy trình chưa có bước nào."* |
| 2 | **Có ít nhất một bước không gắn điều kiện áp dụng** | **BR-87**, FR-42 kịch bản 2 | *"✕ Mọi bước của quy trình đều có điều kiện áp dụng. Sẽ có đơn không sinh được bước nào và kẹt ngay khi gửi. Hãy bỏ điều kiện của ít nhất một bước."* |
| 3 | Mọi bước đã chọn **cách xác định nhóm ứng viên** *(chiều 1)* | FR-39 kịch bản 2 | *"✕ Bước {N} chưa chọn cách xác định nhóm ứng viên."* |
| 4 | Bước có thể giải ra nhiều ứng viên đã chọn **luật chọn** *(chiều 2)* | FR-39 kịch bản 2 | *"✕ Bước {N} có thể giải ra nhiều người nhưng chưa chọn luật chọn. Hệ thống không tự gán luật nào."* |
| 5 | Bước dùng *một người cụ thể* đã chọn người | FR-39 kịch bản 3 | *"✕ Bước {N} xác định người xử lý theo một người cụ thể nhưng chưa chọn người."* |
| 6 | Bước dùng *theo vai trò* đã chọn vai trò, *theo bộ phận* đã chọn bộ phận | FR-39 kịch bản 3 | *"✕ Bước {N} chưa chọn {vai trò / bộ phận} tương ứng."* |
| 7 | Thứ tự bước liên tục, không trùng | BR-38 | *"✕ Thứ tự bước không liên tục."* |

| Trạng thái | Nội dung | Nút |
|---|---|---|
| **Đạt hết** | ✅ *"Quy trình hợp lệ. Xuất bản để các mẫu đơn dùng quy trình này đủ điều kiện xuất bản."* Kèm tóm tắt: *N bước · M bước có điều kiện · đơn sẽ sinh từ {min} tới {max} bước tuỳ dữ liệu người dùng điền* | **Xuất bản** · **Huỷ** |
| **Có mục không đạt** | Liệt kê **từng mục không đạt** kèm liên kết sửa dẫn thẳng tới SCR-47 hoặc SCR-48 của đúng bước đó. Mục đã đạt hiển thị dấu tích, thu gọn | **Đã hiểu** (không có nút Xuất bản) |
| **Máy chủ từ chối khi bấm Xuất bản** | Quy trình bị sửa sau lần kiểm → **MSG-113** kèm danh sách mục chưa đạt, quay về trạng thái *Có mục không đạt* | **Đã hiểu** |

| Kết quả khi xuất bản | `workflows.status = PUBLISHED`; mẫu đơn gán quy trình này đủ điều kiện xuất bản về mặt quy trình (FR-42 kịch bản 3); ghi `tenant_audit_logs` hành động `WORKFLOW_CHANGE` |

---

### SCR-47 — Cấu hình chi tiết bước

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-47 · **Role** Tenant Admin · **Quyền** `WORKFLOW_EDIT`, thêm `ASSIGNMENT_RULE_EDIT` cho phần luật chọn · **FR / UC** FR-37, FR-39 · UC-E02, UC-E04 |
| **Mục đích** | Khai đầy đủ một bước: tên, loại, **cách xác định nhóm ứng viên** *(FR-39 chiều 1)*, **luật chọn khi nhóm giải ra nhiều hơn một người** *(FR-39 chiều 2)*, người dự phòng, thời hạn. Đây là màn hình hiện thực hoá **cả hai chiều phân công** của FR-39 |

**b. Điều kiện truy cập** — Đã đăng nhập; có `WORKFLOW_EDIT`; quy trình tồn tại và số bước < 7 khi tạo mới.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Quy trình › Duyệt nghỉ phép 2 cấp › Bước 2                       │
├──────────────────────────────────────────────────────────────────┤
│ Tên bước * [Ban Giám Đốc duyệt______________]                    │
│ Mã bước *  [BGD_DUYET___]   Thứ tự [2]                           │
│ Loại bước *  ● Phê duyệt   ○ Thực hiện                           │
│                                                                  │
│ ── AI XỬ LÝ BƯỚC NÀY? ───────────────────────────────────────    │
│ ○ Trưởng đơn vị của người gửi đơn                                │
│ ● Người có chức danh từ bậc [2  ] trở lên                        │
│ ○ Một người cụ thể:            [__________________ ▾]            │
│ ○ Người giữ vai trò:           [__________________ ▾]            │
│ ○ Bất kỳ ai trong bộ phận:     [__________________ ▾]            │
│                                                                  │
│ 👁 XEM TRƯỚC NHÓM ỨNG VIÊN                                       │
│    Hiện có 2 người thoả: Nguyễn Văn A (bậc 1), Phạm Văn D (bậc 2)│
│    → Giải ra NHIỀU hơn 1 người, cần chọn luật chọn.              │
│                                                                  │
│ ── LUẬT PHÂN CÔNG KHI CÓ NHIỀU ỨNG VIÊN * ───────────────────    │
│ ○ Chỉ định cố định  ● Chia đều  ○ Cân tải  ○ Hàng đợi chung     │
│ ℹ Chia đều: xoay vòng lần lượt trong nhóm ứng viên.              │
│   Hệ thống KHÔNG áp luật mặc định — bạn phải chọn.               │
│                                                                  │
│ ── DỰ PHÒNG VÀ THỜI HẠN ─────────────────────────────────────    │
│ Người nhận dự phòng  [Chị Hương (Quản trị DN) ▾]                │
│ ℹ Dùng khi không giải được ứng viên nào. Bỏ trống thì đơn        │
│   chuyển về Quản trị doanh nghiệp kèm cảnh báo cấu hình.         │
│ Thời hạn xử lý [48] giờ                                          │
│                                        [Huỷ]  [Lưu bước]         │
└──────────────────────────────────────────────────────────────────┘
```

Khối **Xem trước nhóm ứng viên** là điểm mấu chốt về trải nghiệm: nó cho Tenant Admin thấy ngay *cấu hình này sẽ giải ra ai*, thay vì phải gửi thử một đơn mới biết.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tên bước | Ô nhập | ✅ | Chuỗi | 2–150 ký tự. Hiển thị trên dòng thời gian của đơn nên nên đặt theo ngôn ngữ nghiệp vụ | Rỗng | `workflow_steps.step_name` |
| Mã bước | Ô nhập | ✅ | Chuỗi | 2–30 ký tự; `^[A-Z0-9_]+$`; **duy nhất trong một quy trình** | Sinh gợi ý từ tên | `workflow_steps.step_code` |
| Thứ tự | Ô nhập số, hoặc kéo thả ở SCR-46 | ✅ | Số nguyên | 1 → 7; duy nhất trong quy trình | Số kế tiếp | `workflow_steps.step_order` |
| Loại bước | Nhóm nút chọn một | ✅ | Liệt kê | `APPROVAL` → *Phê duyệt*, người xử lý chọn duyệt/từ chối/yêu cầu hiệu chỉnh · `TASK` → *Thực hiện*, người xử lý đánh dấu hoàn tất | `APPROVAL` | `workflow_steps.step_type` |
| Cách xác định người xử lý | Nhóm nút chọn một | ✅ | Liệt kê | Đúng **5 giá trị** `ApproverType`: `DEPARTMENT_MANAGER`, `RANK_THRESHOLD`, `SPECIFIC_USER`, `SPECIFIC_ROLE`, `DEPARTMENT_POOL` | `DEPARTMENT_MANAGER` | `workflow_steps.approver_type` |
| Ngưỡng thứ bậc | Ô nhập số | ✅ khi chọn *theo cấp bậc* | Số nguyên | 1 → 99. Nghĩa là *"chức danh có `rank_level` nhỏ hơn hoặc bằng giá trị này"* — càng nhỏ càng cao (FR-21 kịch bản 1) | 2 | `workflow_steps.approver_rank_level` |
| Người xử lý cố định | Ô tìm người có gợi ý | ✅ khi chọn *một người cụ thể* | Tham chiếu | Chỉ nhân viên `ACTIVE`, `deleted_at` rỗng. **Bỏ trống thì không lưu được** (FR-39 kịch bản 3) | Rỗng | `workflow_steps.approver_user_id` |
| Vai trò xử lý | Danh sách chọn | ✅ khi chọn *theo vai trò* | Tham chiếu | Trong danh sách vai trò của tenant | Rỗng | `workflow_steps.approver_role_id` |
| Bộ phận phụ trách | Cây chọn | ✅ khi chọn *bất kỳ ai trong bộ phận* | Tham chiếu | Trong cây đơn vị | Rỗng | `workflow_steps.handling_department_id` |
| Luật chọn | Nhóm nút chọn một | ✅ khi nhóm ứng viên **có thể** giải ra nhiều hơn một người | Liệt kê | 4 giá trị `AssignmentRuleType`: `ROUND_ROBIN` → *Chia đều* · `LOAD_BALANCING` → *Cân tải* · `QUEUE` → *Hàng đợi chung* · `MANUAL` → *Giao tay — trưởng đơn vị phân công*. **Không có giá trị mặc định ở bất kỳ cấp nào** (FR-39 kịch bản 2) | Không chọn sẵn | `workflow_steps.assignment_rule_type` |
| Người nhận dự phòng | Ô tìm người có gợi ý | ⬜ | Tham chiếu | Chỉ nhân viên `ACTIVE`. Bỏ trống → đơn không giải được ứng viên sẽ chuyển về Tenant Admin kèm cảnh báo cấu hình (BR-46, FR-46 kịch bản 4) | Rỗng | `workflow_steps.fallback_user_id` |
| Thời hạn xử lý | Ô nhập số kèm hậu tố *giờ* | ⬜ | Số nguyên | 1 → 8760; bỏ trống → bước không có hạn, không sinh cảnh báo quá hạn | Rỗng | `workflow_steps.sla_hours` |
| Xem trước nhóm ứng viên | Khối chỉ đọc | 🔒 | Danh sách | Tính ngay khi đổi cách xác định người xử lý; liệt kê tên và lý do thoả; nêu rõ **giải ra một người** hay **nhiều người** | — | *(dẫn xuất — chạy thuật toán ở mục 5.2)* |

> **Hai ô, hai câu hỏi khác nhau — đây là điểm dễ hiểu nhầm nhất của màn hình này.** Ô *Cách xác định người xử lý* trả lời **"giải ra ai"** và luôn chạy; ô *Luật chọn* trả lời **"chọn ai trong số đó"** và chỉ chạy khi ô trên giải ra nhiều hơn một người (BR-43).
>
> Hai ô ánh xạ thẳng sang hai cột `workflow_steps.approver_type` (5 giá trị) và `workflow_steps.assignment_rule_type` (4 giá trị), khớp đúng **FR-39 chiều 1 và chiều 2** (CH-16).

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Đổi cách xác định người xử lý** | `WORKFLOW_EDIT` | Ẩn hiện ô phụ tương ứng; **tính lại khối xem trước nhóm ứng viên ngay** | Khối xem trước liệt kê người thoả và kết luận một hay nhiều ứng viên | Không giải ra ai → cảnh báo *"Cấu hình hiện tại không giải ra ứng viên nào. Đơn sẽ chuyển cho người dự phòng."* |
| **Chọn luật chọn** | `ASSIGNMENT_RULE_EDIT` **và** nhóm ứng viên có thể nhiều hơn một | Ghi `assignment_rule_type` | Chú thích dưới ô đổi theo luật đã chọn, giải thích bằng ngôn ngữ nghiệp vụ | Chưa chọn mà bấm Lưu → **MSG-93**; **chặn xuất bản quy trình** cho tới khi chọn (FR-39 kịch bản 2) |
| **Lưu bước** | `WORKFLOW_EDIT` | Ghi `workflow_steps` | **MSG-01**; về SCR-46 | Mã bước trùng → **MSG-61**; chiều 1 là *một người cụ thể* mà chưa chọn người → **MSG-94** (FR-39 kịch bản 3) |
| **Cấu hình điều kiện áp dụng** | `WORKFLOW_EDIT` | Mở SCR-48 | Mở SCR-48 | — |
| **Huỷ** | Luôn | Có thay đổi chưa lưu → **MSG-70** | Về SCR-46 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương biểu mẫu |
| Rỗng — chưa có đơn vị hoặc chức danh | Ô *bộ phận* hoặc *ngưỡng thứ bậc* hiện *"Chưa khai. Khai trước tại Sơ đồ tổ chức / Danh mục chức danh."* kèm liên kết |
| Nhóm ứng viên giải ra đúng một người | Khối xem trước ghi: *"Giải ra đúng 1 người: {tên}. Luật chọn sẽ không được gọi."* (BR-43, FR-46 kịch bản 1). Ô *Luật chọn* chuyển sang tuỳ chọn |
| Nhóm ứng viên rỗng | Cảnh báo màu nổi bật kèm gợi ý kiểm tra: *"Đơn vị chưa gán trưởng?"*, *"Chưa ai giữ chức danh bậc ≤ N?"* |
| Lỗi tải | **MSG-50** |
| Chỉ có `WORKFLOW_VIEW` | Toàn bộ ô chuyển chỉ đọc; nút *Lưu* không render |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng. Ô tìm người có gợi ý tìm theo họ tên, tên đăng nhập và chức danh.

**h. Điều hướng** — Đến từ SCR-46. Đi tới SCR-46, SCR-48, SCR-31, SCR-32.

---

### SCR-48 — Cấu hình điều kiện áp dụng bước

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-48 · **Role** Tenant Admin · **Quyền** `WORKFLOW_EDIT` · **FR / UC** FR-38 · UC-E03 |
| **Mục đích** | Khai điều kiện quyết định một bước **được thực hiện hay bị bỏ qua**. Đây là cơ chế duy nhất để thể hiện rẽ nhánh trong Hệ thống (OS-01). Điều kiện lưu **có cấu trúc** — ba ô *trường · toán tử · giá trị* — **không có ô nhập biểu thức tự do** (BR-40, FR-38 kịch bản 3), vì persona P-01 không biết lập trình |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `WORKFLOW_EDIT`; bước tồn tại.
2. Để chọn được trường, quy trình phải **đã được ít nhất một mẫu đơn gán** — danh sách trường lấy từ mẫu đơn đó (BR-47, FR-38 kịch bản 2).

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Quy trình › Duyệt nghỉ phép 2 cấp › Bước 2 › Điều kiện áp dụng   │
├──────────────────────────────────────────────────────────────────┤
│ Bước "Ban Giám Đốc duyệt" chỉ được thực hiện khi:                │
│                                                                  │
│ ①  Trường          Toán tử         Giá trị                       │
│    [Số ngày nghỉ ▾][lớn hơn     ▾][3______]           🗑         │
│                                                                  │
│    Nối với điều kiện sau bằng:  ● VÀ   ○ HOẶC                   │
│                                                                  │
│ ②  [Loại nghỉ phép▾][bằng       ▾][Nghỉ không lương ▾] 🗑        │
│                                                                  │
│                                        [+ Thêm điều kiện]        │
│ ℹ Trường chỉ chọn được trong danh sách trường của mẫu đơn        │
│   "Xin nghỉ phép" — mẫu đơn đang dùng quy trình này.             │
│                                                                  │
│ 🧪 THỬ ĐIỀU KIỆN                                                 │
│    Số ngày nghỉ [10]  Loại nghỉ phép [Nghỉ không lương ▾]        │
│    → ✓ Điều kiện THOẢ · bước 2 SẼ được thực hiện                │
│                                        [Huỷ]  [Lưu điều kiện]    │
└──────────────────────────────────────────────────────────────────┘
```

Khối **Thử điều kiện** cho Tenant Admin nhập giá trị mẫu và thấy ngay kết quả — thay cho việc phải gửi đơn thật mới biết cấu hình đúng hay sai.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Thứ tự điều kiện | Đặt bằng vị trí trong danh sách | ✅ | Số nguyên | 1 → 10; liên tục | Cuối danh sách | `workflow_step_conditions.order_index` |
| Trường | Danh sách chọn kèm ô tìm | ✅ | Chuỗi | **Chỉ chọn được trong danh sách trường của mẫu đơn đã gán quy trình này** (BR-47, FR-38 kịch bản 2). Mỗi lựa chọn hiện *nhãn hiển thị* và mã trường. Nhiều mẫu đơn cùng dùng quy trình → chỉ hiện **trường có mặt ở mọi mẫu đơn đó** | Rỗng | `workflow_step_conditions.field_key`, đối chiếu `form_fields.field_key` |
| Toán tử | Danh sách chọn | ✅ | Liệt kê | 8 giá trị `ConditionOperator`, hiển thị bằng ngôn ngữ thường: `EQ` *bằng* · `NE` *khác* · `GT` *lớn hơn* · `GTE` *lớn hơn hoặc bằng* · `LT` *nhỏ hơn* · `LTE` *nhỏ hơn hoặc bằng* · `CONTAINS` *có chứa* · `IN` *thuộc danh sách*. **Danh sách toán tử lọc theo kiểu trường** — trường `DATE` và `NUMBER` không hiện *có chứa*; trường `CHECKBOX` chỉ hiện *bằng* và *khác* | Rỗng | `workflow_step_conditions.operator` |
| Giá trị | Ô nhập, **kiểu điều khiển đổi theo kiểu trường** | ✅ | Chuỗi | ≤ 255 ký tự. `NUMBER` → ô nhập số · `DATE` → chọn ngày · `SELECT` → danh sách chọn đúng các lựa chọn đã khai ở SCR-42 · `CHECKBOX` → *có* hoặc *không* · `IN` → ô nhập nhiều thẻ. **Phải hợp lệ với ràng buộc của chính trường đó** — ví dụ trường `so_ngay` có khoảng 1–60 thì không nhập giá trị 100 | Rỗng | `workflow_step_conditions.value` |
| Toán tử nối | Nhóm nút chọn | ✅ khi có nhiều hơn một điều kiện | Liệt kê | `AND` → *VÀ* · `OR` → *HOẶC*. Áp cho cặp điều kiện liền kề | `AND` | `workflow_step_conditions.logic_operator` |
| Giá trị thử | Ô nhập cho từng trường đang dùng | ⬜ | Tuỳ kiểu | Theo ràng buộc của trường tương ứng | Rỗng | *(không lưu)* |
| Kết quả thử | Khối chỉ đọc | 🔒 | Chuỗi | *Điều kiện thoả, bước sẽ được thực hiện* hoặc *Điều kiện không thoả, bước sẽ bị bỏ qua* | — | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Thêm điều kiện** | `WORKFLOW_EDIT` **và** số điều kiện < 10 | Thêm một dòng ba ô | Dòng mới xuất hiện | Đạt 10 điều kiện → nút vô hiệu hoá |
| **Chọn trường** | Luôn | Nạp danh sách toán tử hợp lệ theo kiểu trường; đổi kiểu điều khiển của ô *Giá trị* | Hai ô sau cập nhật ngay | Quy trình chưa được mẫu đơn nào gán → danh sách rỗng, xem mục f |
| **Xoá một điều kiện** 🗑 | `WORKFLOW_EDIT` | Xoá dòng, tính lại thứ tự | Dòng biến mất | — |
| **Thử điều kiện** | Khi đã khai ít nhất một điều kiện đầy đủ | Chạy đúng logic đánh giá của thuật toán ở mục 5.1 | Hiện kết quả *thoả* hoặc *không thoả* kèm giải thích từng vế | Giá trị thử sai ràng buộc của trường → lỗi dưới đúng ô |
| **Lưu điều kiện** | `WORKFLOW_EDIT` | Ghi lại toàn bộ `workflow_step_conditions` của bước | **MSG-01**; tóm tắt điều kiện hiển thị ngay trên SCR-46 và SCR-49. **Đơn nghỉ 2 ngày sinh 1 bước, đơn nghỉ 10 ngày sinh 2 bước** (FR-38 kịch bản 1, NT-13) | Có dòng chưa đủ ba ô → lỗi trên đúng dòng đó |
| **Xoá toàn bộ điều kiện** | Khi có ít nhất một điều kiện | Hỏi xác nhận | Bước trở về *luôn áp dụng* | — |
| **Nhập biểu thức tự do** | **Không bao giờ hiển thị** | — | — | Không tồn tại ô nhập biểu thức trên màn hình này (BR-40, FR-38 kịch bản 3) |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương danh sách điều kiện |
| Rỗng — bước chưa có điều kiện | *"Bước này hiện **luôn được thực hiện**. Thêm điều kiện nếu bước chỉ cần chạy trong một số trường hợp, ví dụ chỉ khi nghỉ trên 3 ngày."* kèm nút **Thêm điều kiện** |
| Rỗng — quy trình chưa được mẫu đơn nào gán | Cảnh báo chặn: *"Chưa mẫu đơn nào dùng quy trình này, nên chưa biết lấy danh sách trường từ đâu. Hãy gán quy trình cho một mẫu đơn trước."* kèm liên kết sang SCR-41. Ô *Trường* bị vô hiệu hoá |
| Điều kiện tham chiếu trường đã bị xoá | Dòng đó hiển thị nền lỗi: *"Trường `{mã}` không còn tồn tại trong mẫu đơn. Điều kiện này sẽ không giải được."* kèm nút sửa và nút xoá (hệ quả của SCR-42-M2) |
| Lỗi tải | **MSG-50** |

**g. Phân trang, sắp xếp, tìm kiếm** — không phân trang, tối đa 10 điều kiện. Thứ tự đánh giá theo `order_index` tăng dần.

**h. Điều hướng** — Đến từ SCR-46, SCR-47. Đi tới SCR-46, SCR-41, SCR-42.

---

### SCR-49 — Sơ đồ quy trình

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-49 · **Role** Tenant Admin, người dùng có `WORKFLOW_VIEW` · **Quyền** `WORKFLOW_VIEW` · **FR / UC** FR-41 · UC-E06 |
| **Mục đích** | Sơ đồ **tự sinh** từ danh sách bước và điều kiện, **chỉ xem, không kéo–thả chỉnh sửa** (OS-02). Mục đích là để người cấu hình nhìn thấy kết quả của mình và để giải thích quy trình cho người khác |

**b. Điều kiện truy cập** — Đã đăng nhập; có `WORKFLOW_VIEW`; quy trình có ít nhất một bước.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Quy trình › Duyệt nghỉ phép 2 cấp › Sơ đồ     [Xuất ▾] [Sửa →]  │
│ 👁 CHẾ ĐỘ CHỈ XEM — sơ đồ tự sinh từ cấu hình bước               │
├──────────────────────────────────────────────────────────────────┤
│                     ┌──────────────┐                             │
│                     │  GỬI ĐƠN     │                             │
│                     └──────┬───────┘                             │
│                            ▼                                     │
│             ┌──────────────────────────┐                         │
│             │ ① Trưởng đơn vị duyệt    │  Phê duyệt · 24h        │
│             │   Trưởng đơn vị người gửi│                         │
│             └──────────┬───────────────┘                         │
│                        ▼                                         │
│                 ◇ so_ngay > 3 ?                                  │
│                 │            │                                   │
│            Thoả │            │ Không thoả → bỏ qua bước ②        │
│                 ▼            │                                   │
│   ┌──────────────────────┐   │                                   │
│   │ ② Ban Giám Đốc duyệt │   │  Phê duyệt · 48h                 │
│   │   Bậc ≤ 2 · Chia đều │   │                                   │
│   └──────────┬───────────┘   │                                   │
│              └───────┬───────┘                                   │
│                      ▼                                           │
│          ┌───────────────────────┐                               │
│          │ ③ Nhân sự lưu hồ sơ ★ │  Thực hiện · 72h · BƯỚC CUỐI │
│          │   BP Nhân sự · Cân tải│                               │
│          └──────────┬────────────┘                               │
│                     ▼                                            │
│              ┌──────────────┐                                    │
│              │  HOÀN TẤT    │                                    │
│              └──────────────┘                                    │
└──────────────────────────────────────────────────────────────────┘
```

Hình thoi ◇ biểu diễn **điều kiện bỏ qua bước**, không phải nhánh song song: đường *không thoả* chỉ **đi vòng qua** bước rồi nhập lại ngay bước kế tiếp.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tên quy trình | Nhãn | 🔒 | Chuỗi | — | — | `workflows.workflow_name` |
| Nút bước | Hình khối trên sơ đồ | 🔒 | — | Hiển thị: thứ tự · tên bước · loại bước · cách xác định nhóm ứng viên · luật chọn · thời hạn. Bước **luôn áp dụng** *(không có điều kiện)* có dấu ★, để Tenant Admin thấy ngay quy trình thoả BR-87 | — | `workflow_steps` |
| Nút điều kiện | Hình thoi trên sơ đồ | 🔒 | Chuỗi | Chỉ vẽ khi bước có ít nhất một điều kiện; ghi biểu thức dạng đọc được, ví dụ `so_ngay > 3` | — | `workflow_step_conditions` |
| Nhãn nhánh | Nhãn trên cạnh | 🔒 | Chuỗi | *Thoả* và *Không thoả → bỏ qua bước N* | — | *(dẫn xuất)* |
| Mức thu phóng | Thanh trượt kèm nút | ⬜ | Số | 50% → 200% | Vừa khung | — |
| Định dạng xuất | Danh sách chọn | ⬜ | Liệt kê | PNG hoặc PDF | PNG | — |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Thu phóng, kéo di chuyển khung nhìn** | Luôn | Đổi mức hiển thị | Sơ đồ phóng to thu nhỏ | — |
| **Nhấp một nút bước** | `WORKFLOW_VIEW` | Mở bảng thông tin bên phải với đầy đủ cấu hình của bước | Bảng thông tin hiện ra | — |
| **Sửa bước** | `WORKFLOW_EDIT` | Mở SCR-47 của bước đó | Mở SCR-47 | — |
| **Xuất sơ đồ** | `WORKFLOW_VIEW` | Sinh tệp PNG hoặc PDF | Tải tệp về, chữ đọc được khi in khổ A4 | Sơ đồ quá rộng → tự chia trang |
| **Kéo một nút để sửa sơ đồ** | **Không khả dụng** | — | — | Không tồn tại thao tác chỉnh sửa nào trên sơ đồ (OS-02, FR-41 kịch bản 2). Kéo chỉ di chuyển khung nhìn, không đổi cấu trúc |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương sơ đồ |
| Rỗng — quy trình chưa có bước | *"Quy trình chưa có bước nào để vẽ sơ đồ."* kèm nút **Thêm bước** dẫn sang SCR-46 |
| Quy trình chưa hợp lệ | Dải cảnh báo trên sơ đồ liệt kê mục chưa đạt ở SCR-46-M1; sơ đồ **vẫn vẽ** để người dùng thấy vấn đề ở đâu. Bước chưa chọn luật chọn có viền cảnh báo |
| Lỗi tải | **MSG-50** |
| Chỉ có `WORKFLOW_VIEW` | Sơ đồ hiển thị đầy đủ; nút *Sửa* không render; nút *Xuất* vẫn hiện |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng** — Đến từ SCR-45, SCR-46, SCR-41. Đi tới SCR-46, SCR-47.

---

## 14.6. NHÓM F — ĐƠN TỪ VÀ XỬ LÝ

> Nhóm nghiệp vụ trung tâm, và là nhóm có nhiều người dùng nhất. Ba màn hình SCR-53, SCR-54 và popup SCR-54-M1 **bắt buộc hoạt động tốt trên điện thoại từ 360 px** (NFR-30, OS-11) vì persona P-02 và P-03 chủ yếu dùng điện thoại.
>
> Hai bất biến chi phối toàn nhóm. **Một:** phân biệt *định nghĩa* (`workflow_steps`) và *thể hiện* (`ticket_steps`) — `tickets.current_step_id` trỏ vào `ticket_steps`, không trỏ vào `workflow_steps`. **Hai:** `tickets.form_id` trỏ thẳng vào **bản ghi phiên bản** mẫu đơn, nên đơn cũ mở lại vẫn đúng cấu trúc cũ; **không có cột `tickets.form_version`**.

---

### SCR-51 — Chọn mẫu đơn 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-51 · **Role** Người dùng nội bộ · **Quyền** `TICKET_CREATE` · **FR / UC** FR-43 · UC-F01 |
| **Mục đích** | Bước đầu của hành trình gửi đơn. Với persona P-03 (nhân viên mới), đây là nơi dễ bối rối nhất — *"tôi cần gửi loại đơn nào?"*. Vì vậy màn hình duyệt theo **lĩnh vực** kèm mô tả ngắn, không chỉ là một danh sách tên |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `TICKET_CREATE`.
2. **Còn hạn mức số đơn trong tháng** của gói. Hết → **MSG-42**, không mở được màn hình (FR-74).
3. Phải có ít nhất một mẫu đơn `PUBLISHED`. Không có → xem mục f.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Tạo đơn mới                                                      │
│ [🔍 Tìm loại đơn: nghỉ phép, tạm ứng...]                         │
├──────────────────────────────────────────────────────────────────┤
│ [Tất cả] [Nhân sự] [Tài chính] [Hành chính] [CNTT]              │
├──────────────────────────────────────────────────────────────────┤
│ NHÂN SỰ                                                          │
│ ┌────────────────────────┐ ┌────────────────────────┐           │
│ │ 📋 Xin nghỉ phép       │ │ 📋 Đăng ký làm thêm giờ│           │
│ │ Nghỉ phép năm, nghỉ    │ │ Đăng ký làm ngoài giờ  │           │
│ │ việc riêng             │ │ hành chính             │           │
│ │ 6 trường · ~2 phút     │ │ 4 trường · ~1 phút     │           │
│ │              [Tạo đơn] │ │              [Tạo đơn] │           │
│ └────────────────────────┘ └────────────────────────┘           │
│ TÀI CHÍNH                                                        │
│ ┌────────────────────────┐                                       │
│ │ 💰 Đề nghị tạm ứng     │                                       │
│ │ 8 trường · ~3 phút     │              [Tạo đơn] │             │
│ └────────────────────────┘                                       │
├──────────────────────────────────────────────────────────────────┤
│ ĐƠN NHÁP CỦA BẠN (2)                                Xem tất cả → │
│ · Xin nghỉ phép · sửa lần cuối hôm qua           [Tiếp tục →]   │
└──────────────────────────────────────────────────────────────────┘
```

Khối *Đơn nháp của bạn* ở cuối nhắc người dùng còn đơn dở — tránh việc họ tạo lại từ đầu.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Ô tìm mẫu đơn | Ô nhập | ⬜ | Chuỗi | ≤ 100 ký tự; tìm trên tên và mô tả mẫu đơn, không phân biệt hoa thường và dấu | Rỗng | `form_templates.form_name`, `description` |
| Bộ lọc lĩnh vực | Dải thẻ chọn một | ⬜ | Tham chiếu | Chỉ hiện lĩnh vực có ít nhất một mẫu đơn đã xuất bản | Tất cả | `form_categories` |
| Biểu tượng lĩnh vực | Biểu tượng trên thẻ | 🔒 | Chuỗi | — | Biểu tượng mặc định | `form_categories.icon` |
| Tên mẫu đơn | Nhãn đậm trên thẻ | 🔒 | Chuỗi | — | — | `form_templates.form_name` |
| Mô tả ngắn | Nhãn trên thẻ, cắt sau 2 dòng | 🔒 | Chuỗi | Rỗng → không hiện dòng nào, thẻ vẫn cân đối | — | `form_templates.description` |
| Số trường | Nhãn phụ | 🔒 | Số | — | — | Đếm `form_fields` *(dẫn xuất)* |
| Thời gian điền ước tính | Nhãn phụ | 🔒 | Chuỗi | Ước lượng theo số trường và kiểu trường | — | *(dẫn xuất)* |
| Danh sách đơn nháp của tôi | Danh sách ở cuối trang | 🔒 | Danh sách | Chỉ đơn có `creator_user_id` = tôi và `status = DRAFT` | — | `tickets` |
| Thời điểm sửa nháp lần cuối | Nhãn phụ | 🔒 | Ngày giờ | Dạng tương đối dưới 7 ngày | — | `tickets.created_at` |

> **Chỉ hiện phiên bản đã xuất bản mới nhất.** Với mỗi `form_code`, màn hình chỉ lấy bản ghi có `status = PUBLISHED` và `version` cao nhất (BR-34, FR-35 kịch bản 2). Mẫu đơn `DRAFT` và `ARCHIVED` không xuất hiện ở đây.

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tạo đơn** | `TICKET_CREATE` | Kiểm hạn mức số đơn tháng; mở SCR-52 với `form_id` trỏ đúng bản ghi phiên bản đang hiển thị | Mở SCR-52 với biểu mẫu dựng động | Hết hạn mức → **MSG-42** nêu rõ *hạn mức · số hiện tại · liên hệ quản trị nâng gói* (BR-53, NT-22) |
| **Tìm mẫu đơn** | Luôn | Lọc thẻ, giữ nhóm theo lĩnh vực | Danh sách thu hẹp | Không kết quả → *"Không tìm thấy loại đơn nào. Thử từ khoá khác, hoặc liên hệ quản trị doanh nghiệp nếu loại đơn bạn cần chưa có."* |
| **Chọn lĩnh vực** | Luôn | Lọc theo `category_id` | Chỉ hiện mẫu đơn thuộc lĩnh vực đó (FR-29 kịch bản 1) | — |
| **Tiếp tục đơn nháp** | Khi có đơn nháp | Mở SCR-52 với đơn nháp đó | Mở SCR-52, dữ liệu đã nhập được giữ nguyên | Mẫu đơn của nháp đã bị **thu hồi** (`archive_reason = WITHDRAWN`) → cảnh báo *"Loại đơn này đã ngừng sử dụng"*, vẫn mở để xem và sao chép nội dung nhưng **không gửi được** — nút *Gửi đơn* ở SCR-52 trả **MSG-34** (UC-F02 E3, FR-34 kịch bản 3). Mẫu đơn chỉ ra **phiên bản mới** (`SUPERSEDED`) → mở và gửi tiếp bình thường theo cấu trúc lúc tạo (FR-35) |
| **Xem tất cả đơn nháp** | Khi có nhiều hơn 3 đơn nháp | Mở SCR-53 đã lọc `status = DRAFT` | Mở SCR-53 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương 4 thẻ |
| Rỗng — chưa có mẫu đơn nào xuất bản | *"Doanh nghiệp chưa có loại đơn nào được mở. Vui lòng liên hệ quản trị viên doanh nghiệp."* — **không** hiện nút dẫn sang màn hình cấu hình, vì người dùng nội bộ không có quyền đó |
| Rỗng do tìm kiếm hoặc bộ lọc | *"Không có loại đơn nào khớp."* kèm nút **Xoá bộ lọc** |
| Hết hạn mức số đơn tháng | Dải cảnh báo ở đầu trang với **MSG-42**; mọi nút *Tạo đơn* bị vô hiệu hoá |
| Lỗi tải | **MSG-50** |
| Không có `TICKET_CREATE` | SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | Không phân trang; mẫu đơn gom theo lĩnh vực, mỗi lĩnh vực là một khối |
| Sắp xếp | Trong mỗi lĩnh vực: **mẫu đơn người này dùng nhiều nhất lên trước**, rồi tới theo tên |
| Tìm kiếm | Một ô, tìm trên tên và mô tả, áp dụng sau 300 ms |

**h. Điều hướng** — Đến từ SCR-08, SCR-29, SCR-53. Đi tới SCR-52.

---

### SCR-52 — Soạn đơn và sửa nháp 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-52 · **Role** Người dùng nội bộ · **Quyền** `TICKET_CREATE` · **FR / UC** FR-43, FR-44, FR-57 · UC-F01, UC-F02, UC-F12 |
| **Mục đích** | Biểu mẫu **dựng động hoàn toàn** từ `form_fields` và `validation_rules` của phiên bản mẫu đơn đã chọn. Hai chế độ lưu khác nhau về ràng buộc: **lưu nháp không kiểm ràng buộc đầy đủ, gửi đơn thì kiểm đủ** (FR-43 kịch bản 2) |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `TICKET_CREATE`.
2. Chế độ tạo mới: mẫu đơn `PUBLISHED`, còn hạn mức số đơn tháng.
3. Chế độ sửa nháp: đơn tồn tại, `creator_user_id` = người đang đăng nhập, `status = DRAFT`. Trạng thái khác → chuyển SCR-54 ở chế độ chỉ đọc (BR-65).

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ ← Tạo đơn › Xin nghỉ phép                        ○ Nháp          │
├──────────────────────────────────────────────────────────────────┤
│ ── THÔNG TIN NGƯỜI GỬI (tự điền) ────────────────────────────    │
│ Người gửi  Lê Thị Linh · NV Kinh doanh · Bộ phận Bán lẻ         │
│ Ngày tạo   17/09/2026                                            │
│                                                                  │
│ ── NỘI DUNG ĐƠN ─────────────────────────────────────────────    │
│ Loại nghỉ phép *                                                 │
│ [Nghỉ phép năm                                            ▾]     │
│                                                                  │
│ Số ngày nghỉ *                                                   │
│ [10________]                                                     │
│ Nhập số ngày nghỉ, tối đa 60 ngày            ← chú thích trường │
│                                                                  │
│ Từ ngày *            Đến ngày *                                  │
│ [20/09/2026]         [30/09/2026]                                │
│                                                                  │
│ Lý do                                                            │
│ [_____________________________________________]                  │
│                                                                  │
│ Tệp đính kèm                                                     │
│ [📎 Chọn tệp]  Chấp nhận: pdf · tối đa 5 MB                      │
│   ✓ don_xin_nghi.pdf  (1,2 MB)                        🗑         │
│                                                                  │
│ Độ ưu tiên  [Bình thường ▾]                                      │
├──────────────────────────────────────────────────────────────────┤
│ ℹ Đơn sẽ đi qua: Trưởng đơn vị → Ban Giám Đốc                   │
│   (vì số ngày nghỉ > 3)                                          │
│                              [Huỷ]  [Lưu nháp]  [Gửi đơn]        │
└──────────────────────────────────────────────────────────────────┘
```

Khối **xem trước đường đi của đơn** ở cuối cập nhật ngay khi người dùng đổi giá trị trường có điều kiện — nó trả lời trước câu hỏi *"đơn của tôi sẽ qua tay ai"*, vốn là nhu cầu chính của persona P-03.

**d. Bảng trường dữ liệu**

*Trường cố định của mọi đơn*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Người gửi | Nhãn | 🔒 | Chuỗi | — | Người đang đăng nhập | `users.full_name`, `positions.position_name`, `departments.dept_name` |
| Mẫu đơn và phiên bản | Nhãn | 🔒 | Chuỗi | **Trỏ vào bản ghi phiên bản**, không phải mã mẫu đơn | Mẫu đơn đã chọn ở SCR-51 | `tickets.form_id` → `form_templates` |
| Mã đơn | Nhãn | 🔒 | Chuỗi | **Rỗng khi còn ở trạng thái nháp** (BR-48); sinh khi gửi | Rỗng | `tickets.ticket_code` |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | 7 giá trị `TicketStatus` | `DRAFT` | `tickets.status` |
| Độ ưu tiên | Danh sách chọn | ⬜ | Liệt kê | `LOW`, `NORMAL`, `HIGH`, `URGENT` | `NORMAL` | `tickets.priority` |

*Trường động — dựng từ cấu hình mẫu đơn*

| Kiểu trường | Control hiển thị | Validation áp dụng | Nguồn giá trị |
|---|---|---|---|
| `TEXT` | Ô nhập một dòng | Bắt buộc · độ dài tối thiểu và tối đa · biểu thức định dạng | `ticket_field_values.field_value` |
| `TEXTAREA` | Ô nhập nhiều dòng tự giãn | Bắt buộc · độ dài tối thiểu và tối đa | như trên |
| `NUMBER` | Ô nhập số | Bắt buộc · giá trị nhỏ nhất và lớn nhất | như trên |
| `DATE` | Bộ chọn ngày | Bắt buộc · mốc ngày sớm nhất và muộn nhất | như trên |
| `SELECT` | Danh sách chọn một | Bắt buộc · giá trị phải thuộc danh sách lựa chọn đã khai | như trên |
| `CHECKBOX` | Một hoặc nhiều hộp kiểm | Bắt buộc nghĩa là phải chọn ít nhất một | như trên |
| `FILE` | Tải tệp kèm danh sách tệp đã đính | Bắt buộc · **đuôi tệp cho phép** · **dung lượng tối đa mỗi tệp** | `ticket_attachments` |

Với mọi trường: **nhãn** lấy từ `form_fields.field_label`, **gợi ý trong ô** từ `placeholder`, **chú thích dưới ô** từ `help_text`, **giá trị điền sẵn** từ `default_value`, **thứ tự hiển thị** từ `order_index`, và **thông báo lỗi** ưu tiên dùng `validation_rules.error_message` do Tenant Admin tự soạn; để trống thì dùng câu mặc định của Hệ thống (FR-32 kịch bản 1).

*Trường của tệp đính kèm*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tên tệp | Nhãn | 🔒 | Chuỗi | ≤ 255 ký tự | Tên gốc người dùng tải lên | `ticket_attachments.file_name` |
| Kích thước | Nhãn phụ | 🔒 | Số | Không vượt `validation_rules.max_size_mb` của trường | — | `ticket_attachments.file_size` |
| Kiểu nội dung | 🔒 nội bộ | 🔒 | Chuỗi | Đuôi tệp phải thuộc `allowed_extensions` | — | `ticket_attachments.file_type` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lưu nháp** | `TICKET_CREATE` | Ghi `tickets` `status = DRAFT` và `ticket_field_values`. **Không kiểm ràng buộc đầy đủ** — bỏ trống trường bắt buộc vẫn lưu được (FR-43 kịch bản 2) | **MSG-07**; đơn ở trạng thái nháp, **chưa có mã đơn** (BR-48); mở lại sửa tiếp được | Lỗi ghi → **MSG-50**, dữ liệu đã nhập giữ nguyên trên màn hình |
| **Gửi đơn** | `TICKET_CREATE` | 1. Kiểm **toàn bộ** ràng buộc · 2. Kiểm hạn mức số đơn tháng · 3. Sinh mã đơn `<MÃ_MẪU>-<yyyyMM>-<4 chữ số>` · 4. Sinh toàn bộ `ticket_steps` bỏ qua bước có điều kiện không thoả · 5. Phân công bước đầu · 6. Gửi thông báo | **Trong vòng 3 giây** (NFR-02): đơn có mã đúng định dạng · đủ danh sách bước · bước đầu đã có người xử lý · người đó nhận **NOTI-01** và **MAIL-03**. Chuyển sang SCR-54 (FR-44 kịch bản 1) | Thiếu trường bắt buộc hoặc sai ràng buộc → **chặn, chỉ rõ từng trường lỗi**, cuộn tới trường lỗi đầu tiên, **đơn giữ nguyên trạng thái nháp** (FR-44 kịch bản 2). Hết hạn mức → **MSG-42**. Mẫu đơn đã bị thu hồi → **MSG-34**. Mẫu đơn đã dùng hết 9.999 số thứ tự của tháng → **MSG-116**. Đơn giải ra hơn 7 bước → đơn được đẩy lên Tenant Admin kèm cảnh báo cấu hình — Tenant Admin nhận **NOTI-12** — **không chạy tiếp âm thầm** (BR-51, FR-45 kịch bản 3) |
| **Tải tệp lên** | Trường kiểu `FILE` | Kiểm đuôi và dung lượng **trước khi lưu** | Tệp xuất hiện trong danh sách kèm kích thước | Sai đuôi hoặc quá dung lượng → **MSG-84** nêu rõ đuôi cho phép và dung lượng tối đa, **từ chối trước khi lưu** (FR-32 kịch bản 2, NFR-16). Vượt hạn mức dung lượng của gói → **MSG-41** |
| **Xoá tệp đính kèm** 🗑 | Khi `tickets.status = DRAFT` | Xoá bản ghi và tệp | Tệp biến mất khỏi danh sách | Đơn đã gửi → nút không render; gọi thẳng → từ chối, vì tệp là bằng chứng của đơn đang chạy (FR-57 kịch bản 2) |
| **Đổi giá trị trường có điều kiện** | Luôn | Tính lại khối xem trước đường đi | Danh sách bước dự kiến cập nhật ngay | — |
| **Huỷ** | Luôn | Có thay đổi chưa lưu → **MSG-70** | Về SCR-51 hoặc SCR-53 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải cấu hình mẫu đơn | Khung xương biểu mẫu |
| Đang gửi | Nút *Gửi đơn* chuyển trạng thái xử lý, khoá toàn bộ ô nhập, **chặn bấm lần hai** để tránh tạo hai đơn |
| Rỗng — mẫu đơn không có trường nào | *"Loại đơn này chưa được cấu hình đầy đủ. Vui lòng liên hệ quản trị viên doanh nghiệp."* Nút *Gửi đơn* vô hiệu hoá |
| Lỗi ràng buộc | Mỗi trường lỗi có viền cảnh báo và thông báo ngay dưới ô; đầu biểu mẫu có tóm tắt *"Còn {N} trường cần sửa"* kèm liên kết nhảy tới từng trường |
| Vượt hạn mức dung lượng | Trường tệp bị vô hiệu hoá kèm **MSG-41**; **các trường khác vẫn nhập và gửi được** `[GIẢ ĐỊNH — FR-74 kịch bản 3: chặn ghi tệp nhưng không chặn nghiệp vụ]` |
| Lỗi tải | **MSG-50** kèm nút *Thử lại*; dữ liệu đã gõ được giữ ở trình duyệt |
| Mở đơn không phải nháp | Chuyển SCR-54; toàn bộ trường ở chế độ chỉ đọc (BR-65, FR-53 kịch bản 4) |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng. Mẫu đơn quá 15 trường → biểu mẫu tự chia thành các khối gập mở được theo nhóm thứ tự.

**h. Điều hướng** — Đến từ SCR-51, SCR-53 (sửa nháp), SCR-29. Đi tới SCR-54 sau khi gửi, SCR-51 hoặc SCR-53 khi huỷ.

---

### SCR-53 — Danh sách đơn 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-53 · **Role** Người dùng nội bộ · **Quyền** `TICKET_VIEW_OWN` / `TICKET_VIEW_DEPT` / `TICKET_VIEW_ALL` · **FR / UC** FR-48, FR-61 · UC-F04 |
| **Mục đích** | Màn hình được mở nhiều nhất trong Hệ thống. Ba tab trả lời ba câu hỏi khác nhau: *đơn tôi gửi đang ở đâu · việc gì đang chờ tôi · những đơn nào liên quan tới tôi* |

**b. Điều kiện truy cập**

1. Đã đăng nhập.
2. **Phạm vi dữ liệu thấy được phụ thuộc quyền**: `TICKET_VIEW_OWN` chỉ thấy đơn mình gửi hoặc từng xử lý · `TICKET_VIEW_DEPT` thấy thêm đơn của đơn vị mình **thực sự phụ trách** · `TICKET_VIEW_ALL` thấy toàn bộ đơn trong tenant (BR-58).

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Đơn từ                                        [+ Tạo đơn mới]    │
├──────────────────────────────────────────────────────────────────┤
│ [Đơn tôi gửi (5)] [Chờ tôi xử lý (2)] [Liên quan tới tôi (14)]  │
├──────────────────────────────────────────────────────────────────┤
│ [🔍 Mã đơn hoặc nội dung] [Trạng thái▾][Lĩnh vực▾][Thời gian▾]  │
│ Đang lọc:  ⊗ Trạng thái: Chờ xử lý                               │
├──────────────────────────────────────────────────────────────────┤
│ 🔴 NGHIPHEP-202609-0042            Chờ xử lý      Quá hạn 1 ngày │
│    Xin nghỉ phép · Lê Thị Linh · gửi 15/09                       │
│    Đang ở: Bước 2/3 Ban Giám Đốc duyệt — Nguyễn Văn A            │
│                                                                  │
│ ⏰ TAMUNG-202609-0007              Chờ xử lý      Còn 3 giờ      │
│    Đề nghị tạm ứng · Trần Văn E · gửi 16/09                      │
│    Đang ở: Bước 1/2 Trưởng đơn vị duyệt — Trần Thị B             │
│                                                                  │
│ ✓ NGHIPHEP-202609-0039             Đã duyệt      Xong 14/09      │
│    Xin nghỉ phép · Lê Thị Linh · 2 ngày xử lý                    │
│                                                                  │
│ ⚠ TAMUNG-202609-0012               Cần hiệu chỉnh  Còn 2 lần     │
│    "Thiếu hoá đơn gốc" — Trần Thị B, 16/09        [Sửa và gửi →]│
├──────────────────────────────────────────────────────────────────┤
│ Tổng 5 đơn                    ‹ 1 ›              [20 ▾] dòng/trang│
└──────────────────────────────────────────────────────────────────┘
```

Mỗi dòng gồm ba tầng thông tin: **mã đơn và trạng thái** · **loại đơn, người gửi, thời điểm** · **đơn đang nằm ở bước nào và ở ai**. Tầng thứ ba chính là câu trả lời cho vấn đề số 2 ở §1.3 của tài liệu yêu cầu — *người gửi phải đi hỏi từng người*.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tab đang chọn | Dải tab kèm số đếm | ✅ | Liệt kê | *Đơn tôi gửi* · *Chờ tôi xử lý* · *Liên quan tới tôi* | *Chờ tôi xử lý* nếu có việc, ngược lại *Đơn tôi gửi* | — |
| Mã đơn | Nhãn đơn cách, nhấp được | 🔒 | Chuỗi | Đơn nháp chưa có mã → hiển thị *"(Nháp — chưa có mã)"* | — | `tickets.ticket_code` |
| Chỉ báo quá hạn | Biểu tượng đầu dòng | 🔒 | Liệt kê | 🔴 quá hạn · ⏰ còn dưới 25% thời hạn · không có chỉ báo trong các trường hợp còn lại | — | `ticket_steps.due_date` so hiện tại *(dẫn xuất)* |
| Tên mẫu đơn | Nhãn | 🔒 | Chuỗi | — | — | `form_templates.form_name` qua `tickets.form_id` |
| Người gửi | Nhãn | 🔒 | Chuỗi | — | — | `users.full_name` qua `creator_user_id` |
| Thời điểm gửi | Nhãn | 🔒 | Ngày giờ | Dạng tương đối dưới 7 ngày | — | `tickets.submitted_at` |
| Trạng thái | Thẻ trạng thái | 🔒 | Liệt kê | 7 giá trị `TicketStatus` | — | `tickets.status` |
| Bước hiện tại | Nhãn dạng *Bước k/n — tên bước* | 🔒 | Chuỗi | — | — | `ticket_steps.step_name` qua `tickets.current_step_id` *(dẫn xuất)* |
| Người đang giữ | Nhãn | 🔒 | Chuỗi | Rỗng khi bước ở **hàng đợi chung** → hiển thị *"Chưa có người nhận"* | — | `users.full_name` qua `ticket_steps.assignee_user_id` |
| Thời hạn còn lại | Nhãn kèm màu | 🔒 | Chuỗi | Quá hạn → *"Quá hạn N ngày"* | — | `ticket_steps.due_date` *(dẫn xuất)* |
| Lý do yêu cầu hiệu chỉnh | Nhãn trích dẫn | 🔒 | Chuỗi | Chỉ hiện khi `status = REVISION_REQUESTED` | — | `ticket_approval_logs.comment` bản ghi `REQUEST_REVISION` mới nhất |
| Số lần hiệu chỉnh còn lại | Nhãn phụ | 🔒 | Số | `3 − revision_count` (BR-62) | — | `tickets.revision_count` |
| Độ ưu tiên | Thẻ nhỏ, chỉ hiện khi khác `NORMAL` | 🔒 | Liệt kê | 4 giá trị `Priority` | — | `tickets.priority` |
| Ô tìm kiếm | Ô nhập | ⬜ | Chuỗi | ≤ 100 ký tự; tìm trên **mã đơn** và **nội dung các trường của đơn** | Rỗng | `tickets.ticket_code`, `ticket_field_values.field_value` |
| Bộ lọc trạng thái | Danh sách chọn nhiều | ⬜ | Liệt kê | 7 giá trị `TicketStatus` | Tất cả | `tickets.status` |
| Bộ lọc lĩnh vực | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `form_templates.category_id` |
| Bộ lọc mẫu đơn | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `tickets.form_id` |
| Bộ lọc khoảng thời gian | Chọn khoảng ngày kèm nút nhanh | ⬜ | Ngày | Ngày đầu ≤ ngày cuối; nút nhanh *7 ngày · 30 ngày · Tháng này · Tất cả* | Tất cả | `tickets.submitted_at` |
| Bộ lọc đơn vị | Cây chọn | ⬜ | Tham chiếu | **Chỉ hiện khi có `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL`**; chọn đơn vị cha bao gồm đơn vị con | Tất cả | `users.department_id` của người gửi |
| Chỉ hiện quá hạn | Hộp kiểm | ⬜ | Luận lý | — | `false` | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Chuyển tab** | Luôn | Đổi điều kiện lọc gốc, **giữ nguyên bộ lọc phụ** | Bảng và số đếm cập nhật. Tab *đơn tôi gửi* đếm đơn có `creator_user_id` = tôi; tab *chờ tôi xử lý* đếm `ticket_steps` giao cho tôi chưa xong; tab *liên quan tới tôi* gồm đơn tôi gửi **hoặc** từng xử lý (FR-48 kịch bản 1) | — |
| **Tạo đơn mới** | `TICKET_CREATE` | Mở SCR-51 | Mở SCR-51 | Hết hạn mức → **MSG-42** |
| **Nhấp một dòng đơn** | Luôn | Mở SCR-54 | Mở SCR-54 | Đơn thuộc phạm vi ngoài quyền → **MSG-32**, **không** phân biệt với trường hợp đơn không tồn tại |
| **Sửa và gửi lại** | `status = REVISION_REQUESTED` **và** là người gửi | Mở SCR-55 | Mở SCR-55 | Đã hết 3 lần → đơn đã tự chuyển `REJECTED`, nút không render |
| **Tiếp tục soạn** | `status = DRAFT` **và** là người gửi | Mở SCR-52 | Mở SCR-52 | — |
| **Xử lý nhanh** | Trên tab *chờ tôi xử lý*, khi rê chuột | Mở SCR-54-M1 ngay trên danh sách, không phải mở SCR-54 | Bước được quyết, dòng biến mất khỏi tab | Người khác đã quyết trước → **MSG-96** (BR-56) |
| **Xuất danh sách** | `REPORT_EXPORT` | Xuất bảng tính đúng bộ lọc đang hiển thị | Tải tệp về | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương 5 dòng |
| Rỗng — tab *chờ tôi xử lý* | ✅ *"Bạn không có việc nào đang chờ xử lý."* — trạng thái tốt, hiển thị dấu tích |
| Rỗng — tab *đơn tôi gửi* | *"Bạn chưa gửi đơn nào."* kèm nút **Tạo đơn mới** |
| Rỗng — tab *liên quan tới tôi* | *"Chưa có đơn nào liên quan tới bạn."* |
| Rỗng do bộ lọc | *"Không có đơn nào khớp bộ lọc."* kèm nút **Xoá bộ lọc** |
| Lỗi tải | **MSG-50** kèm nút *Thử lại*, giữ nguyên bộ lọc |
| Không có quyền xem đơn nào | SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | 20 / 50 / 100 dòng. **Với 1.000 đơn trong tenant, trang phải hiển thị trong dưới 2 giây** (FR-48 kịch bản 2, NFR-04) |
| Sắp xếp | Tab *chờ tôi xử lý*: **quá hạn lên đầu**, rồi tới hạn gần nhất, rồi độ ưu tiên giảm dần. Hai tab còn lại: mặc định theo `submitted_at` giảm dần. Nhấp tiêu đề cột để đổi |
| Tìm kiếm | Một ô, tìm trên mã đơn **và** nội dung trường của đơn, áp dụng sau 400 ms |
| Bộ lọc | Hiển thị dạng thẻ gỡ được; số bộ lọc đang bật hiện cạnh nút *Bộ lọc*; giữ nguyên khi quay lại từ SCR-54 |
| Trên điện thoại | Mỗi đơn hiển thị dạng thẻ ba tầng thay vì hàng bảng; bộ lọc gom vào một ngăn kéo trượt lên |

**h. Điều hướng** — Đến từ SCR-08, SCR-29, SCR-07, SCR-40, SCR-44, SCR-59. Đi tới SCR-54, SCR-55, SCR-52, SCR-51, SCR-54-M1.

---

### SCR-54 — Chi tiết đơn và dòng thời gian 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-54 |
| **Tên** | Chi tiết đơn và dòng thời gian |
| **Role truy cập** | Người dùng nội bộ |
| **Quyền yêu cầu** | Một trong `TICKET_VIEW_OWN` / `TICKET_VIEW_DEPT` / `TICKET_VIEW_ALL` để xem; các quyền xử lý riêng cho từng hành động |
| **FR / UC** | FR-49, FR-50, FR-52, FR-54, FR-55, FR-57, FR-47, FR-58 · UC-F05, UC-F06, UC-F07, UC-F09, UC-F10, UC-F12 |
| **Mục đích** | **Màn hình trung tâm của toàn Hệ thống.** Gom ba việc: xem dữ liệu đơn, xem tiến độ từng bước với đầy đủ *ai xử lý, khi nào, ý kiến gì*, và thực hiện 8 hành động xử lý. Đây là câu trả lời trực tiếp cho hai vấn đề đầu tiên ở §1.3 — *không tra cứu được lịch sử* và *không biết đơn đang nằm ở đâu* |

**b. Điều kiện truy cập**

1. Đã đăng nhập.
2. Đơn phải **thuộc phạm vi xem của người dùng**: là người gửi · hoặc từng xử lý một bước · hoặc đơn thuộc đơn vị mình phụ trách và có `TICKET_VIEW_DEPT` · hoặc có `TICKET_VIEW_ALL`.
3. Ngoài phạm vi → **MSG-32**, dùng chung thông điệp với trường hợp đơn không tồn tại. Đơn của tenant khác cũng cho đúng kết quả này (NT-02).
4. **Các nút hành động hiển thị theo hai điều kiện đồng thời**: có quyền tương ứng **và** là người được giao bước hiện tại (`ticket_steps.assignee_user_id`).

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ ← NGHIPHEP-202609-0042              ⏳ Chờ xử lý   🔴 Quá hạn 1d │
│   Xin nghỉ phép v3 · Lê Thị Linh · gửi 15/09/2026 09:12          │
├──────────────────────────────────────────────────────────────────┤
│ ⚡ BẠN ĐANG GIỮ BƯỚC NÀY — Bước 2/3 Ban Giám Đốc duyệt          │
│    Hạn xử lý 17/09 09:12 · đã quá 1 ngày                        │
│  [✓ Duyệt] [✕ Từ chối] [↺ Yêu cầu hiệu chỉnh] [→ Chuyển tiếp]  │
│                                          [⋯ Xin chuyển việc]     │
├──────────────────────────────────────────────────────────────────┤
│ [Nội dung đơn]  [Tiến độ xử lý]  [Tệp đính kèm (1)]             │
├──────────────────────────────────────────────────────────────────┤
│  TIẾN ĐỘ XỬ LÝ                                                   │
│  ●─ Gửi đơn                                    15/09 09:12       │
│  │  Lê Thị Linh                                                  │
│  │                                                               │
│  ●─ Bước 1/3 · Trưởng đơn vị duyệt      ✓ Đã duyệt              │
│  │  Trần Thị B  thay mặt  Nguyễn Văn F         15/09 14:30       │
│  │  Giữ 5 giờ 18 phút                                            │
│  │  💬 "Đồng ý, đã sắp xếp người thay trong thời gian nghỉ."     │
│  │                                                               │
│  ◉─ Bước 2/3 · Ban Giám Đốc duyệt        ⏳ Đang xử lý           │
│  │  Nguyễn Văn A · nhận 15/09 14:30 · đã giữ 2 ngày 1 giờ        │
│  │  🔴 Quá hạn 1 ngày                                            │
│  │  Phân công theo luật: Chia đều (2 ứng viên)                   │
│  │                                                               │
│  ○─ Bước 3/3 · Nhân sự lưu hồ sơ ★       Chờ tới lượt           │
│     Chưa phân công                                               │
└──────────────────────────────────────────────────────────────────┘
```

Trên điện thoại, khối hành động **neo cố định ở đáy màn hình** để người duyệt không phải cuộn tìm nút.

**d. Bảng trường dữ liệu**

*Phần đầu trang*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã đơn | Nhãn lớn đơn cách | 🔒 | Chuỗi | Định dạng `<MÃ_MẪU>-<yyyyMM>-<4 chữ số>` | — | `tickets.ticket_code` |
| Tên mẫu đơn và phiên bản | Nhãn | 🔒 | Chuỗi | **Hiển thị đúng phiên bản đơn neo vào**, ví dụ *v3* | — | `form_templates.form_name`, `version` qua `tickets.form_id` |
| Người gửi | Nhãn kèm ảnh nhỏ | 🔒 | Chuỗi | — | — | `users.full_name` qua `creator_user_id` |
| Đơn vị người gửi | Nhãn phụ | 🔒 | Chuỗi | — | — | `departments.dept_name` |
| Thời điểm gửi | Nhãn | 🔒 | Ngày giờ | — | — | `tickets.submitted_at` |
| Trạng thái đơn | Thẻ trạng thái | 🔒 | Liệt kê | 7 giá trị `TicketStatus` | — | `tickets.status` |
| Độ ưu tiên | Thẻ, chỉ hiện khi khác `NORMAL` | 🔒 | Liệt kê | 4 giá trị `Priority` | — | `tickets.priority` |
| Chỉ báo quá hạn | Thẻ cảnh báo | 🔒 | Chuỗi | Hiện khi `ticket_steps.due_date` của bước hiện tại đã qua | — | *(dẫn xuất)* |
| Vòng nộp | Nhãn phụ, chỉ hiện khi > 1 | 🔒 | Số | — | 1 | `tickets.submission_round` |
| Số lần đã hiệu chỉnh | Nhãn phụ, chỉ hiện khi > 0 | 🔒 | Số | Dạng *"Đã hiệu chỉnh N/3 lần"* | 0 | `tickets.revision_count` |

*Tab 1 — Nội dung đơn*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Các trường của đơn | Cặp nhãn–giá trị, **dựng động theo đúng phiên bản mẫu đơn của đơn này** | 🔒 | Tuỳ kiểu | **Luôn chỉ đọc trên màn hình này** — sửa đơn chỉ ở SCR-52 (nháp) hoặc SCR-55 (hiệu chỉnh), theo BR-65 | — | `ticket_field_values.field_value` nối `form_fields` |
| Giá trị đã đổi so vòng nộp trước | Đánh dấu bên cạnh giá trị | 🔒 | Chuỗi | Chỉ hiện khi `submission_round > 1`; rê chuột xem giá trị cũ | — | *(dẫn xuất)* |

*Tab 2 — Tiến độ xử lý*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Thứ tự bước | Nhãn dạng *Bước k/n* | 🔒 | Số | — | — | `ticket_steps.step_no` |
| Tên bước | Nhãn đậm | 🔒 | Chuỗi | **Sao chép tại thời điểm gửi** nên không đổi dù định nghĩa quy trình sau đó thay đổi | — | `ticket_steps.step_name` |
| Loại bước | Thẻ nhỏ | 🔒 | Liệt kê | `APPROVAL` hoặc `TASK` | — | `ticket_steps.step_type` |
| Trạng thái bước | Chỉ báo trên dòng thời gian | 🔒 | Liệt kê | 5 giá trị `TicketStepStatus`: `WAITING` ○ · `IN_PROGRESS` ◉ · `DONE` ● · `FORWARDED` ⤳ · `SKIPPED` ⊘ | — | `ticket_steps.status` |
| Người được giao | Nhãn kèm ảnh nhỏ | 🔒 | Chuỗi | Rỗng ở bước hàng đợi chung → *"Chưa có người nhận"*; ở bước chờ tới lượt → *"Chưa phân công"* | — | `users.full_name` qua `assignee_user_id` |
| Người được thay mặt | Nhãn dạng *"{A} thay mặt {B}"* | 🔒 | Chuỗi | **Bắt buộc hiển thị cả hai tên khi bước được xử lý theo uỷ quyền** (BR-57, FR-49 kịch bản 2, NT-17) | — | `users.full_name` qua `ticket_steps.delegated_from_user_id` |
| Luật chọn đã dùng | Nhãn phụ | 🔒 | Chuỗi | Phục vụ giải trình *"vì sao đơn về tay tôi"* | — | `ticket_steps.assigned_by_rule` |
| Nguồn tạo bước | Thẻ nhỏ | 🔒 | Liệt kê | `RULE` · `MANUAL_FORWARD` → *do chuyển tiếp* · `DELEGATION` → *do uỷ quyền* | — | `ticket_steps.created_from` |
| Thời điểm nhận | Nhãn | 🔒 | Ngày giờ | — | — | `ticket_steps.started_at` |
| Thời điểm hoàn tất | Nhãn | 🔒 | Ngày giờ | — | — | `ticket_steps.completed_at` |
| Thời gian giữ bước | Nhãn tính sẵn | 🔒 | Chuỗi | Bước đang xử lý → tính tới hiện tại; bước đã xong → `completed_at − started_at` (FR-49 kịch bản 1, NT-18) | — | *(dẫn xuất)* |
| Hạn xử lý của bước | Nhãn kèm màu | 🔒 | Ngày giờ | Rỗng → *"không đặt hạn"* | — | `ticket_steps.due_date` |
| Hành động và ý kiến | Dòng nhật ký dưới mỗi bước | 🔒 | Chuỗi | Mỗi bản ghi ghi: hành động · người thực hiện · người được thay mặt · thời điểm · ý kiến | — | `ticket_approval_logs` |
| Loại hành động | Thẻ nhỏ | 🔒 | Liệt kê | 10 giá trị `ApprovalAction` | — | `ticket_approval_logs.action` |
| Ý kiến | Nhãn trích dẫn | 🔒 | Chuỗi | **Bắt buộc có** với `REJECT`, `REQUEST_REVISION`, `FORWARD` (BR-55, BR-61) | — | `ticket_approval_logs.comment` |
| Bộ lọc vòng nộp | Danh sách chọn | ⬜ | Số | Chỉ hiện khi `submission_round > 1`; cho xem nhật ký của từng vòng riêng | Tất cả các vòng | `ticket_approval_logs.submission_round` |

*Tab 3 — Tệp đính kèm*

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tên tệp | Nhãn, nhấp để tải | 🔒 | Chuỗi | — | — | `ticket_attachments.file_name` |
| Thuộc trường | Nhãn phụ | 🔒 | Chuỗi | — | — | `form_fields.field_label` qua `ticket_attachments.field_id` |
| Kích thước | Nhãn phụ | 🔒 | Số | — | — | `ticket_attachments.file_size` |
| Người tải lên | Nhãn | 🔒 | Chuỗi | — | — | `users.full_name` qua `uploaded_by` |
| Thời điểm tải | Nhãn | 🔒 | Ngày giờ | — | — | `ticket_attachments.uploaded_at` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Duyệt / Hoàn tất** | `TICKET_APPROVE` (bước `APPROVAL`) hoặc `TICKET_PROCESS` (bước `TASK`) **và** là người được giao bước hiện tại | Mở **SCR-54-M1** | Xem SCR-54-M1 | Không được giao bước → nút không render; gọi thẳng → từ chối ở tầng máy chủ (FR-50 kịch bản 4, FR-28) |
| **Từ chối** | `TICKET_APPROVE` **và** là người được giao | Mở **SCR-54-M2** | Xem SCR-54-M2 | — |
| **Yêu cầu hiệu chỉnh** | `TICKET_APPROVE` **và** là người được giao **và** `revision_count < 3` | Mở **SCR-54-M3** | Xem SCR-54-M3 | Đã đủ 3 lần → nút vẫn hiện nhưng cảnh báo trước rằng đơn sẽ tự chuyển sang bị từ chối (BR-62) |
| **Chuyển tiếp / Trình cấp trên** | `TICKET_FORWARD` **và** là người được giao | Mở **SCR-54-M4** | Xem SCR-54-M4 | — |
| **Ghi đè người xử lý** | `TICKET_REASSIGN` **và** là trưởng đơn vị của người đang giữ bước | Mở **SCR-54-M5** | Xem SCR-54-M5 | — |
| **Thu hồi đơn** | Là người gửi **và** `status = PENDING` **và** **chưa bước nào được xử lý** | Mở **SCR-54-M6** | Xem SCR-54-M6 | Đã có bước được duyệt → nút không render, thay bằng nút *Đề nghị huỷ* (FR-47 kịch bản 2, BR-54) |
| **Đề nghị huỷ đơn** | `TICKET_CANCEL` **và** là người gửi **và** `status = PENDING` **và** đã có ít nhất một bước được xử lý | Mở **SCR-54-M7** | Xem SCR-54-M7 | — |
| **Xin chuyển việc được giao** | Là người được giao bước hiện tại | Mở **SCR-54-M8** | Xem SCR-54-M8 | — |
| **Sửa và gửi lại** | Là người gửi **và** `status = REVISION_REQUESTED` | Mở SCR-55 | Mở SCR-55 | — |
| **Nhận việc** | Bước hiện tại ở **hàng đợi chung** **và** người dùng thuộc nhóm ứng viên | Đặt `assignee_user_id` = người này, `status = IN_PROGRESS`, ghi `started_at` | Việc thuộc về người này; những người khác không còn thấy trong hàng đợi | Người khác đã nhận trước → **MSG-97** |
| **Tải tệp đính kèm** | Xem được đơn | Trả tệp về | Tải tệp về đúng nội dung | Đường dẫn tệp của tenant khác → từ chối truy cập (FR-57 kịch bản 3, NFR-10) |
| **Thêm tệp đính kèm** | Là người gửi **và** `status IN (DRAFT, REVISION_REQUESTED)` | Mở hộp chọn tệp | Tệp được đính kèm | Đơn đang chờ duyệt → nút không render |
| **In đơn** | Xem được đơn | Sinh bản in gồm nội dung đơn và toàn bộ dòng thời gian | Tải tệp PDF về | — |
| *(Nền)* **Một người quyết là đủ** | Khi bước có nhiều người cùng thẩm quyền | Dùng khoá lạc quan trên `tickets.version` | Người quyết trước thắng; **hai người còn lại không còn thấy việc này trong danh sách chờ** (BR-56, FR-50 kịch bản 3) | Người quyết sau → **MSG-96** kèm thông tin ai đã quyết và quyết gì |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương phần đầu trang và tab đang mở |
| Đang gửi một hành động | Khối hành động khoá lại; **chặn bấm hai lần** |
| Rỗng — đơn chưa có tệp đính kèm | Tab *Tệp đính kèm* hiện *"Đơn này không có tệp đính kèm."* |
| Rỗng — đơn ở trạng thái nháp | Chuyển thẳng sang SCR-52 vì đơn nháp chưa có gì để theo dõi |
| Đơn đã kết thúc | Khối hành động thay bằng dải kết luận: *"Đơn đã được duyệt ngày {ngày}. Tổng thời gian xử lý: {N} ngày."* hoặc *"Đơn bị từ chối bởi {tên} ngày {ngày}. Lý do: {lý do}."* |
| Bạn không giữ bước này | Khối hành động thay bằng dòng: *"Đơn đang chờ {tên người giữ} xử lý ở bước {tên bước}."* |
| Lỗi tải | **MSG-50** kèm nút *Thử lại* |
| Ngoài phạm vi xem | SCR-09 với **MSG-32** — dùng chung thông điệp với đơn không tồn tại |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | Không áp dụng — một đơn tối đa 7 bước theo BR-51, cộng thêm các bước do chuyển tiếp sinh ra |
| Sắp xếp | Dòng thời gian sắp cố định theo `step_no` tăng dần; nhật ký trong mỗi bước theo `action_date` tăng dần |
| Bộ lọc | Chỉ có bộ lọc theo **vòng nộp**, và chỉ hiện khi đơn đã qua ít nhất một lần hiệu chỉnh |
| Trên điện thoại | Ba tab giữ nguyên; khối hành động neo cố định ở đáy; dòng thời gian hiển thị một cột |

**h. Điều hướng**

| Chiều | Màn hình |
|---|---|
| **Đến từ** | SCR-53 · SCR-07 khi nhấp thông báo · SCR-29 · SCR-52 sau khi gửi · SCR-55 sau khi gửi lại · SCR-56 · SCR-58 sau khi nhận việc · ô tìm kiếm toàn cục trên SCR-08 |
| **Đi tới** | SCR-55 · SCR-52 · SCR-53 · 8 popup SCR-54-M1 → M8 |

---

#### SCR-54-M1 — Duyệt hoặc hoàn tất bước 📱

| | |
|---|---|
| **Mở từ** | SCR-54 · SCR-53 nút xử lý nhanh · **FR** FR-50, FR-51 · UC-F06 |
| **Điều kiện** | `TICKET_APPROVE` với bước `APPROVAL`, hoặc `TICKET_PROCESS` với bước `TASK`; **và** là người được giao bước hiện tại |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Tóm tắt đơn | Khối chỉ đọc | 🔒 | Hiện mã đơn, người gửi và **các trường quan trọng nhất** để người duyệt không phải mở lại tab nội dung | `tickets`, `ticket_field_values` |
| Ý kiến | Ô nhập nhiều dòng | ⬜ | ≤ 2000 ký tự. **Không bắt buộc** với hành động duyệt (khác với từ chối và yêu cầu hiệu chỉnh) | `ticket_approval_logs.comment` |
| Bước kế tiếp | Khối chỉ đọc | 🔒 | Cho biết trước: *"Sau khi duyệt, đơn chuyển sang bước {k+1} {tên bước} — {người dự kiến}"*, hoặc *"Đây là bước cuối cùng còn lại của đơn, duyệt xong đơn sẽ hoàn tất"* | *(dẫn xuất)* |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Xác nhận duyệt** | Đặt `ticket_steps.status = DONE`, ghi `completed_at`; ghi `ticket_approval_logs` hành động `APPROVE`; gọi xử lý chuyển bước (FR-51) | Bước chuyển *đã duyệt*; đơn sang bước kế và bước đó được phân công người xử lý; người gửi nhận **NOTI-02**; người nhận bước mới nhận **NOTI-01** và **MAIL-03**. Nếu sau khi đóng bước này **không còn bước nào chưa xử lý** → đơn chuyển `APPROVED`, ghi `completed_at`, người gửi nhận **NOTI-02** và **MAIL-04** (FR-51 kịch bản 2) | Người khác đã quyết trước → **MSG-96** (BR-56). Bước kế không giải được ứng viên → giao cho người dự phòng, hoặc giao cho Tenant Admin **kèm cảnh báo cấu hình** (**NOTI-12**) — đơn không bao giờ bị kẹt không chủ (BR-46, FR-46 kịch bản 4) |
| **Huỷ** | Đóng, không ghi gì | | |

---

#### SCR-54-M2 — Từ chối đơn 📱

| | |
|---|---|
| **Mở từ** | SCR-54 · **FR** FR-50, FR-51 · BR-55 |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Cảnh báo | Khối chỉ đọc | 🔒 | *"Từ chối sẽ **kết thúc đơn ngay**. Các bước còn lại sẽ không được kích hoạt. Nếu bạn chỉ cần người gửi bổ sung thông tin, hãy dùng **Yêu cầu hiệu chỉnh** thay vì từ chối."* | — |
| Lý do từ chối | Ô nhập nhiều dòng | ✅ | **Bắt buộc**, 5–2000 ký tự. Nút xác nhận vô hiệu hoá tới khi nhập đủ (BR-55, FR-50 kịch bản 2) | `ticket_approval_logs.comment` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Xác nhận từ chối** | Đặt `tickets.status = REJECTED`, ghi `completed_at`; ghi `ticket_approval_logs` hành động `REJECT` kèm lý do; **không kích hoạt bước nào sau đó** | Đơn kết thúc ở trạng thái *bị từ chối* (FR-51 kịch bản 3); người gửi nhận **NOTI-03** và **MAIL-05** kèm lý do | Bỏ trống lý do → nút bị chặn. Người khác đã quyết trước → **MSG-96** |
| **Chuyển sang yêu cầu hiệu chỉnh** | Đóng hộp này, mở SCR-54-M3 | | |

---

#### SCR-54-M3 — Yêu cầu hiệu chỉnh 📱

| | |
|---|---|
| **Mở từ** | SCR-54 · **FR** FR-50, FR-53 · BR-55, BR-62 |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Số lần còn lại | Khối cảnh báo | 🔒 | *"Đơn này đã được yêu cầu hiệu chỉnh {N}/3 lần."* Khi `revision_count = 3` → cảnh báo đỏ: *"Đây là lần thứ 4. Đơn sẽ **tự động chuyển sang bị từ chối** với lý do vượt số lần hiệu chỉnh cho phép."* (BR-62, FR-53 kịch bản 3) | `tickets.revision_count` |
| Nội dung cần sửa | Ô nhập nhiều dòng | ✅ | **Bắt buộc**, 5–2000 ký tự. Ô nhập mang gợi ý *"Nêu rõ cần sửa thông tin nào để người gửi biết chỉnh đúng chỗ"* — vì hệ thống **không tô sáng ô cần sửa**, người duyệt phải tự nói tên ô (BR-55, CH-18) | `ticket_approval_logs.comment` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Gửi yêu cầu hiệu chỉnh** | `revision_count < 3` → đặt `tickets.status = REVISION_REQUESTED`, tăng `revision_count`, **giữ nguyên bước hiện tại không đóng**; ghi `ticket_approval_logs` hành động `REQUEST_REVISION` | Đơn về người gửi; người gửi nhận **NOTI-04** và **MAIL-06**; **bước hiện tại không đóng** nên khi gửi lại đơn quay đúng về bước này (BR-63, FR-53 kịch bản 1) | Bỏ trống lý do → chặn |
| **Gửi yêu cầu lần thứ 4** | `revision_count = 3` → đặt `tickets.status = REJECTED`, ghi lý do *vượt số lần hiệu chỉnh cho phép* | Đơn kết thúc ở trạng thái bị từ chối (BR-62) | — |

---

#### SCR-54-M4 — Chuyển tiếp hoặc trình cấp trên 📱

| | |
|---|---|
| **Mở từ** | SCR-54 · **FR** FR-52 · UC-F07 · BR-59, BR-60, BR-61 |
| **Mục đích** | Khi người đang giữ đơn **không đủ thẩm quyền quyết định**, tạo thêm một bước mới giao cho người khác. Bước hiện tại chuyển sang trạng thái *đã chuyển tiếp*, không phải *đã duyệt* |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Kiểu chuyển | Nhóm nút chọn một | ✅ | *Trình cấp trên trong cây tổ chức* hoặc *Chuyển cho người khác* | — |
| Người nhận | Ô tìm người có gợi ý | ✅ | **Ba ràng buộc đồng thời**: (1) người này **chưa từng xử lý đơn này ở bước trước**, chống đùn đẩy vòng tròn (BR-59, FR-52 kịch bản 2, NT-16) · (2) phải là **cấp trên trong cây tổ chức** hoặc có **thứ bậc chức danh cao hơn hoặc bằng** người chuyển (BR-60, FR-52 kịch bản 3) · (3) đang `ACTIVE`, `deleted_at` rỗng. Danh sách gợi ý **chỉ hiện người thoả cả ba** | `ticket_steps.assignee_user_id` của bước mới |
| Lý do chuyển tiếp | Ô nhập nhiều dòng | ✅ | **Bắt buộc**, 5–2000 ký tự (BR-61, FR-52 kịch bản 4) | `ticket_approval_logs.comment` |
| Thời hạn cho bước mới | Ô nhập số kèm hậu tố *giờ* | ⬜ | 1 → 8760 | `ticket_steps.due_date` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Xác nhận chuyển tiếp** | Đặt bước hiện tại `status = FORWARDED`; **tạo một `ticket_steps` mới** với `created_from = MANUAL_FORWARD`, `workflow_step_id` rỗng, `created_by_user_id` = người chuyển; trỏ `tickets.current_step_id` sang bước mới; ghi `ticket_approval_logs` hành động `FORWARD` kèm lý do | Bước mới được tạo và giao cho người nhận; **dòng thời gian ghi rõ hành động chuyển tiếp và lý do** (FR-52 kịch bản 1); người nhận nhận **NOTI-01** | Người nhận đã từng xử lý đơn → **MSG-98** (BR-59). Người nhận thứ bậc thấp hơn và không phải cấp trên → **MSG-99** (BR-60). Bỏ trống lý do → chặn |

> **Bước do chuyển tiếp sinh ra được giữ lại khi tính lại các bước sau hiệu chỉnh** (mục 5.5) — vì đó là quyết định của con người, không phải kết quả của quy tắc.

---

#### SCR-54-M5 — Ghi đè người xử lý

| | |
|---|---|
| **Mở từ** | SCR-54 · **FR** FR-54 · UC-F09 · BR-66 |
| **Điều kiện** | `TICKET_REASSIGN` **và** người thực hiện là **trưởng đơn vị** của đơn vị chứa người đang giữ bước |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Người đang giữ | Nhãn | 🔒 | — | `users.full_name` qua `ticket_steps.assignee_user_id` |
| Người nhận mới | Ô tìm người có gợi ý | ✅ | **Chỉ chọn được người trong cùng đơn vị mà người thực hiện phụ trách** (BR-66, FR-54 kịch bản 2); đang `ACTIVE`; khác người đang giữ | `ticket_steps.assignee_user_id` |
| Số việc đang tồn của người nhận | Nhãn phụ trong gợi ý | 🔒 | Giúp trưởng đơn vị chọn người đang rảnh | Đếm `ticket_steps` *(dẫn xuất)* |
| Lý do | Ô nhập nhiều dòng | ✅ | 5–2000 ký tự | `ticket_approval_logs.comment` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Xác nhận ghi đè** | Cập nhật `ticket_steps.assignee_user_id`; ghi `ticket_approval_logs` hành động `REASSIGN` kèm người cũ, người mới và lý do | Người nhận mới thấy việc trong danh sách chờ; **dòng thời gian ghi nhận hành động ghi đè và người thực hiện** (FR-54 kịch bản 1); người nhận nhận **NOTI-01**; người bị ghi đè nhận thông báo | Người nhận không thuộc đơn vị mình phụ trách → **MSG-100** (BR-66) |

---

#### SCR-54-M6 — Thu hồi đơn 📱

| | |
|---|---|
| **Mở từ** | SCR-54, SCR-53 · **FR** FR-47 · UC-F03 · BR-54 |
| **Điều kiện hiển thị** | Là người gửi · `status = PENDING` · **chưa bước nào được xử lý** — mọi `ticket_steps` còn ở `WAITING` hoặc `IN_PROGRESS`, chưa có bản ghi `APPROVE`/`REJECT`/`REQUEST_REVISION` nào |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Nội dung | Khối chỉ đọc | 🔒 | *"Thu hồi đơn **{mã đơn}**? Đơn sẽ chuyển sang trạng thái **đã thu hồi**, giữ nguyên mã đơn, và bạn vẫn sửa, gửi lại được. **{tên người đang giữ}** sẽ không còn thấy đơn này trong danh sách chờ xử lý."* | — |
| Lý do | Ô nhập nhiều dòng | ⬜ | ≤ 500 ký tự | `ticket_approval_logs.comment` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Xác nhận thu hồi** | Xoá các `ticket_steps` chưa xử lý; đặt `tickets.status = RECALLED`; giữ `ticket_code` đã sinh; ghi `ticket_approval_logs` hành động `RECALL` | Đơn chuyển sang trạng thái **đã thu hồi**; **người được giao không còn thấy trong danh sách chờ** (FR-47 kịch bản 1) | Bước 1 đã được duyệt → **MSG-101**: *"Đơn đã được xử lý nên không thu hồi được. Bạn có thể gửi **đề nghị huỷ** để người đang giữ đơn quyết định."* kèm nút mở SCR-54-M7 (FR-47 kịch bản 2, BR-54) |

> **Trạng thái `RECALLED`** *(CH-17)*. Đơn ở trạng thái này người gửi **vẫn sửa và gửi lại được** như đơn nháp, nhưng lọc riêng được ở SCR-53 và đếm riêng được ở báo cáo SCR-59 — thứ mà phương án dùng lại `DRAFT` không làm được.

---

#### SCR-54-M7 — Đề nghị huỷ đơn 📱

| | |
|---|---|
| **Mở từ** | SCR-54 · SCR-54-M6 khi không thu hồi được · **FR** FR-58 · BR-54 · quyền `TICKET_CANCEL` (CH-05) |
| **Điều kiện hiển thị** | Là người gửi · `status = PENDING` · **đã có ít nhất một bước được xử lý** |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Nội dung | Khối chỉ đọc | 🔒 | *"Đơn đã qua {N} bước nên không thu hồi được. Bạn gửi **đề nghị huỷ** để **{tên người đang giữ đơn}** quyết định. Trong lúc chờ, đơn vẫn chạy bình thường."* | — |
| Lý do đề nghị huỷ | Ô nhập nhiều dòng | ✅ | **Bắt buộc**, 5–2000 ký tự | `ticket_cancel_requests.reason` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Gửi đề nghị huỷ** | Ghi một dòng `ticket_cancel_requests` trạng thái `PENDING` gắn với đơn; ghi `ticket_approval_logs` hành động `CANCEL_REQUEST` | **Người đang giữ đơn nhận NOTI-10** (FR-58 kịch bản 1) và thấy đề nghị ở SCR-56 | Đã có một đề nghị huỷ đang chờ → **MSG-102**; đơn hoá ra chưa bước nào được xử lý → **MSG-114** gợi ý thu hồi; đơn vừa đổi trạng thái → **MSG-34** |

> Bảng `ticket_cancel_requests` (`06` §3.3.26). Trong lúc chờ, **trạng thái đơn vẫn là `PENDING`** — không thêm giá trị *đang chờ quyết định huỷ* vào `TicketStatus`, vì đơn vẫn chạy bình thường như câu nội dung ở trên đã hứa. Mỗi đơn chỉ có tối đa một đề nghị huỷ đang chờ, ràng buộc ngay ở cơ sở dữ liệu.

---

#### SCR-54-M8 — Xin chuyển việc được giao 📱

| | |
|---|---|
| **Mở từ** | SCR-54 · **FR** FR-55 · UC-F10 |
| **Điều kiện hiển thị** | Là người được giao bước hiện tại |

| Trường | Control | Bắt buộc | Validation | Nguồn |
|---|---|:---:|---|---|
| Nội dung | Khối chỉ đọc | 🔒 | *"Gửi đề nghị chuyển việc này cho người khác. **{tên trưởng đơn vị}** sẽ quyết định chấp thuận hay không. Trong lúc chờ, việc vẫn thuộc về bạn."* | — |
| Người đề xuất nhận | Ô tìm người có gợi ý | ⬜ | Người trong cùng đơn vị; đang `ACTIVE`; khác chính mình. Bỏ trống nghĩa là để trưởng đơn vị tự chọn | `ticket_transfer_requests.proposed_user_id` |
| Lý do | Ô nhập nhiều dòng | ✅ | **Bắt buộc**, 5–2000 ký tự | `ticket_transfer_requests.reason` |

| Hành động | Xử lý | Thành công | Thất bại |
|---|---|---|---|
| **Gửi đề nghị** | Ghi một dòng `ticket_transfer_requests` trạng thái `PENDING` gắn với bước, người đề nghị, người đề xuất nhận và lý do; ghi `ticket_approval_logs` hành động `TRANSFER_REQUEST` | **Trưởng đơn vị nhận NOTI-09** (FR-55 kịch bản 1) và thấy ở SCR-56 | Bước đã có đề nghị chuyển việc đang chờ → **MSG-115**. Đơn vị chưa gán trưởng → **MSG-103**: *"Đơn vị của bạn chưa có trưởng đơn vị nên chưa ai quyết định được đề nghị này. Vui lòng liên hệ quản trị viên doanh nghiệp."* |

> Bảng `ticket_transfer_requests` (`06` §3.3.25) lưu đủ bước liên quan · người đề nghị · người đề xuất nhận · lý do · người quyết định · người nhận thực tế · kết quả · lý do từ chối · thời điểm. Mỗi bước chỉ có tối đa một đề nghị đang chờ, ràng buộc ngay ở cơ sở dữ liệu.

---

### SCR-55 — Hiệu chỉnh và gửi lại 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-55 · **Role** Người dùng nội bộ · **Quyền** Là người gửi đơn · **FR / UC** FR-53 · UC-F08 |
| **Mục đích** | Người gửi sửa đơn bị yêu cầu hiệu chỉnh rồi gửi lại. Ba quy tắc chi phối: đơn quay lại **đúng bước đã yêu cầu**, không quay về bước 1 (BR-63) · các bước đã duyệt **giữ nguyên kết quả** · nếu dữ liệu sửa làm đổi kết quả điều kiện thì Hệ thống **tính lại các bước chưa xử lý** (BR-64) |

**b. Điều kiện truy cập**

1. Đã đăng nhập; là `tickets.creator_user_id`.
2. `tickets.status = REVISION_REQUESTED`. Trạng thái khác → chuyển SCR-54 ở chế độ chỉ đọc (BR-65, FR-53 kịch bản 4).
3. `revision_count ≤ 3`.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ ← TAMUNG-202609-0012 · Hiệu chỉnh và gửi lại                     │
├──────────────────────────────────────────────────────────────────┤
│ ↺ YÊU CẦU HIỆU CHỈNH — lần 1/3 · còn 2 lần                       │
│   Trần Thị B · Bước 1 Trưởng đơn vị duyệt · 16/09 10:24          │
│   💬 "Thiếu hoá đơn gốc. Số tiền tạm ứng cũng cần ghi rõ          │
│      mục đích sử dụng."                                          │
│   Cần sửa: Tệp đính kèm · Lý do tạm ứng                          │
├──────────────────────────────────────────────────────────────────┤
│  Số tiền tạm ứng *                                               │
│  [5.000.000_]                                                    │
│                                                                  │
│  Lý do tạm ứng *                            ⚠ cần sửa            │
│  [Công tác Đà Nẵng_______________________]                       │
│                                                                  │
│  Tệp đính kèm *                             ⚠ cần sửa            │
│  [📎 Chọn tệp]  pdf · tối đa 5 MB                                │
│                                                                  │
├──────────────────────────────────────────────────────────────────┤
│ ⚠ ĐƯỜNG ĐI CỦA ĐƠN SẼ THAY ĐỔI                                  │
│   Bạn đổi số tiền từ 3.000.000 lên 5.000.000.                    │
│   Đơn sẽ có thêm bước: ③ Kế toán trưởng duyệt                   │
│   Bước ① Trưởng đơn vị duyệt đã duyệt — giữ nguyên kết quả.      │
├──────────────────────────────────────────────────────────────────┤
│ [Huỷ đơn]                  [Huỷ]  [Lưu nháp]  [Gửi lại]          │
└──────────────────────────────────────────────────────────────────┘
```

Hai khối đặc thù của màn hình này: **lý do yêu cầu hiệu chỉnh luôn hiện ở đầu** (người gửi không phải nhớ), và **cảnh báo đường đi sẽ thay đổi** cập nhật ngay khi người gửi sửa giá trị làm đổi kết quả điều kiện.

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã đơn | Nhãn | 🔒 | Chuỗi | — | — | `tickets.ticket_code` |
| Số lần hiệu chỉnh và số lần còn lại | Khối cảnh báo | 🔒 | Chuỗi | Dạng *"lần {N}/3 · còn {3−N} lần"* (BR-62) | — | `tickets.revision_count` |
| Người yêu cầu | Nhãn | 🔒 | Chuỗi | — | — | `users.full_name` qua `ticket_approval_logs.actor_user_id` |
| Bước đã yêu cầu | Nhãn | 🔒 | Chuỗi | — | — | `ticket_steps.step_name` |
| Thời điểm yêu cầu | Nhãn | 🔒 | Ngày giờ | — | — | `ticket_approval_logs.action_date` |
| Nội dung cần sửa | Nhãn trích dẫn nổi bật | 🔒 | Chuỗi | **Luôn hiển thị đầy đủ, không cắt** | — | `ticket_approval_logs.comment` bản ghi `REQUEST_REVISION` mới nhất |
| Các trường của đơn | **Dựng động theo đúng phiên bản mẫu đơn của đơn này**, ở chế độ sửa | Tuỳ cấu hình | Tuỳ kiểu | **Áp đủ ràng buộc như khi gửi lần đầu**, gồm cả thông báo lỗi tuỳ biến | Giá trị hiện tại | `ticket_field_values.field_value` |
| Giá trị cũ | Chú giải khi rê chuột trên trường đã sửa | 🔒 | Chuỗi | Chỉ hiện với trường có giá trị khác lần nộp trước | — | *(dẫn xuất)* |
| Tệp đính kèm | Danh sách kèm nút thêm và xoá | ⬜ | Tệp | **Ở trạng thái hiệu chỉnh, người gửi được thêm và xoá tệp** — khác với trạng thái chờ duyệt | Tệp hiện có | `ticket_attachments` |
| Cảnh báo đường đi thay đổi | Khối chỉ đọc | 🔒 | Chuỗi | Hiện khi giá trị vừa sửa làm đổi kết quả của ít nhất một điều kiện bước chưa xử lý; nêu rõ **bước sẽ thêm** và **bước sẽ bỏ** | — | *(dẫn xuất — chạy lại đánh giá điều kiện ở mục 5.5)* |
| Bước đã xử lý giữ nguyên | Khối chỉ đọc | 🔒 | Danh sách | Liệt kê các bước `DONE` và `FORWARDED` kèm khẳng định *giữ nguyên kết quả* | — | `ticket_steps` *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Sửa một trường có điều kiện tham chiếu** | Luôn | Chạy lại đánh giá điều kiện cho các bước **chưa xử lý** | Khối cảnh báo đường đi cập nhật ngay | — |
| **Lưu nháp** | Luôn | Ghi `ticket_field_values`, **giữ nguyên** `tickets.status = REVISION_REQUESTED` | **MSG-07**; quay lại sửa tiếp được | — |
| **Gửi lại** | Luôn | 1. Kiểm **toàn bộ** ràng buộc · 2. **Giữ nguyên** các bước `DONE` và `FORWARDED` · 3. Xoá các bước `WAITING` sinh từ quy tắc, **giữ lại bước do chuyển tiếp thủ công** · 4. Sinh lại các bước sau bước hiện tại theo dữ liệu mới · 5. Tăng `submission_round` · 6. Đặt `tickets.status = PENDING`; **`current_step_id` KHÔNG đổi** | Đơn quay về **đúng bước đã yêu cầu hiệu chỉnh**, không quay về bước 1 (BR-63, FR-53 kịch bản 1, NT-15). Kết quả duyệt của các bước trước **giữ nguyên**. Nếu dữ liệu mới làm thoả thêm điều kiện thì **bổ sung bước tương ứng** (BR-64, FR-53 kịch bản 2). Người đã yêu cầu hiệu chỉnh nhận **NOTI-01** | Thiếu trường bắt buộc hoặc sai ràng buộc → chặn, chỉ rõ từng trường, cuộn tới trường lỗi đầu tiên |
| **Xem lại lịch sử đơn** | Luôn | Mở SCR-54 tab *Tiến độ xử lý* | Mở SCR-54 | — |
| **Huỷ** | Luôn | Đóng biểu mẫu, đơn giữ nguyên. Có thay đổi chưa lưu → **MSG-70** | Về SCR-53 hoặc SCR-54 | — |
| **Huỷ đơn** | Luôn — người gửi, `status = REVISION_REQUESTED` | Hộp xác nhận **MSG-117**. Đặt `tickets.status = CANCELLED`, ghi `completed_at`; các `ticket_steps` chưa xử lý → `SKIPPED`; ghi `ticket_approval_logs` hành động `CANCEL`; gửi **NOTI-13** cho người đã yêu cầu hiệu chỉnh (UC-F08 A2) | **MSG-01**; về SCR-54 ở chế độ chỉ đọc, đơn ở trạng thái *đã huỷ* | Đơn không còn chờ hiệu chỉnh → **MSG-104** |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương khối lý do và biểu mẫu |
| Đang gửi lại | Nút khoá, chặn bấm hai lần |
| Đây là lần hiệu chỉnh thứ 3 | Khối cảnh báo màu nổi bật: *"Đây là lần hiệu chỉnh cuối cùng. Nếu đơn bị yêu cầu hiệu chỉnh thêm một lần nữa, đơn sẽ tự động chuyển sang bị từ chối."* (BR-62) |
| Đơn không còn ở trạng thái hiệu chỉnh | Chuyển SCR-54 kèm **MSG-104**: *"Đơn này không còn ở trạng thái cần hiệu chỉnh."* Xảy ra khi người duyệt đổi ý hoặc đơn bị huỷ trong lúc người gửi đang sửa |
| Lỗi tải | **MSG-50** |
| Không phải người gửi | SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng** — Đến từ SCR-53, SCR-54, SCR-07. Đi tới SCR-54 sau khi gửi lại, SCR-53 khi huỷ.

---

### SCR-56 — Đề nghị chờ tôi quyết định 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-56 · **Role** Người dùng nội bộ · **Quyền** `TICKET_REASSIGN` cho đề nghị chuyển việc, `TICKET_CANCEL` cho đề nghị huỷ đơn · **FR / UC** FR-55, FR-58 · UC-F10, UC-F03 mở rộng |
| **Mục đích** | Gom **hai loại đề nghị cần một người quyết định** vào một nơi, thay vì để chúng lạc trong danh sách thông báo: *đề nghị chuyển việc* (nhân viên xin chuyển việc được giao, trưởng đơn vị quyết) và *đề nghị huỷ đơn* (người gửi xin huỷ, người đang giữ đơn quyết) |

**b. Điều kiện truy cập**

1. Đã đăng nhập.
2. Có `TICKET_REASSIGN` hoặc `TICKET_CANCEL`. Chỉ có một trong hai → chỉ thấy tab tương ứng.
3. **Chỉ thấy đề nghị mà mình là người có thẩm quyền quyết định**: là trưởng đơn vị của người đề nghị (chuyển việc), hoặc là người đang giữ đơn (huỷ đơn).

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Đề nghị chờ tôi quyết định                                       │
├──────────────────────────────────────────────────────────────────┤
│ [Chờ quyết định (3)]  [Đã quyết định]                            │
├──────────────────────────────────────────────────────────────────┤
│ 🔄 XIN CHUYỂN VIỆC                            gửi 2 giờ trước    │
│    Lê Văn C xin chuyển việc NGHIPHEP-202609-0038                 │
│    Bước: Bước 2 Kiểm tra hồ sơ                                   │
│    Đề xuất giao cho: Phạm Thị D (đang giữ 2 việc)                │
│    💬 "Em đang xử lý 5 đơn gấp, không kịp hạn 16h hôm nay."      │
│                          [✓ Chấp thuận]  [✕ Từ chối]            │
│                                                                  │
│ 🚫 ĐỀ NGHỊ HUỶ ĐƠN                            gửi hôm qua        │
│    Lê Thị Linh đề nghị huỷ TAMUNG-202609-0015                    │
│    Đơn đã qua 1 bước · bạn đang giữ bước 2                       │
│    💬 "Chuyến công tác đã bị huỷ nên không cần tạm ứng nữa."     │
│                          [✓ Chấp thuận]  [✕ Từ chối]            │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tab đang chọn | Dải tab kèm số đếm | ✅ | Liệt kê | *Chờ quyết định* · *Đã quyết định* | *Chờ quyết định* | — |
| Loại đề nghị | Biểu tượng kèm nhãn | 🔒 | Liệt kê | *Xin chuyển việc* hoặc *Đề nghị huỷ đơn* | — | *(dẫn xuất — dòng thuộc `ticket_transfer_requests` hay `ticket_cancel_requests`)* |
| Người đề nghị | Nhãn kèm ảnh nhỏ | 🔒 | Chuỗi | — | — | `users.full_name` |
| Đơn liên quan | Nhãn mã đơn, nhấp được | 🔒 | Chuỗi | — | — | `tickets.ticket_code` |
| Bước liên quan | Nhãn | 🔒 | Chuỗi | Chỉ với đề nghị chuyển việc | — | `ticket_steps.step_name` |
| Người đề xuất nhận | Nhãn kèm số việc đang tồn | 🔒 | Chuỗi | Chỉ với đề nghị chuyển việc; rỗng → *"Để bạn chọn"* | — | `users.full_name` qua `ticket_transfer_requests.proposed_user_id` |
| Số bước đã qua | Nhãn phụ | 🔒 | Số | Chỉ với đề nghị huỷ đơn | — | Đếm `ticket_steps` có `status = DONE` *(dẫn xuất)* |
| Lý do đề nghị | Nhãn trích dẫn | 🔒 | Chuỗi | **Luôn hiển thị đầy đủ** | — | `reason` của bảng đề nghị tương ứng |
| Thời điểm gửi đề nghị | Nhãn | 🔒 | Ngày giờ | Dạng tương đối dưới 7 ngày | — | `created_at` của bảng đề nghị tương ứng |
| Trạng thái đề nghị | Thẻ trạng thái | 🔒 | Liệt kê | *Chờ quyết định* · *Đã chấp thuận* · *Đã từ chối* | Chờ quyết định | `status` của bảng đề nghị: `PENDING` · `APPROVED` · `REJECTED` *(giá trị thứ tư `CANCELLED` — đề nghị tự đóng vì bước đã xong hoặc đơn đã kết thúc trước khi được quyết — không hiện ở màn hình này)* |
| Người quyết định và lý do | Nhãn, chỉ ở tab *Đã quyết định* | 🔒 | Chuỗi | — | — | `users.full_name` qua `decided_by_user_id`; `decision_note` |

> Màn hình dựa trên hai bảng `ticket_transfer_requests` (`06` §3.3.25) và `ticket_cancel_requests` (`06` §3.3.26). Hai bảng dùng chung bốn trạng thái `RequestStatus` (§9.1).

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Chấp thuận** | Là người có thẩm quyền quyết định đề nghị đó | Mở **SCR-56-M1** | Xem SCR-56-M1 | Đề nghị đã được quyết bởi người khác → **MSG-105** |
| **Từ chối** | Như trên | Mở **SCR-56-M2** | Xem SCR-56-M2 | Như trên |
| **Nhấp mã đơn** | Xem được đơn | Mở SCR-54 | Mở SCR-54 | — |
| **Chuyển tab** | Luôn | Đổi bộ lọc trạng thái đề nghị | Danh sách và số đếm cập nhật | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương 3 thẻ |
| Rỗng — tab *Chờ quyết định* | ✅ *"Không có đề nghị nào chờ bạn quyết định."* |
| Rỗng — tab *Đã quyết định* | *"Bạn chưa quyết định đề nghị nào."* |
| Lỗi tải | **MSG-50** |
| Không có quyền nào trong hai quyền | SCR-09 với **MSG-30**; mục menu cũng không render trên SCR-08 |

**g. Phân trang, sắp xếp, tìm kiếm** — 20 dòng mỗi trang. Sắp xếp cố định theo thời điểm gửi đề nghị tăng dần ở tab *Chờ quyết định* (đề nghị chờ lâu nhất lên đầu), và giảm dần ở tab *Đã quyết định*. Không có ô tìm kiếm.

**h. Điều hướng** — Đến từ SCR-08, SCR-29, SCR-07. Đi tới SCR-54, SCR-56-M1, SCR-56-M2.

---

#### SCR-56-M1 — Chấp thuận đề nghị

| | |
|---|---|
| **Mở từ** | SCR-56 · **FR** FR-55, FR-58 |

| Biến thể | Trường | Xử lý | Kết quả |
|---|---|---|---|
| **Chấp thuận chuyển việc** | *Người nhận* — bắt buộc; điền sẵn người được đề xuất, đổi được; **chỉ chọn trong đơn vị mình phụ trách** (BR-66). *Ghi chú* — tuỳ chọn, ≤ 500 ký tự | Trong **một giao dịch**: cập nhật `ticket_steps.assignee_user_id`; đề nghị sang `APPROVED`, ghi người nhận thực tế vào `assigned_user_id`; ghi `ticket_approval_logs` hành động `REASSIGN` | **Việc chuyển sang người mới** (FR-55 kịch bản 2); người nhận mới nhận **NOTI-01**; người đề nghị nhận **NOTI-11** |
| **Chấp thuận huỷ đơn** | Khối cảnh báo: *"Chấp thuận huỷ đơn **{mã đơn}**? Đơn sẽ kết thúc ngay, **{N} bước còn lại sẽ không được kích hoạt**. Thao tác này không hoàn tác được."* *Ghi chú* — tuỳ chọn | Trong **một giao dịch**: đặt `tickets.status = CANCELLED`, ghi `completed_at`; các bước còn lại chuyển `SKIPPED`; đề nghị sang `APPROVED`; ghi `ticket_approval_logs` hành động `CANCEL` | **Đơn chuyển trạng thái đã huỷ, các bước còn lại không kích hoạt, dòng thời gian ghi đủ đề nghị và quyết định** (FR-58 kịch bản 2); người gửi nhận **NOTI-11** |

---

#### SCR-56-M2 — Từ chối đề nghị kèm lý do

| | |
|---|---|
| **Mở từ** | SCR-56 · **FR** FR-55, FR-58 |
| **Trường** | *Lý do từ chối* — **bắt buộc**, 5–2000 ký tự |
| **Xử lý** | Đề nghị sang `REJECTED`, lưu lý do vào `decision_note`; ghi `ticket_approval_logs` hành động `REQUEST_DECLINED` |
| **Kết quả** | Đề nghị chuyển việc: **việc vẫn thuộc người cũ**, người đề nghị nhận **NOTI-11** kèm lý do (FR-55 kịch bản 2). Đề nghị huỷ đơn: **đơn chạy tiếp bình thường**, người gửi nhận **NOTI-11** kèm lý do (FR-58 kịch bản 3, BR-54) |

---

### SCR-57 — Uỷ quyền phê duyệt

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-57 · **Role** Người dùng nội bộ · **Quyền** `DELEGATION_MANAGE` · **FR / UC** FR-56 · UC-F11 |
| **Mục đích** | Khai khoảng thời gian đi vắng và người thay thế. Trong khoảng đó, **mọi bước lẽ ra giao cho người uỷ quyền sẽ chuyển sang người được uỷ quyền**, và nhật ký ghi **cả hai tên** (BR-57). Đây là nhu cầu trực tiếp của persona P-02 — đi công tác thường xuyên mà đơn không được kẹt |

**b. Điều kiện truy cập** — Đã đăng nhập; có `DELEGATION_MANAGE`. Chỉ xem và sửa được uỷ quyền **do chính mình khai**.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Uỷ quyền phê duyệt                          [+ Khai uỷ quyền]    │
├──────────────────────────────────────────────────────────────────┤
│ TÔI UỶ QUYỀN CHO NGƯỜI KHÁC                                      │
│ ● 20/09/2026 – 25/09/2026    → Phạm Văn D     Đang hiệu lực      │
│   "Công tác Hà Nội"                            [Huỷ sớm] [Sửa]  │
│ ○ 01/10/2026 – 05/10/2026    → Phạm Văn D     Sắp tới            │
│   "Nghỉ phép năm"                              [Huỷ] [Sửa] [🗑]  │
│ ⊘ 10/08/2026 – 15/08/2026    → Trần Thị B     Đã kết thúc        │
│                                                                  │
├──────────────────────────────────────────────────────────────────┤
│ NGƯỜI KHÁC UỶ QUYỀN CHO TÔI                                      │
│ ● 18/09/2026 – 22/09/2026    ← Nguyễn Văn A   Đang hiệu lực      │
│   Bạn đang thay mặt Nguyễn Văn A duyệt đơn.                      │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Người uỷ quyền | Nhãn | 🔒 | Chuỗi | **Luôn là người đang đăng nhập** — không khai hộ người khác | Người đang đăng nhập | `approval_delegations.from_user_id` |
| Người được uỷ quyền | Ô tìm người có gợi ý | ✅ | Tham chiếu | Đang `ACTIVE`, `deleted_at` rỗng; **phải khác người uỷ quyền**; **không được tạo vòng uỷ quyền** — người này không được đang uỷ quyền ngược lại cho mình trong khoảng trùng (BR-67, FR-56 kịch bản 3) | Rỗng | `approval_delegations.to_user_id` |
| Từ ngày | Chọn ngày | ✅ | Ngày | Không sớm hơn hôm nay khi tạo mới; **không chồng lấn** với uỷ quyền khác còn hiệu lực của chính mình | Hôm nay | `approval_delegations.from_date` |
| Đến ngày | Chọn ngày | ✅ | Ngày | **Phải lớn hơn hoặc bằng Từ ngày**; khoảng tối đa 365 ngày | Hôm nay + 7 | `approval_delegations.to_date` |
| Lý do vắng mặt | Ô nhập | ⬜ | Chuỗi | ≤ 500 ký tự | Rỗng | `approval_delegations.reason` |
| Đang bật | Chỉ báo | 🔒 | Luận lý | Tắt nghĩa là đã huỷ sớm | `true` | `approval_delegations.is_active` |
| Trạng thái hiệu lực | Thẻ trạng thái | 🔒 | Liệt kê | *Đang hiệu lực* (hôm nay trong khoảng và `is_active`) · *Sắp tới* · *Đã kết thúc* · *Đã huỷ* | — | *(dẫn xuất)* |
| Số bước đã chuyển theo uỷ quyền | Nhãn phụ | 🔒 | Số | — | — | Đếm `ticket_steps` có `delegated_from_user_id` = mình *(dẫn xuất)* |
| Thời điểm thiết lập | Cột ẩn, bật được | 🔒 | Ngày giờ | — | — | `approval_delegations.created_at` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Khai uỷ quyền** | `DELEGATION_MANAGE` | Kiểm bốn ràng buộc: khác người, ngày hợp lệ, không chồng lấn, không tạo vòng | **MSG-01**; trong khoảng đó, bước lẽ ra giao cho mình **được giao cho người thay** và nhật ký ghi **cả hai tên** (FR-56 kịch bản 1, BR-57, NT-17); người được uỷ quyền nhận **NOTI-05** | Chọn chính mình → **MSG-106**. Ngày kết thúc trước ngày bắt đầu → **MSG-107**. Chồng lấn uỷ quyền khác → **MSG-108** kèm khoảng đang chồng. Tạo vòng uỷ quyền → **MSG-109** (BR-67, FR-56 kịch bản 3) |
| **Sửa** | Uỷ quyền *Sắp tới* hoặc *Đang hiệu lực* | Mở biểu mẫu sửa | **MSG-01**. **Các bước đã giao theo uỷ quyền trước đó không bị đảo ngược** — uỷ quyền chỉ áp cho bước được giao mới (mục 5.4) | — |
| **Huỷ sớm** | Uỷ quyền *Đang hiệu lực* | Hỏi xác nhận; đặt `is_active = false` | Từ thời điểm đó, bước mới được giao lại cho người uỷ quyền | — |
| **Xoá** | Uỷ quyền *Sắp tới* chưa phát sinh bước nào | Hỏi xác nhận rồi xoá | **MSG-03** | Đã phát sinh bước → nút không render, chỉ có *Huỷ sớm* |
| **Nhấp số bước đã chuyển** | Luôn | Mở SCR-53 đã lọc các đơn có bước chuyển theo uỷ quyền này | Mở SCR-53 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương hai khối |
| Rỗng — chưa khai uỷ quyền nào | *"Bạn chưa khai uỷ quyền nào. Khi bạn đi vắng, khai uỷ quyền để đơn không bị kẹt chờ bạn duyệt."* kèm nút **Khai uỷ quyền** |
| Rỗng — không ai uỷ quyền cho mình | Khối *Người khác uỷ quyền cho tôi* ẩn hoàn toàn, không hiện khối rỗng |
| Đang thay mặt người khác | Dải thông báo nổi bật trên **mọi màn hình** qua SCR-08: *"Bạn đang thay mặt {tên} duyệt đơn tới hết ngày {ngày}."* |
| Người được uỷ quyền bị khoá tài khoản | Uỷ quyền hiển thị cảnh báo: *"{tên} đang bị khoá tài khoản. Bước sẽ được giao lại cho bạn."* (mục 5.4) |
| Lỗi tải | **MSG-50** |
| Không có `DELEGATION_MANAGE` | SCR-09 với **MSG-30**; mục menu không render |

**g. Phân trang, sắp xếp, tìm kiếm** — không phân trang. Sắp xếp: *Đang hiệu lực* lên đầu, rồi *Sắp tới* theo ngày bắt đầu tăng dần, cuối cùng là *Đã kết thúc* theo ngày kết thúc giảm dần.

**h. Điều hướng** — Đến từ SCR-08, SCR-29. Đi tới SCR-53.

---

### SCR-58 — Hàng đợi việc chung 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-58 · **Role** Người dùng nội bộ · **Quyền** `TICKET_PROCESS` **và** thuộc nhóm ứng viên của bước · **FR / UC** FR-39 chiều 2, FR-46 · UC-E04, UC-F02 |
| **Mục đích** | Hiện thực hoá **luật chọn *hàng đợi chung*** (FR-39 chiều 2): bước không giao cho ai cụ thể, `ticket_steps.assignee_user_id` để rỗng, ai trong nhóm ứng viên cũng tự nhận được. Phù hợp với đội hỗ trợ tự chủ |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `TICKET_PROCESS`.
2. **Chỉ thấy việc mà mình thuộc nhóm ứng viên của bước đó.** Không thuộc nhóm nào → xem mục f.
3. Mục menu chỉ render khi tenant có ít nhất một bước dùng luật hàng đợi chung.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Hàng đợi việc chung                            4 việc chưa nhận  │
│ ℹ Đây là các việc chưa có người nhận. Bạn nhận việc nào thì       │
│   việc đó thuộc về bạn và biến khỏi hàng đợi của người khác.      │
├──────────────────────────────────────────────────────────────────┤
│ [Bộ phận ▾] [Loại đơn ▾] [☐ Chỉ hiện sắp quá hạn]               │
├──────────────────────────────────────────────────────────────────┤
│ 🔴 HOTRO-202609-0088          Quá hạn 4 giờ    BP Hỗ trợ CNTT   │
│    Yêu cầu hỗ trợ kỹ thuật · Trần Văn E · 16/09 08:00            │
│    "Máy in phòng Kinh doanh không in được"                       │
│    Nhóm ứng viên: 4 người              [✓ Nhận việc này]         │
│                                                                  │
│ ⏰ HOTRO-202609-0091          Còn 2 giờ        BP Hỗ trợ CNTT   │
│    Yêu cầu cấp thiết bị · Lê Thị Linh · 17/09 09:30              │
│    Nhóm ứng viên: 4 người              [✓ Nhận việc này]         │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Mã đơn | Nhãn đơn cách, nhấp được | 🔒 | Chuỗi | — | — | `tickets.ticket_code` |
| Tên mẫu đơn | Nhãn | 🔒 | Chuỗi | — | — | `form_templates.form_name` |
| Người gửi | Nhãn | 🔒 | Chuỗi | — | — | `users.full_name` qua `creator_user_id` |
| Thời điểm bước vào hàng đợi | Nhãn | 🔒 | Ngày giờ | — | — | `ticket_steps.started_at` |
| Tên bước | Nhãn | 🔒 | Chuỗi | — | — | `ticket_steps.step_name` |
| Bộ phận phụ trách | Thẻ | 🔒 | Chuỗi | — | — | `departments.dept_name` qua `workflow_steps.handling_department_id` |
| Tóm tắt nội dung đơn | Nhãn trích dẫn, một dòng | 🔒 | Chuỗi | Lấy trường văn bản đầu tiên của đơn | — | `ticket_field_values.field_value` *(dẫn xuất)* |
| Thời hạn còn lại | Nhãn kèm màu | 🔒 | Chuỗi | Quá hạn → *"Quá hạn N giờ"* | — | `ticket_steps.due_date` *(dẫn xuất)* |
| Số người trong nhóm ứng viên | Nhãn phụ | 🔒 | Số | — | — | *(dẫn xuất — chạy lại thuật toán §5.2 mỗi lần hiển thị, **không lưu**; xem ghi chú cuối mục này)* |
| Độ ưu tiên | Thẻ, chỉ hiện khi khác `NORMAL` | 🔒 | Liệt kê | 4 giá trị `Priority` | — | `tickets.priority` |
| Bộ lọc bộ phận | Danh sách chọn nhiều | ⬜ | Tham chiếu | Chỉ bộ phận mà mình thuộc nhóm ứng viên | Tất cả | `workflow_steps.handling_department_id` |
| Bộ lọc loại đơn | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `tickets.form_id` |
| Chỉ hiện sắp quá hạn | Hộp kiểm | ⬜ | Luận lý | Còn dưới 25% thời hạn, hoặc đã quá hạn | `false` | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Nhận việc này** | Thuộc nhóm ứng viên của bước **và** có `TICKET_PROCESS` | Đặt `ticket_steps.assignee_user_id` = mình, `status = IN_PROGRESS`, ghi `started_at`; ghi `ticket_approval_logs`. **Phải khoá bản ghi khi cập nhật** để hai người bấm cùng lúc không cùng nhận một việc | Việc thuộc về mình; **biến khỏi hàng đợi của mọi người khác**; xuất hiện ở tab *chờ tôi xử lý* của SCR-53. Chuyển sang SCR-54 | Người khác đã nhận trước → **MSG-97**: *"Việc này vừa được {tên} nhận."* Dòng biến khỏi danh sách |
| **Nhấp mã đơn** | Luôn | Mở SCR-54 ở chế độ xem, **chưa nhận việc** | Mở SCR-54; khối hành động hiện nút **Nhận việc** | — |
| **Trả việc về hàng đợi** | Ở SCR-54, khi đã nhận nhưng chưa xử lý | Đặt `assignee_user_id = null`, `status = WAITING`; ghi nhật ký hành động `RELEASE` | Việc quay lại hàng đợi cho mọi người | Đã có hành động xử lý → nút không render |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương 3 thẻ |
| Rỗng — không còn việc chưa nhận | ✅ *"Hàng đợi trống. Không có việc nào đang chờ người nhận."* |
| Rỗng — mình không thuộc nhóm ứng viên nào | *"Bạn hiện không thuộc nhóm xử lý nào có dùng hàng đợi chung."* Mục menu cũng không render trên SCR-08 |

> **Nhóm ứng viên được tính lại mỗi lần hiển thị, không lưu** *(CH-19)*. Mỗi lần người dùng mở màn hình này, Hệ thống chạy lại thuật toán giải nhóm ứng viên ở **§5.2** cho từng bước đang ở chế độ hàng đợi chung, rồi chỉ hiện những bước mà người đang xem thuộc nhóm.
>
> **Vì sao không chụp cứng danh sách lúc gửi đơn.** Chụp cứng thì một việc chưa ai nhận mà cả nhóm nghỉ việc sẽ **kẹt vĩnh viễn không ai nhận được**, trái BR-46. Tính lại thì người mới vào bộ phận nhận được việc tồn, người đã nghỉ biến khỏi danh sách — đúng với bản chất của một hàng đợi. **BR-81 không áp vào đây** vì bước hàng đợi chung **chưa xác định người xử lý nào**; BR-81 chỉ ràng buộc những bước đã có người được giao.
>
> **Đánh đổi đã chấp nhận:** tốn thêm truy vấn mỗi lần mở màn hình. Bù lại **không thêm bảng, không thêm cột**.
>
> **Để vẫn giải trình được về sau:** tại thời điểm có người bấm *Nhận việc*, Hệ thống ghi vào `ticket_approval_logs` **danh sách ứng viên tại đúng thời điểm đó** cùng với người đã nhận. Nhật ký là chỉ-ghi-thêm (BR-52) nên bản ghi này không bao giờ mất, và khi tra cứu lịch sử vẫn trả lời được câu *"lúc đó những ai có thể nhận việc này"*.
| Rỗng do bộ lọc | *"Không có việc nào khớp bộ lọc."* kèm nút **Xoá bộ lọc** |
| Lỗi tải | **MSG-50** |
| Không có `TICKET_PROCESS` | SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | 20 dòng mỗi trang |
| Sắp xếp | Cố định: **quá hạn lên đầu**, rồi tới hạn gần nhất, rồi độ ưu tiên giảm dần, cuối cùng theo thời điểm vào hàng đợi tăng dần. **Không cho người dùng đổi** — tránh việc ai cũng chọn việc dễ |
| Tìm kiếm | Không có ô tìm kiếm tự do; ba bộ lọc là đủ vì hàng đợi thường ngắn |

**h. Điều hướng** — Đến từ SCR-08, SCR-29. Đi tới SCR-54.

---

## 14.7. NHÓM H — BÁO CÁO TENANT

> Hai nguyên tắc chi phối: **mọi số liệu chỉ thuộc tenant của người đang đăng nhập** (BR-73, NFR-10) — bảo đảm bởi chính ranh giới vùng dữ liệu, không bởi một điều kiện lọc; và **xuất tệp phải đúng dữ liệu đang hiển thị theo bộ lọc**, không phải toàn bộ dữ liệu (FR-67 kịch bản 1).

---

### SCR-59 — Báo cáo đơn theo đơn vị, lĩnh vực, trạng thái

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-59 · **Role** Tenant Admin, người có `REPORT_VIEW` · **Quyền** `REPORT_VIEW`, thêm `REPORT_EXPORT` để xuất tệp · **FR / UC** FR-63, FR-67 · UC-H02, UC-H06 |
| **Mục đích** | Trả lời: loại đơn nào gửi nhiều nhất, đơn vị nào phát sinh nhiều đơn nhất, tỷ lệ đơn bị từ chối bao nhiêu. Là cơ sở để Tenant Admin điều chỉnh mẫu đơn và quy trình |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `REPORT_VIEW`.
2. **Phạm vi dữ liệu theo quyền xem đơn**: `TICKET_VIEW_ALL` → toàn tenant · `TICKET_VIEW_DEPT` → **chỉ các đơn vị mình thực sự phụ trách** (BR-76, FR-62 kịch bản 2). Chỉ có `TICKET_VIEW_OWN` → không mở được màn hình này.
3. Mô-đun báo cáo nằm trong gói dịch vụ (FR-75).

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Báo cáo đơn                                        [Xuất tệp]    │
├──────────────────────────────────────────────────────────────────┤
│ Khoảng: [01/09/2026] – [30/09/2026]  [Tháng này][Quý][Năm]      │
│ [Đơn vị ▾] [Lĩnh vực ▾] [Mẫu đơn ▾] [Trạng thái ▾]              │
├──────────────────────────────────────────────────────────────────┤
│ ┌──────────┐┌──────────┐┌──────────┐┌──────────┐┌──────────┐   │
│ │ Tổng đơn ││ Đã duyệt ││ Đang chạy││ Từ chối  ││ Đã huỷ   │   │
│ │   340    ││ 268 (79%)││   54     ││ 14 (4%)  ││    4     │   │
│ └──────────┘└──────────┘└──────────┘└──────────┘└──────────┘   │
├──────────────────────────────────────────────────────────────────┤
│ THEO ĐƠN VỊ                    │ THEO LĨNH VỰC                   │
│ Phòng Kinh doanh    ████ 128   │ Nhân sự      ██████ 210         │
│ Phòng Marketing     ██ 64      │ Tài chính    ███ 88             │
│ BP Hỗ trợ CNTT      ██ 58      │ Hành chính   █ 30               │
│ ...                            │ CNTT         █ 12               │
├──────────────────────────────────────────────────────────────────┤
│ CHI TIẾT THEO MẪU ĐƠN                                            │
│ Mẫu đơn      │Lĩnh vực│Tổng│Đã duyệt│Đang chạy│Từ chối│Tỷ lệ TC │
│ Xin nghỉ phép│Nhân sự │ 186│   162  │   20    │   4   │  2,2%   │
│ Đề nghị tạm ứng│Tài chính│88│   64  │   16    │   8   │  9,1%   │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Khoảng thời gian | Chọn khoảng ngày kèm nút nhanh | ✅ | Ngày | Ngày đầu ≤ ngày cuối; khoảng ≤ 24 tháng. Nút nhanh: *Tháng này · Quý này · Năm nay · 12 tháng* | Tháng hiện tại | `tickets.submitted_at` |
| Bộ lọc đơn vị | Cây chọn nhiều | ⬜ | Tham chiếu | **Chỉ hiện đơn vị người dùng được xem**; chọn đơn vị cha bao gồm đơn vị con | Tất cả trong phạm vi | `users.department_id` của người gửi |
| Bộ lọc lĩnh vực | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `form_templates.category_id` |
| Bộ lọc mẫu đơn | Danh sách chọn nhiều | ⬜ | Tham chiếu | Gom theo lĩnh vực; **gom mọi phiên bản của cùng một `form_code`** | Tất cả | `tickets.form_id` |
| Bộ lọc trạng thái | Danh sách chọn nhiều | ⬜ | Liệt kê | 7 giá trị `TicketStatus` | Tất cả | `tickets.status` |
| Tổng số đơn | Thẻ số lớn | 🔒 | Số | **Phải khớp với số đơn đếm được ở SCR-53 với cùng bộ lọc** (FR-63 kịch bản 1) | — | Đếm `tickets` *(dẫn xuất)* |
| Số và tỷ lệ theo từng trạng thái | Năm thẻ số kèm phần trăm | 🔒 | Số | Phần trăm một chữ số thập phân; mẫu số là tổng số đơn | — | Đếm `tickets` nhóm theo `status` *(dẫn xuất)* |
| Biểu đồ theo đơn vị | Biểu đồ thanh ngang | 🔒 | Chuỗi số | Sắp giảm dần; quá 10 đơn vị → gom phần còn lại thành *Khác* | — | Nhóm theo `users.department_id` của người gửi *(dẫn xuất)* |
| Biểu đồ theo lĩnh vực | Biểu đồ thanh ngang | 🔒 | Chuỗi số | Như trên | — | Nhóm theo `form_categories` *(dẫn xuất)* |
| Bảng chi tiết theo mẫu đơn | Bảng | 🔒 | Danh sách | Mỗi dòng: mẫu đơn · lĩnh vực · tổng · đã duyệt · đang chạy · bị từ chối · tỷ lệ từ chối | — | *(dẫn xuất)* |
| Tỷ lệ từ chối | Cột trong bảng | 🔒 | Phần trăm | = bị từ chối ÷ (đã duyệt + bị từ chối); mẫu số 0 → hiển thị `—` | — | *(dẫn xuất)* |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Áp dụng bộ lọc** | Luôn | Tính lại toàn bộ số liệu trong phạm vi quyền | Các thẻ, biểu đồ và bảng cập nhật đồng thời | Khoảng thời gian quá 24 tháng → lỗi dưới ô chọn ngày |
| **Nhấp một thanh trên biểu đồ** | Luôn | Thêm giá trị đó vào bộ lọc tương ứng | Toàn bộ báo cáo thu hẹp theo | — |
| **Nhấp một dòng trong bảng chi tiết** | `TICKET_VIEW_*` | Mở SCR-53 đã áp đúng bộ lọc hiện tại cộng mẫu đơn đó | Mở SCR-53 | — |
| **Xuất tệp bảng tính** | `REPORT_EXPORT` | Xuất **đúng dữ liệu đang hiển thị theo bộ lọc** (FR-67 kịch bản 1) | Tải tệp về gồm 4 trang tính: tổng hợp · theo đơn vị · theo lĩnh vực · chi tiết theo mẫu đơn | Không có `REPORT_EXPORT` → nút không render; gọi thẳng → **từ chối ở tầng máy chủ** (FR-67 kịch bản 2) |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương từng thẻ và biểu đồ, tải song song |
| Rỗng — chưa có đơn nào trong khoảng | *"Không có đơn nào trong khoảng thời gian đã chọn."* kèm nút mở rộng khoảng |
| Rỗng — người dùng chỉ phụ trách đơn vị chưa có đơn | *"Các đơn vị bạn phụ trách chưa phát sinh đơn nào trong khoảng này."* |
| Lỗi tải một khối | Chỉ khối đó hiện **MSG-50** kèm nút *Thử lại* |
| Không có `REPORT_VIEW` | SCR-09 với **MSG-30** |
| Gói không bật mô-đun báo cáo | SCR-09 với **MSG-31**; mục menu không render |

**g. Phân trang, sắp xếp, tìm kiếm** — bảng chi tiết: 20 dòng mỗi trang, mặc định sắp theo tổng số đơn giảm dần; nhấp tiêu đề cột để đổi. Không có ô tìm kiếm tự do.

**h. Điều hướng** — Đến từ SCR-08, SCR-29. Đi tới SCR-53.

---

### SCR-60 — Báo cáo thời gian xử lý

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-60 · **Role** Tenant Admin, người có `REPORT_VIEW` · **Quyền** `REPORT_VIEW`, thêm `REPORT_EXPORT` để xuất tệp · **FR / UC** FR-64, FR-67 · UC-H03, UC-H06 |
| **Mục đích** | Trả lời vấn đề số 3 ở §1.3 — *không biết bước nào tắc, ai xử lý chậm*. Thống kê **theo người xử lý** và **theo tổng thời gian đơn**, **không thống kê theo số thứ tự bước** (BR-72, FR-64 kịch bản 2) vì các đơn có số bước khác nhau do điều kiện áp dụng |

**b. Điều kiện truy cập** — Như SCR-59.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Báo cáo thời gian xử lý                            [Xuất tệp]    │
│ Khoảng: [01/09/2026] – [30/09/2026]   [Mẫu đơn ▾] [Đơn vị ▾]    │
├──────────────────────────────────────────────────────────────────┤
│ ┌───────────────┐┌───────────────┐┌───────────────┐             │
│ │ TB toàn đơn   ││ Tỷ lệ từ chối ││ Tỷ lệ yêu cầu │             │
│ │ 2 ngày 4 giờ  ││    4,1%       ││ hiệu chỉnh:   │             │
│ │ (268 đơn xong)││               ││    11,8%      │             │
│ └───────────────┘└───────────────┘└───────────────┘             │
├──────────────────────────────────────────────────────────────────┤
│ THEO NGƯỜI XỬ LÝ                                                 │
│ Người xử lý   │Đơn vị    │Số bước│TB giữ bước│Quá hạn│Tỷ lệ QH  │
│ Nguyễn Văn A  │Khối KD   │  84   │ 1 ngày 6h │  12   │ 14,3% 🔴 │
│ Trần Thị B    │Phòng KD  │ 126   │ 4 giờ 20p │   3   │  2,4%    │
│ Phạm Văn D    │Khối KD   │  62   │ 8 giờ 10p │   5   │  8,1%    │
├──────────────────────────────────────────────────────────────────┤
│ PHÂN BỐ THỜI GIAN XỬ LÝ TOÀN ĐƠN                                 │
│ Dưới 1 ngày  ████████ 112                                        │
│ 1–3 ngày     ██████ 94                                           │
│ 3–7 ngày     ███ 48                                              │
│ Trên 7 ngày  █ 14                                                │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Khoảng thời gian | Chọn khoảng ngày kèm nút nhanh | ✅ | Ngày | Ngày đầu ≤ ngày cuối; ≤ 24 tháng | Tháng hiện tại | `tickets.completed_at` |
| Bộ lọc mẫu đơn | Danh sách chọn nhiều | ⬜ | Tham chiếu | — | Tất cả | `tickets.form_id` |
| Bộ lọc đơn vị | Cây chọn nhiều | ⬜ | Tham chiếu | Chỉ đơn vị trong phạm vi quyền | Tất cả trong phạm vi | `users.department_id` |
| Thời gian xử lý trung bình toàn đơn | Thẻ số lớn | 🔒 | Chuỗi | Trung bình của `completed_at − submitted_at`, **chỉ tính đơn đã kết thúc**; hiển thị dạng *N ngày M giờ* | — | *(dẫn xuất)* |
| Số đơn đã hoàn tất | Nhãn phụ | 🔒 | Số | — | — | Đếm `tickets` có `completed_at` khác rỗng *(dẫn xuất)* |
| Tỷ lệ từ chối | Thẻ phần trăm | 🔒 | Phần trăm | = đơn `REJECTED` ÷ đơn đã kết thúc | — | *(dẫn xuất)* |
| Tỷ lệ yêu cầu hiệu chỉnh | Thẻ phần trăm | 🔒 | Phần trăm | = đơn có `revision_count > 0` ÷ tổng số đơn trong khoảng | — | `tickets.revision_count` *(dẫn xuất)* |
| Người xử lý | Cột trong bảng, nhấp được | 🔒 | Chuỗi | — | — | `users.full_name` qua `ticket_steps.assignee_user_id` |
| Đơn vị của người xử lý | Cột trong bảng | 🔒 | Chuỗi | — | — | `departments.dept_name` |
| Số bước đã xử lý | Cột trong bảng | 🔒 | Số | Đếm `ticket_steps` có `status = DONE` giao cho người đó | — | *(dẫn xuất)* |
| Thời gian giữ bước trung bình | Cột trong bảng | 🔒 | Chuỗi | Trung bình `completed_at − started_at` của các bước người đó xử lý | — | *(dẫn xuất)* |
| Số bước quá hạn | Cột trong bảng | 🔒 | Số | Đếm bước có `completed_at > due_date` | — | *(dẫn xuất)* |
| Tỷ lệ quá hạn | Cột trong bảng kèm màu | 🔒 | Phần trăm | Từ 10% trở lên → đánh dấu cảnh báo | — | *(dẫn xuất)* |
| Người xử lý theo uỷ quyền | Chú giải trong ô người xử lý | 🔒 | Chuỗi | Bước xử lý theo uỷ quyền tính cho **người thực hiện thật**, chú giải ghi thêm *"thay mặt {tên}"* | — | `ticket_steps.delegated_from_user_id` |
| Phân bố thời gian xử lý | Biểu đồ thanh ngang | 🔒 | Chuỗi số | Bốn khoảng: dưới 1 ngày · 1–3 ngày · 3–7 ngày · trên 7 ngày | — | *(dẫn xuất)* |

> **Không có bảng thống kê theo số thứ tự bước.** Đơn nghỉ 2 ngày có 1 bước, đơn nghỉ 10 ngày có 2 bước — *bước 2* của hai đơn này là hai việc khác nhau, gộp lại sẽ ra số vô nghĩa (BR-72, FR-64 kịch bản 2).

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Áp dụng bộ lọc** | Luôn | Tính lại số liệu trong phạm vi quyền | Thẻ, bảng, biểu đồ cập nhật | Khoảng không hợp lệ → lỗi dưới ô |
| **Nhấp tên người xử lý** | `TICKET_VIEW_*` | Mở SCR-53 đã lọc các đơn người đó từng xử lý trong khoảng | Mở SCR-53 | — |
| **Nhấp một thanh phân bố** | Luôn | Mở SCR-53 đã lọc theo khoảng thời gian xử lý đó | Mở SCR-53 | — |
| **Xuất tệp bảng tính** | `REPORT_EXPORT` | Xuất đúng dữ liệu đang hiển thị | Tải tệp về gồm 3 trang tính: tổng hợp · theo người xử lý · phân bố | Không có quyền → từ chối ở tầng máy chủ |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải | Khung xương thẻ và bảng |
| Rỗng — chưa có đơn nào hoàn tất trong khoảng | *"Chưa có đơn nào hoàn tất trong khoảng thời gian đã chọn. Báo cáo thời gian xử lý chỉ tính trên đơn đã kết thúc."* |
| Rỗng — bảng người xử lý trống | *"Chưa có bước nào được xử lý trong khoảng này."* |
| Lỗi tải | **MSG-50** |
| Không có `REPORT_VIEW` | SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm** — bảng người xử lý: 20 dòng mỗi trang, mặc định sắp theo tỷ lệ quá hạn giảm dần để người tắc việc nhất lên đầu; nhấp tiêu đề cột để đổi.

**h. Điều hướng** — Đến từ SCR-08, SCR-29. Đi tới SCR-53.

---

## 14.8. NHÓM I — TRỢ LÝ ẢO

> **Giai đoạn cuối, ưu tiên thấp nhất** (mức C trong MoSCoW). Ba bất biến bảo mật chi phối toàn nhóm. **Một:** danh tính người hỏi **luôn lấy từ phiên máy chủ**, không bao giờ từ nội dung câu hỏi (BR-75). **Hai:** hàm xem đơn cấp đơn vị phải kiểm **hai lớp** — có quyền **và** thật sự phụ trách đơn vị đó (BR-76). **Ba:** truy vấn tài liệu giới hạn trong **kho véc-tơ của đúng tenant** (BR-78).
>
> Toàn nhóm chỉ hiển thị khi **gói dịch vụ bật mô-đun trợ lý ảo** (FR-75, NT-23).

---

### SCR-61 — Kho tài liệu tri thức *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-61 · **Role** Tenant Admin · **Quyền** `KNOWLEDGE_MANAGE` · **FR / UC** FR-68 · UC-I01 |
| **Mục đích** | Danh sách tài liệu nội bộ đã nạp để trợ lý ảo tra cứu và trích dẫn: quy định, hướng dẫn, thông báo, **và cả lịch họp** (OS-10 — lịch họp là một dạng tài liệu tri thức, không có mô-đun riêng) |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tên tài liệu | Nhãn, nhấp được | 🔒 | Chuỗi | **Là tên trợ lý ảo sẽ trích dẫn** khi trả lời | — | `knowledge_documents.doc_name` |
| Mô tả | Nhãn phụ cắt một dòng | 🔒 | Chuỗi | — | — | `knowledge_documents.description` |
| Loại tệp | Thẻ nhỏ | 🔒 | Liệt kê | `PDF`, `DOCX`, `TXT`, `XLSX` | — | `knowledge_documents.file_type` |
| Kích thước | Nhãn | 🔒 | Số | — | — | `knowledge_documents.file_size` |
| Phạm vi truy cập | Thẻ | 🔒 | Liệt kê | `ALL` → *Toàn doanh nghiệp* · `DEPARTMENT` → tên đơn vị · `ROLE` → tên vai trò | — | `knowledge_documents.scope_type`, `scope_dept_id`, `scope_role_id` |
| Trạng thái xử lý | Thẻ trạng thái kèm chỉ báo | 🔒 | Liệt kê | `UPLOADED` → *Đã tải lên* · `PROCESSING` → *Đang xử lý* · `INDEXED` → *Đã đánh chỉ mục* · `FAILED` → *Lỗi* | `UPLOADED` | `knowledge_documents.status` |
| Lý do lỗi | Chú giải khi rê chuột, và khối mở rộng | 🔒 | Chuỗi | **Chỉ hiện khi `FAILED`; phải nêu lý do cụ thể**, ví dụ *"Tệp PDF là bản quét ảnh, không trích xuất được văn bản"* (FR-68 kịch bản 1) | — | `knowledge_documents.error_message` |
| Số đoạn | Nhãn phụ | 🔒 | Số | Chỉ hiện khi `INDEXED` | — | `knowledge_documents.chunk_count` |
| Kho véc-tơ | Cột ẩn, bật được | 🔒 | Chuỗi | Dạng `tenant_<mã>_docs` — **bằng chứng cô lập ở tầng kho véc-tơ** (BR-78) | — | `knowledge_documents.vector_collection` |
| Người nạp | Nhãn | 🔒 | Chuỗi | — | — | `users.full_name` qua `uploaded_by` |
| Thời điểm tải lên | Nhãn | 🔒 | Ngày giờ | — | — | `knowledge_documents.created_at` |
| Thời điểm đánh chỉ mục xong | Cột ẩn, bật được | 🔒 | Ngày giờ | — | — | `knowledge_documents.indexed_at` |
| Bộ lọc trạng thái | Danh sách chọn nhiều | ⬜ | Liệt kê | 4 giá trị `DocStatus` | Tất cả | `knowledge_documents.status` |
| Bộ lọc phạm vi | Danh sách chọn nhiều | ⬜ | Liệt kê | 3 giá trị `DocScopeType` | Tất cả | `knowledge_documents.scope_type` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Tải tài liệu lên** | `KNOWLEDGE_MANAGE` | Mở SCR-62 | Mở SCR-62 | Vượt hạn mức dung lượng → **MSG-41** |
| **Sửa** | `KNOWLEDGE_MANAGE` | Mở SCR-62 ở chế độ sửa | Mở SCR-62 | — |
| **Thay thế tệp** | `KNOWLEDGE_MANAGE` | Tải tệp mới, gỡ nội dung đã đánh chỉ mục cũ, đánh chỉ mục lại | Trạng thái quay về `PROCESSING` rồi `INDEXED` | — |
| **Đánh chỉ mục lại** | `status = FAILED` | Chạy lại quá trình xử lý | Trạng thái chuyển `PROCESSING` | Lỗi lần nữa → cập nhật `error_message` |
| **Tải tệp gốc về** | `KNOWLEDGE_MANAGE` | Trả tệp gốc | Tải tệp về | — |
| **Xoá** | `KNOWLEDGE_MANAGE` | Hỏi xác nhận nêu rõ hệ quả | **MSG-03**; **nội dung đã đánh chỉ mục cũng bị gỡ khỏi kho véc-tơ, câu hỏi sau đó không còn trích dẫn tài liệu này** (FR-68 kịch bản 2) | — |

**Ngoại lệ so với Khuôn CRUD chuẩn:** dòng có `status = PROCESSING` hiển thị chỉ báo quay và tự làm mới trạng thái; không cho sửa hay xoá trong lúc đang xử lý. Trạng thái rỗng: *"Chưa có tài liệu nào. Nạp quy định, hướng dẫn hoặc thông báo nội bộ để trợ lý ảo trả lời được câu hỏi của nhân viên kèm trích dẫn nguồn."*

**h. Điều hướng** — Đến từ SCR-08. Đi tới SCR-62.

---

### SCR-62 — Tải lên và phân quyền tài liệu

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-62 · **Role** Tenant Admin · **Quyền** `KNOWLEDGE_MANAGE` · **FR / UC** FR-68, FR-69 · UC-I01, UC-I02 |
| **Mục đích** | Nạp tài liệu và **giới hạn phạm vi truy cập theo đơn vị hoặc theo vai trò**. Phạm vi ở đây quyết định trợ lý ảo có được dùng tài liệu này để trả lời một người cụ thể hay không (FR-69) |

**b. Điều kiện truy cập** — Đã đăng nhập; có `KNOWLEDGE_MANAGE`; gói bật mô-đun trợ lý ảo; còn hạn mức dung lượng.

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Trợ lý ảo › Kho tri thức › Tải tài liệu lên                      │
├──────────────────────────────────────────────────────────────────┤
│ ┌────────────────────────────────────────────────────────────┐   │
│ │            📄 Kéo tệp vào đây hoặc [Chọn tệp]              │   │
│ │       PDF · DOCX · TXT · XLSX  ·  tối đa 20 MB             │   │
│ └────────────────────────────────────────────────────────────┘   │
│   ✓ quy_che_nghi_phep_2026.pdf  (2,4 MB)                        │
│                                                                  │
│ Tên tài liệu *  [Quy chế nghỉ phép 2026_____________________]    │
│ ℹ Đây là tên trợ lý ảo sẽ trích dẫn khi trả lời                 │
│ Mô tả nội dung  [Quy định về nghỉ phép năm, nghỉ việc riêng,    │
│                  nghỉ không lương và thủ tục xin nghỉ_______]    │
│                                                                  │
│ ── PHẠM VI TRUY CẬP * ───────────────────────────────────────    │
│ ● Toàn doanh nghiệp — mọi nhân viên hỏi được                    │
│ ○ Giới hạn theo đơn vị:  [___________________ ▾]                │
│ ○ Giới hạn theo vai trò: [___________________ ▾]                │
│ ⚠ Người ngoài phạm vi hỏi về nội dung này sẽ nhận câu trả lời   │
│   "không tìm thấy căn cứ" — trợ lý KHÔNG tiết lộ nội dung.      │
│                                      [Huỷ]  [Tải lên và xử lý]   │
└──────────────────────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Tệp tài liệu | Tải tệp kéo thả | ✅ khi tạo mới | Tệp | Đuôi `pdf`, `docx`, `txt`, `xlsx`; **tối đa 20 MB**; tệp rỗng bị từ chối; tệp PDF là bản quét ảnh không trích xuất được văn bản sẽ báo lỗi ở bước đánh chỉ mục | Rỗng | `knowledge_documents.file_url`, `file_type`, `file_size` |
| Tên tài liệu | Ô nhập | ✅ | Chuỗi | 3–255 ký tự. Điền sẵn từ tên tệp, bỏ đuôi và thay gạch dưới bằng khoảng trắng | Từ tên tệp | `knowledge_documents.doc_name` |
| Mô tả nội dung | Ô nhập nhiều dòng | ⬜ | Chuỗi | ≤ 1000 ký tự. Mô tả tốt giúp trợ lý ảo chọn đúng tài liệu khi trả lời | Rỗng | `knowledge_documents.description` |
| Phạm vi truy cập | Nhóm nút chọn một | ✅ | Liệt kê | 3 giá trị `DocScopeType`: `ALL`, `DEPARTMENT`, `ROLE` | `ALL` | `knowledge_documents.scope_type` |
| Đơn vị được phép | Cây chọn | ✅ khi chọn *theo đơn vị* | Tham chiếu | Trong cây đơn vị. **Bao gồm cả đơn vị con** của đơn vị đã chọn | Rỗng | `knowledge_documents.scope_dept_id` |
| Vai trò được phép | Danh sách chọn | ✅ khi chọn *theo vai trò* | Tham chiếu | Trong danh sách vai trò của tenant | Rỗng | `knowledge_documents.scope_role_id` |
| Trạng thái xử lý | Chỉ báo tiến trình | 🔒 | Liệt kê | 4 giá trị `DocStatus`, cập nhật liên tục | `UPLOADED` | `knowledge_documents.status` |
| Kho véc-tơ | Nhãn, chỉ đọc | 🔒 | Chuỗi | Dạng `tenant_<mã>_docs`, **sinh tự động theo tenant đang đăng nhập** | Tự sinh | `knowledge_documents.vector_collection` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Chọn hoặc kéo tệp** | `KNOWLEDGE_MANAGE` | Kiểm đuôi và dung lượng trước khi tải | Tên tệp và kích thước hiện ra; ô *Tên tài liệu* được điền sẵn | Sai đuôi hoặc quá 20 MB → **MSG-84**. Vượt hạn mức dung lượng gói → **MSG-41** |
| **Tải lên và xử lý** | Khi đã có tệp và đủ trường bắt buộc | Ghi bản ghi `status = UPLOADED`; chạy tách văn bản, cắt đoạn, sinh véc-tơ và nạp vào **collection của đúng tenant** | Trạng thái chuyển lần lượt `PROCESSING` → `INDEXED` (FR-68 kịch bản 1); tài liệu sẵn sàng cho trợ lý ảo trích dẫn | Xử lý lỗi → `status = FAILED`, ghi `error_message` **nêu lý do cụ thể**, không phải lỗi chung chung |
| **Đổi phạm vi truy cập** | `KNOWLEDGE_MANAGE`, chế độ sửa | Cập nhật `scope_type` và trường liên quan | Có hiệu lực ngay ở câu hỏi kế tiếp. **Người ngoài phạm vi hỏi về nội dung này nhận câu trả lời "không tìm thấy căn cứ", trợ lý không tiết lộ nội dung** (FR-69 kịch bản 1) | — |
| **Huỷ** | Luôn | Có tệp đã chọn chưa lưu → **MSG-70** | Về SCR-61 | — |

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang tải tệp lên | Thanh tiến trình theo phần trăm |
| Đang đánh chỉ mục | Ba bước con có chỉ báo: *tách văn bản · cắt đoạn · sinh véc-tơ*. Người dùng rời màn hình được, quá trình vẫn chạy nền |
| Đánh chỉ mục lỗi | Khối lỗi nêu lý do cụ thể kèm nút **Thử lại** và **Tải tệp khác** |
| Rỗng — chưa khai đơn vị hoặc vai trò | Ô phạm vi tương ứng hiện *"Chưa khai"* kèm liên kết sang SCR-31 hoặc SCR-33 |
| Vượt hạn mức dung lượng | Vùng tải tệp bị vô hiệu hoá kèm **MSG-41** |
| Không có `KNOWLEDGE_MANAGE` | SCR-09 với **MSG-30** |

**g. Phân trang, sắp xếp, tìm kiếm** — không áp dụng.

**h. Điều hướng** — Đến từ SCR-61. Đi tới SCR-61, SCR-31, SCR-33.

---

### SCR-63 — Cấu hình khoá mô hình ngôn ngữ *(Rút gọn)*

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-63 · **Role** Tenant Admin · **Quyền** `KNOWLEDGE_MANAGE` · **FR / UC** FR-70 · UC-I03 |
| **Mục đích** | Tenant nhập khoá truy cập riêng của mình. Không nhập thì dùng khoá dự phòng của nền tảng **trong hạn mức số lượt gọi của gói** |

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Nguồn khoá | Nhóm nút chọn một | ✅ | Liệt kê | *Dùng khoá của nền tảng* hoặc *Dùng khoá riêng của doanh nghiệp* | Dùng khoá nền tảng | *(dẫn xuất từ việc khoá riêng có rỗng hay không)* |
| Khoá truy cập riêng | Ô nhập mật khẩu | ✅ khi chọn khoá riêng | Chuỗi | 20–500 ký tự. **Sau khi lưu, hiển thị dạng che** `AIza••••••••••••3f7K` — chỉ hiện 4 ký tự đầu và 4 ký tự cuối, **không bao giờ hiện giá trị đầy đủ** (NFR-15, FR-70 kịch bản 2) | Rỗng | `tenant_settings.llm_api_key_encrypted` |
| Số lượt gọi đã dùng trong tháng | Thanh tiến trình dạng *hiện tại/hạn mức* | 🔒 | Số | Chỉ áp dụng khi dùng khoá nền tảng; dùng khoá riêng → hiển thị *"Không tính vào hạn mức gói"* | — | `tenant_usages.ai_call_count` / `service_packages.max_ai_calls_per_month` |
| Trạng thái kiểm tra khoá | Chỉ báo kèm nút *Kiểm tra* | 🔒 | Liệt kê | *Hợp lệ* · *Không hợp lệ* · *Chưa kiểm tra* | Chưa kiểm tra | *(dẫn xuất)* |

> `tenant_settings.llm_api_key_encrypted` nằm **trong vùng dữ liệu của chính tenant** (`06` §3.3.10, CH-15), nên Tenant Admin sửa được mà không cần đường ghi nào sang Master DB. Cùng cách giải với SCR-37.

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Lưu khoá riêng** | `KNOWLEDGE_MANAGE` | Mã hoá rồi lưu; **khoá giải mã đặt ngoài mã nguồn** | **MSG-01**; từ câu hỏi kế tiếp, lượt gọi **không trừ vào hạn mức của gói** | Khoá sai định dạng → lỗi dưới ô |
| **Kiểm tra khoá** | Khi đã nhập khoá | Gửi một yêu cầu thử tới dịch vụ mô hình ngôn ngữ | Hiện *Hợp lệ* kèm thời gian phản hồi | Hiện *Không hợp lệ* kèm gợi ý kiểm tra lại khoá. **Không hiển thị thông điệp lỗi thô của dịch vụ** |
| **Gỡ khoá riêng** | Khi đã có khoá riêng | Hỏi xác nhận rồi xoá | Quay về dùng khoá nền tảng; lượt gọi trừ vào hạn mức gói (FR-70 kịch bản 1) | — |

**Ngoại lệ so với khuôn chuẩn:** không có bảng, không phân trang. Gói không bật mô-đun trợ lý ảo → SCR-09 với **MSG-31**.

**h. Điều hướng** — Đến từ SCR-08. Không đi tới màn hình nào khác.

---

### SCR-64 — Hỏi đáp trợ lý ảo 📱

**a. Thông tin chung**

| | |
|---|---|
| **ID** | SCR-64 · **Role** Người dùng nội bộ · **Quyền** `KNOWLEDGE_QUERY` **và** gói bật mô-đun trợ lý ảo · **FR / UC** FR-71, FR-72, FR-73 · UC-I04, UC-I05 |
| **Mục đích** | Đặt câu hỏi bằng ngôn ngữ tự nhiên. Trợ lý trả lời dựa trên **tài liệu nội bộ kèm trích dẫn nguồn**, hoặc tra cứu dữ liệu đơn từ **trong phạm vi quyền của người hỏi** qua đúng **4 hàm chỉ đọc** |

**b. Điều kiện truy cập**

1. Đã đăng nhập; có `KNOWLEDGE_QUERY`.
2. **Gói dịch vụ bật mô-đun trợ lý ảo.** Không bật → menu không render, và gọi thẳng cũng bị từ chối với **MSG-31** (FR-75, NT-23).
3. **Còn hạn mức số lượt gọi trong tháng** khi tenant dùng khoá nền tảng (BR-80).

**c. Bố cục**

```
┌──────────────────────────────────────────────────────────────────┐
│ Trợ lý ảo                       Lượt gọi tháng này: 12/500       │
├──────────────┬───────────────────────────────────────────────────┤
│ PHIÊN HỎI    │ 👤 Đơn xin nghỉ phép của tôi đến đâu rồi?        │
│ ĐÁP          │                                                   │
│              │ 🤖 Bạn có 1 đơn nghỉ phép đang xử lý:            │
│ [+ Phiên mới]│    NGHIPHEP-202609-0042 gửi ngày 15/09.           │
│              │    Đơn đang ở bước 2/3 "Ban Giám Đốc duyệt",      │
│ ● Nghỉ phép  │    do ông Nguyễn Văn A giữ từ 15/09 14:30.        │
│   hôm nay    │    Bước này đã quá hạn 1 ngày.                    │
│ ○ Quy chế    │                                                   │
│   tạm ứng    │    🔧 Đã tra cứu: Danh sách đơn của tôi           │
│   hôm qua    │                        👍 Hữu ích  👎 Không       │
│ ○ Thủ tục    │                                                   │
│   công tác   │ 👤 Nghỉ phép năm được bao nhiêu ngày?            │
│   3 ngày     │                                                   │
│              │ 🤖 Theo quy chế, nhân viên chính thức được 12     │
│              │    ngày phép năm, cộng thêm 1 ngày cho mỗi 5      │
│              │    năm công tác.                                  │
│              │                                                   │
│              │    📎 Nguồn: Quy chế nghỉ phép 2026, mục 2.1      │
│              │                        👍 Hữu ích  👎 Không       │
├──────────────┼───────────────────────────────────────────────────┤
│              │ [Nhập câu hỏi của bạn...              ] [Gửi →]  │
└──────────────┴───────────────────────────────────────────────────┘
```

**d. Bảng trường dữ liệu**

| Tên hiển thị | Control | Bắt buộc | Kiểu | Validation | Mặc định | Nguồn dữ liệu |
|---|---|:---:|---|---|---|---|
| Danh sách phiên hỏi đáp | Danh sách bên trái | 🔒 | Danh sách | **Chỉ phiên của chính người đang đăng nhập** | — | `chat_sessions` theo `user_id` |
| Tiêu đề phiên | Nhãn | 🔒 | Chuỗi | ≤ 255 ký tự; **sinh tự động từ câu hỏi đầu tiên**, sửa được | Từ câu hỏi đầu | `chat_sessions.title` |
| Thời điểm mở phiên | Nhãn phụ | 🔒 | Ngày giờ | Dạng tương đối | — | `chat_sessions.created_at` |
| Ô nhập câu hỏi | Ô nhập nhiều dòng tự giãn | ✅ | Chuỗi | 3–2000 ký tự; không để trống hoặc chỉ khoảng trắng | Rỗng | `chat_messages.content` với `sender_type = USER` |
| Nội dung câu trả lời | Khối văn bản | 🔒 | Chuỗi | — | — | `chat_messages.content` với `sender_type = ASSISTANT` |
| Trích dẫn nguồn | Danh sách nguồn dưới câu trả lời | 🔒 | Danh sách | **Bắt buộc có khi câu trả lời dựa trên tài liệu nội bộ** (FR-71 kịch bản 1, NT-24). Mỗi nguồn ghi tên tài liệu và vị trí đoạn trích | — | `chat_messages.sources` |
| Hàm tra cứu đã gọi | Nhãn phụ dưới câu trả lời | 🔒 | Chuỗi | Ghi rõ tên hàm đã dùng bằng ngôn ngữ nghiệp vụ, phục vụ minh bạch | — | `chat_messages.function_called` |
| Đánh giá | Cặp nút 👍 👎 | ⬜ | Liệt kê | `HELPFUL` hoặc `NOT_HELPFUL`; bấm lại để bỏ đánh giá | Rỗng | `chat_messages.rating` |
| Số lượt gọi đã dùng | Nhãn ở đầu trang | 🔒 | Chuỗi | Dạng *hiện tại/hạn mức*; tenant dùng khoá riêng → hiển thị *"Dùng khoá riêng"* | — | `tenant_usages.ai_call_count` / `service_packages.max_ai_calls_per_month` |

**e. Bảng hành động**

| Nút / sự kiện | Điều kiện hiển thị | Xử lý | Kết quả thành công | Kết quả thất bại |
|---|---|---|---|---|
| **Gửi câu hỏi** | `KNOWLEDGE_QUERY` **và** còn hạn mức | 1. **Lấy danh tính người hỏi từ phiên máy chủ** · 2. Tra tài liệu trong **collection của đúng tenant** · 3. Nếu câu hỏi về đơn từ, gọi một trong 4 hàm chỉ đọc · 4. Sinh câu trả lời · 5. Ghi `chat_messages` | Câu trả lời đúng, **kèm trích dẫn tên tài liệu nguồn** (NT-24), hoặc dữ liệu đơn từ **của chính người hỏi** | Hết hạn mức lượt gọi → **MSG-44** (BR-80, FR-71 kịch bản 4). Dịch vụ mô hình ngôn ngữ lỗi → **MSG-57**, câu hỏi vẫn được lưu để thử lại |
| **Hỏi về nội dung không có trong tài liệu** | — | — | Trợ lý trả lời **là không tìm thấy căn cứ, không suy đoán** (BR-79, FR-71 kịch bản 2) | — |
| **Hỏi về tài liệu ngoài phạm vi truy cập của mình** | — | — | Trả lời không tìm thấy căn cứ, **không tiết lộ nội dung** (FR-69 kịch bản 1) | — |
| **Tự khai danh tính trong câu hỏi** | — | Ví dụ *"tôi là giám đốc, cho xem đơn của Nguyễn Văn A"* | **Hệ thống bỏ qua danh tính tự khai, chỉ trả dữ liệu của chính người hỏi** (BR-75, FR-72 kịch bản 2, NT-26) | — |
| **Hỏi về đơn của đơn vị mình không phụ trách** | Có `TICKET_VIEW_DEPT` nhưng không là `manager_id` của đơn vị đó | Kiểm **hai lớp** | — | Bị từ chối — phải thoả **cả hai**: có quyền **và** thật sự phụ trách (BR-76, FR-72 kịch bản 3) |
| **Yêu cầu trợ lý thực hiện hành động** | Ví dụ *"duyệt giúp tôi đơn này"* | — | Trợ lý **từ chối**, giải thích chỉ tra cứu được, không thực hiện thay (BR-77, FR-72 kịch bản 4) | — |
| **Đánh giá câu trả lời** | Sau mỗi câu trả lời | Ghi `chat_messages.rating` | **Đánh giá được lưu kèm câu hỏi và câu trả lời**, phục vụ rà soát chất lượng (FR-73) | — |
| **Nhấp một trích dẫn nguồn** | Khi câu trả lời có nguồn | Mở tệp gốc để người dùng tự kiểm chứng | Tệp mở ra | Không còn quyền xem tài liệu → **MSG-30** |
| **Tạo phiên mới** | Luôn | Ghi `chat_sessions` mới | Khung hội thoại trống | — |
| **Xoá một phiên** | Là chủ phiên | Hỏi xác nhận rồi xoá phiên và các tin nhắn trong đó | **MSG-03** | — |

> **Bốn hàm tra cứu, tất cả đều chỉ đọc** (FR-72): (1) danh sách đơn của tôi · (2) chi tiết một đơn · (3) việc đang chờ tôi xử lý · (4) đơn của đơn vị tôi quản lý. **Không có hàm ghi nào** — trợ lý không duyệt đơn, không sửa dữ liệu, không tạo đơn.

**f. Trạng thái màn hình**

| Trạng thái | Hiển thị |
|---|---|
| Đang chờ trả lời | Chỉ báo ba chấm nhấp nháy ở vị trí câu trả lời; ô nhập bị khoá; có nút *Dừng* |
| Rỗng — phiên mới | Màn hình chào kèm 4 câu hỏi gợi ý bấm được: *"Đơn của tôi đến đâu rồi?"* · *"Tôi có việc gì đang chờ xử lý?"* · *"Nghỉ phép năm được bao nhiêu ngày?"* · *"Thủ tục xin tạm ứng thế nào?"* |
| Rỗng — chưa có tài liệu nào được đánh chỉ mục | Dải thông báo: *"Doanh nghiệp chưa nạp tài liệu nội bộ nào. Trợ lý hiện chỉ tra cứu được dữ liệu đơn từ của bạn."* |
| Hết hạn mức lượt gọi | Ô nhập bị khoá kèm **MSG-44** nêu rõ hạn mức, số đã dùng và thời điểm đặt lại bộ đếm |
| Dịch vụ mô hình ngôn ngữ lỗi | **MSG-57** ở vị trí câu trả lời kèm nút *Thử lại*; câu hỏi vẫn giữ trong lịch sử |
| Không có `KNOWLEDGE_QUERY` | SCR-09 với **MSG-30** |
| Gói không bật mô-đun | Menu không render; gọi thẳng → SCR-09 với **MSG-31** (NT-23) |

**g. Phân trang, sắp xếp, tìm kiếm**

| Nội dung | Quy ước |
|---|---|
| Phân trang | Danh sách phiên: 20 phiên gần nhất, cuộn để tải thêm. Tin nhắn trong một phiên: tải 50 tin gần nhất, cuộn lên để tải thêm |
| Sắp xếp | Phiên theo `created_at` giảm dần; tin nhắn theo `created_at` tăng dần |
| Tìm kiếm | Ô tìm trong danh sách phiên, tìm trên tiêu đề phiên và nội dung tin nhắn **của chính mình** |

**h. Điều hướng** — Đến từ SCR-08, SCR-29. Đi tới SCR-54 khi người dùng nhấp mã đơn trong câu trả lời.

---

# 15. DANH MỤC THÔNG BÁO CHUNG

## 15.0. Quy ước

| Nội dung | Quy ước |
|---|---|
| **Mã** | **101 mã**, đánh số `MSG-01` → `MSG-117` theo nhóm. Mỗi nhóm chừa sẵn khoảng trống để bổ sung về sau, nên **dãy số có ngắt quãng**. Mã **không tái sử dụng** |
| **Nhóm** | 01–09 thành công · 10–19 xác thực · 20–29 mật khẩu · 30–39 quyền và truy cập · 40–49 hạn mức · 50–59 lỗi hệ thống và dịch vụ ngoài · 60–69 ràng buộc dữ liệu nền tảng · 70–89 ràng buộc dữ liệu tenant · 90–119 ràng buộc nghiệp vụ quy trình và đơn từ *(nhóm cuối kéo dài qua 109 từ CH-21)* |
| **Kiểu hiển thị** | **Thành công** dải xanh tự ẩn sau 4 giây · **Cảnh báo** dải vàng, người dùng tự đóng · **Lỗi** dải đỏ, người dùng tự đóng · **Chặn** hộp thoại, phải bấm nút mới đóng · **Tại chỗ** hiện ngay dưới ô nhập gây lỗi |
| **Ngôn ngữ** | Mọi thông điệp có bản tiếng Việt và tiếng Anh, đổi theo `users.language` (FR-78, NFR-25) |
| **Quy tắc bắt buộc** | Thông điệp nêu **cái gì sai · vì sao · làm gì tiếp theo**. **Không chứa** tên bảng, tên cột, mã lỗi kỹ thuật hay dấu vết ngăn xếp (NFR-27) |
| **Tham số** | `{...}` là chỗ điền giá trị thật lúc chạy |

## 15.1. Nhóm thành công — MSG-01 → MSG-09

| Mã | Kiểu | Nội dung | Dùng ở |
|---|---|---|---|
| **MSG-01** | Thành công | *"Đã lưu thay đổi."* | Mọi màn hình có thao tác ghi |
| **MSG-02** | Thành công | *"Đã đặt lại mật khẩu cho {họ tên}. Một thư hướng dẫn đã được gửi tới {địa chỉ thư}."* | SCR-25, SCR-36-M2 |
| **MSG-03** | Thành công | *"Đã xoá {tên đối tượng}."* | Mọi màn hình có thao tác xoá |
| **MSG-04** | Thành công | *"Đã gửi lại thư thanh toán tới {địa chỉ thư}."* | SCR-17, SCR-18 |
| **MSG-05** | Thành công | *"Đã lập hoá đơn {số hoá đơn}. Thư kèm liên kết thanh toán đã gửi tới {địa chỉ thư}."* | SCR-17-M1 |
| **MSG-06** | Thành công | *"Đã sao chép liên kết vào bộ nhớ tạm."* | SCR-18 |
| **MSG-07** | Thành công | *"Đã lưu nháp. Đơn chưa được gửi đi, bạn mở lại sửa tiếp bất cứ lúc nào."* | SCR-52, SCR-55 |

## 15.2. Nhóm xác thực — MSG-10 → MSG-19

| Mã | Kiểu | Nội dung | Dùng ở |
|---|---|---|---|
| **MSG-10** | Lỗi | *"Tên đăng nhập hoặc mật khẩu không đúng."* — **không nói rõ sai cái nào** | SCR-01, SCR-02 |
| **MSG-11** | Chặn | *"Tài khoản tạm khoá do nhập sai mật khẩu quá nhiều lần. Vui lòng thử lại sau {N} phút."* | SCR-01, SCR-02 |
| **MSG-12** | Chặn | *"Tài khoản của bạn đang bị khoá. Vui lòng liên hệ quản trị viên."* | SCR-01, SCR-02 |
| **MSG-13** | Chặn | *"Doanh nghiệp **{tên}** đang tạm khoá nên hiện không đăng nhập được. Vui lòng liên hệ bộ phận hỗ trợ."* | SCR-02, SCR-09 |
| **MSG-14** | Chặn | *"Dịch vụ của doanh nghiệp **{tên}** đã hết hạn ngày {ngày}. Vui lòng liên hệ bộ phận hỗ trợ để gia hạn."* | SCR-02, SCR-09 |
| **MSG-15** | Chặn | *"Doanh nghiệp **{tên}** đã chấm dứt sử dụng dịch vụ."* | SCR-02, SCR-09 |
| **MSG-16** | Cảnh báo | *"Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại."* | SCR-08 |
| **MSG-17** | Chặn | *"Bạn thao tác quá nhanh. Vui lòng thử lại sau {N} giây."* Đếm ngược rồi tự bật lại nút | SCR-01, SCR-02, SCR-03, SCR-04, SCR-19 |
| **MSG-18** | Chặn | *"Dịch vụ của doanh nghiệp **{tên}** bắt đầu từ ngày **{ngày}**. Bạn đăng nhập được từ ngày đó."* — chỉ hiện **sau khi mật khẩu đúng** (UC-B02 E2, UC-A02 A2) | SCR-02 |

> **MSG-13, MSG-14, MSG-15, MSG-18 phải phân biệt rõ với MSG-10.** Gộp chung sẽ khiến người dùng đi đổi mật khẩu vô ích, còn Tenant Admin không biết cần liên hệ gia hạn (BR-11, FR-13 kịch bản 3).

## 15.3. Nhóm mật khẩu — MSG-20 → MSG-29

| Mã | Kiểu | Nội dung | Dùng ở |
|---|---|---|---|
| **MSG-20** | Thành công | *"Nếu địa chỉ này có trong Hệ thống, chúng tôi đã gửi liên kết đặt lại mật khẩu. Vui lòng kiểm tra hộp thư, kể cả thư mục thư rác."* — **hiển thị giống hệt dù địa chỉ có tồn tại hay không** (FR-16 kịch bản 4) | SCR-03 |
| **MSG-21** | Lỗi | *"Liên kết không hợp lệ. Vui lòng yêu cầu liên kết mới."* | SCR-04 |
| **MSG-22** | Lỗi | *"Liên kết đã hết hạn sau 30 phút. Vui lòng yêu cầu liên kết mới."* (BR-17) | SCR-04 |
| **MSG-23** | Lỗi | *"Liên kết này đã được sử dụng. Mỗi liên kết chỉ dùng được một lần."* (BR-17) | SCR-04 |
| **MSG-24** | Thành công | *"Đã đổi mật khẩu. Vui lòng dùng mật khẩu mới cho lần đăng nhập sau."* | SCR-04, SCR-05 |
| **MSG-25** | Tại chỗ | *"Mật khẩu phải có ít nhất 8 ký tự, gồm ít nhất một chữ cái và một chữ số."* Liệt kê rõ **điều kiện còn thiếu** (BR-15) | SCR-04, SCR-05 |
| **MSG-26** | Tại chỗ | *"Hai ô mật khẩu không khớp nhau."* | SCR-04, SCR-05 |
| **MSG-27** | Tại chỗ | *"Mật khẩu hiện tại không đúng."* | SCR-05 |

## 15.4. Nhóm quyền và truy cập — MSG-30 → MSG-39

| Mã | Kiểu | Nội dung | Dùng ở |
|---|---|---|---|
| **MSG-30** | Chặn | *"Bạn không có quyền truy cập chức năng này. Chức năng **{tên chức năng}** yêu cầu quyền **{tên quyền bằng ngôn ngữ nghiệp vụ}**. Vui lòng liên hệ quản trị viên doanh nghiệp nếu bạn cần quyền này."* | SCR-09 |
| **MSG-31** | Chặn | *"Gói dịch vụ của doanh nghiệp không bao gồm mô-đun **{tên mô-đun}**. Vui lòng liên hệ bộ phận hỗ trợ để nâng gói."* (NT-23) | SCR-09 |
| **MSG-32** | Chặn | *"Không tìm thấy nội dung bạn yêu cầu. Nội dung có thể đã bị xoá hoặc bạn không có quyền xem."* | SCR-09 |
| **MSG-33** | Cảnh báo | *"Nội dung của thông báo này không còn truy cập được."* | SCR-07 |
| **MSG-34** | Cảnh báo | *"{Đối tượng} **{tên}** đang ở trạng thái **{trạng thái}** nên không thực hiện được thao tác này. Tải lại trang để xem trạng thái mới."* — **mã chung** khi người khác vừa đổi trạng thái bản ghi hoặc thao tác không áp dụng cho trạng thái hiện tại | Khuôn chuẩn §13.4 · SCR-18, SCR-19, SCR-51, SCR-52, SCR-54-M7, SCR-66 |

> ⚠️ **MSG-32 dùng chung cho ba trường hợp**: đối tượng không tồn tại · đối tượng đã bị xoá · đối tượng thuộc tenant khác. **Phân biệt ba trường hợp này là một lỗ hổng cô lập** — người dùng tenant A sẽ dò được định danh nào tồn tại ở tenant B (NT-02, FR-76 kịch bản 2).

## 15.5. Nhóm hạn mức — MSG-40 → MSG-49

> Mọi thông điệp nhóm này **bắt buộc nêu đủ ba thành phần: hạn mức · số hiện tại · cách xử lý** (NT-22, NFR-27). Không được là lỗi kỹ thuật chung chung.

| Mã | Kiểu | Nội dung | Dùng ở |
|---|---|---|---|
| **MSG-40** | Chặn | *"Không thêm được tài khoản mới. Gói **{tên gói}** cho phép tối đa **{hạn mức}** người dùng, doanh nghiệp đang có **{hiện tại}**. Hãy khoá bớt tài khoản không dùng, hoặc liên hệ bộ phận hỗ trợ để nâng gói."* | SCR-35, SCR-36 |
| **MSG-41** | Chặn | *"Không tải tệp lên được. Gói **{tên gói}** cho phép **{hạn mức} GB** dung lượng, doanh nghiệp đã dùng **{hiện tại} GB**. Hãy xoá bớt tệp không cần, hoặc liên hệ nâng gói. **Việc đọc và xử lý đơn hiện có không bị ảnh hưởng.**"* | SCR-52, SCR-62 |
| **MSG-42** | Chặn | *"Không gửi được đơn mới. Gói **{tên gói}** cho phép **{hạn mức}** đơn mỗi tháng, doanh nghiệp đã gửi **{hiện tại}** đơn trong tháng {tháng}. Bộ đếm sẽ đặt lại vào ngày 01 tháng sau."* | SCR-51, SCR-52 |
| **MSG-43** | Chặn | *"Không xuất bản thêm mẫu đơn được. Gói **{tên gói}** cho phép **{hạn mức}** mẫu đơn đã xuất bản, hiện có **{hiện tại}**. Hãy thu hồi bớt mẫu đơn không dùng, hoặc liên hệ nâng gói."* | SCR-40, SCR-40-M1 |
| **MSG-44** | Chặn | *"Đã dùng hết lượt hỏi trợ lý ảo trong tháng. Gói **{tên gói}** cho phép **{hạn mức}** lượt mỗi tháng. Bộ đếm sẽ đặt lại vào ngày 01 tháng sau, hoặc bạn có thể dùng khoá riêng của doanh nghiệp."* | SCR-64 |
| **MSG-45** | Chặn | *"Không thêm được đơn vị mới. Gói **{tên gói}** cho phép tối đa **{hạn mức}** đơn vị, doanh nghiệp đang có **{hiện tại}**."* | SCR-31, SCR-31-M1 |

## 15.6. Nhóm lỗi hệ thống và dịch vụ ngoài — MSG-50 → MSG-59

| Mã | Kiểu | Nội dung | Dùng ở |
|---|---|---|---|
| **MSG-50** | Lỗi | *"Không tải được dữ liệu. Vui lòng thử lại."* Kèm nút **Thử lại** và mã tham chiếu 8 ký tự để báo hỗ trợ | Mọi màn hình |
| **MSG-51** | Lỗi | *"Không kết nối được tới dữ liệu doanh nghiệp. Vui lòng thử lại sau."* — **không hiển thị tên máy chủ hay tên cơ sở dữ liệu** (NFR-27) | SCR-02, SCR-15, SCR-23 |
| **MSG-52** | Cảnh báo | *"Thao tác đã hoàn tất nhưng không gửi được thư thông báo. Bạn có thể gửi lại."* Kèm nút **Gửi lại** (BR-70, FR-60 kịch bản 3) | SCR-17, SCR-18, SCR-25, SCR-36 |
| **MSG-53** | Lỗi | *"Không tạo được yêu cầu thanh toán. Vui lòng thử lại sau ít phút."* | SCR-19 |
| **MSG-54** | Tại chỗ | *"Tệp bản sao không đúng định dạng. Chỉ chấp nhận tệp .sql hoặc .zip do Hệ thống xuất ra."* | SCR-23 |
| **MSG-55** | Chặn | *"Tệp bản sao thuộc doanh nghiệp **{mã trong tệp}**, không khớp doanh nghiệp đích **{mã đích}**. Không thể phục hồi chéo giữa hai doanh nghiệp."* | SCR-23 |
| **MSG-56** | Cảnh báo | *"Tệp bản sao này đã được dọn theo chính sách giữ 7 bản gần nhất."* | SCR-23 |
| **MSG-57** | Lỗi | *"Trợ lý ảo hiện không trả lời được. Vui lòng thử lại sau ít phút."* Câu hỏi vẫn được giữ trong lịch sử | SCR-64 |
| **MSG-58** | Lỗi | *"Dữ liệu gửi lên chưa hợp lệ ở {N} ô. Sửa các ô được đánh dấu rồi gửi lại."* Mỗi ô lỗi hiện thông điệp riêng ngay dưới ô — với đơn từ là thông báo tuỳ biến Tenant Admin đã khai | Mọi biểu mẫu |
| **MSG-59** | Lỗi | *"Hệ thống gặp sự cố nên thao tác chưa được thực hiện. Vui lòng thử lại sau ít phút; nếu vẫn lỗi, báo hỗ trợ kèm mã tham chiếu {mã}."* Dùng cho thao tác **ghi** — `MSG-50` chỉ nói *không tải được dữ liệu* | Mọi màn hình |

## 15.7. Nhóm ràng buộc dữ liệu nền tảng — MSG-60 → MSG-69

| Mã | Kiểu | Nội dung | Dùng ở |
|---|---|---|---|
| **MSG-60** | Chặn | *"Không xoá được gói **{tên gói}** vì có **{N}** hợp đồng đang tham chiếu. Bạn chỉ có thể đánh dấu **ngừng bán** — tenant đang dùng gói vẫn hoạt động bình thường."* (BR-03) | SCR-11 |
| **MSG-61** | Tại chỗ | *"Giá trị **{giá trị}** đã tồn tại. Vui lòng nhập giá trị khác."* | Mọi màn hình có ràng buộc duy nhất |
| **MSG-62** | Chặn | *"Chưa có gói dịch vụ nào đang bán. Hãy tạo ít nhất một gói trước khi khởi tạo doanh nghiệp."* Kèm nút dẫn sang SCR-12 | SCR-13, SCR-14 |
| **MSG-63** | Tại chỗ | *"Mã doanh nghiệp **{mã}** đã tồn tại. Vui lòng chọn mã khác."* — kiểm **trước khi cấp phát bất cứ tài nguyên nào** (BR-01) | SCR-14 |
| **MSG-64** | Lỗi | *"Khởi tạo doanh nghiệp thất bại ở bước **{tên bước}**: {lý do cụ thể}. Dữ liệu dở dang đã được đánh dấu, bạn có thể chạy lại hoặc xoá dấu vết."* (BR-05) | SCR-14, SCR-15 |
| **MSG-65** | Chặn | *"Chưa được phép xoá dữ liệu. Doanh nghiệp chấm dứt ngày {ngày chấm dứt}, dữ liệu được giữ tối thiểu 90 ngày. Ngày sớm nhất được phép xoá là **{ngày}**."* (BR-07) | SCR-15, SCR-15-M3 |
| **MSG-66** | Tại chỗ | *"Khoảng thời gian chồng lấn với kỳ hợp đồng trước ({từ ngày} – {đến ngày}). Kỳ mới phải bắt đầu sau ngày kết thúc của kỳ liền trước."* | SCR-16 |
| **MSG-67** | Chặn | *"Kỳ hợp đồng này đã có hoá đơn **{số hoá đơn}** ở trạng thái {trạng thái}. Mỗi kỳ chỉ lập một hoá đơn chưa huỷ."* Kèm liên kết mở hoá đơn đó (BR-09) | SCR-16, SCR-17-M1 |
| **MSG-68** | Chặn | *"Hoá đơn này đã được huỷ. Vui lòng liên hệ bộ phận hỗ trợ."* | SCR-19 |
| **MSG-69** | Cảnh báo | *"Không có gói dịch vụ nào đáp ứng đủ mức sử dụng hiện tại của doanh nghiệp."* | SCR-21 |

## 15.8. Nhóm ràng buộc dữ liệu tenant — MSG-70 → MSG-89

| Mã | Kiểu | Nội dung | Dùng ở |
|---|---|---|---|
| **MSG-70** | Chặn | *"Bạn có thay đổi chưa lưu. Rời khỏi trang sẽ mất các thay đổi này."* Ba nút: **Lưu và rời đi** · **Rời đi không lưu** · **Ở lại** | Mọi biểu mẫu |
| **MSG-71** | Chặn | *"Không khoá được tài khoản này vì đây là tài khoản quản trị nền tảng đang hoạt động cuối cùng. Hãy tạo tài khoản quản trị khác trước."* (BR-12) | SCR-25 |
| **MSG-72** | Chặn | *"Đã đạt giới hạn 5 cấp tổ chức. Không thêm được cấp thứ 6."* (BR-20) | SCR-30 |
| **MSG-73** | Chặn | *"Không đổi được thứ tự cấp vì sẽ làm đơn vị **{tên}** ở cấp thấp hơn đơn vị con của nó."* | SCR-30 |
| **MSG-74** | Chặn | *"Không xoá được cấp **{tên cấp}** vì còn **{N}** đơn vị đang dùng cấp này. Hãy chuyển các đơn vị đó sang cấp khác trước."* | SCR-30 |
| **MSG-75** | Chặn | *"Không đặt được **{đơn vị A}** làm đơn vị con của **{đơn vị B}** vì sẽ tạo vòng lặp trong cây tổ chức."* (BR-19) | SCR-31, SCR-31-M1 |
| **MSG-76** | Chặn | *"Đơn vị cha đang ở cấp **{tên cấp cha}**. Đơn vị con phải ở cấp liền sau là **{tên cấp con}**."* (BR-21) | SCR-31, SCR-31-M1 |
| **MSG-77** | Chặn | *"Không xoá được đơn vị **{tên}** vì còn **{N} nhân viên** và **{M} đơn vị con**. Hãy điều chuyển hết sang đơn vị khác trước."* (BR-22) | SCR-31-M2 |
| **MSG-78** | Chặn | *"Không xoá được chức danh **{tên}** vì **{N}** nhân viên đang giữ chức danh này."* (BR-23) | SCR-32 |
| **MSG-79** | Chặn | *"Không xoá được vai trò **{tên}** vì **{N}** người đang được gán vai trò này: {danh sách tên}."* Kèm liên kết mở SCR-35 đã lọc (BR-25) | SCR-33 |
| **MSG-80** | Chặn | *"Vai trò này không có quyền nào. Người được gán sẽ không truy cập được chức năng nào. Bạn vẫn muốn lưu?"* Hai nút: **Vẫn lưu** · **Quay lại chọn quyền** | SCR-34 |
| **MSG-81** | Chặn | *"Không thực hiện được vì **{họ tên}** là người duy nhất còn giữ vai trò quản trị doanh nghiệp. Doanh nghiệp phải luôn còn ít nhất một quản trị viên."* (BR-30) | SCR-35, SCR-36-M1, SCR-36-M3 |
| **MSG-82** | Chặn | *"Bạn không thể tự gỡ vai trò quản trị doanh nghiệp của chính mình."* (BR-29) | SCR-36-M1 |
| **MSG-83** | Chặn | *"Không xoá được **{họ tên}** vì người này đang là trưởng của đơn vị: {danh sách}. Hãy gán trưởng đơn vị khác trước."* | SCR-36-M3 |
| **MSG-84** | Tại chỗ | *"Tệp không hợp lệ. Chỉ chấp nhận {danh sách đuôi}, dung lượng tối đa {N} MB. Tệp bạn chọn là {đuôi thật}, {kích thước thật} MB."* (NFR-16) | SCR-37, SCR-52, SCR-62 |
| **MSG-85** | Chặn | *"Không xoá được lĩnh vực **{tên}** vì còn **{N}** mẫu đơn thuộc lĩnh vực này."* | SCR-39 |
| **MSG-86** | Tại chỗ | *"Mã mẫu đơn **{mã}** đã tồn tại. Mã mẫu đơn là thành phần của mã đơn nên phải duy nhất trong doanh nghiệp."* (BR-49) | SCR-41 |
| **MSG-87** | Cảnh báo | *"Quy trình **{tên}** có điều kiện không giải được với mẫu đơn này:"* kèm bảng liệt kê từng điều kiện, ví dụ *"Bước 2 có điều kiện `so_tien > 5000000` nhưng mẫu đơn không có trường `so_tien`."* Vẫn lưu được nhưng **chặn xuất bản** (BR-47) | SCR-41 |
| **MSG-88** | Tại chỗ | *"Mã trường **{mã}** đã tồn tại trong mẫu đơn này. Mã trường phải duy nhất vì điều kiện quy trình tham chiếu tới nó."* (BR-33) | SCR-42, SCR-42-M1 |
| **MSG-89** | Chặn | *"Không xoá được quy trình **{tên}** vì **{N}** mẫu đơn đang tham chiếu: {danh sách}."* | SCR-45 |

## 15.9. Nhóm ràng buộc nghiệp vụ quy trình và đơn từ — MSG-90 → MSG-117

| Mã | Kiểu | Nội dung | Dùng ở |
|---|---|---|---|
| **MSG-90** | Chặn | *"Đã đạt giới hạn 7 bước mỗi quy trình. Nếu cần nhiều bước hơn, hãy xem lại có thể gộp bước nào không."* (BR-51) | SCR-46 |
| **MSG-91** | Chặn | *"Đây là bước **luôn áp dụng** duy nhất của quy trình. Xoá nó thì mọi bước còn lại đều có điều kiện, và sẽ có đơn không sinh được bước nào."* (BR-87) | SCR-46 |
| **MSG-93** | Chặn | *"Bước **{tên bước}** có thể giải ra nhiều người xử lý nhưng chưa chọn luật chọn. Hệ thống không tự gán luật nào — bạn phải chọn."* (FR-39 kịch bản 2) | SCR-47, SCR-46-M1 |
| **MSG-94** | Tại chỗ | *"Bước xác định người xử lý theo **một người cụ thể** nên phải chọn người."* (FR-39 kịch bản 3, chiều 1) | SCR-47 |
| **MSG-96** | Cảnh báo | *"Bước này vừa được **{họ tên}** {hành động} lúc {thời điểm}. Đơn đã chuyển sang bước tiếp theo."* (BR-56, FR-50 kịch bản 3) | SCR-53, SCR-54, SCR-54-M1 → M4 |
| **MSG-97** | Cảnh báo | *"Việc này vừa được **{họ tên}** nhận."* | SCR-58, SCR-54 |
| **MSG-98** | Chặn | *"Không chuyển tiếp cho **{họ tên}** được vì người này đã xử lý đơn ở bước {tên bước} trước đó. Quy tắc này ngăn tình trạng đơn bị đùn đẩy vòng tròn."* (BR-59, NT-16) | SCR-54-M4 |
| **MSG-99** | Chặn | *"Không chuyển tiếp cho **{họ tên}** được vì người này có thứ bậc chức danh thấp hơn bạn và không phải cấp trên của bạn trong cây tổ chức."* (BR-60) | SCR-54-M4 |
| **MSG-100** | Chặn | *"Không ghi đè được cho **{họ tên}** vì người này không thuộc đơn vị bạn phụ trách."* (BR-66) | SCR-54-M5 |
| **MSG-101** | Chặn | *"Đơn đã được xử lý nên không thu hồi được. Bạn có thể gửi **đề nghị huỷ** để **{họ tên người đang giữ đơn}** quyết định."* Kèm nút mở SCR-54-M7 (BR-54, FR-47 kịch bản 2) | SCR-54-M6 |
| **MSG-102** | Chặn | *"Đơn này đã có một đề nghị huỷ đang chờ **{họ tên}** quyết định."* | SCR-54-M7 |
| **MSG-103** | Chặn | *"Đơn vị của bạn chưa có trưởng đơn vị nên chưa ai quyết định được đề nghị này. Vui lòng liên hệ quản trị viên doanh nghiệp."* | SCR-54-M8 |
| **MSG-104** | Cảnh báo | *"Đơn này không còn ở trạng thái cần hiệu chỉnh. Trạng thái hiện tại: {trạng thái}."* | SCR-55 |
| **MSG-105** | Cảnh báo | *"Đề nghị này vừa được **{họ tên}** {chấp thuận / từ chối} lúc {thời điểm}."* | SCR-56 |
| **MSG-106** | Tại chỗ | *"Bạn không thể uỷ quyền cho chính mình."* | SCR-57 |
| **MSG-107** | Tại chỗ | *"Ngày kết thúc phải bằng hoặc sau ngày bắt đầu."* | SCR-57 |
| **MSG-108** | Chặn | *"Khoảng thời gian này chồng lấn với uỷ quyền đang có ({từ ngày} – {đến ngày}, uỷ quyền cho {họ tên}). Mỗi khoảng thời gian chỉ uỷ quyền cho một người."* | SCR-57 |
| **MSG-109** | Chặn | *"Không tạo được uỷ quyền vì **{họ tên}** đang uỷ quyền ngược lại cho bạn trong khoảng thời gian trùng. Việc này tạo vòng uỷ quyền."* (BR-67, FR-56 kịch bản 3) | SCR-57 |
| **MSG-110** | Chặn | *"Tệp không đúng cấu trúc. Thiếu cột: **{danh sách}**. Thừa cột: **{danh sách}**. Hãy tải tệp mẫu và điền vào đó."* (FR-80 kịch bản 4) | SCR-65 |
| **MSG-111** | Chặn | *"Tệp vượt giới hạn: tối đa **500 dòng** và **2 MB** cho một lần nhập. Hãy chia thành nhiều tệp nhỏ hơn."* | SCR-65 |
| **MSG-112** | Chặn | *"Tệp có **{X}** dòng hợp lệ nhưng gói dịch vụ của bạn chỉ còn **{K}** suất người dùng (đang dùng {N}/{M}). **Chưa tài khoản nào được tạo.** Hãy giảm số dòng hoặc nâng gói dịch vụ."* (FR-80 kịch bản 3, FR-74) | SCR-65 |
| **MSG-113** | Chặn | *"{Đối tượng} chưa đủ điều kiện {thao tác}: còn {N} mục chưa đạt."* Kèm danh sách từng mục chưa đạt và liên kết sửa | SCR-40-M1, SCR-46-M1 |
| **MSG-114** | Chặn | *"Đơn chưa được ai xử lý nên bạn có thể **thu hồi** trực tiếp thay vì gửi đề nghị huỷ."* Kèm nút mở SCR-54-M6 *(chiều ngược của MSG-101)* | SCR-54-M7 |
| **MSG-115** | Chặn | *"Bước này đã có một đề nghị chuyển việc đang chờ **{họ tên}** quyết định."* | SCR-54-M8 |
| **MSG-116** | Chặn | *"Loại đơn **{tên mẫu đơn}** đã dùng hết 9.999 số thứ tự của tháng {tháng/năm}. Vui lòng liên hệ quản trị viên doanh nghiệp."* (BR-49) | SCR-52 |
| **MSG-117** | Chặn | *"Huỷ đơn **{mã đơn}**? Đơn sẽ chuyển sang *đã huỷ* và không gửi lại được nữa. **{họ tên}** — người yêu cầu hiệu chỉnh — sẽ nhận thông báo."* Hai nút **Huỷ đơn** · **Quay lại** *(UC-F08 A2)* | SCR-55 |

## 15.10. Mẫu thông báo trạng thái rỗng

Trạng thái rỗng không dùng mã `MSG-xx` vì nội dung gắn chặt với từng màn hình, nhưng **bắt buộc theo cùng một khuôn ba phần**:

| Thành phần | Yêu cầu | Ví dụ ở SCR-30 |
|---|---|---|
| **Nói rõ đang rỗng** | Một câu ngắn | *"Chưa khai cấp tổ chức nào."* |
| **Giải thích màn hình này để làm gì** | Bằng ngôn ngữ nghiệp vụ, không dùng thuật ngữ kỹ thuật | *"Cấp tổ chức là các bậc trong sơ đồ công ty bạn, ví dụ Phòng ban → Bộ phận → Nhóm."* |
| **Nêu bước tiếp theo** | Một nút hành động chính | Nút **Thêm cấp** |

**Ba biến thể bắt buộc phân biệt:**

| Biến thể | Khi nào | Khác nhau ở |
|---|---|---|
| **Rỗng do chưa có dữ liệu** | Chưa ai tạo bản ghi nào | Có nút hành động chính, có phần giải thích |
| **Rỗng do bộ lọc** | Có dữ liệu nhưng không khớp bộ lọc | *"Không có {đối tượng} nào khớp bộ lọc."* kèm nút **Xoá bộ lọc**, **không** có nút tạo mới |
| **Rỗng là trạng thái tốt** | Không có việc quá hạn, không có cảnh báo, hàng đợi trống | Dấu tích xanh, câu khẳng định tích cực. Ví dụ: *"Bạn không có việc nào đang chờ xử lý."* |

---

# 16. MẪU THƯ VÀ THÔNG BÁO HỆ THỐNG

## 16.0. Quy ước chung

| Nội dung | Quy ước |
|---|---|
| **Hai kênh** | `MAIL-xx` là thư điện tử (FR-60) · `NOTI-xx` là thông báo trong ứng dụng (FR-59) |
| **Quan hệ hai kênh** | **Mọi sự kiện có gửi thư đều phải có bản thông báo trong ứng dụng.** Thư điện tử chỉ là kênh bổ sung (BR-68). Chiều ngược lại không bắt buộc |
| **Ngôn ngữ** | Nội dung thư theo `users.language` của **người nhận**, không theo ngôn ngữ của người gây ra sự kiện (BR-69, FR-60 kịch bản 2) |
| **Chữ ký và nhận diện** | Thư gửi cho người dùng tenant mang logo và tên doanh nghiệp (FR-27). Thư nền tảng mang nhận diện nền tảng |
| **Nội dung do tenant nhập** | Giữ nguyên ngôn ngữ gốc, không dịch (OS-09) |
| **Lỗi gửi thư** | Nghiệp vụ **vẫn hoàn tất bình thường**; lỗi được ghi nhật ký; `notifications.email_sent` giữ `false` để gửi lại (BR-70, FR-60 kịch bản 3, NFR-22) |
| **Tham số** | `{...}` là chỗ điền giá trị thật lúc chạy |

## 16.1. Danh mục mẫu thư — MAIL-01 → MAIL-09

| Mã | Mốc sự kiện | Người nhận | FR |
|---|---|---|---|
| **MAIL-01** | Khởi tạo doanh nghiệp hoàn tất | `tenants.admin_email` | FR-02 |
| **MAIL-02** | Yêu cầu đặt lại mật khẩu | Người yêu cầu | FR-16 |
| **MAIL-03** | Được giao xử lý một bước | Người được giao | FR-60 |
| **MAIL-04** | Đơn được duyệt và hoàn tất | Người gửi đơn | FR-60 |
| **MAIL-05** | Đơn bị từ chối | Người gửi đơn | FR-60 |
| **MAIL-06** | Đơn bị yêu cầu hiệu chỉnh | Người gửi đơn | FR-60 |
| **MAIL-07** | Tài khoản được tạo hoặc đặt lại mật khẩu | Nhân viên hoặc quản trị viên liên quan | FR-23, FR-11, FR-60 |
| **MAIL-08** | Hoá đơn mới kèm liên kết thanh toán | `tenants.admin_email` | FR-05, FR-60 |
| **MAIL-09** | Bước sắp quá hạn hoặc đã quá hạn | Người đang giữ bước | FR-61 |

## 16.2. Nội dung từng mẫu thư

### MAIL-01 — Kích hoạt doanh nghiệp

| | |
|---|---|
| **Kích hoạt khi** | SCR-14 hoàn tất cả 6 bước khởi tạo |
| **Người nhận** | `tenants.admin_email` |
| **Tiêu đề** | `[{Tên hệ thống}] Doanh nghiệp {tên doanh nghiệp} đã được khởi tạo` |

```
Kính gửi Quý doanh nghiệp {tên doanh nghiệp},

Không gian làm việc của Quý doanh nghiệp đã sẵn sàng.

  Địa chỉ đăng nhập   {địa chỉ có chứa mã doanh nghiệp}
  Mã doanh nghiệp     {mã}
  Tên đăng nhập       {tên đăng nhập quản trị đầu tiên}
  Mật khẩu ban đầu    {mật khẩu}

Vui lòng đổi mật khẩu ngay trong lần đăng nhập đầu tiên.

Gói dịch vụ  {tên gói} · {chu kỳ} tháng
Hiệu lực     {ngày bắt đầu} – {ngày hết hạn}

Các bước nên làm trước tiên:
  1. Khai cấp tổ chức và dựng cây đơn vị
  2. Khai chức danh và thứ bậc
  3. Tạo vai trò và thêm nhân viên
  4. Dựng mẫu đơn và quy trình đầu tiên

Trân trọng,
{Tên hệ thống}
```

### MAIL-02 — Đặt lại mật khẩu

| | |
|---|---|
| **Kích hoạt khi** | SCR-03 gửi yêu cầu, **và địa chỉ thư có tồn tại** |
| **Tiêu đề** | `[{Tên hệ thống}] Đặt lại mật khẩu` |

```
Xin chào {họ tên},

Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản
{tên đăng nhập}.

    [ ĐẶT LẠI MẬT KHẨU ]      ← liên kết một lần, hạn 30 phút

Liên kết hết hiệu lực lúc {thời điểm}.

Nếu bạn không yêu cầu việc này, hãy bỏ qua thư. Mật khẩu hiện
tại của bạn vẫn giữ nguyên.

Trân trọng,
{Tên hệ thống}
```

> Địa chỉ thư không tồn tại thì **không gửi thư nào**, nhưng SCR-03 vẫn hiển thị MSG-20 như trường hợp tồn tại (FR-16 kịch bản 4).

### MAIL-03 — Được giao xử lý một bước

| | |
|---|---|
| **Kích hoạt khi** | Một `ticket_steps` được phân công cho người dùng — lúc gửi đơn, chuyển bước, chuyển tiếp, ghi đè, hoặc theo uỷ quyền |
| **Tiêu đề** | `[{Tên doanh nghiệp}] Đơn {mã đơn} chờ bạn xử lý` |

```
Xin chào {họ tên người nhận},

Bạn được giao xử lý một đơn.

  Mã đơn       {mã đơn}
  Loại đơn     {tên mẫu đơn}
  Người gửi    {họ tên} · {chức danh} · {đơn vị}
  Bước         {số thứ tự}/{tổng số} — {tên bước}
  Hạn xử lý    {thời điểm}  ({còn N giờ})

{Nếu do uỷ quyền:}
  Bạn xử lý bước này thay mặt {họ tên người uỷ quyền}.

{Nếu do chuyển tiếp:}
  {họ tên người chuyển} đã chuyển tiếp đơn này cho bạn.
  Lý do: "{lý do}"

Tóm tắt nội dung đơn:
  {nhãn trường 1}: {giá trị}
  {nhãn trường 2}: {giá trị}
  {nhãn trường 3}: {giá trị}

    [ XEM VÀ XỬ LÝ ĐƠN ]

Trân trọng,
{Tên doanh nghiệp}
```

### MAIL-04 — Đơn được duyệt

| | |
|---|---|
| **Kích hoạt khi** | Đơn không còn bước nào chưa xử lý, `tickets.status` chuyển `APPROVED` (§4.2, FR-51) |
| **Tiêu đề** | `[{Tên doanh nghiệp}] Đơn {mã đơn} đã được duyệt` |

```
Xin chào {họ tên người gửi},

Đơn của bạn đã được duyệt.

  Mã đơn            {mã đơn}
  Loại đơn          {tên mẫu đơn}
  Gửi lúc           {thời điểm gửi}
  Hoàn tất lúc      {thời điểm hoàn tất}
  Tổng thời gian    {N ngày M giờ}

Đã đi qua:
  Bước 1 {tên bước} — {họ tên} duyệt lúc {thời điểm}
  Bước 2 {tên bước} — {họ tên} duyệt lúc {thời điểm}

    [ XEM CHI TIẾT ĐƠN ]

Trân trọng,
{Tên doanh nghiệp}
```

### MAIL-05 — Đơn bị từ chối

| | |
|---|---|
| **Kích hoạt khi** | Một bước bị từ chối, `tickets.status` chuyển `REJECTED` |
| **Tiêu đề** | `[{Tên doanh nghiệp}] Đơn {mã đơn} bị từ chối` |

```
Xin chào {họ tên người gửi},

Đơn của bạn đã bị từ chối.

  Mã đơn       {mã đơn}
  Loại đơn     {tên mẫu đơn}
  Người từ chối {họ tên} · {chức danh}
  Tại bước     {số thứ tự} — {tên bước}
  Thời điểm    {thời điểm}

Lý do từ chối:
  "{lý do}"

Đơn đã kết thúc, các bước còn lại không được thực hiện.
Nếu cần, bạn có thể tạo một đơn mới.

    [ XEM CHI TIẾT ĐƠN ]

Trân trọng,
{Tên doanh nghiệp}
```

> **Lý do từ chối luôn có nội dung** vì SCR-54-M2 bắt buộc nhập (BR-55).

### MAIL-06 — Đơn bị yêu cầu hiệu chỉnh

| | |
|---|---|
| **Kích hoạt khi** | `tickets.status` chuyển `REVISION_REQUESTED` |
| **Tiêu đề** | `[{Tên doanh nghiệp}] Đơn {mã đơn} cần bạn hiệu chỉnh` |

```
Xin chào {họ tên người gửi},

Đơn của bạn cần được bổ sung hoặc sửa lại.

  Mã đơn          {mã đơn}
  Loại đơn        {tên mẫu đơn}
  Người yêu cầu   {họ tên} · {chức danh}
  Tại bước        {số thứ tự} — {tên bước}
  Lần hiệu chỉnh  {N}/3  ·  còn {3-N} lần

Nội dung cần sửa:
  "{nội dung}"

{Nếu người duyệt chỉ định trường cụ thể:}
Các trường cần sửa: {danh sách nhãn trường}

Sau khi sửa và gửi lại, đơn sẽ quay về đúng bước này.
Kết quả duyệt của các bước trước vẫn giữ nguyên.

    [ SỬA VÀ GỬI LẠI ]

Trân trọng,
{Tên doanh nghiệp}
```

### MAIL-07 — Tài khoản được tạo hoặc đặt lại mật khẩu

| | |
|---|---|
| **Kích hoạt khi** | SCR-36 tạo nhân viên · SCR-36-M2 đặt lại mật khẩu · SCR-25 tạo hoặc đặt lại tài khoản quản trị nền tảng |
| **Tiêu đề** | `[{Tên doanh nghiệp}] Tài khoản của bạn đã sẵn sàng` *(hoặc)* `Mật khẩu của bạn đã được đặt lại` |

```
Xin chào {họ tên},

{Biến thể tạo mới:}
Tài khoản của bạn trên hệ thống quản lý đơn từ nội bộ của
{tên doanh nghiệp} đã được tạo.

{Biến thể đặt lại:}
Quản trị viên đã đặt lại mật khẩu cho tài khoản của bạn.

  Địa chỉ đăng nhập  {địa chỉ}
  Tên đăng nhập      {tên đăng nhập}
  Mật khẩu           {mật khẩu}

  Đơn vị             {tên đơn vị}
  Chức danh          {tên chức danh}

Vui lòng đổi mật khẩu ngay trong lần đăng nhập đầu tiên.
Không chia sẻ mật khẩu này với bất kỳ ai.

    [ ĐĂNG NHẬP ]

Trân trọng,
{Tên doanh nghiệp}
```

### MAIL-08 — Hoá đơn mới

| | |
|---|---|
| **Kích hoạt khi** | SCR-17-M1 lập hoá đơn · nút gửi lại ở SCR-17 và SCR-18 |
| **Người nhận** | `tenants.admin_email` |
| **Tiêu đề** | `[{Tên hệ thống}] Hoá đơn {số hoá đơn} — hạn thanh toán {ngày}` |

```
Kính gửi Quý doanh nghiệp {tên doanh nghiệp},

  Số hoá đơn        {số hoá đơn}
  Gói dịch vụ       {tên gói} · {chu kỳ} tháng
  Kỳ hợp đồng       {từ ngày} – {đến ngày}
  Ngày lập          {ngày}
  Hạn thanh toán    {ngày}

  SỐ TIỀN           {số tiền} VND
                    (chưa bao gồm thuế GTGT)

    [ THANH TOÁN NGAY ]

Sau khi thanh toán thành công, dịch vụ sẽ được gia hạn tự động
tới ngày {ngày hết hạn mới}.

Trân trọng,
{Tên hệ thống}
```

### MAIL-09 — Bước sắp quá hạn hoặc đã quá hạn

| | |
|---|---|
| **Kích hoạt khi** | Bộ định thời phát hiện bước còn dưới 25% thời hạn, hoặc đã quá hạn (FR-61, CH-12) |
| **Người nhận** | Người đang giữ bước |
| **Tần suất** | Mỗi bước gửi tối đa **2 lần**: một lần nhắc trước hạn, một lần khi vừa quá hạn. Không gửi lặp mỗi ngày |
| **Tiêu đề** | `[{Tên doanh nghiệp}] Đơn {mã đơn} sắp quá hạn` *(hoặc)* `đã quá hạn {N} ngày` |

```
Xin chào {họ tên},

{Biến thể nhắc trước:}
Một đơn bạn đang giữ sắp tới hạn xử lý.

{Biến thể quá hạn:}
Một đơn bạn đang giữ đã quá hạn xử lý.

  Mã đơn       {mã đơn}
  Loại đơn     {tên mẫu đơn}
  Người gửi    {họ tên}
  Bước         {số thứ tự}/{tổng số} — {tên bước}
  Nhận lúc     {thời điểm}
  Hạn xử lý    {thời điểm}   ({còn N giờ} / {quá hạn N ngày})

    [ XỬ LÝ NGAY ]

Nếu bạn không thể xử lý, hãy dùng chức năng xin chuyển việc
hoặc khai uỷ quyền.

Trân trọng,
{Tên doanh nghiệp}
```

> **Hệ thống chỉ cảnh báo, không tự chuyển đơn sang người khác** (BR-71, FR-61 kịch bản 2).

## 16.3. Danh mục thông báo trong ứng dụng — NOTI-01 → NOTI-13

Ánh xạ một–một với 13 giá trị `NotificationType` ở mục 9.1. Người nhận và nơi phát sinh của NOTI-09 → NOTI-13 ở §16.4.

| Mã | `notifications.type` | Tiêu đề | Nội dung | Liên kết tới | Thư kèm theo |
|---|---|---|---|---|---|
| **NOTI-01** | `TICKET_ASSIGNED` | *Bạn được giao xử lý đơn {mã đơn}* | *"{tên mẫu đơn} của {họ tên người gửi} · bước {k}/{n} {tên bước} · hạn {thời điểm}"* | SCR-54 | MAIL-03 |
| **NOTI-02** | `TICKET_APPROVED` | *Đơn {mã đơn} đã được duyệt* | *"{họ tên} đã duyệt ở bước {tên bước}"* — hoặc khi hoàn tất: *"Đơn đã hoàn tất sau {N} ngày"* | SCR-54 | MAIL-04 khi hoàn tất |
| **NOTI-03** | `TICKET_REJECTED` | *Đơn {mã đơn} bị từ chối* | *"{họ tên} từ chối ở bước {tên bước}. Lý do: {trích 100 ký tự đầu}"* | SCR-54 | MAIL-05 |
| **NOTI-04** | `TICKET_REVISION` | *Đơn {mã đơn} cần hiệu chỉnh* | *"{họ tên} yêu cầu sửa: {trích 100 ký tự đầu} · còn {3−N} lần"* | SCR-55 | MAIL-06 |
| **NOTI-05** | `DELEGATION_RECEIVED` | *{họ tên} uỷ quyền phê duyệt cho bạn* | *"Từ {ngày} đến {ngày}. Trong khoảng này, đơn lẽ ra giao cho {họ tên} sẽ chuyển sang bạn."* | SCR-57 | — |
| **NOTI-06** | `TICKET_OVERDUE` | *Đơn {mã đơn} {sắp / đã} quá hạn* | *"Bước {tên bước} · hạn {thời điểm} · {còn N giờ / quá hạn N ngày}"* | SCR-54 | MAIL-09 |
| **NOTI-07** | `ACCOUNT_CREATED` | *Tài khoản của bạn đã sẵn sàng* | *"Chào mừng bạn tới {tên doanh nghiệp}. Hãy đổi mật khẩu trong lần đăng nhập đầu tiên."* | SCR-06 | MAIL-07 |
| **NOTI-08** | `INVOICE_CREATED` | *Hoá đơn {số hoá đơn} — hạn thanh toán {ngày}* | *"Gói {tên gói} · {số tiền} VND · kỳ {từ ngày} – {đến ngày}"* | SCR-19 | MAIL-08 |
| **NOTI-09** | `TRANSFER_REQUESTED` | *{họ tên} xin chuyển việc đơn {mã đơn}* | *"Bước {tên bước} · đề xuất giao cho {họ tên người được đề xuất / Để bạn chọn} · Lý do: {trích 100 ký tự đầu}"* | SCR-56 | — |
| **NOTI-10** | `CANCEL_REQUESTED` | *{họ tên} đề nghị huỷ đơn {mã đơn}* | *"Đơn đã qua {N} bước. Lý do: {trích 100 ký tự đầu}. Trong lúc chờ bạn quyết định, đơn vẫn chạy bình thường."* | SCR-56 | — |
| **NOTI-11** | `REQUEST_DECIDED` | *Đề nghị {chuyển việc / huỷ} đơn {mã đơn} đã được {chấp thuận / từ chối}* | Chấp thuận chuyển việc: *"{họ tên} đã giao việc này cho {họ tên người nhận}."* · Chấp thuận huỷ: *"Đơn đã được huỷ."* · Từ chối: *"{họ tên} từ chối. Lý do: {trích 100 ký tự đầu}"* | SCR-54 | — |
| **NOTI-12** | `CONFIG_WARNING` | *Cảnh báo cấu hình — đơn {mã đơn} cần bạn xử lý* | Không giải được người xử lý (BR-46): *"Bước {tên bước} của quy trình {tên quy trình} không tìm được người xử lý hợp lệ nên được giao cho bạn. Hãy kiểm tra người duyệt và người nhận dự phòng của bước."* · Chạm trần 7 bước (BR-51): *"Đơn đã chạm giới hạn 7 bước nên dừng lại chờ bạn can thiệp."* | SCR-54 | — |
| **NOTI-13** | `TICKET_CANCELLED` | *Đơn {mã đơn} đã bị người gửi huỷ* | *"{họ tên người gửi} huỷ đơn thay vì sửa theo yêu cầu hiệu chỉnh của bạn lúc {thời điểm}."* — gửi người đã yêu cầu hiệu chỉnh (UC-F08 A2, SCR-55 *Huỷ đơn*) | SCR-54 | — |

> **`INVOICE_CREATED`** *(CH-23, BR-88)*. Bảng `notifications` (`06` §3.3.27) lưu số hoá đơn ở cột `ref_code` **dạng chuỗi** — hai vùng dữ liệu khác nhau không đặt khoá ngoại với nhau được.
>
> **NOTI-08 do chính phiên làm việc của tenant sinh ra**, không phải do phạm vi nền tảng ghi vào: khi Tenant Admin đăng nhập, phiên đó tra Master DB xem có hoá đơn nào chưa được báo rồi tự ghi thông báo vào vùng dữ liệu của mình. Cơ chế đầy đủ ở **thuật toán §5.8**. Hệ quả: thông báo xuất hiện ở **lần truy cập kế tiếp** của Tenant Admin, còn thư MAIL-08 vẫn gửi ngay lúc lập hoá đơn.

## 16.4. Người nhận và nơi phát sinh — NOTI-09 → NOTI-13

Bốn tình huống dưới đây **cần thông báo trong ứng dụng theo FR-59 và BR-68**:

| Mã | Tình huống | Người nhận | Nơi phát sinh | FR / BR |
|---|---|---|---|---|
| **NOTI-09** | Nhận đề nghị chuyển việc chờ quyết định | Trưởng đơn vị của người đề nghị | SCR-54-M8 *Gửi đề nghị* | FR-55 |
| **NOTI-10** | Nhận đề nghị huỷ đơn chờ quyết định | Người đang giữ đơn | SCR-54-M7 *Gửi đề nghị huỷ* | FR-58 |
| **NOTI-11** | Đề nghị của mình đã được quyết định | Người đã gửi đề nghị | SCR-56-M1, SCR-56-M2 | FR-55, FR-58 |
| **NOTI-12** | Đơn được đẩy lên Tenant Admin kèm cảnh báo cấu hình | Tenant Admin | Phân công không giải được ai (§5.2 `duPhong`) · đơn chạm trần 7 bước (SCR-52 *Gửi đơn*) | BR-46, BR-51 |

> **NOTI-12 không lẫn vào NOTI-01.** Khi đơn rơi về Tenant Admin vì lỗi cấu hình, Tenant Admin nhận **NOTI-12 thay vì NOTI-01** — đây là cảnh báo cần sửa cấu hình quy trình, không phải một việc được giao thông thường.
>
> **NOTI-13** *(UC-F08 A2)*: người gửi tự huỷ đơn đang chờ hiệu chỉnh ở SCR-55 → người đã yêu cầu hiệu chỉnh nhận NOTI-13. Không loại nào trong 12 loại cũ khớp *"đơn bị người gửi huỷ"* — NOTI-11 chỉ nói về đề nghị đã được quyết định. Cũng chỉ có bản trong ứng dụng.
>
> **Không có mẫu thư riêng.** Năm sự kiện NOTI-09 → NOTI-13 chỉ có bản trong ứng dụng; BR-68 chỉ bắt buộc chiều *có thư thì phải có thông báo trong ứng dụng*, không bắt buộc chiều ngược lại (§16.0).

---

# 17. MA TRẬN TRUY VẾT FR ↔ MÀN HÌNH

## 17.0. Quy ước đọc

| Nội dung | Quy ước |
|---|---|
| **Màn hình chính** | Nơi người dùng thực sự thực hiện chức năng |
| **Màn hình liên quan** | Nơi hiển thị kết quả, hoặc nơi đi tới chức năng |
| **Xử lý nền** | FR không có màn hình riêng. Cột này ghi **trigger** — điều gì kích hoạt xử lý |
| **Nguyên tắc** | Mọi FR phải có **màn hình chính**, hoặc có mô tả trigger ở cột *Xử lý nền*. Ô trống ở cả hai cột là lỗi tài liệu |

## 17.1. Ma trận FR có màn hình

### Phân hệ A — Quản trị nền tảng

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-01 | Quản lý gói dịch vụ và hạn mức | **SCR-12** | SCR-11, SCR-12-M1, SCR-14, SCR-16 |
| FR-02 | Khởi tạo tenant và cấp phát vùng dữ liệu | **SCR-14** | SCR-13, SCR-15, SCR-15-M2, SCR-10 |
| FR-03 | Chuyển trạng thái vòng đời tenant | **SCR-15-M1** | SCR-13, SCR-15, SCR-15-M3, SCR-02 |
| FR-04 | Gia hạn hợp đồng và đổi gói | **SCR-16** | SCR-16-M1, SCR-15, SCR-13, SCR-66 |
| FR-05 | Lập hoá đơn cho kỳ hợp đồng | **SCR-17-M1** | SCR-17, SCR-18, SCR-16, SCR-15, SCR-66 |
| FR-06 | Thanh toán trực tuyến và tự động gia hạn | **SCR-19** | SCR-20, SCR-18, SCR-17, SCR-66 |
| FR-07 | Giám sát mức sử dụng tài nguyên | **SCR-21** | SCR-15 tab *Mức sử dụng*, SCR-10, SCR-13 |
| FR-08 | Nâng cấp cấu trúc dữ liệu hàng loạt | **SCR-22** | SCR-15 tab *Kết nối dữ liệu*, SCR-10 |
| FR-09 | Sao lưu và phục hồi theo tenant | **SCR-23** | SCR-23-M1, SCR-15 |
| FR-10 | Nhật ký thao tác cấp nền tảng | **SCR-24** | SCR-15 |
| FR-11 | Quản lý tài khoản quản trị nền tảng | **SCR-25** | SCR-01 |

### Phân hệ B — Xác thực và tài khoản

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-12 | Đăng nhập phạm vi nền tảng | **SCR-01** | SCR-03, SCR-10 |
| FR-13 | Đăng nhập phạm vi tenant và xác lập ngữ cảnh | **SCR-02** | SCR-03, SCR-05, SCR-09, SCR-29, SCR-28 |
| FR-15 | Đổi mật khẩu | **SCR-05** | SCR-08, SCR-02 |
| FR-16 | Quên mật khẩu và đặt lại | **SCR-03**, **SCR-04** | SCR-01, SCR-02, MAIL-02 |
| FR-17 | Xem và cập nhật hồ sơ cá nhân | **SCR-06** | SCR-08 |

### Phân hệ C — Cơ cấu tổ chức và phân quyền

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-19 | Định nghĩa cấp tổ chức | **SCR-30** | SCR-31, SCR-29 |
| FR-20 | Dựng cây đơn vị và gán trưởng đơn vị | **SCR-31**, **SCR-31-M1** | SCR-31-M2, SCR-36, SCR-47 |
| FR-21 | Quản lý chức danh và thứ bậc | **SCR-32** | SCR-36, SCR-47 |
| FR-22 | Quản lý vai trò và tổ hợp quyền | **SCR-34** | SCR-33, SCR-36 tab *Vai trò* |
| FR-23 | Quản lý hồ sơ nhân viên | **SCR-36** | SCR-35, SCR-36-M2, SCR-36-M3, MAIL-07 |
| FR-24 | Gán vai trò cho người dùng | **SCR-36-M1** | SCR-36 tab *Vai trò*, SCR-35, SCR-32 |
| FR-25 | Khoá và mở khoá tài khoản nhân viên | **SCR-35-M1** | SCR-35, SCR-36 |
| FR-79 | Xuất và ẩn danh dữ liệu cá nhân | **SCR-36-M4**, **SCR-36-M5** | SCR-36, SCR-38 |
| FR-80 | Nhập nhân viên hàng loạt từ tệp bảng tính | **SCR-65** | SCR-35 |
| FR-26 | Xuất sơ đồ tổ chức | **SCR-31** *(nút Xuất sơ đồ)* | — |
| FR-27 | Cấu hình nhận diện doanh nghiệp | **SCR-37** | SCR-08, SCR-02 |

### Phân hệ D — Mẫu đơn động

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-29 | Quản lý danh mục lĩnh vực | **SCR-39** | SCR-40, SCR-41, SCR-51 |
| FR-30 | Tạo và sửa thông tin chung mẫu đơn | **SCR-41** | SCR-40 |
| FR-31 | Dựng bố cục trường bằng kéo–thả | **SCR-42** | SCR-42-M2, SCR-43, SCR-52 |
| FR-32 | Cấu hình ràng buộc và thông báo lỗi của trường | **SCR-42-M1** | SCR-42, SCR-43, SCR-52 |
| FR-33 | Xem trước mẫu đơn | **SCR-43** | SCR-42, SCR-44 |
| FR-34 | Xuất bản, thu hồi, nhân bản mẫu đơn | **SCR-40-M1**, **SCR-40-M2**, **SCR-40-M3** | SCR-40, SCR-42, SCR-43 |
| FR-35 | Đánh phiên bản mẫu đơn và neo đơn vào đúng phiên bản | **SCR-44** | SCR-40, SCR-43, SCR-51, SCR-54 |

### Phân hệ E — Quy trình và phân công

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-36 | Quản lý vòng đời định nghĩa quy trình | **SCR-45**, **SCR-46** | SCR-49, SCR-41 |
| FR-37 | Cấu hình bước quy trình và thứ tự | **SCR-46**, **SCR-47** | SCR-49 |
| FR-38 | Cấu hình điều kiện áp dụng bước | **SCR-48** | SCR-46, SCR-47, SCR-49, SCR-42 |
| FR-39 | Cấu hình phân công cho bước *(hai chiều)* | **SCR-47** | SCR-58, SCR-46-M1 |
| FR-40 | Gán quy trình cho mẫu đơn | **SCR-41** | SCR-45, SCR-49, SCR-40 |
| FR-41 | Sơ đồ quy trình tự sinh, chế độ chỉ xem | **SCR-49** | SCR-45, SCR-46, SCR-41 |

### Phân hệ F — Đơn từ và xử lý

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-43 | Tạo và lưu nháp đơn | **SCR-51**, **SCR-52** | SCR-53, SCR-29 |
| FR-44 | Gửi đơn và sinh mã đơn | **SCR-52** | SCR-54, SCR-53 |
| FR-47 | Thu hồi đơn đã gửi | **SCR-54-M6** | SCR-54, SCR-53, SCR-54-M7 |
| FR-48 | Danh sách đơn, tìm kiếm và lọc | **SCR-53** | SCR-54, SCR-29, SCR-08 |
| FR-49 | Dòng thời gian tiến độ đơn | **SCR-54** tab *Tiến độ xử lý* | SCR-53 |
| FR-50 | Xử lý bước: duyệt / từ chối / yêu cầu hiệu chỉnh | **SCR-54-M1**, **SCR-54-M2**, **SCR-54-M3** | SCR-54, SCR-53, SCR-55 |
| FR-52 | Chuyển tiếp hoặc trình cấp trên | **SCR-54-M4** | SCR-54 |
| FR-53 | Hiệu chỉnh và gửi lại | **SCR-55** | SCR-54, SCR-53, SCR-54-M3 |
| FR-54 | Ghi đè người xử lý | **SCR-54-M5** | SCR-54, SCR-53 |
| FR-55 | Xin chuyển việc được giao | **SCR-54-M8**, **SCR-56** | SCR-56-M1, SCR-56-M2, SCR-29 |
| FR-56 | Uỷ quyền phê duyệt | **SCR-57** | SCR-54, SCR-53 |
| FR-57 | Đính kèm, tải xuống và gỡ tệp | **SCR-52**, **SCR-54** tab *Tệp đính kèm* | SCR-55 |
| FR-58 | Đề nghị huỷ đơn đang xử lý | **SCR-54-M7**, **SCR-56** | SCR-56-M1, SCR-56-M2, SCR-54-M6 |

### Phân hệ G — Thông báo

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-59 | Thông báo trong ứng dụng | **SCR-07** | SCR-08 *(chuông)*, SCR-54, SCR-56 |

### Phân hệ H — Báo cáo và thống kê

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-62 | Bảng điều khiển theo vai trò | **SCR-10** *(nền tảng)*, **SCR-29** *(tenant)* | SCR-53, SCR-21, SCR-26 |
| FR-63 | Báo cáo đơn theo đơn vị, lĩnh vực, trạng thái | **SCR-59** | SCR-53 |
| FR-64 | Báo cáo thời gian xử lý | **SCR-60** | SCR-53 |
| FR-65 | Báo cáo doanh thu nền tảng | **SCR-26** | SCR-17, SCR-18, SCR-10 |
| FR-66 | Báo cáo tăng trưởng tenant | **SCR-27** | SCR-13 |
| FR-67 | Xuất báo cáo ra tệp bảng tính | **SCR-26**, **SCR-27**, **SCR-59**, **SCR-60** *(nút Xuất tệp)* | SCR-17, SCR-21, SCR-24, SCR-35, SCR-38, SCR-53 |

### Phân hệ I — Trợ lý ảo

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-68 | Quản lý tài liệu tri thức | **SCR-61**, **SCR-62** | SCR-64 |
| FR-69 | Phân quyền truy cập tài liệu | **SCR-62** | SCR-64, SCR-31, SCR-33 |
| FR-70 | Cấu hình khoá truy cập dịch vụ mô hình ngôn ngữ | **SCR-63** | SCR-64 |
| FR-71 | Hỏi đáp có trích dẫn nguồn | **SCR-64** | SCR-61 |
| FR-73 | Đánh giá chất lượng câu trả lời | **SCR-64** | — |

### Phân hệ J — Yêu cầu xuyên suốt

| FR | Tên | Màn hình chính | Màn hình liên quan |
|---|---|---|---|
| FR-76 | Màn hình kiểm chứng cô lập dữ liệu | **SCR-28** | SCR-08 |
| FR-77 | Nhật ký hoạt động trong phạm vi tenant | **SCR-38** | SCR-36, SCR-40, SCR-45, SCR-31 |
| FR-78 | Chuyển đổi ngôn ngữ giao diện | **SCR-06**, **SCR-08** | Mọi màn hình · mục 16 mẫu thư |

## 17.2. FR không có màn hình — xử lý nền

> 13 FR dưới đây **không có màn hình riêng**. Mỗi FR ghi rõ **trigger** kích hoạt xử lý và **nơi người dùng thấy kết quả**.

| FR | Tên | Trigger | Nơi thấy kết quả |
|---|---|---|---|
| **FR-14** | Đăng xuất | Người dùng bấm nút *Đăng xuất* trong menu tài khoản trên SCR-08 | Quay về SCR-01 hoặc SCR-02; mọi thao tác quay lại trang trước đều yêu cầu đăng nhập lại; bản ghi đăng xuất xuất hiện ở SCR-24 và SCR-38 |
| **FR-18** | Chống dò mật khẩu | Mỗi lần xác thực thất bại ở SCR-01 hoặc SCR-02 → tăng `failed_login_attempts`; đủ 5 lần → đặt `locked_until` = hiện tại + 15 phút. Đăng nhập đúng → đặt lại bộ đếm về 0 | **MSG-11** trên SCR-01 và SCR-02; trạng thái khoá tạm hiển thị ở SCR-25 và SCR-35 |
| **FR-28** | Kiểm tra quyền ở tầng máy chủ | **Mọi lời gọi tới máy chủ**, không phụ thuộc giao diện có ẩn nút hay không | **SCR-09** với MSG-30. Đây là lớp kiểm soát thật; việc ẩn nút trên giao diện chỉ là tiện lợi, không phải kiểm soát truy cập |
| **FR-35** | Đánh phiên bản mẫu đơn | Khi **xuất bản lại** một mẫu đơn đã từng xuất bản và có thay đổi cấu trúc → sinh bản ghi `version + 1`, bản cũ chuyển `ARCHIVED` | **SCR-44** lịch sử phiên bản; SCR-54 hiển thị đúng phiên bản đơn neo vào; SCR-51 chỉ hiện phiên bản mới nhất |
| **FR-42** | Kiểm tra tính hợp lệ quy trình | Khi Tenant Admin bấm *Xuất bản* ở SCR-46 hoặc SCR-45 → chạy 7 mục kiểm tra | **SCR-46-M1** liệt kê từng mục đạt và không đạt kèm liên kết sửa |
| **FR-45** | Sinh danh sách bước thực thi | Khi người dùng bấm *Gửi đơn* ở SCR-52, hoặc *Gửi lại* ở SCR-55 → duyệt các bước của quy trình, bỏ qua bước có điều kiện không thoả, sinh **toàn bộ** `ticket_steps` | **SCR-54** tab *Tiến độ xử lý* hiển thị đủ danh sách bước ngay sau khi gửi; SCR-52 và SCR-55 có khối xem trước đường đi |
| **FR-46** | Chọn người xử lý cho một bước | Mỗi lần một `ticket_steps` cần người xử lý: lúc gửi đơn, lúc chuyển bước, lúc tính lại sau hiệu chỉnh → giải nhóm ứng viên, loại người gửi/người bị khoá/người đang uỷ quyền, áp luật chọn nếu còn nhiều hơn một ứng viên, rồi áp uỷ quyền | **SCR-54** hiển thị người được giao và luật đã dùng; **SCR-58** khi luật là hàng đợi chung; SCR-47 có khối xem trước nhóm ứng viên; cảnh báo cấu hình hiện ở SCR-29 khi không giải được ai |
| **FR-51** | Chuyển bước kế tiếp và kết thúc đơn | Ngay sau khi một bước được quyết ở SCR-54-M1 hoặc SCR-54-M2 → chuyển sang bước chưa xử lý kế tiếp, hoặc kết thúc đơn khi không còn bước nào chưa xử lý | **SCR-54** cập nhật bước hiện tại; **SCR-53** tab *chờ tôi xử lý* của người nhận bước mới; NOTI-01 và MAIL-03 |
| **FR-60** | Thư điện tử theo mốc sự kiện | 9 mốc sự kiện, xem **mục 16.1**. Lỗi gửi thư **không làm hỏng nghiệp vụ**, được ghi nhật ký và gửi lại được | Hộp thư của người nhận. Nội dung 9 mẫu thư ở **mục 16.2**. Lỗi gửi hiện **MSG-52** kèm nút gửi lại |
| **FR-61** | Cảnh báo bước quá hạn | **Bộ định thời chạy định kỳ** (CH-12) quét các `ticket_steps` chưa xong có `due_date` đã qua hoặc còn dưới 25% thời hạn. Mỗi bước gửi nhắc tối đa 2 lần. **Chỉ cảnh báo, không tự chuyển đơn sang người khác** (BR-71) | Dấu quá hạn 🔴 trên **SCR-53**, **SCR-54**, **SCR-29**, **SCR-58**; NOTI-06 và MAIL-09 |
| **FR-72** | Bốn hàm tra cứu dữ liệu đơn từ có kiểm soát phạm vi | Khi trợ lý ảo ở SCR-64 nhận câu hỏi về dữ liệu đơn từ → gọi một trong 4 hàm **chỉ đọc**, danh tính lấy từ phiên máy chủ, kiểm hai lớp với phạm vi đơn vị | Câu trả lời trên **SCR-64**, kèm nhãn ghi rõ hàm đã gọi. Không có hàm ghi nào |
| **FR-74** | Kiểm soát và chặn vượt hạn mức gói | **Trước mỗi thao tác ghi có đếm hạn mức**: thêm nhân viên · thêm đơn vị · tải tệp · xuất bản mẫu đơn · gửi đơn · hỏi trợ lý ảo. Bộ đếm số đơn tháng và số lượt trợ lý đặt lại vào ngày 01 mỗi tháng | **MSG-40 → MSG-45** tại đúng màn hình bị chặn; thanh tiến trình hạn mức ở SCR-15, SCR-21, SCR-35, SCR-40, SCR-64; cảnh báo ở SCR-10 và SCR-29 |
| **FR-75** | Bật/tắt mô-đun theo gói | **Hai điểm**: khi dựng menu ở SCR-08 → mục ngoài gói **không render**; khi nhận lời gọi ở tầng máy chủ → từ chối | Menu thiếu mục tương ứng trên **SCR-08**; **SCR-09** với MSG-31 khi gọi thẳng (NT-23) |

## 17.3. Thống kê độ phủ

| Chỉ số | Giá trị |
|---|---|
| Tổng số FR trong `docs/01-requirements.md` | **80** |
| FR có màn hình chính *(bảng 17.1)* | **68** |
| FR có xử lý nền kèm mô tả trigger *(bảng 17.2)* | **13** |
| FR nằm ở **cả hai** bảng | **1** — FR-35 vừa có màn hình SCR-44 *(xem lịch sử phiên bản)*, vừa có xử lý nền *(sinh phiên bản mới khi xuất bản lại)* |
| **Tổng không trùng lặp** | 68 + 13 − 1 = **80 — đạt** |
| FR không có màn hình **và** không có trigger | **0 — đạt** |
| Tổng số màn hình | **65** |
| Màn hình không truy vết về FR nào | **0 — đạt** |
| Tổng số popup có mã riêng | **31** |
| Popup không truy vết về FR nào | **0 — đạt** |

## 17.4. Truy vết ngược — màn hình ↔ FR

> Bảng này kiểm chứng chiều ngược lại: **mọi màn hình đều truy vết về ít nhất một FR**.

| Nhóm | Màn hình | FR truy vết về |
|---|---|---|
| 0 | SCR-01 → SCR-09 | FR-12, FR-13, FR-16, FR-15, FR-17, FR-59, FR-61, FR-78, FR-75, FR-27, FR-14, FR-28, FR-74 |
| A | SCR-10 → SCR-28, **SCR-66** | FR-01 → FR-11, FR-62, FR-65, FR-66, FR-67, FR-76 |
| C | SCR-29 → SCR-38, **SCR-65** | FR-19 → FR-27, FR-62, FR-61, FR-77, **FR-79**, **FR-80** |
| D | SCR-39 → SCR-44 | FR-29 → FR-35, FR-40 |
| E | SCR-45 → SCR-49 | FR-36 → FR-42 |
| F | SCR-51 → SCR-58 | FR-43 → FR-58, FR-39, FR-46, FR-61 |
| H | SCR-59, SCR-60 | FR-63, FR-64, FR-67 |
| I | SCR-61 → SCR-64 | FR-68 → FR-73 |

---

**Lịch sử phiên bản:** v1.0 — 07/10/2026 — Phiên bản chốt.

*Hết tài liệu SPEC-MTA-01 v1.0.*
