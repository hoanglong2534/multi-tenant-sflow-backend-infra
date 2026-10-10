# TÀI LIỆU KIẾN TRÚC HỆ THỐNG

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Tài liệu Kiến trúc hệ thống (Architecture Document) — ARC-MTA-01 |
| **Phiên bản** | v1.0 |
| **Ngày** | 07/10/2026 |
| **Trạng thái** | Approved |

> **Phạm vi.** Kiến trúc hệ thống: C4 Level 1–2, kiến trúc nội bộ frontend và backend, luồng tương tác, tích hợp ngoài, vấn đề xuyên suốt, kiến trúc triển khai. Thiết kế cơ sở dữ liệu ở `06-database-design.md`; đặc tả từng điểm cuối API ở `07-api-specification.md`.

> **Tài liệu này được phép nêu tên công nghệ.** Ràng buộc *"không chọn công nghệ, không thiết kế API"* chỉ áp cho **Phần II** của `02-specification.md`, không áp cho đây. Mọi tên công nghệ xuất hiện dưới đây đều đã chốt ở `03-tech-stack.md` §3 — tài liệu này **không giới thiệu công nghệ mới**.

> **Quy ước dẫn chiếu.** Mọi nhận định về kiến trúc đều trỏ tới một mã cụ thể: `FR-44` (yêu cầu chức năng), `BR-44` (quy tắc nghiệp vụ), `NFR-10` (yêu cầu phi chức năng), `RB-01` (ràng buộc), `GĐ-02` (giả định), `OS-04` (ngoài phạm vi), `TD-18` (technical driver), `ADR-19` (quyết định kiến trúc), `RR-01` (rủi ro), `SCR-52` (màn hình), `MSG-42` (thông báo), `MAIL-08` (mẫu thư), `CH-13` (câu hỏi đã chốt). **Một nhận định không có dẫn chiếu là một lỗi của tài liệu**, không phải một ý kiến.

> **Về ký pháp sơ đồ.** Toàn bộ sơ đồ vẽ bằng **Mermaid `flowchart` và `sequenceDiagram`**, kể cả hai sơ đồ C4. Mermaid có sẵn cú pháp `C4Context`/`C4Container` nhưng **vẫn ở trạng thái thử nghiệm**, bố cục không kiểm soát được và kết xuất khác nhau giữa các trình đọc. Vì tài liệu này phải in ra nộp Hội đồng, hai sơ đồ C4 được vẽ bằng `flowchart` **theo đúng ký pháp C4**: khối người dùng · khối hệ thống đang xét · khối hệ thống bên ngoài · nhãn quan hệ luôn ghi *mục đích + giao thức*. Năm sơ đồ sẵn có ở `02-specification.md` §12 cũng đều là `flowchart`, nên tài liệu này nhất quán với chúng.

---

## MỤC LỤC

1. [Kiểu kiến trúc](#1-kiểu-kiến-trúc)
2. [C4 Level 1 — System Context](#2-c4-level-1--system-context)
3. [C4 Level 2 — Container](#3-c4-level-2--container)
4. [Kiến trúc nội bộ backend](#4-kiến-trúc-nội-bộ-backend)
5. [Kiến trúc nội bộ frontend](#5-kiến-trúc-nội-bộ-frontend)
6. [Luồng tương tác frontend ↔ backend](#6-luồng-tương-tác-frontend--backend)
7. [Tương tác với hệ thống bên ngoài](#7-tương-tác-với-hệ-thống-bên-ngoài)
8. [Các vấn đề xuyên suốt](#8-các-vấn-đề-xuyên-suốt)
9. [Kiến trúc triển khai](#9-kiến-trúc-triển-khai)

---

# 1. KIỂU KIẾN TRÚC

## 1.1. Quyết định

> **Client–Server hai tầng** — ứng dụng trang đơn tĩnh nói chuyện với một API REST — **cộng Modular Monolith phân tầng** ở phía máy chủ: `Controller → Service → Repository → DataSource`, chia gói theo **9 phân hệ nghiệp vụ A…I**, phần dùng chung đặt ở `common` *(hạn mức, bật tắt mô-đun, nhật ký tenant, đa ngôn ngữ)* và `infra` *(cơ chế cô lập)*. Ranh giới từng module chi tiết ở `05-module-structure.md`.

Ba mệnh đề tạo nên lựa chọn này, mỗi mệnh đề có một căn cứ riêng:

| Mệnh đề | Căn cứ | Vì sao không thể khác |
|---|---|---|
| **Một tiến trình duy nhất** | `ADR-02`, `02-specification.md` §2.2.2 | `TenantContext` là một `ThreadLocal`. Nó chỉ tồn tại trong phạm vi một tiến trình. Tách dịch vụ là buộc phải truyền mã tenant qua mạng — mở đúng loại lỗ hổng mà `NFR-10` muốn loại trừ |
| **Phân tầng ngang, phân gói dọc** | `ADR-02`, `RB-10` | 80 FR chia cho 2 người. Phân tầng cho biết *code nào đặt ở đâu*; phân gói theo phân hệ cho phép hai người làm hai phân hệ song song mà ít đụng nhau |
| **Client tĩnh, không kết xuất phía máy chủ** | `ADR-05`, `TD-26` | Toàn hệ thống nằm sau màn đăng nhập; không FR/NFR nào yêu cầu SEO. Cùng origin qua Caddy → **không cần cấu hình CORS** ở môi trường sản phẩm |

**Một điểm mượn từ Clean Architecture, có lý do cụ thể.** Bốn luật chọn người xử lý (`chia đều` · `cân tải` · `hàng đợi chung` · `giao tay`) được tách thành bốn lớp hiện thực chung một giao diện, Spring gom lại thành một bảng tra theo `AssignmentRuleType` (`ADR-20`). Lý do không phải là thẩm mỹ: `NFR-49` là **yêu cầu phi chức năng duy nhất trong toàn bộ tài liệu quy định thẳng cấu trúc mã** — thêm luật chọn thứ 5 phải là *thêm một tệp*, với **0 dòng của 4 luật cũ bị sửa** và **0 dòng của 5 cách xác định nhóm ứng viên bị chạm**. Hệ thống **không** áp mô hình cổng–bộ tiếp hợp cho mọi thành phần — ngoài chỗ này ra chỉ có **bốn cổng đảo phụ thuộc** đặt đúng ở ranh giới giữa các module để cắt vòng phụ thuộc (§4.6, `05` §3.3).

## 1.2. Sơ đồ phân tầng và phân gói

```mermaid
flowchart TD
    subgraph CLIENT["TRÌNH DUYỆT — React 18 SPA"]
        direction LR
        UI["Màn hình<br/>65 SCR · 31 popup"]
        RT["Định tuyến và chặn tuyến<br/>React Router 6"]
        ST["Trạng thái<br/>TanStack Query · Zustand"]
        AX["Tầng gọi API<br/>Axios + bộ chặn"]
        UI --> RT --> ST --> AX
    end

    AX -->|"HTTPS · JSON · Bearer token"| FL

    subgraph SERVER["MÁY CHỦ ỨNG DỤNG — Spring Boot 3 · JVM 17 · MỘT TIẾN TRÌNH"]
        direction TB
        FL["TẦNG LỌC<br/>JwtAuthFilter → TenantFilter"]

        subgraph CTRL["TẦNG ĐIỀU KHIỂN"]
            C1["@RestController · @PreAuthorize<br/>@Valid · @RestControllerAdvice"]
        end

        subgraph SVC["TẦNG NGHIỆP VỤ — chia gói theo phân hệ A…I"]
            direction LR
            MA["A · Nền tảng<br/>FR-01→11"]
            MB["B · Xác thực<br/>FR-12→18"]
            MC["C · Tổ chức<br/>FR-19→28 · FR-79, 80"]
            MD["D · Mẫu đơn<br/>FR-29→35"]
            ME["E · Quy trình<br/>FR-36→42"]
            MF["F · Đơn từ<br/>FR-43→58 · FR-61"]
            MG["G · Thông báo<br/>FR-59, 60"]
            MH["H · Báo cáo<br/>FR-62→67"]
            MI["I · Trợ lý ảo<br/>FR-68→73"]
        end

        subgraph COM["common — phân hệ J cắt ngang · FR-74, 75, 77, 78"]
            J1["Hạn mức gói · Bật tắt mô-đun<br/>Nhật ký tenant · Đa ngôn ngữ"]
        end

        subgraph REPO["TẦNG TRUY CẬP DỮ LIỆU"]
            R1["Spring Data JPA · Hibernate<br/>HAI EntityManagerFactory"]
        end

        subgraph INFRA["HẠ TẦNG CÔ LẬP — infra"]
            I1["TenantRoutingDataSource<br/>TenantDataSourceRegistry · HikariCP<br/>Kiểm chứng cô lập · FR-76"]
        end

        FL --> CTRL --> SVC --> REPO --> INFRA
        SVC -.->|"dùng chung"| COM
    end

    INFRA -->|"JDBC"| DBM[("MASTER DB<br/>10 bảng")]
    INFRA -->|"JDBC"| DBA[("TENANT A<br/>31 bảng")]
    INFRA -->|"JDBC"| DBB[("TENANT B<br/>31 bảng")]
    INFRA -->|"JDBC"| DBN[("TENANT N<br/>31 bảng")]

    style FL fill:#ffe0e0,stroke:#c00,stroke-width:2px
    style INFRA fill:#ffe0e0,stroke:#c00,stroke-width:2px
    style COM fill:#fff4d0,stroke:#c90
```

Sơ đồ đọc theo chiều dọc: một yêu cầu đi từ trình duyệt xuống tầng lọc, qua điều khiển, xuống nghiệp vụ, rồi tới đúng một cơ sở dữ liệu. **Hai khối tô đỏ là nơi toàn bộ cơ chế cô lập nằm** — tầng lọc quyết định *tenant nào*, tầng hạ tầng quyết định *kết nối nào*; mọi tầng ở giữa viết mã như thể chỉ có một khách hàng duy nhất. Chín phân hệ `A…I` là **ranh giới gói**, không phải ranh giới tiến trình: chúng gọi nhau bằng lời gọi hàm trong cùng JVM, nên một giao dịch cơ sở dữ liệu vẫn bao trọn được nghiệp vụ gửi đơn (`FR-44`). Phân hệ J vẽ nằm ngang vì nó **cắt ngang cả chín phân hệ** — hạn mức gói phải kiểm ở phân hệ C khi tạo nhân viên, ở phân hệ D khi xuất bản mẫu đơn, ở phân hệ F khi gửi đơn — nên nó không thành một gói nghiệp vụ riêng (`ADR-02`). Phân hệ J gồm **`FR-74` → `FR-78`** và **không nằm trọn một chỗ**: bốn FR vào `common`, còn `FR-76` kiểm chứng cô lập vào `infra` vì nó là một phần của cơ chế cô lập. `FR-79` *(ẩn danh)* và `FR-80` *(nhập hàng loạt)* thuộc **phân hệ C**, đúng `01` §5, nên nằm ở module Tổ chức (`05` §2 MOD-05). Bốn khối cơ sở dữ liệu vẽ rời nhau, không có đường nối nào giữa chúng: đó chính là `ADR-01` vẽ ra thành hình.

## 1.3. So sánh với ba phương án không chọn

| Phương án | Vì sao hợp lý trên lý thuyết | Vì sao **không** chọn | Căn cứ |
|---|---|---|---|
| **Microservices** — tách phân hệ A…I thành các dịch vụ riêng | 9 phân hệ ranh giới khá rõ; mỗi phân hệ triển khai độc lập được; nhóm học được kiến trúc "hiện đại" | **Phá thẳng cơ chế cô lập.** `TenantContext` là `ThreadLocal` trong một tiến trình. Tách dịch vụ buộc phải truyền mã tenant qua mạng ở mọi lời gọi liên dịch vụ — mỗi lời gọi là một chỗ có thể quên, và **quên một chỗ là rò dữ liệu sang tenant khác**. Đề tài lấy việc chứng minh cô lập làm trọng tâm học thuật, nên không thể chọn kiến trúc làm việc đó khó hơn. Thêm nữa: mất giao dịch cơ sở dữ liệu bao trọn `FR-44`; `NFR-37` đòi khởi động một lệnh; nhóm chỉ có 2 người | `ADR-02`, `02` §2.2.2, `NFR-10`, `NFR-37`, `RB-10` |
| **Serverless / edge** — hàm chạy theo yêu cầu trên Vercel hoặc Cloudflare Workers | 0đ hạ tầng đúng `RB-03`; không phải vận hành máy chủ; tự co giãn | **Vỡ bốn technical driver cùng lúc.** `TD-02`: mỗi yêu cầu một tiến trình mới → bể kết nối theo tenant không tồn tại được giữa hai lần gọi. `TD-01`: không có tiến trình dài để giữ sổ đăng ký các bể. `TD-05`: không có đĩa bền cho tệp tải lên. `TD-07`: **không có bộ định thời trong ứng dụng**, mà CH-12 đã chốt là phải có | `TD-01`, `TD-02`, `TD-05`, `TD-07`, `03` Phụ lục A |
| **Clean / Hexagonal đầy đủ** — mọi nghiệp vụ nằm sau cổng, hạ tầng là bộ tiếp hợp | Đổi được cơ sở dữ liệu mà không đụng nghiệp vụ; kiểm thử đơn không cần Spring | Cái giá là **một tầng giao diện và một tầng ánh xạ cho từng trong 41 thực thể**, trả lại một lợi ích mà **không yêu cầu nào đòi**: không NFR nào nói sẽ đổi cơ sở dữ liệu. `NFR-49` — nơi duy nhất thật sự cần khả năng thay thế — đã được đáp ứng bằng mẫu Strategy cục bộ ở đúng một chỗ (`ADR-20`), rẻ hơn nhiều so với áp cho toàn hệ thống. Với 2 người và hạn nộp cố định, đây là chi phí không đổi lấy được điểm nào khi bảo vệ | `RB-10`, `NFR-49`, `ADR-20` |

## 1.4. Bảy bất biến kiến trúc mọi phần sau phải tôn trọng

Bảy điều dưới đây đã chốt sau nhiều vòng tranh luận, ghi lại đây để các mục §2 → §9 không mâu thuẫn với nhau:

1. **Mỗi tenant một cơ sở dữ liệu MySQL riêng.** Không bảng nào trong Tenant DB có cột khoá tenant — ranh giới cô lập chính là bản thân cơ sở dữ liệu (`ADR-01`, `RB-01`).
2. **`TenantContext` bắt buộc xoá trong khối `finally`** của `TenantFilter`. Đây là `RR-01`, rủi ro số một của toàn kiến trúc.
3. **Mã tenant lấy từ JWT, không lấy từ URL.** Ngoại lệ duy nhất là điểm cuối đăng nhập tenant (`BR-16`, `NFR-11`).
4. **JWT chỉ mang danh tính**, không mang danh sách quyền. Tập quyền tra từ Tenant DB ở mỗi yêu cầu, qua cache có xoá tường minh (`ADR-15`, `ADR-19`, CH-13).
5. **Không đường ghi nào từ phạm vi nền tảng vào Tenant DB** ngoài **bốn** thao tác vòng đời: khởi tạo tenant (`FR-02`), xoá dữ liệu tenant đã chấm dứt đủ 90 ngày (`FR-03`), nâng cấp cấu trúc (`FR-08`) và phục hồi từ bản sao (`FR-09`) — `BR-88`. Sự kiện xuyên vùng theo khuôn *tenant tự kéo* (`BR-88`, `ADR-22`).
6. **Cấu hình của tenant nằm trong Tenant DB** ở bảng `tenant_settings`, không nằm ở Master DB (`ADR-21`, CH-15).
7. **Giới hạn cứng:** 5 cấp tổ chức · 7 bước mỗi đơn · 3 lần yêu cầu hiệu chỉnh · 3 kết nối mỗi tenant (`RB-07`, `RB-08`, `RB-09`, `RB-06`).

---

# 2. C4 LEVEL 1 — SYSTEM CONTEXT

## 2.1. Sơ đồ ngữ cảnh

```mermaid
flowchart TB
    SA(["👤 System Admin<br/><i>Nhà vận hành nền tảng</i><br/>Quản lý gói, tenant, hoá đơn"])
    TA(["👤 Tenant Admin<br/><i>Quản trị doanh nghiệp thuê</i><br/>Giữ đủ 38 quyền"])
    NV(["👤 Người dùng nội bộ<br/><i>Nhân viên doanh nghiệp</i><br/>Gửi và xử lý đơn"])

    SYS["<b>SFLOW</b><br/>Nền tảng SaaS đa người thuê<br/>quản lý quy trình và đơn từ nội bộ<br/><br/><i>Mỗi doanh nghiệp một vùng dữ liệu riêng</i>"]

    VNP["<b>VNPay sandbox</b><br/><i>Cổng thanh toán</i>"]
    SMTP["<b>Gmail SMTP</b><br/><i>Dịch vụ thư điện tử</i><br/>dự phòng Brevo"]
    LLM["<b>Google Gemini API</b><br/><i>Dịch vụ mô hình ngôn ngữ</i>"]
    LE["<b>Let's Encrypt</b><br/><i>Cấp chứng chỉ TLS</i>"]
    UR["<b>UptimeRobot</b><br/><i>Giám sát thời gian sống</i>"]
    GH["<b>GitHub Actions + GHCR</b><br/><i>Tích hợp và triển khai liên tục</i>"]

    SA -->|"Quản trị nền tảng<br/>HTTPS · SCR-01"| SYS
    TA -->|"Cấu hình doanh nghiệp<br/>HTTPS · SCR-02"| SYS
    NV -->|"Gửi và xử lý đơn<br/>HTTPS · SCR-02"| SYS

    SYS -->|"Tạo yêu cầu thanh toán có chữ ký<br/>HTTPS · chuyển hướng · FR-06"| VNP
    VNP -->|"Gọi ngược kết quả IPN<br/>HTTPS GET · BR-10"| SYS

    SYS -->|"9 mẫu thư MAIL-01→09<br/>SMTP 587 STARTTLS · FR-60"| SMTP
    SYS -->|"Câu hỏi đã lọc quyền + đoạn tài liệu<br/>HTTPS · FR-71, FR-72"| LLM
    LE -->|"Chứng chỉ, tự gia hạn<br/>ACME"| SYS
    UR -->|"Gọi điểm kiểm tra sức khoẻ mỗi 5 phút<br/>HTTPS · cách đo NFR-20"| SYS
    GH -.->|"Triển khai — không thuộc đường chạy<br/>SSH · §9.3"| SYS

    style SYS fill:#1168bd,color:#fff,stroke:#0b4884,stroke-width:3px
    style SA fill:#08427b,color:#fff
    style TA fill:#08427b,color:#fff
    style NV fill:#08427b,color:#fff
    style VNP fill:#999,color:#fff
    style SMTP fill:#999,color:#fff
    style LLM fill:#999,color:#fff
    style LE fill:#999,color:#fff
    style UR fill:#999,color:#fff
    style GH fill:#bbb,color:#333,stroke-dasharray: 5 5
```

Sơ đồ có **ba tác nhân người và sáu hệ thống bên ngoài**. Ba tác nhân tương ứng ba persona ở `02-specification.md` §10 và chia làm hai phạm vi không nối nhau: System Admin vào bằng `SCR-01` và chỉ thấy Master DB; Tenant Admin và Người dùng nội bộ vào bằng `SCR-02` và chỉ thấy cơ sở dữ liệu của chính doanh nghiệp mình (`02` §12.1). Mũi tên thanh toán **vẽ hai chiều một cách có chủ đích** — chiều đi là chuyển hướng người dùng sang cổng, chiều về là cổng tự gọi vào hệ thống, và chính chiều về này là lý do `RB-05` đòi một địa chỉ HTTPS công khai luôn thức. Ba mũi tên còn lại — thư, mô hình ngôn ngữ, giám sát — đều **một chiều**, và cả ba đều phải hỏng được mà không kéo theo nghiệp vụ lõi (`NFR-22`). GitHub vẽ nét đứt vì nó **không nằm trên đường chạy của người dùng**: nó chỉ xuất hiện lúc triển khai, chi tiết ở §9.3.

## 2.2. Ba tác nhân

| Tác nhân | Phạm vi | Cửa vào | Căn cứ |
|---|---|---|---|
| **System Admin** | Nền tảng — Master DB | `SCR-01` | `FR-12` |
| **Tenant Admin** | Một tenant — Tenant DB của doanh nghiệp đó | `SCR-02` | `FR-13`, `01` Phụ lục A |
| **Người dùng nội bộ** | Một tenant, giới hạn thêm theo tập quyền được gán | `SCR-02` | `FR-13` |

Mô tả actor ở `01` §4.2; số màn hình mỗi actor dùng được ở `02` §13.5.

**Không có tác nhân khách vãng lai.** `OS-07` đã loại chức năng khách tự đăng ký dùng thử, nên không có màn hình công khai nào ngoài `SCR-01`, `SCR-02`, `SCR-03`, `SCR-04` và `SCR-19`. Cách tài khoản ra đời được mô tả ở §6.1.

## 2.3. Bảng hệ thống bên ngoài

| Hệ thống | Mục đích | Giao thức | Chiều dữ liệu | FR liên quan | Xử lý khi lỗi |
|---|---|---|---|---|---|
| **VNPay sandbox** | Thu tiền hoá đơn kỳ hợp đồng và tự động gia hạn tenant | HTTPS — chuyển hướng đi, `GET` gọi ngược về, tham số trên chuỗi truy vấn; chữ ký HMAC-SHA512 | **Hai chiều.** Đi: số hoá đơn, số tiền, đơn vị tiền tệ, mô tả, địa chỉ nhận kết quả. Về: mã giao dịch, trạng thái, số tiền thực thu, thời điểm, chữ ký. **Không gửi dữ liệu nhân sự hay đơn từ** | `FR-05`, `FR-06` | Sai chữ ký → ghi cảnh báo bảo mật, **không cập nhật hoá đơn** (E1). Lệch số tiền → giao dịch `SUSPICIOUS`, không gia hạn, báo System Admin (E2). Gọi lặp cùng mã giao dịch → xử lý **đúng một lần** (E3, `BR-10`). Không gọi ngược được → System Admin đối soát thủ công (E4). Thất bại hoặc huỷ → hoá đơn chuyển `FAILED`, cho thanh toán lại; bỏ dở ở cổng thì quá thời hạn giao dịch 15 phút được mở lại (E5, `07` EP-03-54). Không xin được sandbox → hạ xuống ghi nhận thủ công + mã QR VietQR (`GĐ-04`, `RR-06`) |
| **Gmail SMTP** *(dự phòng Brevo)* | Chuyển 9 mẫu thư `MAIL-01`→`MAIL-09` ở 8 mốc nghiệp vụ | SMTP `:587` STARTTLS, xác thực bằng App Password | **Một chiều** — hệ thống gửi đi. Nội dung chứa dữ liệu cá nhân nên chịu ràng buộc `NFR-43`→`NFR-47` | `FR-02`, `FR-16`, `FR-23`, `FR-60`, `FR-61` | Gửi bất đồng bộ qua `@Async` có thời hạn chờ; **thất bại không được làm hỏng nghiệp vụ chính** (`BR-70`) — tenant vẫn khởi tạo xong, đơn vẫn gửi xong. Ghi cờ `notifications.email_sent` để gửi lại. Mọi sự kiện đều có bản thông báo trong ứng dụng nên thư chết **không mất thông tin** (`BR-68`). Chạm trần ~500 thư/ngày → đổi sang Brevo chỉ bằng cấu hình SMTP (`RR-05`) |
| **Google Gemini API** | Sinh câu trả lời cho trợ lý ảo và gọi 4 hàm tra cứu | HTTPS/JSON, gói miễn phí | **Một chiều.** Gửi: câu hỏi + đoạn tài liệu **đã lọc theo quyền người hỏi trước khi gửi** + khai báo 4 hàm tra cứu. Không bao giờ gửi cả kho tài liệu | `FR-70`, `FR-71`, `FR-72` | Khoá không hợp lệ → báo lỗi cấu hình cho Tenant Admin, **không hiện chi tiết kỹ thuật cho người dùng thường** (E4). Không phản hồi → báo tạm không khả dụng và **không trừ hạn mức lượt gọi** (E5). Hết hạn mức miễn phí → tenant tự nhập khoá riêng (`FR-70`), hoặc bỏ phân hệ I vì toàn bộ ở ưu tiên C (`RR-08`, `RR-14`) |
| **Let's Encrypt** | Cấp và tự gia hạn chứng chỉ TLS cho địa chỉ công khai | ACME qua Caddy 2 | **Một chiều** — Caddy chủ động xin | `RB-05` gián tiếp | Caddy tự thử lại. Hết cách → dùng thử thách DNS-01 qua DuckDNS, hoặc Cloudflare Tunnel cấp sẵn HTTPS (`03` §3.8.4) |
| **UptimeRobot** | Gọi điểm kiểm tra sức khoẻ mỗi 5 phút — **đây chính là cách đo `NFR-20`** | HTTPS `GET /actuator/health` | **Một chiều** — dịch vụ ngoài gọi vào; chỉ điểm cuối `health` mở công khai | `NFR-20`, `NFR-21` | Dịch vụ giám sát chết chỉ làm mất số liệu, không ảnh hưởng hệ thống. Ping định kỳ còn giúp máy ảo Oracle không bị coi là nhàn rỗi (`RR-03`) |
| **GitHub Actions + GHCR** | Dựng, kiểm thử, lưu ảnh và triển khai — **không nằm trên đường chạy** | HTTPS + SSH | Một chiều lúc triển khai | `NFR-37` gián tiếp | Hỏng thì triển khai tay bằng `docker compose` trên máy ảo. Không ảnh hưởng hệ thống đang chạy |

## 2.4. Sáu hệ thống ngoài **không** có — và vì sao

Ghi lại để trả lời ngay khi bị hỏi *"sao kiến trúc thiếu cái này?"*:

| Không có | Vì sao | Căn cứ |
|---|---|---|
| **Nhà cung cấp danh tính ngoài** — Google OAuth, SAML, LDAP | Hệ thống tự xác thực trên cơ sở dữ liệu của chính tenant. Đăng nhập một lần qua nhà cung cấp ngoài sẽ đặt danh tính **bên ngoài ranh giới cô lập** — đúng thứ đề tài muốn giữ bên trong. Không FR nào yêu cầu | `FR-12`, `FR-13`, `BR-16` |
| **Kho đối tượng đám mây** — S3, R2, Cloudinary | `RB-04` chốt tệp lưu trên đĩa của máy chủ ứng dụng. Cloudflare R2 chỉ là **lối thoát** nếu buộc phải chuyển sang nền tảng ổ đĩa tạm, không phải thiết kế hiện tại | `RB-04`, `ADR-16`, `RR-07` |
| **Bộ môi giới thông điệp** — Kafka, RabbitMQ | Sự kiện xuyên hai vùng dữ liệu đã có lời giải không cần môi giới: **tenant tự kéo** thay vì nền tảng tự đẩy. Một tiến trình, dưới 10 tenant, tác vụ ngắn — `@Async` là đủ | `ADR-12`, `ADR-22`, `BR-88` |
| **Kênh thời gian thực** — WebSocket, dịch vụ đẩy thông báo | **Không FR/NFR nào đặt yêu cầu thời gian thực.** `FR-59` chỉ cần danh sách thông báo và số chưa đọc → hỏi vòng 60 giây là đủ. Đường nâng cấp nếu Hội đồng hỏi: `SseEmitter` | `TD-16`, `ADR-11` |
| **Dịch vụ bản đồ, SMS, chữ ký số** | Không nghiệp vụ nào cần. Chữ ký số đã bị loại tường minh | `OS-05` |
| **Dịch vụ giám sát tập trung** — Prometheus, ELK, Sentry | Không có driver; tốn RAM trên máy chủ nhỏ. Đường nâng cấp đã ghi sẵn: bật `/actuator/prometheus` chỉ là thêm một phụ thuộc | `03` §3.9 |

---

# 3. C4 LEVEL 2 — CONTAINER

## 3.1. Sơ đồ container

```mermaid
flowchart TB
    SA(["👤 System Admin"])
    TA(["👤 Tenant Admin"])
    NV(["👤 Người dùng nội bộ"])

    subgraph VM["MÁY ẢO ALWAYS-ON — Docker Compose · một lệnh khởi động · NFR-37"]
        direction TB

        CADDY["<b>caddy</b><br/>Caddy 2<br/><i>Máy chủ web · TLS tự động</i><br/>Phục vụ bản dựng tĩnh ở /<br/>Chuyển tiếp /api/* sang app"]

        SPA["<b>Bản dựng SPA</b><br/>React 18 · TypeScript · Vite<br/><i>Tệp tĩnh — không có Node chạy</i><br/>Antd · TanStack Query · Zustand"]

        APP["<b>app</b><br/>Spring Boot 3 · JVM 17<br/><i>Monolith phân tầng · MỘT tiến trình</i><br/>Caffeine cache TRONG tiến trình<br/>@Async · @Scheduled<br/>TenantRoutingDataSource"]

        MYSQL[("<b>mysql</b><br/>MySQL 8.4 LTS · InnoDB<br/><i>1 Master DB + N Tenant DB</i>")]

        QD[("<b>qdrant</b><br/>Qdrant · <i>Giai đoạn 4</i><br/>Một bộ sưu tập mỗi tenant")]

        VOL[/"<b>Volume app-uploads</b><br/>/data/uploads/tenant_&lt;mã&gt;/yyyy/MM/<br/><i>Đĩa bền — sống qua triển khai lại</i>"/]

        CADDY -->|"đọc tệp tĩnh"| SPA
        CADDY -->|"HTTP 8080 · REST/JSON<br/>cùng origin — KHÔNG cần CORS"| APP
        APP -->|"JDBC · HikariCP<br/>tối đa 3 kết nối mỗi tenant"| MYSQL
        APP -->|"HTTP · chỉ Giai đoạn 4"| QD
        APP -->|"đọc ghi theo luồng<br/>tải xuống qua API có kiểm quyền"| VOL
    end

    SA -->|"HTTPS 443"| CADDY
    TA -->|"HTTPS 443"| CADDY
    NV -->|"HTTPS 443"| CADDY

    VNP["<b>VNPay sandbox</b>"]
    SMTP["<b>Gmail SMTP</b>"]
    LLM["<b>Google Gemini API</b>"]
    UR["<b>UptimeRobot</b>"]

    APP -->|"HTTPS · chuyển hướng có chữ ký"| VNP
    VNP -->|"HTTPS GET · IPN"| CADDY
    APP -->|"SMTP 587 STARTTLS · @Async"| SMTP
    APP -->|"HTTPS · Giai đoạn 4"| LLM
    UR -->|"HTTPS · /actuator/health mỗi 5 phút"| CADDY

    style APP fill:#1168bd,color:#fff,stroke-width:2px
    style SPA fill:#1168bd,color:#fff
    style CADDY fill:#1168bd,color:#fff
    style MYSQL fill:#2b6cb0,color:#fff
    style QD fill:#2b6cb0,color:#fff
    style VOL fill:#7a5c2e,color:#fff
    style VNP fill:#999,color:#fff
    style SMTP fill:#999,color:#fff
    style LLM fill:#999,color:#fff
    style UR fill:#999,color:#fff
```

Toàn bộ hệ thống chạy trên **một máy ảo duy nhất**, và đó là hệ quả trực tiếp chứ không phải sự tiện tay: `TD-01` đòi ứng dụng có quyền tự tạo cơ sở dữ liệu lúc chạy, điều đó chỉ xảy ra khi MySQL do nhóm tự quản; một khi MySQL đã nằm trên máy ảo thì đặt ứng dụng cạnh nó loại luôn độ trễ mạng và bài toán CORS (`ADR-10`, `03` §3.8.1). Caddy đứng trước làm ba việc cùng lúc — kết thúc TLS, phục vụ bản dựng tĩnh ở `/`, chuyển tiếp `/api/*` sang Spring Boot — nên trình duyệt chỉ nhìn thấy **một origin duy nhất**, và đó là lý do cấu hình CORS chỉ tồn tại ở môi trường phát triển (`ADR-05`). Khối MySQL vẽ một container nhưng bên trong là **một Master DB cộng N cơ sở dữ liệu tenant tách rời**, mỗi cái có tài khoản đăng nhập riêng chỉ có quyền trên đúng cơ sở dữ liệu đó (`FR-02` bước 6). Volume tệp tải lên vẽ riêng vì nó là **thứ duy nhất phải sống sót qua mỗi lần triển khai lại** (`RB-04`, `TD-05`) — mất nó là mất toàn bộ tệp đính kèm.

## 3.2. Bảng container

| Container | Công nghệ | Trách nhiệm | Vì sao tồn tại | Căn cứ |
|---|---|---|---|---|
| **Bản dựng SPA** | React 18.3.1 · TypeScript 5 · Vite 6 | Kết xuất 65 màn hình và 31 popup; chặn tuyến theo quyền; dựng biểu mẫu động từ siêu dữ liệu | Không có kết xuất phía máy chủ vì toàn hệ thống nằm sau đăng nhập, không FR nào đòi SEO | `ADR-05`, `TD-26` |
| **caddy** | Caddy 2 — ảnh `sflow-web` mang sẵn bản dựng SPA | Kết thúc TLS, xin và gia hạn chứng chỉ, phục vụ tĩnh, chuyển tiếp API | `RB-05` đòi địa chỉ HTTPS công khai cho gọi ngược thanh toán. Caddy tự lo chứng chỉ, ít cấu hình hơn nginx + certbot | `RB-05`, `TD-06`, `03` §3.7 |
| **app** | Spring Boot 3.5 · JVM 17 | Toàn bộ nghiệp vụ; định tuyến nguồn dữ liệu theo tenant; bộ định thời; gửi thư; gọi dịch vụ ngoài | Một tiến trình sống lâu là **điều kiện** để `TenantContext` và sổ đăng ký bể kết nối hoạt động | `ADR-02`, `TD-02`, `TD-07` |
| **mysql** | MySQL 8.4 LTS, InnoDB | Master DB 10 bảng + N Tenant DB 31 bảng *(chốt ở `06-database-design.md`)* | `SELECT … FOR UPDATE` cho xoay vòng và sinh mã đơn; tài khoản ứng dụng có quyền tạo cơ sở dữ liệu lúc chạy | `ADR-01`, `ADR-09`, `TD-01`, `TD-20` |
| **qdrant** *(Giai đoạn 4)* | Qdrant 1.1x | Kho véc-tơ, một bộ sưu tập `tenant_<mã>_docs` mỗi tenant | Tách dữ liệu theo bộ sưu tập khớp thẳng `BR-78`. **Có ngưỡng xét lại:** dưới ~10.000 đoạn văn bản thì chuyển sang lưu embedding trong MySQL và bớt hẳn một container | `ADR-13`, `TD-27`, `BR-78` |
| **Volume `app-uploads`** | Docker named volume | Tệp đính kèm đơn và tài liệu tri thức, cây thư mục tách theo tenant | Đĩa bền là ràng buộc cứng; cây thư mục theo tenant giữ câu chuyện cô lập tới tận tầng tệp và biến *dung lượng đã dùng* của `FR-07` thành phép cộng một thư mục | `RB-04`, `ADR-16`, `FR-07`, `FR-57` |

## 3.3. Giao thức giữa các container

| Từ | Đến | Giao thức | Ghi chú |
|---|---|---|---|
| Trình duyệt | caddy | **HTTPS 443**, JSON UTF-8, `Authorization: Bearer <token>` | Một origin duy nhất |
| caddy | app | **HTTP 8080** trong mạng Docker nội bộ | Không ra khỏi máy ảo nên không cần TLS chặng này |
| caddy | Bản dựng SPA | Đọc tệp tĩnh | — |
| app | mysql | **JDBC** qua `mysql-connector-j` 9.x, HikariCP | **Một bể kết nối riêng cho mỗi tenant**, tối đa 3 kết nối, khởi tạo lười, thu hồi sau 30 phút nhàn rỗi (`RB-06`, `NFR-05`, `NFR-06`) |
| app | qdrant | **HTTP** | Chỉ Giai đoạn 4 |
| app | Volume | Hệ tệp, đọc ghi **theo luồng** | Không nạp trọn tệp vào bộ nhớ — máy chủ RAM nhỏ (`ADR-16`) |
| app | Gmail | **SMTP 587 STARTTLS** | Bất đồng bộ, có thời hạn chờ (`BR-70`) |
| app | VNPay, Gemini | **HTTPS** ra ngoài | Thời hạn chờ ngắn, lỗi không lan ngược (`NFR-22`, `TD-42`) |
| VNPay | caddy | **HTTPS POST** gọi ngược | Không cần đăng nhập, xác thực bằng chữ ký, xử lý đúng một lần (`BR-10`) |

## 3.4. Ba thứ sơ đồ **cố ý** không có

| Không có | Thay bằng | Vì sao | Căn cứ |
|---|---|---|---|
| **Container bộ nhớ đệm riêng** | Caffeine chạy **trong chính tiến trình** `app` | Nhu cầu đệm thật sự chỉ có hai: tra bản ghi tenant ở Master DB mỗi yêu cầu, và tra tập quyền mỗi yêu cầu. Cả hai là vài chục bản ghi trong một tiến trình duy nhất — thêm một container, một cổng, một điểm hỏng để làm việc đó là không đáng | `ADR-12`, `TD-21` |
| **Kênh hai chiều tới trình duyệt** | TanStack Query gọi lại điểm cuối đếm chưa đọc mỗi 60 giây | 50 người × 1 lần/phút ≈ 1 yêu cầu/giây — không đáng kể so với `NFR-01`. Trễ tối đa 60 giây chấp nhận được cho nghiệp vụ phê duyệt đơn từ | `ADR-11`, `TD-16`, `FR-59` |
| **Nhiều bản sao `app`** | Đúng một bản | `NFR-08` chỉ đòi phục vụ ≥10 tenant **trên một tiến trình**; không NFR nào đặt chỉ tiêu mở rộng ngang. Nhân bản sẽ phá cache trong tiến trình và làm sổ đăng ký bể kết nối lệch nhau giữa các bản | `NFR-08`, `ADR-02`, `ADR-12` |

---

# 4. KIẾN TRÚC NỘI BỘ BACKEND

## 4.1. Năm tầng và trách nhiệm

Bảng dưới đây ghi cả **cấm làm gì**, vì phần lớn lỗi kiến trúc trong một monolith phân tầng đến từ việc một tầng làm việc của tầng khác.

| Tầng | Được làm | **Cấm làm** | Lỗi hay gặp |
|---|---|---|---|
| **Lọc** — `JwtAuthFilter`, `TenantFilter` | Giải mã mã thông báo; lấy mã tenant; tra và kiểm trạng thái tenant; nạp `TenantContext` và MDC; **xoá cả hai trong `finally`** | Không chạm nghiệp vụ. Không mở giao dịch. Không tra quyền — quyền tra ở tầng điều khiển | Quên `finally` → rò dữ liệu sang yêu cầu kế tiếp (`RR-01`). Đặt sai thứ tự hai bộ lọc → `TenantFilter` không có danh tính để đọc mã tenant |
| **Điều khiển** — `@RestController` | Nhận và trả DTO; `@PreAuthorize` theo mã quyền; `@Valid` cho DTO cấu trúc cố định; gói kết quả vào envelope | **Không chứa quy tắc nghiệp vụ.** Không gọi repository trực tiếp. Không đọc `TenantContext` — đã có bộ lọc lo | Nhét điều kiện nghiệp vụ vào controller → không kiểm thử đơn được, và lặp lại ở mọi điểm cuối |
| **Nghiệp vụ** — `@Service` | 8 thuật toán lõi của `02` §5; máy trạng thái của `02` §4; kiểm hạn mức gói; kiểm ràng buộc động từ `validation_rules`; **kiểm quyền theo dữ liệu**; ranh giới `@Transactional` | Không biết gì về HTTP — không nhận đối tượng yêu cầu, không trả mã trạng thái | Quên lớp kiểm quyền thứ hai: có quyền `TICKET_VIEW_DEPT` **chưa đủ**, còn phải thật sự phụ trách đơn vị đó (`BR-58`, `BR-76`) |
| **Truy cập dữ liệu** — `@Repository` | Truy vấn qua Spring Data JPA; khoá bi quan `SELECT … FOR UPDATE` ở hai chỗ bắt buộc | **Không viết điều kiện lọc theo tenant** — ranh giới cô lập là bản thân cơ sở dữ liệu. Không khai quan hệ khoá ngoại xuyên hai vùng dữ liệu | Sinh thực thể bằng công cụ tự động rồi để nó tạo quan hệ xuyên vùng (`BR-88`, `03` §3.10.4) |
| **Hạ tầng cô lập** — `TenantRoutingDataSource`, `TenantDataSourceRegistry` | Chọn bể kết nối theo mã tenant hiện tại; dựng bể **lười**; thu hồi bể nhàn rỗi | Không chứa nghiệp vụ nào | Dựng sẵn toàn bộ bể lúc khởi động → một tenant khai sai thông số làm hỏng cả ứng dụng, vi phạm `NFR-24` |

**Hai chỗ bắt buộc khoá bi quan**, không được quên: cập nhật con trỏ xoay vòng `workflow_steps.last_assigned_user_id` khi áp luật *chia đều* (`BR-45`, `02` §5.3) và tăng bộ đếm khi sinh mã đơn (`BR-49`, `02` §5.6). Cả hai là nơi hai yêu cầu đồng thời sẽ giẫm lên nhau nếu chỉ dựa vào giao dịch thường.

## 4.2. Phân gói

```text
com.sflow
├── config/          cấu hình Spring, hai EntityManagerFactory, bảo mật
│                    Flyway hai nhánh db/migration/master/ và tenant/, không dùng chung tệp (NFR-34)
├── infra/           MOD-01 — TenantContext · TenantResolver · TenantFilter
│   │                TenantRoutingDataSource · TenantDataSourceRegistry
│   ├── isolation/   kiểm chứng cô lập — FR-76, SCR-28 (§4.7)
│   ├── health/      chỉ báo bể kết nối đang mở — NFR-13
│   └── event/       sự kiện TenantContextEstablished — điểm móc BR-88
├── common/          MOD-02 — envelope phản hồi · RestControllerAdvice · MessageSource
│   ├── quota/       hạn mức gói — FR-74
│   ├── module/      bật tắt mô-đun — FR-75
│   ├── audit/       nhật ký tenant — FR-77
│   └── i18n/        đa ngôn ngữ — FR-78
└── module/
    ├── a_platform/  FR-01 → FR-11   quản trị nền tảng          (Master DB)
    ├── b_auth/      FR-12 → FR-18   xác thực và tài khoản
    ├── c_org/       FR-19 → FR-28, FR-79, FR-80   cơ cấu tổ chức, phân quyền, ẩn danh, nhập hàng loạt
    ├── d_form/      FR-29 → FR-35   mẫu đơn động
    ├── e_workflow/  FR-36 → FR-42   quy trình và phân công
    │   └── assignment/  bốn lớp luật chọn — mẫu Strategy (ADR-20)
    ├── f_ticket/    FR-43 → FR-58, FR-61   đơn từ, xử lý, cảnh báo quá hạn
    ├── g_notify/    FR-59 → FR-60   thông báo và thư
    ├── h_report/    FR-62 → FR-67   báo cáo và thống kê
    └── i_assistant/ FR-68 → FR-73   trợ lý ảo (Giai đoạn 4)
```

Cây thư mục đầy đủ tới cấp tệp ở `11-project-structure.md` §4. Phân hệ J **không thành một gói nghiệp vụ riêng** vì nó cắt ngang: hạn mức gói phải kiểm ở `c_org` khi tạo nhân viên, ở `d_form` khi xuất bản mẫu đơn, ở `f_ticket` khi gửi đơn (`ADR-02`). Phân hệ J cũng không gom thành một gói `common/platform/`, vì hai lý do: `FR-76` là cơ chế cô lập nên phải nằm cạnh `TenantContext` trong `infra/`; và tên `platform` trùng với `a_platform/` *(quản trị nền tảng, một thứ hoàn toàn khác)*. `FR-61` nằm ở `f_ticket/` chứ không ở `g_notify/` vì nó quét bảng `ticket_steps` của `f_ticket/` — đặt ở `g_notify/` sẽ sinh vòng (`05` §3.2 vòng 4). Gói `e_workflow/assignment` là chỗ duy nhất áp mẫu Strategy — bốn lớp luật chọn, Spring gom thành một bảng tra; **năm cách xác định nhóm ứng viên nằm ngoài gói này**, chạy trước và độc lập, đúng yêu cầu của `NFR-49`.

## 4.3. Vòng đời một request

```mermaid
sequenceDiagram
    autonumber
    participant B as Trình duyệt
    participant CD as Caddy
    participant JF as JwtAuthFilter
    participant TF as TenantFilter
    participant PL as PlatformEventPull · MOD-03
    participant AU as PreAuthorize
    participant CT as Controller
    participant SV as Service
    participant RP as Repository
    participant DS as TenantRoutingDataSource
    participant DB as Tenant DB
    participant EH as RestControllerAdvice

    B->>CD: HTTPS GET /api/t/tickets · Authorization Bearer · Accept-Language vi
    CD->>JF: HTTP 8080 — cùng origin, không CORS

    JF->>JF: Giải mã HS256, lấy sub và tenant. Mã thông báo KHÔNG mang quyền · ADR-15, CH-13
    alt Mã thông báo thiếu, sai chữ ký hoặc quá 8 giờ
        JF-->>B: 401 · envelope lỗi · nhóm MSG xác thực
    else Mã thông báo hợp lệ
        JF->>TF: Danh tính đã xác lập
    end

    TF->>TF: TenantResolver — ba mức: mã thông báo → tên miền con → đường dẫn<br/>có mã thông báo thì KHÔNG tin URL · BR-16, NFR-50
    TF->>DS: Tra bản ghi tenant ở Master DB qua Caffeine · TD-21
    alt Tenant không tồn tại
        TF-->>B: 404 · SCR-09
    else Tenant tạm khoá, hết hạn, chấm dứt hoặc chưa tới ngày hiệu lực
        TF-->>B: 403 · SCR-09 · MSG-13, 14, 15, 18 · BR-85 tự chuyển trạng thái nếu quá hạn
    else Tenant đang hoạt động
        TF->>TF: TenantContext.set và MDC tenantCode · NFR-53
    end

    TF->>PL: Phát sự kiện TenantContextEstablished — đồng bộ, cùng luồng
    opt Người dùng giữ vai trò hệ thống, một lần cho mỗi mã thông báo · đệm Caffeine theo tenant, sub, iat
        PL->>PL: Đọc hoá đơn PENDING, FAILED của ĐÚNG tenant này ở Master
        PL->>DB: Ghi notifications qua MOD-09, chống trùng theo số hoá đơn · BR-88, 02 §5.8
    end

    TF->>AU: Chuyển tiếp chuỗi lọc
    AU->>DB: Tra tập quyền theo userId. Caffeine TTL 30–60s có xoá tường minh · ADR-19
    alt Thiếu mã quyền yêu cầu
        AU-->>B: 403 · SCR-09 · NFR-14
    else Tài khoản còn phải đổi mật khẩu, điểm cuối không phải đổi mật khẩu
        AU-->>B: 403 MSG-30 · giao diện chuyển SCR-05 biến thể bắt buộc · 07 EP-04-14
    else Đủ quyền
        AU->>CT: Vào điểm cuối
    end

    CT->>CT: Valid trên DTO cấu trúc cố định
    CT->>SV: Gọi nghiệp vụ
    SV->>SV: Kiểm validation_rules · TD-09. Kiểm quyền theo dữ liệu · BR-58, BR-76. Kiểm hạn mức · 02 §5.7
    alt Vi phạm quy tắc nghiệp vụ
        SV-->>EH: Ném ngoại lệ nghiệp vụ
        EH-->>B: 422 · envelope lỗi có code, message, action
    else Đối tượng đã ở trạng thái khác, hoặc lệch version
        SV-->>EH: Ném ngoại lệ xung đột
        EH-->>B: 409 · MSG-34 hoặc mã xung đột riêng · tải lại dữ liệu
    else Vượt hạn mức gói
        SV-->>EH: Ném LoiVuotHanMuc
        EH-->>B: 429 · nhóm MSG hạn mức · FR-74
    else Hợp lệ
        SV->>RP: Truy vấn — KHÔNG lọc theo tenant trong câu lệnh
        RP->>DS: Xin kết nối
        DS->>DS: Chọn bể theo TenantContext hiện tại. Lười, tối đa 3 · RB-06
        opt Không mở được kết nối tới vùng dữ liệu tenant
            DS-->>EH: Lỗi kết nối
            EH-->>B: 503 · MSG-51
        end
        DS->>DB: JDBC
        DB-->>SV: Dữ liệu
        SV-->>CT: Kết quả
        CT-->>B: 200 · envelope success có data và meta phân trang
    end

    Note over TF: finally — TenantContext.clear và MDC.clear<br/>BẮT BUỘC, chạy cả khi có ngoại lệ · RR-01
```

Sơ đồ này là **khuôn chung cho mọi yêu cầu nghiệp vụ** trong hệ thống; chín sơ đồ ở §6.2 chỉ vẽ phần riêng của từng nghiệp vụ và ngầm hiểu đã đi qua chuỗi này. Thứ tự hai bộ lọc không đảo được: `JwtAuthFilter` phải chạy trước vì `TenantFilter` lấy mã tenant **từ mã thông báo**, không từ đường dẫn (`BR-16`, `NFR-11`) — ngoại lệ duy nhất là điểm cuối đăng nhập tenant, nơi chưa có mã thông báo nên buộc phải đọc mã tenant từ đường dẫn. Bước tra quyền nằm **sau** `TenantFilter` chứ không nằm trong mã thông báo, vì `CH-13` chốt rằng gỡ vai trò phải có hiệu lực ngay chứ không chờ hết 8 giờ; cache Caffeine bù lại chi phí, và nó **có đường xoá tường minh** nên cửa sổ lệch thực tế là tức thì (`ADR-19`). Khối `finally` ở cuối vẽ tách ra vì nó chạy **cả khi có ngoại lệ** — đây là `RR-01`, rủi ro duy nhất trong danh sách có thể không bao giờ lộ ra khi kiểm thử thủ công.

Bước *tenant tự kéo* (`BR-88`, `02` §5.8) vẽ bằng **sự kiện** chứ không bằng lời gọi thẳng, có chủ đích: `TenantFilter` thuộc `infra/` *(tầng nhân)* nên không được biết tới nghiệp vụ hoá đơn. Nó chỉ phát sự kiện `TenantContextEstablished`; phần nghe sự kiện nằm ở `a_platform/billing/` — chủ sở hữu bảng `invoices` — và ghi thông báo qua `g_notify/`. Sự kiện chạy đồng bộ trên cùng luồng nên bên nghe thấy đúng `TenantContext`; lệnh ghi chạy trong phiên của chính tenant, nên đây **không phải** một đường ghi từ phạm vi nền tảng vào Tenant DB (`05` §2 MOD-03, §3.2 vòng 6).

## 4.4. Định tuyến nguồn dữ liệu

```mermaid
flowchart LR
    REQ["Yêu cầu HTTP"] --> TC{{"TenantContext<br/>ThreadLocal"}}

    TC -->|"rỗng — đường dẫn /api/admin/**"| MDS["masterDataSource<br/>cố định"]
    TC -->|"có mã tenant — /api/t/**"| TRD["TenantRoutingDataSource<br/>kế thừa AbstractRoutingDataSource"]

    TRD --> REG{"TenantDataSourceRegistry<br/>ConcurrentMap mã → bể"}
    REG -->|"đã có bể"| POOL
    REG -->|"chưa có — dựng LƯỜI"| NEW["Đọc thông số kết nối từ Master DB<br/>Giải mã mật khẩu AES-256-GCM<br/>Dựng HikariConfig: tối đa 3, tối thiểu 0"]
    NEW --> POOL["Bể kết nối HikariCP của đúng tenant"]

    MDS --> EMF1["EntityManagerFactory Master<br/>10 bảng"]
    POOL --> EMF2["EntityManagerFactory Tenant<br/>31 bảng"]

    EMF1 --> DBM[("MASTER DB")]
    EMF2 --> DBT[("TENANT DB của đúng tenant đó")]

    EVICT["Tác vụ nền mỗi 10 phút<br/>đóng bể nhàn rỗi trên 30 phút · NFR-06"] -.->|"thu hồi"| REG

    style TC fill:#ffe0e0,stroke:#c00,stroke-width:2px
    style NEW fill:#fff4d0,stroke:#c90
```

Cơ chế nằm ở **tầng Spring, độc lập với JPA**, nên giải thích cho Hội đồng bằng đúng một sơ đồ là đủ — đó là lý do chọn `AbstractRoutingDataSource` thay vì cơ chế đa người thuê sẵn có của Hibernate (`ADR-04`). Điểm phải làm đúng và dễ làm sai nhất khi dựng khung là **hai `EntityManagerFactory`**: Master DB và Tenant DB là hai lược đồ hoàn toàn khác nhau, không dùng chung được một cái. Bể kết nối dựng **lười** chứ không dựng sẵn lúc khởi động, vì `NFR-24` đòi một tenant khai sai thông số chỉ được làm hỏng nhánh của chính nó — bốn tenant còn lại vẫn phục vụ bình thường (`TD-33`). Tác vụ thu hồi chạy mỗi 10 phút đóng những bể nhàn rỗi quá 30 phút, giữ cho 10 tenant nhân 3 kết nối không cùng lúc chiếm bộ nhớ trên một máy ảo nhỏ (`RB-06`, `NFR-05`, `NFR-06`).

Dựng bể **lười** từ thông số đọc ở Master DB cũng chính là bằng chứng của **`NFR-48`**: thêm một tenant mới là thêm **một dòng dữ liệu** ở Master DB — **0 dòng mã sửa, 0 lần khởi động lại**; lần yêu cầu đầu tiên của tenant đó tự dựng bể. Tương tự cho **`NFR-50`**: cách xác định tenant nằm gọn trong `TenantResolver` với ba mức ưu tiên *mã thông báo → tên miền con → đường dẫn* (§4.3). Chuyển từ định tuyến theo đường dẫn sang theo tên miền con chỉ đổi thứ tự hoặc bật một mức trong lớp đó — tầng nghiệp vụ đọc mã tenant qua `TenantContext` nên **0 thay đổi ở tầng nghiệp vụ**.

## 4.5. Ánh xạ ngoại lệ → mã HTTP → thông báo

Toàn bộ đi qua **một `@RestControllerAdvice` duy nhất**. `NFR-27` đòi **100%** thông báo lỗi có đủ *nguyên nhân và việc cần làm*, và **0** thông báo lộ vết lỗi kỹ thuật, tên bảng, tên lớp hay câu truy vấn — một chỗ xử lý là cách duy nhất bảo đảm được con số 100%.

| Ngoại lệ | HTTP | Nhóm `MSG-*` | Hành vi của bộ chặn Axios |
|---|---|---|---|
| Dữ liệu vào sai định dạng, `@Valid` thất bại, ràng buộc động vi phạm | **400** | Nhóm lỗi biểu mẫu | Đánh dấu lỗi vào **từng ô nhập** theo `error.fields[]` |
| Thiếu mã thông báo, sai chữ ký, quá 8 giờ | **401** | Nhóm xác thực | Xoá mã thông báo khỏi `localStorage`, điều hướng về `SCR-02` |
| Thiếu mã quyền, hoặc có quyền nhưng không phụ trách đơn vị | **403** | Nhóm phân quyền | Điều hướng `SCR-09` biến thể *không đủ quyền* |
| Không tìm thấy bản ghi, hoặc mã tenant không tồn tại | **404** | Nhóm không tìm thấy | `SCR-09` biến thể *không tìm thấy* |
| Khoá lạc quan thất bại, trạng thái đã đổi bởi người khác, hoặc thao tác không áp dụng cho trạng thái hiện tại | **409** | Nhóm xung đột — mã chung `MSG-34` | Hiện thông báo và **tải lại dữ liệu** — `UC-F06` E2, E3 |
| Vi phạm quy tắc nghiệp vụ: `BR-87`, vòng uỷ quyền, đùn đẩy vòng tròn | **422** | Nhóm quy tắc nghiệp vụ | Hiện `error.message` kèm `error.action`, giữ nguyên dữ liệu người dùng đang nhập |
| Vượt hạn mức gói, chống dò mật khẩu chặn tạm, hoặc **vượt giới hạn tần suất** (`07` §1.8) | **429** | Nhóm hạn mức · `MSG-17` | **Phân nhánh theo `error.code`, không chỉ theo mã HTTP:** hạn mức gói → `SCR-09` biến thể *vượt hạn mức*; chặn dò mật khẩu → đếm ngược 15 phút ở `SCR-02`; `MSG-17` → **ở lại màn hiện tại**, đếm ngược theo tiêu đề `Retry-After` rồi tự bật lại nút |
| Dịch vụ ngoài không phản hồi — vùng dữ liệu tenant, thư, cổng thanh toán, mô hình ngôn ngữ | **503** | `MSG-51` · `MSG-52` · `MSG-53` · `MSG-57` | Hiện thông báo, giữ nguyên dữ liệu đang nhập, cho thử lại (`07` §1.4) |
| Lỗi không lường trước | **500** | Một mã chung | Hiện thông báo chung; **vết lỗi chỉ ghi vào nhật ký kỹ thuật**, không bao giờ trả ra ngoài (`NFR-27`) |

## 4.6. Trục ngang: giao diện công khai của module

Năm tầng ở §4.1 là **trục dọc** — `Controller → Service → Repository` bên trong một module. Giữa các module còn một **trục ngang**, và đọc §4.1 một mình dễ bỏ sót nó:

1. **Mỗi module có một thư mục `api/` — cửa ngang duy nhất.** Module khác chỉ được gọi những gì nằm trong `api/`; mọi thứ ngoài `api/` là nội bộ. `entity/` và `repository/` **không bao giờ** nằm trong `api/` — module khác nhận DTO, không nhận thực thể. Ví dụ: `h_report/` lấy số liệu đơn qua `TicketQueryService` trong `f_ticket/api/`, **không** gọi thẳng `TicketRepository`.
2. **Bốn cổng đảo phụ thuộc là ngoại lệ duy nhất** cho hướng gọi thông thường: `TenantRegistryPort` · `PackageLimitPort` · `QuotaCounterPort` · `PersonalDataContributorPort`. Cổng khai ở module tầng dưới, module tầng trên hiện thực, để tầng dưới không phải gọi ngược lên. Ngoài bốn cổng này, hệ thống không áp mô hình cổng–bộ tiếp hợp ở đâu khác (§1.1).
3. **Đồ thị phụ thuộc giữa 11 module không có vòng**, và thứ tự phát triển là một phép sắp xếp tô-pô của đồ thị đó.

Danh sách dịch vụ công khai của từng module, bốn cổng, đồ thị phụ thuộc và sáu vòng đã cắt nằm ở `05-module-structure.md` §2, §3. **Mục này chỉ nêu nguyên tắc**, không chép lại chi tiết để hai tài liệu không lệch nhau.

## 4.7. Kiểm chứng cô lập — `SCR-28` · `FR-76`, `NFR-13`

`01` §1.4 xếp phần *chứng minh được cô lập dữ liệu* (`FR-02`, `FR-13`, `FR-76`, `NFR-10` → `NFR-13`) vào nhóm **ưu tiên cao nhất khi phải đánh đổi**. Kiểm thử tự động (`NFR-12`, §8.2) chứng minh cho **nhóm phát triển**; `NFR-13` đòi thêm một cách chứng minh **trực quan cho Hội đồng**. Có hai thứ làm việc đó, cả hai nằm trong `infra/`:

| Thành phần | Làm gì | Hội đồng thấy gì |
|---|---|---|
| **`IsolationProbeService`** — màn `SCR-28` | Đọc `TenantContext` hiện tại và tên cơ sở dữ liệu mà kết nối đang trỏ tới; rồi **cố ý thử đọc một bản ghi của tenant khác** bằng mã thông báo hiện tại | Hai tenant đăng nhập song song, mỗi bên thấy **tên cơ sở dữ liệu riêng** của mình; lần thử truy cập chéo trả **không tìm thấy** ngay trên màn hình — cố ý không phân biệt với *không tồn tại*, để không lộ định danh của tenant khác (`07` §1.4, `EP-01-02`) |
| **Chỉ báo sức khoẻ tự viết** | Liệt kê các bể kết nối tenant **đang mở** trong `TenantDataSourceRegistry`: mã tenant, số kết nối đang dùng, thời điểm dùng gần nhất | Mở điểm kiểm tra sức khoẻ nội bộ *(yêu cầu vai trò quản trị)* trước và sau khi tenant thứ hai đăng nhập — **một bể mới xuất hiện**, đúng cơ chế dựng lười ở §4.4 |

Hai thành phần này truy vết về `NT-01` → `NT-03` ở `01` Phụ lục B. `FR-76` **không có use case** — `01` §10.2 ghi rõ vì nó phục vụ trọng tâm học thuật, không phục vụ nghiệp vụ đơn từ.

---

# 5. KIẾN TRÚC NỘI BỘ FRONTEND

## 5.1. Hai cây định tuyến không nối nhau

```mermaid
flowchart TB
    ROOT["/ — React Router 6, chế độ khai báo"]

    subgraph PUB["CÔNG KHAI — không cần mã thông báo"]
        P1["/login → SCR-01 Đăng nhập nền tảng"]
        P2["/t/:tenantCode/login → SCR-02 Đăng nhập tenant"]
        P3["/forgot-password → SCR-03"]
        P4["/reset-password/:token → SCR-04"]
        P5["/pay/:invoiceNo → SCR-19 và SCR-20<br/>ngoại lệ duy nhất bắc cầu hai phạm vi"]
    end

    subgraph ADM["/admin/* — PHẠM VI NỀN TẢNG · Master DB"]
        G1{{"RequireAuth phạm vi nền tảng"}}
        A10["SCR-10 Bảng điều khiển"]
        A1["Gói dịch vụ · SCR-11, 12"]
        A2["Doanh nghiệp · SCR-13, 14, 15, 16"]
        A3["Tài chính · SCR-17, 18"]
        A4["Vận hành · SCR-21, 22, 23, 28"]
        A5["Báo cáo · SCR-26, 27"]
        A6["Hệ thống · SCR-24, 25"]
        G1 --> A10 --> A1 & A2 & A3 & A4 & A5 & A6
    end

    subgraph TEN["/t/:tenantCode/* — PHẠM VI TENANT · Tenant DB"]
        G2{{"RequireAuth phạm vi tenant"}}
        L8["SCR-08 Khung ứng dụng và thanh điều hướng<br/>menu sinh từ TẬP QUYỀN, không từ tên vai trò"]
        T29["SCR-29 Bảng điều khiển tenant"]
        T1["Tổ chức · SCR-30→38, 65 · cần ORG, USER, ROLE"]
        T2["Mẫu đơn và quy trình · SCR-39→49 · cần FORM, WORKFLOW"]
        T3["Đơn từ · SCR-51→58 · cần TICKET"]
        T4["Báo cáo · SCR-59, 60 · cần REPORT"]
        T5["Trợ lý ảo · SCR-61→64 · cần KNOWLEDGE"]
        T6["Kiểm chứng cô lập · SCR-28"]
        G2 --> L8 --> T29 & T1 & T2 & T3 & T4 & T5 & T6
    end

    SHARED["Dùng chung hai phạm vi<br/>SCR-05 Đổi mật khẩu · SCR-06 Hồ sơ<br/>SCR-07 Thông báo · SCR-09 Trạng thái hệ thống"]

    ROOT --> PUB
    P1 --> G1
    P2 --> G2
    ADM -.- SHARED
    TEN -.- SHARED

    ADM x--x|"KHÔNG có đường đi — OS-04 loại đăng nhập hỗ trợ"| TEN

    style G1 fill:#ffe0e0,stroke:#c00
    style G2 fill:#ffe0e0,stroke:#c00
    style P5 fill:#fff4d0,stroke:#c90
```

Frontend có **hai cây điều hướng hoàn toàn độc lập**, không có liên kết nào nối chúng lại — đây là hệ quả trực tiếp của nguyên tắc cô lập cộng với việc `OS-04` loại bỏ chức năng đăng nhập hỗ trợ (`02` §12.1), và là phần phía trình duyệt của `NFR-09`: hai phạm vi dữ liệu tách biệt, tài khoản nền tảng không chạm được dữ liệu tenant. Một System Admin đăng nhập xong **không có cách nào** bấm sang giao diện của một doanh nghiệp; muốn xem dữ liệu tenant thì phải có tài khoản của chính tenant đó. Ngoại lệ duy nhất là `SCR-19` trang thanh toán hoá đơn: Tenant Admin mở từ liên kết trong thư `MAIL-08`, trang thuộc phạm vi nền tảng nhưng phục vụ người dùng tenant — nó chỉ đọc **đúng một hoá đơn theo mã hợp lệ** và không có đường đi tiếp vào bất cứ màn hình quản trị nào. Mã tenant xuất hiện trên đường dẫn chỉ để trình duyệt biết hiển thị logo và màu nào; **máy chủ không bao giờ tin nó** sau khi đã đăng nhập (`BR-16`).

## 5.2. Bố cục theo quyền, không theo tên vai trò

`SCR-08` là khung chung cho toàn bộ phạm vi tenant: thanh điều hướng, chuông thông báo, nút đổi ngôn ngữ, nút đăng xuất, nhận diện doanh nghiệp. Ba điều bắt buộc:

1. **Menu sinh từ tập quyền nhận từ API**, không từ tên vai trò. Vai trò do tenant tự tạo với tổ hợp bất kỳ trong 38 quyền (`FR-22`, `RB-11`), nên không thể viết một phép so sánh với tên vai trò ở bất cứ đâu. Điều kiện hiển thị của từng mục và từng nút luôn phát biểu theo **mã quyền**.
2. **Mục menu còn lọc thêm theo mô-đun mà gói dịch vụ bật.** Tenant mua gói không có mô-đun trợ lý ảo thì không thấy `SCR-61` đến `SCR-64`, dù người dùng có quyền `KNOWLEDGE_QUERY` (`FR-75`).
3. **Ẩn menu không phải là kiểm soát truy cập.** Gõ thẳng đường dẫn vẫn phải bị máy chủ chặn bằng 403 — `NFR-14` đòi kiểm quyền **100% ở tầng máy chủ**.

Hệ quả đáng lưu ý: vai trò *Quản trị doanh nghiệp* giữ đủ 38 quyền nên dùng được cả 9 màn hình vốn ghi vai trò *người dùng nội bộ* — tính theo quyền thật, Tenant Admin dùng được **48/65 màn hình**, không phải 39 (`02` §13.2).

## 5.3. Quản lý trạng thái — hai thư viện, ranh giới rõ

| Loại trạng thái | Công cụ | Nội dung | Căn cứ |
|---|---|---|---|
| **Trạng thái máy chủ** — khoảng 90% | TanStack Query 5 | Mọi dữ liệu lấy từ API: danh sách, chi tiết, siêu dữ liệu mẫu đơn. Query lo bộ nhớ đệm, làm mới sau khi ghi, và trạng thái phân trang cho `FR-48` | `ADR-07` |
| **Trạng thái phiên** | Zustand 5 | Người dùng, mã tenant, **tập quyền nhận từ API**, ngôn ngữ | `ADR-07`, `TD-18` |
| **Trạng thái giao diện tạm** | Zustand hoặc state cục bộ | Tab đang mở, popup đang hiện, bộ lọc chưa áp dụng | `ADR-07` |

**Thông báo dùng đúng một dòng cấu hình:** `refetchInterval: 60_000` trên truy vấn đếm chưa đọc. Đó là **toàn bộ** phần hiện thực của `FR-59` — không kênh thời gian thực, không hàng đợi, không dịch vụ đẩy (`ADR-11`, `TD-16`). Redux Toolkit bị loại vì thừa: không có trạng thái phía client nào đủ phức tạp để biện minh cho lượng mã khuôn mẫu, trong khi nhóm chỉ có 2 người.

## 5.4. Tầng gọi API và xử lý mã thông báo

Đúng **một** thực thể Axios dùng chung cho toàn ứng dụng, với hai bộ chặn:

**Bộ chặn yêu cầu** — gắn `Authorization: Bearer <mã thông báo>` đọc từ `localStorage`, và gắn `Accept-Language` theo ngôn ngữ đang chọn ở mỗi yêu cầu (`TD-14`).

**Bộ chặn phản hồi** — bóc lớp envelope để mã màn hình chỉ nhận phần `data`, và ánh xạ tập trung mã lỗi sang thông báo `MSG-*` theo đúng bảng §4.5. Tập trung ở một chỗ là cách duy nhất bảo đảm `NFR-27` đạt 100% mà kiểm chứng được.

**Nơi lưu mã thông báo: `localStorage`, khoá `sflow.token`** (`03` `ADR-15`). Bốn hệ quả:

| Hệ quả | Chi tiết |
|---|---|
| **Tải lại trang giữ được phiên** | Làm mới trang lúc 10 giờ vẫn đọc lại được mã thông báo cấp lúc 8 giờ — đúng tinh thần `NFR-18` cho phép phiên 8 giờ |
| **Miễn nhiễm giả mạo yêu cầu liên trang theo thiết kế** | Mã thông báo gửi bằng **header thủ công**, không bằng cookie, nên trình duyệt không tự đính kèm nó vào yêu cầu do trang khác khởi tạo. Chi tiết ở §8.1 |
| **Đổi lại là rủi ro chèn mã kịch bản** | `localStorage` đọc được bằng JavaScript. Biện pháp bù ở §8.1: React tự thoát chuỗi, cấm chèn HTML thô, thêm chính sách bảo mật nội dung ở Caddy |
| **Hết 8 giờ là phải đăng nhập lại** | Không có mã thông báo làm mới (`ADR-15`). Bộ chặn bắt 401 → xoá khoá → điều hướng `SCR-02`, kèm thông báo *phiên đã hết hạn* phân biệt rõ với *sai mật khẩu* |

## 5.5. Chặn tuyến

Ba lớp bọc, xếp từ ngoài vào:

```text
RequireAuth scope=tenant              có mã thông báo chưa? đúng phạm vi chưa?
└── RequireModule code=ASSISTANT      gói dịch vụ có bật mô-đun này không?  FR-75
    └── RequirePermission code=KNOWLEDGE_QUERY    tập quyền có mã này không?  FR-28
```

Thiếu ở lớp nào thì điều hướng sang biến thể tương ứng của `SCR-09` chứ **không hiện trang trắng**: *chưa đăng nhập* · *mô-đun ngoài gói* · *không đủ quyền* · *doanh nghiệp bị khoá*.

> **Một câu phải nhớ và phải nói được khi bảo vệ:** chặn tuyến ở phía trình duyệt **chỉ để trải nghiệm đỡ khó chịu**. Nó không phải cơ chế bảo mật. Người dùng gõ thẳng đường dẫn, hoặc gọi API bằng công cụ dòng lệnh, đều phải bị máy chủ chặn bằng `403` — `NFR-14` đòi kiểm quyền 100% ở tầng máy chủ, và `NFR-19` xếp việc chỉ ẩn nút vào loại lỗ hổng.

## 5.6. Tuỳ biến theo tenant ở phía trình duyệt

Đây là phần frontend thể hiện trực tiếp trọng tâm học thuật của đề tài — **cùng một bản dựng JavaScript phục vụ mọi doanh nghiệp, nhưng mỗi doanh nghiệp thấy một ứng dụng khác nhau**:

| Thứ tuỳ biến | Nguồn dữ liệu | Cách hiện thực | Căn cứ |
|---|---|---|---|
| Logo, màu chủ đạo, tên hiển thị | `tenant_settings` **trong Tenant DB** | `ConfigProvider.theme.token.colorPrimary` của Ant Design — đây **chính là** cơ chế đổi màu theo tenant, không phải mô phỏng | `FR-27`, `ADR-06`, `ADR-21`, CH-15 |
| Cấu trúc biểu mẫu đơn | Siêu dữ liệu mẫu đơn trả về từ API | **Bảng tra kiểu trường → thành phần**, khoảng 7 dòng. Thêm kiểu trường thứ 8 là thêm một dòng, không phải sửa một chuỗi rẽ nhánh | `FR-31`, `NFR-51`, `TD-36` |
| Ràng buộc nhập liệu | Bản ghi `validation_rules` | Sinh mảng `rules` của Ant Design Form **lúc chạy** — mỗi cột của `validation_rules` thành một phần tử của `rules`: `is_required` → `required`, `min_length`/`max_length`, `min_value`/`max_value` → `min`/`max`, `custom_pattern` → `pattern`; `allowed_extensions`, `max_size_mb` kiểm ở trường tệp; thông báo lấy `error_message` | `FR-32`, `ADR-08`, `TD-09` |
| Mục menu hiển thị | Tập quyền cộng danh sách mô-đun gói bật | Lọc cây menu, không viết cứng | `FR-22`, `FR-75` |
| Ngôn ngữ | **Hồ sơ người dùng trong cơ sở dữ liệu**, không chỉ trình duyệt | react-i18next, không gian tên chia theo phân hệ `A…I` cộng `common`. Lưu trong cơ sở dữ liệu vì `BR-69` đòi thư gửi theo ngôn ngữ **người nhận** | `FR-78`, `BR-69`, `TD-41` |

Mẫu đơn và quy trình do tenant tự dựng, nên phía trình duyệt **không được viết cứng bất kỳ tên trường hay tên bước nào**. Mọi thứ đi qua bảng tra hoặc dữ liệu, và đó cũng là lý do TypeScript được chọn: giao diện phải bám sát hợp đồng API của 41 thực thể và siêu dữ liệu động, sai kiểu bắt lúc biên dịch rẻ hơn nhiều so với gỡ lỗi lúc chạy (`ADR-17`).

---

# 6. LUỒNG TƯƠNG TÁC FRONTEND ↔ BACKEND

## 6.1. Xác thực và cấp phát tài khoản

> **Vì sao mục này không tên là "đăng ký, đăng nhập".** Hệ thống **không có chức năng đăng ký**. `OS-07` đã loại tường minh việc khách tự đăng ký dùng thử trên trang công khai, nên không tồn tại nút *Đăng ký* trên `SCR-01` hay `SCR-02`. Tài khoản luôn do người khác tạo ra cho mình. Đây là thiết kế đúng cho một hệ thống nội bộ doanh nghiệp: nhân viên không tự khai mình vào công ty, và doanh nghiệp không tự khai mình vào hợp đồng.

### 6.1.1. Ba đường tài khoản ra đời

| # | Ai tạo | Cho ai | Màn hình | Mật khẩu ban đầu | Căn cứ |
|---|---|---|---|---|---|
| 1 | **System Admin** tạo tenant | Tài khoản **Tenant Admin đầu tiên** của doanh nghiệp | `SCR-14` | Sinh ngẫu nhiên, gửi qua thư kích hoạt `MAIL-01`. System Admin cũng có thể tự nhập tài khoản quản trị (`UC-A02` luồng thay thế A1) | `FR-02` |
| 2 | **Tenant Admin** tạo từng nhân viên | Một người dùng nội bộ | `SCR-36` | Sinh ngẫu nhiên, gửi qua `MAIL-07`; **lần đăng nhập đầu bị ép đổi mật khẩu** (`SCR-05`, `UC-B02` E6) | `FR-23` |
| 3 | **Tenant Admin** nhập hàng loạt | Nhiều người dùng cùng lúc, tối đa 500 dòng, tệp ≤ 2 MB | `SCR-65` | Như trên — mỗi tài khoản một thư `MAIL-07`. **Hạn mức gói phải kiểm trước khi tạo bất kỳ tài khoản nào** — không kiểm từng dòng, nếu không một tệp 1.000 dòng sẽ tạo được 999 tài khoản rồi mới báo vượt | `FR-80`, `FR-74`, `ADR-23` |

Cả ba đường đều đi qua thư điện tử — bên tạo tài khoản **tự truyền địa chỉ và ngôn ngữ người nhận** cho `g_notify/` (`05` §2 MOD-09) — nên `RR-05` (Gmail chặn hoặc giới hạn) ảnh hưởng thẳng tới việc **có đăng nhập được hay không**, không chỉ tới sự tiện lợi. Đó là lý do bảng phụ thuộc ở `01-requirements.md` §9.6 xếp dịch vụ thư ở mức nghiêm trọng **Cao** — cao hơn cả cổng thanh toán.

### 6.1.2. Mã thông báo và phân quyền

| Hạng mục | Quyết định | Căn cứ |
|---|---|---|
| Thuật toán ký | HS256, thư viện jjwt | `03` §3.2 |
| Nội dung mã thông báo | **Chỉ `sub` (mã người dùng), `tenant` (mã tenant) và thời hạn.** Không có danh sách quyền | `ADR-15`, CH-13 |
| Thời hạn | **8 giờ**, đúng một ngày làm việc | `NFR-18` |
| Mã thông báo làm mới | **Không có** | `ADR-15` |
| Danh sách thu hồi | **Không có** — không trạng thái phía máy chủ | `ADR-15` |
| Nơi lưu phía client | `localStorage`, khoá `sflow.token` | `ADR-15`, §5.4 |
| Nguồn xác định tenant | **Mã thông báo**, không phải URL. Ngoại lệ duy nhất: điểm cuối đăng nhập tenant | `BR-16`, `NFR-11` |
| Nguồn xác định quyền | **Tenant DB, tra ở mỗi yêu cầu**, qua Caffeine TTL 30–60 giây **có xoá tường minh** khi `FR-22`, `FR-24` hoặc `FR-25` chạy | `ADR-19`, CH-13 |
| Chống dò mật khẩu | Sai 5 lần liên tiếp → khoá tạm **15 phút**; đăng nhập đúng thì đặt lại bộ đếm | `FR-18`, `BR-18` |
| Đặt lại mật khẩu | Liên kết hiệu lực **30 phút**, dùng **một lần** | `FR-16`, `BR-17` |
| Quy tắc mật khẩu | Tối thiểu 8 ký tự, có ít nhất một chữ cái và một chữ số, không trùng mật khẩu hiện tại. Băm BCrypt độ mạnh 10, muối riêng từng mật khẩu | `BR-15`, `NFR-16` |

**Đăng xuất: trình duyệt gọi điểm cuối đăng xuất để ghi nhật ký (`FR-14` kịch bản 2, `07` `EP-04-02`, `EP-04-10`), rồi xoá khoá `sflow.token` và điều hướng về màn đăng nhập.** Nói thẳng hệ quả thay vì giấu — mã thông báo đã cấp **vẫn hợp lệ cho tới khi hết 8 giờ**, vì hệ thống không trạng thái và không có danh sách thu hồi. Ba thứ giảm nhẹ điều này, và cả ba đều đã có sẵn trong thiết kế:

1. `TenantFilter` kiểm **trạng thái tenant ở mỗi yêu cầu** — tạm khoá doanh nghiệp (`FR-03`) có hiệu lực ở lượt gọi kế tiếp.
2. Tập quyền tra từ cơ sở dữ liệu ở mỗi yêu cầu — khoá tài khoản (`FR-25`) và gỡ vai trò (`FR-24`) có hiệu lực **ngay**, vì cache có đường xoá tường minh (`ADR-19`).
3. Mã thông báo không mang quyền, nên một mã thông báo cũ **không giữ được quyền cũ** — đây chính là lỗ hổng mà `CH-13` đã đóng.

Còn lại đúng một kịch bản chưa chặn được: người dùng bị khoá tài khoản vẫn đọc được dữ liệu trong khoảng thời gian bằng TTL của cache, tối đa 60 giây. Ca kiểm thử bắt buộc ở `RR-16` nhắm thẳng vào chỗ này.

## 6.2. Chín sơ đồ tuần tự

Mọi sơ đồ dưới đây **ngầm hiểu đã đi qua chuỗi lọc ở §4.3** — phần đó không vẽ lại. Bốn nhóm, cộng lại đúng chín sơ đồ: **2** về cơ chế đa người thuê · **3** về tenant tự tuỳ biến · **2** về vận hành đơn từ · **2** về tích hợp ngoài.

**FR không vẽ sơ đồ riêng, và vì sao.** Chín sơ đồ không phủ hết 80 FR — cũng không cần. Bảng dưới ghi những FR có hệ quả kiến trúc mà không có sơ đồ riêng, để người đọc không coi là bỏ sót:

| FR | Vì sao không vẽ riêng | Kiến trúc của nó nằm ở đâu |
|---|---|---|
| `FR-30` thông tin chung mẫu đơn · `FR-33` xem trước · `FR-55` xin chuyển việc | Thao tác thêm–sửa–xem thuần, đi đúng khuôn chung §4.3 | §4.3 |
| `FR-52` chuyển tiếp · `FR-54` ghi đè người xử lý · `FR-56` uỷ quyền | Cùng điểm cuối xử lý bước với ba hành động ở §6.2.7; chuyển tiếp **sinh thêm bước lúc chạy** nên phải kiểm lại trần 7 bước (`BR-51`); uỷ quyền chi phối giai đoạn 2 của `BR-44` | §6.2.7 nhánh *Chuyển tiếp*; §6.2.6 khối bốn giai đoạn; `02` §5.4 |
| `FR-26` sơ đồ tổ chức | Chỉ đọc cây `departments` và kết xuất phía trình duyệt | `05` §2 MOD-05 |
| `FR-63` → `FR-66` bốn báo cáo | Chỉ đọc qua dịch vụ công khai của module khác, **kiểm quyền theo dữ liệu** như mọi truy vấn khác | §8.1 dòng *Kiểm quyền theo dữ liệu ở tầng báo cáo*; `05` §2 MOD-10 |
| `FR-76` kiểm chứng cô lập | Là trình diễn của cơ chế ở §4.3, §4.4 chứ không phải một luồng nghiệp vụ | §4.7 |
| `FR-77` nhật ký tenant | Mọi nghiệp vụ gọi `TenantAuditService.record`; đã hiện ở các sơ đồ dưới dạng bước *Ghi nhật ký* | §8.1 dòng *Nhật ký nghiệp vụ* |

---

### 6.2.1. Đăng nhập tenant và xác lập ngữ cảnh — `SCR-02` · `FR-13`, `FR-18`, `FR-03`

```mermaid
sequenceDiagram
    autonumber
    actor U as Nhân viên
    participant FE as SPA · SCR-02
    participant AC as AuthController
    participant MR as Master DB
    participant TS as TenantService
    participant TDB as Tenant DB
    participant JW as JwtService
    participant AU as tenant_audit_logs

    U->>FE: Mở /t/abc/login
    FE->>AC: GET thông tin đăng nhập công khai của tenant abc
    AC->>MR: Tra bản ghi tenant theo mã · qua Caffeine

    alt E1 · Tenant không tồn tại hoặc chưa sẵn sàng
        AC-->>FE: 404 · thông báo mã doanh nghiệp không đúng
    else Tenant tồn tại — KHÔNG nói trạng thái trước khi xác thực · 02 SCR-02 mục b
        AC->>TDB: Mở kết nối tenant, đọc tenant_settings · ADR-21, CH-15
        TDB-->>AC: Logo, màu chủ đạo, tên hiển thị
        AC-->>FE: Nhận diện doanh nghiệp · FR-27
        FE->>U: Hiện logo và màu của đúng doanh nghiệp

        U->>FE: Nhập tài khoản và mật khẩu
        FE->>AC: POST /api/t/abc/auth/login
        Note over AC: NGOẠI LỆ DUY NHẤT đọc mã tenant từ đường dẫn · BR-16
        AC->>TS: Đặt TenantContext, kết nối Tenant DB
        TS->>TDB: Tìm người dùng theo tài khoản

        alt E3 · Sai tài khoản hoặc sai mật khẩu
            TS->>TDB: Tăng bộ đếm đăng nhập sai
            TS-->>FE: 401 · thông báo CHUNG, không tiết lộ tài khoản có tồn tại hay không
        else E4 · Đã sai 5 lần liên tiếp
            TS-->>FE: 429 · khoá tạm 15 phút, hiện đếm ngược · BR-18
        else E5 · Tài khoản bị khoá hoặc đã xoá mềm
            TS-->>FE: 403 · liên hệ quản trị doanh nghiệp
        else E2 · Mật khẩu đúng nhưng tenant tạm khoá, hết hạn, đã chấm dứt hoặc chưa tới ngày hiệu lực
            Note over TS,MR: BR-85 — quá hạn thì tenant TỰ chuyển EXPIRED ngay lúc này
            TS-->>FE: 403 · nêu ĐÚNG trạng thái doanh nghiệp · MSG-13, 14, 15, 18<br/>phân biệt rõ với lỗi sai mật khẩu · BR-11, FR-13 kịch bản 3
        else Đối chiếu BCrypt thành công, tenant đang hoạt động
            TS->>TDB: Nạp toàn bộ quyền từ các vai trò được gán, hợp nhất tập
            TDB-->>TS: Tập quyền · tối đa 38 mã
            TS->>JW: Sinh mã thông báo
            JW-->>TS: JWT chứa sub và tenant, hạn 8 giờ<br/>KHÔNG chứa danh sách quyền · ADR-15, CH-13
            TS->>TDB: Đặt lại bộ đếm sai, ghi thời điểm đăng nhập gần nhất
            TS->>AU: Ghi nhật ký hành động LOGIN
            TS-->>FE: 200 · mã thông báo, hồ sơ, TẬP QUYỀN, nhận diện doanh nghiệp

            alt E6 · Chưa từng đổi mật khẩu
                FE->>U: Ép chuyển sang SCR-05, không cho vào ứng dụng
            else Bình thường
                FE->>FE: Lưu mã thông báo vào localStorage, nạp tập quyền vào Zustand
                FE->>U: Vào SCR-29 Bảng điều khiển, menu dựng theo tập quyền
            end
        end
    end
```

Sơ đồ này là nền của tám sơ đồ còn lại: sau khi nó chạy xong, mọi yêu cầu sau đều mang mã thông báo và mọi việc xác định tenant đều lấy từ đó. Có **hai lần đọc cơ sở dữ liệu trước khi người dùng gõ mật khẩu** — một lần ở Master DB để biết doanh nghiệp tồn tại và thông số kết nối, một lần ở Tenant DB để lấy logo và màu; lần thứ hai là hệ quả trực tiếp của `CH-15`, vốn chuyển nhận diện doanh nghiệp từ Master DB sang bảng `tenant_settings` trong Tenant DB để **không phải mở một đường ghi từ phạm vi tenant sang Master DB** (`ADR-21`). Tập quyền được trả về trong phản hồi đăng nhập để trình duyệt dựng menu, nhưng nó **không nằm trong mã thông báo** — máy chủ vẫn tra lại ở mỗi yêu cầu, nên tập quyền phía trình duyệt chỉ là bản sao để hiển thị, không phải căn cứ phân quyền.

> **Điểm dễ bị chất vấn:** *"Vì sao đăng nhập được phép đọc mã tenant từ URL trong khi `BR-16` cấm?"* — Vì tại thời điểm đó **chưa có mã thông báo nào tồn tại**, nên không có nguồn nào khác. Đây là ngoại lệ duy nhất, ghi rõ ở `02-specification.md` §2.2.4, và mọi điểm cuối `/api/t/**` còn lại đều bỏ qua mã tenant trên đường dẫn.

---

### 6.2.2. Khởi tạo tenant — tạo cơ sở dữ liệu lúc chạy — `SCR-14` · `FR-02`

```mermaid
sequenceDiagram
    autonumber
    actor SA as System Admin
    participant FE as SPA · SCR-14
    participant PC as ProvisioningService
    participant MR as Master DB
    participant MY as Máy chủ MySQL
    participant FW as Flyway · nhánh tenant
    participant NEW as Tenant DB mới
    participant ML as Dịch vụ thư

    SA->>FE: Nhập thông tin doanh nghiệp, chọn gói dịch vụ
    FE->>PC: POST tạo tenant
    PC->>PC: Kiểm mã tenant — chữ thường, số, gạch ngang, 3 đến 30 ký tự

    alt E1 · Mã tenant đã tồn tại hoặc sai định dạng
        PC-->>FE: 400 MSG-63 · báo lỗi ngay tại ô nhập · 07 EP-03-10
    else Mã hợp lệ
        PC->>MR: Tạo bản ghi tenant, trạng thái CHỜ KHỞI TẠO<br/>sinh tên CSDL và mật khẩu ngẫu nhiên, mã hoá AES-256-GCM
        PC->>MR: Chuyển trạng thái ĐANG KHỞI TẠO
        PC-->>FE: 202 · trả về ngay, chạy bất đồng bộ · NFR-03 dưới 60 giây
        FE->>SA: Hiện tiến trình từng bước

        PC->>MY: CREATE DATABASE tenant_abc
        PC->>MY: Tạo tài khoản CSDL riêng, chỉ có quyền trên đúng CSDL đó

        alt E2 · Lỗi ở bước tạo CSDL hoặc tài khoản
            PC->>MY: Xoá CSDL dở dang
            PC->>MR: Chuyển KHỞI TẠO LỖI, ghi nhật ký nền tảng
            PC-->>FE: Hiện nút chạy lại · SCR-15
        else Tạo CSDL thành công
            PC->>FW: Chạy toàn bộ migration nhánh tenant
            FW->>NEW: Dựng 31 bảng

            alt E3 · Lỗi ở bước nạp dữ liệu khởi tạo
                PC->>MR: Giữ KHỞI TẠO LỖI, GIỮ NGUYÊN CSDL
                Note over PC: Chạy lại sẽ BỎ QUA các bước đã xong<br/>vì trải trên 2 CSDL nên không gói được trong một giao dịch
                PC-->>FE: Hiện nút chạy lại
            else Dựng cấu trúc thành công
                PC->>NEW: Nạp 38 quyền hệ thống · RB-11
                PC->>NEW: Tạo vai trò Quản trị doanh nghiệp, is_system, đủ 38 quyền<br/>cùng 2 vai trò mẫu Quản lý và Nhân viên
                PC->>NEW: Tạo cấp tổ chức mặc định và đơn vị gốc
                PC->>NEW: Tạo tài khoản quản trị đầu tiên, mật khẩu ngẫu nhiên
                PC->>MR: Tạo hợp đồng kỳ đầu theo gói đã chọn
                PC->>MR: Chuyển ĐANG HOẠT ĐỘNG, ghi phiên bản cấu trúc · NFR-35
                PC->>ML: Gửi MAIL-01 kích hoạt, bất đồng bộ<br/>truyền sẵn địa chỉ và ngôn ngữ người nhận

                alt E4 · Gửi thư thất bại
                    Note over PC,ML: KHÔNG coi là lỗi khởi tạo · BR-70<br/>Tenant vẫn ĐANG HOẠT ĐỘNG, chỉ cho gửi lại thư
                    PC->>MR: Ghi nhật ký lỗi gửi thư
                end

                PC->>MR: Ghi nhật ký hệ thống TENANT_CREATE
                PC-->>FE: Hoàn tất · doanh nghiệp đăng nhập được từ ngày hiệu lực · 02 UC-A02 A2
            end
        end
    end
```

Đây là chức năng lõi của đề tài và cũng là chỗ **không thể gói trong một giao dịch cơ sở dữ liệu** — thao tác trải trên Master DB, máy chủ MySQL và một cơ sở dữ liệu vừa mới sinh ra, ba thứ không nằm trong cùng một phạm vi giao dịch. Cách giải là một **máy trạng thái chạy lại được**: mỗi bước ghi lại tiến độ, và nút *chạy lại* bỏ qua những bước đã xong (`02` §3.3). Hai nhánh lỗi được phân biệt có chủ đích — lỗi ở bước tạo cơ sở dữ liệu thì **xoá đi làm lại**, còn lỗi ở bước nạp dữ liệu thì **giữ nguyên cơ sở dữ liệu** để chạy tiếp, vì dựng lại 31 bảng tốn thời gian mà không giải quyết gì. Điểm cuối trả về `202` ngay thay vì chờ, vì `NFR-03` đặt trần 60 giây và việc chạy migration không nên giữ một kết nối HTTP mở suốt thời gian đó.

> **Điểm dễ bị chất vấn:** *"Đây chẳng phải là đường ghi từ nền tảng vào Tenant DB sao — trái với `BR-88`?"* — Đúng, và nó là **một trong bốn ngoại lệ được ghi tường minh** *(khởi tạo `FR-02`, xoá dữ liệu sau 90 ngày `FR-03`, nâng cấp cấu trúc `FR-08`, phục hồi `FR-09` — `BR-88`)*. `BR-88` cấm *nghiệp vụ thường nhật* ghi xuyên vùng; khởi tạo tenant (`FR-02`) và nâng cấp cấu trúc (`FR-08`) là **thao tác vòng đời**, không phải nghiệp vụ. Mọi sự kiện thường nhật đều theo khuôn *tenant tự kéo* — xem §4.3 và `ADR-22`.

---

### 6.2.3. Tenant tự dựng mẫu đơn và xuất bản có phiên bản — `SCR-42` → `SCR-40` · `FR-31`, `FR-32`, `FR-34`, `FR-35`

```mermaid
sequenceDiagram
    autonumber
    actor TA as Tenant Admin
    participant FE as SPA · SCR-42 Trình dựng bố cục
    participant FC as FormController
    participant FS as FormService
    participant QS as QuotaService
    participant TDB as Tenant DB

    Note over TA,FE: Kéo thả 7 kiểu trường, KHÔNG viết mã · FR-31

    TA->>FE: Kéo trường Số ngày nghỉ vào bố cục, đặt kiểu SỐ
    TA->>FE: Khai ràng buộc — bắt buộc, nhỏ nhất 1, lớn nhất 30<br/>và thông báo lỗi tuỳ biến · FR-32
    FE->>FC: PUT lưu bố cục và ràng buộc
    FC->>FS: Lưu nháp
    FS->>TDB: Ghi form_fields và validation_rules
    FS-->>FE: 200 · mẫu đơn vẫn ở trạng thái Nháp, sửa thoải mái

    TA->>FE: Xem trước · SCR-43
    FE->>FC: GET siêu dữ liệu mẫu đơn
    FC-->>FE: Danh sách trường kèm ràng buộc
    FE->>FE: Kết xuất bằng BẢNG TRA kiểu trường → thành phần · TD-36
    Note over FE: Thêm kiểu trường thứ 8 chỉ là thêm MỘT DÒNG vào bảng tra · NFR-51

    TA->>FE: Bấm Xuất bản · SCR-40
    FE->>FC: POST xuất bản mẫu đơn
    FC->>FS: Kiểm tra trước khi xuất bản

    alt Mẫu đơn chưa có trường nào
        FS-->>FE: 422 · phải có ít nhất một trường
    else Chưa gán quy trình
        FS-->>FE: 422 · phải gán quy trình trước · FR-40
    else Có trường bị điều kiện quy trình tham chiếu nhưng đã xoá
        FS-->>FE: 422 · nêu ĐÍCH DANH trường bị thiếu
    else Vượt hạn mức số mẫu đơn của gói
        FS->>QS: Kiểm hạn mức SỐ_MẪU_ĐƠN · 02 §5.7
        QS-->>FE: 429 · BR-36, FR-74
    else Hợp lệ
        alt Mẫu đơn chưa từng xuất bản
            FS->>TDB: Giữ nguyên bản ghi, đặt version 1, trạng thái Đã xuất bản
        else Mẫu đơn đã có phiên bản trước
            FS->>TDB: TẠO BẢN GHI MỚI cùng mã, version cộng 1
            FS->>TDB: Nhân bản toàn bộ trường và ràng buộc sang bản ghi mới
            FS->>TDB: Chuyển bản ghi cũ sang trạng thái Lưu trữ
            Note over FS,TDB: Đơn cũ trỏ thẳng vào BẢN GHI PHIÊN BẢN của nó<br/>nên mở lại vẫn đúng cấu trúc cũ — không cần chụp ảnh dữ liệu
        end
        FS->>TDB: Ghi nhật ký FORM_PUBLISH
        FS-->>FE: 200 · phiên bản mới sẵn sàng cho người dùng chọn ở SCR-51
    end
```

Đây là sơ đồ thứ nhất trong ba sơ đồ về **tenant tự tuỳ biến**, và là lý do đề tài gọi là nền tảng chứ không phải một phần mềm quản lý đơn từ: Tenant Admin dựng mẫu đơn bằng kéo thả, khai ràng buộc bằng biểu mẫu, và **không một dòng mã nào của hệ thống thay đổi**. Cơ chế đánh phiên bản được thiết kế theo hướng *mỗi phiên bản là một bản ghi riêng* — khi xuất bản lần thứ hai, hệ thống **tạo bản ghi mới** rồi nhân bản trường sang đó, thay vì sửa bản cũ. Nhờ vậy `tickets.form_id` của một đơn cũ vẫn trỏ đúng vào cấu trúc mà người dùng đã nhìn thấy lúc gửi, và **không cần cột nào lưu số phiên bản trên bảng đơn** (`FR-35`, `UC-D06`). Bảng tra kiểu trường ở phía trình duyệt là phần hiện thực của `NFR-51`: thêm kiểu trường thứ tám là thêm một dòng, không phải sửa một chuỗi rẽ nhánh.

> **Điểm dễ bị chất vấn:** *"Sửa mẫu đơn thì đơn đang chạy có hỏng không?"* — Không, và có hai cơ chế khác nhau bảo đảm điều đó. Với **mẫu đơn**, bản ghi phiên bản cũ được giữ lại ở trạng thái lưu trữ và đơn cũ vẫn trỏ vào nó. Với **quy trình** thì khác hẳn: quy trình **không đánh phiên bản**, thay vào đó khi gửi đơn hệ thống sinh sẵn toàn bộ bước thực thi thành bản sao riêng của đơn đó — xem §6.2.6.

---

### 6.2.4. Tenant tự khai quy trình, điều kiện áp dụng bước và phân công hai chiều — `SCR-46`, `SCR-47`, `SCR-48` · `FR-37`, `FR-38`, `FR-39`, `FR-42`

```mermaid
sequenceDiagram
    autonumber
    actor TA as Tenant Admin
    participant S46 as SPA · SCR-46 Danh sách bước
    participant S47 as SPA · SCR-47 Chi tiết bước
    participant S48 as SPA · SCR-48 Điều kiện
    participant WC as WorkflowController
    participant WS as WorkflowService
    participant TDB as Tenant DB

    TA->>S46: Thêm bước
    S46->>WC: POST thêm một bước · 07 EP-07-12
    alt Vượt 7 bước
        WC-->>S46: 422 MSG-90 · RB-08 giới hạn cứng 7 bước mỗi đơn<br/>vế lúc thiết kế của BR-51 — vế lúc chạy ở §6.2.6, §6.2.7
    else Hợp lệ
        WC->>TDB: Ghi workflow_steps, step_order nối cuối
    end
    TA->>S46: Kéo thả sắp lại thứ tự
    S46->>WC: PUT danh sách mã bước theo thứ tự mới · 07 EP-07-15
    WC->>TDB: Ghi lại step_order liên tục · BR-38

    TA->>S47: Cấu hình bước 2 — Trưởng phòng duyệt
    Note over S47: CHIỀU 1 — cách xác định NHÓM ỨNG VIÊN · 5 giá trị<br/>theo cây tổ chức · theo cấp bậc · một người cụ thể<br/>theo vai trò · theo bộ phận
    TA->>S47: Chọn chiều 1 — theo cây tổ chức
    Note over S47: CHIỀU 2 — LUẬT CHỌN trong nhóm · 4 giá trị<br/>chia đều · cân tải · hàng đợi chung · giao tay
    TA->>S47: Chọn chiều 2 — cân tải
    TA->>S47: Khai người dự phòng và thời hạn xử lý
    S47->>WC: PUT cấu hình bước · 07 EP-07-13
    WC->>TDB: Ghi approver_type, fallback, thời hạn
    S47->>WC: PUT luật chọn của bước · 07 EP-07-16 · quyền ASSIGNMENT_RULE_EDIT
    WC->>TDB: Ghi assignment_rule_type
    Note over WC,TDB: Luật chọn khai Ở MỨC BƯỚC, qua điểm cuối riêng<br/>KHÔNG có mặc định toàn cục, KHÔNG có mặc định theo đơn vị · BR-86

    TA->>S48: Khai điều kiện áp dụng cho bước 3
    Note over S48: Ba ô có cấu trúc — trường, toán tử, giá trị<br/>nối bằng VÀ hoặc HOẶC. KHÔNG nhập biểu thức tự do
    TA->>S48: so_ngay LỚN_HƠN 5
    S48->>WC: PUT điều kiện
    WC->>TDB: Ghi workflow_step_conditions

    TA->>S46: Bấm Xuất bản quy trình
    S46->>WC: POST xuất bản
    WC->>WS: Kiểm tra tính hợp lệ · FR-42

    alt MỌI bước đều gắn điều kiện
        WS-->>S46: 422 MSG-113 · BR-87 — quy trình phải có ít nhất MỘT bước không điều kiện<br/>nếu không sẽ tồn tại đầu vào khiến đơn không sinh được bước nào và kẹt ngay khi gửi
    else Bước có thể giải ra nhiều người mà chưa chọn luật chọn
        WS-->>S46: 422 MSG-113 · FR-39 kịch bản 2 — hệ thống không tự gán luật nào<br/>kèm danh sách đủ 7 mục kiểm của 02 SCR-46-M1
    else Hợp lệ
        Note over WS: Thiếu người dự phòng KHÔNG chặn xuất bản — BR-46 giao Tenant Admin kèm NOTI-12
        WS->>TDB: Chuyển trạng thái Đã xuất bản
        WS->>TDB: Ghi nhật ký WORKFLOW_CHANGE
        WS-->>S46: 200 · quy trình sẵn sàng gán cho mẫu đơn
        Note over WS: Quy trình KHÔNG đánh phiên bản<br/>Đơn đang chạy không bị ảnh hưởng vì đã có bản sao bước riêng
    end
```

Sơ đồ thứ hai về tuỳ biến, và là chỗ dễ mô tả sai nhất trong toàn bộ đề tài. **Phân công là hai chiều độc lập, không phải một danh sách luật.** Chiều một trả lời *ai là ứng viên* qua 5 giá trị; chiều hai trả lời *chọn ai trong số đó* qua 4 giá trị. Hai chiều nhân với nhau cho 20 tổ hợp, và Tenant Admin chọn tự do từng bước một. Gộp chúng thành một danh sách luật là trộn hai khái niệm khác loại (CH-16). Điều kiện áp dụng bước lưu **có cấu trúc** thành ba cột trường, toán tử, giá trị — không lưu chuỗi biểu thức tự do, nên hệ thống không phải viết bộ phân tích cú pháp và Tenant Admin không cần biết lập trình. Quy tắc `BR-87` được kiểm ngay tại thời điểm xuất bản, không để tới lúc có người gửi đơn mới phát hiện. Phép kiểm ở đây **chỉ nhìn nội bộ quy trình** — đúng các tiêu chí của `FR-42`. Phép kiểm chéo *"điều kiện tham chiếu trường đã bị xoá khỏi mẫu đơn"* **không** nằm ở đây mà ở luồng xuất bản mẫu đơn §6.2.3 (`UC-D06`): đặt ở đây sẽ buộc `e_workflow/` đọc bảng của `d_form/` — trong khi `d_form/` đã tham chiếu `e_workflow/`, tức một vòng.

> **Điểm dễ bị chất vấn:** *"Vì sao không có nhánh song song, không có trình vẽ kéo thả kiểu canvas?"* — Cả hai đã bị loại tường minh: `OS-01` loại nhánh song song, `OS-02` loại trình vẽ canvas. Các bước **nối tiếp nhau theo thứ tự**, rẽ nhánh thể hiện bằng *điều kiện bỏ qua bước* chứ không bằng bảng cạnh nối. `FR-41` chỉ sinh sơ đồ **chế độ xem** từ danh sách bước, và nó ở mức ưu tiên C.

---

### 6.2.5. Tenant tự tạo vai trò từ 38 quyền, và hiệu lực tức thì — `SCR-34` · `FR-22`, `FR-24`, `FR-25`

```mermaid
sequenceDiagram
    autonumber
    actor TA as Tenant Admin
    participant FE as SPA · SCR-34
    participant RC as RoleController
    participant RS as RoleService
    participant CA as Caffeine · cache quyền
    participant TDB as Tenant DB
    actor NV as Nhân viên đang online

    Note over TA,FE: 38 quyền gom theo 9 nhóm, hiện bằng thành phần Transfer<br/>KHÔNG có nút tạo quyền mới — RB-11 chốt danh mục cố định

    TA->>FE: Tạo vai trò Trưởng nhóm, chọn 12 trong 38 quyền
    FE->>RC: POST tạo vai trò
    RC->>RS: Lưu vai trò và tổ hợp quyền

    alt Tên vai trò trùng
        RS-->>FE: 400 MSG-61 · tên vai trò đã tồn tại, lỗi gắn vào ô tên · 07 EP-05-18
    else Cố sửa vai trò hệ thống
        RS-->>FE: 403 · vai trò Quản trị doanh nghiệp bị khoá cứng, is_system
    else Hợp lệ
        RS->>TDB: Ghi roles và role_permissions
        RS->>TDB: Ghi nhật ký ROLE_CHANGE
        RS-->>FE: 201 · vai trò mới
    end

    TA->>FE: Gán vai trò Trưởng nhóm cho nhân viên B · SCR-36, FR-24
    FE->>RC: PUT gán vai trò
    RC->>RS: Cập nhật user_roles
    RS->>TDB: Ghi user_roles
    Note over RS,TDB: Bảng users KHÔNG có cột vai trò<br/>quan hệ nằm ở bảng nối riêng
    RS->>CA: XOÁ TƯỜNG MINH mục đệm quyền của nhân viên B
    Note over RS,CA: Phải gọi xoá ở MỌI thao tác đổi quyền hoặc trạng thái tài khoản<br/>EP-05-19, 27, 30, 31, 32, 34 — quên một chỗ là sinh lỗi rất khó truy · RR-16
    RS-->>FE: 200

    NV->>RC: Yêu cầu tiếp theo bất kỳ, mã thông báo CŨ vẫn còn hạn
    RC->>CA: Tra tập quyền
    CA->>TDB: Đệm rỗng, đọc lại từ cơ sở dữ liệu
    TDB-->>CA: Tập quyền MỚI
    CA-->>RC: Tập quyền mới, có hiệu lực NGAY
    RC-->>NV: Vào được chức năng mới mà KHÔNG phải đăng nhập lại

    TA->>FE: Gỡ vai trò của nhân viên B
    FE->>RC: PUT gỡ vai trò
    RC->>RS: Xoá user_roles
    RS->>CA: Xoá mục đệm
    NV->>RC: Gọi lại đúng chức năng vừa rồi
    RC->>CA: Tra tập quyền
    CA->>TDB: Đọc lại
    alt Đã mất quyền
        RC-->>NV: 403 NGAY LẬP TỨC · SCR-09<br/>KHÔNG phải chờ hết 8 giờ của mã thông báo
    end
```

Sơ đồ thứ ba về tuỳ biến, và là bằng chứng trực tiếp cho quyết định `CH-13`. Tenant tự tạo vai trò với **tổ hợp bất kỳ trong 38 quyền**, nhưng **không tạo được quyền mới** — vì mỗi quyền phải có một điểm kiểm tra tương ứng trong mã nguồn, nên danh mục quyền được gieo sẵn và cố định (`RB-11`). Nửa sau sơ đồ mới là phần quan trọng: nó cho thấy vì sao mã thông báo **không** mang danh sách quyền. Nếu mang, thì gỡ vai trò xong người dùng vẫn thao tác được cho tới khi hết 8 giờ — một cửa sổ rất dễ bị chất vấn. Cách làm hiện tại đọc quyền từ cơ sở dữ liệu ở mỗi yêu cầu, đệm ngắn để giữ `NFR-01`, và **xoá đệm tường minh** ở ba chỗ nên cửa sổ lệch thực tế bằng không (`ADR-19`).

> **Điểm dễ bị chất vấn:** *"Nói tra ở mỗi yêu cầu nhưng lại có cache — có mâu thuẫn không?"* — Không. *Tra ở mỗi yêu cầu* nghĩa là **nguồn chân lý là cơ sở dữ liệu**, không phải mã thông báo. Cache chỉ là lớp đệm có thời hạn 30 đến 60 giây **và có đường xoá chủ động**; ba thao tác đổi quyền đều gọi xoá ngay. Lối lùi đã ghi sẵn: tắt cache bằng một dòng cấu hình, chấp nhận thêm truy vấn, đo lại `NFR-01` (`ADR-19`, `RR-16`).

---

### 6.2.6. Gửi đơn — nơi mọi tuỳ biến của tenant hội tụ — `SCR-52` · `FR-43`, `FR-44`, `FR-45`, `FR-46` · `NFR-02`

```mermaid
sequenceDiagram
    autonumber
    actor NV as Nhân viên
    participant FE as SPA · SCR-52
    participant TC as TicketController
    participant TS as TicketService
    participant QS as QuotaService
    participant WE as WorkflowEngine
    participant AE as AssignmentEngine
    participant TDB as Tenant DB
    participant NS as NotificationService

    NV->>FE: Chọn mẫu đơn ở SCR-51, điền biểu mẫu dựng động
    Note over FE: Trường và ràng buộc lấy từ siêu dữ liệu, KHÔNG viết cứng
    NV->>FE: Bấm Gửi
    FE->>FE: Kiểm ràng buộc phía client — chỉ để phản hồi nhanh
    FE->>TC: POST gửi đơn
    TC->>TS: Xử lý gửi

    TS->>TS: Kiểm LẠI toàn bộ ràng buộc từ validation_rules · NFR-14
    alt E1 · Vi phạm ràng buộc trường
        TS-->>FE: 400 · giữ đơn ở trạng thái Nháp, đánh dấu lỗi TỪNG Ô
    else E3 · Mẫu đơn đã bị thu hồi WITHDRAWN — kể cả nháp tạo từ trước
        TS-->>FE: 409 MSG-34 · yêu cầu chọn lại mẫu đơn · FR-34 kịch bản 3
        Note over TS: Nháp của phiên bản CŨ khi mẫu chỉ ra phiên bản mới SUPERSEDED<br/>vẫn gửi được theo cấu trúc lúc tạo · FR-35
    else Ràng buộc hợp lệ
        TS->>QS: Kiểm hạn mức SỐ_ĐƠN_THÁNG · 02 §5.7
        alt E2 · Vượt hạn mức tháng
            QS-->>FE: 429 · BR-53, FR-74
        else Còn hạn mức
            TS->>TDB: Sinh mã đơn — khoá dòng code_sequences · SELECT FOR UPDATE
            Note over TS,TDB: 02 §5.6 · BR-49 — hai đơn gửi ĐỒNG THỜI không được trùng mã<br/>hết 9.999 số của mẫu trong tháng → 422 MSG-116

            TS->>WE: Sinh danh sách bước thực thi · 02 §5.1
            WE->>TDB: Đọc định nghĩa workflow_steps theo step_order
            WE->>WE: Với từng bước, đánh giá điều kiện áp dụng<br/>ép kiểu theo kiểu trường, nối bằng VÀ hoặc HOẶC
            WE->>TDB: Tạo ticket_steps cho các bước THOẢ điều kiện
            Note over WE,TDB: Đây là BẢN SAO RIÊNG của đơn này<br/>sửa quy trình về sau KHÔNG ảnh hưởng đơn đang chạy

            alt A1 · Không bước nào thoả điều kiện — nhánh PHÒNG THỦ
                TS->>TDB: Giao đơn cho Tenant Admin, ghi CẢNH BÁO CẤU HÌNH — KHÔNG tự duyệt
                TS->>NS: Báo Tenant Admin · NOTI-12
                Note over TS: Không xảy ra được: BR-87 giữ ít nhất một bước không điều kiện<br/>ở MỌI đường sửa quy trình, kể cả sau xuất bản · 07 EP-07-14, EP-07-19
            else A2 · Giải ra HƠN 7 bước · BR-51
                TS->>TDB: Giao đơn cho Tenant Admin, ghi CẢNH BÁO CẤU HÌNH
                TS->>NS: Báo Tenant Admin kiểm lại quy trình · NOTI-12
                Note over TS: KHÔNG chạy tiếp âm thầm · FR-45 kịch bản 3<br/>RB-08 chặn lúc thiết kế, BR-51 chặn lúc chạy
            else Có từ 1 đến 7 bước
                TS->>AE: Giải người xử lý cho bước đầu · 02 §5.2

                Note over AE,TDB: KHỐI TÔ MÀU DƯỚI ĐÂY = BỐN GIAI ĐOẠN THEO ĐÚNG THỨ TỰ · BR-44
                rect rgb(255, 244, 208)
                    AE->>TDB: 1. Giải nhóm ứng viên theo CHIỀU 1 · 5 giá trị
                    AE->>TDB: 2. THAY THẾ người đang uỷ quyền đi vắng · 02 §5.4
                    Note over AE: Thay thế phải chạy TRƯỚC loại trừ<br/>nếu đảo thứ tự, uỷ quyền sẽ KHÔNG BAO GIỜ có hiệu lực
                    AE->>AE: 3. LOẠI TRỪ — người bị khoá, chính người gửi, người đã xử lý đơn này
                    AE->>AE: 4. Còn nhiều hơn một ứng viên thì áp LUẬT CHỌN chiều 2 · 02 §5.3
                end

                alt Luật chia đều
                    AE->>TDB: Khoá dòng workflow_steps, xoay con trỏ · SELECT FOR UPDATE · BR-45
                else Luật cân tải
                    AE->>TDB: Đếm việc tồn đọng, hoà thì ưu tiên người lâu chưa được giao
                else Luật hàng đợi chung
                    AE->>TDB: KHÔNG giao ai — mọi ứng viên tự nhận ở SCR-58
                else Luật giao tay
                    AE->>TDB: KHÔNG tự giao — trả danh sách ứng viên để người có quyền chỉ định
                end

                alt E4 · Nhóm ứng viên rỗng
                    AE->>TDB: Giao người dự phòng của bước
                    Note over AE: Không có người dự phòng thì giao Tenant Admin<br/>và ghi CẢNH BÁO CẤU HÌNH. Đơn VẪN GỬI THÀNH CÔNG, không kẹt
                end

                TS->>TDB: Cập nhật đơn — Chờ xử lý, bước hiện tại, thời điểm gửi, hạn xử lý
                TS->>TDB: Ghi nhật ký phê duyệt hành động SUBMIT
                TS->>NS: Gửi thông báo trong ứng dụng và thư, BẤT ĐỒNG BỘ<br/>truyền sẵn địa chỉ và ngôn ngữ người nhận
                alt E5 · Gửi thông báo thất bại
                    Note over NS: Đơn VẪN GỬI THÀNH CÔNG · BR-70<br/>email_sent giữ false — tác vụ nền gửi lại tối đa 3 lần trong 24 giờ · §8.1
                end
                TS-->>FE: 200 · trả mã đơn và dòng thời gian · SCR-54
            end
        end
    end
```

Đây là sơ đồ trung tâm của toàn hệ thống: nó là nơi **hai thứ tenant vừa tự dựng ở §6.2.3 và §6.2.4 gặp nhau và chạy thật**. Mẫu đơn quyết định người dùng nhập gì; điều kiện quy trình đọc chính dữ liệu vừa nhập để quyết định đơn đi qua những bước nào; phân công hai chiều quyết định ai nhận bước đầu. Sáu trong tám thuật toán lõi của `02-specification.md` §5 chạy trong đúng một lời gọi này. Khối tô vàng là **bốn giai đoạn của `BR-44`**, và thứ tự của chúng không đảo được: nếu loại trừ chạy trước thay thế, một người đang đi vắng và đã uỷ quyền sẽ bị loại khỏi nhóm trước khi kịp thay bằng người được uỷ quyền — kết quả là uỷ quyền không bao giờ có hiệu lực. Quy trình **không đánh phiên bản**, và không cần: vì toàn bộ `ticket_steps` được sinh sẵn thành bản sao riêng của đơn ngay lúc gửi, nên Tenant Admin sửa quy trình ngày mai cũng không làm lệch đơn gửi hôm nay. Nhánh `A2` là vế **lúc chạy** của `BR-51`: `RB-08` đã chặn quy trình quá 7 bước lúc thiết kế, nhưng vẫn cần chặn lúc chạy vì chuyển tiếp (`FR-52`) sinh thêm bước — xem §6.2.7. Toàn bộ lời gọi này chịu chỉ tiêu **`NFR-02`: gửi một đơn trọn vẹn dưới 3 giây**. Nhãn *bốn giai đoạn* đặt **ngoài** khối tô màu để bản in đen trắng vẫn đọc được.

> **Điểm dễ bị chất vấn:** *"Nếu không tìm được ai xử lý thì đơn có kẹt vĩnh viễn không?"* — Không, và đây là điều `E4` xử lý có chủ đích. Nhóm ứng viên rỗng thì giao cho **người dự phòng** khai ở `SCR-47`; không có người dự phòng thì giao **Tenant Admin** kèm một cảnh báo cấu hình. Đơn luôn gửi thành công và luôn có chủ. Rủi ro *đơn kẹt vì không tìm được người xử lý* nằm ở `01-requirements.md` Phụ lục D và đã có lời giải ở cả hai đầu: chặn lúc xuất bản quy trình (`BR-87`, `FR-42`) và đỡ lúc chạy (`UC-F02` E4).

---

### 6.2.7. Xử lý bước — duyệt, từ chối, yêu cầu hiệu chỉnh, chuyển tiếp — `SCR-54` · `FR-50`, `FR-51`, `FR-52`

```mermaid
sequenceDiagram
    autonumber
    actor NX as Người xử lý
    participant FE as SPA · SCR-54
    participant TC as TicketController
    participant TS as TicketService
    participant AE as AssignmentEngine
    participant TDB as Tenant DB
    participant NS as NotificationService

    NX->>FE: Mở chi tiết đơn, thấy dòng thời gian và 8 hành động
    NX->>FE: Chọn một trong bốn hành động vẽ ở đây
    FE->>TC: POST điểm cuối RIÊNG của từng hành động, kèm version đang xem<br/>07 EP-08-16 duyệt · 17 từ chối · 18 yêu cầu hiệu chỉnh · 20 chuyển tiếp
    TC->>TS: Xử lý

    TS->>TDB: Kiểm người gọi CÓ ĐÚNG là người được giao bước hiện tại
    alt E1 · Không phải người được giao
        TS-->>FE: 403 · SCR-09
    else E2 · Đơn đã đổi trạng thái bởi người khác
        TS-->>FE: 409 · yêu cầu tải lại
    else E3 · Hai người xử lý đồng thời
        Note over TS,TDB: Khoá lạc quan trên cột phiên bản của đơn<br/>NGƯỜI TRƯỚC THẮNG, người sau nhận 409
        TS-->>FE: 409 · người khác vừa xử lý xong, tải lại
    else Hợp lệ
        alt Hành động DUYỆT
            TS->>TDB: Đóng bước hiện tại, ghi thời điểm và ý kiến
            TS->>TDB: Ghi nhật ký phê duyệt APPROVE
            TS->>TDB: Tìm bước tiếp theo CHƯA XỬ LÝ

            alt Còn bước chưa xử lý
                TS->>AE: Giải người xử lý bước tiếp theo · lại đủ 4 giai đoạn BR-44
                alt E5 · Không giải được người xử lý
                    AE->>TDB: Người dự phòng, hoặc Tenant Admin kèm cảnh báo — đơn KHÔNG kẹt
                end
                TS->>TDB: Cập nhật bước hiện tại, tính hạn xử lý
                TS->>NS: Thông báo người xử lý mới · NOTI TICKET_ASSIGNED
            else KHÔNG còn bước nào chưa xử lý
                TS->>TDB: Đơn chuyển sang Đã duyệt
                Note over TS,TDB: Điều kiện kết thúc DUY NHẤT là hết bước chưa xử lý<br/>KHÔNG có cờ đánh dấu bước cuối trên định nghĩa quy trình<br/>vì bước cuối của mỗi đơn khác nhau tuỳ dữ liệu người dùng điền
                TS->>NS: Thông báo người gửi · NOTI TICKET_APPROVED
            end

        else Hành động TỪ CHỐI
            alt Thiếu lý do
                TS-->>FE: 400 MSG-58 · lý do bắt buộc 5–2000 ký tự, lỗi gắn vào ô · 07 EP-08-17
            else Có lý do
                TS->>TDB: Đóng bước, đơn chuyển sang Bị từ chối
                TS->>TDB: Đánh dấu TOÀN BỘ bước chưa xử lý là Bỏ qua
                TS->>TDB: Ghi nhật ký REJECT
                TS->>NS: Thông báo người gửi kèm lý do · NOTI TICKET_REJECTED
            end

        else Hành động YÊU CẦU HIỆU CHỈNH
            TS->>TDB: Đếm số lần đã yêu cầu hiệu chỉnh
            alt E4 · Đã đủ 3 lần — đây là lần thứ 4
                Note over FE,TS: SCR-54-M3 đã cảnh báo đỏ trước khi xác nhận<br/>đơn sẽ TỰ ĐỘNG chuyển sang Bị từ chối
                TS->>TDB: Đơn chuyển sang Bị từ chối, lý do vượt số lần hiệu chỉnh cho phép · RB-09, BR-62
                TS->>TDB: Ghi nhật ký REJECT
                TS->>NS: Thông báo người gửi kèm lý do · NOTI TICKET_REJECTED
            else Còn lượt
                TS->>TDB: Đơn chuyển sang Chờ hiệu chỉnh
                Note over TS,TDB: Bước hiện tại GIỮ NGUYÊN, KHÔNG đóng<br/>vì người xử lý vẫn đang giữ việc, chỉ chờ dữ liệu
                TS->>TDB: Mở khoá biểu mẫu cho người gửi sửa ở SCR-55
                TS->>NS: Thông báo kèm nội dung yêu cầu · NOTI TICKET_REVISION
            end

        else Hành động CHUYỂN TIẾP · FR-52
            TS->>TDB: Kiểm người nhận CHƯA từng xử lý đơn này · BR-59<br/>là cấp trên hoặc chức danh cao hơn HOẶC BẰNG · BR-60 · có lý do · BR-61
            TS->>AE: Giai đoạn 2 và 3 của BR-44 cho người nhận · FR-56, 02 UC-F07 E3
            Note over TS,AE: Người nhận đang uỷ quyền đi vắng → giao người được uỷ quyền,<br/>ghi delegated_from_user_id, kiểm lại BR-59 với người thay.<br/>Giai đoạn 1 và 4 KHÔNG chạy — người nhận do người chuyển chỉ định
            TS->>TDB: Chèn ticket_steps mới cho người nhận cuối cùng
            alt A2 · Tổng số bước vượt 7 · BR-51
                TS->>TDB: Giao đơn cho Tenant Admin, ghi CẢNH BÁO CẤU HÌNH
                TS->>NS: Báo Tenant Admin · NOTI-12
                Note over TS: Quy trình hợp lệ 7 bước vẫn có thể thành đơn 8 bước<br/>vì chuyển tiếp sinh thêm bước lúc chạy · 02 §14 SCR-54
            else Trong trần 7 bước
                TS->>TDB: Chuyển bước hiện tại sang bước mới, tính hạn xử lý
                TS->>NS: Thông báo người nhận · NOTI TICKET_ASSIGNED
            end
        end
        TS-->>FE: 200 · dòng thời gian cập nhật
    end
```

Bốn hành động đi qua **bốn điểm cuối riêng** (`07` EP-08-16, EP-08-17, EP-08-18, EP-08-20) và có hệ quả khác hẳn nhau về máy trạng thái (`02` §4.2). **Chuyển tiếp** là hành động duy nhất **sinh thêm bước lúc chạy**, nên nó phải kiểm lại trần 7 bước — nhánh `A2` là vế lúc chạy của `BR-51`, cùng hành vi với §6.2.6. Ghi đè người xử lý (`FR-54`) và uỷ quyền (`FR-56`) không vẽ riêng: ghi đè chỉ đổi người được giao của bước hiện tại, còn uỷ quyền tác động ở **giai đoạn 2** của `BR-44` mỗi khi `AssignmentEngine` chạy — tức ở §6.2.6, nhánh duyệt và nhánh chuyển tiếp ở đây. Chuyển tiếp **không** chạy giai đoạn 1 và 4 — người nhận do người chuyển chỉ định, bị ràng bởi `BR-59`, `BR-60`, `BR-61` — nhưng **vẫn qua giai đoạn 2 (uỷ quyền) và 3 (loại trừ)**: người nhận đang uỷ quyền thì bước giao cho người được uỷ quyền, nhật ký ghi cả hai tên (`01` FR-56, `BR-57`, `02` UC-F07 E3). Điểm đáng chú ý nhất là **yêu cầu hiệu chỉnh không đóng bước hiện tại** — người xử lý vẫn đang giữ việc, chỉ chờ người gửi bổ sung dữ liệu; nếu đóng bước thì khi đơn quay lại sẽ phải phân công lại từ đầu và có thể rơi vào tay người khác. Khoá lạc quan trên cột phiên bản của đơn giải quyết trường hợp hai người cùng được giao một bước bấm nút gần như cùng lúc: người trước thắng, người sau nhận `409` và được yêu cầu tải lại (`UC-F06` E3). Đơn kết thúc **khi không còn bước nào chưa xử lý** — đó là điều kiện duy nhất, và vì thế không tồn tại cờ đánh dấu bước cuối trên định nghĩa quy trình: bước cuối của mỗi đơn thay đổi theo dữ liệu người dùng điền nên không cố định được từ trước.

> **Điểm dễ bị chất vấn:** *"Vì sao không đánh dấu sẵn bước cuối cho gọn?"* — Vì với điều kiện áp dụng bước, bước cuối **không xác định được lúc thiết kế quy trình**. Một đơn nghỉ 3 ngày dừng ở bước trưởng phòng; cùng quy trình đó, đơn nghỉ 10 ngày đi tiếp lên giám đốc. Vì vậy không có cờ bước cuối; `BR-87` kiểm ở đầu vào chứ không ở đầu ra.

---

### 6.2.8. Thanh toán hoá đơn qua cổng và gọi ngược IPN — `SCR-19`, `SCR-20` · `FR-06`

```mermaid
sequenceDiagram
    autonumber
    actor SA as System Admin
    actor TA as Tenant Admin
    participant FE as SPA · SCR-19
    participant PC as PaymentController
    participant PS as PaymentService
    participant MR as Master DB
    participant VN as VNPay sandbox
    participant ML as Dịch vụ thư

    SA->>PC: Lập hoá đơn kỳ hợp đồng · FR-05, SCR-17
    PC->>MR: Sinh số hoá đơn, tính tiền theo giá gói và chu kỳ, trạng thái Chờ thanh toán
    PC->>ML: Gửi MAIL-08 kèm liên kết thanh toán<br/>truyền sẵn địa chỉ và ngôn ngữ Tenant Admin

    TA->>FE: Mở liên kết /pay/:invoiceNo
    Note over FE: Trang thuộc phạm vi nền tảng nhưng phục vụ người tenant<br/>chỉ đọc ĐÚNG MỘT hoá đơn, không đi tiếp vào màn hình quản trị nào
    FE->>PC: POST tạo đường dẫn thanh toán · 07 EP-03-54
    opt Hoá đơn ĐANG XỬ LÝ mà giao dịch gần nhất đã quá thời hạn 15 phút, không có IPN
        PC->>MR: Đóng giao dịch INITIATED cũ thành FAILED trong cùng giao dịch CSDL · 02 UC-A05 E5
    end
    PC->>PS: Dựng yêu cầu
    PS->>PS: Sắp xếp tham số rồi ký HMAC-SHA512<br/>khoá bí mật đọc từ biến môi trường · NFR-15
    PS-->>FE: Đường dẫn cổng thanh toán
    FE->>VN: Chuyển hướng trình duyệt người dùng
    TA->>VN: Hoàn tất thanh toán trên trang của cổng

    par Chiều hiển thị cho người dùng
        VN-->>FE: Chuyển hướng về địa chỉ kết quả
        FE->>PC: GET đối chiếu kết quả hiển thị
        PC-->>FE: SCR-20 · Thành công, Thất bại hoặc Đang đối soát
        Note over FE,PC: Chiều này CHỈ ĐỂ HIỂN THỊ<br/>TUYỆT ĐỐI không dùng làm căn cứ ghi sổ — người dùng sửa được URL
    and Chiều ghi sổ — nguồn chân lý
        VN->>PC: GET IPN · tham số vnp_* trên chuỗi truy vấn — không cần đăng nhập · 07 EP-03-56
        PC->>PS: Xử lý gọi ngược
        PS->>PS: Kiểm chữ ký trên chuỗi tham số

        alt E1 · Chữ ký không hợp lệ
            PS->>MR: Ghi CẢNH BÁO BẢO MẬT vào nhật ký nền tảng
            PS-->>VN: Phản hồi từ chối · KHÔNG cập nhật hoá đơn
        else E3 · Mã giao dịch này đã xử lý rồi
            Note over PS,MR: Chỉ mục DUY NHẤT trên mã giao dịch<br/>kiểm trong CÙNG giao dịch CSDL · BR-10 chịu được gọi lặp
            PS-->>VN: Phản hồi đã ghi nhận · KHÔNG cộng tiền lần hai
        else E2 · Số tiền không khớp hoá đơn
            PS->>MR: Ghi giao dịch trạng thái NGHI VẤN
            PS->>MR: KHÔNG gia hạn tenant, báo System Admin
            PS-->>VN: Phản hồi đã nhận
        else E5 · Giao dịch thất bại hoặc người dùng huỷ
            PS->>MR: Ghi giao dịch thất bại, hoá đơn chuyển THẤT BẠI · 07 §7.9
            PS-->>VN: Phản hồi đã nhận · cho thanh toán lại
        else Hợp lệ
            PS->>MR: Ghi bản ghi giao dịch, hoá đơn chuyển Đã thanh toán
            PS->>MR: Đẩy ngày hết hạn tenant tới end_date của kỳ gắn hoá đơn, lấy MAX với hạn hiện tại · BR-82<br/>hoá đơn chênh lệch nâng gói đổi package_id, hạn KHÔNG đổi · nếu đang hết hạn thì kích hoạt lại
            PS->>MR: Ghi nhật ký hệ thống
            PS->>ML: Gửi thư xác nhận, bất đồng bộ
            PS-->>VN: Phản hồi thành công
        end
    end

    Note over TA,MR: Thông báo trong ứng dụng KHÔNG do nền tảng ghi vào Tenant DB<br/>Phiên đăng nhập kế tiếp của Tenant Admin TỰ KÉO về · BR-88, 02 §5.8

    alt E4 · Cổng không gọi ngược được, hoặc số tiền lệch đã xác minh
        SA->>PC: Đánh dấu đã thu thủ công · SCR-18 · 07 EP-03-30<br/>hoá đơn Chờ thanh toán, Đang xử lý hoặc Thất bại
        PC->>VN: Truy vấn lại trạng thái giao dịch nếu có mã giao dịch
        PC->>MR: Hoá đơn Đã thanh toán, đẩy hạn như nhánh Hợp lệ
    end
```

Đây là tích hợp ngoài phức tạp nhất vì nó có **hai chiều về và chỉ một chiều đáng tin**. Chiều chuyển hướng trình duyệt chỉ để người dùng thấy kết quả — người dùng sửa được địa chỉ trên thanh URL, nên nó **tuyệt đối không được dùng làm căn cứ ghi sổ**; chiều gọi ngược từ máy chủ cổng thanh toán mới là nguồn chân lý, và nó cũng chính là lý do `RB-05` đòi một địa chỉ HTTPS công khai luôn thức (`TD-06`). Tính chịu được gọi lặp là bắt buộc chứ không phải phòng xa: cổng thanh toán có thể gọi nhiều lần cho cùng một giao dịch, nên chỉ mục duy nhất trên mã giao dịch và phép kiểm nằm trong cùng giao dịch cơ sở dữ liệu là cách duy nhất bảo đảm tiền không cộng hai lần (`BR-10`). Chú ý dòng ghi chú cuối: hoá đơn nằm ở Master DB còn thông báo trong ứng dụng nằm ở Tenant DB, và **nền tảng không ghi thẳng sang** — phiên làm việc của tenant tự kéo về ở lần truy cập kế tiếp (`BR-88`, `ADR-22`).

> **Điểm dễ bị chất vấn:** *"Vì sao không dùng message broker để đẩy sự kiện hoá đơn sang tenant?"* — Vì làm vậy là **mở một đường ghi từ phạm vi nền tảng vào Tenant DB**, đúng thứ mà toàn bộ luận điểm cô lập của đề tài dựa vào để không có. Khuôn *tenant tự kéo* dùng lại đúng lối nghĩ đã có ở `BR-85` (tenant hết hạn tự chuyển trạng thái khi có người truy cập), chạy lại nhiều lần không sinh trùng nhờ đối chiếu mã tham chiếu dạng chuỗi, và **không cần thêm một hạ tầng nào**. Đánh đổi đã ghi rõ: thông báo xuất hiện ở lần truy cập kế tiếp chứ không tức thì — bù lại thư `MAIL-08` vẫn gửi ngay (`ADR-22`).

---

### 6.2.9. Hỏi đáp trợ lý ảo với tra cứu có kiểm soát phạm vi — `SCR-64` · `FR-71`, `FR-72`

```mermaid
sequenceDiagram
    autonumber
    actor NV as Nhân viên
    participant FE as SPA · SCR-64
    participant AC as AssistantController
    participant QS as QuotaService
    participant AS as AssistantService
    participant TDB as Tenant DB
    participant VS as Qdrant · bộ sưu tập của ĐÚNG tenant
    participant LLM as Google Gemini
    participant MR as Master DB · tenant_usages

    NV->>FE: Nhập câu hỏi
    FE->>AC: POST câu hỏi
    AC->>QS: Kiểm gói có bật mô-đun trợ lý và còn hạn mức lượt gọi

    alt Gói không bật mô-đun
        QS-->>FE: 403 · SCR-09 biến thể mô-đun ngoài gói · FR-75
    else E3 · Vượt hạn mức lượt gọi
        QS-->>FE: 429 · BR-80, FR-74
    else Hợp lệ
        AC->>AS: Xử lý câu hỏi
        AS->>AS: Lấy danh tính người hỏi TỪ PHIÊN MÁY CHỦ
        Note over AS: TUYỆT ĐỐI không lấy danh tính từ nội dung câu hỏi<br/>câu hỏi là dữ liệu người dùng nhập, không phải nguồn tin cậy

        AS->>TDB: Lưu câu hỏi TRƯỚC khi gọi mô hình · 07 EP-11-18<br/>để MSG-57 hứa câu hỏi vẫn được giữ là đúng
        AS->>TDB: Đọc khoá dịch vụ của tenant từ tenant_settings, giải mã AES-256-GCM
        alt E4 · Dịch vụ mô hình từ chối khoá riêng của tenant
            AS->>TDB: Ghi tenant_audit_logs LLM_KEY_INVALID — Tenant Admin thấy ở SCR-38<br/>và khi bấm thử khoá ở SCR-63
            AS-->>FE: 503 MSG-57 · người hỏi chỉ thấy thông báo chung · NFR-27
            Note over AS: KHÔNG tự rơi về khoá nền tảng, KHÔNG trừ hạn mức
        else Khoá hợp lệ
            AS->>LLM: Gửi câu hỏi kèm khai báo 4 hàm tra cứu được phép gọi

            alt Mô hình yêu cầu tra cứu dữ liệu đơn từ
                LLM-->>AS: Yêu cầu gọi hàm tra cứu
                AS->>TDB: Thực thi hàm, ÁP TOÀN BỘ ràng buộc quyền của NGƯỜI HỎI
                Note over AS,TDB: Hàm xem đơn cấp đơn vị kiểm HAI LỚP<br/>có quyền TICKET_VIEW_DEPT, VÀ thật sự phụ trách đơn vị đó · BR-76
                alt E1 · Hỏi về dữ liệu của người khác
                    TDB-->>AS: Rỗng — hàm chỉ trả trong phạm vi quyền người hỏi
                    AS-->>FE: Trả lời không có quyền xem, KHÔNG lộ dữ liệu
                else Trong phạm vi quyền
                    TDB-->>AS: Kết quả đã lọc
                    AS->>LLM: Trả kết quả cho mô hình
                end
            end

            alt E6 · Kho véc-tơ không phản hồi
                AS-->>FE: 503 MSG-57 · KHÔNG trả lời khi không tra được căn cứ — tránh bịa
            else Câu hỏi về tài liệu tri thức
                AS->>VS: Tạo véc-tơ câu hỏi, tìm trong bộ sưu tập tenant_abc_docs
                Note over AS,VS: Truy vấn KHÔNG BAO GIỜ vượt ra ngoài bộ sưu tập của tenant hiện tại · BR-78
                VS-->>AS: Các đoạn liên quan
                AS->>AS: Lọc tiếp theo phạm vi tài liệu người hỏi được xem · FR-69
                alt E2 · Không tìm thấy căn cứ
                    AS-->>FE: Trả lời KHÔNG TÌM THẤY<br/>không suy đoán, không bịa
                else Có căn cứ
                    AS->>LLM: Gửi các đoạn đã lọc quyền
                end
            end

            alt E5 · Dịch vụ mô hình không phản hồi hoặc hết thời gian chờ
                AS-->>FE: Báo tạm không khả dụng
                Note over AS,QS: KHÔNG trừ hạn mức lượt gọi<br/>và KHÔNG ảnh hưởng nghiệp vụ lõi · NFR-22
            else Có câu trả lời
                LLM-->>AS: Câu trả lời
                AS->>TDB: Lưu câu trả lời
                AS->>MR: Tăng bộ đếm lượt gọi · tenant_usages ở Master · BR-88, 07 §1.9
                AS-->>FE: Câu trả lời kèm TRÍCH DẪN NGUỒN và liên kết tài liệu gốc
                NV->>FE: Đánh giá hữu ích hoặc không · FR-73
            end
        end
    end
```

Mô-đun trợ lý ảo ở **ưu tiên C, giai đoạn 4**, và có thể bị cắt trước nếu tiến độ căng (`RR-14`) — nhưng nếu làm thì nó là chỗ dễ rò dữ liệu nhất trong toàn hệ thống, nên thiết kế phải chặt. Ba hàng rào xếp chồng: danh tính người hỏi **luôn lấy từ phiên máy chủ** chứ không bao giờ từ nội dung câu hỏi, vì câu hỏi là chuỗi do người dùng nhập và có thể chứa đúng thứ người ta muốn hệ thống tin; bốn hàm tra cứu **chỉ đọc** và áp đủ ràng buộc quyền của chính người hỏi, trong đó hàm xem đơn cấp đơn vị kiểm hai lớp — có quyền *và* thật sự phụ trách đơn vị đó; truy vấn véc-tơ **giới hạn trong bộ sưu tập của đúng tenant** rồi còn lọc thêm theo phạm vi tài liệu. Khi không tìm thấy căn cứ, hệ thống trả lời *không tìm thấy* chứ **không suy đoán** — đây là quy tắc nghiệp vụ, không phải lựa chọn kỹ thuật.

> **Điểm dễ bị chất vấn:** *"Làm sao chắc trợ lý không trả dữ liệu của tenant khác?"* — Bằng hai lớp độc lập nhau. Lớp thứ nhất là kiến trúc: phiên làm việc đã ở trong `TenantContext` của một tenant, nên mọi hàm tra cứu chỉ **kết nối được** tới cơ sở dữ liệu của tenant đó, kể cả khi mã có lỗi. Lớp thứ hai là tên bộ sưu tập véc-tơ gắn mã tenant (`BR-78`). Rủi ro *trợ lý ảo trả dữ liệu ngoài phạm vi quyền* được xếp mức **Cao** ở `01-requirements.md` Phụ lục D chính vì lý do này.

## 6.3. Quy ước phản hồi chuẩn

> Envelope dưới đây là hợp đồng chung của mọi điểm cuối, đặc tả đầy đủ ở `07-api-specification.md` §1.3. Mã HTTP ↔ `MSG-*` theo `07` §1.4; phân trang theo `07` §1.5.

### 6.3.1. Bốn dạng phản hồi

```json
{
  "success": true,
  "data": { "id": 42, "code": "NP-202609-0042", "status": "PENDING" },
  "meta": null,
  "error": null
}
```

Thành công, một đối tượng. Trường `meta` để `null` chứ không bỏ đi, để hình dạng phản hồi luôn cố định và bộ chặn phía trình duyệt không phải kiểm tra sự tồn tại của khoá.

```json
{
  "success": true,
  "data": [
    { "id": 42, "code": "NP-202609-0042", "status": "PENDING" },
    { "id": 41, "code": "NP-202609-0041", "status": "APPROVED" }
  ],
  "meta": {
    "page": 0,
    "size": 20,
    "totalElements": 137,
    "totalPages": 7,
    "sort": "createdAt,desc"
  },
  "error": null
}
```

Thành công, danh sách phân trang — dạng của `SCR-53`. Ba tham số `page`, `size`, `sort` đúng quy ước đã chốt ở `07-api-specification.md` §1.5. Phân trang **luôn ở phía máy chủ**, vì `NFR-04` đặt chỉ tiêu tải một trang trong danh sách 1.000 đơn dưới 2 giây. Chỉ tiêu tương ứng cho thao tác **ghi** thông thường — lưu nháp, duyệt bước, sửa cấu hình — là `NFR-07`: dưới 1 giây ở phân vị 95, đo cùng kịch bản tải với `NFR-01` bằng k6 (§9.3).

```json
{
  "success": false,
  "data": null,
  "meta": null,
  "error": {
    "code": "MSG-xx",
    "message": "Doanh nghiệp đã dùng hết 200 đơn của tháng này.",
    "action": "Liên hệ quản trị doanh nghiệp để nâng gói dịch vụ, hoặc chờ sang tháng sau.",
    "fields": []
  }
}
```

Lỗi vi phạm quy tắc nghiệp vụ, trả kèm `422` hoặc `429`. Hai trường `message` và `action` tách rời nhau **có chủ đích**: `NFR-27` đòi **100%** thông báo lỗi nêu đủ *nguyên nhân* và *việc cần làm*, và tách thành hai trường là cách duy nhất kiểm chứng được con số đó bằng máy thay vì bằng mắt.

```json
{
  "success": false,
  "data": null,
  "meta": null,
  "error": {
    "code": "MSG-xx",
    "message": "Đơn có 2 trường chưa hợp lệ.",
    "action": "Sửa các ô được đánh dấu rồi gửi lại.",
    "fields": [
      { "key": "so_ngay",   "message": "Số ngày nghỉ phải từ 1 đến 30." },
      { "key": "ly_do",     "message": "Lý do không được để trống." }
    ]
  }
}
```

Lỗi ràng buộc theo từng trường, trả kèm `400`. Mảng `fields` dùng **khoá trường do tenant tự đặt** ở `SCR-42`, nên phía trình duyệt ánh xạ thẳng sang ô nhập tương ứng mà không cần biết trước tên trường. Nội dung `message` của từng dòng chính là `error_message` mà Tenant Admin đã khai ở `validation_rules` (`FR-32`), nên thông báo lỗi cũng là một thứ **tuỳ biến theo tenant**.

### 6.3.2. Bảy mã lỗi và hành vi tương ứng

| HTTP | Khi nào | `error.fields` | Bộ chặn Axios làm gì |
|---|---|---|---|
| **400** | Sai định dạng, `@Valid` thất bại, vi phạm `validation_rules` | **Có** | Đánh dấu từng ô nhập |
| **401** | Thiếu mã thông báo, sai chữ ký, quá 8 giờ | Rỗng | Xoá `sflow.token`, về `SCR-02` kèm thông báo *phiên đã hết hạn* |
| **403** | Thiếu mã quyền, sai phạm vi, hoặc tenant bị khoá | Rỗng | `SCR-09` đúng biến thể |
| **404** | Không tìm thấy bản ghi hoặc mã tenant | Rỗng | `SCR-09` biến thể không tìm thấy |
| **409** | Khoá lạc quan thất bại, trạng thái đã đổi, hoặc thao tác không áp dụng cho trạng thái hiện tại — mã chung `MSG-34` | Rỗng | Hiện thông báo rồi **tải lại dữ liệu** |
| **422** | Vi phạm quy tắc nghiệp vụ | Rỗng | Hiện `message` và `action`, **giữ nguyên dữ liệu đang nhập** |
| **429** | Vượt hạn mức gói, chống dò mật khẩu chặn tạm, hoặc **vượt giới hạn tần suất** `MSG-17` (`07` §1.8) | Rỗng | `SCR-09` biến thể vượt hạn mức, hoặc đếm ngược 15 phút · `MSG-17` → ở lại màn hiện tại, đếm ngược theo `Retry-After`. **Bộ chặn phân nhánh theo `error.code`, không chỉ theo mã HTTP** |

> **Mã thứ tám — `503`** *(thêm ở `07` §1.4)*: dịch vụ ngoài không phản hồi — vùng dữ liệu tenant, thư, cổng thanh toán, mô hình ngôn ngữ — ở thao tác mà mục đích chính là gọi dịch vụ đó (`MSG-51`, `MSG-52`, `MSG-53`, `MSG-57`). Thao tác đã xong mà chỉ thư lỗi thì **không** trả `503` — vẫn thành công, kèm `mailSent: false` (`BR-70`).

### 6.3.3. Ba quy tắc bắt buộc

1. **Hình dạng phản hồi cố định ở mọi điểm cuối.** Bốn khoá `success`, `data`, `meta`, `error` luôn có mặt. Nhất quán ở **244 điểm cuối** (`07` §2) là điều kiện để bộ chặn Axios chỉ cần một nhánh xử lý.
2. **`error.code` luôn là một mã `MSG-*` có thật** trong `02-specification.md` §15. Không sinh mã tự do — mọi mã thuộc kho thông báo của `02` §15 và đã có bản dịch hai ngôn ngữ (`TD-41`).
3. **Không bao giờ trả vết lỗi kỹ thuật, tên bảng, tên lớp hay câu truy vấn ra ngoài.** Chúng chỉ đi vào nhật ký kỹ thuật kèm mã tenant trong MDC (`NFR-27`, `NFR-53`).

---

# 7. TƯƠNG TÁC VỚI HỆ THỐNG BÊN NGOÀI

Nguyên tắc chung cho cả bốn tích hợp, đến từ `NFR-22` và `TD-42`: **thời hạn chờ ngắn cho mọi lời gọi ra ngoài, và lỗi không lan ngược vào giao dịch nghiệp vụ.** Ở quy mô ba dịch vụ ngoài, `@Async` cộng thời hạn chờ cộng **tác vụ nền gửi lại thư lỗi** (§8.1) là đủ — **không cần thư viện ngắt mạch** (`03` §3.5).

## 7.1. Cổng thanh toán VNPay — `FR-06`

| Hạng mục | Chi tiết |
|---|---|
| **Kiểu tương tác** | **Chuyển hướng cộng gọi ngược.** Không hỏi vòng. Ba chặng: dựng đường dẫn có chữ ký → chuyển hướng trình duyệt → cổng gọi ngược vào máy chủ |
| **Dữ liệu gửi đi** | Số hoá đơn, số tiền, đơn vị tiền tệ, mô tả ngắn, địa chỉ nhận kết quả. **Không gửi bất kỳ dữ liệu nhân sự hay đơn từ nào** — `01-requirements.md` §9.1 |
| **Dữ liệu nhận về** | Mã giao dịch, trạng thái, số tiền thực thu, thời điểm, chữ ký xác thực |
| **Bảo mật** | Chữ ký **HMAC-SHA512** trên chuỗi tham số đã sắp xếp. Khoá bí mật đọc từ biến môi trường, **không bao giờ nằm trong mã nguồn hay lịch sử phiên bản** (`NFR-15`). Điểm cuối gọi ngược không yêu cầu đăng nhập nhưng **chỉ tin chữ ký** |
| **Chịu được gọi lặp** | Bắt buộc, không phải phòng xa — cổng có thể gọi nhiều lần cho cùng một giao dịch. Cách làm: **chỉ mục duy nhất trên mã giao dịch** cộng phép kiểm nằm trong **cùng một giao dịch cơ sở dữ liệu** với thao tác cập nhật (`BR-10`) |
| **Nguồn chân lý** | **Chỉ chiều gọi ngược.** Chiều chuyển hướng về chỉ để hiển thị `SCR-20`; người dùng sửa được địa chỉ trên thanh URL nên nó không được dùng làm căn cứ ghi sổ |
| **Khi lỗi hoặc hết thời gian chờ** | Sai chữ ký → ghi cảnh báo bảo mật, bỏ qua (E1). Lệch số tiền → trạng thái nghi vấn, không gia hạn, báo System Admin (E2). Gọi lặp → xử lý đúng một lần (E3). Không gọi ngược được → đối soát thủ công ở `SCR-18` (E4). Thất bại hoặc huỷ → hoá đơn chuyển **thất bại**, cho thanh toán lại (E5). Bỏ dở ở trang cổng, không có IPN → qua thời hạn giao dịch 15 phút, lần bấm *Thanh toán* kế tiếp đóng giao dịch cũ thành thất bại rồi tạo mới (`07` EP-03-54) |
| **Nếu không xin được sandbox** | `GĐ-04` chấp nhận giảm phạm vi: ghi nhận thanh toán thủ công cộng mã QR chuyển khoản VietQR. **Máy trạng thái hoá đơn ở `02` §4.5 giữ nguyên**, chỉ thay đoạn gọi cổng (`RR-06`) |
| **Khi phát triển cục bộ** | Bắt buộc có đường hầm công khai — ngrok hoặc Cloudflare Tunnel — vì cổng phải gọi ngược vào được máy cá nhân (`TD-06`) |

## 7.2. Dịch vụ thư điện tử — `FR-60`, `FR-16`, `FR-02`

| Hạng mục | Chi tiết |
|---|---|
| **Kiểu tương tác** | Một chiều, đẩy đi. SMTP `:587` STARTTLS, xác thực bằng App Password |
| **Khối lượng** | **9 mẫu `MAIL-01` → `MAIL-09`, mỗi mẫu hai ngôn ngữ — tổng 18 tệp mẫu**, phủ 8 mốc nghiệp vụ (`TD-41`) |
| **Chọn ngôn ngữ** | Theo **người nhận**, không theo người gây ra sự kiện (`BR-69`). Đây là lý do ngôn ngữ phải là thuộc tính của người dùng lưu trong cơ sở dữ liệu, không chỉ là trạng thái trình duyệt |
| **Khi lỗi** | Gửi qua `@Async` có thời hạn chờ. **Thất bại không được làm hỏng nghiệp vụ chính** (`BR-70`) — tenant vẫn khởi tạo xong, đơn vẫn gửi xong, hoá đơn vẫn lập xong. Ghi nhật ký lỗi, `notifications.email_sent` giữ `false`; **tác vụ nền gửi lại thư lỗi** quét các dòng đó trong 24 giờ gần nhất và thử lại tối đa 3 lần qua `MailService.resend` (§8.1, `FR-60` kịch bản 3) |
| **Vì sao mất thư không mất thông tin** | `BR-68` bảo đảm **mọi sự kiện đều có một bản thông báo trong ứng dụng**; thư chỉ là kênh bổ sung, không có sự kiện nào chỉ báo qua thư |
| **Giới hạn đã biết** | Gmail cá nhân khoảng **500 thư/ngày**. Chạm trần thì đổi sang Brevo, 300 thư/ngày miễn phí — **chỉ đổi cấu hình SMTP, không sửa mã**, với điều kiện phần gửi thư nằm sau một giao diện (`RR-05`, `GĐ-03`) |
| **Mức nghiêm trọng** | **Cao** — cao hơn cổng thanh toán. Mất dịch vụ thư là chặn luồng đặt lại mật khẩu (`FR-16`) và luồng kích hoạt tenant (`FR-02`), tức là chặn cả việc **đăng nhập lần đầu** (`01-requirements.md` §9.6) |

## 7.3. Dịch vụ mô hình ngôn ngữ — `FR-70`, `FR-71`, `FR-72` *(Giai đoạn 4)*

| Hạng mục | Chi tiết |
|---|---|
| **Kiểu tương tác** | Một chiều, đồng bộ trong phạm vi một câu hỏi. HTTPS/JSON, gói miễn phí |
| **Dữ liệu gửi đi** | Câu hỏi, **các đoạn tài liệu đã lọc theo quyền người hỏi trước khi gửi**, và khai báo 4 hàm tra cứu được phép gọi. **Không bao giờ gửi cả kho tài liệu** |
| **Quản lý khoá** | Khoá riêng của tenant lưu ở `tenant_settings.llm_api_key_encrypted` **trong Tenant DB**, mã hoá AES-256-GCM; khoá nền tảng chỉ dùng khi tenant **không khai** khoá riêng — khoá riêng bị từ chối thì **không** tự rơi về khoá nền tảng. Sau `CH-15`, khoá này và mật khẩu kết nối cơ sở dữ liệu nằm ở **hai vùng dữ liệu khác nhau** nhưng dùng **chung một khoá giải mã cấp ứng dụng** (`TD-19`, `ADR-21`) |
| **Khi lỗi** | Khoá riêng bị dịch vụ từ chối → người hỏi nhận 503 `MSG-57`; ghi `tenant_audit_logs` `LLM_KEY_INVALID` để Tenant Admin thấy ở `SCR-38` và khi bấm thử khoá ở `SCR-63`; không trừ hạn mức (E4, `NFR-27`). Không phản hồi hoặc hết thời gian chờ → báo tạm không khả dụng và **không trừ hạn mức lượt gọi** (E5) |
| **Cân nhắc dữ liệu cá nhân** | Nội dung rời khỏi hạ tầng của hệ thống → thuộc phạm vi `NFR-44` và `NFR-47`, cần thông báo trước cho người dùng |
| **Nếu hết hạn mức miễn phí** | `FR-70` đã thiết kế sẵn cho tenant tự nhập khoá riêng; `BR-80` chặn theo hạn mức gói. Cùng lắm thì bỏ phân hệ I vì toàn bộ ở ưu tiên **C** (`RR-08`, `RR-14`) |

## 7.4. Kho véc-tơ Qdrant — `FR-68`, `FR-71` *(Giai đoạn 4)*

Chạy như một container cạnh ứng dụng chứ không phải dịch vụ đám mây, nên nó xuất hiện ở C4 Level 2 (§3.1) chứ không ở Level 1. Mỗi tenant một **bộ sưu tập riêng** đặt tên theo mã tenant, khớp thẳng vào cột `knowledge_documents.vector_collection`; truy vấn không bao giờ vượt ra ngoài bộ sưu tập của tenant hiện tại (`BR-78`). **Ngưỡng xét lại đã ghi sẵn:** nếu tổng số đoạn văn bản dưới khoảng 10.000 hoặc bộ nhớ máy ảo căng, chuyển sang lưu véc-tơ nhúng ngay trong MySQL và tính độ tương đồng trong Java — bớt hẳn một container, và câu chuyện cô lập còn chặt hơn vì véc-tơ nằm trong chính cơ sở dữ liệu của tenant. Quyết định này chốt ở đầu Giai đoạn 4, không chốt bây giờ (`ADR-13`). Chọn phương án MySQL thì thêm bảng `knowledge_chunks` vào Tenant DB bằng một migration nhánh `tenant/`; tầng truy vấn véc-tơ nằm sau `VectorStorePort` nên phần còn lại của phân hệ I không đổi dòng nào (`11` §4.8).

## 7.5. Hai dịch vụ vận hành

**Let's Encrypt qua Caddy** — Caddy tự xin và tự gia hạn chứng chỉ TLS. Cần thiết vì `RB-05` đòi một địa chỉ HTTPS công khai cho gọi ngược thanh toán. Nếu thử thách HTTP-01 không chạy được thì dùng DNS-01 qua DuckDNS, hoặc Cloudflare Tunnel vốn cấp sẵn HTTPS (`03` §3.8.4).

**UptimeRobot** — gọi `/actuator/health` mỗi 5 phút. Đây **chính là cách đo `NFR-20`** đã quy định trong tài liệu yêu cầu: *tính tỷ lệ lần gọi thành công trong tháng*; không có nó thì con số 99% là lời khẳng định không kiểm chứng được. Chỉ `/actuator/health` mở công khai — chi tiết bể kết nối chỉ hiện với tài khoản SA; các điểm cuối đo lường khác của Actuator **tắt** vì lộ thông tin nội bộ (`07` EP-01-06, `NFR-27`). RAM theo dõi bằng `docker stats` trên máy ảo. Ping định kỳ còn có tác dụng phụ hữu ích: giữ cho máy ảo miễn phí không bị coi là nhàn rỗi và thu hồi (`RR-03`).

## 7.6. Suy giảm mềm — chỉ tiêu và cách chứng minh

`NFR-22` đặt một chỉ tiêu tuyệt đối: **ba dịch vụ ngoài cùng không phản hồi thì 100% nghiệp vụ lõi vẫn hoàn tất.**

| Dịch vụ chết | Cái gì hỏng | Cái gì **vẫn chạy** |
|---|---|---|
| Thư điện tử | Không nhận được thư báo | Gửi đơn, duyệt đơn, xem đơn, khởi tạo tenant. Thông báo trong ứng dụng vẫn đầy đủ (`BR-68`) |
| Cổng thanh toán | Không thanh toán trực tuyến được | Toàn bộ nghiệp vụ đơn từ. Hoá đơn chờ hoặc thất bại thì thanh toán lại khi cổng sống lại; System Admin đánh dấu đã thu thủ công ở `SCR-18` |
| Mô hình ngôn ngữ | Không hỏi đáp trợ lý được | Toàn bộ nghiệp vụ đơn từ. Hạn mức lượt gọi không bị trừ |
| Kho véc-tơ | Không tra được tài liệu tri thức | Toàn bộ nghiệp vụ đơn từ. Câu hỏi về tài liệu nhận 503 `MSG-57` — **không** trả lời khi không tra được căn cứ, để tránh bịa (`07` EP-11-18) |
| **Cả ba cùng chết** | Ba việc trên | **Gửi đơn, duyệt đơn, hoàn tất đơn — 100%** |

**Cách chứng minh, không phải khẳng định suông:** một ca kiểm thử giả lập cả ba dịch vụ cùng không phản hồi, rồi chạy lại trọn kịch bản gửi – duyệt – hoàn tất một đơn và khẳng định nó kết thúc bình thường (`03` §3.6).

## 7.7. Quản lý bí mật

| Bí mật | Nơi lưu | Cách bảo vệ |
|---|---|---|
| Mật khẩu kết nối cơ sở dữ liệu của từng tenant | `tenants.db_password_encrypted` — **Master DB** | AES-256-GCM, khoá từ biến môi trường |
| Khoá dịch vụ mô hình ngôn ngữ của tenant | `tenant_settings.llm_api_key_encrypted` — **Tenant DB** | AES-256-GCM, **cùng khoá cấp ứng dụng** với dòng trên |
| Khoá ký JWT, khoá bí mật cổng thanh toán, mật khẩu ứng dụng của tài khoản thư, khoá giải mã | Tệp `.env` trên máy ảo, **loại khỏi git** | Quyền tệp hạn chế; ở CI dùng GitHub Secrets |
| Mật khẩu người dùng | Cột băm trong Tenant DB | BCrypt độ mạnh 10, **muối riêng từng mật khẩu**, một chiều (`NFR-16`, `BR-15`) |

> **Lưu ý về chữ *lịch sử* trong `NFR-15`.** Yêu cầu là **0 khoá bí mật xuất hiện trong mã nguồn hoặc trong lịch sử phiên bản**. Một lần lỡ ghi nhận khoá vào kho mã thì xoá ở lần ghi nhận sau **không đủ** — phải viết lại lịch sử và xoay khoá. Đây là lý do `.gitignore` phải có `.env` **trước lần ghi nhận đầu tiên**, không phải sau.

---

# 8. CÁC VẤN ĐỀ XUYÊN SUỐT

## 8.1. Bảng tổng hợp

| Vấn đề | Giải pháp | Công cụ/thư viện | Áp dụng ở tầng |
|---|---|---|---|
| **Xử lý lỗi tập trung** | Một điểm bắt ngoại lệ duy nhất, ánh xạ sang envelope lỗi kèm mã `MSG-*`, `message` và `action`. Một chỗ xử lý là cách duy nhất bảo đảm được con số 100% của `NFR-27` | `@RestControllerAdvice` của Spring | Backend — tầng điều khiển |
| **Nhật ký kỹ thuật** | Mẫu ghi có mã tenant lấy từ MDC. `NFR-53` đòi **100%** dòng nhật ký phát sinh trong phạm vi tenant có mã tenant, và lọc theo mã ra **đúng** tập dòng của tenant đó | Logback + MDC | Backend — nạp ở `TenantFilter`, **xoá trong cùng khối `finally`** với ngữ cảnh |
| **Nhật ký nghiệp vụ** | Hai bảng tách biệt theo đúng nguyên tắc cô lập: một ở Master DB, một ở Tenant DB. **Chỉ ghi thêm** — `NFR-17` đòi **0** chức năng cho phép sửa hoặc xoá, kể cả với tài khoản quản trị cao nhất | Bảng cơ sở dữ liệu, không có điểm cuối sửa/xoá | Backend — tầng nghiệp vụ |
| **Cấu hình theo môi trường** | Tệp `.env` cấp cho container; hồ sơ `dev` và `prod` của Spring. Hồ sơ `dev` bật thêm một bộ chặn **ném lỗi nếu ngữ cảnh tenant khác rỗng** ở đầu yêu cầu | Spring Profiles, Docker Compose | Backend + DevOps |
| **Chèn câu lệnh truy vấn** | Toàn bộ truy vấn nghiệp vụ đi qua JPA với tham số ràng buộc. **Điểm nguy hiểm thật sự là câu tạo cơ sở dữ liệu lúc chạy ở `FR-02`** — tên cơ sở dữ liệu ghép từ mã tenant nên bắt buộc kiểm mã bằng biểu thức `^[a-z0-9-]{3,30}$` **trước khi** ghép chuỗi | Spring Data JPA; phép kiểm tự viết | Backend — repository và dịch vụ khởi tạo |
| **Chèn mã kịch bản** | React tự thoát chuỗi khi kết xuất; **cấm chèn HTML thô**; thêm chính sách bảo mật nội dung ở Caddy. Dữ liệu do tenant nhập — tên phòng ban, nhãn trường, thông báo lỗi tuỳ biến — là **nguồn không tin cậy** và hiển thị ở rất nhiều chỗ | React 18; header cấu hình ở Caddy | Frontend + máy chủ web |
| **Giả mạo yêu cầu liên trang** | **Miễn nhiễm theo thiết kế**, không phải do tắt cẩu thả: mã thông báo gửi bằng header thủ công chứ không bằng cookie, nên trình duyệt **không tự đính kèm** nó vào yêu cầu do trang khác khởi tạo. Vì vậy bộ lọc chống giả mạo của Spring Security được tắt **có căn cứ**. Điểm cuối gọi ngược của cổng thanh toán không dựa vào phiên mà dựa vào **chữ ký** | Spring Security ở chế độ không trạng thái | Backend — cấu hình bảo mật |
| **Giới hạn tần suất** | Hai lớp: tầng nghiệp vụ — sai mật khẩu 5 lần liên tiếp khoá 15 phút (`BR-18`), hạn mức gói trả `429` (`FR-74`); **tầng HTTP — bộ lọc đếm theo địa chỉ IP cho nhóm xác thực và điểm cuối gọi ngược thanh toán**, trả `429` kèm `Retry-After` *(`07` §1.8)* | Bộ lọc tự viết trên Caffeine | Backend — tầng lọc, `common/ratelimit/`, đứng trước `JwtAuthFilter` |
| **Băm mật khẩu** | Một chiều, **muối riêng cho từng mật khẩu**. Độ mạnh 10 chứ không phải 12, vì 12 làm đăng nhập chậm thấy rõ trên máy ảo yếu | `BCryptPasswordEncoder` | Backend — tầng nghiệp vụ |
| **Tải tệp lên** | Bốn lớp: danh sách đuôi cho phép lấy từ `validation_rules`; **dò kiểu nội dung thật** để chống đổi đuôi; trần kích thước; tên tệp sinh lại kèm mã định danh để chặn đi ngang thư mục. Đọc ghi **theo luồng**, không nạp trọn tệp vào bộ nhớ | Apache Tika; kiểm tra tự viết | Backend — tầng nghiệp vụ |
| **Tải tệp xuống** | **Qua điểm cuối API có kiểm quyền**, không phục vụ tĩnh. `FR-57` đòi người của tenant B không mở được tệp của tenant A — phục vụ tĩnh trực tiếp là một lỗ hổng cô lập | Điểm cuối riêng | Backend — tầng điều khiển |
| **Đọc tệp bảng tính do người ngoài cung cấp** | Tệp `.xlsx` là tệp nén. Bắt buộc: tắt giải thực thể ngoài, đặt trần số dòng và trần tỷ lệ giải nén, đọc theo luồng. Và **kiểm hạn mức gói trước khi tạo bất kỳ tài khoản nào** | Apache POI cấu hình an toàn | Backend — mô-đun nhập hàng loạt |
| **Biểu thức chính quy do tenant nhập** | Tenant khai được biểu thức kiểm định dạng ở `SCR-42`. Một mẫu độc có thể treo luồng xử lý. Chặn bằng: giới hạn độ dài mẫu, giới hạn độ dài chuỗi đầu vào, so khớp **có thời hạn và ngắt khi quá hạn** | Kiểm tra tự viết | Backend — bộ kiểm động |
| **Bộ nhớ đệm** | Đúng **hai** thứ được đệm: siêu dữ liệu tenant và tập quyền người dùng. Thời hạn ngắn 30–60 giây **và xoá tường minh** ở **mọi thao tác đổi quyền hoặc đổi trạng thái tài khoản** — sáu điểm cuối: sửa quyền của vai trò, gán vai trò cho một người, gán hàng loạt, khoá và mở khoá, xoá mềm, ẩn danh (`07` §1.2: EP-05-19, 31, 32, 27, 30, 34) | Caffeine, trong tiến trình | Backend — tầng lọc và phân quyền |
| **Tác vụ nền định kỳ** | **Tám việc:** thu hồi bể kết nối mỗi 10 phút · cảnh báo bước quá hạn · chụp số liệu sử dụng · dọn nhật ký quá hạn — **không xoá** bốn loại dòng bằng chứng `DATA_DELETE`, `RESTORE`, `LOG_PURGE`, `SECURITY_ALERT` (`BR-52`) · sao lưu hằng ngày · **chuyển kỳ hợp đồng tới hạn** sang hiệu lực, đổi `tenants.package_id` khi hạ gói (`06` §5.2, `07` §7.3) · **gửi lại thư lỗi** — quét `notifications.email_sent = false` trong 24 giờ, thử lại tối đa 3 lần qua `MailService.resend` (`BR-70`, `FR-60` kịch bản 3) · **lúc khởi động ứng dụng:** chuyển mọi bản ghi `PROVISIONING`, `RUNNING` *(nâng cấp)*, `RUNNING` *(sao lưu, phục hồi)*, `UPLOADED`, `PROCESSING` *(tài liệu)* sang trạng thái lỗi tương ứng với lý do *"gián đoạn do khởi động lại"*, để nút *chạy lại* có sẵn nhận được (`ADR-12`, `NFR-24`). **Cảnh báo bắt buộc:** tác vụ nền chạy ngoài yêu cầu HTTP nên ngữ cảnh tenant rỗng — phải duyệt danh sách tenant và **tự nạp, tự xoá ngữ cảnh cho từng tenant** | `@Scheduled` | Backend — hạ tầng |
| **Tác vụ bất đồng bộ** | Gửi thư, khởi tạo tenant, đánh chỉ mục tài liệu. **Cảnh báo bắt buộc:** luồng của bộ thực thi **không kế thừa** biến cục bộ theo luồng → phải dùng bộ trang trí tác vụ để truyền ngữ cảnh, hoặc nạp lại thủ công | `@Async` + `ThreadPoolTaskExecutor` có giới hạn | Backend — hạ tầng |
| **Đa ngôn ngữ** | **Hai hệ độc lập**: react-i18next phía trình duyệt cho khoảng 202 chuỗi thông báo cộng nhãn giao diện; nguồn thông điệp phía máy chủ cộng 18 tệp mẫu thư. `NFR-25` đòi song ngữ **100%** chuỗi hiển thị — kiểm bằng cách so hai bộ tệp ngôn ngữ có cùng tập khoá. Trình duyệt gửi `Accept-Language` theo mỗi yêu cầu, và **ngôn ngữ không nằm trong mã thông báo** — nhờ vậy đổi ngôn ngữ **không phải đăng nhập lại** và hoàn tất dưới 2 giây (`NFR-26`). Ngôn ngữ lưu **trên hồ sơ người dùng** vì `BR-69`; bên gửi thư truyền ngôn ngữ người nhận vào `g_notify/` | react-i18next; `MessageSource` + Thymeleaf | Frontend + Backend |
| **Suy giảm mềm** | Thời hạn chờ ngắn cho mọi lời gọi ra ngoài; lỗi **không lan ngược** vào giao dịch nghiệp vụ. Ở quy mô ba tích hợp, không cần thư viện ngắt mạch | `@Async` + thời hạn chờ + tác vụ nền gửi lại thư | Backend — tầng tích hợp |
| **Đo lường sức khoẻ** | Điểm kiểm tra sức khoẻ công khai, chi tiết bể kết nối chỉ hiện với tài khoản SA; các điểm cuối đo lường khác của Actuator **tắt** (`07` EP-01-06). Thêm một chỉ báo tự viết **liệt kê các bể kết nối tenant đang mở** — vừa là công cụ vận hành vừa là màn trình diễn kiến trúc trực quan (`NFR-13`, chi tiết §4.7) | Spring Boot Actuator | Backend — hạ tầng `infra/health/` |
| **Thao tác phá huỷ ở phạm vi nền tảng** | `NFR-36`: **xoá dữ liệu tenant** và **phục hồi đè** từ bản sao lưu đều qua **xác nhận hai bước** — bước hai buộc gõ lại mã tenant — và **100% để lại bản ghi nhật ký nền tảng**. Máy chủ kiểm lại mã xác nhận, không tin trình duyệt | Kiểm tra tự viết; bảng nhật ký nền tảng | Backend — `a_platform/` |
| **Kiểm quyền theo dữ liệu ở tầng báo cáo** | Báo cáo cần dữ liệu từ khắp nơi nên là chỗ **dễ vi phạm ranh giới nhất**. Hai lớp: mọi truy vấn chạy **trong vùng dữ liệu của tenant hiện tại** (`BR-73`); người có quyền xem cấp đơn vị chỉ thấy đơn vị **mình thật sự phụ trách** (`BR-58`, `BR-76`). Lấy số liệu qua dịch vụ công khai của module khác, không truy vấn thẳng bảng (§4.6) | Dịch vụ công khai của `f_ticket/`, `a_platform/` | Backend — `h_report/` |

Căn cứ đầy đủ cho từng dòng: `NFR-13`, `NFR-14`, `NFR-15`, `NFR-16`, `NFR-17`, `NFR-19`, `NFR-22`, `NFR-25`, `NFR-26`, `NFR-27`, `NFR-36`, `NFR-53`, `BR-58`, `BR-73`, `BR-76`, `BR-15`, `BR-18`, `BR-68`, `BR-69`, `BR-70`, `FR-02`, `FR-32`, `FR-57`, `FR-74`, `FR-80`, `ADR-12`, `ADR-16`, `ADR-19`, `ADR-23`, `RR-01`, `RR-11`, `RR-15`, `RR-16`, `TD-23`, `TD-42`.

## 8.2. Ba chỗ ngữ cảnh tenant có thể rò — `RR-01`

Đây là **rủi ro số một của toàn kiến trúc**, và là rủi ro duy nhất trong danh sách có thể **không bao giờ lộ ra khi kiểm thử thủ công** — nó chỉ hiện dưới tải đồng thời, khi máy chủ dùng lại luồng.

| Chỗ rò | Vì sao rò | Cách chặn |
|---|---|---|
| **Luồng xử lý HTTP** | Máy chủ dùng lại luồng cho yêu cầu kế tiếp. Quên xoá thì yêu cầu sau đọc cơ sở dữ liệu của tenant trước | Khối `finally` trong `TenantFilter`, xoá **cả** ngữ cảnh **và** MDC. Ở hồ sơ `dev`, một bộ chặn **ném lỗi** nếu ngữ cảnh khác rỗng ở đầu yêu cầu |
| **Luồng bất đồng bộ** | Luồng của bộ thực thi **không kế thừa** biến cục bộ theo luồng từ luồng gọi. Tác vụ gửi thư sẽ không biết mình đang ở tenant nào | Bộ trang trí tác vụ truyền ngữ cảnh sang luồng con, và luồng con cũng phải tự xoá khi xong |
| **Luồng định thời** | Tác vụ định kỳ chạy hoàn toàn ngoài yêu cầu HTTP nên ngữ cảnh **rỗng** | Duyệt danh sách tenant, **tự nạp và tự xoá ngữ cảnh cho từng tenant** trong vòng lặp |

**Bộ kiểm thử bắt buộc**, quy mô đã được `NFR-12` quy định sẵn — **≥ 10 ca, đạt 100%**, ít nhất một ca cho mỗi nhóm thực thể nghiệp vụ. Ba ca không được thiếu: đăng nhập tenant A rồi tenant B **trên cùng một luồng** và khẳng định không rò dữ liệu; khẳng định ngữ cảnh **rỗng ở đầu mỗi yêu cầu**; gọi API của tenant B bằng mã thông báo của tenant A và khẳng định nhận **`404`** — không phân biệt với *không tồn tại*, để không lộ định danh (`07` §1.4). Bộ kiểm thử này phải viết **ngay khi `TenantFilter` ra đời**, không để tới cuối (`03` §5.1).

## 8.3. Bốn vòng đời dữ liệu — đừng gộp

Ba loại nhật ký có ba thời hạn khác nhau, và **bản thân vùng dữ liệu của tenant** có vòng đời thứ tư. **Gộp chúng lại là vi phạm một trong bốn yêu cầu.**

| Loại | Thời hạn | Nơi lưu | Căn cứ |
|---|---|---|---|
| **Nhật ký phê duyệt** | **Vĩnh viễn** trong vòng đời tenant — không bao giờ dọn | Bảng trong Tenant DB | `NFR-38`, `BR-52` |
| **Nhật ký đăng nhập và hệ thống** | **≥ 12 tháng**, dọn xong **để lại bản ghi tổng hợp**; bốn loại dòng bằng chứng giữ **vĩnh viễn** (`BR-52`) | Hai bảng nhật ký nghiệp vụ | `NFR-42`, CH-11 |
| **Nhật ký kỹ thuật** | **7 ngày** trên đĩa, xoay theo kích thước, trần khoảng 500 MB | Tệp trên đĩa máy ảo | Vận hành, `RR-17` |
| **Vùng dữ liệu của tenant đã chấm dứt** | Giữ **≥ 90 ngày** kể từ ngày chấm dứt; trong khoảng này mọi yêu cầu xoá bị từ chối kèm ngày sớm nhất được phép. Hết hạn mới xoá được, qua xác nhận hai bước (`NFR-36`) | Cả cơ sở dữ liệu tenant, xoá bằng `ProvisioningService.dropDataArea` | `NFR-39`, `FR-03` |

Lý do phải tách: đĩa máy ảo miễn phí là hữu hạn, nhật ký không kiểm soát sẽ làm đầy đĩa và kéo sập cơ sở dữ liệu (`RR-17`); trong khi nhật ký phê duyệt là **bằng chứng đối chứng** và có yêu cầu pháp lý đi kèm nên không được đụng tới, kể cả khi ẩn danh dữ liệu cá nhân của một nhân viên (`FR-79`, `NFR-46`). Hệ quả lên thiết kế cơ sở dữ liệu: nhánh khoá ngoại tới bảng nhật ký **không được** đặt xoá theo tầng — ẩn danh là cập nhật tại chỗ, không phải xoá (`TD-30`).

---

# 9. KIẾN TRÚC TRIỂN KHAI

## 9.1. Ba môi trường

| | **dev** | **preview** *(tuỳ chọn)* | **production** |
|---|---|---|---|
| **Nơi chạy** | Máy cá nhân của từng thành viên | Nền tảng miễn phí — Phương án C ở `03` Phụ lục A | Một máy ảo always-on |
| **Frontend** | Máy chủ phát triển Vite `:5173`, chuyển tiếp `/api` sang `:8080` — **chỗ duy nhất trong cả dự án cần cấu hình CORS** | Bản dựng tĩnh | Bản dựng tĩnh do Caddy phục vụ, cùng origin |
| **Cơ sở dữ liệu** | MySQL trong container, có thể đổi cổng | Dịch vụ MySQL quản lý | MySQL container trên cùng máy ảo |
| **Khởi tạo tenant `FR-02`** | **Chạy được** | **Không chạy được** — tài khoản ứng dụng không có quyền tạo cơ sở dữ liệu | **Chạy được** |
| **Tệp tải lên** | Thư mục cục bộ | **Không bền** — mất sau mỗi lần triển khai lại | Docker named volume, bền |
| **Gọi ngược thanh toán** | **Bắt buộc có đường hầm công khai** — ngrok hoặc Cloudflare Tunnel (`TD-06`) | Không | Địa chỉ HTTPS công khai thật |
| **Bộ định thời** | Chạy | **Không chạy** — nền tảng ngủ sau khoảng 15 phút | Chạy |
| **Kiểm thử tích hợp** | Testcontainers với MySQL thật, **không dùng H2** | — | — |
| **Bẫy lập trình** | Hồ sơ `dev` bật bộ chặn **ném lỗi nếu ngữ cảnh tenant khác rỗng** ở đầu yêu cầu (`RR-01`) | — | Tắt |
| **Dữ liệu** | **3 tenant mẫu** kèm 4 quy trình mẫu — `NFR-52`: ứng dụng tự nạp lúc khởi động ở hồ sơ `dev` khi chưa có tenant nào, nên sẵn sàng trong cùng lệnh khởi động của `NFR-37` | 1 tenant dựng sẵn | Dữ liệu thật |

> **Nói rõ về `preview`:** `ADR-18` ghi nhóm **không có môi trường staging tách biệt** — với 2 người và một máy ảo, dựng thêm một môi trường đầy đủ là chi phí vận hành không đổi lấy được gì. Môi trường `preview` mô tả ở đây là **tuỳ chọn**, chỉ dùng để xem nhanh một nhánh tính năng giao diện, và **thiếu bốn thứ** nên không thể dùng để nghiệm thu: không tạo được tenant, không giữ được tệp, không nhận được gọi ngược thanh toán, không chạy bộ định thời. Mọi việc kiểm chứng `FR-02`, `FR-06`, `FR-57`, `FR-61` đều phải làm ở `production` hoặc `dev`.

## 9.2. Sơ đồ triển khai production

```mermaid
flowchart TB
    U(["Người dùng<br/>Chrome · Edge · Firefox<br/>hai phiên bản gần nhất"])
    VNP["VNPay sandbox"]
    UR["UptimeRobot"]
    SMTP["Gmail SMTP"]
    LLM["Google Gemini"]
    BK["Kho sao lưu ngoài<br/>Backblaze B2 hoặc Google Drive"]

    subgraph CLOUD["MÁY ẢO ALWAYS-FREE — Oracle Cloud Ampere A1 · ARM64 · Linux"]
        direction TB

        subgraph DC["Docker Compose v2 — một lệnh khởi động · NFR-37"]
            direction TB
            C1["<b>caddy</b> :443 :80<br/>TLS tự động Let's Encrypt<br/>ảnh sflow-web · phục vụ / tĩnh<br/>chuyển tiếp /api"]
            C2["<b>app</b> :8080<br/>Spring Boot 3 · JVM 17<br/>MaxRAMPercentage 50<br/>ảnh sflow-app kèm mysql-client cho FR-09<br/>và rclone đẩy bản sao ra kho ngoài"]
            C3[("<b>mysql</b> :3306<br/>MySQL 8.4 LTS")]
            C4[("<b>qdrant</b><br/>Giai đoạn 4")]
            C1 --> C2
            C2 --> C3
            C2 --> C4
        end

        subgraph VOLS["Docker named volume — dữ liệu bền qua mọi lần triển khai lại"]
            direction LR
            V1[/"mysql-data"/]
            V2[/"app-uploads"/]
            V3[/"caddy-data"/]
            V4[/"qdrant-data"/]
        end

        C3 -.-> V1
        C2 -.-> V2
        C1 -.-> V3
        C4 -.-> V4

        CRON["Bộ định thời TRONG ứng dụng · CH-12<br/>thu hồi bể kết nối · cảnh báo quá hạn<br/>chụp số liệu · dọn nhật ký · sao lưu<br/>chuyển kỳ hợp đồng · gửi lại thư lỗi<br/>lúc khởi động: đánh dấu việc nền dở dang"]
        C2 -.-> CRON
    end

    U -->|"HTTPS 443"| C1
    VNP -->|"HTTPS GET · IPN"| C1
    UR -->|"HTTPS · health mỗi 5 phút"| C1
    C2 -->|"SMTP 587"| SMTP
    C2 -->|"HTTPS"| LLM
    C2 -->|"HTTPS · mysqldump theo tenant<br/>1 lần/ngày, giữ 7 bản"| BK

    subgraph CD["CHUỖI TRIỂN KHAI — không thuộc đường chạy"]
        direction LR
        G1["GitHub · nhánh main"] --> G2["Actions: biên dịch<br/>test đơn · Testcontainers<br/>quét phụ thuộc · dựng 2 ảnh linux/arm64"] --> G3["GHCR<br/>kho ảnh"]
    end
    G3 -.->|"SSH · docker compose pull và up -d"| DC

    style C2 fill:#1168bd,color:#fff
    style C1 fill:#1168bd,color:#fff
    style C3 fill:#2b6cb0,color:#fff
    style C4 fill:#2b6cb0,color:#fff
    style VOLS fill:#f5e6c8,stroke:#7a5c2e
    style CD fill:#eee,stroke-dasharray: 5 5
```

Toàn bộ hệ thống nằm trên **một máy ảo, khởi động bằng một lệnh** — đúng `NFR-37`, vốn đòi đăng nhập được trong dưới 5 phút trên một máy sạch. Bốn volume vẽ tách riêng vì chúng là **thứ duy nhất sống sót qua `docker compose down`**; mất `app-uploads` là mất toàn bộ tệp đính kèm, và `RR-07` yêu cầu kiểm chứng điều này bằng một lần hạ rồi dựng lại có chủ đích ở Giai đoạn 2. Bộ định thời vẽ nằm **trong** container ứng dụng chứ không phải một dịch vụ riêng: `CH-12` đã chốt là bộ định thời chạy trong ứng dụng, và chính điều đó biến *máy chủ không ngủ đông* từ một giả định thành một **điều kiện bắt buộc** khi chọn nơi triển khai (`TD-07`, `GĐ-02`). Chuỗi triển khai vẽ nét đứt vì nó không nằm trên đường chạy của người dùng. Một lưu ý dễ quên khi đóng gói: ảnh chạy **phải cài thêm công cụ dòng lệnh của MySQL** vì `FR-09` cần nó để sao lưu theo tenant — ảnh Java trần không có sẵn (`TD-22`) — cùng `rclone` để đẩy bản sao ra kho ngoài (`06` §10.4).

## 9.3. Chuỗi tích hợp và triển khai

| Giai đoạn | Việc | Căn cứ |
|---|---|---|
| Mỗi pull request | Biên dịch · kiểm thử đơn nhắm 8 thuật toán lõi · kiểm thử tích hợp bằng Testcontainers với MySQL thật · **quét phụ thuộc** | `NFR-19`, `03` §3.6 |
| Nhập vào `main` | Dựng **hai** ảnh Docker nhiều tầng — `sflow-app` từ backend, `sflow-web` gồm bản dựng React và Caddy — **cho `linux/arm64`** — máy ảo đích là Ampere A1, dựng trên máy x86 rồi đẩy lên sẽ gặp lỗi *exec format error* — đẩy lên kho ảnh của GitHub. Sinh lại tài liệu API bằng springdoc để Swagger UI luôn khớp mã, có khai lược đồ bảo mật `bearerAuth` | `03` §3.2, §3.7, §3.8.2 |
| Triển khai | Kết nối máy ảo, kéo ảnh mới, dựng lại — đọc hiểu được trong khoảng 20 dòng cấu hình | `RB-03` |
| **Trước mỗi thẻ phiên bản** | Chạy **Playwright** 6–8 hành trình lõi trên Chrome, Edge, Firefox và bề rộng 360 px, ghi video làm tư liệu bảo vệ. **Không chạy mỗi pull request** vì chậm | `NFR-30`, `NFR-32`, `03` §3.6 |
| **Trước nghiệm thu Giai đoạn 3** | Chạy **k6** lấy số liệu thật cho `NFR-01`, `NFR-04`, `NFR-07`; chạy **OWASP ZAP** quét lỗ hổng — `NFR-19` đòi **0** lỗ hổng mức Cao hoặc Nghiêm trọng | `NFR-01`, `NFR-04`, `NFR-07`, `NFR-19`, `03` §3.6 |
| Gắn thẻ phiên bản | Mỗi giai đoạn của `01-requirements.md` Phụ lục C.2 một thẻ, để quay lại đúng bản trình diễn của từng mốc | Phụ lục C.2 |

Tệp cấu hình của chuỗi này — `.github/workflows/ci.yml`, `cd.yml` — cùng `Caddyfile`, `docker-compose.yml` nằm ở thư mục gốc kho mã, ngoài hai cây backend và frontend (`11` §3, §8).

**Điều phối dừng ở Docker Compose.** Một máy chủ, hai người vận hành, không có yêu cầu mở rộng ngang nào — nên Kubernetes bị loại có căn cứ chứ không phải vì ngại (`03` §3.7, `NFR-08`).

## 9.4. Giới hạn đã cam kết — nói rõ thay vì giấu

Một máy ảo là **điểm hỏng duy nhất**, không có dự phòng nóng. Nhưng tài liệu yêu cầu **có** chỉ tiêu định lượng, và chỉ tiêu đó đạt được:

| Chỉ tiêu | Con số | Đạt bằng cách nào |
|---|---|---|
| `NFR-20` Khả dụng | **≥ 99% trong giờ hành chính** 08:00–18:00 ngày làm việc — tức gián đoạn tối đa **khoảng 2 giờ 12 phút mỗi tháng** | Giám sát 5 phút một lần để biết ngay khi chết — và đây cũng đúng là cách đo mà `NFR-20` quy định |
| `NFR-21` RPO | **≤ 24 giờ** | Sao lưu tự động hằng ngày, giữ 7 bản (`NFR-41`) → đạt theo định nghĩa |
| `NFR-21` RTO | **≤ 4 giờ** | **Quy trình phục hồi đã diễn tập và bấm giờ**, ít nhất một lần trước ngày bảo vệ. Một quy trình chưa từng chạy thử không phải là một quy trình |
| `NFR-40` Phục hồi khớp | **100%** số bản ghi | Kiểm luôn trong cùng buổi diễn tập: xoá một tenant thử nghiệm, phục hồi từ bản sao gần nhất, đối chiếu số bản ghi |
| `NFR-23` Khởi động lại không mất đơn | **0** đơn mất trạng thái | Kiến trúc **không giữ trạng thái đơn trong bộ nhớ**: bước hiện tại và người xử lý nằm ở `tickets` và `ticket_steps` trong Tenant DB, thứ duy nhất trong bộ nhớ là bộ đệm tra cứu — mất đi chỉ tốn một lần đọc lại. Kiểm theo đúng cách đo của `NFR-23`: gửi 20 đơn ở các bước khác nhau, khởi động lại, đối chiếu trước–sau |

**Ba biện pháp trên là bắt buộc, không phải tuỳ chọn** — chính chúng làm con số 99% đạt được (`ADR-24`).

**Hai điều không cam kết, và phải nói thẳng với Hội đồng:** khả dụng ngoài giờ hành chính, và dự phòng nóng. Một sự cố phần cứng kéo dài sẽ vượt thời gian phục hồi mục tiêu. Chi phí cho dự phòng nóng là **tiền mặt hằng tháng**, mà `RB-03` quy định ngân sách hạ tầng **bằng 0** — không phải "rẻ", mà bằng 0.

---

**Lịch sử phiên bản:** v1.0 — 07/10/2026 — Phiên bản chốt.

*Hết tài liệu ARC-MTA-01 v1.0.*
