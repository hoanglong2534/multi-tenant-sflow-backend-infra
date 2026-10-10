# TÀI LIỆU SƠ ĐỒ USE CASE VÀ SƠ ĐỒ HOẠT ĐỘNG

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Tài liệu Sơ đồ use case và Sơ đồ hoạt động (Use Case and Activity Diagrams) — UCD-MTA-01 |
| **Phiên bản** | v1.0 |
| **Ngày** | 07/10/2026 |
| **Trạng thái** | Approved |

> **Phạm vi.** Hình vẽ UML của **63 use case** trong 9 phân hệ A → I, actor và quan hệ giữa các use case, cùng ba sơ đồ hoạt động cho ba luồng phức tạp nhất. Mô tả use case — tiêu chí chấp nhận, quy tắc nghiệp vụ — ở `01-requirements.md` §5, §10; luồng chi tiết ở `02-specification.md` §3.
>
> **Nguồn hình.** Mã use case, tên và FR đọc thẳng từ `01` §10.1; actor của từng use case theo `01` Phụ lục A.3 và §4.3. Hình vẽ bằng PlantUML, sinh bằng `docs/tools/diagrams/build_diagrams.py`; ảnh SVG và PNG ở `docs/diagrams/`, mã nguồn ở `docs/tools/diagrams/gen/` *(use case)* và `docs/tools/diagrams/puml/` *(hoạt động)*.

## MỤC LỤC

1. [Quy ước](#1-quy-ước)
2. [Actor](#2-actor)
3. [Use case tổng quan](#3-use-case-tổng-quan)
4. [Use case chi tiết](#4-use-case-chi-tiết)
5. [Sơ đồ hoạt động](#5-sơ-đồ-hoạt-động)
6. [Kiểm chứng](#6-kiểm-chứng)

---

# 1. QUY ƯỚC

| Nội dung | Quy ước |
|---|---|
| Ranh giới hệ thống | Khung chữ nhật mang tên **SFLOW** và tên phân hệ |
| Actor chính | Bên trái khung. Nối với use case mà actor khởi phát hoặc tham gia trực tiếp |
| Actor phụ | Hệ thống bên ngoài, gắn nhãn «hệ thống ngoài», bên phải use case |
| «include» | Use case nguồn **luôn** thực hiện use case đích như một bước bắt buộc. Mũi tên nét đứt từ nguồn tới đích |
| «extend» | Use case nguồn **chen vào** use case đích khi có điều kiện. Mũi tên nét đứt từ use case mở rộng tới use case gốc |
| Tổng quát hoá | Mũi tên tam giác rỗng, chỉ dùng cho cây actor (§2) |
| Đăng nhập | **Không** vẽ thành «include» hay «extend»: *"đã đăng nhập"* là điều kiện tiên quyết, ghi bằng ghi chú trên từng hình |
| Mã trên hình | Mỗi use case ghi tên kèm mã `UC-xx`; use case phụ của «include» ghi mã `FR` tương ứng |

---

# 2. ACTOR

![Cây actor](diagrams/uc-actors.svg)

| Actor | Loại | Phạm vi | Căn cứ |
|---|---|---|---|
| **System Admin** | Chính | Nền tảng — Master DB | `01` §4.2 |
| **Tenant Admin** | Chính | Một tenant — Tenant DB. Vai trò hệ thống duy nhất, khoá cứng, giữ đủ 38 quyền | `01` §4.2, Phụ lục A.2 |
| **Người dùng nội bộ** | Chính | Một tenant, giới hạn theo tập quyền của vai trò được gán | `01` §4.2 |
| **Dịch vụ thanh toán trực tuyến** | Phụ | Thu tiền hoá đơn và báo ngược kết quả — UC-A05 | `01` §4.3, FR-06 |
| **Dịch vụ thư điện tử** | Phụ | Chuyển thư thông báo — UC-G02 | `01` §4.3, FR-60 |
| **Dịch vụ mô hình ngôn ngữ** | Phụ | Sinh câu trả lời cho trợ lý ảo — UC-I04 | `01` §4.3, FR-71 |
| **Tác nhân thời gian** | Phụ | Bộ định thời trong ứng dụng, khởi phát cảnh báo quá hạn — UC-G03 | `01` §4.3, FR-61, CH-12 |

**Không có actor cố định "Quản lý" hay "Nhân viên".** Mọi vai trò trong tenant, trừ Tenant Admin, do chính tenant tạo. Việc một người duyệt được đơn hay không phụ thuộc vào quyền được gán **và** vị trí trong cây tổ chức (`departments.manager_id`), không phụ thuộc vào một actor riêng. Hai vai trò *Quản lý*, *Nhân viên* ở `01` Phụ lục A.2 chỉ là dữ liệu mẫu.

---

# 3. USE CASE TỔNG QUAN

Mỗi phân hệ vẽ thành một use case gộp; số use case con ghi trong ngoặc.

![Use case tổng quan](diagrams/uc-overview.svg)

| Phân hệ | Số use case | Actor chính | Actor phụ |
|---|---:|---|---|
| A — Quản trị nền tảng | 10 | System Admin | Dịch vụ thanh toán trực tuyến |
| B — Xác thực và tài khoản | 6 | System Admin, Tenant Admin, Người dùng nội bộ | — |
| C — Cơ cấu tổ chức và phân quyền | 9 | Tenant Admin | — |
| D — Mẫu đơn động | 6 | Tenant Admin | — |
| E — Quy trình và phân công | 6 | Tenant Admin | — |
| F — Đơn từ và xử lý | 12 | Tenant Admin, Người dùng nội bộ | — |
| G — Thông báo | 3 | System Admin, Tenant Admin, Người dùng nội bộ | Dịch vụ thư điện tử, Tác nhân thời gian |
| H — Báo cáo và thống kê | 6 | System Admin, Tenant Admin, Người dùng nội bộ | — |
| I — Trợ lý ảo | 5 | Tenant Admin, Người dùng nội bộ | Dịch vụ mô hình ngôn ngữ |

---

# 4. USE CASE CHI TIẾT

## 4.1. Phân hệ A — Quản trị nền tảng

![Phân hệ A](diagrams/uc-a.svg)

| Mã | Tên use case | FR | Actor chính | Actor phụ |
|---|---|---|---|---|
| UC-A01 | Quản lý gói dịch vụ | FR-01 | System Admin | — |
| UC-A02 | Khởi tạo tenant | FR-02 | System Admin | — |
| UC-A03 | Chuyển trạng thái tenant | FR-03 | System Admin | — |
| UC-A04 | Gia hạn và đổi gói | FR-04 | System Admin | — |
| UC-A05 | Lập hoá đơn và thu tiền | FR-05, FR-06 | System Admin | Dịch vụ thanh toán trực tuyến |
| UC-A06 | Giám sát sử dụng tài nguyên | FR-07, FR-74 | System Admin | — |
| UC-A07 | Nâng cấp cấu trúc CSDL tenant | FR-08 | System Admin | — |
| UC-A08 | Sao lưu và phục hồi theo tenant | FR-09 | System Admin | — |
| UC-A09 | Xem nhật ký hệ thống | FR-10 | System Admin | — |
| UC-A10 | Quản lý tài khoản quản trị nền tảng | FR-11 | System Admin | — |

## 4.2. Phân hệ B — Xác thực và tài khoản

![Phân hệ B](diagrams/uc-b.svg)

| Mã | Tên use case | FR | Actor chính | Actor phụ |
|---|---|---|---|---|
| UC-B01 | Đăng nhập nền tảng | FR-12 | System Admin | — |
| UC-B02 | Đăng nhập tenant | FR-13, FR-18 | Tenant Admin, Người dùng nội bộ | — |
| UC-B03 | Đăng xuất | FR-14 | Tenant Admin, Người dùng nội bộ | — |
| UC-B04 | Đổi mật khẩu | FR-15 | Tenant Admin, Người dùng nội bộ | — |
| UC-B05 | Quên mật khẩu | FR-16 | Tenant Admin, Người dùng nội bộ | — |
| UC-B06 | Xem và cập nhật hồ sơ cá nhân | FR-17 | Tenant Admin, Người dùng nội bộ | — |

Đăng nhập nền tảng (UC-B01) và đăng nhập tenant (UC-B02) là **hai use case riêng**: hai bên xác thực trên hai cơ sở dữ liệu khác nhau, luồng khác nhau (`02` §3.4).

## 4.3. Phân hệ C — Cơ cấu tổ chức và phân quyền

![Phân hệ C](diagrams/uc-c.svg)

| Mã | Tên use case | FR | Actor chính | Actor phụ |
|---|---|---|---|---|
| UC-C01 | Định nghĩa cấp tổ chức | FR-19 | Tenant Admin | — |
| UC-C02 | Dựng cây phòng ban | FR-20 | Tenant Admin | — |
| UC-C03 | Quản lý chức danh | FR-21 | Tenant Admin | — |
| UC-C04 | Quản lý vai trò và phân quyền | FR-22 | Tenant Admin | — |
| UC-C05 | Quản lý nhân viên | FR-23, FR-74, FR-79, FR-80 | Tenant Admin | — |
| UC-C06 | Gán vai trò cho người dùng | FR-24 | Tenant Admin | — |
| UC-C07 | Khoá và mở khoá tài khoản | FR-25 | Tenant Admin | — |
| UC-C08 | Xuất sơ đồ tổ chức | FR-26 | Tenant Admin | — |
| UC-C09 | Cấu hình nhận diện doanh nghiệp | FR-27 | Tenant Admin | — |

## 4.4. Phân hệ D — Mẫu đơn động

![Phân hệ D](diagrams/uc-d.svg)

| Mã | Tên use case | FR | Actor chính | Actor phụ |
|---|---|---|---|---|
| UC-D01 | Quản lý danh mục lĩnh vực | FR-29 | Tenant Admin | — |
| UC-D02 | Tạo và sửa mẫu đơn | FR-30 | Tenant Admin | — |
| UC-D03 | Dựng bố cục mẫu đơn | FR-31 | Tenant Admin | — |
| UC-D04 | Cấu hình ràng buộc trường | FR-32 | Tenant Admin | — |
| UC-D05 | Xem trước mẫu đơn | FR-33 | Tenant Admin | — |
| UC-D06 | Xuất bản, thu hồi, nhân bản mẫu đơn | FR-34, FR-35, FR-74 | Tenant Admin | — |

## 4.5. Phân hệ E — Quy trình và phân công

![Phân hệ E](diagrams/uc-e.svg)

| Mã | Tên use case | FR | Actor chính | Actor phụ |
|---|---|---|---|---|
| UC-E01 | Quản lý quy trình | FR-36, FR-42 | Tenant Admin | — |
| UC-E02 | Cấu hình bước quy trình | FR-37, FR-42 | Tenant Admin | — |
| UC-E03 | Cấu hình điều kiện áp dụng bước | FR-38 | Tenant Admin | — |
| UC-E04 | Cấu hình phân công cho bước | FR-39, FR-46 | Tenant Admin | — |
| UC-E05 | Gán quy trình cho mẫu đơn | FR-40 | Tenant Admin | — |
| UC-E06 | Xem sơ đồ quy trình | FR-41 | Tenant Admin | — |

## 4.6. Phân hệ F — Đơn từ và xử lý

![Phân hệ F](diagrams/uc-f.svg)

| Mã | Tên use case | FR | Actor chính | Actor phụ |
|---|---|---|---|---|
| UC-F01 | Tạo và lưu nháp đơn | FR-43 | Tenant Admin, Người dùng nội bộ | — |
| UC-F02 | Gửi đơn | FR-44, FR-45, FR-46, FR-74 | Tenant Admin, Người dùng nội bộ | — |
| UC-F03 | Thu hồi đơn | FR-47, FR-58 | Tenant Admin, Người dùng nội bộ | — |
| UC-F04 | Xem danh sách đơn | FR-48 | Tenant Admin, Người dùng nội bộ | — |
| UC-F05 | Theo dõi tiến độ đơn | FR-49 | Tenant Admin, Người dùng nội bộ | — |
| UC-F06 | Xử lý đơn | FR-50, FR-51 | Tenant Admin, Người dùng nội bộ | — |
| UC-F07 | Chuyển tiếp hoặc trình cấp trên | FR-52 | Tenant Admin, Người dùng nội bộ | — |
| UC-F08 | Hiệu chỉnh và gửi lại | FR-53 | Tenant Admin, Người dùng nội bộ | — |
| UC-F09 | Ghi đè người xử lý | FR-54 | Tenant Admin, Người dùng nội bộ | — |
| UC-F10 | Xin chuyển việc được giao | FR-55 | Tenant Admin, Người dùng nội bộ | — |
| UC-F11 | Uỷ quyền phê duyệt | FR-56 | Tenant Admin, Người dùng nội bộ | — |
| UC-F12 | Đính kèm tệp | FR-57 | Tenant Admin, Người dùng nội bộ | — |

Người dùng nội bộ chỉ thực hiện được những use case mà vai trò của mình có quyền: xử lý đơn, ghi đè, xin chuyển việc chỉ khi được giao bước đó (`01` Phụ lục A.3).

## 4.7. Phân hệ G — Thông báo

![Phân hệ G](diagrams/uc-g.svg)

| Mã | Tên use case | FR | Actor chính | Actor phụ |
|---|---|---|---|---|
| UC-G01 | Xem thông báo trong ứng dụng | FR-59 | System Admin, Tenant Admin, Người dùng nội bộ | — |
| UC-G02 | Nhận thư điện tử thông báo | FR-60 | System Admin, Tenant Admin, Người dùng nội bộ | Dịch vụ thư điện tử |
| UC-G03 | Cảnh báo quá hạn | FR-61 | Tenant Admin, Người dùng nội bộ | Tác nhân thời gian |

## 4.8. Phân hệ H — Báo cáo và thống kê

![Phân hệ H](diagrams/uc-h.svg)

| Mã | Tên use case | FR | Actor chính | Actor phụ |
|---|---|---|---|---|
| UC-H01 | Bảng điều khiển theo vai trò | FR-62 | System Admin, Tenant Admin, Người dùng nội bộ | — |
| UC-H02 | Báo cáo đơn theo phòng ban và trạng thái | FR-63 | Tenant Admin, Người dùng nội bộ | — |
| UC-H03 | Báo cáo thời gian xử lý | FR-64 | Tenant Admin, Người dùng nội bộ | — |
| UC-H04 | Báo cáo doanh thu nền tảng | FR-65 | System Admin | — |
| UC-H05 | Báo cáo tăng trưởng tenant | FR-66 | System Admin | — |
| UC-H06 | Xuất báo cáo ra Excel | FR-67 | Tenant Admin, Người dùng nội bộ | — |

## 4.9. Phân hệ I — Trợ lý ảo

![Phân hệ I](diagrams/uc-i.svg)

| Mã | Tên use case | FR | Actor chính | Actor phụ |
|---|---|---|---|---|
| UC-I01 | Quản lý tài liệu tri thức | FR-68 | Tenant Admin | — |
| UC-I02 | Phân quyền tài liệu | FR-69 | Tenant Admin | — |
| UC-I03 | Cấu hình khoá truy cập mô hình ngôn ngữ | FR-70 | Tenant Admin | — |
| UC-I04 | Hỏi đáp với trợ lý ảo | FR-71, FR-72, FR-74 | Tenant Admin, Người dùng nội bộ | Dịch vụ mô hình ngôn ngữ |
| UC-I05 | Đánh giá câu trả lời | FR-73 | Tenant Admin, Người dùng nội bộ | — |

## 4.10. Quan hệ «include» và «extend»

| Use case nguồn | Quan hệ | Use case đích | Căn cứ |
|---|---|---|---|
| UC-D02 Tạo và sửa mẫu đơn | «include» | UC-D03 Dựng bố cục mẫu đơn | Bước bắt buộc của use case nguồn |
| UC-D02 Tạo và sửa mẫu đơn | «include» | UC-D04 Cấu hình ràng buộc trường | Bước bắt buộc của use case nguồn |
| UC-E01 Quản lý quy trình | «include» | UC-E02 Cấu hình bước quy trình | Bước bắt buộc của use case nguồn |
| UC-E01 Quản lý quy trình | «include» | UC-E03 Cấu hình điều kiện áp dụng bước | Bước bắt buộc của use case nguồn |
| UC-F02 Gửi đơn | «include» | *Use case phụ:* Sinh danh sách bước thực thi (FR-45) | `01` FR-45 ghi «include» UC-F02 |
| UC-F02 Gửi đơn | «include» | *Use case phụ:* Chọn người xử lý cho một bước (FR-46) | `02` §3.7 bước 6 — bước bắt buộc khi gửi đơn |
| UC-F06 Xử lý đơn | «include» | *Use case phụ:* Chuyển bước kế tiếp và kết thúc đơn (FR-51) | `01` FR-51 ghi «include» UC-F06 |
| UC-I04 Hỏi đáp với trợ lý ảo | «include» | *Use case phụ:* Bốn hàm tra cứu dữ liệu đơn từ có kiểm soát phạm vi (FR-72) | `01` FR-72 ghi «include» UC-I04 |
| UC-F08 Hiệu chỉnh và gửi lại | «extend» | UC-F06 Xử lý đơn | `02` §3.8, §3.10 — chỉ xảy ra khi người xử lý yêu cầu hiệu chỉnh |

---

# 5. SƠ ĐỒ HOẠT ĐỘNG

Ba luồng phức tạp nhất, vẽ đúng theo luồng chính, thay thế và ngoại lệ của `02` §3 và thuật toán `02` §5.

## 5.1. Khởi tạo tenant — UC-A02

Nguồn: `02` §3.3, máy trạng thái tenant `02` §4.1. Các bước 4 → 12 trải trên hai cơ sở dữ liệu nên không gói được trong một giao dịch; thiết kế dùng máy trạng thái chạy lại được, lần chạy lại bỏ qua bước đã xong.

![Khởi tạo tenant](diagrams/act-1-provision.svg)

## 5.2. Gửi đơn và xử lý đơn — UC-F02, UC-F06

Nguồn: `02` §3.7, §3.8, thuật toán §5.1 → §5.4, `01` FR-45 kịch bản 3. Phân công chạy **đúng thứ tự bốn giai đoạn** của `BR-44`: thay thế người uỷ quyền **trước** loại trừ, nếu không uỷ quyền sẽ không bao giờ có hiệu lực. Đơn hoàn tất khi không còn bước chưa xử lý (`FR-51`).

![Gửi đơn và xử lý đơn](diagrams/act-2-submit.svg)

## 5.3. Yêu cầu hiệu chỉnh và gửi lại — UC-F06, UC-F08

Nguồn: `02` §3.8 luồng *Yêu cầu hiệu chỉnh*, §3.10, thuật toán §5.5. Lần yêu cầu thứ 4 tự chuyển đơn sang *bị từ chối* (`BR-62`). Gửi lại giữ nguyên bước hiện tại, nên đơn quay về đúng người đã yêu cầu hiệu chỉnh.

![Yêu cầu hiệu chỉnh và gửi lại](diagrams/act-3-revision.svg)

---

# 6. KIỂM CHỨNG

`docs/tools/diagrams/check_diagrams.py` kiểm các tính chất dưới đây trên chính mã nguồn hình:

| # | Phép kiểm | Kỳ vọng | Thực tế | Kết quả |
|---:|---|---:|---:|:---:|
| 1 | Use case trên hình chi tiết | 63 | 63 | ✅ |
| 2 | Tên use case trùng `01` §10.1 | 0 | 0 | ✅ |
| 3 | Use case không có actor chính nối tới | 0 | 0 | ✅ |
| 4 | Actor khớp `01` Phụ lục A.3 (62 use case có trong bảng) | 0 | 0 | ✅ |
| 5 | «include»/«extend» nối vào use case đăng nhập | 0 | 0 | ✅ |
| 6 | Quan hệ «include»/«extend» trên hình | 9 | 9 | ✅ |
| 7 | Use case phụ «include» trỏ FR có thật | 4 | 4 | ✅ |
| 8 | Actor cố định "Quản lý"/"Nhân viên" | 0 | 0 | ✅ |
| 9 | Ảnh PlantUML xuất được, không lỗi cú pháp | 14 | 14 | ✅ |

Cỡ chữ khi in A4 *(chữ gốc 14px, ngưỡng đọc được 7pt)*:

| Hình | Rộng (px) | A4 dọc | A4 ngang | Kết luận |
|---|---:|---:|---:|---|
| `act-1-provision` | 1080 | 6.2pt | 9.4pt | cần khổ ngang |
| `act-2-submit` | 1425 | 4.7pt | 7.2pt | cần khổ ngang |
| `act-3-revision` | 973 | 6.9pt | 10.5pt | cần khổ ngang |
| `uc-a` | 832 | 8.1pt | 10.5pt | in dọc được |
| `uc-actors` | 449 | 10.5pt | 10.5pt | in dọc được |
| `uc-b` | 766 | 8.8pt | 10.5pt | in dọc được |
| `uc-c` | 835 | 8.1pt | 10.5pt | in dọc được |
| `uc-d` | 788 | 8.6pt | 10.5pt | in dọc được |
| `uc-e` | 870 | 7.8pt | 10.5pt | in dọc được |
| `uc-f` | 797 | 8.5pt | 10.5pt | in dọc được |
| `uc-g` | 773 | 8.7pt | 10.5pt | in dọc được |
| `uc-h` | 792 | 8.5pt | 10.5pt | in dọc được |
| `uc-i` | 927 | 7.3pt | 10.5pt | in dọc được |
| `uc-overview` | 607 | 10.5pt | 10.5pt | in dọc được |

---

**Lịch sử phiên bản:** v1.0 — 07/10/2026 — Phiên bản chốt.

*Hết tài liệu UCD-MTA-01 v1.0.*
