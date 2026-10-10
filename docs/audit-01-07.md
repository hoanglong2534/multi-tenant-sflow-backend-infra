# BÁO CÁO RÀ SOÁT CHÉO

## OneFlow — Đối chiếu chéo bảy tài liệu `01` → `07` theo chín lượt, trước khi lập kế hoạch triển khai

| | |
|---|---|
| **Mã tài liệu** | AUD-MTA-02 |
| **Phiên bản** | 1.2 |
| **Ngày lập** | 29/09/2026 · v1.1 ngày 30/09/2026 · **v1.2 ngày 06/10/2026** — ghi kết quả sửa |
| **Trạng thái** | **v1.2: cả 57 phát hiện đã sửa** ở bảy tài liệu ngày 06/10/2026 theo câu trả lời §9.1 — kết quả ở §14. *(v1.1:)* Bản thảo — **đã phủ đủ chín lượt của đề bài** *(bảng tổng từng lượt ở Phụ lục A → F; phần còn chưa đọc bằng mắt ghi thật ở §12.1)* · chờ người dùng xác nhận **13 câu** ở §9.1 |
| **Tài liệu được rà soát** | `01-requirements.md` **v1.5** · `02-specification.md` **v2.7** · `03-tech-stack.md` **v2.4** · `04-architecture.md` **v1.3** · `05-module-structure.md` **v1.3** · `06-database-design.md` **v1.4** · `07-api-specification.md` **v1.0** — cả bảy `Approved` |
| **Phạm vi** | Chín lượt đối chiếu độc lập. **Chỉ ghi nhận và đề xuất — không sửa tài liệu nào trong bảy tài liệu trên.** Mã băm SHA-1 của bảy tệp lúc bắt đầu và lúc kết thúc trùng nhau (§12) |
| **Báo cáo trước** | `audit-04-05.md` (AUD-MTA-01, 19/09/2026) — 26 phát hiện `PH-*`, đã xử lý ở phiên 23/09/2026 trừ các mục giao diện chờ Figma |

> **Quy ước của báo cáo này.** Mỗi phát hiện có mã `AU-xx` **không tái sử dụng**, một mức độ, và đủ năm phần: **(a)** vị trí, **(b)** trích dẫn nguyên văn ở từng tệp, **(c)** phân tích lệch ở đâu, **(d)** tệp nên sửa theo chiều ưu tiên *(số nhỏ là nguồn chân lý)*, **(e)** nội dung sửa cụ thể. Bảng tóm tắt ở §2, năm phần đầy đủ ở §2.1. Cột **Trạng thái** để trống sẵn cho phiên sửa ghi *Đã sửa*.
>
> Mọi con số đếm bằng máy trên Markdown thô — bộ lệnh ở §12. Số dòng `Lxxx` là số dòng trong tệp **tại thời điểm rà**; sửa tài liệu xong thì số dòng sẽ trôi, dựa vào trích dẫn để tìm lại.

**Bốn mức độ** *(theo đề bài)*:

| Mức | Nghĩa |
|---|---|
| **CHẶN** | Code ra sẽ sai hoặc không chạy được: FR hoặc kịch bản nghiệm thu không có đường hiện thực, cột bắt buộc không có đầu vào, vai trò lệch quyền, mã chết |
| **CAO** | Gây phải sửa lại nhiều khi code: hai tài liệu quy định hai hành vi khác nhau cho cùng một thứ, kiểu dữ liệu lệch, quy tắc không được thực thi ở máy chủ |
| **TRUNG BÌNH** | Gây nhầm lẫn: tên gọi lệch, thiếu mã lỗi, thiếu một mắt xích mô tả |
| **THẤP** | Trình bày, số liệu cũ, phiên bản, chính tả thuật ngữ |

### Chỗ đề bài khác thực tế — đã xử lý như sau

| Đề bài ghi | Thực tế trong repo | Cách xử lý |
|---|---|---|
| 7 tài liệu *Draft/Reviewed*, *chưa đối chiếu chéo* | Cả 7 đã `Approved`; đã có `check02.py` *(3 phép)*, `check07.py` *(10 phép)* và `audit-04-05.md` | §0 ghi đúng trạng thái. Hai bộ kiểm cũ chạy lại làm mốc — **đều 0 lệch** — nhưng báo cáo này rà **độc lập** và rà thêm những gì hai bộ kiểm không đo: nghĩa của thông điệp, máy trạng thái, luồng xử lý |
| `docs/07-api-spec.md` và `docs/openapi.yaml` | Tệp thật là `07-api-specification.md`. Không có `openapi.yaml`: `07` §1.13 ghi OpenAPI **sinh từ mã nguồn** | Dùng tên tệp thật; thiếu `openapi.yaml` **không** tính là phát hiện |
| — | Nhiều chỗ trông như lệch nhưng **đã chốt là cố ý** | Không tính lỗi. Danh sách đã xét ở §9.2 |
| — | 12 việc giao diện chờ Figma là chỗ lệch **đã biết** | Liệt kê ở §2.2 với mã `K-xx`, **không** tính vào bảng điểm |

### Kết quả nhanh

> **v1.2 — 06/10/2026: cả 57 phát hiện đã sửa** ở `01` v1.6 · `02` v2.8 · `03` v2.5 · `04` v1.4 · `05` v1.4 · `06` v1.5 · `07` v1.1 — xem §14. Phần dưới giữ nguyên nội dung lúc rà.

**57 phát hiện: 1 CHẶN · 13 CAO · 23 TRUNG BÌNH · 20 THẤP.** Cộng 12 việc giao diện đã biết không tính điểm. Bản 1.0 có 28 *(`AU-01` → `AU-28`)*; bản 1.1 thêm **29** *(`AU-29` → `AU-57`: 6 CAO · 16 TRUNG BÌNH · 7 THẤP)* và mở rộng bảy phát hiện cũ khi đọc thêm *(`AU-01`, `02`, `09`, `13`, `14`, `17`, `18`)*.

- Không có mã chết — **0** mã FR/BR/NFR/UC/SCR/MSG/MAIL/NOTI/MOD/EP/ADR/TD/RR/RB/GĐ/OS/CH/NT nào được trích dẫn mà không có định nghĩa (§8). Có **2 tên cột không tồn tại** viết trần không kèm tên bảng — `rule_type`, `rule_value` (`AU-53`).
- Chuỗi truy vết **đủ 80/80 FR** ở mức mã: FR nào cũng có màn hoặc xử lý nền, có điểm cuối, có module, có bảng (§3).
- **Chỗ yếu vẫn là vòng đời trạng thái và hành vi quyết muộn ở `07`**, nay thêm ba nhóm: `04` chưa theo kịp `07` *(IPN là GET `AU-30`, mười sơ đồ tuần tự lệch mã HTTP `AU-41`)*; tiền và hạn hợp đồng *(đẩy hạn một chu kỳ khi thu tiền trái `BR-82` — `AU-34`)*; và năm trạng thái chạy nền không có đường ra sau khi ứng dụng khởi động lại (`AU-43`).
- **Hai chỗ trong `02` tự mâu thuẫn Phần I ↔ Phần II** ở hành vi người dùng thấy được: báo trạng thái doanh nghiệp **trước** hay **sau** khi nhập mật khẩu (`AU-35`), và đơn nháp của mẫu đơn đã thu hồi có gửi được không (`AU-37`).
- **Không phát hiện nào chạm cơ chế cô lập dữ liệu**: bảy bất biến ở `04` §1.4 và phép kiểm 4, 5, 6 của `07` vẫn giữ. `AU-31` chỉ là câu chữ của bất biến 5 chưa cập nhật lên **bốn** ngoại lệ của `BR-88` v1.5.

---

## MỤC LỤC

0. [Thống kê tài liệu](#0-thống-kê-tài-liệu)
1. [Bảng điểm đồng bộ theo cặp](#1-bảng-điểm-đồng-bộ-theo-cặp)
2. [Danh sách phát hiện](#2-danh-sách-phát-hiện)
3. [Ma trận truy vết tổng hợp](#3-ma-trận-truy-vết-tổng-hợp)
4. [Bảng đối chiếu dữ liệu ba tầng](#4-bảng-đối-chiếu-dữ-liệu-ba-tầng)
5. [Ma trận phân quyền đối chiếu](#5-ma-trận-phân-quyền-đối-chiếu)
6. [Bảng BR → nơi thực thi](#6-bảng-br--nơi-thực-thi)
7. [Bảng thuật ngữ lệch](#7-bảng-thuật-ngữ-lệch)
8. [Mã chết](#8-mã-chết)
9. [Cần tôi xác nhận](#9-cần-tôi-xác-nhận)
10. [Kế hoạch sửa đề xuất](#10-kế-hoạch-sửa-đề-xuất)
11. [Kết luận](#11-kết-luận)
12. [Phương pháp và bộ lệnh tái lập](#12-phương-pháp-và-bộ-lệnh-tái-lập)
13. [Phụ lục A → F — bảng tổng của từng lượt](#13-phụ-lục--bảng-tổng-của-từng-lượt) *(thêm ở v1.1)*
14. [Kết quả sửa — v1.2](#14-kết-quả-sửa--v12-06102026) *(thêm ở v1.2)*

---

## 0. Thống kê tài liệu

| File | Phiên bản | Trạng thái *(bảng đầu tệp)* | Số mục chính đếm được |
|---|---|---|---|
| `01-requirements.md` | v1.5 | Approved — *"duyệt ngày 18/09/2026"* | **80** FR · **88** BR *(87 hiệu lực, `BR-42` đã loại)* · **53** NFR · **63** UC · **38** quyền · **12** OS · **12** RB · **8** GĐ · **23** CH · **27** NT · 6 tích hợp ngoài (§9) |
| `02-specification.md` | v2.7 | Approved 18/09 · v2.6 duyệt 28/09 · v2.7 duyệt 29/09 | **64** SCR *(+ SCR-50 đã loại)* · **31** popup · **701** dòng trường dữ liệu · **644** dòng hành động · **97** MSG *(95 hiệu lực)* · **9** MAIL · **12** NOTI · **41** thực thể · 5 sơ đồ Mermaid |
| `03-tech-stack.md` | 2.4 | `Approved` 23/09/2026 | **42** TD · **24** ADR · **17** RR · **105** tên thành phần in đậm ở §3 |
| `04-architecture.md` | 1.3 | `Approved` 23/09/2026 | **16** sơ đồ Mermaid *(10 tuần tự)* · 7 + 1 mã HTTP · **5** tác vụ nền · 6 đề xuất §10 |
| `05-module-structure.md` | 1.3 | `Approved` 23/09/2026 | **11** module · 4 cổng · 1 sơ đồ · ma trận 80 FR × 64 SCR × 31 popup × 41 bảng × 63 UC |
| `06-database-design.md` | 1.4 | `Approved` 28/09/2026 | **41** bảng *(10 Master · 31 Tenant)* · **446** cột · **74** khoá ngoại · **96** CHECK · **35** UNIQUE · **29** chỉ mục · **11** sơ đồ trạng thái · **135** cột `NOT NULL` không mặc định |
| `07-api-specification.md` | 1.0 | `Approved` 29/09/2026 | **243** điểm cuối · **108** dòng bảng thân yêu cầu · 10 phép kiểm · 5 kiểu xác thực ngoài mã quyền |

---

## 1. Bảng điểm đồng bộ theo cặp

Một phát hiện chạm nhiều cặp thì được đếm ở **mọi** cặp nó chạm, nên tổng các cột lớn hơn 57. Thêm năm cặp ngoài danh sách đề bài — `01↔03`, `01↔05`, `02↔03`, `02↔04`, `04↔06` — vì có phát hiện nằm đúng ở đó, và một dòng *Nội bộ một tệp*. **Cột *Mới v1.1*** ghi phần tăng so với bản 1.0 theo thứ tự CHẶN · CAO · TB · THẤP — gồm 29 phát hiện mới và ba phát hiện cũ được mở rộng thêm cặp (`AU-02` nội bộ `02`, `AU-13` sang `03`, `AU-18` sang `03`).

| Cặp | CHẶN | CAO | TRUNG BÌNH | THẤP | Mới v1.1 | Kết luận |
|---|:---:|:---:|:---:|:---:|:---:|---|
| 01↔02 | 0 | 2 | 4 | 1 | 0·2·3·1 | Khớp 80/80 FR ↔ màn; lệch quyền SCR-34 (`AU-12`), trạng thái tenant trước/sau mật khẩu (`AU-35`), đẩy hạn hợp đồng (`AU-34`), BR-60 (`AU-36`), UC-F06 E4 (`AU-39`), NFR-44 không có màn (`AU-42`), nhánh chết (`AU-50`) |
| 01↔03 *(thêm)* | 0 | 0 | 1 | 0 | 0·0·1·0 | `FR-13` còn viết mã thông báo *"chứa tập quyền"*, trái `ADR-19` (`AU-45`) |
| 01↔04 | 0 | 3 | 1 | 1 | 0·2·1·1 | Dọn nhật ký (`AU-06`); trạng thái tenant ở sơ đồ đăng nhập (`AU-35`); chuyển tiếp không áp uỷ quyền (`AU-38`); bất biến 5 còn *"hai ngoại lệ"* (`AU-31`) |
| 01↔05 *(thêm)* | 0 | 0 | 1 | 0 | 0·0·1·0 | `05` MOD-03 còn *"hai ngoại lệ"* của `BR-88` (`AU-31`) |
| 01↔06 | 0 | 2 | 0 | 0 | — | Nghĩa của *khoá tài khoản* (`AU-05`); dọn nhật ký (`AU-06`) |
| 01↔07 | 1 | 2 | 2 | 1 | 0·2·2·0 | `FR-60` kb 3 (`AU-01`); đẩy hạn (`AU-34`); chuyển tiếp và uỷ quyền (`AU-38`); BR-60 (`AU-36`); trạng thái sửa được đơn (`AU-47`) |
| 02↔03 *(thêm)* | 0 | 0 | 0 | 2 | 0·0·0·1 | Dẫn chiếu `02` §7 đã thay (`AU-19`); số mã MSG cũ ở `TD-41` (`AU-18`) |
| 02↔04 *(thêm)* | 0 | 1 | 1 | 2 | 0·1·1·0 | Số mã MSG cũ, dẫn chiếu `02` §7; chuyển tiếp và uỷ quyền (`AU-38`); 7 mục kiểm xuất bản quy trình (`AU-41`) |
| 02↔05 | 0 | 0 | 0 | 0 | — | **Không phát hiện lệch** — 64/64 SCR, 31/31 popup đều thuộc đúng một module (`05` §7.1, §7.2) |
| 02↔06 | 1 | 5 | 0 | 2 | 0·1·0·0 | Máy trạng thái `02` §4 và hành động màn hình ≠ `06` §5; thu hồi đơn xoá bước vướng khoá ngoại (`AU-52`) |
| 02↔07 | 0 | 7 | 7 | 4 | 0·3·5·0 | **Cặp lệch nhiều nhất ở v1.1.** Hành động màn hình ≠ điểm cuối; mã thông báo sai nghĩa (`AU-10`, `AU-32`); 4 mã MSG v2.7 chưa vào màn (`AU-29`); đơn nháp của mẫu đã thu hồi (`AU-37`); hiệu lực tương lai (`AU-44`) |
| 03↔04 | 0 | 0 | 0 | 1 | — | `04` §10 chưa đánh dấu 3 mục `03` đã áp |
| 03↔05 | 0 | 0 | 0 | 0 | — | **Không phát hiện lệch** — cây thư mục theo quy ước Spring Boot, Maven, Vite, bulletproof-react |
| 03↔06 | 0 | 0 | 1 | 1 | 0·0·1·0 | Số cột 445/446 (`AU-28`); `ADR-08` nhắc cột `rule_type`, `rule_value` không có (`AU-53`) |
| 03↔07 | 0 | 0 | 4 | 0 | 0·0·3·0 | `/actuator/metrics` (`AU-14`); `TD-07` bốn tác vụ (`AU-13`); `ADR-12` *"chạy lại được"* (`AU-43`); *"đúng ba chỗ"* xoá đệm quyền (`AU-54`) |
| 04↔05 | 0 | 0 | 0 | 0 | — | **Không phát hiện lệch** — phân gói, 4 cổng, tầng nhân khớp |
| 04↔06 *(thêm)* | 0 | 0 | 2 | 0 | 0·0·2·0 | Trạng thái chạy nền kẹt (`AU-43`); `rule_type`/`rule_value` ở `04` §5.6 (`AU-53`) |
| 04↔07 | 1 | 3 | 7 | 1 | 0·3·3·1 | IPN POST/GET (`AU-30`); mười sơ đồ tuần tự (`AU-41`); trạng thái tenant ở đăng nhập (`AU-35`); đơn nháp mẫu đã thu hồi (`AU-37`); trợ lý (`AU-33`); *"ba chỗ"* xoá đệm (`AU-54`); *"một lần mỗi phiên"* (`AU-51`) |
| 05↔06 | 0 | 0 | 2 | 0 | 0·0·1·0 | Cây `f_ticket/` thiếu 3 thực thể (`AU-15`); hạn mức dung lượng không module nào đếm (`AU-55`) |
| 05↔07 | 0 | 0 | 2 | 1 | 0·0·2·1 | MOD-01 thiếu dịch vụ phục hồi (`AU-31`); dung lượng (`AU-55`); SCR-29 *"ba biến thể theo vai trò"* (`AU-57`) |
| 06↔07 | 1 | 7 | 1 | 2 | 0·1·1·2 | Chuyển trạng thái `07` cho mà `06` không vẽ; thu hồi vướng khoá ngoại RESTRICT (`AU-52`); trạng thái chạy nền (`AU-43`); `features_json` (`AU-49`); chỉ mục (`AU-56`) |
| Nội bộ một tệp | 0 | 3 | 1 | 5 | 0·3·1·2 | `02` Phần I ↔ Phần II (`AU-02`, `AU-37`); `01` FR-04 ↔ FR-06 (`AU-34`); `07` EP-08-04 ↔ EP-08-43 (`AU-47`), §1.3 (`AU-48`); `01` FR-02 (`AU-46`); mã còn trống; SCR-36 mục *h*; dòng *Trạng thái* |

---

## 2. Danh sách phát hiện

Sắp xếp CHẶN → THẤP. Năm phần đầy đủ của từng dòng ở §2.1.

| # | Lượt | Vị trí | Nội dung lệch | Mức độ | File cần sửa | Nội dung sửa đề xuất | Trạng thái |
|---|:---:|---|---|:---:|---|---|---|
| **AU-01** | 7 | `01` FR-60 kb 3, BR-70 · `04` §7.2 · `05` MOD-09 L565 · `06` §8.1 · `02` SCR-07 · `07` §6 | Thư lỗi phải *"gửi lại được"*; `04` nói gửi lại *"từ giao diện"* qua cờ `email_sent`, `05` khai `MailService.resend` — nhưng không màn, không điểm cuối, không tác vụ nền nào gọi | **CHẶN** | 04 → 05 → 06 | [BỔ SUNG BẮT BUỘC] tác vụ nền gửi lại thư lỗi, gọi `MailService.resend` | ✅ Đã sửa 06/10 — `02` · `04` · `05` · `06` |
| **AU-02** | 4 | `02` §3.10 UC-F08 A2 L510 · `02` §4.2 L689 · `06` §5.5 L1528 · `07` §12 | Người gửi tự huỷ đơn đang chờ hiệu chỉnh: có ở luồng UC và hai máy trạng thái, **không** có nút ở SCR-55, **không** có điểm cuối — người gửi kẹt, không lối ra nào khác ngoài gửi lại | **CAO** | 02 → 07 → 05 | **Giữ** — thêm nút ở SCR-55 và một điểm cuối *(đề xuất đổi ở v1.1)* — §9 câu 1 | ✅ Đã sửa 06/10 — `02` · `05` · `06` · `07` |
| **AU-03** | 4 | `02` SCR-15 L3992 · `07` EP-03-16 L943 · `06` §5.1 · `02` §4.1 | Giao diện và API cho chấm dứt từ `ACTIVE`; máy trạng thái không có cạnh đó; `07` còn ghi là *"của `06` §5.1"* | **CAO** | 02 → 06 → 07 | Thêm `ACTIVE → TERMINATED` vào `06` §5.1 và `02` §4.1 — §9 câu 2 | ✅ Đã sửa 06/10 — `02` · `06` · `07` |
| **AU-04** | 4 | `02` SCR-18 L4182 · `07` EP-03-30 L992 · `06` §5.3, §5.4 | Đối soát tay: `02` chặn `PROCESSING` — đúng trạng thái kẹt của E2, E4; `06` không có cạnh chuyển tay; `SUSPICIOUS → FAILED` không có đường gọi | **CAO** | 02 → 06 → 07 | `02` thêm `PROCESSING`; `06` thêm cạnh tay; gỡ `SUSPICIOUS → FAILED` — §9 câu 3 | ✅ Đã sửa 06/10 — `02` · `04` · `06` · `07` |
| **AU-05** | 4 | `06` §5.10 L1607 · `02` SCR-35-M1 L5470 · `07` EP-05-27 L1225 · `01` FR-25 | Khoá tài khoản: `06` → `LOCKED`, `02`/`07` → `INACTIVE`; `LOCKED` không có đường ghi | **CAO** | 01 → 02 → 06 → 07 | Khoá = `LOCKED`, nghỉ việc = `INACTIVE` + xoá mềm — §9 câu 4 | ✅ Đã sửa 06/10 — `01` · `02` · `06` · `07` |
| **AU-06** | 4, 8 | `01` BR-52, NFR-17, NFR-42 · `06` §10 L2248 · `07` L952 | `BR-52` cấm xoá nhật ký; `06` dọn mọi dòng quá 12 tháng, kể cả `DATA_DELETE` mà `07` hứa *"không bao giờ bị xoá"* | **CAO** | 01 → 06 → 07 | Ghi ngoại lệ vào `BR-52`; `06` §10 giữ vĩnh viễn các hành động bằng chứng — §9 câu 5 | ✅ Đã sửa 06/10 — `01` · `04` · `06` · `07` |
| **AU-07** | 3 | `07` EP-03-50→52 · `02` §13.2 · `02` SCR-19 L4309 | Ba điểm cuối Tenant Admin truy vết về màn **chỉ SA**; màn *Hoá đơn* phía tenant mà SCR-19 nhắc tới không tồn tại | **CAO** | 02 → 07 | [BỔ SUNG BẮT BUỘC] một màn Tenant Admin — xếp vào nhóm chờ Figma — §9 câu 6 | ✅ Đã sửa 06/10 — `02` · `05` · `07` |
| **AU-08** | 2 | `02` SCR-36 L5534, SCR-02 L3085 · `06` §1 mục 8 L152 · `07` L1217 | Mặc định ngôn ngữ người dùng mới: `02` lấy `tenants.default_language` *(Master)*, `06`/`07` lấy `tenant_settings.default_language`; cột sau không ai ghi | **CAO** | 02 → 06/07 | `02` đổi nguồn; quyết cột có sửa được không — §9 câu 7 | ✅ Đã sửa 06/10 — `02` · `06` · `07` |
| **AU-30** | 7 | `04` §2.1 L164 · §2.3 L200 · §3.1 L264 · §6.2.8 L1227 · §9.2 L1632 · `07` EP-03-56 L341, L1097 | Cổng gọi ngược IPN: `04` ghi **POST** ở cả năm chỗ; `07` chốt **GET** theo tài liệu của VNPay và gọi POST là *"sai"* | **CAO** | 04 | Đổi năm chỗ sang GET | ✅ Đã sửa 06/10 — `04` |
| **AU-34** | 4 | `01` FR-04 kb 1 L311, FR-06 kb 1 L313, BR-82 L517 · `02` UC-A05 b7 L557, SCR-16 L4102, SCR-18 L4182, L4278 · `07` EP-03-21 L968–979, EP-03-30 L995, §7.9 L1103 | Ba cách đẩy ngày hết hạn tenant: lúc tạo kỳ *(FR-04 kb 1)* · đúng **một chu kỳ** khi thu tiền *(FR-06, UC-A05, SCR-18, IPN, EP-03-30)* · theo kỳ *(BR-82, EP-03-21 có `cycles` 1–5)*. Trả tiền 3 chu kỳ chỉ được 1; thu hoá đơn chênh lệch nâng gói lại cộng thêm 1 chu kỳ, trái `BR-82` b | **CAO** | 01 → 02 → 07 | Một quy tắc: thu tiền → `expire_date` = MAX(hiện tại, `end_date` của kỳ gắn hoá đơn); FR-04 kb 1 thêm *"sau khi hoá đơn được thu"* | ✅ Đã sửa 06/10 — `01` · `02` · `04` · `06` · `07` |
| **AU-35** | 4 | `02` §3.4 UC-B02 b2 L293, E2 L308 · `04` §6.2.1 E2 L713–715 · `01` FR-13 kb 3 L327 · `02` SCR-02 b.2–3 L3047–3048 · `07` EP-04-08 L1397, EP-04-09 b5 L1414 | Báo trạng thái doanh nghiệp: UC-B02 và sơ đồ `04` báo **trước** khi nhập mật khẩu, *"không cho nhập mật khẩu"*; `01`, SCR-02 và `07` chỉ báo **sau** khi mật khẩu đúng — và SCR-02 cấm phân biệt trước khi xác thực | **CAO** | 02 → 04 | Theo `01` FR-13 kb 3: sửa UC-B02 và `04` §6.2.1 | ✅ Đã sửa 06/10 — `02` · `04` |
| **AU-37** | 4 | `02` §3.7 UC-F02 E3 L406 · `04` §6.2.6 L1035–1036 · `02` SCR-51 L6845 · `07` EP-08-07 b1 L1783 · `01` FR-34 kb 3 L366 | Gửi đơn nháp của mẫu đơn đã thu hồi: UC-F02 *"từ chối"*, `04` trả 409; SCR-51 *"vẫn cho mở và gửi tiếp"*; `07` không kiểm | **CAO** | 02 → 07 → 04 | §9 câu 10 | ✅ Đã sửa 06/10 — `02` · `04` · `07` |
| **AU-38** | 4 | `01` FR-56 L435 · `02` §3.9 UC-F07 E3 L483 · `04` §6.2.7 L1188 · `07` §12 L1750, EP-08-20 L1868 | Người nhận chuyển tiếp đang uỷ quyền: `01` *"mọi bước lẽ ra giao cho người uỷ quyền sẽ chuyển"*, UC-F07 E3 giao người được uỷ quyền; `04` *"chuyển tiếp không chạy AssignmentEngine"*, `07` không áp | **CAO** | 04 → 07 | EP-08-20 chạy giai đoạn 2 của `BR-44` cho `toUserId` | ✅ Đã sửa 06/10 — `04` · `07` |
| **AU-52** | 4 | `06` §4 khoá ngoại #47 L1410 · `07` EP-08-23 L1885, EP-08-26 L1888 · `02` §4.2 L680 | Thu hồi đơn **xoá** bước chưa xử lý; bước đầu có thể đã có đề nghị chuyển việc — khoá ngoại `RESTRICT` chặn xoá → thu hồi lỗi 500 | **CAO** | 06 → 07 → 02 | §9 câu 11 | ✅ Đã sửa 06/10 — `02` · `05` · `06` · `07` |
| **AU-09** | 7 | `07` EP-03-54 L1076 · `06` §5.3 · `04` §2.3 L200, §6.2.8 L1242, §7.1 L1450, §7.6 L1494 | Hoá đơn kẹt `PROCESSING` khi người dùng bỏ dở ở cổng; `04` E5 nói *"giữ trạng thái chờ"* ở **bốn** chỗ *(v1.0 ghi một)*, `06`/`07` nói `FAILED` | **TRUNG BÌNH** | 06 → 07 → 04 | Quy tắc hết hạn giao dịch — §9 câu 8 | ✅ Đã sửa 06/10 — `02` · `04` · `06` · `07` |
| **AU-10** | 6 | `07` L878, L879, L943 · `02` §15 MSG-64 | `MSG-64` *"Khởi tạo thất bại ở bước…"* dùng cho lỗi *"sai trạng thái"* ở ba điểm cuối | **TRUNG BÌNH** | 02 → 07 | Cấp một mã thông báo đúng nghĩa — §9 câu 9 | ✅ Đã sửa 06/10 — `02` · `07` |
| **AU-11** | 6 | `04` §4.5 L485, §6.3.2 L1424 · `07` §1.4, §1.8 | Dòng 429 của `04` chưa có giới hạn tần suất `MSG-17`; hành vi bộ chặn sai cho ca này | **TRUNG BÌNH** | 04 | Thêm nhánh `MSG-17` đếm ngược theo `Retry-After` | ✅ Đã sửa 06/10 — `04` |
| **AU-12** | 3 | `02` SCR-34 L5290, L5361 · `01` A.1 · `07` EP-05-17 | Màn đòi `ROLE_EDIT` mới mở; `01` và `07` cho `ROLE_VIEW` xem tập quyền | **TRUNG BÌNH** | 02 | SCR-34 mở chỉ đọc với `ROLE_VIEW` | ✅ Đã sửa 06/10 — `02` |
| **AU-13** | 4 | `07` §7.3 L979 · `06` §5.2 · `04` §8.1 L1533 · `03` TD-07 L60 | Bộ định thời chuyển kỳ hợp đồng có ở `07`, không có trong 5 tác vụ nền của `04`; `03` TD-07 kể **4** tác vụ *(thiếu cả sao lưu)* | **TRUNG BÌNH** | 04, 03 | Thêm tác vụ thứ sáu; `TD-07` kể đủ | ✅ Đã sửa 06/10 — `03` · `04` · `05` |
| **AU-14** | 5, 9 | `03` §3.9 L373, RR-04 · `04` §7.5 L1485 · `07` §1.1 L54, EP-01-06 L802 | `/actuator/metrics` có ở `03`, `04` *(yêu cầu vai trò quản trị)*; `07` EP-01-06 ghi rõ *"các điểm cuối đo lường khác của Actuator **tắt**"* — biện pháp của `RR-04` không còn đường đo | **TRUNG BÌNH** | 03, 04 *(hoặc 07)* | Theo quyết định *tắt* của `07`: `03`, `04` bỏ dựa vào `/actuator/metrics` *(đổi đề xuất ở v1.1)* | ✅ Đã sửa 06/10 — `03` · `04` |
| **AU-15** | 1 | `05` §4.2 L900–906 · `05` §7.1 | Cây `f_ticket/` có 6 thực thể; MOD-08 sở hữu 9 bảng | **TRUNG BÌNH** | 05 | Thêm 3 thực thể và 3 repository | ✅ Đã sửa 06/10 — `05` |
| **AU-29** | 6 | `02` §15 MSG-17 L8252, MSG-58 L8305, MSG-59 L8306, MSG-113 L8375 · `02` §13.4 mục f L2860 · `07` §1.4, §1.8 | Bốn mã thêm ở `02` v2.7 chỉ có ở §15: cột *Dùng ở* ghi SCR-01 → 04, SCR-19, SCR-40-M1, SCR-46-M1 nhưng **0** màn nào ở §14 nhắc tới, khuôn chuẩn §13.4 chỉ có `MSG-50` | **TRUNG BÌNH** | 02 | Thêm dòng lỗi vào mục *f* của 7 màn và vào §13.4 | ✅ Đã sửa 06/10 — `02` |
| **AU-31** | 5, 9 | `01` BR-88 L626 · `04` §1.4 bất biến 5 L134, §6.2.2 L824 · `05` MOD-01 L111, L117–126, MOD-03 L203 · `07` §1.9 L196, EP-03-41 L1039 | `BR-88` v1.5 kể **bốn** ngoại lệ ghi vào Tenant DB; `04` bất biến 5, `04` §6.2.2 và `05` MOD-03 vẫn *"hai"*. Giao diện công khai MOD-01 không có dịch vụ phục hồi hay xoá bể mà EP-03-41 cần | **TRUNG BÌNH** | 04, 05 | Sửa ba câu thành *"bốn"*; MOD-01 thêm `restoreDataArea`, `evict` | ✅ Đã sửa 06/10 — `04` · `05` |
| **AU-32** | 6 | `07` EP-03-28 → 31 L990–993, EP-03-54 L1076 · EP-08-04, 05, 45 · EP-08-24 L1886 · EP-08-26 L1888 · EP-08-42 L1953 · EP-06-10, 16, 19 · EP-07-07, 10 · EP-11-07 | Lỗi *"đối tượng đang ở trạng thái khác"* mượn mã khác nghĩa ở **17** điểm cuối: `MSG-67` *(kỳ đã có hoá đơn)*, `MSG-104` *(không còn chờ hiệu chỉnh)*, `MSG-101` *(ngược nghĩa)*, `MSG-102` *(đề nghị huỷ — dùng cho chuyển việc)*, `MSG-108` *(chồng lấn uỷ quyền)*, `MSG-113` *(chưa đủ điều kiện, kèm danh sách)* | **TRUNG BÌNH** | 02 → 07 | Cùng mã mới của `AU-10` — §9 câu 9 | ✅ Đã sửa 06/10 — `02` · `07` |
| **AU-33** | 7 | `02` §3.13 UC-I04 E4 L598 · `04` §6.2.9 L1295–1296, §7.3 L1473, §7.6 L1491–1496 · `07` EP-11-18 L2097–2101 | Khoá riêng không hợp lệ *(E4)*: `02`, `04` *"báo lỗi cấu hình cho Tenant Admin"* — `07` không có dòng lỗi, `02` §16 không có `NOTI` nào. Kho véc-tơ không phản hồi: không tài liệu nào có nhánh | **TRUNG BÌNH** | 07 → 02 | EP-11-18 thêm hai dòng lỗi; quyết cách báo Tenant Admin | ✅ Đã sửa 06/10 — `04` · `07` |
| **AU-36** | 4 | `01` BR-60 L607 · `02` UC-F07 b1 L470 · `02` SCR-54-M4 L7321 · MSG-99 L8361 · `07` EP-08-19 L1856 | Người nhận chuyển tiếp **cùng** thứ bậc: `01` BR-60 và UC-F07 *"cao hơn"*; SCR-54-M4 và `07` *"cao hơn hoặc bằng"*; MSG-99 và FR-52 kb 3 chỉ nói về *"thấp hơn"* | **TRUNG BÌNH** | 01 → 02 | §9 câu 12 | ✅ Đã sửa 06/10 — `01` · `02` · `04` |
| **AU-39** | 4 | `02` §3.8 UC-F06 b2 L444, E4 L455 · `01` BR-62 L609 · `02` §4.2 L685 · `07` EP-08-18 L1855 | UC-F06 E4 *"đã 3 lần → không cho yêu cầu tiếp, gợi ý duyệt hoặc từ chối"*; mọi chỗ khác *(chốt ở phiên 23/09)* là lần thứ 4 **tự chuyển Bị từ chối** | **TRUNG BÌNH** | 02 | Sửa UC-F06 bước 2 và E4 theo `BR-62` | ✅ Đã sửa 06/10 — `02` |
| **AU-40** | 4 | `02` §5.5 L988 · `02` §5.2 L819–820 · `07` EP-08-27 b4 L1901 | Thuật toán tính lại bước lấy `buocHienTai.workflowStep.stepOrder` — **rỗng** khi bước hiện tại sinh từ chuyển tiếp (`MANUAL_FORWARD`), mà người nhận chuyển tiếp vẫn yêu cầu hiệu chỉnh được | **TRUNG BÌNH** | 02 → 07 | Lấy `stepOrder` của bước `RULE` gần nhất phía trước | ✅ Đã sửa 06/10 — `02` · `07` |
| **AU-41** | 1, 4 | `04` §6.2.2 L779 · §6.2.4 L902–904, L915–916, L931–932 · §6.2.5 L966–973, L982 · §6.2.7 L1118, L1149–1150 · §6.2.9 L1330 · §4.7 L504 · §8.2 L1553 | Mười sơ đồ tuần tự so với `07`: **8 chỗ lệch** mã HTTP hoặc hình dạng điểm cuối *(409↔400, một↔bốn điểm cuối, 422↔400, 403↔404…)* cộng **1 luật chặn** xuất bản quy trình không có ở `02`/`07` *(thiếu người dự phòng → 422)* | **TRUNG BÌNH** | 04 | Sửa theo `07` — bảng ở Phụ lục A | ✅ Đã sửa 06/10 — `04` |
| **AU-42** | 8 | `01` NFR-44 L782 · `03` TD-39 L77 · `04` §7.3 L1474 · `02` SCR-14 | `NFR-44` đo bằng *"điều khoản xuất hiện trong màn hình khởi tạo tenant: có/không"* — SCR-14 không có điều khoản, không tài liệu nào có giải pháp | **TRUNG BÌNH** | 02 | [BỔ SUNG BẮT BUỘC] khối điều khoản ở SCR-14 — việc giao diện | ✅ Đã sửa 06/10 — `02` · `03` |
| **AU-43** | 4, 8 | `06` §5.1 L1449, §5.8 L1577, §5.11 L1620 · `07` EP-03-14 L878, EP-11-07 L2045 · `03` ADR-12 L574 · `04` §8.1 L1533–1534 | Năm trạng thái chạy nền — `PROVISIONING`, `RUNNING` *(nâng cấp)*, `B_RUNNING` *(sao lưu, phục hồi)*, `UPLOADED`, `PROCESSING` — chỉ rời được bằng chính luồng nền; khởi động lại giữa chừng là **kẹt vĩnh viễn**: chạy lại chỉ nhận `PROVISION_FAILED`/`FAILED` | **TRUNG BÌNH** | 04 → 06 → 07 | [BỔ SUNG BẮT BUỘC] tác vụ lúc khởi động đánh dấu `FAILED` | ✅ Đã sửa 06/10 — `03` · `04` · `05` · `06` · `07` |
| **AU-44** | 4 | `02` §3.3 UC-A02 A2 L267, §4.1 L635 · `06` §5.1 · `07` EP-03-10 L918, EP-04-09 L1410–1416 | Ngày hiệu lực ở tương lai: `02` giữ tenant **chờ khởi tạo**; `07` khởi tạo ngay, chuyển `ACTIVE`, chặn bằng `effective_date` ở `TenantFilter` — nhưng EP-04-09 không kiểm, không có `MSG` | **TRUNG BÌNH** | 02 → 07 | §9 câu 13 | ✅ Đã sửa 06/10 — `02` · `04` · `07` |
| **AU-45** | 5, 9 | `01` FR-13 L327 · `01` CH-13 · `03` ADR-19 | Mô tả `FR-13` còn *"trả về mã thông báo **chứa mã tenant và tập quyền**"* — trái `CH-13` ngay trong `01` và `ADR-19` | **TRUNG BÌNH** | 01 | *"…chứa mã tenant; tập quyền tra ở mỗi yêu cầu (CH-13)"* | ✅ Đã sửa 06/10 — `01` |
| **AU-47** | 4 | `01` BR-65 L612, FR-47 kb 1 L426, FR-57 L436 · `07` EP-08-04 L1771, EP-08-43 L1959, EP-08-45 L1961 | Trạng thái cho sửa đơn và tệp không đồng nhất: `BR-65` nháp + hiệu chỉnh; FR-47 *"thu hồi — sửa được như đơn nháp"*; FR-57 chỉ nháp; `07` cho sửa giá trị ở `RECALLED` nhưng **không** cho thêm/gỡ tệp | **TRUNG BÌNH** | 01 → 07 | Một danh sách chung `DRAFT` · `REVISION_REQUESTED` · `RECALLED` | ✅ Đã sửa 06/10 — `01` · `07` |
| **AU-53** | 2, 5 | `03` ADR-08 L546 · `04` §5.6 L628 · `06` §3 `validation_rules` | *"`rules` ánh xạ gần như 1–1 vào `rule_type`, `rule_value`, `error_message`"* — hai cột đầu **không tồn tại**; `06` dùng 9 cột rộng `is_required`, `min_length`… | **TRUNG BÌNH** | 03, 04 | Viết lại theo 9 cột của `06` | ✅ Đã sửa 06/10 — `03` · `04` |
| **AU-54** | 5 | `03` ADR-19 L626–627 · `04` §6.2.5 L982, §8.1 L1532 · `05` §3.3 L767 · `07` §1.2 L68, §8 L1120, EP-05-34 L1280 | Xoá đệm quyền *"ở **đúng ba chỗ**"* *(FR-22, 24, 25)*; `07` liệt kê **năm** điểm cuối, thêm xoá mềm; còn ẩn danh EP-05-34 cũng đặt `INACTIVE` mà không có trong danh sách | **TRUNG BÌNH** | 03, 04 → 07 | *"Mọi thao tác đổi quyền hoặc trạng thái tài khoản"* — liệt kê 6 điểm cuối | ✅ Đã sửa 06/10 — `03` · `04` · `05` · `07` |
| **AU-55** | 7, 1 | `05` MOD-02 L142, L176, §3.3 L762 · `07` EP-08-43 L1959, EP-11-02 L2051 · `06` `tenant_usages.storage_used_mb` | `QuotaService` kiểm 6 hạn mức nhưng `QuotaCounterPort` chỉ đếm **5** — **dung lượng** không module nào đếm; tệp do 5 module ghi mà không có dịch vụ lưu tệp dùng chung | **TRUNG BÌNH** | 05 | Giao việc đếm dung lượng cho một module | ✅ Đã sửa 06/10 — `05` · `07` |
| **AU-16** | 2 | `07` §1.10 L204 · `07` EP-05-40 L1332 · `02` SCR-37 | Logo: §1.10 ghi `jpg/png ≤ 2 MB`, §8.8 và `02` ghi `png/jpg/svg ≤ 1 MB` | **THẤP** | 07 | Tách dòng logo ở §1.10 | ✅ Đã sửa 06/10 — `07` |
| **AU-17** | 6 | `07` §1.4 · EP-08-04 L1771, EP-08-05 L1772, EP-08-45 L1961 · EP-07-16 L1595 · EP-03-39, 40, 41 | `MSG-104` trả cả 409 lẫn 422 *(ba điểm cuối, v1.0 ghi một)*; `MSG-93` *(Chặn)* trả 400; `MSG-55`, `MSG-56` trả 422 ngoài dải `MSG-60` → `MSG-113` mà §1.4 khai | **THẤP** | 07 | Theo đúng bảng §1.4 | ✅ Đã sửa 06/10 — `07` |
| **AU-18** | 9 | `04` §6.3.3 L1431 · `03` TD-41 L90 | *"93 mã cấp phát, 91 còn hiệu lực"* ở **hai** tài liệu — nay 97/95 | **THẤP** | 03, 04 | Sửa số | ✅ Đã sửa 06/10 — `03` · `04` |
| **AU-19** | 9 | `03` L59, L197 · `04` L1344, L1377, L1693 · `07` L121 | Dẫn chiếu tới `02` §7.1, §7.3 — mục đã thay bằng câu trỏ sang `07` | **THẤP** | 03, 04, 07 | Trỏ sang `07` §1.3, §1.4, §1.5, §7.9 | ✅ Đã sửa 06/10 — `03` · `04` · `07` |
| **AU-20** | 9 | `04` §10 mục 3 → 6 | Chưa đánh dấu đã áp dù `03` v2.2 đã ghi | **THẤP** | 04 | Thêm dấu ✅ kèm nơi đã áp | ✅ Đã sửa 06/10 — `04` |
| **AU-21** | 9 | `02` SCR-50 L6761 · SCR-65 L5678 | *"Mã màn hình tiếp theo còn trống vẫn là SCR-65"* ↔ *"Mã tiếp theo còn trống: SCR-66"* | **THẤP** | 02 | Sửa thành SCR-66 | ✅ Đã sửa 06/10 — `02` |
| **AU-22** | 9 | `06` §3 L1066 *(sinh từ `dbspec.py` L495)* | *"`02` §6.3.18 còn liệt kê 6"* — `02` v2.6 đã 7 | **THẤP** | 06 | Bỏ vế cuối | ✅ Đã sửa 06/10 — `06` |
| **AU-23** | 9 | `02` SCR-36 mục h L5575 | *"ba popup SCR-36-M1 → M3"* — có 5 popup | **THẤP** | 02 | *"năm popup … M5"* *(cùng việc giao diện 8)* | ✅ Đã sửa 06/10 — `02` |
| **AU-24** | 9 | Bảng đầu `01`, `03`, `04`, `05`, `06` | Dòng *Trạng thái* chỉ ghi ngày duyệt bản đầu | **THẤP** | 01, 03 → 06 | Ghi thêm lần duyệt 29/09 như `02` | ✅ Đã sửa 06/10 — `01` · `03` · `04` · `05` · `06` |
| **AU-25** | 4 | `02` §4.1 sơ đồ ASCII | Nhánh *"chạy lại"* của KHỞI TẠO LỖI vẽ nối vào HẾT HẠN | **THẤP** | 02 | Vẽ lại, cùng lượt `AU-03` | ✅ Đã sửa 06/10 — `02` |
| **AU-26** | 9 | `01` §3.1 L212 · `01` BR-43, BR-86 · `06`, `07` | Cùng khái niệm hai tên: *luật phân công* ↔ *luật chọn*; *thu hồi* mang 4 nghĩa | **THẤP** | 01 → 02 | Chuẩn hoá theo §7 | ✅ Đã sửa 06/10 — `01` · `02` · `07` |
| **AU-27** | 4 | `02` §6.3.25b L1716 · `06` CHECK · `07` EP-08-07 | Trần 9999 mã đơn/mẫu/tháng *"vượt thì báo lỗi"* nhưng `07` không có lỗi đó; gói Doanh nghiệp cho 10.000 đơn/tháng | **THẤP** | 07 | Thêm dòng lỗi, hoặc ghi rõ chấp nhận | ✅ Đã sửa 06/10 — `02` · `04` · `07` |
| **AU-28** | 5, 9 | `03` §3.10.1 L389, §3.10.2 L395 | *"41 thực thể · **445** cột"* — `06` v1.4 có **446** cột *(thêm `system_admins.must_change_password`)* | **THẤP** | 03 | Đếm lại §3.10.1, §3.10.2 | ✅ Đã sửa 06/10 — `03` |
| **AU-46** | 9 | `01` FR-02 L309 · `01` A.2 L1263 · `02` UC-A02 b8 L254 · `07` EP-03-10 L915 | FR-02 *"nạp … vai trò hệ thống, **3 vai trò mẫu**"* — đọc thành 4 vai trò; A.2, UC-A02 và `07` là **3 vai trò gồm cả vai trò hệ thống** | **THẤP** | 01 | *"… 3 vai trò: vai trò hệ thống và 2 vai trò mẫu"* | ✅ Đã sửa 06/10 — `01` · `02` |
| **AU-48** | 9 | `07` §1.3 L89–95 · §16.5 mục 4 L2279 · §1.9 L194 | *"**Hai** ngoại lệ có chủ đích"* nhưng bảng ngay dưới có **ba** dòng *(IPN, `/actuator/health`, luồng tệp)*; §16.5 mục 4 cũng *"hai"*; §1.9 có *"— —"* thừa | **THẤP** | 07 | *"Ba ngoại lệ"*; bỏ dấu thừa | ✅ Đã sửa 06/10 — `07` |
| **AU-49** | 2 | `06` §9 seed L1981–1986 · `07` §7.1 L857, EP-04-15 L1461 | Seed `features_json` chỉ có khoá `ai`, `report`; `07` nhận và trả `{ tickets, report, ai }`, `tickets` luôn `true` | **THẤP** | 06 | Seed thêm `"tickets":true` | ✅ Đã sửa 06/10 — `06` |
| **AU-50** | 4 | `02` UC-F02 b5 L386, A1 L397 · `04` §6.2.6 A1 L1051–1053 · `01` BR-87 L587 | Nhánh *"danh sách bước rỗng → đơn chuyển thẳng Đã duyệt"* không xảy ra được: `BR-87` giữ ít nhất một bước không điều kiện, EP-07-14, EP-07-19 giữ nó cả sau khi xuất bản | **THẤP** | 02, 04 | Ghi rõ là nhánh phòng thủ, hoặc gỡ | ✅ Đã sửa 06/10 — `02` · `04` · `07` |
| **AU-51** | 7 | `02` §5.8 L1057 · `03` ADR-22 L648 · `04` §4.3 L404 · `07` EP-09-02 L824 | Bước *tenant tự kéo* chạy *"một lần mỗi phiên"* — hệ thống **không trạng thái**, không tài liệu nào nói máy chủ nhận biết *"phiên"* bằng gì | **THẤP** | 04 | Chốt cách nhận biết — ví dụ đệm theo `(tenant, sub, iat)` | ✅ Đã sửa 06/10 — `02` · `03` · `04` · `07` |
| **AU-56** | 8 | `06` §6.4 L1723, §6.2 dòng 24 L1676 · `07` §12.2 L1821, EP-10-09 L2008 · `01` FR-48 | `06` ghi *"không FR nào đòi tìm toàn văn trong nội dung đơn"* — FR-48 và `07` tìm trên **nội dung trường**, chưa đo ở §6.5; dòng 24 nhận phục vụ SCR-60 theo `submitted_at` nhưng SCR-60 lọc `completed_at` | **THẤP** | 06 | Sửa hai câu; đo thêm hai truy vấn | ✅ Đã sửa 06/10 — `06` |
| **AU-57** | 9 | `05` MOD-10 L586 · `07` EP-10-06 L1991 · `02` SCR-29 | *"SCR-29 có **ba biến thể nội dung theo quyền**: nhân viên, trưởng đơn vị, quản trị doanh nghiệp"* — `07` và `02` là **cộng dồn các khối theo quyền**, không có biến thể cứng theo vai trò | **THẤP** | 05 | Sửa câu theo `07` §13.2 | ✅ Đã sửa 06/10 — `05` |

### 2.1. Chi tiết từng phát hiện

#### `AU-01` · CHẶN · Lượt 7 — *"Gửi lại được"* không có cơ chế nào hiện thực

- **(a) Vị trí.** `01` §5.7 FR-60 kịch bản 3 · `01` §6.7 BR-70 L624 · `01` §9.2 · `04` §7.2 L1461 · `04` §8.1 L1533 · `06` §8.1 L1814 · `02` §14 SCR-07 mục e · `02` §15 L8408 · `07` §6 (EP-09-01 → EP-09-04).
- **(b) Trích dẫn.**
  - `01` FR-60 kb 3: *"Given dịch vụ thư đang lỗi · When một đơn được duyệt · Then nghiệp vụ vẫn hoàn tất bình thường, lỗi gửi thư được ghi nhật ký, **và gửi lại được**"*. BR-70: *"Ghi nhật ký lỗi **và cho phép gửi lại**"*.
  - `04` L1461: *"Ghi nhật ký lỗi, đặt cờ `notifications.email_sent` **để gửi lại từ giao diện**"*.
  - `06` L1814: *"**SCR-07** Trung tâm thông báo | — | notifications | notifications *(is_read, email_sent)*"* — ô U có `email_sent`.
  - `02` SCR-07 mục e chỉ có 4 hành động: nhấp thông báo, đánh dấu đã đọc, đánh dấu tất cả, xem tất cả — không có *gửi lại*.
  - `07` EP-09-03, EP-09-04 chỉ ghi `is_read`. `04` §8.1: *"Năm việc: thu hồi bể kết nối · cảnh báo bước quá hạn · chụp số liệu sử dụng · dọn nhật ký quá hạn · sao lưu"* — không có gửi lại thư.
  - *(bổ sung v1.1)* `05` MOD-09 L565 khai sẵn *"`MailService.resend(idThôngBáo)` — Gửi lại khi lần trước thất bại"*, nhưng **không** điểm cuối nào của `07`, không tác vụ nào của `04` gọi nó. `04` §7 L1438 còn viết *"`@Async` cộng thời hạn chờ cộng **hàng đợi gửi lại** là đủ"* — không tài liệu nào mô tả hàng đợi đó. `02` §16 L8408: *"`notifications.email_sent` giữ `false` để gửi lại"*.
- **(c) Phân tích.** Cờ `email_sent = false` được ghi nhưng **không ai đọc**. Chỉ ba loại thư có đường gửi lại riêng *(MAIL-08 qua EP-03-28, MAIL-07 qua EP-05-29 sinh mật khẩu mới, thư tài khoản SA)*; thư theo mốc của đơn — MAIL-03 → MAIL-06 — và MAIL-09 thì không. Kịch bản nghiệm thu 3 của FR-60 *(mức M)* vì vậy **không thể đạt** theo thiết kế hiện tại. `06` §8.1 còn ghi SCR-07 sửa `email_sent`, trái với chính `02` SCR-07.
- **(d) Tệp sửa theo ưu tiên.** `04` §7.2, §8.1 *(chốt cơ chế)* → `05` §4 `g_notify/` → `06` §8.1 *(sửa `tpl2.md`/`dbspec.py` rồi `build06.py`)*. `02` và `07` **không cần đổi** nếu chọn tác vụ nền.
- **(e) Nội dung sửa.** **[BỔ SUNG BẮT BUỘC — FR-60 kb 3, BR-70]** Phương án ít thay đổi nhất, không thêm màn hình, không thêm điểm cuối:
  1. `04` §8.1 L1533: *"Sáu việc: … · **gửi lại thư lỗi** — quét `notifications.email_sent = false` trong 24 giờ gần nhất, thử lại tối đa 3 lần qua `MailService.resend`"*; sửa L1461 và L1438 bỏ *"từ giao diện"*, *"hàng đợi gửi lại"*.
  2. `05` §4.1 dòng `g_notify/`: ghi thêm *"+ MailRetryScheduler — BR-70"*; `05` L565 ghi bên gọi `MailService.resend` là tác vụ này.
  3. `06` §8.1 L1814: bỏ `email_sent` khỏi ô U của SCR-07; thêm dòng *Gửi lại thư lỗi (BR-70)* ở §8.3 xử lý nền.

#### `AU-02` · CAO · Lượt 4 — Người gửi tự huỷ đơn đang chờ hiệu chỉnh: có trong máy trạng thái, không có đường gọi

- **(a) Vị trí.** `02` §3.10 UC-F08 luồng thay thế A2 L510 *(thêm ở v1.1)* · `02` §4.2 bảng chuyển trạng thái L689 · `06` §5.5 L1528 · `02` SCR-54 mục e, SCR-55 mục e · `07` §12.4 (EP-08-23, EP-08-24) · `05` §4.2 `TicketRecallCancelService`.
- **(b) Trích dẫn.** `02` L689: *"\| Chờ hiệu chỉnh \| Người gửi tự huỷ đơn \| Đã huỷ \| FR-53 \|"*. `06` L1528: *"REVISION_REQUESTED --> CANCELLED : người gửi tự huỷ"*. `07` §2: EP-08-23 *"Thu hồi đơn chưa bước nào được xử lý"*, EP-08-24 *"Đề nghị huỷ đơn đã qua ít nhất một bước"* — nút tương ứng ở `02` SCR-54 đòi `status = PENDING`. `02` SCR-55 nút **Huỷ**: *"Có thay đổi chưa lưu → MSG-70 · Về SCR-53 hoặc SCR-54"* — chỉ là đóng biểu mẫu.
- **(c) Phân tích.** Chuyển tiếp có ở hai tài liệu thiết kế nhưng không có nút, không có điểm cuối, không có service. `01` FR-53 — căn cứ mà `02` L689 dẫn — **không có kịch bản tự huỷ**. Code theo `07` sẽ không bao giờ sinh chuyển tiếp này; kiểm thử máy trạng thái viết theo `06` sẽ đòi nó.
  - *(bổ sung v1.1)* Bản 1.0 chưa đọc `02` §3: chính **UC-F08 luồng thay thế A2** L510 thiết kế việc này — *"Người gửi quyết định huỷ thay vì sửa · Đơn chuyển sang đã huỷ, thông báo cho người đã yêu cầu hiệu chỉnh"*. Tức là `02` Phần I nói có ở **hai** chỗ, Phần II và `07` bỏ sót. Thêm một hệ quả bản 1.0 chưa thấy: ở `REVISION_REQUESTED` người gửi **không** thu hồi được (EP-08-23 đòi `PENDING`), **không** đề nghị huỷ được (EP-08-24 đòi `PENDING`) — không có A2 thì lối ra duy nhất là gửi lại.
- **(d) Tệp sửa.** Phương án (A): `02` SCR-55 → `07` §12.4 → `05` §4.2. Phương án (B): `02` §3.10, §4.2 → `06` §5.5.
- **(e) Nội dung sửa.** **Đề xuất đổi ở v1.1 — (A) giữ**, vì hành vi đã được thiết kế ở UC-F08 A2 nên đây là nối nốt chuỗi chứ không phải thêm chức năng, và bỏ nó thì người gửi kẹt: `02` SCR-55 thêm nút *Huỷ đơn* *(việc giao diện)*; `07` thêm một điểm cuối `TICKET_CREATE ⚙ OWNER` — đơn `REVISION_REQUESTED` → `CANCELLED`, các bước chưa xử lý → `SKIPPED`, ghi `CANCEL`, báo người đã yêu cầu hiệu chỉnh; `05` §4.2 ghi vào `TicketRecallCancelService`. Phương án (B) — gỡ: xoá A2 L510, dòng L689 ở `02` §4.2 và cạnh L1528 ở `06` §5.5. → **§9 câu 1**.

#### `AU-03` · CAO · Lượt 4 — `ACTIVE → TERMINATED` có ở giao diện và API, không có ở máy trạng thái

- **(a) Vị trí.** `02` SCR-15 mục e L3992 · `07` EP-03-16 L943 · `06` §5.1 L1457–1458 · `02` §4.1 sơ đồ.
- **(b) Trích dẫn.** `02` L3992: *"\| **Chấm dứt** \| `status IN (ACTIVE, SUSPENDED, EXPIRED)` \|"*. `07` L943: *"Chỉ nhận ba chuyển tiếp **có thật của `06` §5.1**: … `ACTIVE`/`SUSPENDED`/`EXPIRED → TERMINATED`"*. `06` L1457–1458: chỉ *"SUSPENDED --> TERMINATED"*, *"EXPIRED --> TERMINATED"*. `02` §4.1 vẽ *"chấm dứt"* chỉ từ TẠM KHOÁ và HẾT HẠN.
- **(c) Phân tích.** `02` Phần I và Phần II nói khác nhau; `07` theo Phần II nhưng lại ghi là theo `06`. `01` FR-03 không giới hạn trạng thái nguồn của *chấm dứt*.
- **(d) Tệp sửa.** `02` §4.1 → `06` §5.1 → `07` L943 *(chỉ câu dẫn chiếu)*.
- **(e) Nội dung sửa.** **Đề xuất giữ hành vi của `02` Phần II và `07`**: thêm cạnh `ACTIVE --> TERMINATED : chấm dứt` vào `06` §5.1 *(sửa `tpl` của `06`)* và vào sơ đồ `02` §4.1; `07` không đổi. Nếu muốn buộc tạm khoá trước khi chấm dứt thì làm ngược lại: bỏ `ACTIVE` ở `02` L3992 và `07` L943. → **§9 câu 2**.

#### `AU-04` · CAO · Lượt 4 — Đối soát tay hoá đơn: ba tài liệu, ba tập trạng thái

- **(a) Vị trí.** `02` SCR-18 mục e L4182 · `07` EP-03-30 L992, L995 · `07` §7.9 dòng *Số tiền lệch* L1106 · `06` §5.3 L1489 · `06` §5.4 L1508.
- **(b) Trích dẫn.** `02` L4182: *"Đánh dấu đã thu thủ công \| Khi `status IN (PENDING, FAILED)`"*. `07` L992: *"Không ở `PENDING`/`PROCESSING`/`FAILED` → 422 `MSG-67`"*. `07` L1106: *"Giao dịch `SUSPICIOUS`, **hoá đơn giữ `PROCESSING`**, không gia hạn"*. `06` §5.3: chỉ *"PROCESSING --> PAID : IPN hợp lệ"* — không có cạnh chuyển tay nào. `06` L1508: *"SUSPICIOUS --> FAILED : SA xác nhận sai"*.
- **(c) Phân tích.** Hai ca thật sự cần đối soát tay — cổng không gọi ngược *(`02` UC-A05 E4)* và số tiền lệch *(E2)* — đều để hoá đơn ở `PROCESSING`; `02` lại chặn đúng trạng thái đó. `06` không vẽ cạnh chuyển tay. Cạnh `SUSPICIOUS → FAILED` của `06` không có nút ở SCR-18 và không có điểm cuối.
- **(d) Tệp sửa.** `02` SCR-18 → `06` §5.3, §5.4.
- **(e) Nội dung sửa.** `02` L4182 → `status IN (PENDING, PROCESSING, FAILED)`, khớp `07`. `06` §5.3 thêm cạnh `PENDING/PROCESSING/FAILED --> PAID : SA đối soát tay · SCR-18`. Với `SUSPICIOUS → FAILED`, **đề xuất gỡ** khỏi `06` §5.4 — giao dịch nghi vấn chỉ kết thúc bằng `SUCCESS` khi SA đánh dấu đã thu, hoặc ở nguyên làm bằng chứng. → **§9 câu 3**.

#### `AU-05` · CAO · Lượt 4 — *Khoá tài khoản* là `LOCKED` hay `INACTIVE`?

- **(a) Vị trí.** `06` §5.10 L1607–1609 · `02` SCR-35-M1 L5470 · `02` SCR-35 mục e L5431 · `07` EP-05-27 L1225, bảng lỗi L1443 · `01` FR-25 L346 · `02` §9.1 `UserStatus`.
- **(b) Trích dẫn.** `06`: *"ACTIVE --> LOCKED : Tenant Admin khoá · FR-25"*, *"ACTIVE --> INACTIVE : nghỉ việc"*. `02` L5470, kết quả biến thể Khoá: *"`users.status = INACTIVE`"*. `07` L1225: *"`{ "targetStatus": "INACTIVE", "reason": "…" }` — `reason` bắt buộc 5–500 khi khoá"*. `02` L5431: *"Mở khoá tài khoản \| `USER_LOCK` **và** `status IN (INACTIVE, LOCKED)`"*. `01` FR-25: *"Khoá tài khoản **khi nhân viên nghỉ việc**"*. `07` EP-05-30 xoá mềm cũng đặt `status = INACTIVE`.
- **(c) Phân tích.** `01` coi *khoá* và *nghỉ việc* là một; `02`, `07` ghi *khoá* thành `INACTIVE`; `06` tách *khoá* (`LOCKED`) khỏi *nghỉ việc* (`INACTIVE`). Không màn, không điểm cuối nào đặt `LOCKED` → giá trị này trong CHECK, trong bộ lọc SCR-35 và trong lỗi 403 `MSG-12` của `07` L1443 là **trạng thái không tới được**. `INACTIVE` lại mang hai nghĩa *(khoá, xoá mềm)*.
- **(d) Tệp sửa.** `01` FR-25 → `02` SCR-35, SCR-35-M1 → `06` §5.10 → `07` EP-05-27.
- **(e) Nội dung sửa.** **Đề xuất**: khoá do Tenant Admin = `LOCKED` *(đúng `06`)*; xoá mềm = `INACTIVE` + `deleted_at`. `02` L5470 → `users.status = LOCKED`; nút *Mở khoá* ở SCR-35 → `status = LOCKED`; `07` EP-05-27 `targetStatus` ∈ `LOCKED` · `ACTIVE`; `01` FR-25 sửa mô tả *"khoá tài khoản — tạm ngừng truy cập, ví dụ khi nhân viên nghỉ việc"*. Phương án khác: bỏ hẳn `LOCKED` khỏi enum *(`02` §9.1, `06` CHECK, bộ lọc SCR-35)* và sửa `06` §5.10. → **§9 câu 4**.

#### `AU-06` · CAO · Lượt 4, 8 — Dọn nhật ký quá 12 tháng trái `BR-52` và lời hứa của `07`

- **(a) Vị trí.** `01` BR-52 L599 · `01` NFR-17 L711 · `01` NFR-42 L771 · `04` §8.1 L1533 · `06` §10 L2248 · `07` EP-03-17 L952.
- **(b) Trích dẫn.** BR-52: *"Nhật ký là bảng **chỉ ghi thêm — không sửa, không xoá** … Áp dụng cho **cả ba loại**: nhật ký phê duyệt của đơn, nhật ký nền tảng, nhật ký trong tenant"*. NFR-17: *"**0** chức năng cho phép sửa hoặc xoá bản ghi nhật ký, kể cả với tài khoản quản trị cao nhất"*. NFR-42: *"≥ 12 tháng; quá hạn mới được dọn"*. `06` L2248: *"Tác vụ tháng: **xoá dòng hai bảng nhật ký quá 12 tháng** … Không bao giờ chạm `ticket_approval_logs`"*. `07` L952: *"ghi `system_audit_logs` `DATA_DELETE` — **dòng nhật ký này không bao giờ bị xoá** (`BR-52`)"*.
- **(c) Phân tích.** `01` tự mâu thuẫn: BR-52, NFR-17 cấm xoá nhật ký nền tảng và nhật ký tenant; NFR-42 cho dọn. `06` hiện thực NFR-42 mà không loại trừ dòng nào ngoài nhật ký phê duyệt, nên dòng `DATA_DELETE` — bằng chứng đã xoá dữ liệu một doanh nghiệp — sẽ mất sau 12 tháng, trái `07` L952. Dòng `LOG_PURGE` cũng bị dọn ở lần chạy sau.
- **(d) Tệp sửa.** `01` BR-52, NFR-17 → `06` §10 *(sửa `tpl2.md`)* → `07` L952 nếu cần.
- **(e) Nội dung sửa.** `01` BR-52 thêm: *"…ngoại trừ tác vụ dọn theo NFR-42 đối với nhật ký nền tảng và nhật ký tenant, luôn để lại dòng `LOG_PURGE`"*; NFR-17 nói rõ *"chức năng người dùng gọi được"*. `06` §10 L2248 thêm: *"**không xoá** các dòng `DATA_DELETE`, `RESTORE`, `LOG_PURGE`, `SECURITY_ALERT`"* *(danh sách giữ vĩnh viễn)*. → **§9 câu 5**.

#### `AU-07` · CAO · Lượt 3 — Tenant Admin xem hợp đồng và hoá đơn: có API, không có màn

- **(a) Vị trí.** `07` §2 L335–337 (EP-03-50, EP-03-51, EP-03-52), §7.7 L1056 · `02` §13.2 SCR-16, SCR-17, SCR-18 · `02` SCR-19 L4309, L4375 · `02` §12.3 sitemap tenant.
- **(b) Trích dẫn.** `07` L336: *"EP-03-51 \| `GET` \| `/api/t/billing/invoices` \| Tenant Admin xem hoá đơn của chính doanh nghiệp \| TENANT_ADMIN \| FR-05 \| **SCR-17**"*. `02` §13.2: SCR-16, SCR-17, SCR-18 — Role **SA**. `02` L4309: *"Mở bằng liên kết có mã hợp lệ trong thư MAIL-08, hoặc **từ mục *Hoá đơn* trong khu quản trị tenant**"*.
- **(c) Phân tích.** Ba điểm cuối phạm vi tenant truy vết về ba màn **chỉ dành cho System Admin** — đúng dạng *"vai trò lệch quyền"* của đề bài, dù bản thân điều kiện `TENANT_ADMIN` là quyết định có chủ đích ở `07` §16.5. Màn phía tenant mà `02` SCR-19 nhắc tới **không có mã SCR và không có trong sitemap**, nên không có đặc tả để dựng giao diện, và phép kiểm phân quyền sẽ báo *"màn SA gọi điểm cuối tenant"*.
- **(d) Tệp sửa.** `02` §13, §14 *(màn hình)* → `07` cột SCR của EP-03-50 → 52.
- **(e) Nội dung sửa.** **[BỔ SUNG BẮT BUỘC — FR-06 *"Tenant Admin thanh toán hoá đơn"*, FR-05 kịch bản 1]** `02` cấp mã **SCR-66** *Hợp đồng và hoá đơn của doanh nghiệp* *(Tenant Admin)* hoặc chỉ ra màn Tenant Admin hiện có sẽ chứa mục này; `07` đổi cột SCR của ba điểm cuối sang mã đó. Vì là màn hình → **đề xuất ghi thành việc giao diện số 13, chờ Figma**. → **§9 câu 6**.

#### `AU-08` · CAO · Lượt 2 — Nguồn ngôn ngữ mặc định cho người dùng mới

- **(a) Vị trí.** `02` SCR-36 mục d L5534 · `02` SCR-02 mục d L3085 · `06` §1 mục 8 L152 · `06` §3 `tenant_settings.default_language` L902 · `07` §8.5 L1217 · `02` SCR-37 · `07` §8.8 EP-05-39.
- **(b) Trích dẫn.** `02` L5534: *"Ngôn ngữ giao diện \| … \| ✅ \| … \| **`tenants.default_language`** \| `users.language`"* *(cột Mặc định trỏ vào Master)*. `06` L152: *"`tenants.default_language` và `tenant_settings.default_language` — **Không phải trùng lặp** — cột Master là ngôn ngữ **thư nền tảng gửi doanh nghiệp**"*. `06` L902: `tenant_settings.default_language` *"Ngôn ngữ mặc định cho **người dùng mới** của tenant"*. `07` L1217: *"`language` mặc định `tenant_settings.default_language`"*. `02` SCR-37 chỉ ba trường: logo, màu, tên hiển thị; `07` EP-05-39 chỉ nhận `primaryColor`, `displayName`.
- **(c) Phân tích.** `02` lấy mặc định từ cột Master *(ngôn ngữ thư nền tảng)*, `06` và `07` từ cột Tenant. Cột Tenant **không có màn, không có điểm cuối nào ghi** — chỉ seed `'vi'` *(`06` §9)* — nên luôn là `vi`. CH-15 đã chốt *"ngôn ngữ mặc định"* thuộc `tenant_settings`.
- **(d) Tệp sửa.** `02` SCR-36, SCR-02 → *(nếu cho sửa)* `02` SCR-37 + `07` EP-05-39.
- **(e) Nội dung sửa.** `02` L5534 và L3085: cột Mặc định → `tenant_settings.default_language`. Còn cột có sửa được không: **có** → SCR-37 thêm ô *Ngôn ngữ mặc định*, EP-05-39 thêm `defaultLanguage` *(việc giao diện)*; **không** → `06` §3 ghi rõ *"cố định `vi` ở phiên bản này"*. → **§9 câu 7**.

#### `AU-09` · TRUNG BÌNH · Lượt 7 — Hoá đơn có thể kẹt ở `PROCESSING`

- **(a) Vị trí.** `07` EP-03-54 L1076 · `06` §5.3 · `04` §7.1 L1450 *(E5)* · `07` §7.9 dòng *Giao dịch thất bại*. *(bổ sung v1.1)* `04` §2.3 L200 *"hoá đơn giữ `PENDING`"* · §6.2.8 L1242 *"hoá đơn GIỮ trạng thái Chờ thanh toán"* · §7.6 L1494 *"Hoá đơn giữ trạng thái chờ"* — `02` UC-A05 E5 L568 cũng *"hoá đơn giữ nguyên trạng thái chờ"*.
- **(b) Trích dẫn.** `07` L1076: *"hoá đơn phải `PENDING` hoặc `FAILED` → … ghi `payment_transactions` `INITIATED` → **hoá đơn `PROCESSING`** → … `vnp_ExpireDate` = 15 phút"*. `06` §5.3: không có cạnh rời `PROCESSING` ngoài IPN. `04` L1450: *"Thất bại hoặc huỷ → **hoá đơn giữ trạng thái chờ**, cho thanh toán lại (E5)"*. `07` §7.9: *"Giao dịch `FAILED`, **hoá đơn `FAILED`** — cho thanh toán lại"*.
- **(c) Phân tích.** Không tài liệu nào nói điều gì xảy ra khi đã qua `vnp_ExpireDate` mà không có IPN — ví dụ người dùng đóng trang cổng. Khi đó hoá đơn ở `PROCESSING`, EP-03-54 từ chối tạo liên kết mới, Tenant Admin không thanh toán lại được; chỉ còn đối soát tay, mà `02` còn chặn *(`AU-04`)*. Ngoài ra `04` E5 nói *"giữ trạng thái chờ"*, trái `06`/`07` là `FAILED`.
- **(d) Tệp sửa.** `06` §5.3 → `07` EP-03-54 → `04` §7.1.
- **(e) Nội dung sửa.** EP-03-54 nhận thêm `PROCESSING` khi giao dịch `INITIATED` gần nhất **đã quá `vnp_ExpireDate`** — đánh dấu giao dịch cũ `FAILED` trong cùng giao dịch CSDL; `06` §5.3 thêm cạnh `PROCESSING --> FAILED : quá hạn giao dịch, không có IPN`; `04` L1450, L200, L1242, L1494 và `02` UC-A05 E5 L568 → *"hoá đơn chuyển Thất bại, cho thanh toán lại"*. → **§9 câu 8**.

#### `AU-10` · TRUNG BÌNH · Lượt 6 — `MSG-64` dùng cho tình huống khác nghĩa

- **(a) Vị trí.** `07` §7.2 EP-03-14 L878, EP-03-15 L879, EP-03-16 L943 · `02` §15.7 MSG-64.
- **(b) Trích dẫn.** `02` MSG-64: *"Khởi tạo doanh nghiệp thất bại ở bước **{tên bước}**: {lý do cụ thể}. Dữ liệu dở dang đã được đánh dấu…"*. `07` L878: *"Tenant không ở `PROVISION_FAILED` → 422 `MSG-64`"*; L943: *"Chuyển tiếp khác → **422 `MSG-64`**"*.
- **(c) Phân tích.** Bấm *chạy lại* khi tenant đã chạy xong, hoặc *mở khoá* một tenant đang hoạt động, người dùng sẽ đọc *"Khởi tạo thất bại ở bước {tên bước}"* — sai tình huống, và `{tên bước}` không có giá trị. Trái `NFR-27` *(nêu đúng nguyên nhân)*.
- **(d) Tệp sửa.** `02` §15 *(nếu cấp mã mới)* → `07` *(`apispec.py` hoặc `tpl_m03.md`)*.
- **(e) Nội dung sửa.** Cấp một mã mới kiểu *"Doanh nghiệp **{tên}** đang ở trạng thái **{trạng thái}** nên không thực hiện được thao tác này. Tải lại trang để xem trạng thái mới."*. Nhóm §15.7 đã kín `MSG-60` → `MSG-69`, nên chọn chỗ trống theo quy ước §15. Trả **409** vì đây là trạng thái đã đổi. → **§9 câu 9**.

#### `AU-11` · TRUNG BÌNH · Lượt 6 — `04` chưa có 429 do giới hạn tần suất

- **(a) Vị trí.** `04` §4.5 L485 · `04` §6.3.2 L1424 · `07` §1.4 dòng 429, §1.8 · `02` §15.2 MSG-17.
- **(b) Trích dẫn.** `04` L1424: *"**429** \| Vượt hạn mức gói, hoặc chống dò mật khẩu chặn tạm \| Rỗng \| `SCR-09` biến thể vượt hạn mức, **hoặc đếm ngược 15 phút**"*. `07` §1.4: *"429 \| … vượt giới hạn tần suất \| … **`MSG-17`** \| Có tiêu đề `Retry-After`"*. `02` MSG-17: *"Bạn thao tác quá nhanh. Vui lòng thử lại sau {N} giây. **Đếm ngược rồi tự bật lại nút**"* — dùng ở SCR-01…04, SCR-19.
- **(c) Phân tích.** `04` v1.3 đã thêm `503` theo `07` nhưng bỏ sót nhánh 429 mới. Bộ chặn Axios làm theo `04` sẽ đưa người bị giới hạn tần suất sang SCR-09, hoặc đếm ngược 15 phút, thay vì N giây theo `Retry-After`.
- **(d) Tệp sửa.** `04`.
- **(e) Nội dung sửa.** `04` §4.5 và §6.3.2 dòng 429 thêm *"… hoặc vượt giới hạn tần suất (`MSG-17`, `07` §1.8) → ở lại màn hiện tại, đếm ngược theo `Retry-After`"*; ghi rõ bộ chặn **phân nhánh theo `error.code`**, không chỉ theo mã HTTP.

#### `AU-12` · TRUNG BÌNH · Lượt 3 — SCR-34 đòi `ROLE_EDIT`, `01` và `07` cho `ROLE_VIEW`

- **(a) Vị trí.** `02` SCR-34 mục a, mục b L5290, mục f L5361 · `01` Phụ lục A.1 · `07` EP-05-17 L1196, EP-05-21.
- **(b) Trích dẫn.** `02`: *"SCR-34 · Quyền `ROLE_EDIT`"*, *"1. Đã đăng nhập; có `ROLE_EDIT`."*, *"Không có `ROLE_EDIT` \| SCR-09 với **MSG-30**"*. `01` A.1: *"`ROLE_VIEW` \| **Xem vai trò và tập quyền**"*. `07` §2: EP-05-17 `GET /api/t/roles/{id}` — `ROLE_VIEW`.
- **(c) Phân tích.** Người có `ROLE_VIEW` mà không có `ROLE_EDIT` gọi được API xem tập quyền nhưng **không mở được màn duy nhất hiển thị tập quyền** — SCR-33 chỉ là danh sách. Màn chặt hơn API và chặt hơn định nghĩa quyền ở `01`.
- **(d) Tệp sửa.** `02`.
- **(e) Nội dung sửa.** `02` SCR-34 mục a: *"Quyền `ROLE_VIEW` để xem, `ROLE_EDIT` để sửa"*; mục b.1: *"có `ROLE_VIEW`; chế độ sửa cần `ROLE_EDIT`"*; mục f: *"Chỉ có `ROLE_VIEW` → toàn bộ ô chỉ đọc"* *(theo khuôn SCR-36)*. `07` không đổi.

#### `AU-13` · TRUNG BÌNH · Lượt 4 — Bộ định thời chuyển kỳ hợp đồng không có trong kiến trúc

- **(a) Vị trí.** `07` §7.3 L979 · `06` §5.2 · `04` §8.1 L1533 · `04` §9.2 L1627.
- **(b) Trích dẫn.** `07` L979: *"`package_id` đổi khi kỳ mới bắt đầu — **bộ định thời hằng ngày của nền tảng chuyển kỳ tới hạn sang `ACTIVE`**"*. `06` §5.2: *"PENDING --> ACTIVE : tới start_date và đã thanh toán"*, *"ACTIVE --> EXPIRED : qua end_date"*. `04` L1533: *"**Năm việc**: thu hồi bể kết nối … · sao lưu hằng ngày"* — không có chuyển kỳ.
- **(c) Phân tích.** Tác vụ nền thứ sáu, kèm việc đổi `tenants.package_id` khi hạ gói, chỉ có ở `07`. Người làm kiến trúc và sơ đồ triển khai sẽ bỏ sót nó.
- **(d) Tệp sửa.** `04`, `03`.
- **(e) Nội dung sửa.** `04` §8.1 L1533 → *"Sáu việc: … · **chuyển kỳ hợp đồng tới hạn** (`06` §5.2, `07` §7.3)"* *(bảy việc nếu áp `AU-01`, tám nếu áp `AU-43`)*; `04` §9.2 L1627 thêm vào khối CRON. *(bổ sung v1.1)* `03` TD-07 L60 chỉ kể **bốn** tác vụ *"thu hồi bể kết nối, cảnh báo bước quá hạn, chụp số liệu sử dụng, dọn nhật ký quá hạn"* — thiếu cả sao lưu hằng ngày mà `04` có; kể đủ cùng lượt.

#### `AU-14` · TRUNG BÌNH · Lượt 5, 9 — `/actuator/metrics` không có trong danh mục điểm cuối

- **(a) Vị trí.** `03` §3.9 L373, RR-04 L472 · `04` §7.5 L1485 · `07` §1.1 L54, §2.
- **(b) Trích dẫn.** `03` L373: *"Spring Boot Actuator — `/actuator/health`, **`/actuator/metrics`**"*; RR-04: *"theo dõi `/actuator/metrics`"*. `04` L1485: *"Chỉ `/actuator/health` mở công khai; **các điểm cuối đo lường còn lại yêu cầu vai trò quản trị**"*. `07` L54: *"*Vận hành* \| `/actuator/health`"* — danh mục chỉ có EP-01-06.
- **(c) Phân tích.** `07` nhận là *"danh mục **đủ mọi** điểm cuối"* nhưng thiếu một điểm cuối mà `03` và `04` dùng để theo dõi RAM. *(sửa ở v1.1)* Bản 1.0 viết *"không rõ ai được gọi"* — sai: `07` EP-01-06 L802 ghi rõ *"Các điểm cuối đo lường khác của Actuator **tắt**, vì chúng lộ cấu hình nội bộ"*. Vậy `07` đã **quyết tắt**, `03` §3.9 và `RR-04` vẫn dựa vào nó để theo dõi RAM, còn `04` §7.5 cho mở với vai trò quản trị — ba tài liệu, hai hành vi.
- **(d) Tệp sửa.** `07` *(`apispec.py` + `tpl1.md`)* — hoặc `03`, `04` nếu quyết không mở qua HTTP.
- **(e) Nội dung sửa.** **Đề xuất theo quyết định đã có của `07`** *(tắt)*: `03` L373, RR-04 L472 đổi cách theo dõi RAM sang `docker stats` trên máy ảo; `04` L1485 bỏ vế *"các điểm cuối đo lường còn lại yêu cầu vai trò quản trị"*. Nếu muốn giữ đo qua HTTP thì làm ngược lại: `07` thêm **EP-01-07** `GET /actuator/metrics` — xác thực SA — và sửa L802.

#### `AU-15` · TRUNG BÌNH · Lượt 1 — Cây `f_ticket/` thiếu 3 thực thể

- **(a) Vị trí.** `05` §4.2 `entity/` L900–906 và `repository/` · `05` §2, §7.1 · `06` §7.
- **(b) Trích dẫn.** `05` §7.1 MOD-08: *"`tickets`, `ticket_steps`, `ticket_field_values`, `ticket_approval_logs`, `ticket_attachments`, `approval_delegations`, **`code_sequences`, `ticket_transfer_requests`, `ticket_cancel_requests`**"*. `05` §4.2 `entity/`: *Ticket · TicketStep · TicketFieldValue · TicketApprovalLog · TicketAttachment · ApprovalDelegation* — 6 lớp.
- **(c) Phân tích.** Cây duy nhất được *"chi tiết tới cấp tệp"* bỏ sót ba bảng thêm ở `06`. `TicketCodeGenerator` khoá dòng `code_sequences` nhưng không có thực thể; `TicketRequestController` không có thực thể để ghi.
- **(d) Tệp sửa.** `05`.
- **(e) Nội dung sửa.** `05` §4.2 thêm `CodeSequence.java`, `TicketTransferRequest.java`, `TicketCancelRequest.java` vào `entity/`, và ba `…Repository.java` tương ứng vào `repository/`.

#### `AU-16` · THẤP · Lượt 2 — Giới hạn tệp logo

- **(a)** `07` §1.10 L204 · `07` §8.8 EP-05-40 L1332 · `02` SCR-37 mục d.
- **(b)** `07` L204: *"Ảnh đại diện, logo: `jpg`, `jpeg`, `png` ≤ 2 MB"*. `07` L1332: *"`png`, `jpg`, `jpeg`, `svg`; ≤ 1 MB; cạnh dài ≤ 1024 px"*. `02` SCR-37: *"`png`, `jpg`, `jpeg`, `svg`; ≤ 1 MB"*.
- **(c)** `07` tự lệch: bảng quy ước chung sai cho logo, trong khi đặc tả chi tiết đúng với `02`.
- **(d)** `07` *(`tpl1.md`)*.
- **(e)** §1.10 tách thành *"Ảnh đại diện: `jpg`, `jpeg`, `png` ≤ 2 MB · logo: `png`, `jpg`, `jpeg`, `svg` ≤ 1 MB, cạnh dài ≤ 1024 px"*.

#### `AU-17` · THẤP · Lượt 6 — Hai mã thông báo trả khác quy ước §1.4

- **(a)** `07` §1.4 · EP-08-45 L1961 · EP-07-16 L1595. *(bổ sung v1.1)* EP-08-04 L1771 · EP-08-05 L1772 · EP-03-39 L1022 · EP-03-40 L1023 · EP-03-41 L1039.
- **(b)** `07` §1.4: *"409 \| … \| `MSG-96`, `MSG-97`, **`MSG-104`**, `MSG-105`"*; *"422 \| Vi phạm quy tắc nghiệp vụ \| Mã riêng của quy tắc — **`MSG-60` → `MSG-113`**"*. EP-08-45: *"**422 `MSG-104`**"*. EP-07-16: *"**400 `MSG-93`** khi gửi `null` cho bước có thể nhiều người"*.
- **(c)** Cùng một mã, hai mã HTTP. Bộ chặn phía trình duyệt phân nhánh theo mã HTTP *(`04` §6.3.2)* sẽ xử lý khác nhau. *(bổ sung v1.1)* Đo lại toàn bộ cặp HTTP ↔ MSG ở văn xuôi §4 → §14 *(Phụ lục D)*: `MSG-104` là mã **duy nhất** trả hai mã HTTP, ở **ba** điểm cuối — EP-08-04 *"Trạng thái khác → 422 `MSG-104` · 409 `MSG-104` lệch `version`"*, EP-08-05, EP-08-45. `MSG-55`, `MSG-56` *(nhóm 50–59)* trả 422 ở EP-03-39 → 41 trong khi §1.4 khai dải 422 là `MSG-60` → `MSG-113`. Danh mục `apispec.py` cũng lệch văn xuôi: EP-08-45 không khai lỗi nào.
- **(d)** `07`.
- **(e)** EP-08-04 *(vế trạng thái)*, EP-08-05, EP-08-45 → mã mới của §9 câu 9 *(`AU-32`)*, để `MSG-104` chỉ còn 409; EP-07-16 → **422** `MSG-93`; §1.4 dòng 422 → *"`MSG-55`, `MSG-56`, `MSG-60` → `MSG-113`"*. Sửa ở `apispec.py` và `tpl_m08.md`, `tpl_m07.md`, `tpl_m03.md`, `tpl1.md`.

#### `AU-18` · THẤP · Lượt 9 — `04` đếm mã MSG theo số cũ

- **(a)** `04` §6.3.3 quy tắc 2 L1431 · *(bổ sung v1.1)* `03` TD-41 L90. **(b)** `04`: *"kho thông báo có **93** mã cấp phát, **91** còn hiệu lực"*; `03` TD-41: *"**93** mã `MSG-*` (**91** còn hiệu lực)"*; `02` v2.7 §15: **97**/**95**. **(c)** `03` v2.4 và `04` v1.3 đồng bộ với `07` nhưng bỏ sót con số này. **(d)** `03`, `04`. **(e)** → *"97 mã cấp phát, 95 còn hiệu lực"* ở cả hai; `03` TD-41 đếm lại số chuỗi cần dịch.

#### `AU-19` · THẤP · Lượt 9 — Dẫn chiếu tới `02` §7 đã thay

- **(a)** `03` L59, L197 · `04` L1344, L1377, L1693 · `07` L121.
- **(b)** `03` L197: *"ánh xạ tập trung mã lỗi của `02-specification.md` **§7.1**"*. `04` L1344: *"**Trạng thái:** `02-specification.md` §7.1 đã chốt mã lỗi HTTP … nhưng **chưa định nghĩa hình dạng thân phản hồi**"*. `02` §7 v2.7 chỉ còn bảng trỏ sang `07`.
- **(c)** Người đọc theo dẫn chiếu tới một mục rỗng. Câu *Trạng thái* của `04` §6.3 đã sai từ khi `07` §1.3 chốt envelope. *(`07` L56, L1097 nhắc `02` §7.3, §7.4 như lịch sử — đúng, giữ.)*
- **(d)** `03`, `04`, `07`.
- **(e)** `02 §7.1` → `07` §1.4 *(mã lỗi)* / §1.5 *(phân trang)*; `02 §7.3` → `07` §7.9; `04` §6.3 bỏ đoạn *Trạng thái* hoặc viết *"đã chốt ở `07` §1.3"*; `07` L121 cột căn cứ → *"`02` §7.1 (v2.6)"*.

#### `AU-20` · THẤP · Lượt 9 — `04` §10 chưa đánh dấu 4 mục đã xử lý

- **(a)** `04` §10 bảng, mục 3 → 6.
- **(b)** Mục 1, 2: *"✅ Đã chốt ở `07`…"*. Mục 3: *"Trung bình"*; mục 4: *"Thấp — đã chốt tại tài liệu này"*; mục 5: *"Thấp — đây là quyết định có chủ đích"*. `03` L303: *"**Header bảo mật bắt buộc** *(bổ sung v2.2, `04` §10 mục 3)*"*; `03` L597–598: ADR-15 nơi lưu `localStorage` và *"Vì sao không có refresh token"* *(`04` §10 mục 4, 5)*. Mục 6: cột `users.privacy_notice_ack_at` đã có từ `02` v2.6, màn hình chờ Figma.
- **(c)** Bảng đề xuất trông như còn 4 việc mở, trong khi 3 việc đã xong và 1 việc đã chuyển sang nhóm giao diện.
- **(d)** `04`.
- **(e)** Mục 3, 4, 5: *"✅ Đã áp ở `03` v2.2 — §3.7 / ADR-15"*; mục 6: *"✅ cột ở `06` v1.1 — màn hình là việc giao diện 11"*.

#### `AU-21` · THẤP · Lượt 9 — `02` tự nói ngược về mã màn hình còn trống

- **(a)** `02` SCR-50 dòng ID L6761 · SCR-65 L5678.
- **(b)** L6761: *"Mã màn hình tiếp theo còn trống **vẫn là SCR-65**"*. L5678: *"Mã tiếp theo còn trống: **`SCR-66`**"*.
- **(c)** SCR-65 đã cấp ở v2.2; câu ở SCR-50 viết từ v2.1 và bị sót. *(`CLAUDE.md` cũng ghi `SCR-65` — ngoài phạm vi, xem §9.3.)*
- **(d)** `02`. **(e)** L6761 → *"… là **SCR-66**"*.

#### `AU-22` · THẤP · Lượt 9 — Ghi chú cũ ở `06` §3 về `02` §6.3.18

- **(a)** `06` §3.3 bảng `tickets` dòng `status` L1066 — sinh từ `docs/tools/db06/dbspec.py` L495.
- **(b)** *"7 giá trị, **có `RECALLED`** theo CH-17 — **`02` §6.3.18 còn liệt kê 6**"*. `02` L1590: *"… **`RECALLED`** — 7 giá trị, khớp §9.1 và máy trạng thái §4.2"*.
- **(c)** `02` v2.6 đã thêm `RECALLED`; ghi chú của `06` lạc hậu. **(d)** `06` *(sửa `dbspec.py`, chạy `gen06.py`, `build06.py`)*. **(e)** Bỏ vế *"— `02` §6.3.18 còn liệt kê 6"*.

#### `AU-23` · THẤP · Lượt 9 — SCR-36 mục h đếm thiếu popup

- **(a)** `02` SCR-36 mục h L5575. **(b)** *"Đi tới SCR-35, SCR-31-M1, **và ba popup SCR-36-M1 → M3**"*; SCR-36 có 5 popup, M4 và M5 thêm ở v2.2. **(c)** Cùng loại với việc giao diện 8 *(§13.3 thiếu hai dòng M4, M5)*. **(d)** `02`. **(e)** → *"năm popup SCR-36-M1 → M5"* — làm cùng lượt việc giao diện 8.

#### `AU-24` · THẤP · Lượt 9 — Dòng *Trạng thái* ở bảng đầu tệp

- **(a)** L10 của `01`, `03`, `04`, `05`, `06`.
- **(b)** `03`, `04`, `05`: *"`Approved` 23/09/2026"*; `06`: *"`Approved` 28/09/2026"*; `01`: *"duyệt ngày 18/09/2026"* — trong khi `01` v1.5, `03` v2.4, `04` v1.3, `05` v1.3, `06` v1.4 được duyệt ngày 29/09/2026. `02` L11 thì đã ghi đủ: *"… · v2.7 duyệt cùng `07-api-specification.md` ngày 29/09/2026"*.
- **(c)** Người đọc không biết bản hiện tại đã qua duyệt hay chưa. **(d)** `01`, `03`, `04`, `05`, `06` *(`06` sửa ở `tpl1.md`)*. **(e)** Theo mẫu `02` L11: *"… · v1.x duyệt 29/09/2026 cùng `07`"*.

#### `AU-25` · THẤP · Lượt 4 — Sơ đồ ASCII `02` §4.1 nối sai một nhánh

- **(a)** `02` §4.1 sơ đồ. **(b)** Dòng *"│ HẾT HẠN  ├───────────────┘"* nối vào nhánh *"chạy lại"* đi xuống từ KHỞI TẠO LỖI; `06` §5.1: *"PROVISION_FAILED --> PROVISIONING : chạy lại"*. **(c)** Đọc hình sẽ hiểu *chạy lại* đưa tenant sang HẾT HẠN. **(d)** `02`. **(e)** Vẽ lại nhánh *chạy lại* trỏ về ĐANG KHỞI TẠO, cùng lượt `AU-03`.

#### `AU-26` · THẤP · Lượt 9 — Một khái niệm hai tên, một tên bốn nghĩa

- **(a)** `01` §3.1 L212 · `01` BR-43, BR-86, FR-39 · `02` · `06` · `07`.
- **(b)** `01` L212: *"**Luật phân công** (assignment rule) — Quy tắc chọn ra một người xử lý khi một bước giải ra nhiều hơn một ứng viên"*; BR-43: *"**Luật chọn** *(FR-39 chiều 2)*"*. `06`, `07` dùng *luật chọn*; `02` dùng *luật phân công* 39 lần, *luật chọn* 22 lần. *Thu hồi* dùng cho: thu hồi đơn *(`RECALLED`)*, thu hồi mẫu đơn *(`archive_reason = WITHDRAWN`)*, thu hồi bể kết nối, và *"mã thông báo không thu hồi được"*.
- **(c)** Thuật ngữ gốc ở `01` §3.1 khác với thuật ngữ `01` dùng trong thân. *Luật phân công* còn là tên màn đã loại *(SCR-50 *"Luật phân công mặc định theo đơn vị"*)*. Chi tiết ở §7.
- **(d)** `01` §3.1 → `02` *(khi sửa Phần II)*.
- **(e)** `01` §3.1 đổi mục thành *"**Luật chọn** (assignment rule — trước v1.1 gọi là *luật phân công*)"*. Với *thu hồi*: giữ cho đơn; mẫu đơn → *"rút khỏi sử dụng"*; bể kết nối → *"giải phóng"*; mã thông báo → *"vô hiệu hoá"*.

#### `AU-27` · THẤP · Lượt 4 — Trần 9999 mã đơn không có lỗi tương ứng

- **(a)** `02` §5.6 L1017, §6.3.25b L1716 · `06` CHECK `ck_code_sequences_last` · `07` EP-08-07 bảng lỗi · `01` BR-84.
- **(b)** `02` L1716: *"Trần 9999 = 4 chữ số của BR-49 — **vượt thì báo lỗi** thay vì sinh mã sai định dạng"*. `07` EP-08-07 bảng lỗi chỉ có 400 `MSG-58`, 409 `MSG-104`, 429 `MSG-42`…. `01` BR-84 gói Doanh nghiệp: *"**10.000** đơn/tháng"*.
- **(c)** Trần 9999 tính cho **một mẫu đơn trong một tháng**, còn hạn mức gói lớn nhất là 10.000 đơn/tháng — một doanh nghiệp dồn hết vào một mẫu đơn sẽ chạm trần. Khi đó CHECK vi phạm rơi xuống 500 `MSG-59`, trái `NFR-27`. Xác suất trong phạm vi thử nghiệm gần 0.
- **(d)** `07`. **(e)** EP-08-07 thêm dòng *"422 — mẫu đơn đã dùng hết 9.999 số của tháng"* kèm một mã MSG; hoặc ghi rõ ở §12.0 là **chấp nhận** vì ngoài quy mô.

#### `AU-28` · THẤP · Lượt 5, 9 — `03` §3.10 đếm cột theo `06` bản cũ

- **(a)** `03` §3.10.1 L389 · §3.10.2 L395 · `06` v1.4 §3.2.1 · changelog `06` v1.4.
- **(b)** `03` L389: *"**41 thực thể** · **445 cột** · 74 khoá ngoại · 96 ràng buộc `CHECK`"*; L395: *"Đếm trên **445 cột của 41 bảng**"*. `dbspec.py` hiện có **446** cột — `06` v1.4 thêm `system_admins.must_change_password`.
- **(c)** `03` v2.4 đồng bộ với `07` nhưng không đếm lại sau khi `06` lên v1.4 cùng ngày. Bảng đếm kiểu dữ liệu ở §3.10.2 lệch một cột `BOOLEAN`.
- **(d)** `03`.
- **(e)** §3.10.1 → *"446 cột"*; §3.10.2 đếm lại trên 446 cột.

#### `AU-29` · TRUNG BÌNH · Lượt 6 — Bốn mã MSG mới của `02` v2.7 chưa vào đặc tả màn nào

- **(a) Vị trí.** `02` §15.2 MSG-17 L8252 · §15.6 MSG-58 L8305, MSG-59 L8306 · §15.9 MSG-113 L8375 · `02` §13.4 khuôn CRUD mục *f* L2860 · `02` §14 SCR-01 → SCR-04, SCR-19, SCR-40-M1, SCR-46-M1 · `07` §1.4, §1.8.
- **(b) Trích dẫn.** `02` MSG-17: *"Bạn thao tác quá nhanh. Vui lòng thử lại sau {N} giây." Đếm ngược rồi tự bật lại nút (v2.7) · Dùng ở SCR-01, SCR-02, SCR-03, SCR-04, SCR-19"*. MSG-113: *"… Dùng ở SCR-40-M1, SCR-46-M1"*. MSG-58 *"Mọi biểu mẫu"*, MSG-59 *"Mọi màn hình"*. `02` §13.4 L2860: *"**Lỗi tải dữ liệu** | MSG-50 kèm nút Thử lại"* — không có dòng lỗi ghi. Đếm bằng script: số lần 4 mã này xuất hiện trong `02` Phần II **ngoài §15** = **0**.
- **(c) Phân tích.** `02` v2.7 thêm 4 mã vào §15 nhưng không thêm vào mục *f* *(trường hợp lỗi)* của màn nào, cũng không vào khuôn chuẩn §13.4 mà 17 màn rút gọn dẫn chiếu. Người dựng SCR-02 theo đặc tả màn sẽ không làm đếm ngược theo `Retry-After`; SCR-40-M1 không biết hiện `MSG-113` khi điểm cuối xuất bản từ chối. *Cùng lượt đo:* cột *Dùng ở* của §15 còn 3 chỗ trỏ vào màn không nhắc mã *(`MSG-51`, `MSG-64` → SCR-15; `MSG-26` → SCR-05 rút gọn)* — nhỏ, sửa cùng lượt.
- **(d) Tệp sửa.** `02` Phần II. Chạy lại lệnh đối soát của `CLAUDE.md`.
- **(e) Nội dung sửa.** SCR-01, 02, 03, 04, 19 mục *f*: thêm dòng *"Vượt giới hạn tần suất → MSG-17, đếm ngược theo `Retry-After`, khoá nút"*. SCR-40-M1, SCR-46-M1: *"Máy chủ từ chối xuất bản → MSG-113 kèm danh sách mục chưa đạt"*. §13.4 mục *f*: thêm *"Lỗi dữ liệu nhập → MSG-58 kèm lỗi từng ô"* và *"Lỗi khi ghi → MSG-59 kèm mã tham chiếu"*.

#### `AU-30` · CAO · Lượt 7 — `04` còn vẽ cổng thanh toán gọi ngược bằng POST

- **(a) Vị trí.** `04` §2.1 L164 · §2.3 L200 · §3.1 L264 · §6.2.8 L1227 · §9.2 L1632 · `07` §2 L341, §7.9 L1097 · `02` §7 L1964.
- **(b) Trích dẫn.** `04` L164: *"VNP -->|Gọi ngược kết quả IPN · HTTPS POST · BR-10| SYS"*; L200: *"HTTPS — chuyển hướng đi, `POST` gọi ngược về"*; L1227: *"VN->>PC: POST IPN — không cần đăng nhập"*. `07` L1097: *"**Vì sao GET.** Tài liệu tích hợp của VNPay quy định máy chủ cổng gọi địa chỉ IPN bằng **GET, tham số trên chuỗi truy vấn**. `02` §7.3 ghi POST — sai"*. `02` L1964 *(v2.7)*: *"IPN của cổng thanh toán gọi bằng **GET**, không phải POST"*.
- **(c) Phân tích.** Phiên 7 sửa `02` và chốt ở `07`, nhưng `04` v1.3 còn năm chỗ POST — ba sơ đồ C4, bảng hệ thống ngoài và sơ đồ tuần tự thanh toán. Người hiện thực tích hợp đọc `04` §7.1, §6.2.8 sẽ viết `@PostMapping`; cổng gọi GET vào sẽ nhận 405, **mọi IPN thất bại âm thầm**, hoá đơn kẹt `PROCESSING` và `FR-06` kịch bản 1 không đạt. Lỗi chỉ lộ ra khi chạy thật với sandbox.
- **(d) Tệp sửa.** `04`.
- **(e) Nội dung sửa.** Năm chỗ → *"GET"*; L200 → *"chuyển hướng đi, `GET` gọi ngược về, tham số trên chuỗi truy vấn"*; L1227 → *"VN->>PC: GET IPN · tham số vnp_* trên chuỗi truy vấn"*. Kết xuất lại sơ đồ bằng `check_mermaid.py`.

#### `AU-31` · TRUNG BÌNH · Lượt 5, 9 — `04` và `05` chưa theo `BR-88` v1.5 bốn ngoại lệ; MOD-01 thiếu dịch vụ phục hồi

- **(a) Vị trí.** `01` BR-88 L626 · `04` §1.4 bất biến 5 L134 · `04` §6.2.2 ghi chú L824 · `05` MOD-01 *Hỗ trợ* L111, *Giao diện công khai* L117–126 · `05` MOD-03 *KHÔNG làm* L203 · `07` §1.9 L196, EP-03-41 L1039, EP-03-17 L952.
- **(b) Trích dẫn.** `01` BR-88: *"Chỉ **bốn thao tác vòng đời** … khởi tạo tenant (FR-02), xoá dữ liệu tenant đã chấm dứt đủ 90 ngày (FR-03), nâng cấp cấu trúc dữ liệu (FR-08) và phục hồi từ bản sao (FR-09)"*. `04` L134: *"Không đường ghi nào từ phạm vi nền tảng vào Tenant DB **ngoài hai thao tác vòng đời**: khởi tạo tenant (`FR-02`) và nâng cấp cấu trúc (`FR-08`)"*. `04` L824: *"nó là **một trong hai ngoại lệ được ghi tường minh**"*. `05` L203: *"**Hai ngoại lệ vòng đời** `FR-02` và `FR-08` đều **uỷ thác cho MOD-01**"*. `05` L111 thì đã *"bốn thao tác"*. `05` giao diện MOD-01: `provisionDataArea`, `dropDataArea`, `migrate`, `currentVersion` — **không có phục hồi**. `07` EP-03-41: *"nạp vào vùng dữ liệu tenant → **xoá bể kết nối đang mở** của tenant đó"*.
- **(c) Phân tích.** Phiên 7 sửa `BR-88` và `05` L111 nhưng bỏ sót ba câu — trong đó có **bất biến kiến trúc số 5** mà *"mọi phần sau phải tôn trọng"*. Người đọc `04` §1.4 sẽ coi EP-03-17 và EP-03-41 là vi phạm bất biến. Thêm nữa, `05` L203 nói ngoại lệ vòng đời *"uỷ thác cho MOD-01, không tự tay chạm"*, nhưng MOD-01 không có dịch vụ nạp bản sao, cũng không mở `TenantDataSourceRegistry` để xoá bể — MOD-03 buộc phải tự làm, trái chính câu đó.
- **(d) Tệp sửa.** `04` → `05`.
- **(e) Nội dung sửa.** `04` L134, L824 và `05` L203 → *"bốn thao tác vòng đời: FR-02, FR-03, FR-08, FR-09 (`BR-88` v1.5)"*. `05` MOD-01 *Giao diện công khai* thêm `ProvisioningService.restoreDataArea(mã, tệp)` và `TenantDataSourceRegistry.evict(mã)` *(EP-03-41 gọi)*; `diagram-erd-class.md` §3.7 soát theo.

#### `AU-32` · TRUNG BÌNH · Lượt 6 — Lỗi *"sai trạng thái"* mượn sáu mã khác nghĩa ở 17 điểm cuối

- **(a) Vị trí.** `07` EP-03-28 → 31 L990–993 · EP-03-54 L1076 · EP-08-04 L1771 · EP-08-05 L1772 · EP-08-45 L1961 · EP-08-24 L1886 · EP-08-26 L1888 · EP-08-42 L1953 · EP-06-10 L1674 · EP-06-16 L1678 · EP-06-19 L1681 · EP-07-07 L1514 · EP-07-10 L1547 · EP-11-07 L2045 · `02` §15.
- **(b) Trích dẫn** *(nội dung mã ở `02` §15 → cách `07` dùng)*.
  - `MSG-67` *"Kỳ hợp đồng này đã có hoá đơn {số} ở trạng thái {trạng thái}. Mỗi kỳ chỉ lập một hoá đơn chưa huỷ."* → EP-03-28, 29, 31 *"Hoá đơn không ở `PENDING`/`FAILED` → 422 `MSG-67`"*; EP-03-30; EP-03-54 *"422 `MSG-67` đã thu"*.
  - `MSG-104` *"Đơn này không còn ở trạng thái cần hiệu chỉnh."* → EP-08-05 *"Không ở `DRAFT` → 422 `MSG-104`"* *(xoá nháp)*; EP-08-45 *(gỡ tệp)*.
  - `MSG-101` *"Đơn đã được xử lý nên không thu hồi được. Bạn có thể gửi đề nghị huỷ"* → EP-08-24 *"chưa bước nào được xử lý → 422 `MSG-101` với gợi ý **ngược lại**: thu hồi được"*.
  - `MSG-102` *"Đơn này đã có một **đề nghị huỷ** đang chờ"* → EP-08-26 *"đã có đề nghị đang chờ cho bước này → 422 `MSG-102`"* — đó là đề nghị **chuyển việc**.
  - `MSG-108` *"Khoảng thời gian này chồng lấn với uỷ quyền đang có"* → EP-08-42 *"422 `MSG-108` đã phát sinh bước"*.
  - `MSG-113` *"{Đối tượng} chưa đủ điều kiện {thao tác}: còn {N} mục chưa đạt." Kèm danh sách từng mục* → EP-06-10, 16, 19, EP-07-07, EP-07-10 *(vế "không ở DRAFT")*, EP-11-07 — toàn là *"không ở trạng thái X"*, không có danh sách mục nào.
- **(c) Phân tích.** Cùng một khuyết như `AU-10` *(`MSG-64`)*, nhưng lan ra 17 điểm cuối. `02` §15 **không có mã chung** cho *"đối tượng đã đổi trạng thái, thao tác không còn áp dụng"*, nên mỗi mô-đun của `07` mượn một mã gần nhất. Người dùng đọc thông điệp sai tình huống — trái `NFR-27` *(nêu đúng nguyên nhân)* — và có ca đọc **ngược nghĩa** (`MSG-101` ở EP-08-24).
- **(d) Tệp sửa.** `02` §15 *(cấp mã)* → `07` *(`apispec.py`, `tpl_m03.md`, `tpl_m06.md`, `tpl_m07.md`, `tpl_m08.md`, `tpl_m10.md`)*.
- **(e) Nội dung sửa.** Dùng **một** mã mới cho cả `AU-10` và `AU-32` — ví dụ *"{Đối tượng} **{tên}** đang ở trạng thái **{trạng thái}** nên không thực hiện được thao tác này. Tải lại trang để xem trạng thái mới."*, trả **409** *(trạng thái đã đổi)*. Riêng EP-08-24 cấp câu đúng chiều *"Đơn chưa được xử lý — bạn có thể thu hồi"* *(hoặc dùng mã mới)*; EP-08-26 cần một câu *"đã có đề nghị chuyển việc đang chờ"*. → **§9 câu 9** *(mở rộng ở v1.1)*.

#### `AU-33` · TRUNG BÌNH · Lượt 7 — Hai nhánh lỗi của trợ lý ảo không có đường hiện thực

- **(a) Vị trí.** `02` §3.13 UC-I04 E4 L598 · `04` §6.2.9 L1295–1296 · `04` §7.3 L1473 · `04` §7.6 L1491–1496 · `07` EP-11-18 bảng lỗi L2097–2101 · `02` §16.3 *(12 `NOTI`)*.
- **(b) Trích dẫn.** `02` E4: *"Khoá truy cập mô hình không hợp lệ · Báo lỗi cấu hình cho quản trị doanh nghiệp, không hiển thị chi tiết kỹ thuật cho người dùng thường"*. `04` L1296: *"AS-->>FE: Báo lỗi CẤU HÌNH cho Tenant Admin, người dùng thường chỉ thấy thông báo chung"*. `07` EP-11-18 chỉ có ba dòng lỗi: 429 `MSG-44`, 503 `MSG-57`, 404 `MSG-32`. `04` §7.6 bảng suy giảm mềm chỉ có ba dịch vụ *(thư, thanh toán, mô hình ngôn ngữ)*.
- **(c) Phân tích.** E4 có ở luồng UC và ở sơ đồ tuần tự, nhưng `07` không cho biết máy chủ trả gì khi khoá riêng bị dịch vụ từ chối, và không có `NOTI` nào để *"báo lỗi cấu hình cho Tenant Admin"* — Tenant Admin không có kênh nào để biết. `04` L1472 nói *"khoá nền tảng làm dự phòng"* — không rõ có tự rơi về khoá nền tảng *(và trừ hạn mức)* hay không. Riêng **kho véc-tơ không phản hồi** lúc hỏi thì không tài liệu nào có nhánh; `04` §7.6 và `07` chỉ lo mô hình ngôn ngữ. Mô-đun ở ưu tiên C nên không chặn.
- **(d) Tệp sửa.** `07` → `02` *(nếu thêm `NOTI`)* → `04` §7.6.
- **(e) Nội dung sửa.** EP-11-18 thêm: *"Khoá riêng bị từ chối → 503 `MSG-57` cho người hỏi, **không** rơi về khoá nền tảng, không trừ hạn mức; ghi `tenant_audit_logs` `LLM_KEY_INVALID`"* *(Tenant Admin thấy ở SCR-38 và khi bấm thử khoá EP-11-13)* — hoặc thêm một `NOTI-13`. *"Kho véc-tơ không phản hồi → trả lời không dựa tài liệu kèm cảnh báo, hoặc 503 `MSG-57`"*. `04` §7.6 thêm dòng kho véc-tơ.

#### `AU-34` · CAO · Lượt 4 — Ba cách đẩy ngày hết hạn tenant

- **(a) Vị trí.** `01` FR-04 kb 1 L311 · FR-06 kb 1 L313 · BR-82 L517 · `02` §3.12 UC-A05 bước 7 L557 · SCR-16 *Đến ngày* L4102, *Tạo kỳ mới* L4114 · SCR-18 L4182, L4278, L4281 · `07` EP-03-21 L968, L977–979 · EP-03-30 L995 · §7.9 L1103.
- **(b) Trích dẫn.**
  - Cách 1 — lúc **tạo kỳ**: `01` FR-04 kb 1 *"When SA gia hạn thêm một kỳ · Then có 2 bản ghi hợp đồng, … **ngày hết hạn của tenant lấy theo kỳ mới nhất**"*.
  - Cách 2 — **một chu kỳ** khi thu tiền: FR-06 kb 1 *"ngày hết hạn của tenant được đẩy **đúng bằng chu kỳ của gói**"*; UC-A05 bước 7 *"Gia hạn … theo chu kỳ của gói"*; SCR-18 L4182 *"**đẩy `tenants.expire_date`** đúng một chu kỳ của gói"*; `07` EP-03-30 *"đẩy `tenants.expire_date` **đúng một chu kỳ**"*; IPN §7.9 *"đẩy `expire_date` một chu kỳ … với hoá đơn chênh lệch nâng gói thì đổi `package_id`"*.
  - Cách 3 — **theo kỳ**: `01` BR-82 a *"Tiền phải trả = Giá gói × **Số chu kỳ**"*, b *"Nâng gói giữa kỳ … Ngày hết hạn của tenant **không đổi**"*; `07` EP-03-21 `cycles` *"1–5 — số chu kỳ của gói"*, kỳ gia hạn dài *"`cycles × durationMonths`"*, *"`expire_date` chỉ đẩy khi hoá đơn của kỳ được thu … không đẩy lúc tạo kỳ, để không gia hạn hai lần"*.
  - `02` SCR-16 L4102: *"Đến ngày = Từ ngày + `duration_months` của gói"* — không có ô số chu kỳ.
- **(c) Phân tích.** Code theo đúng chữ của `07`: gia hạn 3 chu kỳ, thu đủ tiền 3 chu kỳ → IPN đẩy hạn **1** chu kỳ, khách mất 2. Thu hoá đơn chênh lệch nâng gói → IPN vẫn *"đẩy một chu kỳ"* → khách được thêm một chu kỳ miễn phí, trái `BR-82` b. Còn `01` FR-04 kb 1 đòi hạn đổi **ngay lúc tạo kỳ** — nếu cài theo nó cộng với FR-06 kb 1 thì hạn bị đẩy **hai lần**, đúng điều `07` L977 cảnh báo. `02` v2.7 đã sửa SCR-16 theo `BR-82` *(07 §16.4 C6)* nhưng không sửa FR-04 kb 1 ở `01`, SCR-18 và UC-A05. Chạm tiền nên xếp CAO.
- **(d) Tệp sửa.** `01` FR-04, FR-06 → `02` UC-A05, SCR-16, SCR-18 → `07` EP-03-30, §7.9.
- **(e) Nội dung sửa.** **Một quy tắc cho mọi đường thu tiền** *(IPN, đối soát tay)*: *"Hoá đơn được thu → `tenants.expire_date` = MAX(`expire_date` hiện tại, `tenant_subscriptions.end_date` của kỳ gắn với hoá đơn)"* — tự đúng cho gia hạn nhiều chu kỳ *(end_date đã = start + cycles × duration)* và cho nâng gói *(end_date = kỳ hiện tại → không đổi)*. `01` FR-04 kb 1 → *"… ngày hết hạn của tenant lấy theo kỳ mới nhất **sau khi hoá đơn của kỳ được thu**"*; FR-06 kb 1 → *"… đẩy tới ngày kết thúc của kỳ hợp đồng gắn với hoá đơn"*. `02` SCR-16 thêm ô *Số chu kỳ* 1–5 *(việc giao diện)*, hoặc `07` bỏ `cycles`.

#### `AU-35` · CAO · Lượt 4 — Báo trạng thái doanh nghiệp trước hay sau khi nhập mật khẩu

- **(a) Vị trí.** `02` §3.4 UC-B02 bước 2 L293, E2 L308 · `04` §6.2.1 nhánh E2 L713–715 · `01` FR-13 kb 3 L327 · `02` SCR-02 mục b.2–3 L3047–3048 · `07` EP-04-08 L1397, EP-04-09 bước 5 L1414.
- **(b) Trích dẫn.** UC-B02 bước 2: *"Kiểm tra trạng thái tenant. Hiển thị tên và nhận diện doanh nghiệp"* *(trước bước 3 nhập mật khẩu)*; E2: *"Tenant tạm khoá / hết hạn / đã chấm dứt · Báo đúng trạng thái, **không** cho nhập mật khẩu"*. `04` L715: *"AC-->>FE: 403 · nêu ĐÚNG trạng thái doanh nghiệp, KHÔNG cho nhập mật khẩu"* — ở lời gọi *thông tin đăng nhập công khai*. Ngược lại: `01` FR-13 kb 3 *"Given tenant đang tạm khoá … · When người dùng đăng nhập **đúng mật khẩu** · Then bị từ chối …"*; SCR-02 b.2 *"**không được** phân biệt 'mã sai' với 'tenant tồn tại nhưng đã chấm dứt' trước khi xác thực"*, b.3 *"Trạng thái tenant được kiểm tra **sau khi mật khẩu đúng**"*; `07` EP-04-08 *"**Không có trạng thái tenant** trong phản hồi — trạng thái chỉ được nói **sau khi mật khẩu đúng**"*.
- **(c) Phân tích.** Hai hành vi đối nghịch cho cùng một màn. Cách của UC-B02 và `04` để lộ trạng thái hợp đồng của một doanh nghiệp cho **bất kỳ ai** biết mã tenant — đúng điều SCR-02 b.2 cấm; và làm FR-13 kb 3 *(đăng nhập đúng mật khẩu)* không bao giờ xảy ra vì người dùng không nhập được mật khẩu. `07` theo `01`.
- **(d) Tệp sửa.** `02` §3.4 → `04` §6.2.1.
- **(e) Nội dung sửa.** UC-B02: bỏ *"Kiểm tra trạng thái tenant"* khỏi bước 2 *(chỉ còn tra mã và hiện nhận diện)*; chuyển E2 thành bước sau bước 5 — *"Mật khẩu đúng mà tenant tạm khoá / hết hạn / chấm dứt → báo đúng trạng thái (BR-11)"*. `04` §6.2.1: dời nhánh E2 vào trong nhánh *"Đối chiếu BCrypt thành công"*; nhánh ở lời gọi công khai chỉ còn E1 *(mã không có hoặc chưa sẵn sàng → 404)*.

#### `AU-36` · TRUNG BÌNH · Lượt 4 — `BR-60`: người nhận chuyển tiếp cùng thứ bậc

- **(a) Vị trí.** `01` BR-60 L607 · `01` FR-52 kb 3 L431 · `02` §3.9 UC-F07 bước 1 L470 · `02` SCR-54-M4 L7321 · `02` MSG-99 L8361 · `04` §6.2.7 L1173 · `07` EP-08-19 L1856.
- **(b) Trích dẫn.** BR-60: *"Chỉ được chuyển tiếp lên cấp trên trong cây tổ chức, hoặc cho người có thứ bậc chức danh **cao hơn** người chuyển"*; UC-F07: *"người có thứ bậc chức danh cao hơn"*; `04`: *"là cấp trên hoặc chức danh cao hơn"*. SCR-54-M4: *"có thứ bậc chức danh **cao hơn hoặc bằng** người chuyển (BR-60…)"*; `07` EP-08-19: *"có thứ bậc cao hơn hoặc bằng người chuyển"*. MSG-99: *"người này có thứ bậc chức danh **thấp hơn** bạn và không phải cấp trên"*; FR-52 kb 3 chỉ thử ca *thấp hơn*.
- **(c) Phân tích.** Ca **bằng nhau** — trưởng phòng chuyển cho trưởng phòng khác không thuộc cây của mình — bị `01`, UC-F07 và `04` chặn, được `02` Phần II và `07` cho. Mã thông báo chỉ viết cho ca *thấp hơn*, tức đã ngầm theo cách *"cao hơn hoặc bằng"*.
- **(d) Tệp sửa.** `01` BR-60 → `02` §3.9 → `04` §6.2.7 *(nếu cho bằng)*; hoặc `02` SCR-54-M4 → `07` *(nếu không cho)*.
- **(e) Nội dung sửa.** **Đề xuất cho bằng** — theo phần đã chi tiết hoá *(SCR-54-M4, `07`, MSG-99, FR-52 kb 3)*: BR-60 → *"… thứ bậc chức danh **cao hơn hoặc bằng** người chuyển"*; UC-F07 bước 1 và `04` L1173 sửa theo. → **§9 câu 12**.

#### `AU-37` · CAO · Lượt 4 — Đơn nháp của mẫu đơn đã thu hồi: từ chối hay cho gửi?

- **(a) Vị trí.** `02` §3.7 UC-F02 E3 L406 · `04` §6.2.6 nhánh E3 L1035–1036 · `02` SCR-51 nút *Tiếp tục đơn nháp* L6845 · `07` EP-08-07 bước 1 L1783 · `01` FR-34 kb 3 L366 · `01` BR-34 L565.
- **(b) Trích dẫn.** UC-F02 E3: *"Mẫu đơn đã bị thu hồi sau khi người dùng mở màn hình · **Từ chối**, đề nghị chọn mẫu đơn khác"*; `04` L1036: *"TS-->>FE: 409 · yêu cầu chọn lại mẫu đơn"*. SCR-51 L6845: *"Mẫu đơn của nháp đã bị thu hồi → cảnh báo 'Loại đơn này đã ngừng sử dụng', **vẫn cho mở và gửi tiếp** vì đơn đã gắn vào bản ghi phiên bản của nó"*. `07` EP-08-07 bước 1: *"Đơn phải `DRAFT` hoặc `RECALLED`, người gọi là người gửi, `version` khớp"* — không kiểm trạng thái mẫu đơn. `01` FR-34 kb 3: *"When TA thu hồi · Then **không tạo được đơn mới** từ mẫu đó"*.
- **(c) Phân tích.** `02` Phần I và Phần II trái nhau; `04` theo Phần I, `07` theo Phần II *(bằng cách không kiểm)*. Chữ *"tạo đơn mới"* của FR-34 kb 3 đọc được theo cả hai: nháp đã tạo từ trước, nhưng gửi đi thì sinh mã đơn mới. Còn một ca chưa ai nói: nháp của **phiên bản cũ** khi đã có phiên bản mới (`SUPERSEDED`) — `BR-34` *(chỉ thấy phiên bản mới nhất)* gợi ý không cho, `FR-35` *(neo phiên bản lúc tạo)* gợi ý cho.
- **(d) Tệp sửa.** `02` §3.7 hoặc SCR-51 → `07` EP-08-07 → `04` §6.2.6.
- **(e) Nội dung sửa.** **Đề xuất:** `WITHDRAWN` → **từ chối** *(theo UC-F02 E3 và FR-34 kb 3)*, 422 với mã chung của §9 câu 9; `SUPERSEDED` → **cho gửi** trên phiên bản cũ *(FR-35)*. Sửa SCR-51 L6845, thêm bước kiểm vào EP-08-07 bước 1, `04` E3 đổi 409 → 422. → **§9 câu 10**.

#### `AU-38` · CAO · Lượt 4 — Chuyển tiếp không áp uỷ quyền

- **(a) Vị trí.** `01` FR-56 mô tả L435 · `02` §3.9 UC-F07 E3 L483 · `04` §6.2.7 đoạn giải thích L1188 · `07` §12 mở đầu L1750 · `07` EP-08-20 L1868 · `02` §5.2 L819–820.
- **(b) Trích dẫn.** `01` FR-56: *"Trong khoảng đó, **mọi bước lẽ ra giao cho người uỷ quyền** sẽ chuyển sang người được uỷ quyền"*. UC-F07 E3: *"Người nhận đang uỷ quyền · Giao cho người được uỷ quyền, ghi rõ cả hai tên"*. `02` §5.2: bước `MANUAL_FORWARD` trả `[buoc.assigneeUser]` **rồi vẫn đi qua giai đoạn 2** *(thay thế uỷ quyền)* của `chonNguoiXuLy`. Ngược lại `04` L1188: *"Chuyển tiếp **không** chạy `AssignmentEngine`: người nhận do người chuyển chỉ định"*; `07` §12 L1750 kể nơi chạy bốn giai đoạn `BR-44` là *"`EP-08-07`, `EP-08-16`, `EP-08-27`, và khi quyết đề nghị huỷ"* — **không có EP-08-20**; EP-08-20 giao thẳng cho `toUserId`.
- **(c) Phân tích.** A đi vắng, đã uỷ quyền cho B; C chuyển tiếp đơn cho A → theo `07` bước mới nằm ở A, không ai xử lý cho tới khi A về, và nhật ký không có hai tên (`BR-57`). Theo `01`, `02` thì B nhận. Không có ca nghiệm thu nào của FR-52 hay FR-56 bắt được, vì kịch bản FR-56 chỉ nói *"một đơn phát sinh bước"*.
- **(d) Tệp sửa.** `04` §6.2.7 → `07` EP-08-20, §12.
- **(e) Nội dung sửa.** `07` EP-08-20: sau khi kiểm `BR-59`, `BR-60`, **chạy giai đoạn 2 của `BR-44`** cho `toUserId` — đang uỷ quyền thì giao người được uỷ quyền, ghi `delegated_from_user_id`; rồi kiểm lại `BR-59` với người thay. `07` L1750 thêm EP-08-20. `04` L1188 → *"chuyển tiếp không chạy giai đoạn 1 và 4 — người nhận do người chuyển chỉ định — nhưng vẫn qua giai đoạn 2 (uỷ quyền) và 3 (loại trừ)"*.

#### `AU-39` · TRUNG BÌNH · Lượt 4 — UC-F06 E4 còn chặn lần hiệu chỉnh thứ 4

- **(a) Vị trí.** `02` §3.8 UC-F06 *Yêu cầu hiệu chỉnh* bước 2 L444, E4 L455 · `01` BR-62 L609, FR-53 kb 3 L432 · `02` §4.2 L685 · `04` §6.2.7 L1160–1164 · `07` EP-08-18 L1855.
- **(b) Trích dẫn.** UC-F06 bước 2: *"Kiểm tra số lần hiệu chỉnh chưa vượt 3"*; E4: *"Đã yêu cầu hiệu chỉnh 3 lần · **Không cho yêu cầu tiếp**. Gợi ý duyệt hoặc từ chối"*. BR-62: *"Vượt quá, đơn **tự chuyển sang từ chối**"*; `02` §4.2 L685 *"yêu cầu hiệu chỉnh lần thứ 4 → Bị từ chối (tự động)"*; `07` EP-08-18 *"`revision_count` = 3 → đơn tự chuyển `REJECTED` … không trả lỗi"*.
- **(c) Phân tích.** Mâu thuẫn này đã chốt ở phiên 4 theo `BR-62` *(CLAUDE.md: "sửa `04` §6.2.7 … `01`, `02` giữ nguyên")* — nhưng `02` §3.8 là chỗ duy nhất còn viết kiểu cũ. Người viết kiểm thử theo luồng UC sẽ đòi 422.
- **(d) Tệp sửa.** `02` §3.8.
- **(e) Nội dung sửa.** Bước 2 → *"Nếu đây là lần thứ 4: đơn chuyển Bị từ chối kèm lý do vượt số lần (BR-62); ngược lại chuyển chờ hiệu chỉnh"*; E4 → *"Lần thứ 4 · Đơn tự chuyển Bị từ chối; SCR-54-M3 đã cảnh báo đỏ trước khi xác nhận"*.

#### `AU-40` · TRUNG BÌNH · Lượt 4 — Tính lại bước khi bước hiện tại sinh từ chuyển tiếp

- **(a) Vị trí.** `02` §5.5 L988 · `02` §5.2 L819–820 · `07` EP-08-27 bước 4 L1901 · `07` EP-08-18 *(điều kiện chung §12.3)*.
- **(b) Trích dẫn.** `02` §5.5: *"`for buocDinhNghia in workflow.steps where stepOrder > **buocHienTai.workflowStep.stepOrder**`"*. `02` §5.2 và `07` EP-08-20: bước chuyển tiếp có *"`created_from = MANUAL_FORWARD`, `workflow_step_id` **rỗng**"*. `07` EP-08-27 bước 4: *"Đánh giá lại điều kiện cho các bước **sau bước hiện tại**"*. §12.3: người được giao bước hiện tại gọi được EP-08-18 *(yêu cầu hiệu chỉnh)* — kể cả bước sinh từ chuyển tiếp.
- **(c) Phân tích.** Người nhận chuyển tiếp yêu cầu hiệu chỉnh → gửi lại → `buocHienTai.workflowStep` là rỗng → thuật toán không xác định được *"bước sau"*, lỗi con trỏ rỗng hoặc sinh lại sai. Đường đi hợp lệ, không có dòng nào chặn.
- **(d) Tệp sửa.** `02` §5.5 → `07` EP-08-27.
- **(e) Nội dung sửa.** `02` §5.5: *"mốc = `stepOrder` của bước `RULE` gần nhất **ở hoặc trước** bước hiện tại theo `step_no`; không có thì 0"*. `07` EP-08-27 bước 4 dẫn đúng quy tắc đó.

#### `AU-41` · TRUNG BÌNH · Lượt 1, 4 — Mười sơ đồ tuần tự của `04` so với `07`

- **(a) Vị trí.** `04` §4.3, §4.7, §6.2.1 → §6.2.9, §8.2 — chi tiết từng sơ đồ ở **Phụ lục A**.
- **(b) Trích dẫn** *(chín chỗ, không kể các chỗ đã có mã riêng `AU-09`, `AU-30`, `AU-33`, `AU-35`, `AU-37`, `AU-38`, `AU-54`)*:
  1. §6.2.2 L779: *"E1 · Mã tenant đã tồn tại hoặc sai định dạng → **409**"* — `07` EP-03-10 L931: **400 `MSG-63`**.
  2. §6.2.4 L902–904: *"**PUT danh sách bước kèm step_order** · Vượt 7 bước → 422"* — `07`: thêm từng bước **POST** EP-07-12 *(422 `MSG-90`)*, đổi thứ tự bằng EP-07-15 `orderedStepIds`.
  3. §6.2.4 L915–916: *"PUT cấu hình bước · Ghi approver_type, **assignment_rule_type**, fallback"* — `07` §10.2: *"`assignmentRuleType` **không có trong thân**"*, tách EP-07-16 quyền `ASSIGNMENT_RULE_EDIT` *(§16.5 mục 22)*.
  4. §6.2.4 L931–932: *"Bước khai chiều 1 nhưng **chưa khai người dự phòng** → 422 · cảnh báo nguy cơ đơn kẹt"* — **không** có trong 7 mục của `02` SCR-46-M1 và EP-07-09; trái `BR-46` *(không có dự phòng thì giao Tenant Admin)*. Sơ đồ lại **thiếu** nhánh chính của FR-39 kb 2 *(chưa chọn luật chọn)*.
  5. §6.2.5 L966–967: *"Tên vai trò trùng → **409**"* — `07` EP-05-18: **400 `MSG-61`**; L973 *"RS-->>FE: **200**"* khi tạo — `07` §1.3: **201**.
  6. §6.2.7 L1118 và L1188: *"POST xử lý bước … Bốn hành động **chung một điểm cuối**"* — `07`: bốn điểm cuối EP-08-16, 17, 18, 20.
  7. §6.2.7 L1149–1150: *"Thiếu lý do → **422**"* — `07` EP-08-17: `reason` bắt buộc 5–2000 trong thân → **400** *(§1.4)*.
  8. §6.2.9 L1330: lưu câu hỏi **cùng** câu trả lời ở cuối luồng, *"tăng bộ đếm lượt gọi"* vào **Tenant DB** — `07` EP-11-18 bước 3 lưu câu hỏi **trước** khi gọi mô hình *(để `MSG-57` "câu hỏi vẫn được giữ" đúng)*; bộ đếm là `tenant_usages` ở **Master** *(`07` §1.9)*.
  9. §4.7 L504 *"lần thử truy cập chéo bị từ chối **`403`**"* và §8.2 L1553 *"khẳng định nhận **`403`**"* — `07` §1.4: đối tượng ngoài phạm vi → **404 `MSG-32`**, cố ý không phân biệt; EP-01-02 trả **200** `found: false`.
- **(c) Phân tích.** `07` §1.12 tự nhận là nguồn chân lý về API, và phiên 7 đã áp `07` vào `04` v1.3 ở phần văn xuôi — nhưng không soát sơ đồ tuần tự. Bộ chặn Axios và bộ kiểm thử cô lập viết theo `04` sẽ sai mã HTTP; mục 4 nếu cài theo `04` chặn xuất bản mọi quy trình có bước không khai người dự phòng.
- **(d) Tệp sửa.** `04`.
- **(e) Nội dung sửa.** Sửa chín chỗ theo cột *`07`* ở Phụ lục A; mục 4 bỏ nhánh người dự phòng, thêm nhánh *"bước có thể nhiều người mà chưa chọn luật chọn → 422 `MSG-113`"*; mục 9: *"khẳng định nhận `404` — không phân biệt với không tồn tại"*. Kết xuất lại bằng `check_mermaid.py`.

#### `AU-42` · TRUNG BÌNH · Lượt 8 — `NFR-44` không có giải pháp

- **(a) Vị trí.** `01` §7.8 NFR-44 L782 · `03` TD-39 L77 · `04` §7.3 L1474 · `02` §14 SCR-14.
- **(b) Trích dẫn.** NFR-44: *"Tài liệu và giao diện phải nêu rõ: tenant là bên kiểm soát dữ liệu người lao động của mình; nhà vận hành nền tảng là bên xử lý dữ liệu theo uỷ quyền · Chỉ tiêu: Điều khoản này xuất hiện trong hợp đồng dịch vụ **và trong màn hình khởi tạo tenant: có / không**"*. `03` TD-39 chỉ liệt kê NFR-44 ở cột nguồn; `04` L1474 chỉ nhắc cho mô hình ngôn ngữ. Đếm bằng script: NFR-44 xuất hiện ở `02` **0** lần, `06` 0, `07` 0; tìm *"bên kiểm soát"*, *"bên xử lý"* ở cả bảy tài liệu: **0**.
- **(c) Phân tích.** Chỉ tiêu nhị phân, đo đúng một chỗ — SCR-14 — và chỗ đó không có. Nghiệm thu `NFR-44` hiện chắc chắn ra *"không"*. Đây là NFR duy nhất trong 53 không có dòng giải pháp nào ở `02` → `07` *(Phụ lục F)*.
- **(d) Tệp sửa.** `02` SCR-14 *(việc giao diện)* → `03` TD-39 ghi nơi đã lấp.
- **(e) Nội dung sửa.** **[BỔ SUNG BẮT BUỘC — NFR-44]** SCR-14 thêm một khối chữ cố định dưới biểu mẫu: *"Doanh nghiệp là bên kiểm soát dữ liệu cá nhân của người lao động; OneFlow là bên xử lý dữ liệu theo uỷ quyền (Nghị định 13/2023/NĐ-CP)"*, kèm ô xác nhận của System Admin. Không cần cột mới. Xếp vào nhóm việc chờ Figma cùng `AU-07`.

#### `AU-43` · TRUNG BÌNH · Lượt 4, 8 — Trạng thái chạy nền kẹt sau khi ứng dụng khởi động lại

- **(a) Vị trí.** `06` §5.1 L1449–1452 · §5.8 L1577–1582 · §5.11 L1619–1623 · `07` EP-03-10 L914–916, EP-03-14 L878, EP-03-35 L1027, EP-03-41 L1039, EP-11-02 L2051, EP-11-07 L2045 · `03` ADR-12 L574 · `04` §8.1 L1533–1534.
- **(b) Trích dẫn.** `06` §5.1: *"PROVISIONING --> ACTIVE : thành công · PROVISIONING --> PROVISION_FAILED : lỗi"* — hai lối ra đều do chính luồng nền ghi. §5.8: *"[*] --> RUNNING · RUNNING --> SUCCESS · RUNNING --> FAILED"*; §5.11: *"UPLOADED --> PROCESSING · PROCESSING --> INDEXED / FAILED"*. `07` EP-03-14: *"Tenant không ở `PROVISION_FAILED` → 422"*; EP-11-07: *"Chỉ khi `FAILED`"*. `03` ADR-12: *"Tác vụ nền chạy trong tiến trình → khởi động lại ứng dụng là mất việc đang chạy; **chấp nhận vì các tác vụ đều ngắn và chạy lại được**"*.
- **(c) Phân tích.** Năm trạng thái chờ luồng nền — `PROVISIONING` *(tenant)*, `RUNNING` *(nâng cấp)*, `B_RUNNING` *(sao lưu, phục hồi)*, `UPLOADED` và `PROCESSING` *(tài liệu)* — không có cạnh nào khác. Ứng dụng khởi động lại giữa chừng *(triển khai bản mới, máy ảo khởi động lại)* thì bản ghi nằm yên ở đó mãi; nút *chạy lại* chỉ nhận `PROVISION_FAILED`/`FAILED` nên SA và Tenant Admin **không có đường gỡ**. Câu *"chạy lại được"* của ADR-12 vì thế không đúng với thiết kế hiện tại. `NFR-23` chỉ nói về đơn nên không bắt được; `NFR-24` *(cô lập sự cố theo tenant)* thì có — tenant kẹt `PROVISIONING` không bao giờ dùng được.
- **(d) Tệp sửa.** `04` §8.1 → `06` §5.1, §5.8, §5.11 *(qua `tpl2.md`)* → `07` EP-03-14, EP-11-07.
- **(e) Nội dung sửa.** **[BỔ SUNG BẮT BUỘC — NFR-24, ADR-12]** `04` §8.1 thêm *"lúc khởi động: mọi bản ghi `PROVISIONING`, `RUNNING`, `B_RUNNING`, `UPLOADED`, `PROCESSING` → trạng thái lỗi tương ứng, lý do *'gián đoạn do khởi động lại'*"*. `06` thêm năm cạnh *"→ FAILED : ứng dụng khởi động lại"*. Không cần điểm cuối mới — nút *chạy lại* sẵn có nhận được trạng thái lỗi.

#### `AU-44` · TRUNG BÌNH · Lượt 4 — Tenant có ngày hiệu lực ở tương lai

- **(a) Vị trí.** `02` §3.3 UC-A02 A2 L267 · `02` §4.1 bảng L635 · `06` §5.1 · `07` EP-03-10 L918 · `07` §9.3 L1393, EP-04-09 L1410–1416.
- **(b) Trích dẫn.** UC-A02 A2: *"Ngày hiệu lực ở tương lai · Tenant **giữ trạng thái chờ kích hoạt** cho tới ngày hiệu lực"*; §4.1: *"Chờ khởi tạo | Không | Chưa có | Ngày hiệu lực ở tương lai"*. `07` L918: *"khởi tạo vẫn chạy ngay, nhưng người dùng chưa đăng nhập được tới ngày hiệu lực — `TenantFilter` kiểm `effective_date` cùng lúc kiểm trạng thái"*. EP-04-09 tám bước xử lý: kiểm trạng thái, hạn, tài khoản — **không kiểm `effective_date`**.
- **(c) Phân tích.** Hai thiết kế: `02` để tenant `PENDING` rồi cần một bộ định thời kích hoạt đúng ngày *(không có trong `04` §8.1)*; `07` khởi tạo ngay và chặn bằng ngày. Theo `07`, SCR-13 sẽ hiện tenant **đang hoạt động** dù chưa dùng được; người dùng đăng nhập **thành công** ở EP-04-09 rồi mọi lời gọi sau bị `TenantFilter` chặn — mà không có `MSG` nào cho lý do *"chưa tới ngày hiệu lực"*.
- **(d) Tệp sửa.** `02` §3.3, §4.1 → `07` EP-04-09 → `02` §15 *(nếu cấp mã)*.
- **(e) Nội dung sửa.** **Đề xuất theo `07`** *(không cần bộ định thời)*: `02` A2 → *"khởi tạo ngay; người dùng chưa đăng nhập được tới ngày hiệu lực"*; bỏ nghĩa *"ngày hiệu lực tương lai"* khỏi dòng *Chờ khởi tạo* ở §4.1; EP-04-09 bước 5 thêm kiểm `effective_date` → 403 với một mã mới *"Dịch vụ của doanh nghiệp {tên} bắt đầu từ ngày {ngày}"*. → **§9 câu 13**.

#### `AU-45` · TRUNG BÌNH · Lượt 5, 9 — `FR-13` còn viết mã thông báo chứa tập quyền

- **(a) Vị trí.** `01` §5.2 FR-13 cột *Mô tả* L327 · `01` §11.1 CH-13 L1101 · `03` ADR-15, ADR-19 · `07` §16.4 A2.
- **(b) Trích dẫn.** FR-13: *"Hệ thống xác định tenant, kết nối đúng vùng dữ liệu, xác thực người dùng, trả về mã thông báo **chứa mã tenant và tập quyền**"*. CH-13: *"**Ngay.** Mã thông báo chỉ mang danh tính, tập quyền tra từ cơ sở dữ liệu ở mỗi yêu cầu"*. `07` §16.4 A2: phiên 7 sửa *"sáu chỗ"* cùng lỗi — **chỉ ở `02`**.
- **(c) Phân tích.** Nguồn chân lý về yêu cầu tự mâu thuẫn với chính câu hỏi đã đóng của nó, ở đúng FR mô tả đăng nhập. Người đọc FR-13 để viết `JwtService` sẽ nhúng quyền vào mã thông báo — mở lại lỗ hổng *"8 giờ còn quyền cũ"* mà CH-13 và `ADR-19` đã đóng.
- **(d) Tệp sửa.** `01`.
- **(e) Nội dung sửa.** FR-13 → *"… trả về mã thông báo **chứa mã tenant**; tập quyền tra từ vùng dữ liệu tenant ở mỗi yêu cầu (CH-13)"*.

#### `AU-46` · THẤP · Lượt 9 — `FR-02` đếm vai trò khởi tạo theo cách khác

- **(a)** `01` FR-02 L309 · `01` A.2 L1263 · `02` UC-A02 bước 8 L254 · `07` EP-03-10 bước `SEED_CATALOG` L915.
- **(b)** FR-02: *"nạp dữ liệu nền (38 quyền, **vai trò hệ thống, 3 vai trò mẫu**)"*. A.2: *"**Ba vai trò mẫu** khởi tạo sẵn cho tenant mới"* *(gồm cả Quản trị doanh nghiệp)*. UC-A02 bước 8: *"tạo vai trò hệ thống … tạo **hai** vai trò mẫu"*. `07`: *"38 quyền, **3 vai trò**"*.
- **(c)** Đọc FR-02 ra 4 vai trò; ba chỗ còn lại là 3 *(1 hệ thống + 2 mẫu)*. **(d)** `01`. **(e)** FR-02 → *"38 quyền, 3 vai trò — vai trò hệ thống và 2 vai trò mẫu (Phụ lục A.2)"*.

#### `AU-47` · TRUNG BÌNH · Lượt 4 — Trạng thái cho sửa đơn và cho sửa tệp không đồng nhất

- **(a) Vị trí.** `01` BR-65 L612 · FR-47 kb 1 L426 · FR-57 L436 · `02` §4.2 bảng hành động L694 · `07` EP-08-04 L1771 · EP-08-43 L1959 · EP-08-45 L1961.
- **(b) Trích dẫn.** BR-65: *"Người gửi chỉ sửa được đơn khi đơn ở trạng thái **nháp** hoặc **bị yêu cầu hiệu chỉnh**"*. FR-47 kb 1: *"đã thu hồi — … người gửi vẫn sửa và gửi lại được **như đơn nháp**"*; `02` §4.2: *"Đã thu hồi | **Có**"*. FR-57: *"xoá khi đơn còn ở trạng thái **nháp**"*. `07` EP-08-04: *"Được khi `status` ∈ `DRAFT` · `REVISION_REQUESTED` · `RECALLED`"*; EP-08-43, EP-08-45: *"Chỉ khi đơn `DRAFT` hoặc `REVISION_REQUESTED`"*.
- **(c) Phân tích.** Bốn tập trạng thái cho cùng một câu hỏi *"người gửi được sửa đơn này không"*. Hệ quả cụ thể trong `07`: đơn **đã thu hồi** sửa được giá trị nhưng **không** thêm hay gỡ được tệp đính kèm — trái FR-47 *"như đơn nháp"*. `BR-65` chưa được cập nhật theo CH-17 *(trạng thái thu hồi)*, FR-57 chưa theo cách `07` cho gỡ tệp khi hiệu chỉnh.
- **(d) Tệp sửa.** `01` BR-65, FR-57 → `07` EP-08-43, EP-08-45.
- **(e) Nội dung sửa.** Một tập chung **`DRAFT` · `REVISION_REQUESTED` · `RECALLED`** cho sửa giá trị, thêm và gỡ tệp: BR-65 thêm *"hoặc **đã thu hồi** (CH-17)"*; FR-57 *"xoá khi đơn còn sửa được (BR-65)"*; EP-08-43, EP-08-45 thêm `RECALLED`.

#### `AU-48` · THẤP · Lượt 9 — `07` §1.3 nói *"hai"* ngoại lệ, liệt kê ba

- **(a)** `07` §1.3 L89–95 · §16.5 mục 4 L2279 · §1.9 L194.
- **(b)** L89: *"**Hai ngoại lệ có chủ đích** với quy tắc hình dạng cố định"* — bảng dưới có ba dòng: *Khuôn của cổng thanh toán* · *Điểm kiểm tra sức khoẻ* · *Luồng tệp*. §16.5 mục 4: *"Hai ngoại lệ của envelope: IPN theo khuôn VNPay, và luồng tệp"*. §1.9 L194: *"… không phải dữ liệu tenant — — **`BR-88` v1.5**"*.
- **(c)** Dòng `/actuator/health` thêm sau mà không đổi chữ *"hai"*. **(d)** `07` *(`tpl1.md`, `tpl9.md`)*. **(e)** *"Ba ngoại lệ"* ở cả hai chỗ; bỏ *"— —"* thừa.

#### `AU-49` · THẤP · Lượt 2 — Seed `features_json` thiếu khoá `tickets`

- **(a)** `06` §9 seed `service_packages` L1981–1986 · `07` §7.1 L857 · `07` EP-04-15 L1461 · `02` SCR-12.
- **(b)** Seed: *"`'{"ai":false,"report":true}'`"* ở cả ba gói. `07` L857: *"thân yêu cầu có trường `features: { "tickets": true, "report": true, "ai": false }`; `tickets` luôn `true`"*; EP-04-15: *"`modules: { tickets, report, ai }`"*.
- **(c)** Dữ liệu mẫu và hợp đồng API khác hình dạng; `ModuleToggleService.isEnabled("tickets")` trên dữ liệu seed trả rỗng. Nhỏ vì `tickets` luôn bật. **(d)** `06` *(`seed/`)*. **(e)** Seed ba gói thêm `"tickets":true`.

#### `AU-50` · THẤP · Lượt 4 — Nhánh *"không bước nào thoả → Đã duyệt"* không xảy ra được

- **(a)** `02` UC-F02 bước 5 L386, A1 L397 · `04` §6.2.6 A1 L1051–1053 · `01` BR-87 L587 · `07` EP-07-14 L1580, EP-07-19 L1617.
- **(b)** UC-F02 bước 5: *"Nếu danh sách rỗng: đơn chuyển thẳng sang đã duyệt"*; A1 *"Mẫu đơn không có quy trình nào có bước áp dụng · Đơn chuyển thẳng sang đã duyệt"*. `04`: *"BR-87 đã chặn **phần lớn** trường hợp này"*. `07` EP-07-14 và EP-07-19 chặn xoá bước và thêm điều kiện nếu làm mất bước không điều kiện duy nhất — kể cả sau xuất bản; EP-08-07 không có nhánh này.
- **(c)** `BR-87` được giữ ở mọi đường sửa quy trình, nên danh sách bước không bao giờ rỗng — *"phần lớn"* thực ra là *"mọi"*. Đơn tự duyệt mà không ai xem là hành vi nguy hiểm nếu có ai cài. **(d)** `02`, `04`. **(e)** Ghi rõ *"không xảy ra được nhờ BR-87; nếu xảy ra do lỗi dữ liệu thì giao Tenant Admin kèm NOTI-12, không tự duyệt"*.

#### `AU-51` · THẤP · Lượt 7 — *"Một lần mỗi phiên"* trong hệ thống không trạng thái

- **(a)** `02` §5.8 L1057 · `03` ADR-22 L648 · `03` TD-40 L52 · `04` §4.3 L404 · `07` EP-09-02 L824.
- **(b)** `02`: *"# Chạy **một lần mỗi phiên**, ngay sau khi TenantFilter xác lập ngữ cảnh"*; `07` EP-09-02: *"bước đó chạy một lần mỗi phiên, ngay sau khi `TenantFilter` xác lập ngữ cảnh ở **bất kỳ yêu cầu nào**"*. `03` ADR-15: *"Không trạng thái phía máy chủ → không cần kho phiên"*.
- **(c)** Máy chủ không giữ phiên, nên không biết yêu cầu nào là *"đầu phiên"*. Chạy ở **mọi** yêu cầu thì đúng nhờ chống trùng nhưng tốn một truy vấn Master mỗi lần *(EP-09-02 gọi mỗi 60 giây)*. Nhỏ vì `06` §6.5 đo truy vấn này 0,15 ms. **(d)** `04` §4.3 *(chốt cách làm)*, `02` §5.8 *(ghi chú)*. **(e)** Ví dụ: *"đệm Caffeine theo khoá `(tenant, sub, iat)` — mỗi mã thông báo chạy đúng một lần"*.

#### `AU-52` · CAO · Lượt 4 — Thu hồi đơn xoá bước đang có đề nghị chuyển việc

- **(a) Vị trí.** `06` §4 khoá ngoại #47 L1410 · `06` §4 #39 · `07` EP-08-23 L1885 · EP-08-26 L1888 · §12.7 cuối L1933 · `02` §4.2 L680 · `06` §5.9.
- **(b) Trích dẫn.** `06` #47: *"`ticket_transfer_requests.ticket_step_id` → `ticket_steps` · **RESTRICT** · Bước có đề nghị không bị xoá; MySQL cũng không cho CASCADE trên cột gốc của cột sinh"*. `07` EP-08-23: *"Chỉ khi `PENDING` **và chưa bước nào được xử lý** — chưa có `APPROVE`, `REJECT`, `REQUEST_REVISION`. **Xoá** các `ticket_steps` chưa xử lý"*; `02` §4.2: *"xoá các bước chưa xử lý"*. `07` EP-08-26: người đang giữ bước hiện tại ghi `ticket_transfer_requests` gắn **bước hiện tại** — không phải thao tác xử lý.
- **(c) Phân tích.** A gửi đơn → B được giao bước 1 → B xin chuyển việc *(dòng đề nghị trỏ bước 1)* → A thu hồi: điều kiện *"chưa bước nào được xử lý"* vẫn đúng, `07` xoá bước 1 → khoá ngoại `RESTRICT` chặn → lỗi 500. Dù đề nghị đã được quyết *(`APPROVED`/`REJECTED`)*, dòng vẫn trỏ bước 1. `07` §12.7 chỉ tự huỷ đề nghị khi bước *"được duyệt"* hoặc đơn *"bị từ chối"* — không kể thu hồi. Đường đi hợp lệ, không cần thao tác lạ.
- **(d) Tệp sửa.** `06` §4 *(ghi chú)* → `07` EP-08-23 → `02` §4.2.
- **(e) Nội dung sửa.** **Đề xuất:** trong giao dịch thu hồi, **xoá các dòng `ticket_transfer_requests` của những bước bị xoá** trước khi xoá bước — lịch sử đã có ở `ticket_approval_logs` (`TRANSFER_REQUEST`, `REASSIGN`, `REQUEST_DECLINED`), khoá ngoại #39 của nhật ký là `SET NULL` nên không mất dòng nào. `06` #47 sửa ghi chú *"… trừ khi đơn bị thu hồi — xoá đề nghị trước"*. Phương án khác: chặn thu hồi khi bước hiện tại có đề nghị. → **§9 câu 11**.

#### `AU-53` · TRUNG BÌNH · Lượt 2, 5 — `ADR-08` và `04` nhắc hai cột không tồn tại

- **(a)** `03` ADR-08 L546 · `04` §5.6 L628 · `06` §3 bảng `validation_rules` · `07` EP-06-12 L1703–1713.
- **(b)** `03` L546: *"Đối tượng `rules` ánh xạ gần như 1–1 vào **`rule_type`/`rule_value`**/`error_message`"*; `04` L628: *"… ánh xạ gần như một–một vào `rule_type`, `rule_value`, `error_message`"*. `06` và `07`: `validation_rules` có 9 cột rộng — `is_required`, `min_length`, `max_length`, `min_value`, `max_value`, `custom_pattern`, `allowed_extensions`, `max_size_mb`, `error_message`; **không** có `rule_type`, `rule_value`.
- **(c)** Mô hình dạng *"một dòng một luật"* của bản cũ; `06` đã đổi sang *"một dòng mỗi trường, mỗi luật một cột"*. Phép quét *bảng.cột* của bản 1.0 bỏ sót vì hai tên viết trần không kèm tên bảng. Người dựng `DynamicFormRenderer` theo `04` sẽ tìm hai trường không có. **(d)** `03`, `04`. **(e)** *"… ánh xạ từng cột của `validation_rules` (`is_required` → `required`, `min_length`/`max_length` → `min`/`max`, `custom_pattern` → `pattern`…) sang một phần tử của `rules`, thông báo lấy `error_message`"*.

#### `AU-54` · TRUNG BÌNH · Lượt 5 — *"Đúng ba chỗ"* xoá đệm quyền

- **(a)** `03` ADR-19 L626–627 · `04` §6.2.5 L982, §8.1 L1532 · `05` §3.3 ghi chú L767 · `07` §1.2 L68, §8 L1120, EP-05-34 L1280.
- **(b)** `03` ADR-19: *"Xoá mục đệm ngay khi `FR-22`, `FR-24` hoặc `FR-25` chạy … Phải nhớ gọi xoá đệm ở **đúng ba chỗ**"*; `04` L982: *"Phải gọi xoá ở ĐÚNG BA CHỖ — FR-22, FR-24, FR-25"*. `07` §1.2: xoá khi *"`EP-05-19`, `EP-05-31`, `EP-05-32`, `EP-05-27`, **`EP-05-30`** (khoá, **xoá mềm**)"* — năm điểm cuối, bốn FR. EP-05-34 *(ẩn danh)*: *"`status = INACTIVE`, `deleted_at`"* — **không** có trong danh sách.
- **(c)** Ba tài liệu đếm *"ba"*, `07` đếm năm và vẫn sót một: người bị ẩn danh còn dùng được tập quyền đệm tối đa bằng TTL. `RR-16` là rủi ro *"quên một chỗ là sinh lỗi khó truy"* — chính tài liệu đang đếm lệch. **(d)** `03`, `04`, `05` → `07`. **(e)** *"Mọi thao tác đổi quyền **hoặc đổi trạng thái tài khoản**: EP-05-19, 27, 30, 31, 32, 34"*; `07` §1.2 thêm EP-05-34.

#### `AU-55` · TRUNG BÌNH · Lượt 7, 1 — Hạn mức dung lượng không module nào đếm

- **(a)** `05` MOD-02 L142, L176 · `05` §3.3 L762 · `05` MOD-08 L478, MOD-11 L631 · `07` EP-08-43 L1959, EP-11-02 L2051, EP-11-06 · `06` `tenant_usages.storage_used_mb` · `01` FR-74 kb 3.
- **(b)** `05` L142: *"`QuotaService` — kiểm **6** hạn mức gói"*. `05` L762: *"`QuotaCounterPort` · MOD-05, MOD-06, MOD-08, MOD-11 · Mức dùng hiện tại: số người dùng · số đơn vị · số mẫu đơn · số đơn trong tháng · số lượt gọi trợ lý"* — **5** thứ. MOD-08 hiện thực cổng *"cho hạn mức số đơn mỗi tháng"*, MOD-11 *"cho hạn mức lượt gọi"*. `07` EP-08-43, EP-11-02: *"`QuotaService.check(DUNG_LƯỢNG, kích thước)`"*.
- **(c)** Hạn mức thứ sáu — dung lượng *(FR-74 kb 3, `MSG-41`)* — được kiểm ở hai điểm cuối nhưng không module nào được giao đếm. Tệp nằm ở năm chỗ do năm module ghi *(đính kèm MOD-08, tài liệu MOD-11, logo MOD-05, ảnh đại diện MOD-04, bản sao MOD-03)*, không có dịch vụ lưu tệp dùng chung ở MOD-02; `04` §3.2 chỉ kể *"tệp đính kèm đơn và tài liệu tri thức"* trong volume. **(d)** `05`. **(e)** `05` §3.3 thêm *"dung lượng đã dùng"* vào `QuotaCounterPort`, giao cho **MOD-08 và MOD-11** cùng hiện thực *(QuotaService cộng hai phần)*; nói rõ logo và ảnh đại diện có tính hay không; hoặc thêm `FileStorageService` ở MOD-02 giữ cây `tenant_<mã>/` và tự đếm.

#### `AU-56` · THẤP · Lượt 8 — Hai truy vấn danh sách của `07` ngoài phạm vi `06` §6

- **(a)** `06` §6.4 L1723, §6.2 dòng 24 L1676, §6.5 · `07` §12.2 L1821, EP-10-09 L2008 · `01` FR-48 · `02` SCR-53 ô tìm kiếm, SCR-60 *Khoảng thời gian*.
- **(b)** `06` §6.4: *"Chỉ mục toàn văn (FULLTEXT) · **Không FR nào đòi tìm toàn văn trong nội dung đơn**"*. `01` FR-48: *"Tìm kiếm theo mã đơn **và nội dung**"*; `07` §12.2: *"`q` — mã đơn **và** nội dung trường"*. `06` dòng 24: *"`(status, submitted_at)` · SCR-59, **SCR-60** báo cáo theo khoảng thời gian gửi"*; `02` SCR-60 và `07` EP-10-09: lọc theo **`completed_at`**.
- **(c)** Không sai chỉ mục — ở ≤ 2.001 đơn quét vẫn nhanh — nhưng câu căn cứ của `06` sai, và §6.5 chưa đo truy vấn `q` trên `ticket_field_values` *(chỉ tiêu `NFR-04`)* lẫn truy vấn theo `completed_at`. **(d)** `06` *(`tpl2.md`)*. **(e)** §6.4: *"FR-48 tìm trên nội dung trường bằng `LIKE`, không FULLTEXT — đo ở §6.5"*; dòng 24 bỏ SCR-60; thêm hai dòng đo vào `bench.py`.

#### `AU-57` · THẤP · Lượt 9 — `05` còn tả SCR-29 theo ba biến thể vai trò

- **(a)** `05` MOD-10 L586 · `07` EP-10-06 L1991 · `02` SCR-29 · `01` BR-74.
- **(b)** `05`: *"`SCR-29` có **ba biến thể nội dung theo quyền**: nhân viên, trưởng đơn vị, quản trị doanh nghiệp"*. `07`: *"nội dung là **tổng các khối** người gọi có quyền, **không có biến thể cứng theo tên vai trò**"*.
- **(c)** Ba biến thể gọi theo **tên vai trò** là cách nghĩ `CLAUDE.md` và `02` §11 dặn tránh — điều kiện hiển thị phải theo mã quyền. **(d)** `05`. **(e)** *"… `SCR-29` cộng dồn sáu khối theo quyền và vị trí (`07` §13.2)"*.

### 2.2. Việc giao diện đã biết — không tính điểm

Mười hai việc ở mục *Việc giao diện chờ Figma* của `CLAUDE.md`, xác nhận lại là **vẫn còn nguyên** trong tài liệu ngày 29/09/2026. Không lặp năm phần — chi tiết ở `CLAUDE.md` và `audit-04-05.md`.

| Mã | Nguồn | Vị trí | Còn nguyên? |
|---|---|---|---|
| K-01 | `PH-04` | `04` §5.1 — 22 mã SCR chỉ ở dạng dải | Còn |
| K-02 | `PH-05` | `04` §5.1 ô `T1` gắn SCR-38 sai nhóm | Còn |
| K-03 | `PH-22` | `04` §5.1 cạnh `ADM x--x TEN` | Còn |
| K-04 | `PH-13` | `04` §5, `05` §5 — Recharts, `@xyflow/react`, `html2canvas`, `dnd-kit` chưa có chỗ | Còn — lượt 5 cũng thấy 3 thư viện này của `03` không được nhắc ở `04` → `07` |
| K-05 | `PH-09` | `04` §8 — NFR-29, 31, 33 thuộc `02` Phần II | Còn — lượt 8: `NFR-29` là NFR **duy nhất** không có giải pháp ngoài `02` |
| K-06 | `PH-08` | `04` §8.1 — `NFR-28` | Còn |
| K-07 | `PH-06` | `02` §12.3 thiếu `SCR-65` | Còn |
| K-08 | `05` §9.1 | `02` §13.3 thiếu SCR-36-M4, M5; *"29 popup"* ở dòng 22 | ✅ **Đã làm ở `02` v2.8** cùng `AU-23` *(người dùng cho viết đặc tả chữ ngay, 06/10/2026)* |
| K-09 | `06` §12.3 | `02` SCR-55 nhãn `[THIẾU TRONG ERD]` cuối cùng | Còn *(L7472)* |
| K-10 | Phiên 6 | `02` SCR-30 trạng thái rỗng không xảy ra được | Còn |
| K-11 | `04` §10 mục 6 | `NFR-47` chưa có màn hình | Còn — `07` đã có EP-04-21 chờ sẵn |
| K-12 | Phiên 6 | `tenant_settings.display_name` chưa màn nào đọc | **Đã một phần** — `07` EP-04-08 và EP-04-15 đã trả `displayName`; `02` SCR-02, SCR-08 vẫn đọc `tenant_name` |

*(bổ sung v1.1)* **Bốn phát hiện có tính điểm nhưng phần sửa là bố cục màn hình** — đề xuất xếp chung nhóm chờ Figma ở đợt 7 của §10: `AU-07` *(màn SCR-66)* · `AU-42` *(khối điều khoản ở SCR-14)* · `AU-34` *(ô số chu kỳ ở SCR-16, nếu giữ `cycles`)* · `AU-02` *(nút huỷ ở SCR-55, nếu chọn phương án A)*. Phần chữ của `AU-29` *(dòng lỗi ở mục f)* không đổi bố cục nên sửa được ngay ở đợt 2.

### 2.3. Phạm vi đã kiểm theo từng lượt *(thêm ở v1.1)*

Đề bài đòi: lượt nào không có lỗi vẫn ghi đã kiểm bao nhiêu mục. Cột *Mục đã kiểm* là số đếm thật; bảng chi tiết ở cột cuối.

| Lượt | Nội dung | Mục đã kiểm | Phát hiện | Bảng chi tiết |
|:---:|---|---|---|---|
| 1 | Chuỗi FR → SCR → API → module → bảng | 80 FR × 4 mắt xích · 64 SCR + 31 popup ↔ 11 module · **10 sơ đồ tuần tự** ↔ điểm cuối | `AU-15`, `AU-41`, `AU-55` | §3 · Phụ lục A |
| 2 | Dữ liệu ba tầng `02` ↔ `06` ↔ `07` | 701 dòng trường · 238 trường nhập · 100 ràng buộc độ dài · 108 dòng thân yêu cầu · 135 cột bắt buộc · 96 CHECK · seed 3 gói | `AU-08`, `AU-16`, `AU-49`, `AU-53` | §4 |
| 3 | Phân quyền `02` ↔ `04` ↔ `07` | 38 quyền + 5 kiểu xác thực · 243 điểm cuối | `AU-07`, `AU-12` | §5 |
| 4 | BR → nơi thực thi; máy trạng thái ↔ điểm cuối | 87 BR *(nơi nhắc)* · **37 BR có con số hoặc điều kiện** *(nội dung)* · 80 cạnh của 11 sơ đồ · 11 luồng UC · 8 thuật toán · 74 khoá ngoại *(hành vi xoá ↔ thao tác `07`)* | `AU-02` → `05`, `13`, `25`, `27`, `34` → `40`, `43`, `44`, `47`, `50`, `52` | §6 · Phụ lục B |
| 5 | Ngăn xếp `03` ↔ `04` → `07` | 24 ADR · 42 TD · tên công nghệ và phiên bản | `AU-14`, `28`, `31`, `45`, `53`, `54` *(và mở rộng `AU-13`, `18`)* | Phụ lục C |
| 6 | MSG ↔ mã lỗi, quy ước 400/401/403/404/409/422/429/500/503 | 97 MSG · 73 cặp HTTP–MSG của danh mục · 63 cặp ở văn xuôi `07` §4 → §14 · cột *Dùng ở* của 97 mã ↔ §14 | `AU-10`, `11`, `17`, `29`, `32` | Phụ lục D |
| 7 | Tích hợp ngoài | 6 tích hợp × 5 tầng *(01 → 04 → 05 → 06 → 07)* + gọi ngược + lỗi và quá thời gian | `AU-01`, `09`, `30`, `33`, `51`, `55` | Phụ lục E |
| 8 | NFR → giải pháp | 53 NFR · 44 chỉ mục ↔ 22 điểm cuối danh sách | `AU-06`, `42`, `43`, `56` | Phụ lục F |
| 9 | Thuật ngữ, mã chết, quy ước, phiên bản | 18 họ mã · dẫn chiếu mục · 7 bảng đầu tệp · 8 khái niệm thuật ngữ · tên cột viết trần | `AU-18` → `26`, `28`, `46`, `48`, `57` | §7 · §8 |

---

## 3. Ma trận truy vết tổng hợp

Sinh từ `02` §17.1–17.2 *(FR → màn)*, danh mục `07` §2 *(FR → điểm cuối, qua `apispec.py`)*, `05` §7.1 *(module)*, và cột *ghi* của từng điểm cuối *(bảng)*. Bảng in nghiêng: FR chỉ đọc — lấy bảng từ `06` §8 cột R. Điểm cuối gom dải cùng module. **80/80 FR đủ bốn mắt xích ở mức mã**; cột cuối ghi phát hiện chạm tới FR đó.

| FR | Tên | SCR | API | Module | Bảng *(ghi)* | Trạng thái |
|---|---|---|---|---|---|---|
| FR-01 | Quản lý gói dịch vụ và hạn mức | SCR-12, SCR-11, SCR-12-M1, SCR-14, SCR-16 | EP-03-01→07 | MOD-03 | `service_packages` | Đủ · đã sửa `AU-49` |
| FR-02 | Khởi tạo tenant và cấp phát vùng dữ liệu riêng | SCR-14, SCR-13, SCR-15, SCR-15-M2, SCR-10 | EP-03-08→10, 13→15, 18 | MOD-03 | `tenants`, `tenant_subscriptions`, *cả Tenant DB*, `departments` +2 | Đủ · đã sửa `AU-10`, `AU-41`, `AU-42`, `AU-43`, `AU-44`, `AU-46` |
| FR-03 | Chuyển trạng thái vòng đời tenant | SCR-15-M1, SCR-13, SCR-15, SCR-15-M3, SCR-02 | EP-03-08, 11, 12, 16, 17 · EP-04-09 | MOD-03 | `tenants`, *cả Tenant DB*, `users` | Đủ · đã sửa `AU-03`, `AU-10`, `AU-31`, `AU-35` |
| FR-04 | Gia hạn hợp đồng và đổi gói | SCR-16, SCR-16-M1, SCR-15, SCR-13, SCR-66 | EP-03-20→23, 50 | MOD-03 | `tenant_subscriptions`, `tenants` | Đủ · đã sửa `AU-13`, `AU-34` |
| FR-05 | Lập hoá đơn cho kỳ hợp đồng | SCR-17-M1, SCR-17, SCR-18, SCR-16, SCR-15, SCR-66 | EP-03-24, 25, 27→29, 51, 52 | MOD-03 | `invoices` | Đủ · đã sửa `AU-07`, `AU-32`, `AU-51` |
| FR-06 | Thanh toán trực tuyến và tự động gia hạn | SCR-19, SCR-20, SCR-18, SCR-17, SCR-66 | EP-03-27, 30, 31, 52→56 | MOD-03 | `invoices`, `payment_transactions`, `tenants` | Đủ · đã sửa `AU-04`, `AU-07`, `AU-09`, `AU-30`, `AU-32`, `AU-34` |
| FR-07 | Giám sát mức sử dụng tài nguyên theo tenant | SCR-21, SCR-15, SCR-10, SCR-13 | EP-03-11, 19, 23, 32, 33 · EP-10-01 | MOD-03 | *đọc:* `service_packages`, `tenant_usages`, `tenants` +2 | Đủ |
| FR-08 | Nâng cấp cấu trúc dữ liệu hàng loạt | SCR-22, SCR-15, SCR-10 | EP-03-34→36 | MOD-03 | `tenant_schema_upgrades`, `tenants`, *cả Tenant DB* | Đủ · đã sửa `AU-43` |
| FR-09 | Sao lưu và phục hồi theo tenant | SCR-23, SCR-23-M1, SCR-15 | EP-03-37→41 | MOD-03 | `tenant_backups`, *cả Tenant DB* | Đủ · đã sửa `AU-31`, `AU-43` |
| FR-10 | Nhật ký thao tác cấp nền tảng | SCR-24, SCR-15 | EP-03-42, 43 | MOD-03 | *đọc:* `system_audit_logs`, `system_admins`, `tenants` +3 | Đủ · đã sửa `AU-06` |
| FR-11 | Quản lý tài khoản quản trị nền tảng | SCR-25, SCR-01 | EP-03-44→48 | MOD-03 | `system_admins` | Đủ |
| FR-12 | Đăng nhập phạm vi nền tảng | SCR-01, SCR-03, SCR-10 | EP-04-01, 07 | MOD-04 | `system_admins` | Đủ |
| FR-13 | Đăng nhập phạm vi tenant và xác lập ngữ cảnh | SCR-02, SCR-03, SCR-05, SCR-09, SCR-29, SCR-28 | EP-01-03 · EP-04-08, 09 | MOD-04 | `users` | Đủ · đã sửa `AU-29`, `AU-35`, `AU-44`, `AU-45` |
| FR-14 | Đăng xuất | *nền* | EP-04-02, 10 | MOD-04 | `system_audit_logs`, `tenant_audit_logs` | Đủ |
| FR-15 | Đổi mật khẩu | SCR-05, SCR-08, SCR-02 | EP-04-06, 14 | MOD-04 | `system_admins`, `users` | Đủ |
| FR-16 | Quên mật khẩu và đặt lại | SCR-03, SCR-04, SCR-01, SCR-02 | EP-04-03→05, 11→13 | MOD-04 | `system_admins`, `users` | Đủ · đã sửa `AU-29` |
| FR-17 | Xem và cập nhật hồ sơ cá nhân | SCR-06, SCR-08 | EP-04-16→19 | MOD-04 | `users` | Đủ |
| FR-18 | Chống dò mật khẩu | *nền* | EP-03-47 · EP-04-01, 09 · EP-05-28 | MOD-04 | `system_admins`, `users` | Đủ |
| FR-19 | Định nghĩa cấp tổ chức | SCR-30, SCR-31, SCR-29 | EP-05-01→05 | MOD-05 | `org_levels` | Đủ |
| FR-20 | Dựng cây đơn vị và gán trưởng đơn vị | SCR-31, SCR-31-M1, SCR-31-M2, SCR-36, SCR-47 | EP-05-06→11 | MOD-05 | `departments` | Đủ |
| FR-21 | Quản lý chức danh và thứ bậc | SCR-32, SCR-36, SCR-47 | EP-05-12→15 | MOD-05 | `positions`, `position_roles` | Đủ |
| FR-22 | Quản lý vai trò và tổ hợp quyền | SCR-34, SCR-33, SCR-36 | EP-05-16→21 | MOD-05 | `roles`, `role_permissions` | Đủ · đã sửa `AU-12`, `AU-41`, `AU-54` |
| FR-23 | Quản lý hồ sơ nhân viên | SCR-36, SCR-35, SCR-36-M2, SCR-36-M3 | EP-05-22→26, 29, 30 | MOD-05 | `users`, `user_roles` | Đủ · đã sửa `AU-08` |
| FR-24 | Gán vai trò cho người dùng | SCR-36-M1, SCR-36, SCR-35, SCR-32 | EP-05-31, 32 | MOD-05 | `user_roles` | Đủ · đã sửa `AU-54` |
| FR-25 | Khoá và mở khoá tài khoản nhân viên | SCR-35-M1, SCR-35, SCR-36 | EP-05-27, 28 | MOD-05 | `users` | Đủ · đã sửa `AU-05`, `AU-54` |
| FR-26 | Xuất sơ đồ tổ chức | SCR-31 | EP-05-07 | MOD-05 | *đọc:* `departments`, `org_levels`, `users` | Đủ |
| FR-27 | Cấu hình nhận diện doanh nghiệp | SCR-37, SCR-08, SCR-02 | EP-04-08, 15 · EP-05-38→41 | MOD-05 | `tenant_settings` | Đủ · đã sửa `AU-08`, `AU-16` |
| FR-28 | Kiểm tra quyền ở tầng máy chủ | *nền* | EP-04-15 · EP-05-19, 31 | MOD-05 | `roles`, `role_permissions`, `user_roles` | Đủ |
| FR-29 | Quản lý danh mục lĩnh vực | SCR-39, SCR-40, SCR-41, SCR-51 | EP-06-01→05 · EP-08-01 | MOD-06 | `form_categories` | Đủ |
| FR-30 | Tạo và sửa thông tin chung mẫu đơn | SCR-41, SCR-40 | EP-06-06→10 | MOD-06 | `form_templates`, `form_fields`, `validation_rules` | Đủ |
| FR-31 | Dựng bố cục trường bằng kéo–thả | SCR-42, SCR-42-M2, SCR-43, SCR-52 | EP-06-12, 13 | MOD-06 | `form_templates`, `form_fields`, `validation_rules` | Đủ |
| FR-32 | Cấu hình ràng buộc và thông báo lỗi của trường | SCR-42-M1, SCR-42, SCR-43, SCR-52 | EP-06-12 | MOD-06 | `form_templates`, `form_fields`, `validation_rules` | Đủ · đã sửa `AU-53` |
| FR-33 | Xem trước mẫu đơn | SCR-43, SCR-42, SCR-44 | EP-06-07 | MOD-06 | *đọc:* `validation_rules`, `form_templates`, `form_fields` +1 | Đủ |
| FR-34 | Xuất bản, thu hồi, nhân bản mẫu đơn | SCR-40-M1, SCR-40-M2, SCR-40-M3, SCR-40, SCR-42, SCR-43 | EP-06-14→17 | MOD-06 | `form_templates`, `form_fields`, `validation_rules` | Đủ · đã sửa `AU-29`, `AU-32`, `AU-37` |
| FR-35 | Đánh phiên bản mẫu đơn và neo đơn vào đúng phiên bản | SCR-44, SCR-40, SCR-43, SCR-51, SCR-54 · *nền* | EP-06-15, 18, 19 | MOD-06 | `form_templates`, `form_fields`, `validation_rules` | Đủ |
| FR-36 | Quản lý vòng đời định nghĩa quy trình | SCR-45, SCR-46, SCR-49, SCR-41 | EP-07-01→08 | MOD-07 | `workflows`, `workflow_steps`, `workflow_step_conditions` | Đủ · đã sửa `AU-32` |
| FR-37 | Cấu hình bước quy trình và thứ tự | SCR-46, SCR-47, SCR-49 | EP-07-02, 12→15 | MOD-07 | `workflow_steps`, `workflow_step_conditions` | Đủ · đã sửa `AU-41` |
| FR-38 | Cấu hình điều kiện áp dụng bước | SCR-48, SCR-46, SCR-47, SCR-49, SCR-42 | EP-07-18→20 | MOD-07 | `workflow_step_conditions` | Đủ |
| FR-39 | Cấu hình phân công cho bước | SCR-47, SCR-58, SCR-46-M1 | EP-07-12, 13, 16, 17 · EP-08-28, 29 | MOD-07 | `workflow_steps`, `ticket_steps`, `ticket_approval_logs` | Đủ · đã sửa `AU-17`, `AU-26`, `AU-41` |
| FR-40 | Gán quy trình cho mẫu đơn | SCR-41, SCR-45, SCR-49, SCR-40 | EP-06-09, 11 · EP-07-01, 08 | MOD-07 | `form_templates` | Đủ |
| FR-41 | Sơ đồ quy trình tự sinh, chế độ chỉ xem | SCR-49, SCR-45, SCR-46, SCR-41 | EP-07-11 | MOD-07 | *đọc:* `workflow_step_conditions`, `workflow_steps`, `workflows` +2 | Đủ |
| FR-42 | Kiểm tra tính hợp lệ quy trình trước khi xuất bản | *nền* | EP-07-09, 10 | MOD-07 | `workflows` | Đủ · đã sửa `AU-29`, `AU-32` |
| FR-43 | Tạo và lưu nháp đơn | SCR-51, SCR-52, SCR-53, SCR-29 | EP-08-01→05 | MOD-08 | `tickets`, `ticket_field_values`, `ticket_attachments` | Đủ · đã sửa `AU-32` |
| FR-44 | Gửi đơn và sinh mã đơn | SCR-52, SCR-54, SCR-53 | EP-08-07 | MOD-08 | `tickets`, `ticket_steps`, `ticket_approval_logs`, `code_sequences` +1 | Đủ · đã sửa `AU-27`, `AU-37`, `AU-50` |
| FR-45 | Sinh danh sách bước thực thi | *nền* | EP-08-06, 07, 27 | MOD-08 | `tickets`, `ticket_steps`, `ticket_approval_logs`, `code_sequences` +2 | Đủ |
| FR-46 | Chọn người xử lý cho một bước | *nền* | EP-08-07, 16, 27→30 | MOD-08 | `tickets`, `ticket_steps`, `ticket_approval_logs`, `code_sequences` +2 | Đủ |
| FR-47 | Thu hồi đơn đã gửi | SCR-54-M6, SCR-54, SCR-53, SCR-54-M7 | EP-08-23 | MOD-08 | `ticket_transfer_requests`, `ticket_steps`, `tickets`, `ticket_approval_logs` | Đủ · đã sửa `AU-47`, `AU-52` |
| FR-48 | Danh sách đơn, tìm kiếm và lọc | SCR-53, SCR-54, SCR-29, SCR-08 | EP-08-08→13 | MOD-08 | *đọc:* `ticket_approval_logs`, `form_templates`, `ticket_steps` +12 | Đủ · đã sửa `AU-56` |
| FR-49 | Dòng thời gian tiến độ đơn | SCR-54, SCR-53 | EP-08-14, 15 | MOD-08 | *đọc:* `ticket_approval_logs`, `ticket_attachments`, `ticket_steps` +5 | Đủ |
| FR-50 | Xử lý bước: duyệt / từ chối / yêu cầu hiệu chỉnh | SCR-54-M1, SCR-54-M2, SCR-54-M3, SCR-54, SCR-53, SCR-55 | EP-08-16→18 | MOD-08 | `ticket_steps`, `tickets`, `ticket_approval_logs`, `workflow_steps` | Đủ · đã sửa `AU-39`, `AU-41` |
| FR-51 | Chuyển bước kế tiếp và kết thúc đơn | *nền* | EP-08-16, 17 | MOD-08 | `ticket_steps`, `tickets`, `ticket_approval_logs`, `workflow_steps` | Đủ |
| FR-52 | Chuyển tiếp hoặc trình cấp trên | SCR-54-M4, SCR-54 | EP-08-19, 20 | MOD-08 | `ticket_steps`, `tickets`, `ticket_approval_logs` | Đủ · đã sửa `AU-36`, `AU-38` |
| FR-53 | Hiệu chỉnh và gửi lại | SCR-55, SCR-54, SCR-53, SCR-54-M3 | EP-08-04, 18, 27, 46 | MOD-08 | `tickets`, `ticket_field_values`, `ticket_steps`, `ticket_approval_logs` | Đủ · đã sửa `AU-02`, `AU-39`, `AU-40`, `AU-47` |
| FR-54 | Ghi đè người xử lý | SCR-54-M5, SCR-54, SCR-53 | EP-08-21, 22 | MOD-08 | `ticket_steps`, `ticket_approval_logs` | Đủ |
| FR-55 | Xin chuyển việc được giao | SCR-54-M8, SCR-56, SCR-56-M1, SCR-56-M2, SCR-29 | EP-08-21, 25, 26, 31→33 | MOD-08 | `ticket_transfer_requests`, `ticket_approval_logs`, `ticket_steps` | Đủ · đã sửa `AU-32`, `AU-52` |
| FR-56 | Uỷ quyền phê duyệt | SCR-57, SCR-54, SCR-53 | EP-08-37→42 | MOD-08 | `approval_delegations` | Đủ · đã sửa `AU-32`, `AU-38` |
| FR-57 | Đính kèm, tải xuống và gỡ tệp | SCR-52, SCR-54, SCR-55 | EP-08-43→45 | MOD-08 | `ticket_attachments` | Đủ · đã sửa `AU-17`, `AU-32`, `AU-47`, `AU-55` |
| FR-58 | Đề nghị huỷ đơn đang xử lý | SCR-54-M7, SCR-56, SCR-56-M1, SCR-56-M2, SCR-54-M6 | EP-08-24, 34→36 | MOD-08 | `ticket_cancel_requests`, `ticket_approval_logs`, `tickets`, `ticket_steps` | Đủ · đã sửa `AU-32` |
| FR-59 | Thông báo trong ứng dụng | SCR-07, SCR-08, SCR-54, SCR-56 | EP-03-49 · EP-09-01→04 | MOD-09 | `notifications` | Đủ · đã sửa `AU-51` |
| FR-60 | Thư điện tử theo mốc sự kiện | *nền* | EP-03-28 | MOD-09 | `notifications` | Đủ · đã sửa `AU-01` |
| FR-61 | Cảnh báo bước quá hạn | *nền* | EP-08-08, 10 · EP-09-01 · EP-10-06 | MOD-08 | `notifications` | Đủ |
| FR-62 | Bảng điều khiển theo vai trò | SCR-10, SCR-29, SCR-53, SCR-21, SCR-26 | EP-10-01, 06 | MOD-10 | *đọc:* `service_packages`, `tenant_usages`, `invoices` +10 | Đủ · đã sửa `AU-57` |
| FR-63 | Báo cáo đơn theo đơn vị, lĩnh vực, trạng thái | SCR-59, SCR-53 | EP-10-07 | MOD-10 | *đọc:* `form_categories`, `form_templates`, `departments` +4 | Đủ |
| FR-64 | Báo cáo thời gian xử lý | SCR-60, SCR-53 | EP-10-09 | MOD-10 | *đọc:* `ticket_approval_logs`, `ticket_steps`, `tickets` +2 | Đủ · đã sửa `AU-56` |
| FR-65 | Báo cáo doanh thu nền tảng | SCR-26, SCR-17, SCR-18, SCR-10 | EP-03-24 · EP-10-02, 03 | MOD-10 | *đọc:* `payment_transactions`, `service_packages`, `invoices` +2 | Đủ |
| FR-66 | Báo cáo tăng trưởng tenant | SCR-27, SCR-13 | EP-10-04, 05 | MOD-10 | *đọc:* `tenant_subscriptions`, `tenants`, `service_packages` | Đủ |
| FR-67 | Xuất báo cáo ra tệp bảng tính | SCR-26, SCR-27, SCR-59, SCR-60, SCR-17, SCR-21, SCR-24, SCR-35, SCR-38, SCR-53 | EP-02-02 · EP-03-26, 33, 43 · EP-05-23 · EP-08-13 · EP-10-03, 05, 08, 10 | MOD-10 | *đọc:* `payment_transactions`, `service_packages`, `invoices` +14 | Đủ |
| FR-68 | Quản lý tài liệu tri thức | SCR-61, SCR-62, SCR-64 | EP-11-01→04, 06→09 | MOD-11 | `knowledge_documents` | Đủ · đã sửa `AU-32`, `AU-43`, `AU-55` |
| FR-69 | Phân quyền truy cập tài liệu | SCR-62, SCR-64, SCR-31, SCR-33 | EP-11-02, 03, 05, 08 | MOD-11 | `knowledge_documents` | Đủ |
| FR-70 | Cấu hình khoá truy cập dịch vụ mô hình ngôn ngữ | SCR-63, SCR-64 | EP-11-10→13 | MOD-11 | `tenant_settings` | Đủ · đã sửa `AU-33` |
| FR-71 | Hỏi đáp có trích dẫn nguồn | SCR-64, SCR-61 | EP-11-08, 14→18 | MOD-11 | `chat_sessions`, `chat_messages` | Đủ · đã sửa `AU-33`, `AU-41` |
| FR-72 | Bốn hàm tra cứu dữ liệu đơn từ có kiểm soát phạm vi | *nền* | EP-11-18 | MOD-11 | `chat_messages`, `chat_sessions` | Đủ |
| FR-73 | Đánh giá chất lượng câu trả lời | SCR-64 | EP-11-17, 19 | MOD-11 | `chat_messages` | Đủ |
| FR-74 | Kiểm soát và chặn vượt hạn mức gói | *nền* | EP-05-08, 25, 37 · EP-06-15 · EP-08-07, 43 · EP-11-02, 06, 18 | MOD-02 | `departments`, `users`, `user_roles`, `form_templates` +9 | Đủ · đã sửa `AU-55` |
| FR-75 | Bật/tắt mô-đun theo gói | *nền* | EP-04-15 | MOD-02 | *chỉ đọc* | Đủ · đã sửa `AU-49` |
| FR-76 | Màn hình kiểm chứng cô lập dữ liệu | SCR-28, SCR-08 | EP-01-01→05 | MOD-01 | *đọc:* `tenants`, `service_packages`, `role_permissions` +4 | Đủ · đã sửa `AU-41` |
| FR-77 | Nhật ký hoạt động trong phạm vi tenant | SCR-38, SCR-36, SCR-40, SCR-45, SCR-31 | EP-02-01, 02 | MOD-02 | *đọc:* `tenant_audit_logs`, `users`, `notifications` +13 | Đủ · đã sửa `AU-06` |
| FR-78 | Chuyển đổi ngôn ngữ giao diện | SCR-06, SCR-08 | EP-04-15, 17, 20 | MOD-02 | `users` | Đủ |
| FR-79 | Xuất và ẩn danh dữ liệu cá nhân của một nhân viên | SCR-36-M4, SCR-36-M5, SCR-36, SCR-38 | EP-05-33, 34 | MOD-05 | `users` | Đủ · đã sửa `AU-54` |
| FR-80 | Nhập nhân viên hàng loạt từ tệp bảng tính | SCR-65, SCR-35 | EP-05-35→37 | MOD-05 | `users`, `user_roles` | Đủ |

**Tổng:** 80/80 FR đủ bốn mắt xích · 45 FR có phát hiện chạm tới · 13 FR xử lý nền · FR-35 vừa có màn vừa xử lý nền.

---

## 4. Bảng đối chiếu dữ liệu ba tầng

**Đã đo:** 701 dòng trường ở `02` §14 → 238 trường nhập có cột nguồn, cả 238 trỏ vào cột có thật *(`check02.py`)*. **100** trường có ràng buộc độ dài: **88** bằng đúng `VARCHAR(n)` của `06`, **12** chặt hơn *(mật khẩu 8–100 trên cột băm 255; ô tìm kiếm)* — **0** trường dài hơn cột. **108** dòng bảng thân yêu cầu ở `07`: **0** tên camelCase lệch cột *(quy ước `07` §1.6)*, 0 trường không có cột. **135** cột `NOT NULL` không mặc định: 117 có trường API, **18** do máy chủ đặt *(băm mật khẩu, thông số kết nối, người gửi lấy từ phiên, mã quyền seed…)* — **0** cột bắt buộc thiếu đầu vào.

Chỉ liệt kê dòng có lệch:

| Trường (02) | Cột (06) | Field API (07) | Kiểu / validation từng nơi | Lệch |
|---|---|---|---|---|
| *Ngôn ngữ giao diện* — SCR-36 | `users.language` `VARCHAR(5)` NOT NULL DEFAULT `'vi'`, CHECK `vi`·`en` | `language` ⬜, mặc định `tenant_settings.default_language` *(L1217)* | `02`: ✅, **mặc định `tenants.default_language`** | Nguồn mặc định khác nhau — `AU-08` |
| *Ngôn ngữ* — SCR-02 | *(hiển thị)* | EP-04-08 trả `defaultLanguage` | `02`: mặc định `tenants.default_language` | Như trên — `AU-08` |
| *(không có trường nào)* | `tenant_settings.default_language` NOT NULL DEFAULT `'vi'` | Không điểm cuối nào nhận | — | Cột không có đầu vào ngoài seed — `AU-08` |
| *Logo* — SCR-37 | `tenant_settings.logo_url` `VARCHAR(500)` | EP-05-40 `file` | `02`: `png/jpg/jpeg/svg` ≤ 1 MB · `07` §8.8: như `02` · `07` §1.10: `jpg/jpeg/png` ≤ **2 MB** | `07` tự lệch — `AU-16` |
| *Trạng thái* — SCR-35, SCR-36 | `users.status` CHECK `ACTIVE`·`INACTIVE`·`LOCKED` | EP-05-27 `targetStatus` | Khoá: `02` → `INACTIVE` · `07` → `INACTIVE` · `06` §5.10 → `LOCKED` | `LOCKED` không có đường ghi — `AU-05` |
| *Trạng thái hoá đơn* — SCR-18 | `invoices.status` 5 giá trị | EP-03-30 | Đánh dấu đã thu từ: `02` `PENDING`,`FAILED` · `07` + `PROCESSING` · `06` §5.3 không có cạnh tay | `AU-04` |
| *Đơn vị*, *Chức danh* — SCR-36 | `users.department_id`, `position_id` cho NULL | `departmentId`, `positionId` ✅ | `02` ✅ · `07` ✅ | **Cố ý** — `07` L1217 *"bắt buộc ở giao diện dù cột cho phép rỗng"*. Ghi để không hỏi lại |
| *Đến ngày* — SCR-16 *(v1.1)* | `tenant_subscriptions.end_date` `DATE` NOT NULL, CHECK `end_date > start_date` | EP-03-21 `cycles` 1–5 | `02`: *"= Từ ngày + `duration_months`"* — **một** chu kỳ, không có ô số chu kỳ · `07`: `cycles × durationMonths` | Hai tầng khác độ dài kỳ; kéo theo quy tắc đẩy hạn sai — `AU-34` |
| *Mô-đun bật* — SCR-12 *(v1.1)* | `service_packages.features_json` `VARCHAR(1000)`; seed `{"ai":…,"report":…}` | `features: { tickets, report, ai }` | `02` SCR-12: `tickets` luôn bật · `07` §7.1 như `02` · seed `06` thiếu `tickets` | `AU-49` |
| *Ràng buộc trường* — SCR-42-M1 *(v1.1)* | `validation_rules` 9 cột rộng | `validation { isRequired, minLength, … }` | `02` ✅ · `07` ✅ · `03` ADR-08, `04` §5.6: *"`rule_type`, `rule_value`"* | Hai cột không tồn tại ở tầng giải thích — `AU-53` |
| *Trạng thái đơn cho sửa* — SCR-52, SCR-55 *(v1.1)* | `tickets.status` 7 giá trị | EP-08-04 · EP-08-43 · EP-08-45 | Sửa giá trị: `DRAFT`, `REVISION_REQUESTED`, `RECALLED` · sửa tệp: thiếu `RECALLED` | `AU-47` |

---

## 5. Ma trận phân quyền đối chiếu

Mỗi dòng một mã quyền của `01` Phụ lục A.1, cộng năm kiểu xác thực không dùng mã quyền của `07` §2. Cột *Role* lấy từ `01` A.2: **TA** = Quản trị doanh nghiệp *(đủ 38)*, **QL** = Quản lý, **NV** = Nhân viên *(hai vai trò mẫu, tenant sửa được)*. Cột *SCR* lấy từ `02` §11.3. Cột *API* đếm điểm cuối của `07` đòi quyền đó *(kể cả khi đòi một trong nhiều quyền)*. **38/38 quyền có ít nhất một điểm kiểm ở máy chủ** — khớp phép kiểm 2 của `07`.

| Role *(01 A.2)* | Mã quyền — chức năng *(01 A.1)* | SCR *(02 §11.3)* | API *(07)* | Khai báo ở 07 | Khớp? |
|---|---|---|---|---|---|
| TA · QL · NV | `ORG_VIEW` — Xem cây tổ chức; xuất sơ đồ tổ chức | SCR-31, SCR-30, SCR-36 | 3 · EP-05-01, 06, 07 | `ORG_VIEW` | ✓ |
| TA | `ORG_EDIT` — Thêm, sửa, xoá đơn vị | SCR-31, SCR-31-M1, SCR-31-M2 | 4 · EP-05-08→11 | `ORG_EDIT` | ✓ |
| TA | `ORG_LEVEL_EDIT` — Định nghĩa cấp tổ chức | SCR-30 | 4 · EP-05-02→05 | `ORG_LEVEL_EDIT` | ✓ |
| TA | `POSITION_VIEW` — Xem danh mục chức danh | SCR-32, SCR-36 | 1 · EP-05-12 | `POSITION_VIEW` | ✓ |
| TA | `POSITION_EDIT` — Quản lý chức danh | SCR-32 | 3 · EP-05-13→15 | `POSITION_EDIT` | ✓ |
| TA · QL | `USER_VIEW` — Xem danh sách nhân viên | SCR-35, SCR-36, SCR-31, SCR-47 | 3 · EP-05-22→24 | `USER_VIEW` | ✓ |
| TA | `USER_CREATE` — Tạo tài khoản nhân viên; nhập nhân viên hàng loạt từ tệp bảng tính | SCR-36 | 4 · EP-05-25, 35→37 | `USER_CREATE` | ✓ |
| TA | `USER_EDIT` — Sửa hồ sơ nhân viên; xuất và ẩn danh dữ liệu cá nhân | SCR-36 | 4 · EP-05-26, 30, 33, 34 | `USER_EDIT` | ✓ |
| TA | `USER_LOCK` — Khoá, mở khoá tài khoản | SCR-35-M1 | 2 · EP-05-27, 28 | `USER_LOCK` | ✓ |
| TA | `USER_RESET_PASSWORD` — Đặt lại mật khẩu cho nhân viên | SCR-36-M2 | 1 · EP-05-29 | `USER_RESET_PASSWORD` | ✓ |
| TA | `ROLE_VIEW` — Xem vai trò và tập quyền | SCR-33, SCR-34, SCR-36 | 3 · EP-05-16, 17, 21 | `ROLE_VIEW` | ✓ *(đã sửa `AU-12`)* |
| TA | `ROLE_EDIT` — Tạo, sửa vai trò; gán vai trò cho người dùng | SCR-33, SCR-34, SCR-36-M1 | 5 · EP-05-18→20, 31, 32 | `ROLE_EDIT` | ✓ *(đã sửa `AU-12`)* |
| TA | `CATEGORY_EDIT` — Quản lý danh mục lĩnh vực | SCR-39 | 5 · EP-06-01→05 | `CATEGORY_EDIT` | ✓ |
| TA · QL · NV | `FORM_VIEW` — Xem danh sách mẫu đơn; xem trước mẫu đơn | SCR-40, SCR-41, SCR-43, SCR-44, SCR-51 | 5 · EP-06-01, 06, 07, 18 · EP-07-08 | `FORM_VIEW` | ✓ |
| TA | `FORM_CREATE` — Tạo mẫu đơn; nhân bản mẫu đơn | SCR-41, SCR-40-M3 | 2 · EP-06-08, 17 | `FORM_CREATE` | ✓ |
| TA | `FORM_EDIT` — Sửa mẫu đơn, dựng bố cục, đặt ràng buộc, gán quy trình cho mẫu đơn | SCR-41, SCR-42, SCR-42-M1 | 7 · EP-06-09→13, 19 · EP-07-01 | `FORM_EDIT` | ✓ |
| TA | `FORM_PUBLISH` — Xuất bản mẫu đơn | SCR-40-M1 | 2 · EP-06-14, 15 | `FORM_PUBLISH` | ✓ |
| TA | `FORM_ARCHIVE` — Lưu trữ, thu hồi mẫu đơn | SCR-40-M2 | 1 · EP-06-16 | `FORM_ARCHIVE` | ✓ |
| TA · QL | `WORKFLOW_VIEW` — Xem quy trình | SCR-45, SCR-46, SCR-49 | 4 · EP-07-01, 02, 08, 11 | `WORKFLOW_VIEW` | ✓ |
| TA | `WORKFLOW_EDIT` — Tạo, sửa quy trình và các bước | SCR-46, SCR-47, SCR-48 | 14 · EP-07-03→07, 09, 12→15, 17→20 | `WORKFLOW_EDIT` | ✓ |
| TA | `WORKFLOW_PUBLISH` — Xuất bản quy trình | SCR-46-M1 | 2 · EP-07-09, 10 | `WORKFLOW_PUBLISH` | ✓ |
| TA | `ASSIGNMENT_RULE_EDIT` — Cấu hình luật chọn của bước *(FR-39 chiều 2)* | SCR-47 | 1 · EP-07-16 | `ASSIGNMENT_RULE_EDIT` | ✓ |
| TA · QL · NV | `TICKET_CREATE` — Tạo và gửi đơn; thu hồi đơn của mình; hiệu chỉnh và gửi lại; đính kèm và gỡ tệp *(thêm điều kiện: là người gửi đơn)* | SCR-51, SCR-52, SCR-54-M6 | 12 · EP-08-01→07, 23, 27, 43, 45, 46 | `TICKET_CREATE` ⚙ OWNER | ✓ |
| TA · QL · NV | `TICKET_VIEW_OWN` — Xem đơn của chính mình | SCR-53, SCR-54, SCR-29 | 4 · EP-08-09, 14, 15, 44 | `TICKET_VIEW_OWN` ⚙ OWNER, VIEWER | ✓ |
| TA · QL | `TICKET_VIEW_DEPT` — Xem đơn của đơn vị mình phụ trách | SCR-53, SCR-54, SCR-29, SCR-59 | 4 · EP-08-12, 14, 15, 44 | `TICKET_VIEW_DEPT` ⚙ DEPT_MANAGER, VIEWER | ✓ |
| TA | `TICKET_VIEW_ALL` — Xem toàn bộ đơn trong tenant | SCR-53, SCR-54, SCR-59, SCR-60 | 4 · EP-08-08, 14, 15, 44 | `TICKET_VIEW_ALL` ⚙ VIEWER | ✓ |
| TA · QL | `TICKET_APPROVE` — Duyệt, từ chối, yêu cầu hiệu chỉnh | SCR-54-M1, SCR-54-M2, SCR-54-M3 | 6 · EP-08-14→18, 44 | `TICKET_APPROVE` ⚙ ASSIGNEE, VIEWER | ✓ |
| TA · QL · NV | `TICKET_PROCESS` — Thực hiện bước xử lý | SCR-54-M1, SCR-58 | 7 · EP-08-14→16, 28→30, 44 | `TICKET_PROCESS` ⚙ ASSIGNEE, CANDIDATE, VIEWER | ✓ |
| TA · QL | `TICKET_FORWARD` — Chuyển tiếp, trình cấp trên | SCR-54-M4 | 2 · EP-08-19, 20 | `TICKET_FORWARD` ⚙ ASSIGNEE | ✓ |
| TA · QL | `TICKET_REASSIGN` — Ghi đè người xử lý; quyết định đề nghị chuyển việc | SCR-54-M5, SCR-56 | 5 · EP-08-21, 22, 31→33 | `TICKET_REASSIGN` ⚙ DEPT_MANAGER, HOLDER_MANAGER | ✓ |
| TA | `TICKET_CANCEL` — Huỷ đơn | SCR-54-M7, SCR-56 | 4 · EP-08-24, 34→36 | `TICKET_CANCEL` ⚙ HOLDER, OWNER | ✓ |
| TA · QL | `DELEGATION_MANAGE` — Thiết lập uỷ quyền phê duyệt | SCR-57 | 6 · EP-08-37→42 | `DELEGATION_MANAGE` ⚙ SELF | ✓ |
| TA · QL | `REPORT_VIEW` — Xem báo cáo | SCR-29, SCR-59, SCR-60 | 2 · EP-10-07, 09 | `REPORT_VIEW` | ✓ |
| TA · QL | `REPORT_EXPORT` — Xuất báo cáo ra tệp | SCR-59, SCR-60 | 3 · EP-08-13 · EP-10-08, 10 | `REPORT_EXPORT` | ✓ |
| TA | `KNOWLEDGE_MANAGE` — Quản lý tài liệu tri thức | SCR-61, SCR-62, SCR-63 | 13 · EP-11-01→13 | `KNOWLEDGE_MANAGE` ⚙ SCOPE_DOC | ✓ |
| TA · QL · NV | `KNOWLEDGE_QUERY` — Sử dụng trợ lý ảo | SCR-64 | 7 · EP-11-08, 14→19 | `KNOWLEDGE_QUERY` ⚙ SCOPE_DOC, SELF | ✓ |
| TA | `AUDIT_VIEW` — Xem nhật ký hoạt động của tenant | SCR-38 | 2 · EP-02-01, 02 | `AUDIT_VIEW` | ✓ |
| TA | `BRANDING_EDIT` — Cấu hình nhận diện doanh nghiệp | SCR-37 | 4 · EP-05-38→41 | `BRANDING_EDIT` | ✓ |
| SA | *System Admin — mọi màn phạm vi nền tảng* | SCR-28, SCR-11, SCR-14, SCR-16, SCR-12, SCR-12-M1, SCR-13, SCR-15 +19 | 59 · xem `07` §2 | `SA` ⚙ SELF | ✓ |
| TA | *Giữ vai trò hệ thống — không theo mã quyền* | SCR-28, SCR-66, SCR-19 | 6 · EP-01-01→03 · EP-03-50→52 | `TENANT_ADMIN` | ✓ *(đã sửa `AU-07` — EP-03-50→52 trỏ SCR-66)* |
| Mọi người dùng tenant | *Đã đăng nhập tenant, không đòi mã quyền* | SCR-07, SCR-08, SCR-05, SCR-09, SCR-06, SCR-53, SCR-29, SCR-57 +2 | 18 · xem `07` §2 | `AUTH` ⚙ ASSIGNEE, SELF, VIEWER | ✓ |
| Khách | *Không cần mã thông báo* | SCR-20, SCR-01, SCR-03, SCR-04, SCR-02 | 11 · EP-01-06 · EP-03-55 · EP-04-01, 03→05, 08, 09, 11→13 | `PUBLIC` | ✓ |
| Cổng thanh toán, người có liên kết | *Chỉ tin chữ ký trên tham số* | SCR-19, SCR-18, SCR-20 | 3 · EP-03-53, 54, 56 | `SIGNED` | ✓ |

**Tổng:** 244 điểm cuối = 147 đòi mã quyền + 59 `SA` + 6 `TENANT_ADMIN` + 18 `AUTH` + 11 `PUBLIC` + 3 `SIGNED`. **0** điểm cuối không khai kiểu xác thực.

---

## 6. Bảng BR → nơi thực thi

Đếm số lần mỗi mã xuất hiện ở từng nơi, bỏ changelog. **FE** = `02` Phần II *(màn hình)*; **Service** = `04` cộng `05`; **DB** = `06` §1–§11 *(ràng buộc, chỉ mục, mô tả cột)*; **API** = `07` §1–§16. Cột *Mục chính* chỉ ra chỗ đọc nhanh nhất. **87/87 BR còn hiệu lực được nhắc ở tầng máy chủ** *(Service, DB hoặc API)* — **0 BR chỉ kiểm ở giao diện**. `BR-71` và `BR-37` là quy tắc phủ định *(không tự chuyển đơn · không đánh phiên bản quy trình)* — thực thi bằng việc **không có** chức năng tương ứng.

| BR | Nội dung *(01, rút gọn)* | FE *(02 Phần II)* | Service *(04 · 05)* | DB *(06)* | API *(07)* | Kết luận |
|---|---|---|---|---|---|---|
| BR-01 | Mã tenant là duy nhất toàn nền tảng và không được sửa sau khi kích hoạ… | 2 · SCR-14, §15.7 | 04: 0 · 05: 0 | 3 · §1.2, §3.2.3 | 2 · §7.2, EP-03-10 · EP-03-09, 10, 12 | Máy chủ ✓ |
| BR-02 | Không xoá cứng tenant. Chỉ chuyển trạng thái trong vòng đời: khởi tạo … | 0 | 04: 0 · 05: 0 | 0 | 3 · §7.2, EP-03-17 · EP-03-16 | Máy chủ ✓ |
| BR-03 | Không xoá gói dịch vụ đang có hợp đồng tham chiếu. Chỉ đánh dấu ngừng … | 3 · SCR-11, SCR-12-M1, §15.7 | 04: 0 · 05: 0 | 1 · §8.1 | 2 · §7.1 · EP-03-05, 06 | Máy chủ ✓ |
| BR-04 | Thông số kết nối vùng dữ liệu của tenant phải được mã hoá khi lưu ; kh… | 0 | 04: 0 · 05: 0 | 0 | 1 · EP-03-10 · EP-03-10 | Máy chủ ✓ |
| BR-05 | Khởi tạo tenant gồm nhiều bước trên hai phạm vi dữ liệu khác nhau. Nếu… | 3 · SCR-14, SCR-15-M2, §15.7 | 04: 0 · 05: 0 | 0 | 2 · §7.2, EP-03-10 · EP-03-10, 14, 15 | Máy chủ ✓ |
| BR-06 | Nâng cấp cấu trúc dữ liệu cho nhiều tenant phải cô lập lỗi theo tenant… | 3 · SCR-22, §18.2 | 04: 0 · 05: 0 | 7 · §1.2, §3.2.9 | 1 · EP-03-35 · EP-03-35 | Máy chủ ✓ |
| BR-07 | Dữ liệu của tenant đã chấm dứt được giữ tối thiểu 90 ngày trước khi có… | 4 · SCR-15, SCR-15-M1, SCR-15-M3 | 04: 0 · 05: 0 | 2 · §3.2.3, §5.1 | 1 · EP-03-17 · EP-03-16, 17 | Máy chủ ✓ |
| BR-08 | Khi chuyển tenant sang gói có hạn mức thấp hơn mức đang sử dụng , Hệ t… | 2 · SCR-12, SCR-16-M1 | 04: 0 · 05: 0 | 0 | 2 · §7.1, EP-03-21 · 4 EP | Máy chủ ✓ |
| BR-09 | Mỗi kỳ hợp đồng có tối đa một hoá đơn còn hiệu lực tại một thời điểm. … | 4 · SCR-16, SCR-17-M1, §15.7 | 04: 0 · 05: 0 | 0 | 2 · §7.4, EP-03-25 · EP-03-25, 29 | Máy chủ ✓ · đã sửa `AU-32` |
| BR-10 | Kết quả thanh toán do dịch vụ bên ngoài gọi ngược phải được xác thực t… | 3 · SCR-18, SCR-20 | 04: 6 · §2.1, §2.3 · 05: 1 · §2 | 4 · §3.2.6, §5.3 | 2 · §1.7, EP-03-56 · EP-03-30, 54, 56 | Máy chủ ✓ · đã sửa `AU-04`, `AU-09`, `AU-30` |
| BR-11 | Không đăng nhập được nếu tenant đang tạm khoá, hết hạn hoặc đã chấm dứ… | 5 · §13.4, SCR-02, SCR-15-M1 | 04: 1 · §6.2.1 · 05: 0 | 0 | 2 · §9.3, EP-04-09 · EP-03-16 · EP-04-08, 09 | Máy chủ ✓ · đã sửa `AU-35` |
| BR-12 | Nền tảng phải luôn còn ít nhất một tài khoản System Admin đang hoạt độ… | 2 · SCR-25, §15.8 | 04: 0 · 05: 0 | 2 · §3.2.1, §5.10 | 1 · §7.6 · EP-03-46 | Máy chủ ✓ |
| BR-13 | Tài khoản phạm vi nền tảng và tài khoản phạm vi tenant là hai tập hoàn… | 2 · SCR-01 | 04: 0 · 05: 0 | 0 | 3 · §1.2, §7 · EP-03-45 · EP-04-01 | Máy chủ ✓ |
| BR-14 | Tên đăng nhập là duy nhất trong phạm vi một tenant , không duy nhất to… | 2 · SCR-02, SCR-36 | 04: 0 · 05: 0 | 0 | 3 · EP-01-05, §8.5 · 4 EP | Máy chủ ✓ |
| BR-15 | Mật khẩu tối thiểu 8 ký tự , có ít nhất một chữ cái và một chữ số (đã … | 5 · SCR-04, SCR-05, SCR-25 | 04: 3 · §6.1.2, §7.7 · 05: 0 | 1 · §3.3.4 | 3 · §7.6, EP-05-29 · 6 EP | Máy chủ ✓ |
| BR-16 | Mã tenant trong mã thông báo là nguồn duy nhất xác định tenant cho mọi… | 2 · SCR-02, SCR-28 | 04: 8 · §1.4, §2.4 · 05: 0 | 0 | 4 · §1.1, EP-01-03 · 6 EP | Máy chủ ✓ |
| BR-17 | Liên kết đặt lại mật khẩu có hiệu lực 30 phút và chỉ dùng được một lần | 2 · §15.3 | 04: 1 · §6.1.2 · 05: 1 · §2 | 4 · §1.2, §3.2.1 | 1 · §9.1 · 6 EP | Máy chủ ✓ |
| BR-18 | Sai mật khẩu 5 lần liên tiếp thì khoá tài khoản 15 phút . Đăng nhập đú… | 0 | 04: 5 · §6.1.2, §6.2.1 · 05: 1 · §2 | 3 · §3.2.1, §3.3.4 | 6 · §1.8, §9.1 · EP-04-01, 09 | Máy chủ ✓ |
| BR-19 | Cây tổ chức không được tạo vòng lặp : nếu A là cha của B thì B không t… | 4 · SCR-31, SCR-31-M1, §15.8 | 04: 0 · 05: 0 | 0 | 1 · §8.2 · EP-05-08→10 | Máy chủ ✓ |
| BR-20 | Cây tổ chức tối đa 5 cấp | 3 · SCR-30, §15.8 | 04: 0 · 05: 0 | 8 · §1.2, §3.3.1 | 1 · §8.1 · EP-05-02, 08 | Máy chủ ✓ |
| BR-21 | Cấp của đơn vị con phải là cấp liền sau cấp của đơn vị cha. Không nhảy… | 4 · SCR-31, SCR-31-M1, §15.8 | 04: 0 · 05: 0 | 1 · §3.3.2 | 2 · §8.1, §8.2 · 4 EP | Máy chủ ✓ |
| BR-22 | Không xoá đơn vị còn nhân viên hoặc còn đơn vị con. Phải điều chuyển h… | 4 · SCR-31, SCR-31-M1, SCR-31-M2 | 04: 0 · 05: 0 | 2 · §4.2, §11.3 | 1 · §8.2 · EP-05-11 | Máy chủ ✓ |
| BR-23 | Không xoá chức danh đang được gán cho nhân viên | 2 · SCR-32, §15.8 | 04: 0 · 05: 0 | 0 | 1 · §8.3 · EP-05-15 | Máy chủ ✓ |
| BR-24 | Người dùng không tự sửa được đơn vị, chức danh và vai trò của chính mì… | 2 · §11.2, SCR-06 | 04: 0 · 05: 0 | 0 | 1 · EP-04-15 · EP-04-17 | Máy chủ ✓ |
| BR-25 | Không xoá vai trò đang được gán cho người dùng | 2 · SCR-33, §15.8 | 04: 0 · 05: 0 | 2 · §4.2, §11.3 | 1 · §8.4 · EP-05-20 | Máy chủ ✓ |
| BR-26 | Vai trò hệ thống (Tenant Admin) không thể sửa, xoá, hay gỡ quyền . Đây… | 4 · §11.2, SCR-33, SCR-34 | 04: 0 · 05: 0 | 3 · §3.3.5, §9.2 | 2 · §8.4 · EP-05-19, 20 | Máy chủ ✓ |
| BR-27 | Tenant không được tạo quyền mới. Danh mục 38 quyền do Hệ thống định ng… | 4 · §11.2, §11.3, SCR-33 | 04: 0 · 05: 0 | 2 · §3.3.6, §11.2 | 1 · §8.4 · EP-05-18, 19, 21 | Máy chủ ✓ |
| BR-28 | Nhân viên chỉ xoá mềm , không xoá cứng, để giữ nguyên tham chiếu từ đơ… | 2 · SCR-36-M3 | 04: 0 · 05: 0 | 0 | 1 · §8.5 · EP-05-30 | Máy chủ ✓ |
| BR-29 | Người dùng không thể tự gỡ vai trò của chính mình | 3 · SCR-36-M1, §15.8 | 04: 0 · 05: 0 | 0 | 1 · EP-05-31 · EP-05-31, 32 | Máy chủ ✓ |
| BR-30 | Tenant phải luôn có ít nhất một người giữ vai trò Tenant Admin đang ho… | 5 · SCR-35, SCR-35-M1, SCR-36-M1 | 04: 0 · 05: 0 | 0 | 2 · §8.5, EP-05-31 · 5 EP | Máy chủ ✓ |
| BR-31 | Mỗi lần sửa một mẫu đơn đã xuất bản sẽ sinh ra một phiên bản mới ; phi… | 7 · §14.4, SCR-40-M1, SCR-41 | 04: 0 · 05: 0 | 9 · §1.2, §1.3 | 4 · §11.0, §11.2 · 6 EP | Máy chủ ✓ |
| BR-32 | Không xoá cứng mẫu đơn , chỉ chuyển sang trạng thái lưu trữ. Phiên bản… | 3 · §14.4, SCR-40, SCR-44 | 04: 0 · 05: 0 | 0 | 1 · §11.2 · EP-06-10, 16, 18 | Máy chủ ✓ |
| BR-33 | Mã trường là duy nhất trong phạm vi một mẫu đơn và được tham chiếu bởi… | 3 · SCR-42, §15.8 | 04: 0 · 05: 0 | 0 | 1 · EP-06-12 · EP-06-12, 13 | Máy chủ ✓ |
| BR-34 | Người dùng cuối chỉ nhìn thấy phiên bản đã xuất bản mới nhất của mỗi m… | 1 · SCR-51 | 04: 0 · 05: 0 | 0 | 2 · EP-06-15, §12.1 · EP-06-15 · EP-08-01, 02 | Máy chủ ✓ |
| BR-35 | Không xuất bản được mẫu đơn chưa có trường nào hoặc chưa gán quy trình | 3 · SCR-40, SCR-40-M1 | 04: 0 · 05: 0 | 0 | 1 · EP-06-15 · EP-06-14, 15 | Máy chủ ✓ |
| BR-36 | Số lượng mẫu đơn đã xuất bản không vượt quá hạn mức của gói dịch vụ | 2 · SCR-40-M1 | 04: 1 · §6.2.3 · 05: 1 · §2 | 1 · §6.2 | 2 · EP-06-15 · EP-06-14, 15 | Máy chủ ✓ |
| BR-37 | Quy trình không đánh phiên bản. Tính bất biến cho đơn đang chạy được b… | 0 | 04: 0 · 05: 0 | 0 | 1 · §10 · EP-07-03 | Phủ định — thực thi bằng việc không có chức năng |
| BR-38 | Các bước trong một quy trình luôn nối tiếp nhau theo thứ tự . Không có… | 3 · §14.5, SCR-46, SCR-46-M1 | 04: 1 · §6.2.4 · 05: 0 | 0 | 3 · §10, EP-07-09 · EP-07-09, 12, 15 | Máy chủ ✓ |
| BR-39 | Sửa quy trình không ảnh hưởng tới các đơn đang chạy dở | 1 · §14.5 | 04: 0 · 05: 0 | 0 | 2 · §10, §10.1 · 4 EP | Máy chủ ✓ |
| BR-40 | Điều kiện áp dụng bước phải được lưu có cấu trúc — gồm ba thành phần m… | 4 · §10.2, §14.5, SCR-48 | 04: 0 · 05: 0 | 0 | 1 · §10.3 · EP-07-19, 20 | Máy chủ ✓ |
| BR-41 | Quy trình phải có ít nhất một bước | 2 · SCR-46-M1 | 04: 0 · 05: 2 · §2, §9.1 | 0 | 1 · EP-07-09 · EP-07-09, 10 | Máy chủ ✓ |
| BR-42 | *[ĐÃ LOẠI v1.1] — thay bằng BR-87* | — | — | — | — | Không áp dụng |
| BR-43 | Luật chọn (FR-39 chiều 2) chỉ được áp dụng khi một bước giải ra nhiều … | 3 · §14.5, SCR-47 | 04: 0 · 05: 0 | 1 · §3.3.13 | 2 · §10.2, EP-07-16 · EP-07-16 | Máy chủ ✓ · đã sửa `AU-26` |
| BR-44 | Phân công một bước chạy đúng bốn giai đoạn theo thứ tự : (1) giải nhóm… | 2 · SCR-35-M1 | 04: 7 · §6.2, §6.2.6 · 05: 5 · §2 | 0 | 11 · §8.5, §10.2 · 4 EP | Máy chủ ✓ · đã sửa `AU-38` |
| BR-45 | Luật chia đều phải khoá bản ghi con trỏ xoay vòng khi cập nhật, để nhi… | 1 · SCR-50 | 04: 2 · §4.1, §6.2.6 · 05: 2 · §2, §4.1 | 1 · §3.3.13 | 4 · §1.7, EP-07-16 · EP-08-07, 16 | Máy chủ ✓ |
| BR-46 | Nếu không tìm được ứng viên nào, giao cho người dự phòng đã cấu hình; … | 8 · SCR-29, SCR-31, SCR-47 | 04: 1 · §6.2.4 · 05: 0 | 1 · §1.2 | 1 · EP-08-07 · EP-08-07, 16 | Máy chủ ✓ · đã sửa `AU-41` |
| BR-47 | Điều kiện áp dụng bước chỉ được tham chiếu tới các trường thuộc mẫu đơ… | 7 · SCR-40-M1, SCR-41, SCR-42 | 04: 0 · 05: 0 | 0 | 3 · EP-07-19, §11.2 · 6 EP | Máy chủ ✓ |
| BR-48 | Mã đơn sinh tự động khi gửi . Đơn ở trạng thái nháp chưa có mã | 3 · §12.5, SCR-52 | 04: 0 · 05: 0 | 0 | 1 · §12.1 · EP-08-03, 07 | Máy chủ ✓ |
| BR-49 | Mã đơn theo định dạng <Mã mẫu đơn>-<yyyyMM>-<4 chữ số> , ví dụ NP-2026… | 8 · SCR-40, SCR-40-M3, SCR-41 | 04: 2 · §4.1, §6.2.6 · 05: 5 · §2, §4.1 | 7 · §1.2, §3.3.24 | 5 · §1.7, §11.2 · EP-06-08, 17 · EP-08-07 | Máy chủ ✓ · đã sửa `AU-27` |
| BR-50 | Khi gửi đơn, Hệ thống sinh sẵn toàn bộ danh sách bước thực thi bằng cá… | 3 · §14.5, SCR-46 | 04: 0 · 05: 0 | 0 | 2 · §10, EP-08-07 · EP-08-06, 07 | Máy chủ ✓ |
| BR-51 | Một đơn tối đa 7 bước . Vượt quá, đơn tự đẩy lên Tenant Admin để can t… | 10 · SCR-45, SCR-46, SCR-52 | 04: 7 · §6.2, §6.2.4 · 05: 3 · §2, §4.2 | 2 · §1.2, §1.4 | 2 · EP-08-07, EP-08-20 · 5 EP | Máy chủ ✓ |
| BR-52 | Nhật ký là bảng chỉ ghi thêm — không sửa, không xoá — để giữ giá trị đ… | 6 · SCR-15-M3, SCR-24, SCR-36-M5 | 04: 3 · §8.1, §8.3 · 05: 0 | 5 · §3.2.8, §5.12 | 4 · §3, §5 · 4 EP | Máy chủ ✓ · đã sửa `AU-06` |
| BR-53 | Số đơn gửi trong tháng không vượt quá hạn mức của gói dịch vụ. Bộ đếm … | 1 · SCR-51 | 04: 1 · §6.2.6 · 05: 0 | 1 · §6.2 | 1 · EP-08-07 · EP-08-07 | Máy chủ ✓ |
| BR-54 | Người gửi chỉ thu hồi được đơn khi chưa có bước nào được xử lý . Đã có… | 7 · SCR-54, SCR-54-M6, SCR-54-M7 | 04: 0 · 05: 0 | 3 · §1.2, §3.3.26 | 1 · §12.4 · 4 EP | Máy chủ ✓ · đã sửa `AU-32`, `AU-52` |
| BR-55 | Từ chối và yêu cầu hiệu chỉnh bắt buộc nhập lý do. Lý do được lưu vào … | 7 · SCR-54, SCR-54-M2, SCR-54-M3 | 04: 0 · 05: 0 | 1 · §3.3.21 | 1 · EP-08-16 · 5 EP | Máy chủ ✓ |
| BR-56 | Với bước có nhiều người cùng có thẩm quyền, một người xử lý là đủ ; đơ… | 4 · SCR-53, SCR-54, SCR-54-M1 | 04: 0 · 05: 0 | 0 | 2 · §1.7, EP-08-16 · EP-08-16→18 | Máy chủ ✓ |
| BR-57 | Khi một bước được xử lý bởi người được uỷ quyền , nhật ký phải ghi rõ … | 3 · SCR-54, SCR-57 | 04: 1 · §6.2.7 · 05: 0 | 4 · §1.1, §1.2 | 2 · §12.2, §12.8 · EP-08-15, 16, 39 | Máy chủ ✓ · đã sửa `AU-38` |
| BR-58 | Phạm vi xem đơn của một người được quyết định bởi quyền được gán: TICK… | 1 · SCR-53 | 04: 4 · §4.1, §4.3 · 05: 3 · §2 | 0 | 4 · §1.6, §2.3 · 5 EP | Máy chủ ✓ |
| BR-59 | Không được chuyển tiếp đơn cho người đã từng xử lý đơn đó , nhằm chống… | 5 · §12.5, SCR-54-M4, §15.9 | 04: 3 · §6.2.7 · 05: 0 | 0 | 2 · EP-08-20 · EP-08-19, 20 | Máy chủ ✓ |
| BR-60 | Chỉ được chuyển tiếp lên cấp trên trong cây tổ chức , hoặc cho người c… | 5 · SCR-32, SCR-54-M4, §15.9 | 04: 2 · §6.2.7 · 05: 0 | 0 | 1 · EP-08-20 · EP-08-19, 20 | Máy chủ ✓ · đã sửa `AU-36` |
| BR-61 | Mỗi lần chuyển tiếp bắt buộc nhập lý do | 3 · SCR-54, SCR-54-M4 | 04: 2 · §6.2.7 · 05: 0 | 1 · §3.3.21 | 1 · EP-08-20 · EP-08-20 | Máy chủ ✓ |
| BR-62 | Yêu cầu hiệu chỉnh tối đa 3 lần cho một đơn. Vượt quá, đơn tự chuyển s… | 8 · §12.5, SCR-53, SCR-54 | 04: 1 · §6.2.7 · 05: 0 | 2 · §3.3.18, §5.5 | 1 · EP-08-16 · EP-08-18 | Máy chủ ✓ · đã sửa `AU-39` |
| BR-63 | Sau khi hiệu chỉnh và gửi lại, đơn quay về đúng bước đã yêu cầu hiệu c… | 3 · SCR-54-M3, SCR-55 | 04: 0 · 05: 0 | 0 | 2 · EP-08-16, EP-08-27 · EP-08-18, 27 | Máy chủ ✓ · đã sửa `AU-40` |
| BR-64 | Nếu dữ liệu sửa làm thay đổi kết quả đánh giá điều kiện , Hệ thống tín… | 2 · SCR-55 | 04: 0 · 05: 0 | 0 | 1 · EP-08-27 · EP-08-27 | Máy chủ ✓ · đã sửa `AU-40` |
| BR-65 | Người gửi chỉ sửa được đơn khi đơn ở trạng thái nháp , bị yêu cầu hiệu… | 4 · SCR-52, SCR-54, SCR-55 | 04: 0 · 05: 0 | 0 | 3 · §12.1, §12.9 · 6 EP | Máy chủ ✓ · đã sửa `AU-47` |
| BR-66 | Ghi đè người xử lý chỉ được chuyển sang người trong cùng đơn vị mà ngư… | 5 · SCR-54-M5, SCR-56-M1, §15.9 | 04: 0 · 05: 0 | 0 | 2 · §1.6, EP-08-20 · EP-08-21, 22, 32 | Máy chủ ✓ |
| BR-67 | Uỷ quyền không được tạo vòng : A uỷ quyền cho B thì B không được uỷ qu… | 3 · SCR-57, §15.9 | 04: 0 · 05: 0 | 0 | 1 · §12.8 · EP-08-39, 40 | Máy chủ ✓ |
| BR-68 | Mọi thông báo đều có bản trong ứng dụng ; thư điện tử chỉ là kênh bổ s… | 5 · SCR-07, §16.0, §16.4 | 04: 4 · §2.3, §7.2 · 05: 1 · §9.1 | 0 | 0 · EP-09-01 | Máy chủ ✓ |
| BR-69 | Nội dung thư theo ngôn ngữ mà người nhận đang chọn , không theo ngôn n… | 1 · §16.0 | 04: 5 · §5.6, §7.2 · 05: 3 · §2, §3.2 | 1 · §3.3.4 | 4 · §1.11, EP-05-25 · EP-04-11, 20 | Máy chủ ✓ |
| BR-70 | Gửi thư thất bại không được làm hỏng nghiệp vụ chính. Ghi nhật ký lỗi … | 5 · SCR-03, SCR-17-M1, SCR-36 | 04: 8 · §2.3, §3.3 · 05: 3 · §2, §4.1 | 2 · §3.3.27, §8.3 | 5 · §1.3, EP-03-10 · 7 EP | Máy chủ ✓ · đã sửa `AU-01` |
| BR-71 | Hệ thống chỉ cảnh báo quá hạn, không tự động chuyển đơn sang người khá… | 2 · §16.2, §17.2 | 04: 0 · 05: 2 · §2, §4.2 | 0 | 0 | Phủ định — thực thi bằng việc không có chức năng |
| BR-72 | Báo cáo thống kê theo người xử lý và theo tổng thời gian đơn , không t… | 2 · SCR-60 | 04: 0 · 05: 0 | 0 | 1 · EP-10-06 · EP-10-09 | Máy chủ ✓ |
| BR-73 | Mọi báo cáo chỉ truy vấn trong phạm vi vùng dữ liệu của tenant hiện tạ… | 1 · §14.7 | 04: 2 · §8.1 · 05: 0 | 0 | 1 · §13 · EP-10-07, 09 | Máy chủ ✓ |
| BR-74 | Người dùng chỉ xem được báo cáo trong phạm vi quyền của mình (xem BR-5… | 1 · SCR-29 | 04: 0 · 05: 0 | 0 | 2 · §13, EP-10-06 · 6 EP | Máy chủ ✓ · đã sửa `AU-57` |
| BR-75 | Danh tính người hỏi luôn lấy từ phiên đăng nhập phía máy chủ , không b… | 2 · §14.8, SCR-64 | 04: 0 · 05: 0 | 0 | 2 · §14, EP-11-18 · EP-11-18 | Máy chủ ✓ |
| BR-76 | Chức năng tra cứu đơn cấp đơn vị phải kiểm tra hai lớp : người hỏi có … | 5 · §11.2, SCR-29, SCR-59 | 04: 5 · §4.1, §4.3 · 05: 2 · §2 | 0 | 5 · §1.6, §12.2 · 5 EP | Máy chủ ✓ |
| BR-77 | Trợ lý chỉ đọc dữ liệu, không thực hiện thao tác ghi : không tạo đơn, … | 1 · SCR-64 | 04: 0 · 05: 0 | 0 | 1 · EP-11-18 · EP-11-18 | Máy chủ ✓ |
| BR-78 | Truy vấn tài liệu luôn giới hạn trong kho tri thức của đúng tenant hiệ… | 2 · §14.8, SCR-61 | 04: 5 · §3.2, §6.2.9 · 05: 2 · §2 | 0 | 3 · §14, EP-11-02 · 4 EP | Máy chủ ✓ |
| BR-79 | Câu trả lời dựa trên tài liệu bắt buộc kèm trích dẫn nguồn . Không tìm… | 1 · SCR-64 | 04: 0 · 05: 0 | 2 · §3.3.29, §3.3.31 | 3 · §14, EP-11-18 · EP-11-08, 18 | Máy chủ ✓ |
| BR-80 | Số lượt gọi trợ lý trong tháng không vượt quá hạn mức của gói dịch vụ | 2 · SCR-64 | 04: 2 · §6.2.9, §7.3 · 05: 0 | 0 | 1 · EP-11-18 · EP-11-18 | Máy chủ ✓ |
| BR-81 | Khi cơ cấu tổ chức thay đổi (đổi trưởng đơn vị, chuyển nhân viên sang … | 2 · SCR-58 | 04: 0 · 05: 0 | 0 | 2 · §8.2, §8.5 · EP-05-09, 10, 26 | Máy chủ ✓ |
| BR-82 | Tính tiền khi gia hạn và đổi gói — tách theo hướng (đã duyệt 18/09/202… | 4 · SCR-16, SCR-17-M1, SCR-18 | 04: 1 · §6.2.8 · 05: 1 · §2 | 1 · §5.3 | 10 · EP-03-21, §7.4 · EP-03-21, 25, 30 | Máy chủ ✓ · đã sửa `AU-34` |
| BR-83 | Đơn vị tiền tệ là VND , làm tròn tới đơn vị đồng , không hiển thị phần… | 5 · SCR-10, SCR-12, SCR-18 | 04: 0 · 05: 0 | 0 | 6 · §1.6, §7.1 · EP-03-25 · EP-10-02 | Máy chủ ✓ |
| BR-84 | Hạn mức mặc định của ba gói mẫu (đã duyệt 18/09/2026, CH-07) : Cơ bản … | 7 · SCR-12, §18.1.1 | 04: 0 · 05: 0 | 7 · §1.2, §3.2.2 | 2 · §7.1, §16.4 · EP-03-03 | Máy chủ ✓ |
| BR-85 | Tenant hết hạn tự chuyển sang trạng thái hết hạn khi có người thuộc te… | 1 · SCR-02 | 04: 3 · §4.3, §6.2.1 · 05: 0 | 2 · §5.1, §6.2 | 3 · §1.9, EP-04-09 · EP-04-09 | Máy chủ ✓ |
| BR-86 | Luật chọn (FR-39 chiều 2) chỉ xoay vòng hoặc so sánh trong phạm vi nhó… | 0 | 04: 1 · §6.2.4 · 05: 1 · §2 | 0 | 2 · §10, EP-07-16 · EP-07-10, 16 | Máy chủ ✓ · đã sửa `AU-26` |
| BR-87 | Quy trình phải có ít nhất một bước không gắn điều kiện áp dụng . Nếu m… | 5 · SCR-46, SCR-46-M1, SCR-49 | 04: 6 · §4.5, §6.2.4 · 05: 2 · §2, §9.1 | 1 · §3.3.13 | 5 · EP-07-09, §10.2 · 4 EP | Máy chủ ✓ · đã sửa `AU-50` |
| BR-88 | Thông báo về sự kiện phát sinh ở phạm vi nền tảng — hiện chỉ có hoá đơ… | 3 · SCR-37, §16.3, §18.2 | 04: 13 · §1.4, §2.4 · 05: 13 · §2, §3.2 | 9 · §1.2, §1.6 | 8 · §1.9, §6 · EP-03-50→52 | Máy chủ ✓ · đã sửa `AU-31`, `AU-51` |

**Tổng:** 87 BR còn hiệu lực · **87/87** có mặt ở tầng máy chủ · 0 chỉ ở giao diện hoặc không ở đâu.

**Máy trạng thái ↔ điểm cuối** *(lượt 4, phần hai)*. Soát 11 sơ đồ ở `06` §5, **80 dòng chuyển tiếp** *(59 cạnh giữa hai trạng thái, 21 cạnh vào hoặc ra `[*]`)*: mỗi cạnh do một điểm cuối hay một tác vụ nền thực hiện, và điểm cuối có chặn chuyển sai không.

| Sơ đồ | Cạnh không có đường gọi | Cạnh có đường gọi mà sơ đồ không vẽ | Phát hiện |
|---|---|---|---|
| §5.1 `tenants.status` | `PROVISIONING` không có lối ra khi luồng nền chết *(v1.1)* · `PENDING` mang nghĩa *"hiệu lực tương lai"* ở `02` nhưng `07` không dùng *(v1.1)* | `ACTIVE → TERMINATED` *(SCR-15, EP-03-16)* | `AU-03`, `AU-43`, `AU-44` |
| §5.2 `tenant_subscriptions.status` | `PENDING → ACTIVE`, `ACTIVE → EXPIRED` — tác vụ nền chỉ có ở `07` | — | `AU-13` |
| §5.3 `invoices.status` | — | `PENDING/PROCESSING/FAILED → PAID` bằng tay *(EP-03-30)*; `PROCESSING` hết hạn giao dịch | `AU-04`, `AU-09` |
| §5.4 `payment_transactions.status` | `SUSPICIOUS → FAILED` | — | `AU-04` |
| §5.5 `tickets.status` | `REVISION_REQUESTED → CANCELLED` *(nguồn: `02` UC-F08 A2)* | — · `PENDING → RECALLED` xoá bước bị khoá ngoại #47 chặn *(v1.1)* | `AU-02`, `AU-52` |
| §5.6 `ticket_steps.status` | — | — | Khớp |
| §5.7 mẫu đơn, quy trình | — | — | Khớp — `07` §11.0 *sao chép khi sửa* sinh `SUPERSEDED` đúng cạnh |
| §5.8 nâng cấp, sao lưu | `RUNNING`, `B_RUNNING` không có lối ra khi luồng nền chết *(v1.1)* | — | `AU-43` |
| §5.9 đề nghị chuyển việc, huỷ | — | — | Khớp |
| §5.10 `users.status` | `ACTIVE → LOCKED`, `LOCKED → ACTIVE` | `ACTIVE → INACTIVE` *(khoá)* | `AU-05` |
| §5.11 `knowledge_documents.status` | `UPLOADED`, `PROCESSING` không có lối ra khi luồng nền chết *(v1.1)* | — | `FAILED → PROCESSING` là EP-11-07 · `AU-43` |

**Nội dung BR có con số hoặc điều kiện** *(lượt 4, phần ba — thêm ở v1.1)*. Bảng trên và bảng 87 dòng ở đầu mục chỉ cho biết BR **được nhắc** ở tầng máy chủ. Đọc **nội dung** 37 BR có con số, ngưỡng hoặc điều kiện, so với ràng buộc `06` và phần *Xử lý* của `07`: **29 khớp** *(25 ✓, 4 ◐)*, **8 lệch** ở ít nhất một tài liệu — `BR-11` (`AU-35`), `BR-54` (`AU-52`), `BR-60` (`AU-36`), `BR-62` (`AU-39`), `BR-64` (`AU-40`), `BR-65` (`AU-47`), `BR-82` (`AU-34`), `BR-88` (`AU-31`). Bảng đủ 37 dòng ở **Phụ lục B**.

---

## 7. Bảng thuật ngữ lệch

Đếm số lần xuất hiện ở từng tệp *(không phân biệt hoa thường)*. Chỉ ghi khái niệm có lệch; actor, thực thể, module và tên trạng thái còn lại **dùng thống nhất** qua 7 tệp *(System Admin/SA · Tenant Admin/TA · Người dùng nội bộ/NDNB · tenant/doanh nghiệp · mẫu đơn · quy trình · uỷ quyền — chỉ một cách viết `uỷ`)*.

| Khái niệm | 01 | 02 | 04 | 05 | 06 | 07 | Tên thống nhất nên dùng |
|---|---|---|---|---|---|---|---|
| Luật chọn người xử lý trong nhóm ứng viên *(FR-39 chiều 2)* | §3.1: **luật phân công** · thân: *luật chọn* 33, *luật phân công* 8 | *luật phân công* 39 · *luật chọn* 22 | *luật chọn* 7 · *luật phân công* 1 | *luật chọn* 9 · 1 | *luật chọn* 4 | *luật chọn* 11 · *luật phân công* 3 | **Luật chọn** — cột `assignment_rule_type`; *luật phân công* chỉ còn trong lịch sử (`AU-26`) |
| Khoá tài khoản do Tenant Admin | *"khoá … khi nghỉ việc"* (FR-25) | khoá → `INACTIVE` | — | — | khoá → `LOCKED`; nghỉ việc → `INACTIVE` | `targetStatus: INACTIVE` | **Khoá = `LOCKED`**, nghỉ việc = xoá mềm (`AU-05`) |
| Ngôn ngữ mặc định của tenant | — | `tenants.default_language` | — | — | hai cột, hai nghĩa | `tenant_settings.default_language` | Người dùng mới: **`tenant_settings.default_language`**; thư nền tảng: `tenants.default_language` (`AU-08`) |
| *Thu hồi* | thu hồi đơn · thu hồi mẫu đơn *(`FORM_ARCHIVE`)* | 51 lần, cả hai nghĩa | + *thu hồi bể kết nối* · *mã thông báo không thu hồi được* | như `04` | `WITHDRAWN` = *thu hồi chủ động* | cả bốn nghĩa | Giữ *thu hồi* cho **đơn** (`RECALLED`); mẫu đơn → *rút khỏi sử dụng*; bể → *giải phóng*; mã thông báo → *vô hiệu hoá* (`AU-26`) |
| Đơn vị tổ chức | *đơn vị* 88 · *phòng ban* 18 · *bộ phận* 23 | 288 · 9 · 33 | 12 · 1 · 1 | 15 · 0 · 1 | 40 · 6 · 5 | 89 · 0 · 5 | **Đơn vị** *(`01` §3.1 đã định nghĩa)*. *Bộ phận* chỉ dùng trong tên cách xác định ứng viên *"theo bộ phận"* (`DEPARTMENT_POOL`) — không cần sửa |
| Ngoại lệ ghi từ nền tảng vào Tenant DB *(v1.1)* | BR-88: **bốn** | — | §1.4, §6.2.2: **hai** | L111: bốn · L203: **hai** | — | §1.9: bốn | **Bốn thao tác vòng đời** — FR-02, FR-03, FR-08, FR-09 (`AU-31`) |
| *Phiên* trong hệ thống không trạng thái *(v1.1)* | — | §5.8 *"một lần mỗi phiên"* | §4.3 *"một lần mỗi phiên"* | — | — | EP-09-02 *"một lần mỗi phiên … ở bất kỳ yêu cầu nào"* | Nói rõ *phiên* = một mã thông báo (`sub`, `iat`) — `AU-51` |
| *Kỳ* hợp đồng và *chu kỳ* gói *(v1.1)* | BR-82 *"× Số chu kỳ"*; FR-06 *"đẩy đúng bằng chu kỳ của gói"* | SCR-16 kỳ = **một** chu kỳ; SCR-18 *"đẩy một chu kỳ"* | — | — | `end_date` của kỳ | EP-03-21 kỳ = `cycles` chu kỳ; IPN *"đẩy một chu kỳ"* | **Kỳ** = một bản ghi `tenant_subscriptions`, dài 1 → 5 **chu kỳ**; hạn tenant theo `end_date` của kỳ (`AU-34`) |

---

## 8. Mã chết

**Kết quả: 0 mã chết.** Đã quét mọi lần xuất hiện của 18 họ mã ở 7 tệp và đối chiếu với tệp định nghĩa: FR 80 · BR 88 · NFR 53 · UC 63 · SCR 65 · popup 31 · MSG 97 · MAIL 9 · NOTI 12 · MOD 11 · EP 243 · ADR 24 · TD 42 · RR 17 · RB 12 · GĐ 8 · OS 12 · CH 23 · NT 27. Mọi bảng.cột nhắc ở `01`, `03`, `04`, `05`, `07` đều có trong 41 bảng *(trừ câu phủ định cố ý `tickets.form_version`)*.

*(bổ sung v1.1)* Phép quét *bảng.cột* của bản 1.0 chỉ bắt tên có tiền tố bảng. Quét thêm tên cột viết trần ở đoạn nói về một bảng cụ thể: **2 tên không tồn tại** — `rule_type`, `rule_value` ở `03` L546 và `04` L628, nói về `validation_rules` (`AU-53`). Một dịch vụ khai mà **không bên nào gọi**: `MailService.resend` ở `05` L565 (`AU-01`).

Những mã **không có định nghĩa nhưng hợp lệ**, đã xét từng chỗ: `CH-24`, `MAIL-10`, `SCR-66` *(mã kế tiếp còn trống)* · `FR-81` *(chỉ trong câu quy ước)* · `MSG-09`, `-19`, `-29`, `-39`, `-49` *(đầu dải ở tiêu đề nhóm §15)*. Bốn mã **đã loại** được nhắc đúng tư cách đã loại: `BR-42` 9 lần, `MSG-92` 3, `MSG-95` 5, `SCR-50` 12.

Chỗ duy nhất trỏ vào **thứ không còn** là dẫn chiếu mục:

| Mã | Xuất hiện ở | Không tìm thấy ở | Xử lý đề xuất |
|---|---|---|---|
| `02` §7.1 | `03` L197 · `04` L1344, L1377, L1693 · `07` L121 | `02` v2.7 — §7 chỉ còn bảng trỏ sang `07` | Trỏ sang `07` §1.3 → §1.5 (`AU-19`) |
| `02` §7.3 | `03` L59 | Như trên | Trỏ sang `07` §7.9 (`AU-19`) |
| `02` §7.3, §7.4 | `07` L56, L1097 · `06` L3261 | Như trên | **Giữ** — câu kể lịch sử bản cũ, đúng ngữ cảnh |
| `SCR-65` là *"mã còn trống"* | `02` L6761 | SCR-65 đã cấp | Đổi thành SCR-66 (`AU-21`) |
| *"`UC-D06` bước 3"* *(v1.1)* | `05` MOD-06 L367 | Phép kiểm chéo trường bị điều kiện tham chiếu nằm ở **bước 1** của `02` §3.6 | Sửa thành *"bước 1"* khi mở `05` ở đợt 4 — lỗi dẫn chiếu vặt, không cấp mã |

---

## 9. Cần tôi xác nhận

### 9.1. Mười ba câu hỏi — mỗi câu chặn một hoặc hai phát hiện

Câu 1 → 9 có từ bản 1.0; **câu 1 đổi đề xuất** và **câu 9 mở rộng** ở v1.1 sau khi đọc thêm. Câu 10 → 13 mới.

| # | Phát hiện | Câu hỏi | Đề xuất của báo cáo |
|---|---|---|---|
| 1 | `AU-02` | Người gửi có được **tự huỷ** đơn đang bị yêu cầu hiệu chỉnh không? `02` UC-F08 A2, §4.2 và `06` §5.5 nói có, nhưng SCR-55 không có nút và `07` không có điểm cuối | **Có** *(đổi ở v1.1)* — UC-F08 A2 đã thiết kế sẵn; bỏ đi thì người gửi kẹt, vì ở trạng thái này không thu hồi và không đề nghị huỷ được. Thêm nút ở SCR-55 *(việc giao diện)* và một điểm cuối |
| 2 | `AU-03` | System Admin có được **chấm dứt thẳng** một doanh nghiệp đang hoạt động, không qua tạm khoá? | **Có** — như màn hình và API hiện tại; thêm cạnh vào `06` §5.1, `02` §4.1 |
| 3 | `AU-04` | Đánh dấu đã thu thủ công có áp cho hoá đơn **đang xử lý** *(cổng không gọi ngược, hoặc số tiền lệch)* không? Và có cần nút *"xác nhận giao dịch sai"* không? | **Có** cho câu đầu; **không** cần nút — gỡ `SUSPICIOUS → FAILED` |
| 4 | `AU-05` | *Khoá tài khoản* và *nghỉ việc* là **một** trạng thái hay **hai**? | **Hai**: khoá = `LOCKED` *(mở lại được)*; nghỉ việc = xoá mềm `INACTIVE` + `deleted_at` |
| 5 | `AU-06` | Dọn nhật ký quá 12 tháng có được xoá dòng `DATA_DELETE` *(bằng chứng đã xoá dữ liệu doanh nghiệp)* không? | **Không** — giữ vĩnh viễn 4 loại hành động bằng chứng; ghi ngoại lệ vào `BR-52` |
| 6 | `AU-07` | Tenant Admin xem hợp đồng và hoá đơn ở **màn nào**? Cấp mã SCR-66 và đưa vào nhóm việc chờ Figma? | **Có** — việc giao diện số 13 |
| 7 | `AU-08` | Tenant Admin có được **đổi ngôn ngữ mặc định** cho người dùng mới không? | Tuỳ bạn. Nếu **không**: ghi cố định `vi`; nếu **có**: thêm một ô vào SCR-37 *(việc giao diện)* |
| 8 | `AU-09` | Khi người dùng bỏ dở ở trang cổng thanh toán, sau 15 phút hoá đơn có **tự trở lại thanh toán được** không? | **Có** — lần bấm *Thanh toán* kế tiếp tự đóng giao dịch cũ quá hạn |
| 9 | `AU-10`, `AU-32` | Cấp **một mã thông báo chung** cho mọi lỗi *"{đối tượng} đang ở trạng thái khác, thao tác không còn áp dụng"* — thay cho 6 mã đang bị mượn sai nghĩa ở **20** điểm cuối *(`MSG-64` ×3, `MSG-67` ×5, `MSG-104` ×3, `MSG-101`, `MSG-102`, `MSG-108`, `MSG-113` ×6)*? | **Có** — trả 409. EP-08-24, EP-08-26 cần câu riêng đúng chiều |
| 10 | `AU-37` | Đơn **nháp** của một mẫu đơn đã **thu hồi** có còn gửi đi được không? Và nháp của **phiên bản cũ** khi đã có phiên bản mới? | Thu hồi → **không** *(theo `02` UC-F02 E3, `01` FR-34 kb 3)*; phiên bản cũ → **có**, chạy theo cấu trúc lúc tạo *(`FR-35`)* |
| 11 | `AU-52` | Người gửi thu hồi đơn khi bước đầu **đã có đề nghị chuyển việc** — xoá luôn đề nghị, hay chặn thu hồi? | **Xoá đề nghị trong cùng giao dịch** — lịch sử còn ở `ticket_approval_logs`; chặn thì trái `BR-54` |
| 12 | `AU-36` | Người **cùng thứ bậc** chức danh *(không phải cấp trên trong cây)* có nhận chuyển tiếp được không? | **Có** — sửa `BR-60` thành *"cao hơn hoặc bằng"*, theo SCR-54-M4, `07`, `MSG-99` |
| 13 | `AU-44` | Tenant có **ngày hiệu lực ở tương lai**: khởi tạo ngay và chặn đăng nhập tới ngày *(như `07`)*, hay giữ chờ rồi mới khởi tạo *(như `02`, cần bộ định thời)*? | **Như `07`** — thêm kiểm `effective_date` ở EP-04-09 và một mã thông báo *"dịch vụ bắt đầu từ ngày {ngày}"* |

**Trả lời của người dùng — 06/10/2026.** Cả 13 câu chốt **theo đề xuất** ở cột cuối; riêng câu 7 người dùng ghi *"trước mắt đồ án chỉ áp dụng phạm vi trong nước"*, hỏi lại thì chốt: **cố định ngôn ngữ mặc định `vi`, vẫn giữ song ngữ `FR-78`** cho từng người. Năm điểm có nhiều cách sửa ngoài 13 câu cũng đã hỏi và chốt theo đề xuất: `AU-01` tác vụ nền tự gửi lại thư lỗi · `AU-34` giữ `cycles` 1–5, thêm ô *Số chu kỳ* ở SCR-16 · `AU-55` dung lượng tính tệp đính kèm và tài liệu tri thức · `AU-33` khoá riêng lỗi → ghi nhật ký, không rơi về khoá nền tảng · viết đặc tả chữ ngay cho năm chỗ bố cục màn hình *(SCR-66, nút ở SCR-55, ô ở SCR-16, khối điều khoản ở SCR-14, số popup SCR-36 — kèm việc giao diện K-08)*. Thêm một câu kéo theo câu 1: **thêm `NOTI-13` `TICKET_CANCELLED`** báo người đã yêu cầu hiệu chỉnh.

### 9.2. Đã xét, là cố ý — không tính lỗi

- **Bảy điều ở `CLAUDE.md`**: `02` Phần I có API · 17 màn *Rút gọn* · cột Role ghi actor chủ đạo · ba con số theo vai trò không cộng thành 64 · dãy MSG có khoảng trống · FR-35 ở cả §17.1 và §17.2 · §18.2 giữ 14 dòng gạch.
- **`06` §1.4 — ba chỗ khác `02` §18.2**: không thêm trạng thái *chờ huỷ*, không thêm cột mốc cân tải, không thêm cột đếm bước.
- **23 quyết định ở `07` §16.5**, đã soát từng cái với sáu tài liệu kia; có hai chỗ liên quan tới phát hiện nhưng bản thân quyết định không sai: điều kiện `TENANT_ADMIN` *(`AU-07` là chuyện màn hình, không phải chuyện quyền)* và *sao chép khi sửa* mẫu đơn.
- `EP-01-03` có mã tenant trên đường dẫn · nhóm trước đăng nhập 4 điểm cuối.
- `permissions` *(seed)* và `tenant_usages` *(bộ đếm nền — BR-88 v1.5)* không có điểm cuối ghi.
- FR-60, 74, 75, 78 thuộc module không có điểm cuối riêng — chúng là dịch vụ xuyên suốt.
- `departmentId`, `positionId` bắt buộc ở giao diện dù cột cho `NULL` · `amount`, `issueDate`, `dueDate` tuỳ chọn ở API vì máy chủ đặt mặc định.
- `07` §2 không in cột BR và mã MSG thành công mà `apispec.py` có — `07` chỉ cam kết mã lỗi.
- Không có `openapi.yaml` — `07` §1.13.
- *(v1.1)* `07` §16.4 loại D — mẫu đơn tạo bản ghi phiên bản mới **lúc sửa lần đầu** thay vì lúc xuất bản như `02` UC-D06 và `04` §6.2.3: `07` tự ghi là *"cách hiểu, không mâu thuẫn — kết quả dữ liệu như nhau"*. Đã soát: đúng, không tính lỗi.
- *(v1.1)* `04` §6.2.9 gọi mô hình ngôn ngữ **trước**, tìm kho véc-tơ **sau**; `07` EP-11-18 làm ngược lại. Thứ tự bên trong một điểm cuối, không đổi hợp đồng API — không tính lỗi *(chỉ phần lưu câu hỏi và bộ đếm vào `AU-41` mục 8)*.
- *(v1.1)* `06` CHECK `revision_count BETWEEN 0 AND 3` khớp `07` EP-08-18 — lần thứ 4 chuyển `REJECTED` **không** tăng bộ đếm. `ck_code_sequences_last` 0 → 9999 đã ở `AU-27`.
- *(v1.1)* 11 luồng UC của `02` §3 và 8 thuật toán §5 đọc toàn văn: ngoài `AU-02`, `AU-35`, `AU-37` → `AU-40`, `AU-44`, `AU-50`, `AU-51`, các bước còn lại khớp `07` *(thứ tự bốn giai đoạn `BR-44`, khoá bi quan, sinh mã đơn, uỷ quyền một tầng, tenant tự kéo)*.

### 9.3. Ngoài phạm vi bảy tài liệu — ghi để không mất

- `CLAUDE.md` bảng quy ước mã ghi *"Mã kế tiếp còn trống: **SCR-65**"* — sai như `AU-21`; đúng là **SCR-66**.
- `docs/tools/api07/apispec.py` chú thích `PROPOSED_MSG` còn ghi *"chưa có ở 02 §15, chờ duyệt"*, và `check07.py` phép 7 in *"4 mã MSG đề xuất"* — bốn mã đã duyệt, đã vào `02` v2.7.

---

## 10. Kế hoạch sửa đề xuất

Theo chiều lan truyền: sửa nguồn trước, tệp phụ thuộc sau. **Đợt 0 phải xong trước** vì 13 câu hỏi quyết định nội dung sửa của 14 phát hiện *(câu 9 chốt hai phát hiện `AU-10`, `AU-32`)*.

| Đợt | File sửa | Các phát hiện xử lý | Lý do làm đợt này |
|---|---|---|---|
| **0** | — | Trả lời §9.1 câu 1 → 13 | Mỗi câu chốt một hướng sửa; sửa trước khi chốt là sửa hai lần |
| **1** | `01` | `AU-06` *(BR-52, NFR-17)* · `AU-05` *(FR-25)* · `AU-26` *(§3.1)* · `AU-24` · *(v1.1)* `AU-34` *(FR-04 kb 1, FR-06 kb 1)* · `AU-36` *(BR-60, theo câu 12)* · `AU-45` *(FR-13)* · `AU-46` *(FR-02)* · `AU-47` *(BR-65, FR-57)* | Nguồn chân lý yêu cầu; `02` → `07` dẫn chiếu vào đây |
| **2** | `02` | `AU-03`, `AU-25` *(§4.1)* · `AU-04` *(SCR-18)* · `AU-05` *(SCR-35, SCR-35-M1)* · `AU-08` *(SCR-36, SCR-02)* · `AU-12` *(SCR-34)* · `AU-10`, `AU-32` *(một mã mới ở §15)* · `AU-21` · *(v1.1)* `AU-29` *(mục f của 7 màn, §13.4)* · `AU-34` *(UC-A05, SCR-16 chữ, SCR-18)* · `AU-35` *(UC-B02)* · `AU-36` *(UC-F07)* · `AU-37` *(SCR-51 hoặc UC-F02, theo câu 10)* · `AU-39` *(UC-F06)* · `AU-40` *(§5.5)* · `AU-44` *(UC-A02 A2, §4.1, theo câu 13)* · `AU-50` *(UC-F02)* · `AU-51` *(§5.8)* · `AU-52` *(§4.2, theo câu 11)* · `AU-02` *(chỉ khi chọn B ở câu 1)* | Nguồn chân lý thiết kế và màn hình. **Không** đụng bố cục — để đợt 7. Xong chạy lệnh đối soát `CLAUDE.md` và `check02.py`; cập nhật §13.5, §17.3, §18.3 |
| **3** | `03`, `04` | `AU-01` *(§7, §7.2, §8.1)* · `AU-09` *(§2.3, §6.2.8, §7.1, §7.6)* · `AU-11` · `AU-13` *(cả `03` TD-07)* · `AU-14` · `AU-18` *(cả `03` TD-41)* · `AU-19` · `AU-20` · `AU-24` · `AU-28` · *(v1.1)* `AU-30` · `AU-31` *(§1.4, §6.2.2)* · `AU-33` *(§7.6)* · `AU-35` *(§6.2.1)* · `AU-37` *(§6.2.6 E3)* · `AU-38` *(§6.2.7)* · `AU-41` *(9 chỗ, Phụ lục A)* · `AU-43` *(§8.1)* · `AU-50` · `AU-51` *(§4.3)* · `AU-53` *(ADR-08, §5.6)* · `AU-54` *(ADR-19, §6.2.5, §8.1)* | Kiến trúc lấy theo `01`, `02` đã sửa. Kết xuất lại sơ đồ bằng `check_mermaid.py` |
| **4** | `05` | `AU-01` *(`g_notify/`, L565)* · `AU-15` · *(v1.1)* `AU-31` *(MOD-01 giao diện, MOD-03 L203)* · `AU-54` *(§3.3 ghi chú)* · `AU-55` *(`QuotaCounterPort`)* · `AU-57` · `AU-02` *(`TicketRecallCancelService`, nếu chọn A)* · dẫn chiếu *"UC-D06 bước 3"* ở §8 | Cây thư mục theo `04` |
| **5** | `06` *(qua `dbspec.py`, `tpl1.md`, `tpl2.md`, `seed/` → `gen06.py` → `build06.py`)* | `AU-03` *(§5.1)* · `AU-04`, `AU-09` *(§5.3, §5.4)* · `AU-05` *(§5.10)* · `AU-06` *(§10)* · `AU-01` *(§8.1)* · `AU-02` *(§5.5, chỉ khi chọn B)* · `AU-22` · `AU-24` · *(v1.1)* `AU-43` *(§5.1, §5.8, §5.11)* · `AU-49` *(seed)* · `AU-52` *(§4 #47 ghi chú)* · `AU-56` *(§6.2, §6.4 — kèm `bench.py`)* | Máy trạng thái và ma trận CRUD theo `02` đã sửa. Xong chạy `check02.py` và chạy lại DDL trên MySQL 8.4 |
| **6** | `07` *(qua `apispec.py`, `tpl*.md` → `build07.py` → `check07.py`)* | `AU-03` *(L943)* · `AU-04` · `AU-05` *(EP-05-27)* · `AU-06` *(L952)* · `AU-09` *(EP-03-54)* · `AU-10`, `AU-32` *(20 điểm cuối)* · `AU-14` · `AU-16` · `AU-17` · `AU-19` · `AU-27` · `AU-07` *(cột SCR, sau đợt 7)* · *(v1.1)* `AU-02` *(điểm cuối mới, nếu chọn A)* · `AU-33` *(EP-11-18)* · `AU-34` *(EP-03-30, §7.9)* · `AU-37` *(EP-08-07)* · `AU-38` *(EP-08-20, §12)* · `AU-40` *(EP-08-27)* · `AU-44` *(EP-04-09)* · `AU-47` *(EP-08-43, 45)* · `AU-48` · `AU-52` *(EP-08-23)* · `AU-54` *(§1.2)* · `AU-36` *(chỉ khi chọn không ở câu 12)* | Tầng cuối; `sources.py` đọc thẳng `01`, `02`, `06` nên `check07.py` sẽ bắt lệch mới nếu có |
| **7** | `02` Phần II *(khi có Figma)* | `AU-07` *(SCR-66)* · `AU-08` *(ô ngôn ngữ ở SCR-37, nếu chọn)* · `AU-23` *(cùng K-08)* · K-01 → K-12 · *(v1.1)* `AU-42` *(điều khoản ở SCR-14)* · `AU-34` *(ô số chu kỳ ở SCR-16)* · `AU-02` *(nút huỷ ở SCR-55, nếu chọn A)* | Nhóm việc giao diện — theo quyết định đã có, chờ link Figma |

**Đối chiếu:** mọi mã `AU-01` → `AU-57` xuất hiện ít nhất một lần ở bảng trên — kiểm bằng lệnh ở §12.
---

## 11. Kết luận

> **Cập nhật v1.2 — 06/10/2026.** Cả 1 CHẶN, 13 CAO, 23 TRUNG BÌNH, 20 THẤP đã sửa; bộ kiểm tự động đều 0 lệch (§14). Theo tiêu chí của đề bài, bộ tài liệu **không còn phát hiện CHẶN hay CAO nào mở** — kết luận *chưa sẵn sàng* dưới đây là của bản 1.1 lúc rà.

- **Trạng thái: CHƯA SẴN SÀNG** sang bước lập kế hoạch triển khai — còn **1 CHẶN** và **13 CAO**.
- Phần lõi vẫn vững: 0 mã chết · 80/80 FR đủ chuỗi truy vết · 38/38 quyền có điểm kiểm · 87/87 BR có mặt ở tầng máy chủ · 0 lệch độ dài hay tên trường giữa ba tầng · cơ chế cô lập dữ liệu không bị phát hiện nào chạm tới. **Bản 1.1 không đổi kết luận này** — 29 phát hiện mới đều nằm ở hành vi, không nằm ở cấu trúc.
- Chỗ phải sửa tập trung ở **bốn nhóm**: vòng đời trạng thái *(`AU-02` → `AU-05`, `AU-43`, `AU-44`, `AU-52`)*; **`04` chưa theo kịp `07`** *(`AU-30`, `AU-31`, `AU-35`, `AU-38`, `AU-41`)*; **`02` Phần I lệch Phần II** *(`AU-35`, `AU-37`, `AU-39`)*; và **tiền, hạn hợp đồng** *(`AU-04`, `AU-09`, `AU-34`)*.

**Việc bắt buộc hoàn thành trước khi viết dòng code đầu tiên:**

1. Trả lời 13 câu ở §9.1.
2. **`AU-01`** — chốt cơ chế gửi lại thư lỗi, để kịch bản 3 của FR-60 đạt được.
3. **`AU-02` → `AU-05`, `AU-52`** — thống nhất năm chỗ vòng đời *(đơn tự huỷ · chấm dứt tenant · đối soát hoá đơn · khoá tài khoản · thu hồi đơn có đề nghị chuyển việc)* giữa `02`, `06`, `07`.
4. **`AU-06`** — ghi ngoại lệ dọn nhật ký vào `BR-52` và danh sách giữ vĩnh viễn vào `06` §10.
5. **`AU-07`** — ghi màn Tenant Admin xem hoá đơn vào nhóm việc giao diện, và đổi cột SCR ở `07`.
6. **`AU-08`** — `02` lấy ngôn ngữ mặc định từ `tenant_settings`.
7. *(v1.1)* **`AU-30`** — `04` đổi IPN sang GET trước khi ai đó viết `@PostMapping`.
8. *(v1.1)* **`AU-34`** — một quy tắc đẩy hạn tenant theo `end_date` của kỳ; sửa `01` FR-04 kb 1.
9. *(v1.1)* **`AU-35`, `AU-37`, `AU-38`** — `02` Phần I, `04` theo đúng `01` và Phần II ở ba hành vi người dùng thấy được.
10. Chạy lại `check02.py`, `check07.py` và lệnh đối soát của `CLAUDE.md` sau mỗi đợt ở §10.

Hai mươi ba phát hiện TRUNG BÌNH và hai mươi phát hiện THẤP **không chặn**, nhưng nên làm cùng đợt với tệp tương ứng để khỏi mở tệp hai lần. Hai phát hiện TRUNG BÌNH gắn **[BỔ SUNG BẮT BUỘC]** — `AU-42` *(NFR-44 đang chắc chắn trượt)* và `AU-43` *(trạng thái kẹt vĩnh viễn)* — nên coi như việc phải làm, không phải việc nên làm.
---

## 12. Phương pháp và bộ lệnh tái lập

**Chỉ đọc bảy tài liệu.** Bản 1.0 và 1.1 đều không sửa tài liệu nào trong bảy tệp; trong repo chỉ có hai tệp của việc rà soát là báo cáo này và `docs/tools/audit/gen_tables.py` *(sinh ba ma trận §3, §5, §6)*. Các phép đếm khác chạy bằng script Python tại chỗ, đặt `PYTHONDONTWRITEBYTECODE=1` để không sinh `__pycache__`. Mã băm bảy tệp — **trùng nhau ở lúc bắt đầu bản 1.0, lúc kết thúc bản 1.0 và lúc kết thúc bản 1.1** *(30/09/2026)*:

```text
d6be991dd71630553d76aa67fc47ee7cdfaca671  01-requirements.md
c1f2d5a2816fc2af2de5cac03ac873f80dbe9471  02-specification.md
963157d79f89a6b45640a02b2258f6c71307f9b8  03-tech-stack.md
2025f08abf87b2bacccdf78301718fbeb7bf1309  04-architecture.md
5d74e0797d71673d699d5660e58cd2ada0d6861f  05-module-structure.md
7d2d753410e813ce2b7993009a8e56b490388876  06-database-design.md
e5777c70e99bee595f2adfaa4de30f2ad3a94ee6  07-api-specification.md
```

**Đọc bằng mắt.** Ghi đúng phần đã đọc; phần chỉ đo bằng script ghi riêng ở dưới, không tính là đã đọc.

| Tệp | Bản 1.0 | Thêm ở bản 1.1 |
|---|---|---|
| `01` | §3.1, §9, Phụ lục A.1–A.2, các dòng FR/BR/NFR có trong phát hiện | **§5 → §8 toàn văn** *(80 FR, 88 BR, 53 NFR, 12 RB, 8 GĐ)* · §9 đọc lại |
| `02` | §4.1, §4.2, §4.5, §7, §15, bảng MAIL/NOTI §16 · SCR-02 *(một phần)*, 07, 09, 13, 15, 15-M1, 17-M1, 18, 19 *(một phần)*, 34, 35, 35-M1, 36, 37, 54 *(mục e)*, 55 | **§3 toàn văn** *(11 luồng UC)* · **§4, §5 toàn văn** *(5 máy trạng thái, 8 thuật toán)* · **§15 toàn văn** · SCR-02 mục a → c · SCR-16 bảng trường và hành động · SCR-46-M1 bảy mục kiểm · SCR-54-M4 · dòng *Tiếp tục đơn nháp* ở SCR-51 |
| `03` | vài dòng §3.2, §3.7, §3.9, §3.10, ADR-15, changelog 2.2 và 2.4 | **§1 toàn văn** *(42 TD)* · **§6 toàn văn** *(24 ADR)* |
| `04` | §4.5, §6.3, §7, dòng tác vụ nền §8.1, §10 | **§2.2 → §2.4** · **§4 toàn văn** · **§6.1, §6.2 toàn văn** *(10 sơ đồ tuần tự)* · **§7, §8 toàn văn** |
| `05` | §4.1, §4.2, §7 | **§1 → §3 toàn văn** *(đặc tả 11 module, đồ thị, 6 vòng, 4 cổng)* |
| `06` | §5 đủ 11 sơ đồ, §7, vài dòng §1, §8, §9, §10, danh sách CHECK | **§6 toàn văn** *(44 chỉ mục, số phận, cố ý không tạo, EXPLAIN)* · **§4 toàn văn** *(74 khoá ngoại — soát hành vi xoá với mọi thao tác xoá của `07`; chỉ vướng ở `AU-52`)* · §3: **67 ghi chú cột** có dẫn chiếu sang tài liệu khác hoặc sang BR, FR, NFR · 55 CHECK không phải liệt kê ở §11 · CHECK 12 loại thông báo ↔ loại `07` ghi · seed `service_packages` |
| `07` | §1.1 → §1.6, §1.10, §1.12, §1.13, §7.2 → §7.9, §8.5, §8.8, §12.4, §12.5 | **§1 toàn văn** · **§4 → §14 toàn văn** *(đặc tả 11 module)* · §16.4, §16.5 |

**Đọc bằng script:** 701 dòng trường và 644 dòng hành động của `02` §14 · 446 cột của `dbspec.py` · 243 điểm cuối của `apispec.py` · 108 dòng thân yêu cầu của `07` · số lần nhắc 88 BR và 53 NFR ở từng tệp · *(v1.1)* 97 mã MSG ↔ `err`/`ok` của danh mục và cụm `<HTTP> MSG-xx` ở văn xuôi `07` · cột *Dùng ở* của `02` §15 ↔ mã nhắc ở từng màn §14 · bảng điểm §1.

**Tái dùng bộ đọc có sẵn** — `docs/tools/api07/sources.py`, `apispec.py`, `docs/tools/db06/dbspec.py`. Mỗi con số lấy từ ba tệp này đã đếm lại trên Markdown thô ít nhất một lần.

```bash
# Git Bash, đứng ở docs/
sha1sum 0*.md                                                   # mã băm — phải khớp khối trên nếu chưa sửa gì
export PYTHONIOENCODING=utf-8 PYTHONDONTWRITEBYTECODE=1
python tools/db06/check02.py                                    # mốc: 3 phép, phải 0 lệch
python tools/api07/check07.py                                   # mốc: 10 phép, phải 0 lệch
python tools/audit/gen_tables.py                                # sinh lại §3, §5, §6 — in "FR đủ 80 · BR máy chủ 87/87"

# §0 — đếm lại số liệu chính
grep -cE '^\| \*\*FR-[0-9]{2}\*\* \|' 01-requirements.md       # 80
grep -cE '^\| \*\*BR-[0-9]{2}\*\* \|' 01-requirements.md       # 88
grep -cE '^### SCR-[0-9]{2} ' 02-specification.md              # 65 (64 + SCR-50)
grep -cE '^\| EP-[0-9]{2}-[0-9]{2} \|' 07-api-specification.md # 243

# Lượt 9 — mã chết: mọi mã của 18 họ ở 7 tệp, so với tập định nghĩa (dòng bảng in đậm ở tệp gốc)
#   → chỉ còn CH-24, FR-81, MAIL-10, SCR-66, MSG-x9 — đều hợp lệ (§8)
# Lượt 9 — dẫn chiếu mục: mọi "`0X` §a.b" so với tiêu đề có thật của tệp X
#   → chỉ lệch 02 §7.1, §7.3, §7.4 (§8)

# Lượt 4 — máy trạng thái: in 80 dòng chuyển tiếp của 11 sơ đồ ở 06 §5 để đối chiếu tay với 07
awk '/^## 5\. TRẠNG THÁI/,/^## 6\. CHỈ MỤC/' 06-database-design.md | grep -E '^###|-->'

# Lượt 2 — các dòng lệch ở §4
grep -n 'tenants.default_language' 02-specification.md          # L3085, L5534 — AU-08
grep -n 'Ảnh đại diện, logo' 07-api-specification.md             # L204 — AU-16

# --- v1.1 ---
# Bảng §2 đủ 57 dòng, đúng 1 · 13 · 23 · 20
grep -c '^| \*\*AU-' audit-01-07.md                             # 57
grep '^| \*\*AU-' audit-01-07.md | grep -o '| \*\*\(CHẶN\|CAO\|TRUNG BÌNH\|THẤP\)\*\* |' | sort | uniq -c
grep -c '^#### `AU-' audit-01-07.md                             # 57 — năm phần của từng phát hiện
# AU-30 — IPN còn POST ở 04: 5 dòng (L164, L200, L264, L1227, L1632); 07 là GET
grep -n 'POST.*IPN\|IPN.*POST\|`POST` gọi ngược' 04-architecture.md
# AU-31 — "hai ngoại lệ" còn sót: 3 dòng (04 L134, L824 · 05 L203)
grep -n 'hai thao tác vòng đời\|một trong hai ngoại lệ\|Hai ngoại lệ vòng đời' 04-architecture.md 05-module-structure.md
# AU-29 — bốn mã v2.7 không màn nào nhắc: đếm ở 02 Phần II ngoài §15 → 0
awk '/^# PHẦN II/,/^# 15\. /' 02-specification.md | grep -c 'MSG-17\b\|MSG-58\|MSG-59\|MSG-113'
# AU-53 — hai cột không tồn tại
grep -n 'rule_type`\?/\?`\?rule_value\|`rule_type`, `rule_value`' 03-tech-stack.md 04-architecture.md
# AU-55 — QuotaCounterPort đếm 5 thứ, QuotaService kiểm 6
grep -n 'Mức dùng hiện tại:\|kiểm 6 hạn mức' 05-module-structure.md
# AU-52 — khoá ngoại RESTRICT từ đề nghị chuyển việc tới bước
grep -n 'Bước có đề nghị không bị xoá' 06-database-design.md
# Phụ lục D — 10 dòng: 7 điểm cuối trả mailSent/mailFailed + 3 dòng quy ước (§1.3 ×2, §16.5)
grep -c 'mailSent\|mailFailed' 07-api-specification.md
```

Các phép dài hơn *(ghép FR ↔ SCR ↔ EP ↔ module ↔ bảng; so bảng trường `02` ↔ `dbspec` ↔ bảng thân `07`; so quyền của điểm cuối với quyền nêu ở màn; so mã HTTP ↔ loại MSG; đếm BR, NFR theo tệp; bảng điểm §1)* là script Python chạy tại chỗ, nhập `sources.py`, `apispec.py`, `dbspec.py` — cách ghép đã mô tả ở đầu §3 → §6 và đầu mỗi phụ lục.

### 12.1. Giới hạn còn lại sau bản 1.1

Bản 1.1 **đã phủ đủ chín lượt** của đề bài: mỗi lượt có kết quả đo và bảng tổng *(§2.3)*. Những phần dưới đây vẫn **chưa đọc bằng mắt** — chỉ đo bằng máy hoặc chưa đụng tới. Có thể còn phát hiện chưa thấy ở đó, chủ yếu là lệch **nghĩa** giữa từng màn hình và điểm cuối.

| Lượt | Đã làm | Còn chưa làm |
|---|---|---|
| 1 | Khớp mã FR ↔ SCR ↔ điểm cuối ↔ module ↔ bảng · bảng mà hành động màn ghi ↔ bảng mà điểm cuối ghi · 10 sơ đồ tuần tự ↔ điểm cuối | Đọc **từng hành động** của 48 màn chưa đọc để so nghĩa với điểm cuối *(644 dòng hành động mới đo bằng máy)* |
| 2 | So máy: độ dài, bắt buộc, tên trường, cột bắt buộc · 55 CHECK · seed gói | Đọc bảng trường của 48 màn còn lại |

Chưa đọc: `01` §1 → §4, §10, §11 *(trừ CH-13)*, Phụ lục B → G · `02` §1, §2, §6 *(đo bằng `check02.py`)*, §8, §10 → §13, §16 → §18, và phần lớn §14 · `03` §2 → §5 *(trừ vài dòng)* · `04` §1, §2.1, §3, §5, §9 *(chỉ tìm bằng lệnh)* · `05` §4.3, §5, §6, §8, §9 · `06` §1, §2, phần mô tả cột của §3 không có dẫn chiếu *(đo bằng `check02.py`)*, §7 → §12 *(trừ vài dòng)* · `07` §2, §3, §15 *(sinh từ `apispec.py`, đo bằng `check07.py`)*, §16.1 → §16.3. Đo tải k6 *(NFR-01, 07, 08)* cần ứng dụng chạy thật — Giai đoạn 3.

---

## 13. Phụ lục — bảng tổng của từng lượt

*Thêm ở v1.1.* Bản 1.0 mới ghi kết quả đo của lượt 1 → 4 và lượt 9 vào §3 → §8; lượt 5 → 8 đo mà chưa ghi bảng. Sáu phụ lục dưới đây là bảng tổng đó, cộng hai phần mới đọc: mười sơ đồ tuần tự và nội dung BR có con số. Ký hiệu: ✓ khớp · ✗ lệch *(kèm mã phát hiện)* · ◐ khớp có ghi chú, không cấp mã.

### Phụ lục A — Mười sơ đồ tuần tự của `04` ↔ điểm cuối `07` *(lượt 1, 4)*

| # | Sơ đồ `04` | Điểm cuối `07` | Đường dẫn, phương thức | Thứ tự bước | Nhánh lỗi | Phát hiện |
|---|---|---|---|---|---|---|
| 1 | §4.3 Vòng đời một request | Mọi `/api/t/**` *(ví dụ EP-08-08)* | ✓ `GET /api/t/tickets`, `Bearer`, `Accept-Language` | ✓ `JwtAuthFilter` → `TenantFilter` → tự kéo → `@PreAuthorize` → controller → service | ✓ 401, 404, 403, 422, 429 · ◐ thiếu 503 `MSG-51` và nhánh chặn *ép đổi mật khẩu* của EP-04-14 — thêm cùng lượt `AU-41` | — |
| 2 | §6.2.1 Đăng nhập tenant | EP-04-08, EP-04-09 | ✓ `GET` thông tin công khai · `POST /api/t/abc/auth/login` | ✗ kiểm trạng thái tenant **trước** mật khẩu | ✓ E1 404, E3 401, E4 429, E5 403 · ✗ E2 đặt sai chỗ · thiếu 429 `MSG-17` | `AU-35`, `AU-11` |
| 3 | §6.2.2 Khởi tạo tenant | EP-03-10, 13, 14 | ✓ `POST` · `202` | ✓ khớp 14 bước `02` UC-A02 và 6 bước con | ✗ E1 **409** ↔ 400 `MSG-63` · ✓ E2 xoá CSDL dở · ✓ E3 giữ CSDL · ✓ E4 thư | `AU-41` mục 1 |
| 4 | §6.2.3 Dựng và xuất bản mẫu đơn | EP-06-12, 07, 15 | ✓ `PUT` bố cục · `GET` cấu trúc · `POST` xuất bản | ◐ tạo phiên bản **lúc xuất bản** — `07` tạo lúc sửa *(§16.4 loại D, cố ý)* | ✓ 3 × 422 *(`MSG-113`, `MSG-87`)* · ✓ 429 `MSG-43` | — |
| 5 | §6.2.4 Khai quy trình | EP-07-12, 13, 15, 16, 19, 10 | ✗ *"PUT danh sách bước"* ↔ `POST` từng bước + EP-07-15 · ✗ luật chọn trong thân bước ↔ EP-07-16 | ✓ | ✗ 422 *thiếu người dự phòng* không có ở `02`/`07` · ✗ thiếu nhánh FR-39 kb 2 · ✓ 422 BR-87 | `AU-41` mục 2, 3, 4 |
| 6 | §6.2.5 Vai trò và quyền | EP-05-18, 19, 31 | ✓ `POST` · `PUT` | ✓ xoá đệm ngay sau ghi | ✗ tên trùng **409** ↔ 400 `MSG-61` · ✗ tạo **200** ↔ 201 · ✓ 403 vai trò hệ thống · ✗ *"đúng ba chỗ"* | `AU-41` mục 5, `AU-54` |
| 7 | §6.2.6 Gửi đơn | EP-08-07 | ✓ `POST` | ✓ ràng buộc → hạn mức → mã đơn → sinh bước → >7 bước → 4 giai đoạn → ghi → thư | ✓ E1 400 · ✗ E3 409 *(`07` không kiểm)* · ✓ E2 429 · ◐ A1 nhánh chết · ✓ A2, E4, E5 | `AU-37`, `AU-50` |
| 8 | §6.2.7 Xử lý bước | EP-08-16, 17, 18, 20 | ✗ *"một điểm cuối cho bốn hành động"* ↔ bốn điểm cuối | ✓ | ✓ E1 403 · ✓ E2, E3 409 · ✗ thiếu lý do **422** ↔ 400 · ✓ lần thứ 4 tự từ chối · ✗ chuyển tiếp không áp uỷ quyền · ✗ BR-60 *"cao hơn"* | `AU-41` mục 6, 7 · `AU-36` · `AU-38` |
| 9 | §6.2.8 Thanh toán, IPN | EP-03-25, 53 → 56, 30 | ✗ **POST** IPN ↔ `GET` | ✓ hai chiều về, chỉ tin gọi ngược | ✓ E1, E2, E3, E4 · ✗ E5 *"giữ Chờ thanh toán"* ↔ `FAILED` · ✗ thiếu nhánh hết hạn giao dịch | `AU-30`, `AU-09` |
| 10 | §6.2.9 Trợ lý ảo | EP-11-18 | ✓ `POST` | ◐ gọi mô hình trước, tìm kho véc-tơ sau — đảo so với `07`, không đổi hợp đồng · ✗ lưu câu hỏi ở **cuối** ↔ đầu | ✓ 403 mô-đun, 429 · ✗ E4 `07` không có · ✓ E5 · ✗ bộ đếm vẽ vào Tenant DB ↔ `tenant_usages` Master | `AU-41` mục 8 · `AU-33` |

**Tổng:** 10 sơ đồ · đường dẫn và phương thức khớp **7/10** *(lệch ở §6.2.4, §6.2.7, §6.2.8)* · thứ tự bước khớp **7/10**, 1 ◐ cố ý *(§6.2.3)*, 2 lệch *(§6.2.1, §6.2.9)* · nhánh lỗi khớp trọn **1/10** *(§6.2.3)*, 1 ◐ *(§4.3)*. Ngoài mười sơ đồ, `04` §4.7 L504 và §8.2 L1553 *(truy cập chéo → 403)* là mục 9 của `AU-41`.

### Phụ lục B — Nội dung 37 BR có con số hoặc điều kiện ↔ `06` ↔ `07` *(lượt 4, phần ba)*

§6 bản 1.0 chỉ đếm **nơi nhắc**. Bảng này đọc **nội dung**: con số, điều kiện và mã lỗi của từng BR có thứ đo được, so với ràng buộc `06` và phần *Xử lý* của `07`.

| BR | Con số / điều kiện *(01)* | Ràng buộc `06` | Xử lý `07` | Kết luận |
|---|---|---|---|---|
| BR-01 | Mã tenant duy nhất toàn nền tảng, không sửa sau kích hoạt | UNIQUE `tenant_code`, CHECK `^[a-z0-9-]{3,30}$` | EP-03-10 bước 1 · EP-03-12 bỏ qua `tenantCode` | ✓ |
| BR-03 | Không xoá gói có hợp đồng tham chiếu | Khoá ngoại từ `tenant_subscriptions` | EP-03-06 422 `MSG-60` | ✓ |
| BR-07 | Giữ ≥ 90 ngày, xác nhận hai bước, ghi nhật ký | `terminated_at` | EP-03-17 `confirmCode`, 422 `MSG-65`, `DATA_DELETE` | ✓ *(giữ dòng nhật ký: `AU-06`)* |
| BR-08 | Hạ hạn mức dưới mức dùng → cảnh báo, xác nhận | — | EP-03-04, 07, 21, 22 `acknowledgeOverLimit` | ✓ |
| BR-09 | ≤ 1 hoá đơn còn hiệu lực mỗi kỳ | Không ép ở CSDL | EP-03-25 422 `MSG-67` | ◐ chỉ kiểm ở dịch vụ — chấp nhận, một người SA thao tác |
| BR-10 | Xác thực gọi ngược; chịu gọi lặp, đẩy hạn đúng một lần | UNIQUE `txn_ref` | EP-03-56 HMAC-SHA512, `RspCode 02` | ✓ *(phương thức: `AU-30`)* |
| BR-11 | Tenant khoá, hết hạn, chấm dứt → không đăng nhập; phân biệt với lỗi tài khoản | — | EP-04-09 bước 5 — **sau** mật khẩu, 403 `MSG-13`/`14`/`15` | ✓ `07` · ✗ `02` UC-B02, `04` §6.2.1 (`AU-35`) |
| BR-12 | ≥ 1 SA đang hoạt động | — | EP-03-46 422 `MSG-71` | ✓ |
| BR-14 | Tên đăng nhập duy nhất trong tenant | UNIQUE `users.username` | EP-05-25 400 `MSG-61` | ✓ |
| BR-15 | ≥ 8 ký tự, chữ và số, khác mật khẩu hiện tại | `password_hash` 255 | §9.1 · 400 `MSG-25` | ◐ không có câu riêng cho *"trùng mật khẩu hiện tại"* — `MSG-25` liệt kê điều kiện thiếu |
| BR-17 | Liên kết 30 phút, một lần | `reset_token_hash`, `reset_token_expiry` | §9.1 giữ băm, xoá hạn → `MSG-21`/`22`/`23` | ✓ |
| BR-18 | Sai 5 lần liên tiếp → khoá 15 phút; đúng thì về 0 | `failed_login_attempts` ≥ 0, `locked_until` | EP-04-01, 09 429 `MSG-11` | ✓ |
| BR-20 | ≤ 5 cấp | CHECK `level_order` 1 → 5 | EP-05-02 422 `MSG-72` · EP-05-10 *"vượt 5 cấp thì từ chối"* | ◐ EP-05-10 không nêu mã lỗi |
| BR-21 | Cấp con liền sau cấp cha | — | EP-05-08 → 10 422 `MSG-76` · EP-05-04 `MSG-73` | ✓ |
| BR-22 | Không xoá đơn vị còn nhân viên hoặc đơn vị con | Khoá ngoại | EP-05-11 422 `MSG-77` | ✓ |
| BR-30 | ≥ 1 Tenant Admin đang hoạt động | — | EP-05-27, 30, 31, 32, 34 422 `MSG-81` | ✓ |
| BR-36 | Mẫu đơn xuất bản ≤ hạn mức | — | EP-06-15 bước 1 — chỉ tính khi mã chưa có bản dùng · 429 `MSG-43` | ✓ |
| BR-45 | Khoá con trỏ chia đều | `last_assigned_user_id` | EP-07-16 · `SELECT … FOR UPDATE` | ✓ |
| BR-49 | `<FORM_CODE>-<yyyyMM>-<4 số>`, duy nhất theo mẫu và tháng | `code_sequences` CHECK 0 → 9999 · UNIQUE `ticket_code` | EP-08-07 bước 4 | ◐ trần 9999 (`AU-27`) |
| BR-51 | ≤ 7 bước lúc chạy → đẩy Tenant Admin | — | EP-08-07 bước 6 · EP-08-20 · EP-08-27 bước 4 | ✓ |
| BR-53 | Đơn/tháng ≤ hạn mức, đặt lại theo tháng dương lịch | `tenant_usages.period_month` | EP-08-07 bước 3, 429 `MSG-42` · `RECALLED` không đếm lại | ✓ |
| BR-54 | Thu hồi khi chưa bước nào xử lý; đã có thì đề nghị huỷ | Khoá ngoại #47 `RESTRICT` | EP-08-23 · EP-08-24 | ✗ thu hồi vướng khoá ngoại (`AU-52`) · mã ngược nghĩa (`AU-32`) |
| BR-55 | Từ chối, hiệu chỉnh bắt buộc lý do | `ticket_approval_logs.comment` | EP-08-17, 18 `reason` 5 → 2000 | ✓ |
| BR-59 | Không chuyển tiếp cho người đã xử lý | — | EP-08-19, 20 422 `MSG-98` | ✓ |
| BR-60 | Cấp trên, hoặc thứ bậc **cao hơn** | `positions.rank_level` | EP-08-19 *"cao hơn **hoặc bằng**"* | ✗ `AU-36` |
| BR-62 | ≤ 3 lần hiệu chỉnh; lần 4 tự từ chối | CHECK `revision_count` 0 → 3 | EP-08-18 | ✓ `06`, `07` · ✗ `02` UC-F06 (`AU-39`) |
| BR-63 | Quay về đúng bước đã yêu cầu hiệu chỉnh | `current_step_id` | EP-08-27 bước 5 | ✓ |
| BR-64 | Tính lại bước chưa xử lý khi điều kiện đổi | — | EP-08-27 bước 3, 4 | ✗ ca bước chuyển tiếp (`AU-40`) |
| BR-65 | Sửa khi nháp hoặc hiệu chỉnh | — | EP-08-04 thêm `RECALLED`; EP-08-43, 45 không | ✗ `AU-47` |
| BR-66 | Ghi đè trong đơn vị mình phụ trách | — | EP-08-21, 22, 32 422 `MSG-100` | ✓ |
| BR-67 | Không vòng uỷ quyền trong khoảng trùng | CHECK `from_user_id <> to_user_id` | EP-08-39, 40 422 `MSG-109` | ✓ |
| BR-80 | Lượt gọi trợ lý ≤ hạn mức | `tenant_usages.ai_call_count` | EP-11-18 bước 2, 429 `MSG-44`; bỏ qua khi khoá riêng | ✓ |
| BR-82 | a) giá × số chu kỳ · b) nâng gói theo tỉ lệ ngày, **hạn không đổi** · c) hạ gói từ kỳ sau | `end_date`, `price` | EP-03-21 ✓ ba nhánh · IPN, EP-03-30 *"đẩy một chu kỳ"* | ✗ `AU-34` |
| BR-83 | VND, làm tròn đồng; ghi *"chưa gồm thuế GTGT"* | `DECIMAL` | `07` §1.6 số nguyên VND · câu GTGT ở `02` SCR-18, SCR-19, MAIL-08 | ✓ |
| BR-84 | Ba gói mẫu, 6 hạn mức mỗi gói | Seed khớp **18/18** con số | EP-03-03 | ✓ *(khoá `tickets`: `AU-49`)* |
| BR-85 | Tự chuyển `EXPIRED` khi có người truy cập | CHECK `expire_date >= effective_date` · chỉ mục `(status, expire_date)` | EP-04-09 bước 5 · `TenantFilter` | ✓ |
| BR-88 | Bốn ngoại lệ ghi vào Tenant DB; hai lượt ghi Master do cơ chế | — | §1.9, phép kiểm 6 | ✓ `07` · ✗ `04`, `05` (`AU-31`) |

**Tổng:** 37 BR · **29 khớp** *(25 ✓ + 4 ◐)* · **8 lệch ở ít nhất một tài liệu** — `BR-11`, `BR-54`, `BR-60`, `BR-62`, `BR-64`, `BR-65`, `BR-82`, `BR-88`. Ba dòng ✓ có ghi chú trỏ sang phát hiện ở chỗ khác *(BR-07 → `AU-06`, BR-10 → `AU-30`, BR-84 → `AU-49`)*.

### Phụ lục C — 24 ADR và 42 TD ↔ `04` → `07` *(lượt 5)*

Bản 1.0 soát `ADR-15`, `ADR-19` *(mã thông báo)* và tên công nghệ. Bảng dưới soát **cả 24 ADR** — hai ADR cũ ghi lại để bảng đủ.

| ADR | Quyết định | Hiện thực ở `04` → `07` | Kết luận |
|---|---|---|---|
| 01 | CSDL riêng mỗi tenant | `04` §1.4, §4.4 · `06` 31 bảng Tenant không cột `tenant_id` · `07` §1.9, phép kiểm 4 → 6 | ✓ |
| 02 | Monolith phân tầng, 9 gói A…I | `04` §4.2 · `05` 11 module | ✓ |
| 03 | Java 17 + Spring Boot 3 + React + MySQL | `04` §3 · `06` §11 | ✓ |
| 04 | `AbstractRoutingDataSource`, hai `EntityManagerFactory` | `04` §4.4 · `05` MOD-01 | ✓ |
| 05 | SPA Vite cùng origin, không CORS | `04` §3.1, §3.3 | ✓ |
| 06 | Ant Design 5 | `05` §5 | ✓ |
| 07 | TanStack Query + Zustand | `04` §5.3 | ✓ |
| 08 | Ant Design Form, `rules` sinh lúc chạy từ `validation_rules` | `04` §5.6 | ✗ nhắc `rule_type`, `rule_value` không có (`AU-53`) |
| 09 | MySQL 8.4 LTS tự quản | `06` §11 chạy thật 8.4.10 | ✓ |
| 10 | Một máy ảo always-on | `04` §9 | ✓ |
| 11 | Hỏi vòng 60 giây | `07` EP-09-02 | ✓ |
| 12 | Caffeine, `@Async`, `@Scheduled`; không Redis | `04` §8.1 · `07` §1.8 bộ lọc Caffeine | ✓ quyết định · ✗ câu *"các tác vụ … chạy lại được"* (`AU-43`) |
| 13 | Qdrant, ngưỡng chuyển sang MySQL | `04` §7.4 · `06` `vector_collection` | ✓ |
| 14 | Testcontainers, không H2 | `04` §9.3 | ✓ |
| 15 | JWT HS256 8 giờ, chỉ danh tính | `04` §6.1.2 · `07` §1.2 | ✓ *(bản 1.0)* · ✗ `01` FR-13 (`AU-45`) |
| 16 | Tệp trên đĩa, tải qua API có kiểm quyền | `04` §8.1 · `07` §1.10, EP-08-44 | ✓ *(dịch vụ dùng chung: `AU-55`)* |
| 17 | TypeScript | `05` §5 | ✓ |
| 18 | Trunk-based | `05` §6.3 | ✓ |
| 19 | Quyền tra mỗi yêu cầu, đệm có xoá tường minh | `04` §6.2.5 · `07` §1.2 | ✓ *(bản 1.0)* · ✗ *"đúng ba chỗ"* (`AU-54`) |
| 20 | Strategy cho 4 luật chọn | `04` §4.2 `assignment/` · `05` MOD-07 | ✓ |
| 21 | `tenant_settings` ở Tenant DB | `06` · `07` §8.8 | ✓ *(cột ngôn ngữ: `AU-08`)* |
| 22 | Tenant tự kéo | `04` §4.3 · `05` MOD-03 · `07` EP-09-02 | ✓ *(*"một lần mỗi phiên"*: `AU-51`)* |
| 23 | Apache POI hai chiều | `07` §8.7 | ✓ |
| 24 | Một máy ảo + giám sát + sao lưu + diễn tập | `04` §7.5, §9.4 | ✓ *(đo RAM qua metrics: `AU-14`)* |

**Tổng ADR:** 24 · **16** ✓ trọn · **8** quyết định được hiện thực đúng hướng nhưng có câu chữ lệch ở tài liệu khác *(08, 12, 15, 16, 19, 21, 22, 24)* — không ADR nào bị hiện thực trái hướng.

**42 TD** — mỗi driver đã có nơi hiện thực ở `04` → `07`; chỉ ghi dòng có lệch:

| TD | Driver | Lệch |
|---|---|---|
| TD-06 | IPN vào địa chỉ HTTPS công khai | Dẫn chiếu `02` §7.3 đã thay (`AU-19`) |
| TD-07 | Bộ định thời chạy trong ứng dụng | Kể **4** tác vụ; `04` có 5, `07` cần 6 (`AU-13`) |
| TD-15 | Gửi thư bất đồng bộ, *"ghi lại kết quả để gửi lại"* | Không có cơ chế gửi lại (`AU-01`) |
| TD-21 | Chỉ mục theo `02` §6.5 | ◐ nên trỏ `06` §6 — không cấp mã |
| TD-40 | Tenant tự kéo *"một lần mỗi phiên"* | `AU-51` |
| TD-41 | *"93 mã MSG (91 còn hiệu lực)"* | `AU-18` |

**Tổng TD:** 42 · 36 không lệch · 6 dòng trên, trong đó 5 đã có mã phát hiện. Các nhóm kiểm: đa người thuê *(TD-01 → 04, 33, 35, 40)* · hạ tầng *(TD-05 → 07, 22 → 24, 37, 38)* · bảo mật *(TD-09, 17 → 19, 30, 31, 39)* · giao diện *(TD-08, 10 → 14, 25, 26, 29, 32, 36, 41)* · nghiệp vụ lõi *(TD-15, 16, 20, 21, 27, 28, 34, 42)*.

### Phụ lục D — 97 mã MSG ↔ mã lỗi `07` *(lượt 6)*

Đo trên `02` §15 *(97 mã, `sources.msgs()`)*, danh mục `apispec.py` *(trường `err`, `ok` của 243 điểm cuối)* và văn xuôi `07` §4 → §14 *(mọi cụm `<HTTP> MSG-xx`)*.

**D.1 — Mỗi mã được dùng thế nào**

| Nhóm | Số mã | Mã | Cách `07` dùng | Kết luận |
|---|---:|---|---|---|
| Lỗi do điểm cuối cụ thể trả | **73** | **400** *(19)*: 21, 22, 23, 25, 26, 27, 54, 61, 63, 66, 84, 86, 88, 93, 94, 106, 107, 110, 111 · **401**: 10 · **403**: 12, 13, 14, 15 · **404**: 32 · **409**: 96, 97, 104, 105 · **422** *(32)*: 55, 56, 60, 62, 65, 67, 68, 71 → 79, 81, 82, 83, 85, 89, 90, 91, 98 → 103, 108, 109, 113 · **429** *(8)*: 11, 40 → 45, 112 · **503**: 51, 52, 53, 57 | Danh mục: **73 cặp**, mỗi mã đúng một mã HTTP. Văn xuôi: 63 cặp đọc được bằng máy | ✗ `MSG-104` 409 **và** 422 · `MSG-93` 400 · `MSG-55`, `56` ngoài dải 422 (`AU-17`) · sai nghĩa (`AU-32`) |
| Lỗi theo quy ước chung, không gắn điểm cuối | **7** | 16 *(401)* · 17 *(429, §1.8)* · 30 *(403)* · 31 *(403, §1.11)* · 50 *(500 đọc)* · 58 *(400)* · 59 *(500 ghi)* | §1.4, §1.8, §1.11 — bộ lọc và `@RestControllerAdvice` | ✗ 17, 58, 59 chưa vào màn nào (`AU-29`) · `04` chưa có nhánh 17 (`AU-11`) |
| Chỉ ở trình duyệt | **3** | 33 *(đích của thông báo trả 404)* · 70 *(thay đổi chưa lưu)* · 80 *(vai trò không quyền nào)* | Không qua máy chủ — `07` L825, L1191 | ✓ |
| Chỉ ở văn xuôi, sai nghĩa | **1** | 64 | EP-03-14, 15, 16 — lỗi sai trạng thái | ✗ `AU-10` |
| Thành công | **9** | 01 → 07, 20, 24 | Trường `ok` của danh mục; `07` §2 không in *(§9.2)* | ✓ |
| Cảnh báo đi kèm `200` | **2** | 69 *(EP-03-23)* · 87 *(EP-06-11)* | Phản hồi thành công mang cảnh báo. `MSG-52` cũng hiện kèm `200` khi `mailSent = false` — đã đếm ở dòng 503 | ✓ |
| Đã loại | **2** | 92, 95 | Không dùng | ✓ |
| **Tổng** | **97** | 73 + 7 + 3 + 1 + 9 + 2 + 2 | | |

**D.2 — Cặp HTTP ↔ MSG so với quy ước `07` §1.4**

| HTTP | Quy ước §1.4 | Thực dùng | Ngoài quy ước |
|---|---|---|---|
| 400 | Sai định dạng, `@Valid`, `validation_rules` · mã riêng hoặc `MSG-58` | 19 mã | `MSG-93` *(kiểu Chặn — `AU-17`)* · ◐ `MSG-21`/`22`/`23` *(liên kết đặt lại)*, `MSG-110`/`111` *(cấu trúc, cỡ tệp)* — hợp nghĩa *"đầu vào không dùng được"*, không cấp mã |
| 401 | `MSG-16` · `MSG-10` | `MSG-10`; `16` ở bộ lọc | — |
| 403 | `MSG-30` · `31` · `12` · `13`→`15` | `12` → `15`; `30`, `31` ở văn xuôi | — |
| 404 | `MSG-32` | `MSG-32` | — |
| 409 | `MSG-96`, `97`, `104`, `105` | Đủ bốn | `MSG-104` cũng 422 (`AU-17`) |
| 422 | Mã riêng `MSG-60` → `MSG-113` | 32 mã | `MSG-55`, `56` ngoài dải (`AU-17`) · 7 mã dùng sai nghĩa ở 20 điểm cuối (`AU-10`, `AU-32`) |
| 429 | `40`→`45`, `112` · `11` · `17` | Đủ | — |
| 503 | `51` · `52` · `53` · `57` | Đủ | — |
| 500 | `59` ghi · `50` đọc | Quy ước | — |

**D.3 — Cột *Dùng ở* của `02` §15 ↔ màn ở §14:** 97 mã soát; **4** mã không màn nào nhắc *(17, 58, 59, 113)*; **3** chỗ *Dùng ở* trỏ màn không nhắc mã *(`MSG-51`, `64` → SCR-15; `MSG-26` → SCR-05 rút gọn)* — cả hai thuộc `AU-29`. Chiều ngược *(màn nhắc mà §15 không khai)* có ở `MSG-30`, `31`, `32`, `40`, `42`, `81`, `83`… — đúng thiết kế, vì §15 ghi màn **hiển thị** thông điệp *(SCR-09)*, còn màn gây lỗi nhắc để dẫn tới đó.

### Phụ lục E — Chuỗi sáu tích hợp ngoài *(lượt 7)*

| Tích hợp | `01` §9 | `04` | `05` | `06` | `07` | Gọi ngược, xác thực | Lỗi, quá thời gian — `04` §7.6 ↔ `07` | Phát hiện |
|---|---|---|---|---|---|---|---|---|
| **Thanh toán VNPay** | §9.1 | §2.3, §6.2.8, §7.1 | MOD-03 `billing/` | `invoices` · `payment_transactions` · `system_audit_logs` *(`SECURITY_ALERT`, `PAYMENT_RECONCILE`)* | EP-03-25, 30, 31, 52 → 56 | IPN EP-03-56 — `07` **GET**, `04` POST · HMAC-SHA512 trên `vnp_*` đã sắp · UNIQUE `txn_ref` · giới hạn 60/phút/IP · liên kết thanh toán HMAC-SHA256 `invoiceNo\|exp` | `04` *"hoá đơn giữ trạng thái chờ, SA ghi nhận thủ công"* ↔ `07`: EP-03-54 lỗi cổng 503 `MSG-53`, giữ nguyên trạng thái ✓ · IPN thất bại → `FAILED` · không IPN → kẹt `PROCESSING` · EP-03-30 hỏi lại cổng, chờ 5 giây, `UNAVAILABLE` | `AU-30`, `AU-09`, `AU-04`, `AU-34` |
| **Thư điện tử** | §9.2 | §2.3, §7.2 | MOD-09 `MailService.sendAsync`, `resend` | `notifications.email_sent` · `users.language` · `tenants.admin_email`, `default_language` | Không điểm cuối riêng · `mailSent`/`mailFailed` ở 7 điểm cuối *(EP-03-25, 28, 45, 48 · EP-05-25, 29, 37)*; EP-03-10, EP-04-03, EP-04-11 gửi thư mà không báo kết quả — đúng ý, vì EP-04-03 luôn trả `MSG-20` | Một chiều | `04` *"không nhận thư, nghiệp vụ vẫn chạy"* ↔ `07` §1.3 `200`/`201` + `mailSent = false` ✓, riêng EP-03-28 503 `MSG-52` ✓ · **gửi lại: không có ai gọi** · thời hạn chờ SMTP: không tài liệu nào ghi số | `AU-01` |
| **Mô hình ngôn ngữ** | §9.3 | §2.3, §6.2.9, §7.3 | MOD-11 | `tenant_settings.llm_api_key_encrypted` · `chat_messages` · `tenant_usages.ai_call_count` | EP-11-10 → 13, EP-11-18 | Một chiều · khoá AES-256-GCM, trả che 4 + 4 ký tự | E5 ✓ 503 `MSG-57`, không trừ hạn mức · **E4 khoá không hợp lệ ✗** · thời hạn chờ: không ghi số | `AU-33` |
| **Kho véc-tơ** | §9.4 | §3.1 *(container)*, §6.2.9, §7.4 | MOD-11 | `knowledge_documents.vector_collection`, `chunk_count`, `status` | EP-11-02, 05, 06, 07, 09, 18 | Nội bộ · tên bộ sưu tập ghép từ `TenantContext`, không nhận từ yêu cầu (`BR-78`) | `04` §7.6 **không có dòng** · `07`: đánh chỉ mục lỗi → `FAILED` + `error_message` ✓ · kho chết lúc hỏi: không có nhánh | `AU-33` |
| **Lưu tệp** | §9.5 | §2.4, §3.2 *(volume)*, §8.1 | MOD-08, 11, 05, 04, 03 — **không dịch vụ dùng chung** | `ticket_attachments` · `knowledge_documents` · `tenant_settings.logo_url` · `users.avatar_url` · `tenant_backups` | EP-08-43 → 45 · EP-11-02, 06, 08 · EP-05-40 · EP-04-18 · EP-03-38 → 40 · §1.10 | Tải xuống qua điểm cuối có kiểm quyền; Apache Tika dò kiểu thật | Sai tệp 400 `MSG-84` ✓ · vượt dung lượng 429 `MSG-41` ✓ — **nhưng không module nào đếm dung lượng** | `AU-55`, `AU-16` |
| **Vận hành** *(Let's Encrypt, UptimeRobot)* | — *(không phải nhu cầu nghiệp vụ; gốc ở `NFR-20`, `RB-05`)* | §2.3, §7.5, §9 | MOD-01 `TenantPoolHealthIndicator` | — | EP-01-06 `/actuator/health` | UptimeRobot gọi vào, không xác thực; mã thông báo SA thấy thêm `tenantPools` | *"Giám sát chết chỉ mất số liệu"* ✓ · `/actuator/metrics` `07` tắt, `03`/`04` còn dùng ✗ | `AU-14` |

**Tổng:** 6 tích hợp × 5 tầng = 30 mắt xích — **29 có**, ô trống duy nhất là `01` §9 cho vận hành, đúng thiết kế. Gọi ngược vào hệ thống: 2 *(IPN có chữ ký; UptimeRobot không xác thực, chỉ đọc)*. Xử lý lỗi: `04` §7.6 có dòng cho **3/6** tích hợp; ba khoảng hở cùng loại — **gửi lại thư**, **khoá riêng không hợp lệ**, **kho véc-tơ lúc hỏi** — và **không tài liệu nào ghi con số thời hạn chờ** dù `04` §7 và `TD-42` đặt *"thời hạn chờ ngắn cho mọi lời gọi ra ngoài"* làm nguyên tắc *(chỉ EP-03-30 ghi 5 giây)*.

### Phụ lục F — 53 NFR → giải pháp, và chỉ mục ↔ điểm cuối danh sách *(lượt 8)*

**F.1 — 53 NFR**

| NFR | Chỉ tiêu *(rút gọn)* | Giải pháp *(nơi)* | Kết luận |
|---|---|---|---|
| 01 | Đọc < 2 s p95, 50 người | Caffeine cho tenant và quyền (`03` TD-21, `04` §8.1) · phân trang máy chủ (`07` §1.5) · chỉ mục `06` §6 | ✓ *(EXPLAIN ≤ 1,7 ms; k6 ở Giai đoạn 3)* |
| 02 | Gửi đơn < 3 s | Một giao dịch EP-08-07, hai khoá bi quan | ✓ |
| 03 | Khởi tạo < 60 s | Chạy nền, trả `202` (`04` §6.2.2, EP-03-10) | ✓ |
| 04 | Danh sách 1.000 đơn < 2 s | Chỉ mục 23 → 28 (`06` §6.2), `07` §12.2 | ◐ truy vấn `q` theo nội dung chưa đo (`AU-56`) |
| 05 | 3 kết nối mỗi tenant | HikariCP tối đa 3 (`04` §4.4) | ✓ |
| 06 | Giải phóng sau 30 phút | Thu hồi mỗi 10 phút, tối thiểu 0 (`04` §4.4); EP-01-04 `evictAfter` | ✓ |
| 07 | Ghi < 1 s | Như NFR-01 | ✓ *(chưa đo tải)* |
| 08 | ≥ 10 tenant | Bể lười (`04` §4.4), k6 (`04` §9.3) | ✓ *(chưa đo tải)* |
| 09 | SA không chạm dữ liệu đơn | Hai phạm vi mã thông báo, sai phạm vi 403 `MSG-30` (`07` §1.2); `/api/admin/**` chỉ đọc Tenant DB ở EP-01-05, EP-03-18 | ✓ |
| 10 | 0 trả dữ liệu chéo | CSDL riêng (`ADR-01`), không lọc tenant trong truy vấn (`04` §4.1) | ✓ |
| 11 | Mã tenant từ mã thông báo | `TenantResolver` (`04` §4.3); phép kiểm 4 | ✓ |
| 12 | ≥ 10 ca kiểm thử cô lập | `04` §8.2, Testcontainers (`ADR-14`) | ◐ ca *"nhận 403"* trái 404 của `07` (`AU-41` mục 9) |
| 13 | Kiểm chứng trực quan < 2 phút | SCR-28, EP-01-01 → 05 (`07` §4), `04` §4.7 | ✓ |
| 14 | 100% điểm truy cập kiểm quyền | `@PreAuthorize` + điều kiện dữ liệu (`07` §1.6); phép kiểm 2 | ✓ *(38/38)* |
| 15 | Mã hoá bí mật, không trong mã nguồn | AES-256-GCM, `.env` (`04` §7.7) | ✓ |
| 16 | Băm có muối | BCrypt 10 (`04` §7.7) | ✓ |
| 17 | 0 chức năng sửa, xoá nhật ký | Phép kiểm 5 `07` | ✗ tác vụ dọn (`AU-06`) |
| 18 | Mã thông báo ≤ 8 giờ | JWT 8 giờ (`ADR-15`, `07` §1.2) | ✓ |
| 19 | 0 lỗ hổng mức Cao | ZAP (`04` §9.3) · Tika · XXE · regex có hạn (`04` §8.1, `07` §1.10) | ✓ |
| 20 | ≥ 99% giờ hành chính | UptimeRobot + EP-01-06 (`04` §7.5) | ✓ |
| 21 | RPO ≤ 24 h, RTO ≤ 4 h | Sao lưu hằng ngày, diễn tập (`04` §9.4, `06` §10.4) | ✓ |
| 22 | 100% nghiệp vụ lõi khi 3 dịch vụ chết | `@Async` + thời hạn chờ (`04` §7, §7.6), `mailSent` (`07` §1.3) | ◐ thời hạn chờ không có con số (Phụ lục E) |
| 23 | 0 đơn mất khi khởi động lại | Trạng thái đơn trong CSDL (`04` §9.4) | ✓ *(trạng thái chạy nền khác thì kẹt — `AU-43`)* |
| 24 | Lỗi một tenant không lan | Bể lười (`TD-33`), EP-03-35 lỗi riêng từng tenant | ◐ tenant kẹt `PROVISIONING` sau khởi động lại (`AU-43`) |
| 25 | 100% song ngữ | react-i18next + `MessageSource` (`04` §8.1) | ✓ |
| 26 | Đổi ngôn ngữ < 2 s, không đăng nhập lại | Ngôn ngữ ngoài mã thông báo, EP-04-20 | ✓ |
| 27 | 100% thông báo đủ nguyên nhân và việc làm | `@RestControllerAdvice` (`04` §4.5), 97 MSG | ✗ 20 điểm cuối trả thông điệp sai nghĩa (`AU-10`, `AU-32`) |
| 28 | Xác nhận thao tác phá huỷ | Popup ở `02` Phần II | ◐ K-06 |
| 29 | ≤ 5 thao tác gửi đơn | Chỉ ở `02` §10.2 | ◐ K-05 |
| 30 | 4 màn từ 360 px | `02` §14.0; Playwright nhiều bề rộng (`04` §9.3) | ✓ |
| 31 | Màn cấu hình từ 1280 px | `02` SCR-37 | ◐ K-05 |
| 32 | Chrome, Edge, Firefox | Playwright (`03` §3.6, `04` §9.3) | ✓ |
| 33 | 0 phần bổ trợ | SPA thuần (`03` §1.4) | ◐ K-05 |
| 34 | Hai nhánh Flyway | `04` §4.2, `06` §10.1 | ✓ |
| 35 | Hiện phiên bản cấu trúc | EP-03-34, `tenants.schema_version` | ✓ |
| 36 | Xác nhận hai bước + nhật ký | EP-03-17, EP-03-41 `confirmCode`; `04` §8.1 | ✓ |
| 37 | Một lệnh, < 5 phút | Docker Compose (`04` §9) | ✓ |
| 38 | Nhật ký phê duyệt vĩnh viễn | `06` §10 không dọn `ticket_approval_logs`; khoá ngoại không xoá dây chuyền | ✓ |
| 39 | Giữ ≥ 90 ngày | EP-03-17 422 `MSG-65` | ✓ |
| 40 | Phục hồi khớp 100% | EP-03-38 → 41, diễn tập (`04` §9.4) | ✓ *(dịch vụ phục hồi ở MOD-01: `AU-31`)* |
| 41 | 1 lần/ngày, giữ 7 | Tác vụ sao lưu (`04` §8.1), `tenant_backups`, `MSG-56` | ✓ |
| 42 | ≥ 12 tháng, dọn để lại tổng hợp | `06` §10 `LOG_PURGE` | ✗ `AU-06` |
| 43 | 0 trường cá nhân bắt buộc mà không FR dùng | `gender`, `dob` tuỳ chọn (`06` §3.3.4) | ◐ bảng đo chưa lập — làm lúc nghiệm thu |
| 44 | Điều khoản ở SCR-14 | **Không có** | ✗ `AU-42` |
| 45 | Xuất dữ liệu ≤ 5 thao tác | EP-05-33 | ✓ |
| 46 | Ẩn danh giữ nhật ký | EP-05-34 cập nhật tại chỗ | ✓ |
| 47 | Màn thông báo lần đầu + mốc | `users.privacy_notice_ack_at`, EP-04-21 | ◐ màn hình là K-11 |
| 48 | Thêm tenant 0 dòng mã | Bể lười (`04` §4.4), EP-03-10 | ✓ |
| 49 | Luật chọn thứ 5 | Strategy (`ADR-20`) | ✓ |
| 50 | Đổi sang tên miền con | `TenantResolver` ba mức (`04` §4.4) | ✓ |
| 51 | Kiểu trường thứ 8 | Bảng tra kiểu (`04` §6.2.3, TD-36); `field_type` chuỗi | ✓ |
| 52 | 3 tenant mẫu | `06` §9 seed, `01` Phụ lục F | ✓ |
| 53 | 100% dòng nhật ký có mã tenant | MDC (`04` §8.1, TD-23) | ✓ |

**Tổng NFR:** 53 · **39 ✓** · **10 ◐** *(4 thuộc nhóm việc giao diện K-05, K-06, K-11)* · **4 ✗** — `NFR-17`, `NFR-42` *(`AU-06`)*, `NFR-27` *(`AU-10`, `AU-32`)*, `NFR-44` *(`AU-42`)*. `NFR-29` vẫn là NFR duy nhất chỉ có giải pháp ở `02`; `NFR-44` là NFR duy nhất **không có giải pháp ở đâu cả**.

**F.2 — Chỉ mục `06` §6 ↔ 22 điểm cuối danh sách của `07`** *(NFR-01, NFR-04, NFR-07)*

| Điểm cuối | Lọc, sắp chính | Chỉ mục `06` §6.2 | Kết luận |
|---|---|---|---|
| EP-02-01 | thời gian, người, hành động | 41, 42, 43 | ✓ |
| EP-03-08 | trạng thái, hạn | 1 `(status, expire_date)` | ✓ |
| EP-03-24 | trạng thái, tenant, ngày lập | 3, 4 | ✓ *(ngày lập không chỉ mục — bảng nhỏ)* |
| EP-03-32 | tháng | 5 UNIQUE `(tenant_id, period_month)` | ◐ lọc theo tháng quét ≤ 10 × 12 dòng |
| EP-03-36 | `runCode` | 10 | ✓ |
| EP-03-37 | tenant | 11 | ✓ |
| EP-03-42 | thời gian, tenant, hành động | 6, 7, 8 | ✓ |
| EP-05-22 | đơn vị *(gồm đơn vị con)*, trạng thái, vai trò, `q` | 12; vai trò qua khoá ngoại `user_roles.role_id` | ✓ *(`LIKE` cố ý, §6.4)* |
| EP-06-06 | trạng thái, lĩnh vực; một dòng mỗi mã | 21, 19 | ✓ |
| EP-08-08 | toàn tenant, trạng thái, ngày gửi, `q` | 24 | ◐ `q` trên nội dung trường chưa đo (`AU-56`) |
| EP-08-09 | người gửi, kể cả nháp | 23 | ✓ *(sắp thêm — §6.5 dòng 9)* |
| EP-08-10 | người được giao | 26 | ✓ *(sắp thêm — §6.5 dòng 7)* |
| EP-08-11 | gửi hoặc từng xử lý | 23 + 31 | ✓ |
| EP-08-12 | đơn vị phụ trách | 12 → 23 | ✓ |
| EP-08-28 | hàng đợi, `assignee` rỗng | 26 | ✓ |
| EP-08-31 | đề nghị chuyển việc | 34 | ✓ |
| EP-08-34 | đề nghị huỷ | 37, 36 | ✓ |
| EP-08-37 | uỷ quyền của tôi | 32 | ✓ |
| EP-09-01 | thông báo của tôi | 40 | ✓ |
| EP-10-07 | ngày gửi, đơn vị | 24 | ✓ |
| EP-10-09 | **ngày hoàn tất** | — *(dòng 24 là `submitted_at`)* | ◐ `AU-56` |
| EP-11-14 | phiên của tôi | 44 | ✓ |

**Tổng:** 22 điểm cuối · **19 ✓** · **3 ◐** · 0 thiếu chỉ mục ở mức gây vi phạm NFR trên bộ dữ liệu chuẩn.

## 14. Kết quả sửa — v1.2, 06/10/2026

Bảy tài liệu đã sửa theo kế hoạch §10, thứ tự `01` → `07`; mọi phát hiện ở §2 nay ghi *Đã sửa* kèm tệp đã sửa. Ba ma trận §3, §5, §6 **sinh lại trên tài liệu sau sửa** *(cột trạng thái in *đã sửa*)*; các mục viết tay khác giữ nguyên nội dung lúc rà, làm hồ sơ.

| Tệp | Phiên bản | Ghi chú |
|---|---|---|
| `01-requirements.md` | v1.5 → **v1.6** | 9 phát hiện |
| `02-specification.md` | v2.7 → **v2.8** | **SCR-66** mới · 6 mã MSG mới *(`MSG-18`, `MSG-34`, `MSG-114` → `MSG-117`)* → **103 / 101** · **NOTI-13** · 65 màn hình |
| `03-tech-stack.md` | v2.4 → **v2.5** | 12 phát hiện, không đổi công nghệ |
| `04-architecture.md` | v1.3 → **v1.4** | 10 sơ đồ tuần tự theo `07`, tác vụ nền 5 → 8 |
| `05-module-structure.md` | v1.3 → **v1.4** | không đổi ranh giới module |
| `06-database-design.md` | v1.4 → **v1.5** | không thêm bảng, cột, khoá ngoại, chỉ mục; CHECK `notifications.type` 12 → 13 giá trị |
| `07-api-specification.md` | v1.0 → **v1.1** | **`EP-08-46`** → **244 điểm cuối** · mã chung `MSG-34` |

**Kiểm chứng sau sửa:** lệnh đối soát `02` của `CLAUDE.md` đạt *(66 tiêu đề SCR · 1 đã loại · 31 popup · 17 rút gọn · 80 FR · 103 MSG · Phần II không lộ tên công nghệ)* · `check02.py` **0 lệch** ở cả ba phép · `check07.py` **10/10 phép 0 lệch**, 244 điểm cuối · DDL và seed chạy sạch trên MySQL 8.4.10 — 41 bảng, 74 khoá ngoại, 96 CHECK, 35 UNIQUE, 446 cột, 10/10 ca thử đúng kỳ vọng · `bench.py` 18 truy vấn, hai truy vấn mới dưới 2 ms · `check_mermaid.py` **35/35** sơ đồ kết xuất được *(24/35 dưới 7pt khi in A4 dọc — `06` §5.8 chuyển sang nhóm cần khổ ngang)*.

**Còn lại sau v1.2** *(không phải phát hiện mở)*: bố cục hình ảnh của năm chỗ màn hình mới viết đặc tả chữ — làm theo bản Figma · 11 việc giao diện K-01 → K-07, K-09 → K-12 vẫn chờ Figma · đo tải k6 ở Giai đoạn 3.

Mã băm bảy tệp sau sửa:

```text
736e2a60312ad6a6ef6532a2bf514acf2e0139a8  01-requirements.md
48d1015932a38ac8b8765b3f8fa64da2e50b0e0d  02-specification.md
4a318f3e5191785f7febf708447434067e170f28  03-tech-stack.md
f5797707c8d68498ba59b657a6d7aeb0d61541dd  04-architecture.md
c14fa007257b7fc69edf2a0b8384afaab95f6d1a  05-module-structure.md
9f09eb70dc7ff5eb51b1780f1f2329bb333b5421  06-database-design.md
b6bce696b8e83bb2253b69d2812df8b2442f7038  07-api-specification.md
```

---

*Hết tài liệu AUD-MTA-02 v1.2.*
