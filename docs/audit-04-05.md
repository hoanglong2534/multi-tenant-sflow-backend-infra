# BÁO CÁO RÀ SOÁT CHÉO

## OneFlow — Đối chiếu `04-architecture.md` và `05-module-structure.md` với ba tài liệu nguồn đã duyệt

| | |
|---|---|
| **Mã tài liệu** | AUD-MTA-01 |
| **Phiên bản** | 1.0 |
| **Ngày lập** | 19/09/2026 |
| **Tài liệu được rà soát** | `04-architecture.md` **v1.0** (ARC-MTA-01) · `05-module-structure.md` **v1.0** (MOD-MTA-01) — cả hai đang ở trạng thái *Bản thảo để rà soát* |
| **Tài liệu nguồn dùng làm chuẩn** | `01-requirements.md` **v1.3 `Approved`** · `02-specification.md` **v2.4 `Approved`** · `03-tech-stack.md` **v2.0** |
| **Phạm vi** | Tám nhóm đối chiếu độc lập. **Chỉ ghi nhận và đề xuất — không sửa bất kỳ tài liệu nào**, kể cả `04` và `05` |

> **Vì sao rà soát bây giờ.** `04` và `05` cùng lập ngày 19/09/2026, cùng ở trạng thái bản thảo, và **`05` lấy `04` làm tài liệu nguồn** *(bảng đầu `05`)* — tức một sai sót ở `04` được `05` kế thừa nguyên vẹn. Bước kế tiếp là *Thiết kế cơ sở dữ liệu* rồi *API Specification* rồi viết mã. Một điểm lệch giữa hai tài liệu mà không phát hiện bây giờ sẽ biến thành hai người viết hai kiểu ngay ở Giai đoạn 1.

> **Quy ước của báo cáo này.** Mỗi phát hiện có mã `PH-xx` **không tái sử dụng**, một mức nghiêm trọng, **vị trí chính xác**, **bằng chứng trích nguyên văn**, và **đề xuất sửa kèm tài liệu phải sửa**. Một phát hiện không có bằng chứng trích dẫn là một lỗi của báo cáo, không phải một ý kiến.
>
> Mọi con số trong báo cáo đều **đếm bằng máy**, không đếm bằng trí nhớ. Bộ lệnh tái lập ở §11.

**Bốn mức nghiêm trọng:**

| Mức | Nghĩa |
|---|---|
| **Nghiêm trọng** | Hai tài liệu nói ngược nhau, hoặc một tài liệu tự mâu thuẫn. Hai người đọc hai chỗ sẽ viết hai kiểu |
| **Cao** | Một yêu cầu đã duyệt không có lời giải kiến trúc, hoặc một quyết định đã chốt ở `03` không có chỗ đứng trong `04`/`05` |
| **Trung bình** | Có lời giải nhưng thiếu dẫn chiếu, hoặc phủ thiếu một phần |
| **Thấp** | Hình thức, diễn đạt, cách viết dẫn chiếu |

---

## MỤC LỤC

1. [Tóm tắt điều hành](#1-tóm-tắt-điều-hành)
2. [Nhóm 1 — Bao phủ yêu cầu chức năng](#2-nhóm-1--bao-phủ-yêu-cầu-chức-năng)
3. [Nhóm 2 — Bao phủ màn hình và phân quyền](#3-nhóm-2--bao-phủ-màn-hình-và-phân-quyền)
4. [Nhóm 3 — Tuân thủ NFR và BR](#4-nhóm-3--tuân-thủ-nfr-và-br)
5. [Nhóm 4 — Nhất quán với ngăn xếp công nghệ](#5-nhóm-4--nhất-quán-với-ngăn-xếp-công-nghệ)
6. [Nhóm 5 — Nhất quán nội bộ giữa 04 và 05](#6-nhóm-5--nhất-quán-nội-bộ-giữa-04-và-05)
7. [Nhóm 6 — Sơ đồ và ký pháp](#7-nhóm-6--sơ-đồ-và-ký-pháp)
8. [Nhóm 7 — Khả thi và rủi ro](#8-nhóm-7--khả-thi-và-rủi-ro)
9. [Nhóm 8 — Chất lượng tài liệu](#9-nhóm-8--chất-lượng-tài-liệu)
10. [Xếp hạng và thứ tự xử lý](#10-xếp-hạng-và-thứ-tự-xử-lý)
11. [Những gì đã kiểm và thấy đúng](#11-những-gì-đã-kiểm-và-thấy-đúng)

---

# 1. TÓM TẮT ĐIỀU HÀNH

**26 phát hiện**, phân bố:

| Mức | Số lượng | Mã |
|---|---:|---|
| **Nghiêm trọng** | **5** | `PH-17`, `PH-18`, `PH-19`, `PH-20`, `PH-23` |
| **Cao** | **7** | `PH-02`, `PH-03`, `PH-08`, `PH-10`, `PH-11`, `PH-14`, `PH-24` |
| **Trung bình** | **11** | `PH-01`, `PH-05`, `PH-06`, `PH-07`, `PH-09`, `PH-12`, `PH-15`, `PH-16`, `PH-21`, `PH-25`, `PH-26` |
| **Thấp** | **3** | `PH-04`, `PH-13`, `PH-22` |

**Kết luận chung.** Hai tài liệu đều chắc chắn ở phần chúng tự nhận trách nhiệm, và **mọi con số tự khai đều đếm lại đúng** — chi tiết ở §11. Vấn đề không nằm ở chất lượng từng tài liệu mà nằm ở **đường nối giữa chúng**: `05` viết dựa trên `04` nhưng ở bốn chỗ đã **âm thầm sửa lại `04` mà không ghi nhận**, và ở một chỗ thì **`05` tự mâu thuẫn với chính đồ thị phụ thuộc của mình**.

**Năm việc phải làm trước khi gõ dòng mã đầu tiên:**

| # | Việc | Mã | Vì sao không hoãn được |
|---|---|---|---|
| 1 | **Bổ sung hai cạnh thiếu vào đồ thị `05` §3.1**, rồi xử lý hai vòng phát sinh | `PH-23` | Đồ thị phụ thuộc là thứ quyết định thứ tự viết mã. Sai đồ thị là sai cả lộ trình |
| 2 | **Đồng bộ `04` §4.2 với `05` §4.1** — ba mâu thuẫn về phân gói | `PH-17`, `PH-18`, `PH-19` | Hai người sẽ tạo hai cây thư mục khác nhau ngay tuần đầu |
| 3 | **Đưa khái niệm `api/` và bốn cổng đảo phụ thuộc vào `04`** | `PH-20` | Người đọc `04` trước sẽ viết mã vi phạm ranh giới module mà không biết |
| 4 | **Sửa lịch `05` §8** — MOD-09 phải xong trước MOD-04 | `PH-24` | Tiêu chí hoàn thành Giai đoạn 1 đòi *"nhận thư"*, mà module gửi thư lại xếp ở Giai đoạn 2 |
| 5 | **Lấp `FR-76` / `NFR-13` vào `04`** | `PH-02`, `PH-08` | Đây là trọng tâm học thuật của đề tài và nó hiện **vắng mặt hoàn toàn** khỏi tài liệu kiến trúc |

---

# 2. NHÓM 1 — BAO PHỦ YÊU CẦU CHỨC NĂNG

*Đối chiếu `01` §5 → `04`, `05`.*

## 2.1. Mọi FR có được xử lý bởi ít nhất một module ở `05` không?

**Có. Không có FR mồ côi.** Đếm bằng máy trên bảng `05` §7.1: đủ **80/80** mã `FR-01` → `FR-80`, **không mã nào xuất hiện ở hai dòng module**, không mã nào vắng. Chi tiết xác nhận ở §11.

## 2.2. FR có nghiệp vụ phức tạp hoặc tích hợp ngoài đã được thể hiện trong luồng ở `04` chưa?

### `PH-01` · Trung bình · 13 FR không được trích dẫn lần nào trong `04`

**Vị trí:** toàn bộ `04-architecture.md`.

**Bằng chứng:** `FR-26`, `FR-30`, `FR-33`, `FR-52`, `FR-54`, `FR-55`, `FR-56`, `FR-63`, `FR-64`, `FR-65`, `FR-66`, `FR-76`, `FR-77`.

Cần tách hai loại, vì gộp lại sẽ làm báo cáo mất tin cậy:

| Loại | FR | Đánh giá |
|---|---|---|
| **Chấp nhận được** — thao tác CRUD thuần, đã có khuôn chung ở `04` §4.3 | `FR-30` *(thông tin chung mẫu đơn)*, `FR-33` *(xem trước)*, `FR-55` *(xin chuyển việc)* | `04` tự tuyên bố §4.3 là *"khuôn chung cho mọi yêu cầu nghiệp vụ"* — ba FR này không cần vẽ riêng |
| **Nên có mặt** — có hệ quả kiến trúc rõ | `FR-52` *(chuyển tiếp — sinh thêm bước lúc chạy)*, `FR-54`, `FR-56` *(uỷ quyền — chi phối giai đoạn 2 của `BR-44`)* | `04` §6.2.7 vẽ ba hành động duyệt/từ chối/hiệu chỉnh nhưng **bỏ hẳn nhóm chuyển tiếp – ghi đè – uỷ quyền**, trong khi §6.2.6 lại dẫn chiếu `02` §5.4 *(uỷ quyền)* như một bước bắt buộc |
| **Phải có mặt** | `FR-26`, `FR-63` → `FR-66`, `FR-76`, `FR-77` | Xem `PH-02` và `PH-11` |

**Đề xuất:** bổ sung một bảng *"FR không vẽ sơ đồ riêng và vì sao"* vào `04` §6.2 — giống cách `04` §2.4 và §3.4 đã làm cho phần *"cố ý không có"*. Ba FR nhóm giữa nên được nhắc ít nhất một dòng trong §6.2.7.

**Tài liệu phải sửa:** `04` §6.2.

### `PH-02` · Cao · `FR-76` và `NFR-13` vắng mặt hoàn toàn khỏi tài liệu kiến trúc

**Vị trí:** toàn bộ `04-architecture.md`.

**Bằng chứng:** `grep 'FR-76\|NFR-13' 04-architecture.md` trả về **rỗng**. Mã `SCR-28` xuất hiện đúng **hai lần**, cả hai đều chỉ là một ô trong sơ đồ định tuyến §5.1 và một nhãn nhóm — không có một câu mô tả nào.

**Vì sao nghiêm trọng hơn vẻ ngoài:**

- `01` §1.4 xếp `FR-76` vào nhóm **ưu tiên cao nhất khi phải đánh đổi**: *"phần chứng minh được cô lập dữ liệu (FR-02, FR-13, FR-76, NFR-10 → NFR-13) … được ưu tiên hơn phần nghiệp vụ đơn từ."*
- `05` MOD-01 đặc tả đầy đủ, có cả tên dịch vụ: `IsolationProbeService.describeCurrentDataArea()`.
- `03` §3.9 chốt một `HealthIndicator` tự viết liệt kê các bể kết nối tenant đang mở và gọi thẳng đó là *"màn trình diễn kiến trúc trực quan cho Hội đồng (`NFR-13`)"*.
- `04` §8.1 **có chép lại** dòng đó — *"Thêm một chỉ báo tự viết liệt kê các bể kết nối tenant đang mở — vừa là công cụ vận hành vừa là màn trình diễn kiến trúc trực quan"* — nhưng **bỏ mất mã `NFR-13`**, nên dấu vết truy ngược bị đứt.

`04` §8.2 có bàn rủi ro rò ngữ cảnh `RR-01` và bộ kiểm thử `NFR-12`. Nhưng **chứng minh bằng kiểm thử tự động khác với chứng minh trực quan trước Hội đồng** — `NFR-13` đòi cái thứ hai, và đó chính là cái Hội đồng sẽ nhìn thấy.

**Đề xuất:** thêm một mục `04` §4.6 *"Kiểm chứng cô lập"* mô tả `SCR-28` gọi gì, đọc gì, và trình diễn truy cập chéo bị từ chối ra sao; gắn `FR-76`, `NFR-13`, `NT-01` → `NT-03`. Gắn thêm `NFR-13` vào dòng *Đo lường sức khoẻ* ở §8.1.

**Tài liệu phải sửa:** `04` §4 *(thêm mục)*, `04` §8.1.

### `PH-03` · Cao · Nhánh chạy của `BR-51` biến mất khỏi sơ đồ gửi đơn

**Vị trí:** `04` §6.2.6 · `05` §2 MOD-08 phần *Làm*.

**Bằng chứng:** `BR-51` có **hai vế**.

| Vế | Nội dung | Ở đâu trong `04`/`05` |
|---|---|---|
| **Lúc thiết kế** | Không cho thêm bước thứ 8 vào một quy trình | `04` §6.2.4 vẽ đúng, nhưng gắn nhãn **`RB-08`** chứ không phải `BR-51` |
| **Lúc chạy** | *"Đơn giải ra hơn 7 bước → đơn được đẩy lên Tenant Admin kèm cảnh báo cấu hình, **không chạy tiếp âm thầm**"* — `01` `FR-45` kịch bản 3, nhắc lại ở `02` §14 `SCR-52` | **Không có ở đâu cả** |

`grep 'BR-51'` trên cả `04` và `05` trả về **rỗng**.

`04` §6.2.6 là sơ đồ gửi đơn và chỉ có hai nhánh bất thường: `A1` *(không bước nào thoả điều kiện)* và `E4` *(nhóm ứng viên rỗng)*. Nhánh *quá 7 bước* không có. `05` MOD-08 liệt kê rất kỹ phần *Làm* — gồm cả *"tối đa 3 lần"* của `RB-09` — nhưng không có dòng nào cho trần 7 bước lúc chạy.

**Vì sao chặn lúc thiết kế là chưa đủ:** `FR-52` *(chuyển tiếp)* **sinh thêm `ticket_step` lúc chạy**. `02` §14 `SCR-54` nói thẳng điều đó — *"một đơn tối đa 7 bước theo BR-51, **cộng thêm các bước do chuyển tiếp sinh ra**"*. Nghĩa là một quy trình hợp lệ 7 bước vẫn tạo ra được đơn 8 bước, và hiện không có gì chặn.

**Đề xuất:** thêm nhánh `A2` vào `04` §6.2.6 và một nhánh tương ứng vào §6.2.7 *(sau hành động chuyển tiếp)*; bổ sung một dòng vào `05` MOD-08 phần *Làm*. Ghi rõ đây là `BR-51`, không phải `RB-08` — `RB-08` là ràng buộc, `BR-51` là quy tắc mang hành vi đẩy lên Tenant Admin.

**Tài liệu phải sửa:** `04` §6.2.6, `04` §6.2.7, `05` §2 MOD-08.

## 2.3. Có thành phần nào ở `04`, `05` không truy vết về FR nào không?

**Không có thành phần thừa.** Đã rà từng mục:

| Thành phần | Truy vết |
|---|---|
| `04` §7.5 hai dịch vụ vận hành *(Let's Encrypt, UptimeRobot)* | `RB-05`, `NFR-20`, `NFR-21` — là hạ tầng, đúng khi không gắn FR |
| `04` §10 sáu đề xuất | Mỗi mục gắn `NFR-19`, `NFR-47`, `ADR-15` hoặc `02` §7.1 |
| `05` `components/data-table/` | `FR-48` |
| `05` `components/form-renderer/` | `FR-31`, `FR-32`, `NFR-51` |
| `05` bốn cổng đảo phụ thuộc | `FR-02`, `FR-74`, `FR-79` |

---

# 3. NHÓM 2 — BAO PHỦ MÀN HÌNH VÀ PHÂN QUYỀN

*Đối chiếu `02` §11, §12, §13 → `04`, `05`.*

## 3.1. Mỗi SCR có thuộc đúng một module ở `05` không?

**Có. Không có SCR mồ côi và không có SCR bị gán hai module.** Đếm trên bảng `05` §7.1: đủ **64/64**, chỉ thiếu `SCR-50` — **đúng như mong đợi**, vì `02` v2.1 đã loại nó và giữ nguyên mã không tái sử dụng.

## 3.2. `04` §5 có phủ hết sitemap và ma trận phân quyền ở `02` không?

**Về cơ bản là có.** Đối chiếu thủ công từng nhánh:

| Phạm vi | `02` §12 | `04` §5.1 | Kết quả |
|---|---|---|---|
| Nền tảng | `SCR-01, 03, 04, 05, 10, 11` → `18`, `21` → `28` | Nhóm `ADM` + `PUB` + `SHARED` | **Trùng khít 21/21** |
| Tenant | `SCR-02` → `SCR-64` theo bảy nhóm menu | Nhóm `TEN` `T1` → `T6` | Trùng, kèm hai khác biệt dưới đây |
| Ngoại lệ thanh toán | `SCR-19` mở từ thư `MAIL-08` | Đặt ở nhánh `PUB` `/pay/:invoiceNo` | **Khớp** `02` §12.1 |

### `PH-04` · Thấp · 22 mã `SCR` ở `04` §5.1 chỉ tồn tại dưới dạng dải

**Vị trí:** `04` §5.1.

**Bằng chứng:** sơ đồ viết `SCR-30→38`, `SCR-11, 12`, `SCR-59, 60`, `SCR-39→49`. Hệ quả: `grep 'SCR-32'` trên `04` trả về rỗng dù màn hình đó **có** được phủ.

Đã đối chiếu tay: **cả 64 mã đều nằm trong một dải nào đó**, không màn hình nào bị bỏ. Đây thuần tuý là vấn đề tra cứu — nhưng nó làm mọi phép kiểm bằng máy trên `04` cho kết quả sai lệch, kể cả phép kiểm mà nhóm sẽ chạy về sau.

**Đề xuất:** thêm một bảng phẳng liệt kê đủ 64 mã dưới sơ đồ §5.1, giống cách `05` §7.1 làm.

**Tài liệu phải sửa:** `04` §5.1.

### `PH-05` · Trung bình · `04` §5.1 xếp `SCR-38` sai nhóm và gắn sai nhãn quyền

**Vị trí:** `04` §5.1, ô `T1`.

**Bằng chứng, nguyên văn:**

```
T1["Tổ chức · SCR-30→38, 65 · cần ORG, USER, ROLE"]
```

Hai vấn đề trong một dòng:

1. **`SCR-38` không thuộc nhóm Tổ chức.** `05` §7.1 xếp `SCR-38` *(tra cứu nhật ký tenant)* cho **MOD-02 Common** cùng `FR-77`, không phải MOD-05 Organization.
2. **Nhãn quyền sai.** `02` §11.3 gắn `SCR-38` với quyền `AUDIT_VIEW`, không phải `ORG` / `USER` / `ROLE`. Người đọc sơ đồ này sẽ viết `RequirePermission` sai mã.

**Đề xuất:** tách `SCR-38` thành một ô riêng ghi `cần AUDIT_VIEW`, đổi `T1` thành `SCR-30→37, 65`.

**Tài liệu phải sửa:** `04` §5.1.

### `PH-06` · Trung bình · `02` §12.3 thiếu `SCR-65` — khoảng trống ở tài liệu nguồn

**Vị trí:** `02-specification.md` §12.3 *(sitemap phạm vi tenant)*.

**Bằng chứng:** `grep 'SCR-65'` trong phạm vi §12.3 → §12.4 trả về **0**. Trong khi đó `SCR-65` *(nhập nhân viên hàng loạt, `FR-80`)* **có mặt đầy đủ** ở `02` §13.2, được đặc tả ở §14, và cả `04` §5.1 lẫn `05` §7.1 đều phủ nó.

Đây là **lỗi của tài liệu nguồn, không phải của `04`/`05`** — hai tài liệu được rà soát ở đây thậm chí còn đầy đủ hơn nguồn. Ghi nhận theo đúng cách `05` §9.1 đã làm với ba khoảng trống khác của `02`.

**Đề xuất:** thêm `SCR-65` vào nhánh *Tổ chức* của sơ đồ `02` §12.3, cùng lượt với hai sửa đổi mà `05` §9.1 vấn đề 3 và 5 đã đề nghị. **Không sửa trong phiên này** — `02` đang ở trạng thái `Approved`.

**Tài liệu phải sửa:** `02` §12.3 *(cần quyết định của chủ đồ án)*.

## 3.3. Sơ đồ ở `04` có tham chiếu đúng mã `SCR` đang tồn tại không?

**Có. Không có mã sai và không có mã không tồn tại.** Đã kiểm 9 tiêu đề sơ đồ §6.2.1 → §6.2.9: `SCR-02`, `SCR-14`, `SCR-42`/`SCR-40`, `SCR-46`/`SCR-47`/`SCR-48`, `SCR-34`, `SCR-52`, `SCR-54`, `SCR-19`/`SCR-20`, `SCR-64` — **cả 12 mã đều tồn tại và đều đúng nội dung** theo `02` §13.2.

---

# 4. NHÓM 3 — TUÂN THỦ NFR VÀ BR

*Đối chiếu `01` §6, §7 → `04`.*

## 4.1. NFR nào chưa có giải pháp kiến trúc?

**20/53 NFR không được trích dẫn lần nào trong `04`.** Con số trần này gây hiểu lầm nếu không tách loại, nên báo cáo tách làm ba.

### `PH-07` · Trung bình · Bảy NFR **đã có lời giải** nhưng quên gắn mã

**Vị trí:** `04` §4.4, §5.1, §6.2.6, §8.3, §9.1.

Đây là loại rẻ nhất để sửa — chỉ thêm một cụm dẫn chiếu, không thêm nội dung:

| NFR | Nội dung | Chỗ `04` đã giải nhưng không gắn mã |
|---|---|---|
| `NFR-48` | Thêm tenant mới: **0 dòng mã sửa, 0 lần khởi động lại** | `04` §4.4 — bể kết nối **dựng lười** đọc thông số từ Master DB. Đây **đúng là bằng chứng của `NFR-48`**, và là một luận điểm mạnh khi bảo vệ mà tài liệu đang bỏ phí |
| `NFR-09` | Hai phạm vi dữ liệu tách biệt, tài khoản nền tảng không chạm dữ liệu tenant | `04` §5.1 — hai cây định tuyến không nối nhau |
| `NFR-02` | Gửi một đơn trọn vẹn **< 3 giây** | `04` §6.2.6 — chính là nghiệp vụ đó |
| `NFR-07` | Thao tác ghi thông thường **< 1 giây** | `04` §4.5, §6.3 |
| `NFR-34` | Hai nhánh migration tách riêng | `04` §9 — `05` §4.1 **có** gắn mã này, `04` thì không |
| `NFR-52` | Dữ liệu mẫu cho ít nhất 3 tenant | `04` §9.1 — *"Kịch bản nạp 3 tenant mẫu kèm 4 quy trình mẫu"*, không gắn mã |
| `NFR-39` | Dữ liệu tenant đã chấm dứt giữ **≥ 90 ngày** | `04` §8.3 bàn **ba vòng đời nhật ký** nhưng bỏ sót vòng đời **dữ liệu tenant**. `05` MOD-01 có gắn (`FR-03`, `NFR-39`) |

**Đề xuất:** gắn bảy mã vào đúng bảy chỗ trên. Với `NFR-39`, mở rộng bảng `04` §8.3 từ ba dòng thành bốn.

**Tài liệu phải sửa:** `04` §4.4, §5.1, §6.2.6, §8.3, §9.1.

### `PH-08` · Cao · Sáu NFR **thật sự chưa có lời giải** trong `04`

| NFR | Nội dung | Vì sao là khoảng trống thật |
|---|---|---|
| `NFR-13` | Cô lập phải **kiểm chứng trực quan được** | Xem `PH-02` |
| `NFR-23` | Khởi động lại **không mất đơn đang xử lý** — 0 đơn mất trạng thái | **Không một câu nào** trong `04`. Kiến trúc không trạng thái ngầm bảo đảm điều này, nhưng `NFR-23` có chỉ tiêu định lượng và cách đo *(gửi 20 đơn rồi khởi động lại)*, nên cần một câu khẳng định tường minh ở §9 |
| `NFR-36` | Thao tác **phá huỷ dữ liệu ở phạm vi nền tảng** phải qua **xác nhận hai bước** và được ghi nhật ký | Đây là một **vấn đề xuyên suốt đúng nghĩa**, nhưng bảng `04` §8.1 — vốn có 19 dòng — không có dòng nào cho nó |
| `NFR-28` | **100%** thao tác không hoàn tác được có hộp xác nhận mô tả rõ hậu quả | `05` §5 **có** (`components/feedback/` ghi rõ `NFR-28`); `04` không |
| `NFR-25` | Song ngữ **100%** chuỗi hiển thị | `04` §8.1 có dòng *Đa ngôn ngữ* nhưng chỉ gắn `BR-69` và `TD-41` — mất cả chỉ tiêu 100% lẫn cách đo |
| `NFR-26` | Đổi ngôn ngữ **không phải đăng nhập lại**, hoàn tất < 2 giây | Cùng dòng trên. Đây là ràng buộc lên thiết kế: ngôn ngữ không được nằm trong mã thông báo |

**Đề xuất:** thêm hai dòng vào bảng `04` §8.1 *(`NFR-36`, `NFR-28`)*; gắn `NFR-25`, `NFR-26` vào dòng *Đa ngôn ngữ* sẵn có; thêm một dòng `NFR-23` vào `04` §9.4 cạnh `NFR-20`/`NFR-21`.

**Tài liệu phải sửa:** `04` §8.1, §9.4.

### `PH-09` · Trung bình · Bốn NFR giao diện nằm ngoài phạm vi `04` — chấp nhận được

`NFR-29` *(người dùng mới gửi được đơn ≤ 5 thao tác)*, `NFR-31` *(màn cấu hình chỉ cần từ 1280 px)*, `NFR-33` *(không phụ thuộc plugin)*, `NFR-45` *(quyền sao chép dữ liệu cá nhân)*. Ba cái đầu là yêu cầu trải nghiệm, thuộc `02` Phần II chứ không thuộc tài liệu kiến trúc. `NFR-45` được phủ gián tiếp qua `FR-79`, vốn **có** mặt ở `04` §4.2 và §8.3.

**Đề xuất:** ghi một câu ở đầu `04` §8 nói rõ nhóm NFR trải nghiệm thuộc `02` Phần II — để lần rà soát sau không phải kết luận lại.

### `PH-10` · Cao · `NFR-50` không có lời giải, và `04` §4.3 mô tả `TenantResolver` khác `05`

**Vị trí:** `04` §4.3 ↔ `05` §2 MOD-01.

**Bằng chứng, hai câu đặt cạnh nhau:**

| Tài liệu | Nguyên văn |
|---|---|
| `04` §4.3 | `TF->>TF: TenantResolver — ưu tiên JWT, KHÔNG tin URL · BR-16` |
| `05` MOD-01 | *"Xác định tenant của mỗi yêu cầu theo thứ tự ưu tiên **mã thông báo → tên miền con → đường dẫn** (`TenantResolver`)"* |

`04` mô tả cơ chế **hai mức**; `05` mô tả **ba mức**. Nhánh *tên miền con* biến mất khỏi `04`.

Điều đó kéo theo `NFR-50` không có lời giải ở `04`: *"Cơ chế xác định tenant cho phép chuyển từ định tuyến **theo đường dẫn** sang **theo tên miền con** mà không sửa tầng nghiệp vụ — **0** thay đổi ở tầng nghiệp vụ."* Không có nhánh tên miền con trong mô tả thì không có gì để chứng minh con số 0 đó.

**Đề xuất:** sửa nhãn ở `04` §4.3 thành ba mức cho khớp `05`, và thêm một câu ở §4.4 gắn `NFR-50` giải thích vì sao đổi cách định tuyến chỉ chạm `TenantResolver`.

**Tài liệu phải sửa:** `04` §4.3, §4.4.

## 4.2. BR có bị đặt nhầm tầng không?

**Không.** Đã truy đường quan trọng nhất — `FR-44` gửi đơn — và phân tầng đúng:

```
FE->>FE: Kiểm ràng buộc phía client — chỉ để phản hồi nhanh
...
TS->>TS: Kiểm LẠI toàn bộ ràng buộc từ validation_rule · NFR-14
```

`04` §5.5 còn ghi thẳng câu phải nói được khi bảo vệ: *"chặn tuyến ở phía trình duyệt **chỉ để trải nghiệm đỡ khó chịu**. Nó không phải cơ chế bảo mật."* Đây là chỗ hay sai nhất trong loại hệ thống này, và tài liệu làm đúng.

### `PH-11` · Cao · `BR-73` không xuất hiện ở `04`, dù nó là một bất biến cô lập

**Vị trí:** `04` §8.1, §6.2.

**Bằng chứng:** `BR-73` — *"Mọi báo cáo chỉ truy vấn **trong phạm vi vùng dữ liệu của tenant hiện tại**"* (`FR-63` → `FR-67`) — không có ở `04`. `05` MOD-10 **có**: *"Không bỏ qua kiểm quyền theo dữ liệu: người có quyền xem cấp đơn vị chỉ thấy đơn vị mình thật sự phụ trách (`BR-58`)"*, kèm nhận định *"đây là module dễ vi phạm ranh giới nhất vì nó cần dữ liệu từ khắp nơi"*.

Cùng lúc đó, bốn FR báo cáo `FR-63` → `FR-66` cũng vắng mặt khỏi `04` (`PH-01`). Nghĩa là **toàn bộ mô-đun H không có mặt trong tài liệu kiến trúc**, kể cả quy tắc cô lập áp lên nó.

**Đề xuất:** thêm một dòng vào bảng `04` §8.1 — *kiểm quyền theo dữ liệu ở tầng báo cáo* — gắn `BR-58`, `BR-73`, `BR-76`.

**Tài liệu phải sửa:** `04` §8.1.

> **Ghi chú về 64/88 BR không xuất hiện ở `04`.** Con số này **không phải một phát hiện**. Quy tắc nghiệp vụ thuộc `01` §6 và `02`; tài liệu kiến trúc chỉ trích dẫn những BR có hệ quả lên cấu trúc mã. Báo cáo chỉ nêu hai BR thoả điều kiện đó mà `04` bỏ sót: `BR-51` (`PH-03`) và `BR-73` (`PH-11`).

---

# 5. NHÓM 4 — NHẤT QUÁN VỚI NGĂN XẾP CÔNG NGHỆ

*Đối chiếu `03` → `04`, `05`.*

## 5.1. Có công nghệ nào ở `04`/`05` mà `03` không có không?

**Không có công nghệ lạ.** Đã đối chiếu 44 tên công nghệ: mọi thư viện, dịch vụ và phiên bản nêu ở `04` §3.2 đều khớp `03` §3.1 → §3.7 — `React 18.3.1`, `TypeScript 5`, `Vite 6`, `Spring Boot 3.5`, `JVM 17`, `MySQL 8.4 LTS`, `Qdrant 1.1x`, `Caddy 2`, `mysql-connector-j 9.x`. **Không phát hiện phiên bản nào lệch.**

### `PH-12` · Trung bình · `05` giới thiệu một kiến trúc tham chiếu mới chưa có ở `03`

**Vị trí:** `05` §5.

**Bằng chứng:** *"Bố cục theo **bulletproof-react** — kiến trúc tham chiếu phổ biến nhất cho ứng dụng React một trang ở quy mô này."*

Đây là **kiến trúc tham chiếu, không phải thư viện**, nên không thêm phụ thuộc và không vi phạm `RB-03`. Nhưng nó là một quyết định mới chốt tại `05` mà `03` chưa ghi — đúng loại việc mà `04` §10 đã xử lý đàng hoàng cho bốn quyết định của mình *(envelope, `localStorage`, không refresh token, không đăng ký công khai)*.

**Đề xuất:** `05` bổ sung một mục *"Đề xuất cập nhật tech stack"* theo đúng khuôn `04` §10, ghi nhận bulletproof-react để đưa vào `03` §3.1 ở lần cập nhật sau.

**Tài liệu phải sửa:** `05` §9 *(thêm mục)*, sau đó `03` §3.1.

## 5.2. Có thành phần nào trong `03` không được dùng ở đâu trong `04`, `05` không?

**Có, và đây là nhóm phát hiện đáng giá nhất của nhóm 4.** Đếm bằng máy, số lần xuất hiện:

| Thành phần `03` | `04` | `05` |
|---|---:|---:|
| `dnd-kit` | **0** | **0** |
| `@xyflow/react` (React Flow) | **0** | **0** |
| `dagre` | **0** | **0** |
| `Recharts` | **0** | **0** |
| `html2canvas` | **0** | **0** |
| `jsPDF` | **0** | **0** |
| `Playwright` | **0** | **0** |
| `k6` | **0** | **0** |
| `OWASP ZAP` | **0** | **0** |
| `springdoc` | **0** | 0 *(chỉ có `OpenApiConfig.java`)* |
| `ESLint`, `Prettier`, `Bruno`, `Node.js` | **0** | **0** |

### `PH-13` · Thấp · Sáu thư viện frontend chuyên dụng không có chỗ đứng

**Vị trí:** `04` §5 · `05` §5.

Đáng chú ý là chúng **trùng khít** với nhóm FR vắng mặt ở `PH-01`:

| Thư viện (`03` §3.1) | FR phục vụ | Có ở `04` §5? | Có thư mục ở `05` §5? |
|---|---|---|---|
| `dnd-kit` | `FR-31` kéo thả trường · `FR-37` sắp thứ tự bước | Có FR, **không nêu cơ chế** | Ngầm ở `components/form-renderer/` |
| `@xyflow/react` + `dagre` | `FR-41` sơ đồ quy trình tự sinh | ❌ | ❌ |
| `Recharts` | `FR-62` → `FR-66` · 6 màn Dashboard | ❌ *(`FR-63` → `FR-66` vắng)* | ❌ |
| `html2canvas` + `jsPDF` | `FR-26` xuất sơ đồ tổ chức | ❌ *(`FR-26` vắng)* | ❌ |

`05` §5 `components/` chỉ có bốn thư mục: `layout`, `form-renderer`, `data-table`, `feedback`. Không có `chart/`, `workflow-diagram/`, `org-chart/`.

Mức **Thấp** chứ không cao hơn, vì ba nhóm này hoàn toàn có thể sống trong `features/workflow/components/`, `features/report/components/` và `features/organization/components/` — khuôn năm phần của `05` §5 đã cho phép. Nhưng `04` §5 là *chương kiến trúc frontend*, và nếu nó không nói bốn thứ này đặt ở đâu thì người viết mã phải tự đoán.

**Đề xuất:** thêm ba dòng vào bảng `04` §5.6 *(tuỳ biến theo tenant)* hoặc một bảng mới §5.7 *"Bốn thành phần đồ hoạ chuyên dụng"*; ghi rõ ở `05` §5 rằng chúng nằm trong `components/` của từng feature.

**Tài liệu phải sửa:** `04` §5, `05` §5.

### `PH-14` · Cao · Ba tầng kiểm thử đã chốt ở `03` không có chỗ trong CI và trong cây thư mục

**Vị trí:** `04` §9.3 · `05` §4.1 cây `test/`.

**Bằng chứng, đặt cạnh nhau:**

| `03` §3.6 chốt | Mục đích | `04` §9.3 chuỗi CI | `05` §4.1 cây `test/` |
|---|---|---|---|
| **Playwright** 1.5x | E2E 6–8 hành trình lõi; **chứng minh `NFR-30`** (bề rộng 360 px) và **`NFR-32`** (Chrome/Edge/Firefox); ghi video làm tư liệu bảo vệ | ❌ | ❌ |
| **k6** v1.x | *"Để **có số liệu thật** chứng minh `NFR-01`, `NFR-07` và `NFR-04`, thay vì tuyên bố suông trước Hội đồng"* | ❌ | ❌ |
| **OWASP ZAP** 2.1x | `NFR-19` đòi **0 lỗ hổng mức Cao/Nghiêm trọng** tại thời điểm nghiệm thu | ❌ | ❌ |

`04` §9.3 liệt kê đúng bốn việc: *"Biên dịch · kiểm thử đơn nhắm 8 thuật toán lõi · kiểm thử tích hợp bằng Testcontainers với MySQL thật · quét phụ thuộc."* `05` §4.1 cây `test/` có `isolation/`, `algorithm/`, `concurrency/`, `resilience/`, `module/`.

**Hệ quả thẳng:** sáu NFR có chỉ tiêu định lượng — `NFR-01`, `NFR-04`, `NFR-07`, `NFR-19`, `NFR-30`, `NFR-32` — **không có đường chứng minh**. Đây đúng là thứ `03` §3.6 cảnh báo: *"phải có công cụ quét, không thể khẳng định suông."*

**Đề xuất:**
- `04` §9.3: thêm hai dòng — *trước mỗi thẻ phiên bản: chạy Playwright*; *trước Giai đoạn 3 nghiệm thu: chạy k6 và ZAP*. Không phải chạy mỗi PR, vì cả ba đều chậm.
- `05` §4.1: thêm `e2e/` ở cây frontend *(Playwright là công cụ frontend)*, và một thư mục gốc `perf/` cho kịch bản k6.

**Tài liệu phải sửa:** `04` §9.3, `05` §4.1, `05` §5.

### `PH-15` · Trung bình · `Caddyfile` và `.github/workflows/` không có chỗ trong cây thư mục

**Vị trí:** `05` §4.1, §5.

**Bằng chứng:** `grep 'Caddyfile\|\.github'` trên `05` trả về **rỗng**. `05` §4.1 chỉ có một dòng ghi chú `docker-compose.yml   mysql · app · caddy`.

Nhưng hai tệp đó mang nội dung quan trọng:

- `04` §10 mục 3 đề xuất cấu hình **header bảo mật ở Caddy** và gọi đó là *"phần hiện thực chính của việc chống chèn mã kịch bản trong `NFR-19`, nhất là khi mã thông báo lưu ở `localStorage`"*.
- `04` §9.3 định nghĩa toàn bộ chuỗi CI/CD bằng GitHub Actions.

Cả hai hiện **không thuộc về `oneflow-backend/` lẫn `oneflow-frontend/`**, tức không thuộc về đâu cả — và ai sửa chúng cũng không rõ.

**Đề xuất:** `05` §4 bổ sung một mục *"Tệp hạ tầng nằm ngoài hai cây mã"* liệt kê `Caddyfile`, `.github/workflows/ci.yml`, `.github/workflows/cd.yml`, `docker-compose.yml`, `.env.example` — kèm người chịu trách nhiệm.

**Tài liệu phải sửa:** `05` §4.

### `PH-16` · Trung bình · Bộ công cụ phát triển ở `03` §4 không được nhắc ở đâu

`springdoc-openapi`/Swagger UI — `03` §3.2 chốt nó với lý do *"Swagger UI cho Hội đồng **bấm thử trực tiếp** khi bảo vệ"* và ghi rõ *"phải khai lược đồ bảo mật `bearerAuth`"*. `05` §4.1 có `OpenApiConfig.java` kèm đúng ghi chú đó — **tốt**. Nhưng `04` không nhắc springdoc lần nào, kể cả ở §9.3 *(khi nào sinh tài liệu API)* hay §10 mục 1 *(envelope trước bước API Specification)*.

`ESLint`, `Prettier`, `Bruno` — bằng 0 ở cả hai. Mức thấp: chúng là công cụ cá nhân, không phải quyết định kiến trúc.

**Đề xuất:** thêm một dòng về springdoc vào `04` §9.3; ghi `.eslintrc` / `.prettierrc` vào cây `05` §5.

**Tài liệu phải sửa:** `04` §9.3, `05` §5.

## 5.3. Cây thư mục ở `05` có đúng convention của framework đã chốt không?

**Có.** Cây backend `05` §4.1 theo đúng khuôn Maven chuẩn (`src/main/java`, `src/main/resources`, `src/test/java`), `application.yml` đặt đúng chỗ, `db/migration/{master,tenant}` đúng convention Flyway và đúng `NFR-34`. Cây frontend theo khuôn Vite (`src/main.tsx`, `vite.config.ts`, `tsconfig.json`). Quy ước đặt tên `05` §6.1 khớp `03` §3.10.3 mục 4 về enum lưu dạng chuỗi.

## 5.4. Kiến trúc tầng ở `04` có mâu thuẫn ADR nào không?

**Không, trừ `ADR-02`** — và `05` §9.1 vấn đề 1 đã nêu đúng: `ADR-02` ghi phân hệ J = `FR-74` → `FR-80`, lệch với `01` §5 vốn xếp `FR-79`, `FR-80` vào phân hệ C. Đã kiểm lại nguyên văn `ADR-02`, **xác nhận đúng**. Điều `05` **bỏ sót** là `04` §4.2 mắc y hệt lỗi đó — xem `PH-17`.

Hai mươi ba ADR còn lại: `04` tuân thủ hoàn toàn. Bốn quyết định mới của `04` §10 đều được xử lý đúng cách — ghi dạng đề xuất, không tự thêm vào ngăn xếp.

---

# 6. NHÓM 5 — NHẤT QUÁN NỘI BỘ GIỮA `04` VÀ `05`

*Đây là nhóm có nhiều phát hiện mức Nghiêm trọng nhất.*

## 6.1. Bốn mâu thuẫn trực tiếp về phân gói

Ba trong bốn cùng nằm ở **một chỗ**: bảng phân gói `04` §4.2, và sơ đồ `04` §1.2 lặp lại y hệt.

### `PH-17` · Nghiêm trọng · Gói `common/platform/` của `04` không tồn tại trong `05`

**Vị trí:** `04` §1.1, §1.2 và §4.2 ↔ `05` §4.1. **Ba chỗ**, không phải hai:

| Vị trí | Nguyên văn |
|---|---|
| `04` §1.1 | *"…phần dùng chung đặt ở `common`/`platform`."* |
| `04` §1.2 | `subgraph COM["common / platform — phân hệ J cắt ngang · FR-74→80"]` |
| `04` §4.2 | cây thư mục, trích dưới đây |

**Bằng chứng, nguyên văn `04` §4.2:**

```
├── common/          envelope phản hồi · RestControllerAdvice · MessageSource
│   └── platform/    PHÂN HỆ J — cắt ngang mọi mô-đun (FR-74 → FR-80)
│                    hạn mức gói · bật tắt mô-đun · kiểm chứng cô lập
│                    nhật ký tenant · ẩn danh dữ liệu · nhập hàng loạt
```

`grep 'common/platform' 05-module-structure.md` trả về **rỗng**. `05` §4.1 xé phân hệ J làm ba:

| `FR` | `04` đặt ở | `05` đặt ở |
|---|---|---|
| `FR-74` hạn mức | `common/platform/` | `common/quota/` (MOD-02) |
| `FR-75` bật tắt mô-đun | `common/platform/` | `common/module/` (MOD-02) |
| `FR-76` kiểm chứng cô lập | `common/platform/` | **`infra/isolation/`** (MOD-01 Tenancy) |
| `FR-77` nhật ký tenant | `common/platform/` | `common/audit/` (MOD-02) |
| `FR-78` đa ngôn ngữ | `common/platform/` | `common/i18n/` (MOD-02) |
| `FR-79` ẩn danh | `common/platform/` | **`module/c_org/`** (MOD-05) |
| `FR-80` nhập hàng loạt | `common/platform/` | **`module/c_org/`** (MOD-05) |

Đặc biệt nặng ở `FR-76`: `04` đặt nó trong `common/`, `05` đặt nó trong `infra/isolation/` — hai vị trí ở hai tầng module khác hẳn nhau. Thêm nữa, tên `platform` bị dùng cho **hai thứ khác nhau**: ở `04` là phân hệ J, ở `05` là `module/a_platform/` = MOD-03 quản trị nền tảng (`FR-01` → `FR-11`). Đọc lướt rất dễ nhầm.

**Đề xuất:** sửa cả **ba** vị trí cho khớp `05` — bỏ gói `common/platform/`, thay bằng bốn gói con của `common/` cộng hai chú thích trỏ sang `infra/isolation/` và `module/c_org/`. `05` đúng, `04` sai: `05` là tài liệu chuyên về ranh giới module và đã lập luận đầy đủ ở §2.

> **Một bẫy khi sửa và khi grep.** Ở `04` §4.2 gói này là **hai dòng của cây thư mục** — `├── common/` rồi `│   └── platform/` — nên chuỗi `common/platform` **không xuất hiện nguyên khối** và tìm bằng chuỗi đó sẽ trượt. Ngoài ra `04` §4.2 còn có `a_platform/` ngay bên dưới, là **MOD-03 quản trị nền tảng**, hoàn toàn khác — đừng sửa nhầm.

**Tài liệu phải sửa:** `04` §1.1, `04` §1.2, `04` §4.2.

### `PH-18` · Nghiêm trọng · `04` §4.2 gán `FR-61` cho `g_notify/`, `05` gán cho `f_ticket/`

**Vị trí:** `04` §4.2 ↔ `05` §2 MOD-08, §3.2, §4.2.

**Bằng chứng:**

| Tài liệu | Nguyên văn |
|---|---|
| `04` §4.2 | `├── g_notify/    FR-59 → FR-61   thông báo và thư` |
| `04` §1.2 | `MG["G · Thông báo<br/>FR-59→61"]` |
| `05` §2 MOD-08 | `FR` = `FR-43` → `FR-58`, **`FR-61`** *(17 FR)* |
| `05` §4.2 | `OverdueStepScheduler.java   FR-61 — quét ticket_step` **nằm trong `f_ticket/service/`** |

`05` §3.2 vấn đề 4 giải thích rất thuyết phục vì sao: *"`FR-61` quét bảng `ticket_step` — bảng do module này sở hữu. Đặt ở Notification sẽ tạo cạnh Notification → Ticket, trong khi Ticket → Notification đã có, tức **một vòng**."*

**`05` đúng.** Nhưng `05` §9.1 vấn đề 6 chỉ đối chiếu với `01` §5 phân hệ G — **bỏ sót rằng `04` §4.2 và §1.2 cũng nói ngược lại**. Hai chỗ trong `04` vẫn đang hướng dẫn sai.

**Đề xuất:** sửa `04` §4.2 thành `g_notify/  FR-59 → FR-60` và `f_ticket/  FR-43 → FR-58, FR-61`; sửa nhãn ở §1.2 tương ứng. Mở rộng `05` §9.1 vấn đề 6 để nêu luôn hai vị trí này.

**Tài liệu phải sửa:** `04` §4.2, `04` §1.2, `05` §9.1.

### `PH-19` · Nghiêm trọng · `04` §4.2 để `FR-79`, `FR-80` ngoài `c_org/`

**Vị trí:** `04` §4.2 ↔ `05` §2 MOD-05, §7.1.

**Bằng chứng:** `04` §4.2 ghi `c_org/  FR-19 → FR-28`; `05` §7.1 ghi MOD-05 = `FR-19` → `FR-28` **+ `FR-79` + `FR-80`** *(12 FR)*.

Đây chính là lỗi mà `05` §9.1 vấn đề 1 phát hiện ở `ADR-02` — nhưng `05` chỉ đề xuất sửa `ADR-02`, **quên rằng `04` §4.2 chép lại đúng cách đọc sai đó**. Ba chỗ hiện đang nói cùng một điều sai: `03` `ADR-02`, `04` §4.2, `04` §1.2.

**Đề xuất:** sửa cả ba trong cùng một lượt, và ghi vào `05` §9.1 vấn đề 1 rằng phạm vi sửa gồm ba vị trí chứ không phải một.

**Tài liệu phải sửa:** `04` §4.2, `04` §1.2, `03` `ADR-02`, `05` §9.1.

### `PH-20` · Nghiêm trọng · `04` không biết tới khái niệm `api/` và bốn cổng đảo phụ thuộc

**Vị trí:** `04` §4.1 ↔ `05` §3.3, §4.1.

**Bằng chứng:** toàn bộ ranh giới module của `05` dựng trên đúng hai thứ:

1. `05` §4.1 quy ước 1: *"**Chỉ những gì nằm trong `api/` mới được module khác gọi.** Mọi thứ ngoài `api/` là nội bộ module."*
2. `05` §3.3: bốn cổng đảo phụ thuộc `TenantRegistryPort`, `PackageLimitPort`, `QuotaCounterPort`, `PersonalDataContributorPort`.

`04` §4.1 *"Năm tầng và trách nhiệm"* liệt kê: Lọc · Điều khiển · Nghiệp vụ · Truy cập dữ liệu · Hạ tầng cô lập. **Không có tầng nào tên `api/`**, và từ *cổng* chỉ xuất hiện ở `04` §1.3 trong ngữ cảnh **bác bỏ** Hexagonal: *"Ngoài chỗ này ra, hệ thống **không** áp mô hình cổng–bộ tiếp hợp cho mọi thành phần."*

Câu đó của `04` **không sai** — `05` cũng chỉ dùng bốn cổng, không áp cho toàn hệ thống. Nhưng đọc `04` một mình thì kiến trúc là monolith phân tầng thuần, và người viết mã sẽ để `h_report` gọi thẳng `TicketRepository`: **đúng `04`, vi phạm `05`**.

**Đề xuất:** thêm một mục `04` §4.6 *"Trục ngang: giao diện công khai của module"*, dài khoảng một đoạn, nói rõ ba điều — `controller → service → repository` là trục dọc, `api/` là cửa ngang duy nhất, và bốn cổng đảo phụ thuộc là ngoại lệ duy nhất; trỏ sang `05` §3.3 cho chi tiết. Đồng thời sửa câu ở §1.3 thành *"không áp cho mọi thành phần — chỉ bốn cổng ở `05` §3.3"* để hai tài liệu không đọc như đang cãi nhau.

**Tài liệu phải sửa:** `04` §1.3, `04` §4 *(thêm mục)*.

## 6.2. Container C4 Level 2 có tương ứng module hoặc thư mục ở `05` không?

| `04` §3.2 container | Tương ứng ở `05` | Kết quả |
|---|---|---|
| **Bản dựng SPA** | `oneflow-frontend/` §5 | ✅ |
| **app** | `oneflow-backend/` §4 | ✅ |
| **mysql** | `db/migration/{master,tenant}` + hai `EntityManagerFactory` ở `config/` | ✅ |
| **qdrant** | `module/i_assistant/` (MOD-11) | ⚠️ `05` không nêu gói con nào cho bộ tiếp hợp Qdrant, trong khi `ADR-13` có ngưỡng chuyển sang MySQL — đúng chỗ đáng tách một giao diện |
| **Volume `app-uploads`** | `f_ticket/service/AttachmentService.java` + MOD-11 | ✅ |
| **caddy** | **Không có** | ❌ Xem `PH-15` |

### `PH-21` · Trung bình · `HealthIndicator` liệt kê bể kết nối không có chủ sở hữu ở `05`

**Vị trí:** `04` §8.1 dòng *Đo lường sức khoẻ* ↔ `05` §2 MOD-01, §4.1.

**Bằng chứng:** `grep -i 'actuator' 05-module-structure.md` = **0**. `04` §8.1 và `03` §3.9 đều chốt một `HealthIndicator` tự viết liệt kê các bể kết nối tenant đang mở. Nhưng `05` MOD-01 phần *Làm* không có dòng nào cho nó, và cây `infra/` §4.1 không có gói `health/`.

Về logic nó thuộc MOD-01 Tenancy — nó đọc `TenantDataSourceRegistry`, thứ MOD-01 sở hữu.

**Đề xuất:** thêm một dòng vào `05` MOD-01 phần *Làm* và một gói `infra/health/` vào cây §4.1, gắn `NFR-13`, `TD-28`. Việc này đi cùng `PH-02`.

**Tài liệu phải sửa:** `05` §2 MOD-01, `05` §4.1.

## 6.3. Tích hợp ngoài ở `04` §7 có được gán đúng module sở hữu ở `05` không?

**Có, bốn tích hợp khớp hoàn toàn:**

| `04` §7 | Module sở hữu ở `05` | Dẫn chiếu ngược |
|---|---|---|
| §7.1 VNPay sandbox | MOD-03 Platform | `05` MOD-03 ghi *"Chi tiết ở `04` §7.1"* ✅ |
| §7.2 Gmail SMTP / Brevo | MOD-09 Notification | *"Chi tiết ở `04` §7.2"* ✅ |
| §7.3 Google Gemini | MOD-11 Assistant | *"Chi tiết ở `04` §7.3 và §7.4"* ✅ |
| §7.4 Qdrant | MOD-11 Assistant | như trên ✅ |

Dẫn chiếu hai chiều đầy đủ — đây là chỗ hai tài liệu ăn khớp nhất.

**§7.5 hai dịch vụ vận hành** *(Let's Encrypt qua Caddy, UptimeRobot)* **không thuộc module nào** ở `05`. Điều này **đúng về nguyên tắc** — chúng là hạ tầng, không phải nghiệp vụ — nhưng cộng với `PH-15` *(không có `Caddyfile`)* thì kết quả là toàn bộ mặt vận hành không có người chịu trách nhiệm trong bảng chia việc `05` §8.1.

---

# 7. NHÓM 6 — SƠ ĐỒ VÀ KÝ PHÁP

## 7.1. Số lượng sơ đồ có đúng như tài liệu tự khai không?

**Đúng chính xác.** `04` §11 changelog khai *"16 sơ đồ Mermaid, trong đó 10 sơ đồ tuần tự"*. Đếm bằng máy:

| Chỉ số | Khai | Đếm được |
|---|---:|---:|
| Tổng sơ đồ Mermaid ở `04` | 16 | **16** ✅ |
| `sequenceDiagram` | 10 | **10** ✅ |
| `flowchart` | *(suy ra 6)* | **6** ✅ |
| Sơ đồ ở `05` | 1 | **1** ✅ |
| Sơ đồ ở `02` §12 | 5 | **5** ✅ |

Cả 10 sơ đồ tuần tự đều có ít nhất một khối `alt` chứa nhánh lỗi, đúng như §11 tuyên bố.

## 7.2. Ký pháp có an toàn khi in nộp Hội đồng không?

`04` mở đầu bằng một ghi chú cẩn thận về việc **không dùng `C4Context`/`C4Container`** vì chúng còn thử nghiệm. Quyết định đó đúng. Nhưng chính `04` lại dùng ba cú pháp ít phổ biến hơn mức cần thiết:

### `PH-22` · Thấp · Ba ký pháp có rủi ro kết xuất

| Ký pháp | Vị trí | Rủi ro |
|---|---|---|
| `ADM x--x\|"…"\| TEN` | `04` §5.1 | Cạnh **nối hai `subgraph`**, không nối hai node. Nhiều trình kết xuất Mermaid vẽ cạnh này lệch hẳn ra ngoài khung, hoặc bỏ nhãn |
| `rect rgb(255, 244, 208)` | `04` §6.2.6 | Khối tô màu trong `sequenceDiagram` — được hỗ trợ, nhưng **mất màu khi in đen trắng**, mà đây lại đúng là khối mang bốn giai đoạn `BR-44`, phần quan trọng nhất của sơ đồ |
| `G2 --> L8 --> T29 & T1 & T2 …` | `04` §5.1 | Cú pháp `&` hợp lệ nhưng gây bố cục khó đoán khi số nhánh lớn |

**Đề xuất:** với `x--x`, đổi thành cạnh giữa hai node đại diện (`G1 x--x G2`) thay vì giữa hai subgraph. Với khối `rect`, thêm một `Note over` ghi *"BỐN GIAI ĐOẠN THEO ĐÚNG THỨ TỰ · BR-44"* **bên ngoài** khối màu để nội dung không phụ thuộc màu — hiện nhãn đó đang nằm **trong** khối. Nên kết xuất thử một bản PDF trước khi nộp.

**Tài liệu phải sửa:** `04` §5.1, §6.2.6.

## 7.3. `05` §9.1 vấn đề 2 có đúng không? — Đúng, và mạnh hơn `05` nghĩ

`05` §9.1 vấn đề 2 nói `04` §6.2.4 vẽ một phép kiểm không thuộc `FR-42`:

```
else Điều kiện tham chiếu trường không còn tồn tại trong mẫu đơn
    WS-->>S46: 422 · nêu đích danh trường bị thiếu
```

**Xác nhận đúng**, và báo cáo này bổ sung một bằng chứng `05` chưa nêu: **cùng phép kiểm đó đã được vẽ đúng chỗ ở `04` §6.2.3**, trong luồng xuất bản *mẫu đơn*:

```
else Có trường bị điều kiện quy trình tham chiếu nhưng đã xoá
    FS-->>FE: 422 · nêu ĐÍCH DANH trường bị thiếu
```

Nghĩa là gỡ nhánh ở §6.2.4 **không làm mất phép kiểm nào** — nó vẫn còn nguyên ở §6.2.3, đúng với `UC-D06` bước 3 và đúng với chiều phụ thuộc FormTemplate → Workflow. Điều này làm đề xuất của `05` an toàn tuyệt đối, và nên ghi thêm câu đó vào `05` §9.1 để người sửa không lưỡng lự.

**Tài liệu phải sửa:** `04` §6.2.4 *(gỡ nhánh)*, `05` §9.1 *(bổ sung bằng chứng)*.

---

# 8. NHÓM 7 — KHẢ THI VÀ RỦI RO

## 8.1. Thứ tự phát triển `05` §8 có thật sự là một phép sắp xếp tô-pô không?

**Không.** Đây là phát hiện nghiêm trọng thứ hai của báo cáo.

### `PH-23` · Nghiêm trọng · Đồ thị `05` §3.1 thiếu hai cạnh mà chính `05` §2 đã khai — sinh hai vòng chưa phát hiện

**Vị trí:** `05` §3.1 ↔ `05` §2 MOD-03, MOD-05.

**Bằng chứng 1 — cạnh `MOD-05 → MOD-09` bị thiếu.**

`05` §2 MOD-05 bảng *Phụ thuộc*, nguyên văn:

```
| MOD-09 Notification | Gửi `MAIL-03` khi tạo tài khoản nhân viên |
```

Danh sách cạnh trong sơ đồ `05` §3.1, nguyên văn đầy đủ:

```
M10 --> M08 · M03 · M05 · M06        M06 --> M07
M11 --> M08 · M05                     M07 --> M05
M08 --> M06 · M07 · M09 · M05         M09 --> M05
M04 --> M05 · M03 · M09               M09 --> M03
M05 --> M02                           M03 --> M01 · M02        M01 --> M02
```

`M05` chỉ có **một** cạnh đi ra: `M05 --> M02`. Cạnh `M05 --> M09` **không có trong sơ đồ**, dù bảng phụ thuộc của chính MOD-05 khai nó. Cộng với cạnh `M09 --> M05` đang có → **vòng MOD-05 ↔ MOD-09**.

**Bằng chứng 2 — cạnh `MOD-03 → MOD-09` bị thiếu, và lần này cả bảng phụ thuộc cũng thiếu.**

`05` §2 MOD-03 bảng *Phụ thuộc* chỉ có hai dòng: MOD-01 Tenancy, MOD-02 Common. Không có MOD-09.

Nhưng MOD-03 sở hữu `FR-02` và `FR-05`, mà `02` §16 gán:

| Mẫu thư | Mốc nghiệp vụ | FR | Module sở hữu FR |
|---|---|---|---|
| `MAIL-01` | Khởi tạo doanh nghiệp hoàn tất | `FR-02` | **MOD-03** |
| `MAIL-08` | Hoá đơn mới kèm liên kết thanh toán | `FR-05`, `FR-60` | **MOD-03** |

Và `04` vẽ đúng cả hai lời gọi đó:

- §6.2.2: `PC->>ML: Gửi thư kích hoạt, bất đồng bộ`
- §6.2.8: `PC->>ML: Gửi MAIL-08 kèm liên kết thanh toán` và `PS->>ML: Gửi thư xác nhận, bất đồng bộ`

Vì `05` MOD-09 giữ *"một cửa ra duy nhất cho mọi thông báo"*, MOD-03 buộc phải gọi `MailService.sendAsync` → cạnh `M03 --> M09`. Cộng với `M09 --> M03` đang có *(MOD-09 đọc hoá đơn chưa báo qua `InvoiceQueryService.findUnnotified`)* → **vòng MOD-03 ↔ MOD-09**.

**Hệ quả.** `05` §3.1 khẳng định: *"mọi mũi tên liền nét đều đi xuống tầng thấp hơn hoặc ngang tầng theo một chiều duy nhất, nên **không tồn tại đường quay về điểm xuất phát**."* Khẳng định đó **không còn đúng** khi bổ sung hai cạnh trên. `05` §3.2 liệt kê *"bốn vòng đã phát hiện"* — thực tế là **sáu**.

Vòng thứ năm và thứ sáu cùng một dạng: **mọi module tầng dưới gửi thư đều phụ thuộc ngược lên MOD-09, trong khi MOD-09 phải đọc xuống để biết gửi cho ai.**

**Đề xuất — hai lối, nên chọn lối thứ nhất:**

| Lối | Cách làm | Đánh đổi |
|---|---|---|
| **Hạ MOD-09 xuống tầng nhân** | Chuyển `MailService`/`NotificationService` thành một dịch vụ **không biết nghiệp vụ**: bên gọi truyền vào địa chỉ và ngôn ngữ người nhận thay vì để MOD-09 tự tra. Khi đó `M09 --> M05` biến mất, MOD-09 nằm cạnh MOD-02 | Bên gọi phải tự lấy ngôn ngữ người nhận — nhưng đó đúng là thứ chúng vốn đã có trong tay. Cắt **cả hai vòng cùng lúc** |
| **Thêm cổng thứ năm** | `RecipientResolverPort` khai ở MOD-09, MOD-05 hiện thực | Thêm một cổng, đúng khuôn `05` §3.3 — nhưng **chỉ cắt được vòng với MOD-05**, vòng với MOD-03 vẫn còn |

Dù chọn lối nào, `05` phải: **(a)** bổ sung MOD-09 vào bảng phụ thuộc của MOD-03; **(b)** vẽ lại đồ thị §3.1; **(c)** mở rộng §3.2 từ bốn vòng thành sáu; **(d)** sửa lại lịch ở §8 — xem `PH-24`.

**Tài liệu phải sửa:** `05` §2 MOD-03, `05` §3.1, `05` §3.2, `05` §8.

### `PH-24` · Cao · `05` §8 xếp MOD-04 trước MOD-09, vi phạm chính nguyên tắc nó tuyên bố

**Vị trí:** `05` §8, §8.1.

**Bằng chứng:** `05` §8 mở đầu bằng *"**Nguyên tắc: không bao giờ làm một module trước module mà nó phụ thuộc** — thứ tự dưới đây là một phép sắp xếp tô-pô của đồ thị §3.1."*

Nhưng bảng ngay dưới ghi:

| GĐ | Module |
|---|---|
| **1** — Lõi đa người thuê | MOD-03 Platform → MOD-05 Organization → **MOD-04 Auth** |
| **2** — Mẫu đơn và quy trình | MOD-07 → MOD-06 → **MOD-09 Notification** → MOD-08 |

Trong khi **chính đồ thị §3.1 có cạnh `M04 --> M09`**, và `05` §2 MOD-04 khai rõ: *"MOD-09 Notification | Gửi thư đặt lại mật khẩu `MAIL-02`"*.

Thêm ba bằng chứng nữa cho thấy đây không phải chuyện hình thức:

1. **Tiêu chí hoàn thành Giai đoạn 1 tự đòi MOD-09.** `05` §8 cột *Xong khi nào* của GĐ1: *"Tạo tenant qua giao diện, **nhận thư**, đăng nhập, dựng cây tổ chức…"* — nhận thư cần module gửi thư.
2. **MOD-05 cũng phụ thuộc MOD-09** *(`MAIL-07` khi tạo tài khoản nhân viên)*, và MOD-05 cũng ở GĐ1.
3. **MOD-03 gửi `MAIL-01`** ngay ở `FR-02`, chức năng đầu tiên của GĐ1.

Tức **cả ba module của Giai đoạn 1 đều cần MOD-09**, mà MOD-09 lại nằm ở Giai đoạn 2.

**Đề xuất:** chuyển MOD-09 lên **Giai đoạn 1**, ngay sau MOD-02 và song song MOD-05. Nếu chọn lối *hạ MOD-09 xuống tầng nhân* ở `PH-23`, việc này thành tự nhiên: MOD-09 không còn phụ thuộc MOD-05 nên làm sớm được. Bảng chia việc §8.1 cũng phải sửa theo — cặp GĐ1 hiện là *MOD-03 ‖ MOD-05*, nên thành *MOD-03 ‖ (MOD-05 + MOD-09)*.

**Tài liệu phải sửa:** `05` §8, `05` §8.1.

> **Phần còn lại của `05` §8 thì đúng.** Đã kiểm cặp song song Giai đoạn 1 — `05` khẳng định *"Không có cạnh nào giữa hai module này"* với MOD-03 và MOD-05. Đối chiếu đồ thị: MOD-03 chỉ có cạnh tới M01 và M02; MOD-05 chỉ có cạnh tới M02. **Không có cạnh nối nhau — khẳng định đúng.** Giai đoạn 2 *(MOD-07 → MOD-06 → MOD-08)* và Giai đoạn 4 cũng đúng chiều phụ thuộc.

## 8.2. Ràng buộc 0đ, 2 người, một máy ảo

**Không phát hiện vi phạm `RB-03`.** Mọi công nghệ ở `04` và `05` đều nằm trong danh sách miễn phí của `03` §3.8.5. `04` §9.4 còn nói thẳng hai điều không cam kết — khả dụng ngoài giờ hành chính và dự phòng nóng — kèm lý do `RB-03`. Đây là cách xử lý đúng.

### `PH-25` · Trung bình · Ràng buộc ARM64 không được nhắc ở `05`

**Vị trí:** `05` §4.1 dòng `Dockerfile`.

**Bằng chứng:** `03` §3.8.2 cảnh báo về máy ảo khuyến nghị: *"kiến trúc **ARM64** → mọi ảnh Docker phải có bản `linux/arm64` (mysql, temurin, caddy, qdrant đều có)"*. `04` §9.2 có nhắc *"Oracle Cloud Ampere A1 · ARM64"* trong nhãn sơ đồ. Nhưng `grep -i 'arm'` trên `05` = **0**.

Dòng `Dockerfile` ở `05` §4.1 chỉ ghi: *"ảnh đa tầng; PHẢI cài thêm mysql-client vì FR-09 cần mysqldump (TD-22)"* — ghi chú `mysql-client` rất tốt, nhưng thiếu ghi chú nền tảng. Hai người dựng ảnh trên máy x86 rồi đẩy lên máy ảo ARM64 sẽ gặp lỗi *exec format error*, và đây là lỗi tốn nửa ngày để hiểu nếu chưa từng gặp.

**Đề xuất:** thêm vào dòng `Dockerfile` của `05` §4.1: *"dựng cho `linux/arm64` — máy ảo đích là ARM (`03` §3.8.2); CI phải khai `platforms: linux/arm64`"*. Thêm một dòng tương ứng vào `04` §9.3.

**Tài liệu phải sửa:** `05` §4.1, `04` §9.3.

---

# 9. NHÓM 8 — CHẤT LƯỢNG TÀI LIỆU

## 9.1. Số liệu tự khai — đếm lại toàn bộ

**Cả sáu con số đều đúng.** Xem bảng đầy đủ ở §11.

## 9.2. Dẫn chiếu sai

### `PH-26` · Trung bình · Cả `04` và `05` gán sai mã mẫu thư cho luồng tạo tài khoản

**Vị trí:** `04` §6.1.1 dòng 2 và 3 · `05` §2 MOD-05 bảng *Phụ thuộc*.

**Bằng chứng, ba nguồn đặt cạnh nhau:**

| Nguồn | Nguyên văn |
|---|---|
| `02` §16 *(chuẩn)* | `MAIL-03` = *Được giao xử lý một bước* → `FR-60`<br>**`MAIL-07`** = *Tài khoản được tạo hoặc đặt lại mật khẩu* → **`FR-23`**, `FR-11`, `FR-60` |
| `04` §6.1.1 | *"Tenant Admin tạo từng nhân viên … Sinh ngẫu nhiên, gửi qua **`MAIL-03`** … `FR-23`"* |
| `05` MOD-05 | *"MOD-09 Notification \| Gửi **`MAIL-03`** khi tạo tài khoản nhân viên"* |

Cả hai đều phải là **`MAIL-07`**. Thêm một dấu hiệu xác nhận: `grep 'MAIL-07'` trên `04` và `05` đều trả về **rỗng** — mẫu thư này không được nhắc lần nào ở đâu, trong khi cả hai tài liệu đều khẳng định *"9 mẫu `MAIL-01` → `MAIL-09`"*.

Lỗi này lan sang hai chỗ nữa: `04` §6.1.1 dòng 3 *(nhập hàng loạt)* ghi *"Như trên"*, tức thừa hưởng cùng mã sai.

**Đề xuất:** sửa `MAIL-03` → `MAIL-07` ở cả ba vị trí.

**Tài liệu phải sửa:** `04` §6.1.1, `05` §2 MOD-05.

## 9.3. Ba phát hiện tự khai của `05` §9.1 — kiểm lại

Xác nhận ở §11. **Cả ba đều đúng**, nhưng hai trong ba **chưa nêu đủ phạm vi**:

| `05` §9.1 | Đúng? | Phạm vi còn thiếu |
|---|---|---|
| Vấn đề 1 — `ADR-02` phân hệ J | ✅ | Còn `04` §4.2 và §1.2 — xem `PH-19` |
| Vấn đề 2 — `04` §6.2.4 vẽ phép kiểm ngoài `FR-42` | ✅ | Phép kiểm đó đã có đúng chỗ ở §6.2.3, nên gỡ hoàn toàn an toàn — xem §7.3 |
| Vấn đề 3 — `02` §13.3 ghi 29 popup | ✅ | — |
| Vấn đề 4 — `02` §9.3 còn ghi 36 thực thể | ✅ | — |
| Vấn đề 5 — `02` §8.1 thiếu `UC-G02` | ✅ | — |
| Vấn đề 6 — `FR-61` ở phân hệ G nhưng giao MOD-08 | ✅ | Còn `04` §4.2 và §1.2 — xem `PH-18` |

## 9.4. Trạng thái tài liệu nguồn

**Ghi nhận, không tính là phát hiện.** Bảng đầu `05` liệt kê `04-architecture.md` **v1.0** trong hàng *Tài liệu nguồn*, ngang hàng với ba tài liệu `Approved`. Nhưng `04` cũng đang ở trạng thái *"Bản thảo để rà soát"*, lập **cùng ngày**. Đây là lý do cơ chế của bốn phát hiện `PH-17` → `PH-20`: `05` kế thừa `04` ở chỗ `04` đúng, và âm thầm sửa `04` ở chỗ `04` sai — nhưng không ghi nhận lần sửa nào.

**Đề xuất:** sau khi xử lý xong báo cáo này, đưa `04` lên `Approved` **trước**, rồi mới chốt `05` — để quan hệ nguồn–dẫn xuất giữa hai tài liệu có nghĩa.

---

# 10. XẾP HẠNG VÀ THỨ TỰ XỬ LÝ

## 10.1. Toàn bộ 26 phát hiện

| Mã | Mức | Tóm tắt | Sửa ở |
|---|---|---|---|
| `PH-23` | **Nghiêm trọng** | `05` §3.1 thiếu 2 cạnh → 2 vòng chưa phát hiện | `05` §2, §3.1, §3.2, §8 |
| `PH-17` | **Nghiêm trọng** | Gói `common/platform/` của `04` không tồn tại ở `05` | `04` §1.1, §1.2, §4.2 |
| `PH-18` | **Nghiêm trọng** | `FR-61`: `04` gán `g_notify/`, `05` gán `f_ticket/` | `04` §4.2, §1.2 · `05` §9.1 |
| `PH-19` | **Nghiêm trọng** | `FR-79`, `FR-80` ngoài `c_org/` ở `04` | `04` §4.2, §1.2 · `03` `ADR-02` |
| `PH-20` | **Nghiêm trọng** | `04` không biết tới `api/` và 4 cổng | `04` §1.3, §4 |
| `PH-24` | Cao | MOD-04 (GĐ1) phụ thuộc MOD-09 (GĐ2) | `05` §8, §8.1 |
| `PH-02` | Cao | `FR-76` và `NFR-13` vắng hoàn toàn khỏi `04` | `04` §4, §8.1 |
| `PH-03` | Cao | Nhánh chạy của `BR-51` biến mất | `04` §6.2.6, §6.2.7 · `05` MOD-08 |
| `PH-08` | Cao | 6 NFR chưa có lời giải trong `04` | `04` §8.1, §9.4 |
| `PH-10` | Cao | `NFR-50` + `TenantResolver` mô tả lệch `04`↔`05` | `04` §4.3, §4.4 |
| `PH-11` | Cao | `BR-73` và cả mô-đun H vắng khỏi `04` | `04` §8.1 |
| `PH-14` | Cao | Playwright / k6 / ZAP không có chỗ trong CI và cây test | `04` §9.3 · `05` §4.1, §5 |
| `PH-01` | Trung bình | 13 FR không được trích dẫn ở `04` | `04` §6.2 |
| `PH-05` | Trung bình | `04` §5.1 xếp `SCR-38` sai nhóm, sai nhãn quyền | `04` §5.1 |
| `PH-06` | Trung bình | `02` §12.3 thiếu `SCR-65` *(lỗi nguồn)* | `02` §12.3 |
| `PH-07` | Trung bình | 7 NFR đã giải nhưng quên gắn mã | `04` §4.4, §5.1, §6.2.6, §8.3, §9.1 |
| `PH-09` | Trung bình | 4 NFR trải nghiệm ngoài phạm vi — cần nói rõ | `04` §8 |
| `PH-12` | Trung bình | bulletproof-react chưa có ở `03` | `05` §9 · `03` §3.1 |
| `PH-15` | Trung bình | `Caddyfile`, `.github/workflows/` không có chỗ | `05` §4 |
| `PH-16` | Trung bình | springdoc, ESLint, Prettier không được nhắc | `04` §9.3 · `05` §5 |
| `PH-21` | Trung bình | `HealthIndicator` bể kết nối không có chủ | `05` MOD-01, §4.1 |
| `PH-25` | Trung bình | Ràng buộc ARM64 không được nhắc ở `05` | `05` §4.1 · `04` §9.3 |
| `PH-26` | Trung bình | `MAIL-03` phải là `MAIL-07` | `04` §6.1.1 · `05` MOD-05 |
| `PH-04` | Thấp | 22 mã `SCR` chỉ tồn tại dạng dải | `04` §5.1 |
| `PH-13` | Thấp | 6 thư viện frontend không có chỗ đứng | `04` §5 · `05` §5 |
| `PH-22` | Thấp | 3 ký pháp Mermaid có rủi ro kết xuất | `04` §5.1, §6.2.6 |

## 10.2. Thứ tự xử lý đề xuất

| Đợt | Phát hiện | Vì sao đợt này |
|---|---|---|
| **1 — trước khi gõ dòng mã đầu tiên** | `PH-23`, `PH-24`, `PH-17`, `PH-18`, `PH-19`, `PH-20` | Sáu cái này quyết định **cây thư mục** và **thứ tự viết mã**. Sai ở đây là sai từ ngày đầu, và càng viết càng đắt để sửa |
| **2 — cùng bước Thiết kế cơ sở dữ liệu** | `PH-02`, `PH-03`, `PH-10`, `PH-11`, `PH-21`, `PH-26` | Đều chạm tới bảng hoặc thuật toán, nên gộp vào lượt đang tới thì rẻ. `PH-03` còn cần một cột đếm bước |
| **3 — cùng bước API Specification** | `PH-01`, `PH-05`, `PH-07`, `PH-08`, `PH-09` | Lấp dẫn chiếu và NFR — không chặn việc viết mã nhưng phải xong trước khi in nộp |
| **4 — đầu Giai đoạn 0** | `PH-14`, `PH-15`, `PH-16`, `PH-25`, `PH-12` | Hạ tầng và công cụ. `PH-25` phải xong **trước lần triển khai đầu tiên** lên máy ảo |
| **5 — trước khi in nộp** | `PH-04`, `PH-13`, `PH-22`, `PH-06` | Hình thức và tra cứu. `PH-22` cần một lần kết xuất PDF thử |

---

# 11. NHỮNG GÌ ĐÃ KIỂM VÀ THẤY ĐÚNG

> Một bản rà soát chỉ liệt kê cái sai sẽ khiến người đọc không biết phần nào đã được kiểm. Mục này ghi lại phần đã kiểm và **kết luận là đúng**, kèm lệnh tái lập.

## 11.1. Sáu con số tự khai — đếm lại, đúng cả sáu

| Tài liệu khai | Đếm được | Kết quả |
|---|---|---|
| `05` §7.2: **80/80 FR**, không trùng, không sót | 80 mã duy nhất trong bảng §7.1; `uniq -d` trên mã FR theo dòng module trả về **rỗng** | ✅ |
| `05` §7.2: **64/64 SCR**, mỗi màn đúng một module | 64 mã duy nhất; chỉ `SCR-50` vắng *(đã loại, đúng)*; `uniq -d` **rỗng** | ✅ |
| `05` §7.2: **31/31 popup** | Khai triển các dải của §7.2 được 31 mã; so khớp `diff` với 31 mã `#### SCR-xx-Mn` thật trong `02` → **trùng khít tuyệt đối** | ✅ |
| `05` §7.2: **36/36 thực thể** | `02` §6 có 8 bảng Master + 28 bảng Tenant *(6.3.1→6.3.28 cộng `6.3.9b`, trừ `6.3.17` đã loại)* = 36 | ✅ |
| `05` §7.3: **63/63 UC** | `01` có 63 UC *(A10 · B6 · C9 · D6 · E6 · F12 · G3 · H6 · I5)*; phân bổ của `05` cộng đúng 63, nhóm G chia 2 + 1 đúng | ✅ |
| `04` §11: **16 sơ đồ, 10 tuần tự** | 16 khối `mermaid`: 10 `sequenceDiagram` + 6 `flowchart` | ✅ |

## 11.2. Ba phát hiện tự khai của `05` §9.1 — kiểm chứng độc lập, đúng cả ba

| Phát hiện | Lệnh | Kết quả |
|---|---|---|
| Vấn đề 3 — `02` §13.3 ghi 29 popup, thực tế 31 | `grep -c '^#### SCR-[0-9]\{2\}-M' 02-specification.md` → **31**; §13.3 ghi *"Tổng: 29 popup có mã riêng."* | **Đúng** |
| Vấn đề 5 — `02` §8.1 thiếu `UC-G02` | Cắt §8.1, lọc `UC-G` → chỉ có `UC-G01`, `UC-G03` | **Đúng** |
| Vấn đề 1 — `ADR-02` ghi J = `FR-74`→`FR-80` | Cắt `ADR-02` → nguyên văn *"Phân hệ J (`FR-74` → `FR-80` …)"* | **Đúng** |

## 11.3. Những điểm khác đã kiểm và không có vấn đề

| Hạng mục | Kết luận |
|---|---|
| **Phân tầng quy tắc nghiệp vụ** | Không `BR` nào bị đặt nhầm xuống frontend. `04` §6.2.6 vẽ đúng hai lớp kiểm; `04` §5.5 ghi rõ chặn tuyến ở client không phải cơ chế bảo mật |
| **FR mồ côi ở `05`** | Không có. 80/80 được phân, không mã nào hai module |
| **SCR mồ côi ở `05`** | Không có. 64/64 được phân |
| **Bao phủ sitemap của `04` §5.1** | Cả 64 mã đều nằm trong một dải; nhóm `ADM` trùng khít 21 màn của `02` §12.2 |
| **Tham chiếu `SCR` trong 9 sơ đồ `04` §6.2** | 12 mã, tất cả tồn tại và đúng nội dung theo `02` §13.2 |
| **Phiên bản công nghệ** | 44 tên đối chiếu `03` ↔ `04`/`05`: không lệch phiên bản nào, không công nghệ lạ nào |
| **Tuân thủ ADR** | 23/24 ADR được tôn trọng; riêng `ADR-02` đã có phát hiện *(`PH-19`)* |
| **Ràng buộc `RB-03` ngân sách 0đ** | Không vi phạm. Không thành phần nào ở `04`/`05` đòi chi phí |
| **Ánh xạ tích hợp ngoài `04` §7 → module `05`** | 4/4 khớp, có dẫn chiếu hai chiều |
| **Cặp song song Giai đoạn 1 của `05` §8.1** | `05` khẳng định MOD-03 và MOD-05 không có cạnh nối nhau — đối chiếu đồ thị: **đúng** |
| **Thành phần thừa** | Không có thành phần nào ở `04` hoặc `05` không truy vết về một mã nào đó |
| **Quyền `ASSIGNMENT_RULE_EDIT`** | Sau khi `SCR-50` bị loại ở `02` v2.1, quyền này được chuyển đúng sang gác `SCR-47` (`02` §11.3, §14). **Không phải quyền mồ côi** |
| **Cây thư mục vs convention framework** | Maven và Vite đúng chuẩn; `db/migration/{master,tenant}` đúng `NFR-34` |
| **Bộ đối soát `02` của `CLAUDE.md`** | Chạy lại toàn bộ sau khi lập báo cáo: 65 màn · 1 đã loại · 31 popup · 17 rút gọn · 80 FR · 93 MSG — **khớp hết**. Phần II không lọt tên công nghệ nào. Hai phép kiểm báo sai, xem ghi chú dưới |

> **Hai phép kiểm trong `CLAUDE.md` có dương tính giả — không phải lỗi của `02`.**
>
> ```bash
> grep -n 'is_final_step' docs/02-specification.md            # CLAUDE.md ghi "phải 2", thực tế 3
> grep -n 'MANUAL.*[Cc]hỉ định cố định' docs/02-specification.md  # CLAUDE.md ghi "phải rỗng", thực tế 1
> ```
>
> Cả hai lần khớp thừa đều nằm ở **cùng một dòng: changelog `02` §18.3 mục v2.1**, nơi tài liệu **trích lại cách viết cũ để giải thích nó đã bị gỡ**. Hai câu khẳng định phủ định ở §6.3.15 và §6.3.19 vẫn nguyên vẹn và đúng; `MANUAL` vẫn mang nghĩa *"Giao tay"*.
>
> **Đề xuất:** đổi hai lệnh trong `CLAUDE.md` thành dạng loại trừ changelog, để lần chạy sau không phải điều tra lại:
>
> ```bash
> L=$(grep -n '^## 18\.3\.' docs/02-specification.md | cut -d: -f1)
> head -n $((L-1)) docs/02-specification.md | grep -c 'is_final_step'   # 2
> head -n $((L-1)) docs/02-specification.md | grep -c 'MANUAL.*[Cc]hỉ định cố định'   # 0
> ```

## 11.4. Bộ lệnh tái lập

Chạy bằng Git Bash, đứng ở thư mục `docs/`:

```bash
A=04-architecture.md; B=05-module-structure.md; S=02-specification.md

# --- §11.1 · Sáu con số tự khai ---
sed -n '/^### 7\.1\./,/^### 7\.2\./p' $B | grep -oE 'FR-[0-9]{2}'  | sort -u | wc -l   # 80
sed -n '/^### 7\.1\./,/^### 7\.2\./p' $B | grep -oE 'SCR-[0-9]{2}' | sort -u | wc -l   # 64
sed -n '/^### 7\.1\./,/^### 7\.2\./p' $B | grep -E '^\| \*\*MOD' \
  | while IFS= read -r l; do echo "$l" | grep -oE 'FR-[0-9]{2}'; done | sort | uniq -d # rỗng
grep -c '^```mermaid' $A                                                                # 16
grep -A1 '^```mermaid' $A | grep -oE 'flowchart|sequenceDiagram' | sort | uniq -c       # 6 / 10
grep -c '^#### SCR-[0-9]\{2\}-M' $S                                                     # 31

# --- §11.2 · Ba phát hiện tự khai của 05 ---
sed -n '/^## 13\.3\./,/^## 13\.4\./p' $S | grep 'Tổng'                     # ghi 29
sed -n '/^## 8\.1\./,/^## 8\.2\./p'  $S | grep -o 'UC-G[0-9]*' | sort -u   # thiếu G02
sed -n '/^### ADR-02/,/^### ADR-03/p' 03-tech-stack.md | grep 'FR-7'       # FR-74 → FR-80

# --- PH-01, PH-02 · Bao phủ FR ---
for i in $(seq -w 1 80); do grep -q "FR-$i" $B || echo "05 THIẾU FR-$i"; done   # rỗng
for i in $(seq -w 1 80); do grep -q "FR-$i" $A || printf "FR-%s " "$i"; done; echo
grep -c 'FR-76\|NFR-13' $A                                                     # 0

# --- PH-03 · BR-51 ---
grep -c 'BR-51' $A $B                                                          # 0 và 0

# --- PH-07, PH-08 · NFR ---
for i in $(seq -w 1 53); do grep -q "NFR-$i" $A || printf "NFR-%s " "$i"; done; echo

# --- PH-13, PH-14 · Công nghệ của 03 không dùng ở đâu ---
for t in dnd-kit xyflow dagre Recharts html2canvas jsPDF Playwright k6 "OWASP ZAP"; do
  printf "%-14s 04=%s 05=%s\n" "$t" "$(grep -ci -- "$t" $A)" "$(grep -ci -- "$t" $B)"
done                                                                           # tất cả 0

# --- PH-15, PH-21, PH-25 · Khoảng trống trong cây thư mục của 05 ---
grep -ci 'Caddyfile\|\.github' $B     # 0
grep -ci 'actuator' $B                # 0
grep -ci 'arm' $B                     # 0

# --- PH-17, PH-18, PH-19 · Ba mâu thuẫn 04 §4.2 ↔ 05 §4.1 ---
# Lưu ý: ở §4.2 gói này là HAI DÒNG của cây thư mục ("├── common/" rồi
# "│   └── platform/"), nên chuỗi "common/platform" KHÔNG xuất hiện nguyên khối.
grep -n 'platform' $A                 # 4 dòng: §1.1, §1.2, §4.2 (platform/), §4.2 (a_platform/ — KHÁC)
grep -c '└── platform/' $A            # 1 — gói phân hệ J ở §4.2
grep -c '└── platform/' $B            # 0 — RỖNG ở 05
grep -c 'a_platform' $B               # >0 — nhưng đây là MOD-03, KHÔNG phải phân hệ J
grep -n 'FR-59 → FR-61' $A            # 04 gán FR-61 cho g_notify
grep -n 'OverdueStepScheduler' $B     # 05 đặt trong f_ticket/service/
grep -n 'c_org/ *FR-19 → FR-28' $A

# --- PH-23 · Hai cạnh thiếu trong đồ thị 05 §3.1 ---
# Lưu ý: phải cắt ĐÚNG bảng "Phụ thuộc", không cắt cả khối module —
# bảng "Giao diện công khai" của MOD-03 cũng nhắc MOD-09, nhưng đó là chiều
# NGƯỢC LẠI (MOD-09 đọc MOD-03), tức cạnh M09 → M03 vốn đã có trong đồ thị.
sed -n '/^### 3\.1\./,/^### 3\.2\./p' $B | grep -c 'M05 --> M09'   # 0 — cạnh THIẾU trong sơ đồ
sed -n '/### MOD-05 · Organization/,/### MOD-06/p' $B \
  | sed -n '/^\*\*Phụ thuộc\*\*/,/^\*\*Tích hợp ngoài/p' | grep -c 'MOD-09'   # 1 — bảng KHAI M05 → M09
sed -n '/### MOD-03 · Platform/,/### MOD-04/p' $B \
  | sed -n '/^\*\*Phụ thuộc\*\*/,/^\*\*Tích hợp ngoài/p' | grep -c 'MOD-09'   # 0 — bảng THIẾU M03 → M09
sed -n '/^### 3\.1\./,/^### 3\.2\./p' $B | grep -cE 'M09 --> M0[35]'          # 2 — hai chiều ngược đã có

# --- PH-26 · MAIL-03 phải là MAIL-07 ---
grep -n 'MAIL-03' $A $B               # hai chỗ dùng sai
grep -c 'MAIL-07' $A $B               # 0 và 0 — mẫu thư đúng không được nhắc
sed -n '/^# 16\./,/^# 17\./p' $S | grep -E '^\| \*\*MAIL-0[37]'  # chuẩn ở 02 §16
```

---

*Hết tài liệu AUD-MTA-01 v1.0. Báo cáo này chỉ ghi nhận và đề xuất; không sửa `01` → `05`.*
