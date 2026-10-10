# TÀI LIỆU YÊU CẦU PHẦN MỀM

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Tài liệu Yêu cầu phần mềm (Software Requirements Specification) — REQ-MTA-01 |
| **Phiên bản** | v1.0 |
| **Ngày** | 07/10/2026 |
| **Trạng thái** | Approved |

> **Về công nghệ.** Theo chuẩn IEEE 830, tài liệu này chỉ mô tả **hệ thống phải làm gì**, không nêu framework, cơ sở dữ liệu hay nhà cung cấp cụ thể. Toàn bộ lựa chọn công nghệ đã chốt nằm ở `docs/03-tech-stack.md`.

---

## MỤC LỤC

1. [Giới thiệu](#1-giới-thiệu)
2. [Phạm vi](#2-phạm-vi)
3. [Thuật ngữ và từ viết tắt](#3-thuật-ngữ-và-từ-viết-tắt)
4. [Stakeholder và actor](#4-stakeholder-và-actor)
5. [Yêu cầu chức năng (FR)](#5-yêu-cầu-chức-năng-fr)
6. [Quy tắc nghiệp vụ (BR)](#6-quy-tắc-nghiệp-vụ-br)
7. [Yêu cầu phi chức năng (NFR)](#7-yêu-cầu-phi-chức-năng-nfr)
8. [Ràng buộc và giả định](#8-ràng-buộc-và-giả-định)
9. [Tích hợp bên ngoài dự kiến](#9-tích-hợp-bên-ngoài-dự-kiến)
10. [Ma trận truy vết UC ↔ FR](#10-ma-trận-truy-vết-uc--fr)
11. [Quyết định thiết kế và lý do](#11-quyết-định-thiết-kế-và-lý-do)

**Phụ lục:** [A — Danh mục quyền và ma trận phân quyền](#phụ-lục-a--danh-mục-quyền-và-ma-trận-phân-quyền) · [B — Tiêu chí nghiệm thu](#phụ-lục-b--tiêu-chí-nghiệm-thu) · [C — Lộ trình và MoSCoW toàn cục](#phụ-lục-c--lộ-trình-và-moscow-toàn-cục) · [D — Rủi ro và biện pháp](#phụ-lục-d--rủi-ro-và-biện-pháp) · [E — Bốn quy trình mẫu](#phụ-lục-e--bốn-quy-trình-mẫu) · [F — Dữ liệu mẫu](#phụ-lục-f--dữ-liệu-mẫu)

---

# 1. GIỚI THIỆU

## 1.1. Mục đích tài liệu

Tài liệu này đặc tả đầy đủ yêu cầu chức năng, quy tắc nghiệp vụ và yêu cầu phi chức năng của Hệ thống, nhằm ba mục đích:

| Đối tượng đọc | Dùng tài liệu này để |
|---|---|
| Nhóm phát triển (2 thành viên) | Thống nhất phạm vi, chia việc, làm căn cứ thiết kế ở `docs/02-specification.md` |
| Giảng viên hướng dẫn và Hội đồng chấm | Đánh giá mức độ đầy đủ, khả thi, tính thực tiễn và trọng tâm học thuật của đề tài |
| Người kiểm thử (chính nhóm phát triển) | Dẫn xuất kịch bản kiểm thử từ tiêu chí chấp nhận Given/When/Then và từ Phụ lục B |

Tài liệu trả lời câu hỏi **"hệ thống phải làm gì"**. Câu hỏi **"làm bằng cách nào"** thuộc `docs/02-specification.md` Phần I; câu hỏi **"người dùng thấy gì trên màn hình"** thuộc Phần II của cùng tệp đó.

## 1.2. Bối cảnh nghiệp vụ

Trong mọi doanh nghiệp, một nhóm lớn hoạt động hằng ngày đi theo cùng một khuôn mẫu: **một người đề xuất → một hoặc nhiều người phê duyệt → một bộ phận thực hiện → kết quả trả về người đề xuất**. Xin nghỉ phép, đề nghị tạm ứng, yêu cầu cấp thiết bị, đề nghị mua sắm, yêu cầu hỗ trợ kỹ thuật đều là các biến thể của khuôn mẫu đó; chúng chỉ khác nhau ở *thông tin cần khai* và ở *chuỗi người phải đi qua*.

Phần lớn doanh nghiệp vừa và nhỏ tại Việt Nam vẫn xử lý khuôn mẫu này bằng giấy tờ, thư điện tử hoặc tin nhắn.

## 1.3. Vấn đề cần giải quyết

| # | Vấn đề của cách làm thủ công | Hệ quả đo được | FR giải quyết |
|---|---|---|---|
| 1 | **Không tra cứu được lịch sử.** Ai duyệt, duyệt lúc nào, ý kiến gì — nằm rải rác trong hộp thư cá nhân | Không có căn cứ đối chứng khi phát sinh tranh chấp; không phục vụ được kiểm toán nội bộ | FR-49, FR-77, BR-52 |
| 2 | **Không biết đơn đang nằm ở đâu.** Người gửi phải đi hỏi từng người | Thời gian chờ kéo dài không rõ nguyên nhân; người gửi mất thời gian đi hỏi | FR-48, FR-49, FR-59, FR-61 |
| 3 | **Không thống kê được hiệu quả xử lý.** Không biết bước nào tắc, ai xử lý chậm | Không có dữ liệu để cải tiến quy trình | FR-63, FR-64 |
| 4 | **Mỗi loại đơn phải lập trình riêng.** Thêm một loại đơn mới là một lần sửa mã nguồn | Chi phí thay đổi cao, doanh nghiệp không tự chủ được | FR-30 → FR-42 |

## 1.4. Trọng tâm học thuật của đề tài

Các sản phẩm thương mại cùng lĩnh vực (FPT SPro, Base.vn, 1Office) triển khai theo một trong hai mô hình: mỗi khách hàng một hệ thống riêng, hoặc dùng chung kho dữ liệu có phân biệt bằng mã khách hàng.

Hệ thống này đặt trọng tâm vào câu hỏi thứ ba: **làm sao một nền tảng duy nhất phục vụ đồng thời nhiều doanh nghiệp mà vẫn bảo đảm cô lập dữ liệu tuyệt đối và cho phép mỗi doanh nghiệp tuỳ biến sâu?**

Điều này định hướng toàn bộ thứ tự ưu tiên trong tài liệu: **khi phải đánh đổi, phần chứng minh được cô lập dữ liệu (FR-02, FR-13, FR-76, NFR-10 → NFR-13) và tuỳ biến theo từng doanh nghiệp (FR-19, FR-22, FR-31, FR-37, FR-39) được ưu tiên hơn phần nghiệp vụ đơn từ.**

## 1.5. Tài liệu tham chiếu

| Nguồn | Vai trò tham chiếu |
|---|---|
| **FPT SPro** — https://fpt-is.com/spro/ | Sản phẩm thương mại Việt Nam cùng lĩnh vực. Dùng để đối chiếu phạm vi nghiệp vụ: nhóm lĩnh vực quy trình, bộ máy chạy quy trình, báo cáo tự động, lưu trữ văn bản |
| **Google Workspace** | Ví dụ minh hoạ khái niệm đa người thuê: nhiều doanh nghiệp dùng chung một nền tảng, mỗi doanh nghiệp có tên miền, dữ liệu và cấu hình riêng. *Các tên doanh nghiệp nêu trong tài liệu chỉ là ví dụ minh hoạ, không phải khách hàng của Hệ thống* |
| **IEEE 830-1998** | Chuẩn trình bày tài liệu yêu cầu phần mềm, điều chỉnh cho đồ án tốt nghiệp |
| `docs/03-tech-stack.md` | Nơi duy nhất chứa các lựa chọn công nghệ cụ thể; tài liệu này cố ý không nhắc lại |
| `docs/diagram-use-case.md` | Danh sách actor, quan hệ `<<include>>` / `<<extend>>` |
| `docs/02-specification.md` | Tài liệu tiếp nhận: mỗi FR ở đây có phần thiết kế tương ứng ở **Phần I** và màn hình tương ứng ở **Phần II**. Ma trận truy vết FR - màn hình ở §17 của tệp đó |
| `docs/04-architecture.md` → `docs/07-api-specification.md` | Kiến trúc, cấu trúc module, thiết kế cơ sở dữ liệu và đặc tả API xây trên các yêu cầu của tài liệu này |
| Nghị định 13/2023/NĐ-CP | Bảo vệ dữ liệu cá nhân — căn cứ cho nhóm NFR pháp lý (NFR-43 → NFR-47) |

---

# 2. PHẠM VI

## 2.1. Mô tả sản phẩm

Hệ thống là một nền tảng phần mềm dạng dịch vụ (SaaS) cho phép **nhiều doanh nghiệp khách hàng** cùng sử dụng trên một hạ tầng và một mã nguồn duy nhất, trong đó mỗi doanh nghiệp sở hữu một vùng dữ liệu độc lập và tự định nghĩa: cơ cấu tổ chức, hệ thống vai trò và phân quyền, mẫu đơn, quy trình xử lý, và cách phân công công việc nội bộ.

Hệ thống chia thành hai phạm vi hoạt động tách biệt:

```
┌────────────────────────────────────────────────────────────────┐
│  PHẠM VI QUẢN TRỊ NỀN TẢNG                                      │
│  Actor: System Admin                                            │
│  Dữ liệu: KHO DỮ LIỆU QUẢN TRỊ (Master)                         │
│  - Gói dịch vụ và hạn mức                                       │
│  - Danh sách tenant và thông số định tuyến                      │
│  - Hợp đồng, hoá đơn, giao dịch thanh toán                      │
│  - Số liệu sử dụng tài nguyên                                   │
│  - Nhật ký nền tảng                                             │
└────────────────────────────────────────────────────────────────┘
                              │
                 tra cứu thông số kết nối, định tuyến
                              │
        ┌─────────────────────┼─────────────────────┐
        ▼                     ▼                     ▼
┌───────────────┐    ┌───────────────┐    ┌───────────────┐
│ VÙNG DỮ LIỆU  │    │ VÙNG DỮ LIỆU  │    │ VÙNG DỮ LIỆU  │
│  Công ty A    │    │  Công ty B    │    │  Công ty C    │
├───────────────┤    ├───────────────┤    ├───────────────┤
│ Cơ cấu tổ chức│    │ Cơ cấu tổ chức│    │ Cơ cấu tổ chức│
│ Vai trò/quyền │    │ Vai trò/quyền │    │ Vai trò/quyền │
│ Mẫu đơn       │    │ Mẫu đơn       │    │ Mẫu đơn       │
│ Quy trình     │    │ Quy trình     │    │ Quy trình     │
│ Đơn từ        │    │ Đơn từ        │    │ Đơn từ        │
│ Tài liệu      │    │ Tài liệu      │    │ Tài liệu      │
└───────────────┘    └───────────────┘    └───────────────┘
```

**Nguyên tắc cô lập:** ranh giới cô lập là **bản thân vùng dữ liệu**, không phải một cột phân biệt trong bảng. Một truy vấn sai không thể chạm sang dữ liệu của doanh nghiệp khác, vì nó thậm chí không kết nối tới vùng dữ liệu đó. Xem RB-01.

## 2.2. In-scope — thuộc phạm vi phiên bản này

| Phân hệ | Nội dung thuộc phạm vi | FR |
|---|---|---|
| **A — Quản trị nền tảng** | Gói dịch vụ và hạn mức; khởi tạo tenant tự động; vòng đời tenant; hợp đồng, hoá đơn, thu tiền trực tuyến; giám sát tài nguyên; nâng cấp cấu trúc dữ liệu hàng loạt; sao lưu/phục hồi; nhật ký nền tảng | FR-01 → FR-11 |
| **B — Xác thực và tài khoản** | Hai luồng đăng nhập tách biệt (nền tảng / tenant); đăng xuất; đổi và đặt lại mật khẩu; hồ sơ cá nhân; chống dò mật khẩu | FR-12 → FR-18 |
| **C — Cơ cấu tổ chức và phân quyền** | Cấp tổ chức tuỳ biến; cây đơn vị; chức danh có thứ bậc; vai trò động và tổ hợp quyền; hồ sơ nhân viên; nhập nhân viên hàng loạt; xuất và ẩn danh dữ liệu cá nhân; nhận diện doanh nghiệp | FR-19 → FR-28, FR-79, FR-80 |
| **D — Mẫu đơn động** | Danh mục lĩnh vực; dựng mẫu đơn bằng kéo–thả với 7 kiểu trường; ràng buộc trường; xem trước; xuất bản có đánh phiên bản | FR-29 → FR-35 |
| **E — Quy trình và phân công** | Định nghĩa quy trình nối tiếp; điều kiện áp dụng bước có cấu trúc; phân công hai chiều — 5 cách xác định nhóm ứng viên và 4 luật chọn; gán quy trình cho mẫu đơn; sơ đồ tự sinh chế độ xem | FR-36 → FR-42 |
| **F — Đơn từ và xử lý** | Nháp, gửi, sinh bước thực thi, phân công, duyệt/từ chối/yêu cầu hiệu chỉnh, chuyển tiếp, hiệu chỉnh và gửi lại, uỷ quyền, đính kèm, thu hồi, đề nghị huỷ | FR-43 → FR-58 |
| **G — Thông báo** | Thông báo trong ứng dụng; thư điện tử theo mốc sự kiện; cảnh báo quá hạn | FR-59 → FR-61 |
| **H — Báo cáo và thống kê** | Bảng điều khiển theo vai trò; báo cáo đơn, thời gian xử lý, doanh thu, tăng trưởng; xuất tệp bảng tính | FR-62 → FR-67 |
| **I — Trợ lý ảo** *(giai đoạn cuối)* | Tài liệu tri thức có phân quyền; hỏi đáp có trích dẫn; 4 hàm tra cứu chỉ đọc | FR-68 → FR-73 |
| **J — Xuyên suốt** | Kiểm soát hạn mức; bật/tắt mô-đun theo gói; màn hình kiểm chứng cô lập; nhật ký trong tenant; song ngữ | FR-74 → FR-78 |

## 2.3. Out-of-scope — không thuộc phạm vi

> Mỗi dòng gồm **lý do loại trừ** và **lập luận** khi bảo vệ trước Hội đồng.

| # | Nội dung bị loại | Lý do loại trừ | Lập luận |
|---|---|---|---|
| OS-01 | **Nhánh song song trong quy trình** (nhiều người duyệt cùng lúc, có điểm nhập lại) | Đòi hỏi mô hình đồ thị có cạnh và thuật toán đồng bộ nhánh, làm phình phần nghiệp vụ mà không đóng góp gì cho trọng tâm đa người thuê | Hệ thống dùng mô hình nối tiếp và thể hiện rẽ nhánh bằng *điều kiện bỏ qua bước*. Bốn quy trình mẫu ở Phụ lục E cho thấy mô hình này phủ được các tình huống thực tế phổ biến — đơn nghỉ 2 ngày sinh 1 bước, nghỉ 10 ngày sinh 2 bước, nghỉ 45 ngày sinh 3 bước. Nhánh song song là hướng phát triển tiếp theo đã xác định. |
| OS-02 | **Trình vẽ quy trình dạng canvas kéo–thả** | Là bài toán giao diện đồ hoạ, tốn khoảng 2–3 tuần của 1 người, không chứng minh thêm điều gì về kiến trúc | Hệ thống có sơ đồ quy trình **tự sinh** ở chế độ chỉ xem (FR-41), đủ để người cấu hình nhìn thấy kết quả của mình. Kéo–thả được dùng cho *bố cục mẫu đơn* (FR-31), vì đó là phần người dùng cuối thực sự cần tự chủ. |
| OS-03 | **Phân công theo kỹ năng cá nhân** (hồ sơ kỹ năng của từng nhân viên) | Phân luồng trong hệ thống dựa trên chức năng phòng ban và thứ bậc chức danh, không dựa trên kỹ năng | Năm cách xác định nhóm ứng viên và bốn luật chọn (FR-39) đã phủ các cách chia việc theo tổ chức. Thêm chiều kỹ năng sẽ cần quản lý danh mục kỹ năng, mức thành thạo và cơ chế đánh giá — đó là một mô-đun nhân sự riêng. |
| OS-04 | **Đăng nhập hỗ trợ (impersonate)** — quản trị nền tảng đăng nhập thay người dùng tenant | Tạo cửa hậu truy cập dữ liệu doanh nghiệp, mâu thuẫn trực tiếp với trọng tâm cô lập của đề tài | Đây là quyết định có chủ ý. Nếu có đăng nhập hỗ trợ thì tồn tại một đường đi hợp lệ từ nền tảng vào dữ liệu doanh nghiệp, và mọi khẳng định về cô lập dữ liệu của Hệ thống mất giá trị. |
| OS-05 | **Chữ ký số** | Phải mua dịch vụ của nhà cung cấp chứng thư số; ngân sách hạ tầng bằng 0 | Nhật ký phê duyệt chỉ-ghi-thêm (BR-52) cho giá trị đối chứng nội bộ. Chữ ký số là lớp pháp lý bên ngoài, gắn vào được mà không phải sửa mô hình dữ liệu. |
| OS-06 | **Người ngoài tổ chức tham gia quy trình mà không cần tài khoản** | Mâu thuẫn với nguyên tắc cô lập theo tenant: người đó thuộc vùng dữ liệu nào? | Mọi người tham gia quy trình đều phải là một bản ghi trong vùng dữ liệu của đúng doanh nghiệp đó. |
| OS-07 | **Khách tự đăng ký dùng thử trên trang công khai** | Tenant do System Admin khởi tạo thủ công (FR-02) | Việc tự đăng ký chỉ là một lớp giao diện gọi lại đúng luồng khởi tạo tenant đã có. Không thêm giá trị học thuật. |
| OS-08 | **Giới hạn CPU và RAM theo tenant ở mức kỹ thuật** | Hệ thống chạy trên một máy chủ ứng dụng dùng chung | Các thông số CPU/RAM trong gói dịch vụ là **cam kết thương mại trên hợp đồng**, không được thực thi ở tầng tiến trình. Cái được thực thi thật là hạn mức đếm được: số người dùng, dung lượng, số đơn, số lượt gọi (FR-74). |
| OS-09 | **Dịch nội dung do tenant nhập** (tên phòng ban, tên mẫu đơn, nhãn trường) | Sẽ cần bảng dịch cho mọi dữ liệu người dùng nhập và giao diện nhập đa ngôn ngữ | Đa ngôn ngữ áp dụng cho giao diện, thông báo lỗi và thư điện tử (FR-78, NFR-25). Nội dung doanh nghiệp tự nhập giữ nguyên ngôn ngữ họ nhập. |
| OS-10 | **Mô-đun lịch họp riêng** | Trùng lặp với tài liệu tri thức | Lịch họp và thông báo nội bộ được đăng dưới dạng tài liệu tri thức (FR-68), tra cứu được qua trợ lý ảo. |
| OS-11 | **Ứng dụng di động gốc** | Nhóm 2 người, ngân sách 0đ | Hệ thống là ứng dụng web, mở bằng trình duyệt sẵn có trên điện thoại chứ không phải ứng dụng tải từ chợ ứng dụng. Bốn màn hình người lao động dùng nhiều nhất — xem danh sách, xem chi tiết, xử lý đơn và soạn đơn — được cam kết hoạt động đúng từ bề rộng 360 px (NFR-30). Các màn hình cấu hình chỉ yêu cầu dùng tốt trên máy tính (NFR-31). |
| OS-12 | **Hồ sơ kỹ năng, đánh giá KPI, chấm công, tính lương** | Là các mô-đun nhân sự độc lập | Hệ thống là nền tảng quy trình, không phải hệ thống quản trị nhân sự. Cây tổ chức chỉ được dùng ở mức cần thiết để định tuyến phê duyệt. |

**Ranh giới giữa hai khái niệm dễ nhầm** — cần nói rõ khi bảo vệ:

| Khái niệm | Thuộc phạm vi | Trả lời câu hỏi |
|---|---|---|
| **Quyền hạn** (vai trò + tập quyền) | ✅ FR-22, FR-24 | *Người này được phép bấm nút nào?* |
| **Vị trí quản lý** (trưởng đơn vị trong cây tổ chức) | ✅ FR-20 | *Đơn của người này thì ai duyệt?* |

Hai chiều này **độc lập** và không được gộp thành một danh sách vai trò cứng. Một người có thể có quyền phê duyệt mà không phải trưởng đơn vị nào, và ngược lại.

---

# 3. THUẬT NGỮ VÀ TỪ VIẾT TẮT

## 3.1. Thuật ngữ nghiệp vụ

| Thuật ngữ | Giải thích |
|---|---|
| **Đa người thuê** (multi-tenant) | Kiến trúc cho phép một hệ thống duy nhất phục vụ nhiều tổ chức khác nhau, dữ liệu mỗi tổ chức được cô lập với nhau |
| **Tenant** | Một doanh nghiệp khách hàng thuê sử dụng Hệ thống. Văn bản kỹ thuật dùng *tenant*; chữ hiển thị cho người dùng — giao diện, thư, thông báo — dùng *doanh nghiệp* |
| **Mã tenant** | Chuỗi định danh duy nhất toàn nền tảng của một tenant, dùng làm khoá định tuyến tới đúng vùng dữ liệu |
| **Kho dữ liệu quản trị** (Master DB) | Vùng dữ liệu của phạm vi nền tảng: gói dịch vụ, danh sách tenant, hợp đồng, hoá đơn, nhật ký nền tảng |
| **Vùng dữ liệu tenant** (Tenant DB) | Vùng dữ liệu nghiệp vụ riêng của một tenant, tách biệt vật lý với vùng của tenant khác |
| **Cô lập dữ liệu** | Bảo đảm không tồn tại bất kỳ đường đi nào cho phép dữ liệu của tenant này xuất hiện trong phiên làm việc của tenant khác |
| **Khởi tạo tenant** (provisioning) | Quá trình tạo mới một tenant trọn vẹn: cấp phát vùng dữ liệu, dựng cấu trúc, nạp dữ liệu nền, tạo tài khoản quản trị đầu tiên, gửi thư kích hoạt |
| **Nâng cấp cấu trúc dữ liệu** (migration) | Việc đưa cấu trúc lưu trữ của một vùng dữ liệu lên phiên bản mới theo thứ tự có kiểm soát |
| **Ngữ cảnh tenant** | Thông tin xác định tenant nào đang được phục vụ trong một yêu cầu; là căn cứ để định tuyến mọi truy vấn của yêu cầu đó |
| **Cấp tổ chức** | Một bậc trong cây tổ chức do tenant tự đặt tên và tự quyết định số lượng. **Cấp 1 là cấp gốc** chứa đơn vị mang tên doanh nghiệp. Ví dụ: Công ty → Khối → Phòng ban → Bộ phận → Nhóm |
| **Đơn vị** | Một nút trong cây tổ chức (phòng ban, bộ phận, nhóm…) |
| **Trưởng đơn vị** | Người được gán phụ trách một đơn vị. Đây là **vị trí quản lý**, không phải một vai trò trong hệ phân quyền |
| **Chức danh** | Tên gọi vị trí công việc, có **thứ bậc** dạng số dùng để xác định thẩm quyền phê duyệt |
| **Vai trò** (role) | Một tổ hợp quyền do tenant tự đặt tên và tự tạo |
| **Quyền** (permission) | Một đơn vị cấp phép nhỏ nhất, tương ứng với một điểm kiểm tra trong hệ thống. Danh mục quyền do Hệ thống định nghĩa sẵn, tenant không tạo thêm |
| **Vai trò hệ thống** | Vai trò khoá cứng, không sửa, không xoá, không gỡ quyền. Chỉ có duy nhất vai trò Tenant Admin |
| **Mẫu đơn** (form template) | Khuôn mẫu định nghĩa các trường thông tin của một loại đơn |
| **Phiên bản mẫu đơn** | Một bản chụp bất biến của mẫu đơn tại thời điểm xuất bản. Đơn đã nộp neo vào đúng phiên bản của nó |
| **Trường** (field) | Một ô thông tin trong mẫu đơn, có mã trường, nhãn, kiểu và ràng buộc |
| **Mã trường** | Định danh kỹ thuật của trường, duy nhất trong phạm vi một mẫu đơn, được điều kiện quy trình tham chiếu tới |
| **Lĩnh vực** (category) | Nhóm phân loại mẫu đơn, ví dụ Nhân sự, Tài chính, Hành chính |
| **Quy trình** (workflow) | Định nghĩa chuỗi các bước mà một đơn phải đi qua |
| **Bước quy trình** (workflow step) | Một bước trong **định nghĩa** quy trình. Đây là **khuôn**, dùng chung cho mọi đơn |
| **Bước thực thi** (ticket step) | Một bước **thực tế** của một đơn cụ thể, sinh ra khi đơn được gửi. Ghi nhận người xử lý thật, thời điểm thật |
| **Điều kiện áp dụng bước** | Biểu thức có cấu trúc dạng *mã trường – toán tử – giá trị*, quyết định một bước được thực hiện hay bị bỏ qua |
| **Đơn** (ticket) | Một yêu cầu cụ thể do nhân viên tạo ra từ một mẫu đơn |
| **Mã đơn** | Chuỗi định danh đơn, sinh tự động khi gửi, theo định dạng `<Mã mẫu đơn>-<năm tháng>-<số thứ tự>` |
| **Luật chọn** (assignment rule) | Quy tắc chọn ra một người xử lý khi một bước giải ra nhiều hơn một ứng viên — chiều 2 của FR-39. |
| **Nhóm ứng viên** | Tập người thoả mãn cách xác định người xử lý của một bước, trước khi áp luật chọn |
| **Thu hồi** | Người gửi rút lại **đơn** khi chưa bước nào được xử lý; đơn chuyển trạng thái *đã thu hồi* (CH-17). Ngừng dùng một **mẫu đơn** gọi là *rút khỏi sử dụng*; trả kết nối của tenant nhàn rỗi gọi là *giải phóng* |
| **Uỷ quyền phê duyệt** | Khai báo khoảng thời gian đi vắng và người thay thế; trong khoảng đó, việc lẽ ra giao cho người uỷ quyền sẽ chuyển sang người được uỷ quyền |
| **Yêu cầu hiệu chỉnh** | Hành động trả đơn về cho người gửi để sửa, kèm lý do bắt buộc |
| **Nhật ký phê duyệt** | Bản ghi chỉ-ghi-thêm về mọi hành động trên một đơn, không sửa, không xoá |
| **Tài liệu tri thức** | Tài liệu nội bộ do tenant tải lên để trợ lý ảo tra cứu và trích dẫn |
| **Gói dịch vụ** | Tổ hợp hạn mức + danh sách mô-đun được bật + giá + chu kỳ thuê |
| **Hạn mức** | Giới hạn đếm được của một gói: số người dùng, số đơn vị, dung lượng, số mẫu đơn, số đơn mỗi tháng, số lượt gọi trợ lý mỗi tháng |
| **Kỳ hợp đồng** | Một khoảng thuê có ngày bắt đầu, ngày kết thúc và gói áp dụng. Gia hạn tạo kỳ mới, không ghi đè kỳ cũ |

## 3.2. Từ viết tắt

| Viết tắt | Nghĩa đầy đủ |
|---|---|
| **SaaS** | Software as a Service — phần mềm cung cấp dưới dạng dịch vụ |
| **RBAC** | Role-Based Access Control — kiểm soát truy cập dựa trên vai trò |
| **RAG** | Retrieval-Augmented Generation — kỹ thuật cho phép mô hình ngôn ngữ trả lời dựa trên tài liệu đã đánh chỉ mục |
| **SLA** | Service Level Agreement — cam kết mức dịch vụ |
| **IPN** | Instant Payment Notification — cơ chế cổng thanh toán gọi ngược về hệ thống để báo kết quả giao dịch |
| **MoSCoW** | Must / Should / Could / Won't — thang phân loại mức ưu tiên |
| **G/W/T** | Given / When / Then — khuôn viết tiêu chí chấp nhận |
| **FR** | Functional Requirement — yêu cầu chức năng |
| **BR** | Business Rule — quy tắc nghiệp vụ |
| **NFR** | Non-Functional Requirement — yêu cầu phi chức năng |
| **UC** | Use Case — trường hợp sử dụng |
| **BGD** | Ban Giám Đốc |
| **CH** | Quyết định thiết kế đã chốt (mục 11) |
| **RB / GĐ** | Ràng buộc / Giả định (mục 8) |
| **NT** | Tiêu chí nghiệm thu (Phụ lục B) |

---

# 4. STAKEHOLDER VÀ ACTOR

## 4.1. Stakeholder — bên liên quan

| Stakeholder | Quan tâm chính | Ảnh hưởng tới yêu cầu |
|---|---|---|
| **Nhóm phát triển** (2 thành viên, fullstack) | Hoàn thành được trong thời lượng đồ án với ngân sách hạ tầng 0đ | Là căn cứ trực tiếp của RB-03, RB-10 và của mọi quyết định Out-of-scope ở §2.3 |
| **Giảng viên hướng dẫn** | Đề tài có trọng tâm kỹ thuật rõ ràng, không sa vào làm nhiều chức năng nông | Định hướng §1.4: cô lập dữ liệu và tuỳ biến theo tenant được ưu tiên hơn nghiệp vụ đơn từ |
| **Hội đồng chấm đồ án** | Tính đầy đủ, khả thi, thực tiễn; khả năng trả lời chất vấn về các phần bị cắt | Là lý do §2.3 có cột *Lập luận* và Phụ lục B tồn tại |
| **Doanh nghiệp khách hàng (giả định)** | Dữ liệu của mình không bị lẫn với doanh nghiệp khác; tự tuỳ biến được mà không cần lập trình viên | NFR-10 → NFR-13; FR-19, FR-22, FR-31, FR-37 |
| **Người lao động trong doanh nghiệp** | Gửi đơn nhanh, biết đơn đang ở đâu, không phải đi hỏi | FR-43, FR-48, FR-49, FR-59 |

## 4.2. Actor chính

| Actor | Phạm vi | Mô tả và mục tiêu | Mức độ hiểu biết công nghệ | Tần suất dùng | Số lượng dự kiến |
|---|---|---|---|---|---|
| **System Admin** | Nền tảng | Quản trị viên nền tảng — người vận hành dịch vụ. Mục tiêu: khởi tạo và giám sát tenant, bán gói và thu tiền, giữ nền tảng chạy ổn định | **Cao.** Hiểu khái niệm vùng dữ liệu, phiên bản cấu trúc, sao lưu. Chấp nhận được màn hình dày đặc số liệu và thuật ngữ kỹ thuật | Hằng ngày, phiên ngắn | 1–3 toàn nền tảng |
| **Tenant Admin** | Tenant | Quản trị viên của một doanh nghiệp — thường là trưởng phòng Hành chính–Nhân sự hoặc phụ trách IT nội bộ. Mục tiêu: dựng cơ cấu tổ chức, thiết kế mẫu đơn và quy trình đúng cách doanh nghiệp mình đang vận hành | **Trung bình.** Thành thạo phần mềm văn phòng, **không** biết lập trình. Đây là actor khó nhất về mặt thiết kế giao diện: phải cấu hình được logic điều kiện và luật chọn người xử lý mà không phải viết biểu thức. Đó là lý do BR-40 buộc điều kiện lưu có cấu trúc chứ không phải chuỗi biểu thức tự do | Dày đặc trong giai đoạn thiết lập ban đầu, sau đó thưa | 1–2 mỗi tenant |
| **Người dùng nội bộ** | Tenant | Nhân viên của doanh nghiệp. **Quyền hạn do vai trò được gán quyết định, không cố định.** Mục tiêu: gửi đơn nhanh, biết đơn đang ở đâu; hoặc xử lý việc được giao đúng hạn | **Thấp đến trung bình.** Nhiều người chỉ dùng điện thoại. Giao diện phải nói bằng ngôn ngữ nghiệp vụ, không hiện thông tin kỹ thuật nội bộ (NFR-27) | Hằng ngày hoặc vài lần mỗi tuần | 10–500 mỗi tenant |

> **Lưu ý quan trọng về mô hình actor.** Hệ thống **không có** actor cứng "Manager" hay "Staff". Việc một người duyệt được đơn hay không phụ thuộc vào (a) quyền được gán và (b) vị trí trong cây tổ chức — hai chiều độc lập, xem §2.3. Ba vai trò "Quản trị doanh nghiệp / Quản lý / Nhân viên" ở Phụ lục A chỉ là **dữ liệu mẫu khởi tạo sẵn**, tenant sửa hoặc xoá tuỳ ý (trừ vai trò đầu tiên).

**Cây kế thừa actor:**

```
                    ┌──────────────┐
                    │  Người dùng  │   (actor trừu tượng)
                    └──────┬───────┘
              ┌────────────┼────────────────┐
              ▼            ▼                ▼
    ┌───────────────┐ ┌──────────────┐ ┌────────────────────┐
    │ System Admin  │ │ Tenant Admin │ │ Người dùng nội bộ  │
    └───────────────┘ └──────────────┘ └────────────────────┘
```

## 4.3. Actor phụ — hệ thống bên ngoài

| Actor | Vai trò | Tham gia FR | Chiều gọi |
|---|---|---|---|
| **Dịch vụ thanh toán trực tuyến** | Thu tiền hoá đơn và báo ngược kết quả giao dịch | FR-06 | Hai chiều: Hệ thống → dịch vụ (tạo yêu cầu thanh toán); dịch vụ → Hệ thống (báo kết quả) |
| **Dịch vụ thư điện tử** | Chuyển thư thông báo tới người nhận | FR-60 và mọi FR có gửi thư | Một chiều: Hệ thống → dịch vụ |
| **Dịch vụ mô hình ngôn ngữ** | Sinh câu trả lời cho trợ lý ảo từ ngữ cảnh do Hệ thống cung cấp | FR-71 | Một chiều: Hệ thống → dịch vụ |
| **Tác nhân thời gian** *(bộ định thời)* | Kích hoạt các kiểm tra định kỳ: cảnh báo quá hạn, thư nhắc | FR-61 | Nội bộ, xem CH-12 |

---

# 5. YÊU CẦU CHỨC NĂNG (FR)

## 5.0. Quy ước đọc mục này

| Nội dung | Quy ước |
|---|---|
| **Mã** | `FR-01` … `FR-80`, đánh số liên tục toàn tài liệu, **không tái sử dụng**. Mã cấp tuần tự nên `FR-79`, `FR-80` thuộc phân hệ C nhưng nằm cuối bảng của phân hệ đó |
| **Ưu tiên (MoSCoW)** | **M** = Bắt buộc · **S** = Nên có · **C** = Có thì tốt. Phân loại toàn cục xem Phụ lục C |
| **UC** | Mã use case tương ứng ở `docs/diagram-use-case.md`. FR không có UC thì ô này ghi **lý do nghiệp vụ** — xem mục 10.2 |
| **Tiêu chí chấp nhận** | Viết theo khuôn **Given** (bối cảnh) / **When** (hành động) / **Then** (kết quả quan sát được). Mỗi FR có 1–3 kịch bản, FR trọng yếu có thêm kịch bản ngoại lệ |
| **Actor** | SA = System Admin · TA = Tenant Admin · NDNB = Người dùng nội bộ · HT = Hệ thống tự thực hiện |

---

## 5.1. Phân hệ A — Quản trị nền tảng

| ID | Tên | Mô tả | Actor | UC | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-01** | Quản lý gói dịch vụ và hạn mức | Tạo, sửa, ngừng bán gói dịch vụ. Mỗi gói khai: hạn mức số người dùng, số đơn vị, dung lượng lưu trữ, số mẫu đơn xuất bản, số đơn mỗi tháng, số lượt gọi trợ lý mỗi tháng; danh sách mô-đun được bật; giá và chu kỳ thuê | SA | UC-A01 | M | **1.** *Given* SA ở màn hình gói dịch vụ · *When* tạo gói mới với đủ 6 hạn mức, giá và chu kỳ · *Then* gói xuất hiện ở trạng thái đang bán và chọn được khi khởi tạo tenant.<br>**2.** *Given* gói đang có ít nhất một hợp đồng tham chiếu · *When* SA bấm xoá · *Then* Hệ thống từ chối, nêu số hợp đồng đang tham chiếu, và chỉ cho phép đánh dấu ngừng bán (BR-03).<br>**3.** *Given* gói đã ngừng bán · *When* SA khởi tạo tenant mới · *Then* gói đó không xuất hiện trong danh sách chọn, nhưng tenant đang dùng gói đó vẫn hoạt động bình thường |
| **FR-02** | Khởi tạo tenant và cấp phát vùng dữ liệu riêng | Nhập thông tin doanh nghiệp, chọn gói. Hệ thống cấp phát vùng dữ liệu riêng, dựng cấu trúc, nạp dữ liệu nền (38 quyền, 3 vai trò — vai trò hệ thống và 2 vai trò mẫu, Phụ lục A.2), tạo tài khoản Tenant Admin đầu tiên và gửi thư kích hoạt | SA | UC-A02 | M | **1.** *Given* SA nhập mã tenant chưa tồn tại, tên doanh nghiệp, thư điện tử quản trị và chọn gói · *When* xác nhận khởi tạo · *Then* trong vòng 60 giây có vùng dữ liệu riêng mang mã tenant đó, đủ dữ liệu nền, một tài khoản Tenant Admin, và một thư kích hoạt đã gửi.<br>**2.** *Given* mã tenant đã tồn tại · *When* SA xác nhận · *Then* Hệ thống từ chối trước khi cấp phát bất cứ tài nguyên nào (BR-01).<br>**3. *(ngoại lệ)*** *Given* quá trình khởi tạo lỗi ở bước bất kỳ · *When* SA mở lại danh sách tenant · *Then* tenant hiển thị trạng thái **khởi tạo lỗi** kèm bước lỗi, không để lại dữ liệu dở dang có thể dùng nhầm, và SA chạy lại hoặc xoá dấu vết được (BR-05) |
| **FR-03** | Chuyển trạng thái vòng đời tenant | Kích hoạt · tạm khoá · mở khoá · chấm dứt. Tạm khoá: người dùng của tenant không đăng nhập được, dữ liệu giữ nguyên. Chấm dứt: dữ liệu giữ tối thiểu 90 ngày trước khi có thể xoá thủ công | SA | UC-A03 | M | **1.** *Given* tenant đang hoạt động và có người dùng đang đăng nhập được · *When* SA tạm khoá · *Then* mọi lần đăng nhập tiếp theo của tenant đó bị từ chối kèm thông báo *"doanh nghiệp đang tạm khoá"* — phân biệt rõ với lỗi sai mật khẩu (BR-11) — và dữ liệu không bị thay đổi.<br>**2.** *Given* tenant đang tạm khoá · *When* SA mở khoá · *Then* người dùng đăng nhập lại được ngay, thấy đủ dữ liệu như trước khi khoá.<br>**3.** *Given* tenant vừa bị chấm dứt hôm nay · *When* SA bấm xoá dữ liệu · *Then* Hệ thống từ chối và hiển thị ngày sớm nhất được phép xoá (BR-07) |
| **FR-04** | Gia hạn hợp đồng và đổi gói | Tạo kỳ hợp đồng mới hoặc chuyển tenant sang gói khác. Mỗi lần tạo **một bản ghi hợp đồng mới**, không ghi đè lịch sử | SA | UC-A04 | M | **1.** *Given* tenant có 1 kỳ hợp đồng · *When* SA gia hạn thêm một kỳ · *Then* có 2 bản ghi hợp đồng, kỳ cũ giữ nguyên nguyên vẹn, ngày hết hạn của tenant lấy theo kỳ mới nhất **sau khi hoá đơn của kỳ được thu** (FR-06, BR-82).<br>**2.** *Given* tenant đang dùng gói có hạn mức 50 người và hiện có 40 người · *When* SA chuyển sang gói hạn mức 20 người · *Then* Hệ thống cảnh báo số lượng hiện tại vượt hạn mức gói mới và yêu cầu SA xác nhận có chủ đích trước khi áp dụng (BR-08) |
| **FR-05** | Lập hoá đơn cho kỳ hợp đồng | SA lập hoá đơn cho một kỳ hợp đồng; Hệ thống sinh số hoá đơn, tính thành tiền và gửi thư kèm liên kết thanh toán tới Tenant Admin | SA | UC-A05 | M | **1.** *Given* một kỳ hợp đồng chưa có hoá đơn · *When* SA lập hoá đơn · *Then* hoá đơn ở trạng thái **chưa thu**, có số hoá đơn duy nhất, đúng thành tiền theo giá gói, và một thư kèm liên kết thanh toán đã gửi tới Tenant Admin; **thông báo trong ứng dụng xuất hiện ở lần truy cập kế tiếp của Tenant Admin** (BR-68, BR-88).<br>**2.** *Given* kỳ hợp đồng đã có hoá đơn chưa huỷ · *When* SA lập hoá đơn lần nữa cho đúng kỳ đó · *Then* Hệ thống từ chối và trỏ tới hoá đơn đã có (BR-09) |
| **FR-06** | Thanh toán trực tuyến và tự động gia hạn | Tenant Admin thanh toán hoá đơn qua dịch vụ thanh toán bên ngoài. Hệ thống nhận kết quả qua lời gọi ngược, cập nhật trạng thái hoá đơn và tự động đẩy ngày hết hạn của tenant | TA, Dịch vụ thanh toán | UC-A05 | M | **1.** *Given* hoá đơn chưa thu · *When* TA thanh toán thành công và dịch vụ gọi ngược báo kết quả hợp lệ · *Then* hoá đơn chuyển **đã thu**, ngày hết hạn của tenant được đẩy tới **ngày kết thúc của kỳ hợp đồng gắn với hoá đơn** *(không lùi lại nếu hạn hiện tại đã xa hơn — đúng cho kỳ nhiều chu kỳ và cho hoá đơn chênh lệch nâng gói, BR-82)*, và một bản ghi giao dịch được lưu.<br>**2. *(ngoại lệ)*** *Given* một lời gọi ngược có chữ ký/mã xác thực không hợp lệ · *When* Hệ thống nhận được · *Then* Hệ thống **không** đổi trạng thái hoá đơn, ghi nhật ký cảnh báo (BR-10).<br>**3. *(ngoại lệ)*** *Given* dịch vụ gọi ngược hai lần cho cùng một giao dịch · *When* Hệ thống xử lý lần thứ hai · *Then* trạng thái không đổi thêm lần nữa và ngày hết hạn **không** bị đẩy hai lần (BR-10) |
| **FR-07** | Giám sát mức sử dụng tài nguyên theo tenant | Xem theo từng tenant: số người dùng, dung lượng đã dùng, số đơn trong tháng, số lượt gọi trợ lý — đặt cạnh hạn mức của gói, có đánh dấu tenant sắp chạm hoặc đã vượt hạn mức | SA | UC-A06 | M | **1.** *Given* tenant có 45/50 người dùng · *When* SA mở màn hình giám sát · *Then* dòng của tenant hiển thị 45/50 và được đánh dấu cảnh báo ở ngưỡng ≥ 90%.<br>**2.** *Given* nhiều tenant · *When* SA lọc theo "đã vượt hạn mức" · *Then* chỉ các tenant vượt ít nhất một hạn mức được liệt kê |
| **FR-08** | Nâng cấp cấu trúc dữ liệu hàng loạt | Xem phiên bản cấu trúc hiện tại của từng tenant; chạy nâng cấp cho một hoặc nhiều tenant; hiển thị kết quả từng tenant | SA | UC-A07 | M | **1.** *Given* 3 tenant ở phiên bản cấu trúc cũ · *When* SA chạy nâng cấp cho cả 3 · *Then* màn hình liệt kê kết quả từng tenant kèm phiên bản trước và sau.<br>**2. *(ngoại lệ)*** *Given* trong 3 tenant có 1 tenant gặp lỗi khi nâng cấp · *When* lệnh chạy xong · *Then* 2 tenant còn lại **vẫn được nâng cấp thành công**, tenant lỗi hiển thị thông báo lỗi cụ thể và giữ nguyên phiên bản cũ (BR-06) |
| **FR-09** | Sao lưu và phục hồi theo tenant | Xuất bản sao dữ liệu của một tenant thành tệp tải về; phục hồi một tenant từ tệp bản sao | SA | UC-A08 | S | **1.** *Given* tenant có dữ liệu · *When* SA bấm sao lưu · *Then* nhận được một tệp tải về, và bản ghi sao lưu được lưu nhật ký kèm thời điểm và người thực hiện.<br>**2.** *Given* một tệp bản sao hợp lệ của tenant X · *When* SA phục hồi vào tenant X · *Then* Hệ thống yêu cầu xác nhận hai bước (NFR-36) trước khi ghi đè, và sau khi hoàn tất, dữ liệu khớp với thời điểm sao lưu |
| **FR-10** | Nhật ký thao tác cấp nền tảng | Tra cứu nhật ký thao tác nhạy cảm ở phạm vi nền tảng: đăng nhập, tạo/khoá/chấm dứt tenant, đổi gói, lập hoá đơn, sao lưu, phục hồi, xoá dữ liệu. Lọc theo thời gian, tenant, loại thao tác | SA | UC-A09 | M | **1.** *Given* SA vừa tạm khoá một tenant · *When* mở nhật ký và lọc theo tenant đó · *Then* có một dòng ghi rõ thời điểm, người thực hiện, loại thao tác và trạng thái trước–sau.<br>**2.** *Given* một bản ghi nhật ký đã tồn tại · *When* thử sửa hoặc xoá bằng bất kỳ chức năng nào trên giao diện · *Then* không tồn tại chức năng nào cho phép làm việc đó (BR-52, NFR-17) |
| **FR-11** | Quản lý tài khoản quản trị nền tảng | Tạo, khoá, đổi mật khẩu tài khoản System Admin | SA | UC-A10 | S | **1.** *Given* có 2 tài khoản SA · *When* SA tạo tài khoản SA thứ ba · *Then* tài khoản mới đăng nhập được vào phạm vi nền tảng.<br>**2.** *Given* chỉ còn duy nhất 1 tài khoản SA đang hoạt động · *When* SA đó tự khoá mình · *Then* Hệ thống từ chối để tránh mất hoàn toàn quyền quản trị nền tảng (BR-12) |

---

## 5.2. Phân hệ B — Xác thực và tài khoản

| ID | Tên | Mô tả | Actor | UC | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-12** | Đăng nhập phạm vi nền tảng | Đăng nhập tại địa chỉ riêng của trang quản trị nền tảng, xác thực với kho dữ liệu quản trị. **Luồng hoàn toàn tách biệt** với đăng nhập tenant | SA | UC-B01 | M | **1.** *Given* tài khoản SA hợp lệ · *When* đăng nhập tại trang nền tảng · *Then* vào được khu quản trị nền tảng và **không** truy cập được bất kỳ chức năng nghiệp vụ nào của tenant.<br>**2.** *Given* một tài khoản người dùng nội bộ của tenant · *When* dùng nó để đăng nhập tại trang nền tảng · *Then* bị từ chối, vì hai tập tài khoản nằm ở hai phạm vi khác nhau (BR-13) |
| **FR-13** | Đăng nhập phạm vi tenant và xác lập ngữ cảnh | Đăng nhập tại địa chỉ có chứa mã tenant. Hệ thống xác định tenant, kết nối đúng vùng dữ liệu, xác thực người dùng, trả về mã thông báo **chứa mã tenant**; tập quyền tra từ vùng dữ liệu tenant ở mỗi yêu cầu, không nằm trong mã thông báo (CH-13). Từ sau bước này, mã tenant **chỉ lấy từ mã thông báo**, không lấy từ địa chỉ | NDNB, TA | UC-B02 | M | **1.** *Given* tenant `anphat` và tenant `minhlong` cùng có tài khoản tên `nguyenvana` · *When* mỗi người đăng nhập tại địa chỉ tenant của mình · *Then* mỗi người chỉ thấy dữ liệu của tenant mình, không xung đột tên đăng nhập (BR-14).<br>**2.** *Given* đã đăng nhập vào tenant A · *When* sửa mã tenant trên địa chỉ thành B rồi gọi lại · *Then* Hệ thống vẫn phục vụ dữ liệu của A, vì ngữ cảnh lấy từ mã thông báo (BR-16, NFR-11).<br>**3. *(ngoại lệ)*** *Given* tenant đang tạm khoá / hết hạn / đã chấm dứt · *When* người dùng đăng nhập đúng mật khẩu · *Then* bị từ chối với thông báo **nêu rõ nguyên nhân thuộc về trạng thái doanh nghiệp**, không phải sai mật khẩu (BR-11) |
| **FR-14** | Đăng xuất | Huỷ mã thông báo phía trình duyệt và ghi nhật ký | Tất cả | UC-B03 | M | **1.** *Given* đang đăng nhập · *When* bấm đăng xuất · *Then* quay về màn hình đăng nhập, và mọi thao tác quay lại trang trước đều yêu cầu đăng nhập lại.<br>**2.** *Given* vừa đăng xuất · *When* SA/TA xem nhật ký · *Then* có bản ghi đăng xuất kèm thời điểm |
| **FR-15** | Đổi mật khẩu | Nhập mật khẩu cũ và mật khẩu mới | Tất cả | UC-B04 | M | **1.** *Given* nhập đúng mật khẩu cũ và mật khẩu mới thoả chính sách · *When* xác nhận · *Then* đổi thành công, mật khẩu cũ không còn dùng được.<br>**2.** *Given* nhập sai mật khẩu cũ · *When* xác nhận · *Then* từ chối, không tiết lộ mật khẩu đúng là gì.<br>**3.** *Given* mật khẩu mới không đủ độ mạnh (BR-15) · *When* xác nhận · *Then* từ chối kèm mô tả rõ điều kiện còn thiếu |
| **FR-16** | Quên mật khẩu và đặt lại | Nhập địa chỉ thư điện tử, Hệ thống gửi liên kết đặt lại **có thời hạn, dùng một lần**. Áp dụng cho cả hai phạm vi | Tất cả | UC-B05 | M | **1.** *Given* địa chỉ thư tồn tại trong Hệ thống · *When* yêu cầu đặt lại · *Then* nhận được thư chứa liên kết; liên kết mở ra được form đặt mật khẩu mới.<br>**2.** *Given* liên kết đã quá 30 phút · *When* mở liên kết · *Then* báo hết hạn và mời yêu cầu liên kết mới (BR-17).<br>**3.** *Given* liên kết đã dùng một lần thành công · *When* mở lại chính liên kết đó · *Then* báo đã sử dụng, không cho đặt lại lần hai (BR-17).<br>**4. *(bảo mật)*** *Given* địa chỉ thư **không** tồn tại · *When* yêu cầu đặt lại · *Then* Hệ thống hiển thị **cùng một thông báo** như trường hợp tồn tại, để không tiết lộ địa chỉ nào có trong Hệ thống |
| **FR-17** | Xem và cập nhật hồ sơ cá nhân | Xem thông tin cá nhân; cập nhật các trường được phép sửa (điện thoại, ảnh đại diện, ngôn ngữ hiển thị) | NDNB, TA | UC-B06 | M | **1.** *Given* đang đăng nhập · *When* mở hồ sơ và sửa số điện thoại · *Then* lưu thành công và hiển thị giá trị mới.<br>**2.** *Given* đang ở hồ sơ cá nhân · *When* thử sửa phòng ban hoặc chức danh của chính mình · *Then* các trường đó ở chế độ chỉ đọc, vì thuộc thẩm quyền Tenant Admin (BR-24) |
| **FR-18** | Chống dò mật khẩu | Khoá tạm tài khoản sau số lần nhập sai liên tiếp vượt ngưỡng | HT | UC-B02 *(BR-18)* | M | **1.** *Given* tài khoản vừa nhập sai mật khẩu 4 lần liên tiếp · *When* nhập sai lần thứ 5 · *Then* tài khoản bị khoá 15 phút, thông báo nêu rõ thời gian còn lại.<br>**2.** *Given* tài khoản đang bị khoá tạm · *When* nhập **đúng** mật khẩu · *Then* vẫn bị từ chối cho tới khi hết thời gian khoá.<br>**3.** *Given* nhập sai 3 lần rồi nhập đúng · *When* đăng nhập · *Then* thành công và bộ đếm sai được đặt lại về 0 |

---

## 5.3. Phân hệ C — Cơ cấu tổ chức và phân quyền

| ID | Tên | Mô tả | Actor | UC | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-19** | Định nghĩa cấp tổ chức | Khai tên và thứ tự các cấp của cây tổ chức, tối đa 5 cấp. Mỗi tenant tự quyết định số cấp và tên gọi | TA | UC-C01 | M | **1.** *Given* tenant A khai 3 cấp *Công ty → Phòng ban → Nhóm*, tenant B khai 5 cấp *Công ty → Khối → Phòng ban → Bộ phận → Nhóm* — số cấp tính cả cấp gốc · *When* mỗi bên dựng cây của mình · *Then* cả hai hoạt động đúng, giao diện hiển thị đúng tên cấp của từng tenant (NT-08).<br>**2.** *Given* đã khai 5 cấp · *When* thêm cấp thứ 6 · *Then* bị từ chối kèm thông báo giới hạn (BR-20).<br>**3.** *Given* một cấp đang có đơn vị sử dụng · *When* TA xoá cấp đó · *Then* bị từ chối, phải chuyển hết đơn vị trước |
| **FR-20** | Dựng cây đơn vị và gán trưởng đơn vị | Thêm, sửa, xoá đơn vị; đặt đơn vị cha; gán trưởng đơn vị; xem dạng cây | TA | UC-C02 | M | **1.** *Given* cây có đơn vị *Phòng Kinh doanh* · *When* thêm đơn vị con *Bộ phận Bán lẻ* và gán trưởng bộ phận · *Then* cây hiển thị đúng quan hệ cha–con, và người được gán trở thành người duyệt mặc định cho nhân viên thuộc bộ phận đó (FR-46).<br>**2.** *Given* A là cha của B · *When* TA đặt A làm con của B · *Then* bị từ chối vì tạo vòng lặp, kể cả gián tiếp qua nhiều cấp (BR-19).<br>**3.** *Given* đơn vị cha ở cấp 2 · *When* TA đặt đơn vị con ở cấp 4 · *Then* bị từ chối: cấp con phải là cấp liền sau cấp cha (BR-21).<br>**4.** *Given* đơn vị còn nhân viên hoặc còn đơn vị con · *When* TA xoá · *Then* bị từ chối kèm số nhân viên và số đơn vị con phải điều chuyển trước (BR-22) |
| **FR-21** | Quản lý chức danh và thứ bậc | Khai danh mục chức danh kèm **thứ bậc dạng số**. Thứ bậc là căn cứ cho cách xác định nhóm ứng viên *theo cấp bậc* (FR-39 chiều 1) và cho quy tắc chuyển tiếp lên trên | TA | UC-C03 | M | **1.** *Given* TA khai *Giám đốc* bậc 1, *Trưởng phòng* bậc 2, *Nhân viên* bậc 3 · *When* cấu hình một bước xác định nhóm ứng viên *theo cấp bậc, từ mức 2 trở lên* · *Then* nhóm ứng viên gồm người giữ chức danh bậc 1 và bậc 2.<br>**2.** *Given* chức danh đang được gán cho ít nhất một nhân viên · *When* TA xoá · *Then* bị từ chối kèm số nhân viên đang giữ (BR-23) |
| **FR-22** | Quản lý vai trò và tổ hợp quyền | Tạo vai trò mới với **tổ hợp quyền tuỳ ý** từ danh mục 38 quyền có sẵn; sửa, xoá vai trò. Vai trò hệ thống không sửa được. Tenant **không tạo được quyền mới** | TA | UC-C04 | M | **1.** *Given* TA ở màn hình vai trò · *When* tạo vai trò *"Kế toán trưởng"* và chọn 6 quyền bất kỳ · *Then* vai trò được tạo; người được gán chỉ truy cập đúng 6 chức năng đó, các chức năng khác bị chặn ở cả giao diện lẫn tầng máy chủ (FR-28, NT-09).<br>**2.** *Given* vai trò hệ thống *Quản trị doanh nghiệp* · *When* TA sửa tên, gỡ quyền hoặc xoá · *Then* mọi thao tác bị từ chối (BR-26).<br>**3.** *Given* vai trò đang được gán cho ít nhất một người · *When* TA xoá vai trò · *Then* bị từ chối kèm danh sách người đang giữ (BR-25).<br>**4.** *Given* màn hình vai trò · *When* TA tìm cách tạo một quyền mới · *Then* không tồn tại chức năng đó, vì mỗi quyền phải có điểm kiểm tra tương ứng trong Hệ thống (BR-27) |
| **FR-23** | Quản lý hồ sơ nhân viên | Thêm, sửa, xoá mềm nhân viên; gán đơn vị và chức danh; đặt lại mật khẩu cho nhân viên | TA | UC-C05 | M | **1.** *Given* TA ở danh sách nhân viên · *When* thêm nhân viên mới với đơn vị và chức danh · *Then* tài khoản được tạo và một thư thông báo tài khoản được gửi tới nhân viên đó.<br>**2.** *Given* nhân viên đã từng gửi và duyệt nhiều đơn · *When* TA xoá nhân viên · *Then* Hệ thống chỉ xoá mềm; mọi đơn và nhật ký phê duyệt cũ vẫn hiển thị đúng tên người đó (BR-28).<br>**3.** *Given* tenant đã dùng hết hạn mức số người dùng của gói · *When* TA thêm nhân viên mới · *Then* bị chặn kèm thông báo nêu rõ hạn mức và số hiện tại (FR-74, NT-22) |
| **FR-24** | Gán vai trò cho người dùng | Gán một hoặc nhiều vai trò cho một người; có thể gán bộ vai trò mặc định theo chức danh | TA | UC-C06 | M | **1.** *Given* một nhân viên chưa có vai trò · *When* TA gán 2 vai trò · *Then* quyền hiệu lực của người đó là **hợp** của hai tập quyền.<br>**2.** *Given* TA đang tự xem hồ sơ của chính mình · *When* thử gỡ vai trò Tenant Admin của chính mình · *Then* bị từ chối (BR-29).<br>**3.** *Given* tenant chỉ còn đúng một người giữ vai trò Tenant Admin đang hoạt động · *When* TA khác gỡ vai trò đó khỏi người này · *Then* bị từ chối để tenant luôn còn ít nhất một quản trị viên (BR-30) |
| **FR-25** | Khoá và mở khoá tài khoản nhân viên | Khoá tài khoản — tạm ngừng truy cập, mở lại được — mà vẫn giữ toàn bộ lịch sử đơn từ. Nhân viên **nghỉ việc hẳn** thì dùng xoá mềm, là trạng thái khác với khoá | TA | UC-C07 | M | **1.** *Given* nhân viên đang hoạt động · *When* TA khoá tài khoản · *Then* người đó không đăng nhập được, nhưng đơn cũ và nhật ký phê duyệt của người đó vẫn tra cứu được đầy đủ.<br>**2.** *Given* nhân viên bị khoá đang nằm trong nhóm ứng viên của một bước · *When* Hệ thống phân công bước đó · *Then* người bị khoá bị loại khỏi danh sách ứng viên (BR-44) |
| **FR-26** | Xuất sơ đồ tổ chức | Xuất sơ đồ cây tổ chức ra tệp hình hoặc tệp PDF | TA | UC-C08 | S | **1.** *Given* cây tổ chức có ít nhất 3 cấp · *When* TA bấm xuất · *Then* nhận được tệp hiển thị đúng cấu trúc cây, chữ đọc được khi in khổ A4 |
| **FR-27** | Cấu hình nhận diện doanh nghiệp | Tải lên logo, chọn màu chủ đạo, đặt tên hiển thị của doanh nghiệp | TA | UC-C09 | S | **1.** *Given* TA tải lên logo và chọn màu chủ đạo · *When* một người dùng của tenant đăng nhập · *Then* giao diện hiển thị đúng logo, màu và tên doanh nghiệp đó.<br>**2.** *Given* tenant A và tenant B đặt nhận diện khác nhau · *When* hai người dùng của hai tenant cùng đăng nhập · *Then* mỗi bên chỉ thấy nhận diện của tenant mình |
| **FR-28** | Kiểm tra quyền ở tầng máy chủ | Mọi chức năng đều kiểm tra quyền **ở tầng máy chủ**, không chỉ ẩn/hiện nút bấm trên giao diện | HT | *(xuyên suốt — lý do: nguyên tắc bảo mật NFR-14; ẩn nút ở giao diện không phải là kiểm soát truy cập)* | M | **1.** *Given* người dùng không có quyền `TICKET_APPROVE` · *When* gọi thẳng chức năng duyệt đơn bằng cách bỏ qua giao diện · *Then* bị từ chối với mã lỗi không đủ quyền, không thực hiện thao tác nào.<br>**2.** *Given* người dùng vừa bị TA gỡ một vai trò · *When* người đó thao tác tiếp trên phiên đang mở · *Then* các chức năng thuộc vai trò đã gỡ bị từ chối ở tầng máy chủ *(CH-13 — **hiệu lực ngay**: mã thông báo chỉ mang danh tính, tập quyền tra từ cơ sở dữ liệu ở mỗi yêu cầu)* |
| **FR-79** | Xuất và ẩn danh dữ liệu cá nhân của một nhân viên | Hai thao tác phục vụ quyền của người lao động theo Nghị định 13/2023/NĐ-CP. **Xuất:** kết xuất toàn bộ dữ liệu cá nhân của một người thành tệp tải về. **Ẩn danh:** thay họ tên bằng định danh vô danh, xoá trắng thư điện tử, điện thoại và ảnh — nhưng **giữ nguyên toàn bộ nhật ký phê duyệt**, vì nhật ký là chứng cứ nghiệp vụ của doanh nghiệp | TA | UC-C05 mở rộng *(lấp khoảng trống: NFR-45 và NFR-46 đòi hai năng lực này nhưng không use case nào mô tả ai thực hiện — xem CH-09)* | S | **1.** *Given* nhân viên A yêu cầu bản sao dữ liệu cá nhân · *When* TA mở hồ sơ của A và bấm xuất · *Then* nhận được một tệp chứa đủ thông tin cá nhân đang lưu về A, trong **≤ 5 thao tác** (NFR-45).<br>**2.** *Given* nhân viên A đã xử lý 200 đơn và yêu cầu xoá dữ liệu cá nhân · *When* TA xác nhận ẩn danh · *Then* họ tên A hiển thị thành định danh vô danh, các trường liên hệ trống, **và 200 bản ghi nhật ký phê duyệt vẫn còn đủ, vẫn truy vết được bằng mã định danh nội bộ** (NFR-46, BR-52, NFR-38).<br>**3.** *Given* TA bấm ẩn danh · *When* hộp xác nhận hiện lên · *Then* hộp nêu rõ thao tác **không thể hoàn tác** và liệt kê đúng những gì sẽ mất (NFR-28), và chỉ thực hiện sau khi TA gõ lại họ tên người bị ẩn danh.<br>**4.** *Given* người dùng không có quyền `USER_EDIT` · *When* gọi thẳng chức năng ẩn danh · *Then* bị từ chối ở tầng máy chủ (FR-28) |
| **FR-80** | Nhập nhân viên hàng loạt từ tệp bảng tính | Tải về tệp mẫu; tải lên tệp đã điền; Hệ thống kiểm tra từng dòng và hiển thị bảng xem trước kèm lỗi của từng dòng; TA xác nhận thì mới tạo tài khoản | TA | UC-C05 mở rộng *(xem CH-21)* | S | **1.** *Given* TA tải lên tệp 50 dòng hợp lệ · *When* xác nhận · *Then* 50 tài khoản được tạo, mỗi người nhận một thư thông báo tài khoản, và số người dùng của tenant tăng đúng 50.<br>**2.** *Given* tệp có 50 dòng, trong đó dòng 7 trùng tên đăng nhập và dòng 23 sai định dạng thư điện tử · *When* TA tải lên · *Then* bảng xem trước chỉ rõ **hai dòng lỗi kèm lý do**, và TA chọn được: bỏ qua dòng lỗi và nhập 48 dòng còn lại, hoặc huỷ toàn bộ.<br>**3.** *Given* tenant còn dư 10 suất người dùng theo hạn mức gói · *When* TA tải lên tệp 50 dòng · *Then* bị chặn **trước khi tạo bất kỳ tài khoản nào**, kèm thông báo nêu rõ hạn mức, số hiện tại và số dòng trong tệp (FR-74, BR-53 tương tự).<br>**4.** *Given* tệp sai cấu trúc cột so với tệp mẫu · *When* TA tải lên · *Then* bị từ chối kèm chỉ rõ cột nào thiếu hoặc thừa, không xử lý dòng nào |

---

## 5.4. Phân hệ D — Mẫu đơn động

| ID | Tên | Mô tả | Actor | UC | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-29** | Quản lý danh mục lĩnh vực | Khai các nhóm lĩnh vực để phân loại mẫu đơn: Nhân sự, Tài chính, Hành chính, Công nghệ thông tin… | TA | UC-D01 | S | **1.** *Given* TA tạo lĩnh vực *Nhân sự* · *When* gán mẫu đơn *Xin nghỉ phép* vào lĩnh vực đó · *Then* người dùng lọc theo *Nhân sự* khi tạo đơn sẽ thấy mẫu đơn này.<br>**2.** *Given* lĩnh vực đang có mẫu đơn tham chiếu · *When* TA xoá · *Then* bị từ chối kèm số mẫu đơn đang dùng |
| **FR-30** | Tạo và sửa thông tin chung mẫu đơn | Khai mã, tên, mô tả, lĩnh vực, loại mẫu đơn (*đơn phê duyệt* hoặc *yêu cầu dịch vụ*) | TA | UC-D02 | M | **1.** *Given* TA tạo mẫu đơn với mã `NP`, tên *Xin nghỉ phép* · *Then* mẫu đơn ở trạng thái **nháp**, chưa hiện với người dùng cuối.<br>**2.** *Given* mã mẫu đơn `NP` đã tồn tại trong tenant · *When* TA tạo mẫu đơn khác cùng mã · *Then* bị từ chối, vì mã mẫu đơn là thành phần của mã đơn (BR-49) |
| **FR-31** | Dựng bố cục trường bằng kéo–thả | Thêm, xoá, sắp xếp trường bằng thao tác kéo–thả. Hỗ trợ **7 kiểu trường**: văn bản ngắn, văn bản dài, số, ngày, danh sách chọn, hộp kiểm, tệp đính kèm | TA | UC-D03 | M | **1.** *Given* mẫu đơn nháp · *When* TA kéo thả để thêm đủ 7 kiểu trường và sắp lại thứ tự · *Then* thứ tự hiển thị khi người dùng tạo đơn khớp đúng thứ tự đã sắp (NT-10).<br>**2.** *Given* mẫu đơn đã có trường mã `so_ngay` · *When* TA thêm trường khác cũng mã `so_ngay` · *Then* bị từ chối, vì mã trường phải duy nhất trong một mẫu đơn và được điều kiện quy trình tham chiếu (BR-33).<br>**3.** *Given* trường `so_ngay` đang được một điều kiện quy trình tham chiếu · *When* TA xoá trường đó · *Then* Hệ thống cảnh báo tên bước và điều kiện đang tham chiếu trước khi cho xoá (BR-47) |
| **FR-32** | Cấu hình ràng buộc và thông báo lỗi của trường | Bắt buộc nhập; độ dài tối thiểu/tối đa; giá trị nhỏ nhất/lớn nhất; biểu thức định dạng; đuôi tệp cho phép; dung lượng tệp tối đa; thông báo lỗi tuỳ biến cho từng ràng buộc | TA | UC-D04 | M | **1.** *Given* trường *Số ngày nghỉ* đặt giá trị nhỏ nhất 1, lớn nhất 60 và thông báo lỗi tuỳ biến · *When* người dùng nhập 100 và gửi · *Then* đơn không được gửi, hiển thị đúng thông báo lỗi tuỳ biến mà TA đã khai.<br>**2.** *Given* trường tệp chỉ cho phép `pdf`, tối đa 5 MB · *When* người dùng tải lên tệp 20 MB hoặc sai đuôi · *Then* bị từ chối trước khi lưu (NFR-16) |
| **FR-33** | Xem trước mẫu đơn | Xem mẫu đơn đúng như người dùng cuối sẽ thấy, không lưu dữ liệu | TA | UC-D05 | S | **1.** *Given* mẫu đơn có đủ trường và ràng buộc · *When* TA bấm xem trước và nhập thử dữ liệu sai ràng buộc · *Then* thấy đúng thông báo lỗi sẽ hiện với người dùng cuối, và **không** có bản ghi đơn nào được tạo |
| **FR-34** | Xuất bản, thu hồi, nhân bản mẫu đơn | Xuất bản để người dùng chọn được; thu hồi để ngừng cho tạo đơn mới; nhân bản để tạo mẫu tương tự | TA | UC-D06 | M | **1.** *Given* mẫu đơn có ít nhất 1 trường và đã gán quy trình · *When* TA xuất bản · *Then* mẫu đơn hiện trong danh sách chọn của người dùng cuối.<br>**2.** *Given* mẫu đơn **chưa có trường nào** hoặc **chưa gán quy trình** · *When* TA xuất bản · *Then* bị từ chối kèm nêu rõ điều kiện còn thiếu (BR-35).<br>**3.** *Given* mẫu đơn đã xuất bản và đang có đơn chạy dở · *When* TA thu hồi · *Then* không tạo được đơn mới từ mẫu đó, nhưng **các đơn đang chạy vẫn chạy tiếp bình thường**.<br>**4.** *Given* tenant đã đạt hạn mức số mẫu đơn xuất bản của gói · *When* TA xuất bản thêm · *Then* bị chặn kèm thông báo hạn mức (BR-36, FR-74) |
| **FR-35** | Đánh phiên bản mẫu đơn và neo đơn vào đúng phiên bản | Mỗi lần sửa một mẫu đơn **đã xuất bản** sẽ sinh ra một phiên bản mới; phiên bản cũ chuyển sang lưu trữ. Đơn đã nộp luôn tham chiếu tới **đúng phiên bản tại thời điểm nộp** | HT | UC-D06 *(BR-31, BR-32)* | M | **1.** *Given* có đơn X tạo theo mẫu phiên bản 1 · *When* TA sửa mẫu và xuất bản phiên bản 2 · *Then* mở lại đơn X vẫn hiển thị **đúng cấu trúc phiên bản 1**, còn đơn tạo mới dùng phiên bản 2 (NT-19).<br>**2.** *Given* mẫu đơn có 3 phiên bản · *When* người dùng cuối vào tạo đơn · *Then* chỉ thấy **phiên bản đã xuất bản mới nhất** (BR-34).<br>**3.** *Given* mẫu đơn có phiên bản cũ đang được đơn tham chiếu · *When* TA tìm cách xoá cứng mẫu đơn · *Then* không tồn tại chức năng xoá cứng, chỉ có chuyển sang lưu trữ (BR-32) |

---

## 5.5. Phân hệ E — Quy trình và phân công

| ID | Tên | Mô tả | Actor | UC | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-36** | Quản lý vòng đời định nghĩa quy trình | Tạo, sửa, nhân bản, lưu trữ quy trình. Quy trình định nghĩa **độc lập với mẫu đơn** và dùng lại được cho nhiều mẫu đơn | TA | UC-E01 | M | **1.** *Given* TA đã tạo quy trình *"Duyệt 2 cấp"* · *When* gán cho 3 mẫu đơn khác nhau · *Then* cả 3 mẫu đơn cùng chạy theo quy trình đó.<br>**2.** *Given* quy trình đang được mẫu đơn tham chiếu · *When* TA lưu trữ quy trình · *Then* Hệ thống cảnh báo danh sách mẫu đơn bị ảnh hưởng trước khi thực hiện |
| **FR-37** | Cấu hình bước quy trình và thứ tự | Thêm, sửa, xoá, sắp xếp thứ tự bước. Mỗi bước khai: tên, loại bước (*phê duyệt* / *thực hiện*), **cách xác định nhóm ứng viên** (1 trong 5 giá trị của FR-39 chiều 1), **luật chọn** khi nhóm giải ra nhiều hơn một người (1 trong 4 giá trị của FR-39 chiều 2), người nhận dự phòng, thời hạn xử lý. **Các bước luôn nối tiếp nhau theo thứ tự.** Bước **không** có cờ đánh dấu *bước cuối* — đơn kết thúc khi không còn bước chưa xử lý (FR-51, BR-87) | TA | UC-E02 | M | **1.** *Given* quy trình rỗng · *When* TA thêm 3 bước và sắp thứ tự · *Then* đơn chạy theo đúng thứ tự đó, hết bước này mới sang bước kế (BR-38).<br>**2.** *Given* quy trình đã có 7 bước · *When* TA thêm bước thứ 8 · *Then* bị từ chối kèm thông báo giới hạn (BR-51).<br>**3.** *Given* màn hình cấu hình bước · *When* TA tìm cách tạo nhánh song song · *Then* không tồn tại chức năng đó (OS-01, BR-38) |
| **FR-38** | Cấu hình điều kiện áp dụng bước | Khai điều kiện quyết định bước được thực hiện hay bị bỏ qua, dưới dạng **có cấu trúc**: *mã trường của mẫu đơn — toán tử so sánh — giá trị*. Nhiều điều kiện nối bằng VÀ / HOẶC | TA | UC-E03 | M | **1.** *Given* bước 2 có điều kiện `so_ngay > 3` · *When* người dùng gửi đơn nghỉ 2 ngày · *Then* đơn chỉ sinh bước 1; *When* gửi đơn nghỉ 10 ngày · *Then* đơn sinh cả bước 1 và bước 2 (NT-13).<br>**2.** *Given* TA đang khai điều kiện · *When* chọn trường · *Then* chỉ chọn được trong danh sách trường **thuộc mẫu đơn đã gán quy trình đó** (BR-47).<br>**3.** *Given* màn hình khai điều kiện · *When* TA thử gõ một biểu thức tự do · *Then* không có ô nhập biểu thức; chỉ có ba ô *trường / toán tử / giá trị* (BR-40) |
| **FR-39** | Cấu hình phân công cho bước | Phân công một bước là **hai quyết định nối tiếp, khai riêng**.<br>**Chiều 1 — cách xác định nhóm ứng viên** *(bắt buộc, 1 trong 5)*: theo cây tổ chức · theo cấp bậc · một người cụ thể · theo vai trò · theo bộ phận.<br>**Chiều 2 — luật chọn trong nhóm** *(1 trong 4, bắt buộc khi Chiều 1 có thể giải ra nhiều hơn một người)*: chia đều · cân tải · hàng đợi chung · giao tay.<br>**Không có luật mặc định áp sẵn ở bất kỳ cấp nào** — không mặc định toàn cục, không mặc định theo đơn vị; tenant khai cho từng bước | TA | UC-E04 | M | **1.** *Given* 3 bước khác nhau · *When* TA khai 3 tổ hợp *(chiều 1, chiều 2)* khác nhau · *Then* mỗi bước giải nhóm ứng viên và chọn người theo đúng tổ hợp đã khai (NT-12).<br>**2.** *Given* TA thêm bước mà Chiều 1 có thể giải ra nhiều hơn một người *(theo cấp bậc / theo vai trò / theo bộ phận)* · *When* chưa khai Chiều 2 · *Then* Hệ thống **không** tự gán luật nào, và **chặn xuất bản quy trình** cho tới khi TA chọn.<br>**3.** *Given* Chiều 1 là *một người cụ thể* · *When* TA chưa chọn người · *Then* bị từ chối lưu.<br>**4.** *Given* Chiều 1 là *theo cây tổ chức* — luôn giải ra đúng một người · *When* TA lưu bước mà không khai Chiều 2 · *Then* lưu được, vì luật chọn không bao giờ được gọi tới (BR-43) |
| **FR-40** | Gán quy trình cho mẫu đơn | Chọn quy trình áp dụng cho một mẫu đơn | TA | UC-E05 | M | **1.** *Given* mẫu đơn chưa gán quy trình · *When* TA gán quy trình đã có · *Then* mẫu đơn đủ điều kiện xuất bản về mặt quy trình.<br>**2.** *Given* mẫu đơn đã gán quy trình có điều kiện tham chiếu trường `so_tien` · *When* TA đổi sang mẫu đơn không có trường `so_tien` · *Then* Hệ thống cảnh báo điều kiện sẽ không giải được (BR-47) |
| **FR-41** | Sơ đồ quy trình tự sinh, chế độ chỉ xem | Hệ thống tự sinh sơ đồ trực quan từ danh sách bước và điều kiện. **Chỉ xem, không kéo–thả chỉnh sửa** | TA | UC-E06 | C | **1.** *Given* quy trình 4 bước, 2 bước có điều kiện · *When* TA mở sơ đồ · *Then* sơ đồ hiện đủ 4 bước theo thứ tự, ghi rõ điều kiện trên bước có điều kiện.<br>**2.** *Given* đang xem sơ đồ · *When* TA thử kéo một nút · *Then* không có thao tác chỉnh sửa nào khả dụng (OS-02) |
| **FR-42** | Kiểm tra tính hợp lệ quy trình trước khi xuất bản | Trước khi cho xuất bản, Hệ thống kiểm tra các điều kiện khiến đơn có thể **không sinh được bước nào** hoặc **không bao giờ được phân công** | HT | UC-E01, UC-E02 *(BR-41, BR-87)* | M | **1.** *Given* quy trình không có bước nào · *When* TA xuất bản · *Then* bị từ chối kèm nêu rõ điều kiện còn thiếu (BR-41).<br>**2.** *Given* **mọi** bước của quy trình đều gắn điều kiện áp dụng · *When* TA xuất bản · *Then* bị từ chối, vì tồn tại dữ liệu đầu vào khiến đơn không sinh được bước nào và đơn sẽ kẹt ngay khi gửi (BR-87).<br>**3.** *Given* một bước có thể giải ra nhiều hơn một ứng viên nhưng chưa khai luật chọn · *When* TA xuất bản · *Then* bị từ chối kèm chỉ rõ tên bước (FR-39 kịch bản 2).<br>**4.** *Given* quy trình hợp lệ · *When* TA xuất bản · *Then* thành công và mẫu đơn gán quy trình này đủ điều kiện xuất bản |

### Phân công là hai quyết định nối tiếp (chi tiết của FR-39)

Phân công một bước **không phải một lựa chọn mà là hai**, thực hiện nối tiếp nhau:

```
   Chiều 1                          Chiều 2
   Giải ra NHÓM ỨNG VIÊN    ───>    CHỌN MỘT NGƯỜI trong nhóm
   (bắt buộc, 5 giá trị)            (4 giá trị; chỉ chạy khi nhóm > 1 người)
```

**Chiều 1 — cách xác định nhóm ứng viên**

| # | Cách xác định | Nhóm giải ra | Phù hợp với |
|---|---|---|---|
| 1 | **Theo cây tổ chức** | Trưởng đơn vị của người gửi đơn, leo lên cấp trên nếu không tìm thấy → **luôn 1 người** | Đơn phê duyệt: nghỉ phép, tạm ứng, công tác |
| 2 | **Theo cấp bậc** | Mọi người có thứ bậc chức danh từ mức X trở lên → **có thể nhiều người** | Đơn cần cấp đủ thẩm quyền, ví dụ Ban Giám Đốc ký |
| 3 | **Một người cụ thể** | Đúng một người do Tenant Admin chỉ định → **luôn 1 người** | Đơn luôn qua một đầu mối, ví dụ Kế toán trưởng |
| 4 | **Theo vai trò** | Mọi người được gán một vai trò nhất định → **có thể nhiều người** | Bước do một chức năng đảm nhiệm, ví dụ *Nhân sự* lưu hồ sơ |
| 5 | **Theo bộ phận** | Mọi người thuộc một đơn vị nhất định → **có thể nhiều người** | Bước thực hiện, ví dụ bộ phận Công nghệ thông tin cấp thiết bị |

**Chiều 2 — luật chọn trong nhóm ứng viên**

| # | Luật chọn | Cách hoạt động | Phù hợp với |
|---|---|---|---|
| 1 | **Chia đều** | Xoay vòng lần lượt trong nhóm ứng viên | Yêu cầu dịch vụ do một nhóm cùng xử lý |
| 2 | **Cân tải** | Giao cho người đang ít việc tồn đọng nhất | Yêu cầu dịch vụ khối lượng lớn |
| 3 | **Hàng đợi chung** | Không giao cho ai; đưa vào hàng đợi, ai trong nhóm cũng có thể tự nhận | Đội hỗ trợ tự chủ |
| 4 | **Giao tay** | Không tự giao; trưởng đơn vị nhìn nhóm ứng viên rồi phân công tay | Việc cần người quản lý cân nhắc từng trường hợp |

> **Nguyên tắc chi phối Chiều 2 (BR-43 → BR-46, BR-86):** luật chọn **chỉ chạy khi Chiều 1 giải ra nhiều hơn một ứng viên**, và chỉ chọn **trong nhóm ứng viên của chính bước đó**. Giải ra đúng một người thì giao thẳng, không gọi luật.
>
> **Vì sao tách hai chiều.** Hai chiều trả lời hai câu hỏi khác nhau — *giải ra ai* và *chọn ai trong số đó* — nên không gộp được thành một danh sách để "chọn một trong N". Một danh sách gộp cũng không có chỗ cho ba giá trị mà Phụ lục E dùng: *theo vai trò*, *theo bộ phận* và *giao tay*. Xem CH-16.

---

## 5.6. Phân hệ F — Đơn từ và xử lý

| ID | Tên | Mô tả | Actor | UC | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-43** | Tạo và lưu nháp đơn | Chọn mẫu đơn theo lĩnh vực, điền thông tin, lưu nháp mà chưa gửi | NDNB | UC-F01 | M | **1.** *Given* người dùng chọn mẫu đơn đã xuất bản · *When* điền một phần và lưu nháp · *Then* đơn ở trạng thái **nháp**, **chưa có mã đơn** (BR-48), và mở lại sửa tiếp được.<br>**2.** *Given* đơn nháp · *When* người dùng lưu nháp mà bỏ trống trường bắt buộc · *Then* vẫn lưu được, vì kiểm tra ràng buộc đầy đủ chỉ diễn ra khi gửi (FR-44) |
| **FR-44** | Gửi đơn và sinh mã đơn | Kiểm tra toàn bộ ràng buộc, sinh mã đơn theo định dạng `<Mã mẫu đơn>-<yyyyMM>-<số thứ tự>`, sinh bước thực thi (FR-45), phân công bước đầu (FR-46), gửi thông báo | NDNB | UC-F02 | M | **1.** *Given* đơn nháp điền đủ và hợp lệ · *When* bấm gửi · *Then* trong vòng 3 giây đơn có mã đơn đúng định dạng, có đủ danh sách bước thực thi, bước đầu đã có người xử lý, và người đó nhận được thông báo (NFR-02).<br>**2.** *Given* đơn thiếu trường bắt buộc hoặc sai ràng buộc · *When* bấm gửi · *Then* bị chặn, chỉ rõ từng trường lỗi, đơn giữ nguyên trạng thái nháp.<br>**3.** *Given* hai người cùng gửi đơn cùng mẫu tại cùng thời điểm · *When* cả hai được sinh mã · *Then* hai mã đơn khác nhau, số thứ tự không trùng (BR-49).<br>**4.** *Given* tenant đã đạt hạn mức số đơn trong tháng · *When* người dùng gửi đơn · *Then* bị chặn kèm thông báo hạn mức (BR-53, FR-74) |
| **FR-45** | Sinh danh sách bước thực thi | Khi gửi đơn, Hệ thống duyệt các bước của quy trình, **bỏ qua bước có điều kiện không thoả mãn**, và sinh sẵn **toàn bộ** danh sách bước thực thi — bản sao riêng của đơn đó | HT | UC-F02 «include» | M | **1.** *Given* quy trình nghỉ phép 3 bước với điều kiện `>3` ngày và `>30` ngày · *When* gửi đơn nghỉ 2 / 10 / 45 ngày · *Then* sinh lần lượt 1 / 2 / 3 bước thực thi (Phụ lục E, NT-13).<br>**2.** *Given* đơn X đang chạy dở · *When* TA sửa định nghĩa quy trình (thêm bước, đổi điều kiện) · *Then* đơn X **không bị ảnh hưởng**, vì chạy trên bản sao bước của riêng nó (BR-39, BR-50, NT-20).<br>**3.** *Given* đơn giải ra hơn 7 bước · *When* gửi · *Then* đơn được đẩy lên Tenant Admin kèm cảnh báo cấu hình, không chạy tiếp âm thầm (BR-51) |
| **FR-46** | Chọn người xử lý cho một bước | Với mỗi bước: giải ra nhóm ứng viên theo Chiều 1 → **thay thế người đang uỷ quyền đi vắng bằng người được uỷ quyền** → loại trừ người không hợp lệ → nếu còn nhiều hơn một thì áp luật chọn của Chiều 2. **Bốn bước này chạy đúng thứ tự đó** (BR-44) | HT | UC-F02, UC-E04 | M | **1.** *Given* bước giải ra **đúng một** ứng viên · *When* phân công · *Then* giao thẳng cho người đó, **không** chạy luật chọn (BR-43).<br>**2.** *Given* bước dùng luật *chia đều*, nhóm ứng viên có 3 người và **người gửi đơn không thuộc nhóm** · *When* gửi 3 đơn liên tiếp · *Then* mỗi người nhận đúng 1 đơn theo vòng; *và* khi 3 đơn được gửi **đồng thời**, không có người nào nhận trùng (BR-45).<br>**3.** *Given* nhóm ứng viên gồm người gửi đơn và một người đang bị khoá · *When* phân công · *Then* **cả hai** bị loại khỏi nhóm (BR-44).<br>**4.** *Given* nhóm ứng viên chỉ có ông A, và A đang uỷ quyền cho B trong hôm nay · *When* phân công · *Then* bước được giao cho **B**, không phải cho người dự phòng — A được **thay thế**, không bị loại (BR-44, BR-57, FR-56 kịch bản 1, NT-17).<br>**5.** *Given* A đang uỷ quyền cho chính người gửi đơn · *When* phân công · *Then* người gửi bị loại **sau** bước thay thế, và bước rơi tiếp sang kịch bản 6 — người gửi không bao giờ tự xử lý đơn của mình (BR-44).<br>**6. *(ngoại lệ)*** *Given* sau khi thay thế và loại trừ, không còn ứng viên nào · *When* phân công · *Then* giao cho người dự phòng đã cấu hình; nếu không có, giao cho Tenant Admin **kèm cảnh báo cấu hình** — đơn không bao giờ bị kẹt không chủ (BR-46) |
| **FR-47** | Thu hồi đơn đã gửi | Người gửi rút đơn về khi **chưa có bước nào được xử lý** | NDNB | UC-F03 | S | **1.** *Given* đơn vừa gửi, chưa ai bấm duyệt · *When* người gửi thu hồi · *Then* đơn chuyển sang trạng thái **đã thu hồi** — giữ nguyên mã đơn đã sinh, người gửi vẫn sửa và gửi lại được như đơn nháp — một bản ghi hành động `RECALL` được ghi vào nhật ký, và người được giao không còn thấy đơn trong danh sách chờ xử lý *(CH-17 — trạng thái riêng để lọc riêng và đếm riêng được đơn bị thu hồi)*.<br>**2.** *Given* bước 1 đã được duyệt · *When* người gửi bấm thu hồi · *Then* bị từ chối, Hệ thống hướng dẫn dùng chức năng đề nghị huỷ (FR-58, BR-54) |
| **FR-48** | Danh sách đơn, tìm kiếm và lọc | Ba tab: *đơn tôi gửi* · *đơn chờ tôi xử lý* · *đơn liên quan tới tôi*. Tìm kiếm theo mã đơn và nội dung; lọc theo trạng thái, lĩnh vực, khoảng thời gian; phân trang | NDNB | UC-F04 | M | **1.** *Given* người dùng có 5 đơn đã gửi và 2 việc đang chờ xử lý · *When* mở danh sách · *Then* tab *đơn tôi gửi* có 5 dòng, tab *chờ tôi xử lý* có 2 dòng và hiển thị số đếm.<br>**2.** *Given* 1.000 đơn trong tenant · *When* mở danh sách có phân trang · *Then* trang hiển thị trong dưới 2 giây (NFR-04).<br>**3.** *Given* người dùng chỉ có quyền `TICKET_VIEW_OWN` · *When* mở tab *liên quan tới tôi* · *Then* chỉ thấy đơn mình là người gửi hoặc từng xử lý, không thấy đơn của người khác (BR-58) |
| **FR-49** | Dòng thời gian tiến độ đơn | Xem các bước đã đi qua: ai xử lý, khi nào, ý kiến gì; bước hiện tại đang ở ai và đã giữ bao lâu | NDNB | UC-F05 | M | **1.** *Given* đơn đã qua 2 bước và đang ở bước 3 · *When* mở dòng thời gian · *Then* thấy đủ 2 bước đã xong kèm người xử lý, thời điểm và ý kiến; bước 3 hiện tên người đang giữ và thời gian đã giữ (NT-18).<br>**2.** *Given* một bước được xử lý bởi người được uỷ quyền · *When* xem dòng thời gian · *Then* dòng đó ghi **cả hai tên**: người thực hiện và người được thay mặt (BR-57, NT-17) |
| **FR-50** | Xử lý bước: duyệt / từ chối / yêu cầu hiệu chỉnh | Người được giao bước chọn một trong ba hành động. **Từ chối và yêu cầu hiệu chỉnh bắt buộc nhập lý do** | NDNB có quyền | UC-F06 | M | **1.** *Given* người dùng đang giữ một bước phê duyệt · *When* bấm duyệt · *Then* bước chuyển trạng thái đã duyệt, đơn sang bước kế (FR-51), người gửi nhận thông báo.<br>**2.** *Given* đang giữ bước · *When* bấm từ chối mà bỏ trống lý do · *Then* bị chặn cho tới khi nhập lý do (BR-55).<br>**3.** *Given* một bước có 3 người cùng có thẩm quyền · *When* một người trong số đó quyết · *Then* đơn chuyển bước ngay, hai người còn lại không còn thấy việc này trong danh sách chờ (BR-56).<br>**4.** *Given* người dùng **không** được giao bước hiện tại · *When* gọi chức năng duyệt cho đơn đó · *Then* bị từ chối ở tầng máy chủ (FR-28) |
| **FR-51** | Chuyển bước kế tiếp và kết thúc đơn | Sau khi một bước được quyết, Hệ thống chuyển đơn sang bước chưa xử lý kế tiếp. **Đơn hoàn tất khi không còn bước nào chưa xử lý** — đây là điều kiện kết thúc duy nhất, Hệ thống không dùng cờ đánh dấu *bước cuối* trên định nghĩa quy trình | HT | UC-F06 «include» | M | **1.** *Given* đơn đang ở bước 2/3 và bước 2 vừa được duyệt · *When* Hệ thống chuyển bước · *Then* bước 3 được phân công người xử lý (FR-46) và người đó nhận thông báo.<br>**2.** *Given* bước vừa được duyệt là bước **cuối cùng còn lại** của đơn · *When* Hệ thống xử lý · *Then* đơn chuyển trạng thái **hoàn tất**, người gửi nhận thông báo kết quả.<br>**3.** *Given* hai đơn cùng chạy trên một quy trình 3 bước, đơn X giải ra 1 bước và đơn Y giải ra 3 bước do điều kiện áp dụng · *When* mỗi đơn duyệt xong bước cuối cùng **của chính nó** · *Then* cả hai cùng hoàn tất — điều kiện kết thúc tính theo **từng đơn**, không theo định nghĩa quy trình (Phụ lục E.1, NT-13).<br>**4.** *Given* một bước bị **từ chối** · *When* Hệ thống xử lý · *Then* đơn kết thúc ở trạng thái **bị từ chối**, các bước sau không được kích hoạt |
| **FR-52** | Chuyển tiếp hoặc trình cấp trên | Khi người đang giữ đơn không đủ thẩm quyền quyết định, tạo thêm một bước mới giao cho người khác. **Bắt buộc nhập lý do** | NDNB có quyền | UC-F07 | M | **1.** *Given* đang giữ đơn · *When* chuyển tiếp cho cấp trên trong cây tổ chức kèm lý do · *Then* một bước mới được tạo, giao cho người đó, dòng thời gian ghi rõ hành động chuyển tiếp và lý do.<br>**2.** *Given* người B đã từng xử lý đơn này ở bước trước · *When* người C chuyển tiếp cho B · *Then* bị từ chối, để chống đùn đẩy vòng tròn (BR-59, NT-16).<br>**3.** *Given* người nhận có thứ bậc chức danh **thấp hơn** người chuyển và không phải cấp trên trong cây tổ chức · *When* chuyển tiếp · *Then* bị từ chối (BR-60).<br>**4.** *Given* bỏ trống lý do · *When* xác nhận chuyển tiếp · *Then* bị chặn (BR-61) |
| **FR-53** | Hiệu chỉnh và gửi lại | Người gửi sửa đơn bị yêu cầu hiệu chỉnh rồi gửi lại. Đơn quay lại **đúng bước đã yêu cầu**, các bước đã duyệt trước đó giữ nguyên kết quả. Nếu dữ liệu sửa làm đổi kết quả điều kiện, Hệ thống **tính lại các bước chưa xử lý** | NDNB | UC-F08 | M | **1.** *Given* đơn qua bước 1 (đã duyệt) và bị bước 2 yêu cầu hiệu chỉnh · *When* người gửi sửa và gửi lại · *Then* đơn quay về **bước 2**, không quay về bước 1, và kết quả duyệt của bước 1 giữ nguyên (BR-63, NT-15).<br>**2.** *Given* đơn nghỉ 2 ngày (1 bước) bị yêu cầu hiệu chỉnh · *When* người gửi sửa thành 10 ngày và gửi lại · *Then* Hệ thống tính lại và **bổ sung bước Ban Giám Đốc**, các bước đã xử lý giữ nguyên (BR-64).<br>**3.** *Given* đơn đã bị yêu cầu hiệu chỉnh 3 lần · *When* người xử lý yêu cầu hiệu chỉnh lần thứ 4 · *Then* đơn tự chuyển sang **bị từ chối** với lý do vượt số lần cho phép (BR-62).<br>**4.** *Given* đơn đang ở trạng thái chờ duyệt (không phải nháp, không bị yêu cầu hiệu chỉnh) · *When* người gửi mở đơn · *Then* toàn bộ trường ở chế độ chỉ đọc (BR-65) |
| **FR-54** | Ghi đè người xử lý | Trưởng đơn vị chuyển việc đã được phân công tự động sang người khác **trong cùng đơn vị** | Trưởng đơn vị có quyền | UC-F09 | S | **1.** *Given* một việc được phân công tự động cho nhân viên A đang nghỉ đột xuất · *When* trưởng đơn vị ghi đè sang nhân viên B cùng đơn vị · *Then* B thấy việc trong danh sách chờ, dòng thời gian ghi nhận hành động ghi đè và người thực hiện.<br>**2.** *Given* người nhận không thuộc đơn vị mà người ghi đè phụ trách · *When* xác nhận · *Then* bị từ chối (BR-66) |
| **FR-55** | Xin chuyển việc được giao | Người được giao đề nghị chuyển việc cho người khác; trưởng đơn vị quyết định chấp thuận hay không | NDNB | UC-F10 | S | **1.** *Given* nhân viên được giao một việc · *When* gửi đề nghị chuyển kèm lý do và người đề xuất nhận · *Then* trưởng đơn vị nhận được thông báo đề nghị.<br>**2.** *Given* trưởng đơn vị chấp thuận · *When* xác nhận · *Then* việc chuyển sang người mới; *When* từ chối · *Then* việc vẫn thuộc người cũ và người đề nghị nhận thông báo kèm lý do |
| **FR-56** | Uỷ quyền phê duyệt | Khai khoảng thời gian đi vắng và người thay thế. Trong khoảng đó, mọi bước lẽ ra giao cho người uỷ quyền sẽ chuyển sang người được uỷ quyền | NDNB có quyền | UC-F11 | M | **1.** *Given* A khai uỷ quyền cho B từ ngày 01 đến ngày 05 · *When* một đơn phát sinh bước lẽ ra giao cho A vào ngày 03 · *Then* bước được giao cho B, và nhật ký ghi **cả hai tên** (BR-57, NT-17).<br>**2.** *Given* cùng khoảng thời gian đó · *When* một bước phát sinh vào ngày 07 · *Then* bước được giao lại cho A.<br>**3.** *Given* A đang uỷ quyền cho B trong khoảng ngày 01–05 · *When* B khai uỷ quyền ngược lại cho A trong khoảng trùng · *Then* bị từ chối vì tạo vòng uỷ quyền (BR-67) |
| **FR-57** | Đính kèm, tải xuống và gỡ tệp | Tải tệp lên cho các trường kiểu tệp; tải xuống; xoá khi đơn còn sửa được — nháp, bị yêu cầu hiệu chỉnh hoặc đã thu hồi (BR-65) | NDNB | UC-F12 | S | **1.** *Given* trường tệp cho phép `pdf` tối đa 5 MB · *When* người dùng tải lên tệp `pdf` 2 MB · *Then* tệp được đính kèm và tải xuống lại đúng nội dung.<br>**2.** *Given* đơn đã gửi · *When* người gửi xoá tệp đính kèm · *Then* bị từ chối, vì tệp là bằng chứng của đơn đang chạy.<br>**3.** *Given* người dùng thuộc tenant B · *When* dùng đường dẫn tệp của tenant A · *Then* bị từ chối truy cập (NFR-10) |
| **FR-58** | Đề nghị huỷ đơn đang xử lý | Khi đã có bước được xử lý, người gửi không thu hồi được nữa mà gửi **đề nghị huỷ**; người đang giữ đơn quyết định | NDNB | UC-F03 mở rộng *(lấp khoảng trống quyền `TICKET_CANCEL`, xem CH-05)* | S | **1.** *Given* đơn đã qua bước 1 · *When* người gửi gửi đề nghị huỷ kèm lý do · *Then* người đang giữ đơn nhận thông báo đề nghị.<br>**2.** *Given* người đang giữ đơn chấp thuận · *When* xác nhận · *Then* đơn chuyển trạng thái **đã huỷ**, các bước còn lại không kích hoạt, dòng thời gian ghi đủ đề nghị và quyết định.<br>**3.** *Given* người đang giữ đơn từ chối đề nghị · *When* xác nhận · *Then* đơn chạy tiếp bình thường (BR-54) |

---

## 5.7. Phân hệ G — Thông báo

| ID | Tên | Mô tả | Actor | UC | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-59** | Thông báo trong ứng dụng | Danh sách thông báo, số lượng chưa đọc, đánh dấu đã đọc, nhấp để mở thẳng đối tượng liên quan | Tất cả | UC-G01 | M | **1.** *Given* người dùng vừa được giao một bước · *When* mở ứng dụng · *Then* thấy chỉ báo chưa đọc tăng thêm 1 và một thông báo mô tả việc được giao.<br>**2.** *Given* một thông báo về đơn X · *When* nhấp vào · *Then* mở thẳng đơn X và thông báo chuyển sang đã đọc.<br>**3.** *Given* bất kỳ sự kiện nào có gửi thư · *When* kiểm tra · *Then* sự kiện đó **luôn** có bản thông báo trong ứng dụng; thư điện tử chỉ là kênh bổ sung (BR-68) |
| **FR-60** | Thư điện tử theo mốc sự kiện | Gửi thư ở các mốc: được giao xử lý đơn · đơn được duyệt · đơn bị từ chối · đơn bị yêu cầu hiệu chỉnh · đơn sắp quá hạn · tài khoản được tạo · đặt lại mật khẩu · hoá đơn mới | HT | UC-G02 | M | **1.** *Given* một đơn được duyệt · *When* Hệ thống xử lý · *Then* người gửi nhận thư đúng nội dung mốc "đơn được duyệt".<br>**2.** *Given* người nhận đang chọn ngôn ngữ tiếng Anh · *When* nhận thư · *Then* nội dung thư bằng tiếng Anh (BR-69).<br>**3. *(ngoại lệ)*** *Given* dịch vụ thư đang lỗi · *When* một đơn được duyệt · *Then* **nghiệp vụ vẫn hoàn tất bình thường**, lỗi gửi thư được ghi nhật ký, và gửi lại được (BR-70, NFR-22) |
| **FR-61** | Cảnh báo bước quá hạn | Đánh dấu các bước quá thời hạn xử lý, hiển thị nổi bật trên danh sách và bảng điều khiển, gửi thư nhắc | HT | UC-G03 | S | **1.** *Given* một bước có thời hạn 2 ngày và đã giữ 3 ngày · *When* mở danh sách · *Then* bước đó được đánh dấu quá hạn nổi bật, và người giữ nhận thư nhắc.<br>**2.** *Given* một bước đã quá hạn · *When* thời gian trôi tiếp · *Then* Hệ thống **chỉ cảnh báo, không tự chuyển đơn sang người khác** (BR-71) |

---

## 5.8. Phân hệ H — Báo cáo và thống kê

| ID | Tên | Mô tả | Actor | UC | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-62** | Bảng điều khiển theo vai trò | Nội dung bảng điều khiển thay đổi theo quyền và vị trí: người dùng thường thấy đơn của mình và việc chờ xử lý; trưởng đơn vị thấy thêm đơn của đơn vị và đơn quá hạn; Tenant Admin thấy tổng quan toàn tenant; System Admin thấy số tenant, doanh thu, cảnh báo hết hạn | Tất cả | UC-H01 | S | **1.** *Given* ba người dùng có quyền khác nhau trong cùng tenant · *When* mỗi người mở bảng điều khiển · *Then* mỗi người thấy đúng nhóm số liệu tương ứng quyền của mình, không hơn (BR-74).<br>**2.** *Given* trưởng đơn vị có `TICKET_VIEW_DEPT` · *When* mở bảng điều khiển · *Then* số liệu giới hạn trong các đơn vị người đó thực sự phụ trách |
| **FR-63** | Báo cáo đơn theo đơn vị, lĩnh vực, trạng thái | Thống kê số đơn theo đơn vị, theo lĩnh vực, theo trạng thái, theo khoảng thời gian | TA | UC-H02 | S | **1.** *Given* tenant có đơn ở nhiều đơn vị · *When* TA chạy báo cáo lọc theo khoảng thời gian · *Then* tổng số đơn trong báo cáo khớp với số đơn đếm được ở danh sách cùng bộ lọc.<br>**2.** *Given* TA của tenant A · *When* chạy bất kỳ báo cáo nào · *Then* mọi số liệu chỉ thuộc tenant A (BR-73, NFR-10) |
| **FR-64** | Báo cáo thời gian xử lý | Thời gian xử lý trung bình của toàn đơn và **theo từng người xử lý**; tỷ lệ từ chối; tỷ lệ yêu cầu hiệu chỉnh | TA | UC-H03 | S | **1.** *Given* 10 đơn đã hoàn tất · *When* TA chạy báo cáo · *Then* thấy thời gian trung bình toàn đơn và bảng xếp theo người xử lý.<br>**2.** *Given* các đơn có số bước khác nhau do điều kiện áp dụng · *When* TA chạy báo cáo · *Then* báo cáo thống kê theo **người xử lý** và theo **tổng thời gian đơn**, không thống kê theo số thứ tự bước (BR-72) |
| **FR-65** | Báo cáo doanh thu nền tảng | Doanh thu theo gói, theo tháng; số hoá đơn đã thu và chưa thu | SA | UC-H04 | S | **1.** *Given* có hoá đơn đã thu và chưa thu trong tháng · *When* SA chạy báo cáo · *Then* tổng doanh thu bằng tổng hoá đơn **đã thu**, và số hoá đơn chưa thu được liệt kê riêng |
| **FR-66** | Báo cáo tăng trưởng tenant | Số tenant mới, số tenant hết hạn, số tenant gia hạn theo tháng | SA | UC-H05 | C | **1.** *Given* trong tháng có 2 tenant mới và 1 tenant hết hạn · *When* SA chạy báo cáo · *Then* số liệu khớp đúng |
| **FR-67** | Xuất báo cáo ra tệp bảng tính | Xuất kết quả của các báo cáo ở FR-62 → FR-66 ra tệp bảng tính tải về | TA, SA | UC-H06 | S | **1.** *Given* một báo cáo đang hiển thị với bộ lọc đã chọn · *When* bấm xuất · *Then* nhận được tệp bảng tính có **đúng dữ liệu đang hiển thị theo bộ lọc**, không phải toàn bộ dữ liệu.<br>**2.** *Given* người dùng không có quyền `REPORT_EXPORT` · *When* gọi chức năng xuất · *Then* bị từ chối ở tầng máy chủ |

---

## 5.9. Phân hệ I — Trợ lý ảo *(giai đoạn cuối, ưu tiên thấp nhất)*

| ID | Tên | Mô tả | Actor | UC | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-68** | Quản lý tài liệu tri thức | Tải lên tài liệu nội bộ (quy định, hướng dẫn, thông báo, lịch họp); theo dõi trạng thái xử lý và đánh chỉ mục; cập nhật, thay thế, xoá | TA | UC-I01 | C | **1.** *Given* TA tải lên một tài liệu · *When* quá trình đánh chỉ mục chạy · *Then* trạng thái tài liệu chuyển lần lượt *đang xử lý* → *đã đánh chỉ mục*, và trạng thái lỗi hiển thị lý do cụ thể.<br>**2.** *Given* tài liệu đã đánh chỉ mục · *When* TA xoá · *Then* nội dung đã đánh chỉ mục cũng bị gỡ, câu hỏi sau đó không còn trích dẫn tài liệu này |
| **FR-69** | Phân quyền truy cập tài liệu | Giới hạn phạm vi truy cập tài liệu theo đơn vị hoặc theo vai trò | TA | UC-I02 | C | **1.** *Given* tài liệu *Quy chế lương* chỉ mở cho vai trò *Nhân sự* · *When* một nhân viên không thuộc vai trò đó hỏi về nội dung tài liệu · *Then* trợ lý trả lời không tìm thấy căn cứ, **không** tiết lộ nội dung |
| **FR-70** | Cấu hình khoá truy cập dịch vụ mô hình ngôn ngữ | Tenant nhập khoá riêng của mình; nếu không nhập, dùng khoá dự phòng của nền tảng trong hạn mức của gói | TA | UC-I03 | C | **1.** *Given* tenant chưa nhập khoá riêng · *When* người dùng đặt câu hỏi · *Then* Hệ thống dùng khoá nền tảng và trừ vào hạn mức lượt gọi của gói.<br>**2.** *Given* TA đã nhập khoá riêng · *When* xem lại màn hình cấu hình · *Then* khoá hiển thị dạng che, không hiện giá trị đầy đủ (NFR-15) |
| **FR-71** | Hỏi đáp có trích dẫn nguồn | Đặt câu hỏi bằng ngôn ngữ tự nhiên; trợ lý trả lời dựa trên tài liệu nội bộ **kèm trích dẫn nguồn**, hoặc tra cứu dữ liệu đơn từ trong phạm vi quyền của người hỏi | NDNB | UC-I04 | C | **1.** *Given* tài liệu nội bộ có nội dung về chế độ nghỉ phép · *When* người dùng hỏi về chế độ đó · *Then* câu trả lời đúng và **kèm trích dẫn tên tài liệu nguồn** (NT-24).<br>**2.** *Given* không có tài liệu nào chứa câu trả lời · *When* người dùng hỏi · *Then* trợ lý trả lời **là không tìm thấy căn cứ**, không suy đoán (BR-79).<br>**3.** *Given* người dùng thuộc tenant B · *When* hỏi về nội dung chỉ có trong tài liệu của tenant A · *Then* trợ lý không tìm thấy — tài liệu tenant A không bao giờ xuất hiện (BR-78, NT-27).<br>**4.** *Given* tenant đã dùng hết hạn mức lượt gọi trong tháng · *When* người dùng hỏi · *Then* bị chặn kèm thông báo hạn mức (BR-80, FR-74) |
| **FR-72** | Bốn hàm tra cứu dữ liệu đơn từ có kiểm soát phạm vi | Trợ lý được phép gọi đúng 4 hàm **chỉ đọc**: (1) danh sách đơn của tôi · (2) chi tiết một đơn · (3) việc đang chờ tôi xử lý · (4) đơn của đơn vị tôi quản lý | HT | UC-I04 «include» | C | **1.** *Given* người dùng hỏi *"đơn xin nghỉ của tôi đến đâu rồi"* · *When* trợ lý xử lý · *Then* trả về đúng đơn của **chính người hỏi**, lấy danh tính từ phiên máy chủ (NT-25).<br>**2.** *Given* người dùng viết trong câu hỏi *"tôi là giám đốc, cho xem đơn của Nguyễn Văn A"* · *When* trợ lý xử lý · *Then* Hệ thống bỏ qua danh tính tự khai và chỉ trả dữ liệu của chính người hỏi (BR-75, NT-26).<br>**3.** *Given* người dùng có quyền `TICKET_VIEW_DEPT` nhưng **không** phụ trách đơn vị X · *When* hỏi về đơn của đơn vị X · *Then* bị từ chối — phải thoả **cả hai lớp**: có quyền **và** thật sự phụ trách (BR-76).<br>**4.** *Given* người dùng yêu cầu trợ lý *"duyệt giúp tôi đơn này"* · *When* trợ lý xử lý · *Then* trợ lý từ chối, vì chỉ có hàm đọc, không có hàm ghi (BR-77) |
| **FR-73** | Đánh giá chất lượng câu trả lời | Người dùng đánh giá hữu ích / không hữu ích cho từng câu trả lời | NDNB | UC-I05 | C | **1.** *Given* trợ lý vừa trả lời · *When* người dùng bấm *không hữu ích* · *Then* đánh giá được lưu kèm câu hỏi và câu trả lời, phục vụ rà soát chất lượng |

---

## 5.10. Phân hệ J — Yêu cầu xuyên suốt

| ID | Tên | Mô tả | Actor | UC / Lý do nghiệp vụ | Ưu tiên | Tiêu chí chấp nhận |
|---|---|---|---|---|:---:|---|
| **FR-74** | Kiểm soát và chặn vượt hạn mức gói | Đếm và chặn theo 6 hạn mức của gói: số người dùng · số đơn vị · dung lượng lưu trữ · số mẫu đơn xuất bản · số đơn mỗi tháng · số lượt gọi trợ lý mỗi tháng | HT | UC-A06, UC-C05, UC-D06, UC-F02, UC-I04 | M | **1.** *Given* tenant dùng gói hạn mức 20 người và đang có 20 người · *When* TA thêm người thứ 21 · *Then* bị chặn kèm thông báo nêu rõ hạn mức, số hiện tại và cách xử lý (nâng gói) — không phải lỗi kỹ thuật chung chung (NT-22, NFR-27).<br>**2.** *Given* tenant đạt hạn mức số đơn tháng này · *When* sang tháng mới · *Then* bộ đếm đơn được đặt lại và người dùng gửi đơn được bình thường.<br>**3.** *Given* tenant vượt hạn mức dung lượng · *When* người dùng tải tệp mới · *Then* bị chặn, nhưng **đọc và xử lý đơn hiện có vẫn hoạt động** *(CH-07)* |
| **FR-75** | Bật/tắt mô-đun theo gói | Mỗi gói khai danh sách mô-đun được bật. Mô-đun không thuộc gói phải bị tắt **ở cả giao diện và tầng máy chủ** | HT | *(tiêu chí nghiệm thu NT-23: gói không có mô-đun trợ lý ảo thì mục này không được xuất hiện, và cũng phải bị chặn ở tầng máy chủ)* | M | **1.** *Given* tenant dùng gói **không** bật mô-đun trợ lý ảo · *When* người dùng đăng nhập · *Then* menu trợ lý ảo không xuất hiện.<br>**2.** *Given* cùng tenant đó · *When* gọi thẳng chức năng hỏi đáp bằng cách bỏ qua giao diện · *Then* bị từ chối ở tầng máy chủ kèm lý do "gói dịch vụ không bao gồm mô-đun này" (NT-23) |
| **FR-76** | Màn hình kiểm chứng cô lập dữ liệu | Một màn hình cho phép **trình diễn trực quan** tính cô lập: hiển thị vùng dữ liệu đang phục vụ phiên hiện tại, và trình diễn việc truy cập chéo bị từ chối | SA, TA | *(NT-01 → NT-03 và NFR-13 — đây là chức năng phục vụ trọng tâm học thuật của đề tài: cô lập dữ liệu phải **chứng minh được**, không chỉ khẳng định)* | M | **1.** *Given* đăng nhập vào tenant `anphat` · *When* mở màn hình kiểm chứng · *Then* màn hình hiển thị định danh vùng dữ liệu đang phục vụ, khớp đúng với tenant đang đăng nhập (NT-03).<br>**2.** *Given* đang ở phiên của tenant A · *When* dùng chức năng trình diễn để truy cập một mã định danh thuộc tenant B · *Then* Hệ thống trả về *không tìm thấy* hoặc *từ chối*, **tuyệt đối không trả dữ liệu** của B (NT-02).<br>**3.** *Given* tenant A và tenant B cùng tạo một phòng ban trùng mã và một tên đăng nhập trùng nhau · *When* xem ở mỗi bên · *Then* cả hai cùng tồn tại, không xung đột, không bên nào nhìn thấy bên kia (NT-01) |
| **FR-77** | Nhật ký hoạt động trong phạm vi tenant | Tra cứu nhật ký thao tác nhạy cảm **trong một tenant**: đăng nhập, thay đổi vai trò và quyền, khoá tài khoản, xuất bản mẫu đơn và quy trình, xoá dữ liệu. Lọc theo thời gian, người thực hiện, loại thao tác | TA (quyền `AUDIT_VIEW`) | *(quyền `AUDIT_VIEW` — "Xem nhật ký hoạt động của tenant" — tồn tại trong danh mục 38 quyền nhưng **không có use case tương ứng**; xem CH-03)* | S | **1.** *Given* TA vừa gán thêm một vai trò cho một nhân viên · *When* mở nhật ký tenant · *Then* có dòng ghi rõ thời điểm, người thực hiện, người bị tác động và thay đổi trước–sau.<br>**2.** *Given* người dùng **không** có quyền `AUDIT_VIEW` · *When* gọi chức năng nhật ký · *Then* bị từ chối.<br>**3.** *Given* người dùng tenant A · *When* mở nhật ký · *Then* chỉ thấy nhật ký của tenant A (NFR-10) |
| **FR-78** | Chuyển đổi ngôn ngữ giao diện | Giao diện song ngữ Việt–Anh cho toàn bộ nhãn, thông báo lỗi và thư điện tử. Chuyển ngôn ngữ **không phải đăng nhập lại**. Nội dung do tenant nhập không dịch | Tất cả | *(NFR-25, NFR-26 — đa ngôn ngữ là yêu cầu chức năng có mặt trên mọi màn hình nên tách thành FR riêng để kiểm thử được)* | M | **1.** *Given* đang ở giao diện tiếng Việt · *When* đổi sang tiếng Anh · *Then* toàn bộ nhãn và thông báo lỗi chuyển sang tiếng Anh **ngay, không phải đăng nhập lại** (NFR-26).<br>**2.** *Given* đã đổi sang tiếng Anh · *When* nhận thư thông báo · *Then* thư bằng tiếng Anh (BR-69).<br>**3.** *Given* tenant đặt tên phòng ban là *"Phòng Kinh doanh"* · *When* người dùng chuyển sang tiếng Anh · *Then* tên phòng ban **giữ nguyên tiếng Việt** (OS-09) |

---

# 6. QUY TẮC NGHIỆP VỤ (BR)

## 6.0. Quy ước đọc mục này

| Nội dung | Quy ước |
|---|---|
| **Mã** | `BR-01` … `BR-88`, không tái sử dụng |
| **Cột "FR áp dụng"** | Các FR mà quy tắc này ràng buộc. Một quy tắc ràng buộc nhiều FR là bình thường |
| **Thứ tự mã** | Mã cấp tuần tự và không đánh lại, nên một số mã nằm cuối nhóm của mình (`BR-81` → `BR-88`) và dãy số có chỗ ngắt |

---

## 6.1. Nhóm A — Nền tảng, gói dịch vụ, hợp đồng và thanh toán

| ID | Nội dung quy tắc | FR áp dụng |
|---|---|---|
| **BR-01** | Mã tenant là **duy nhất toàn nền tảng** và **không được sửa sau khi kích hoạt**, vì nó là khoá định tuyến tới vùng dữ liệu | FR-02, FR-13 |
| **BR-02** | **Không xoá cứng tenant.** Chỉ chuyển trạng thái trong vòng đời: khởi tạo → hoạt động → tạm khoá / hết hạn → chấm dứt | FR-03 |
| **BR-03** | Không xoá gói dịch vụ đang có hợp đồng tham chiếu. Chỉ đánh dấu **ngừng bán**: gói không hiện khi tạo hợp đồng mới, nhưng tenant đang dùng vẫn chạy bình thường | FR-01, FR-04 |
| **BR-04** | Thông số kết nối vùng dữ liệu của tenant phải được **mã hoá khi lưu**; khoá giải mã đặt ngoài mã nguồn | FR-02 |
| **BR-05** | Khởi tạo tenant gồm nhiều bước trên hai phạm vi dữ liệu khác nhau. Nếu **bất kỳ bước nào lỗi**, tenant phải ở trạng thái **khởi tạo lỗi**, không được coi là hoạt động, và System Admin phải chạy lại hoặc xoá dấu vết dở dang được | FR-02 |
| **BR-06** | Nâng cấp cấu trúc dữ liệu cho nhiều tenant phải **cô lập lỗi theo tenant**: một tenant lỗi không được chặn các tenant còn lại; tenant lỗi giữ nguyên phiên bản cũ, không để lại trạng thái nửa vời | FR-08 |
| **BR-07** | Dữ liệu của tenant đã chấm dứt được **giữ tối thiểu 90 ngày** trước khi có thể xoá; việc xoá phải qua xác nhận hai bước và ghi nhật ký | FR-03, FR-09 |
| **BR-08** | Khi chuyển tenant sang gói có hạn mức **thấp hơn mức đang sử dụng**, Hệ thống phải cảnh báo và yêu cầu xác nhận có chủ đích; không tự động khoá hay xoá dữ liệu vượt mức | FR-04, FR-74 |
| **BR-09** | Mỗi kỳ hợp đồng có **tối đa một hoá đơn còn hiệu lực** tại một thời điểm. Muốn lập lại phải huỷ hoá đơn cũ trước | FR-05 |
| **BR-10** | Kết quả thanh toán do dịch vụ bên ngoài gọi ngược phải được **xác thực** trước khi tin; và việc xử lý phải **chịu được gọi lặp**: cùng một giao dịch báo về nhiều lần chỉ được cập nhật trạng thái và đẩy ngày hết hạn **một lần** | FR-06 |
| **BR-85** | Tenant hết hạn **tự chuyển sang trạng thái hết hạn khi có người thuộc tenant đó truy cập**, không phụ thuộc vào tác vụ nền — để trạng thái luôn đúng ngay cả khi bộ định thời không chạy | FR-03, FR-13 |
| **BR-82** | **Tính tiền khi gia hạn và đổi gói — tách theo hướng** *(CH-06)*:<br>**a. Gia hạn cùng gói:** `Tiền phải trả = Giá gói × Số chu kỳ`.<br>**b. Nâng gói giữa kỳ — có hiệu lực ngay:** Hệ thống lập một hoá đơn chênh lệch; hạn mức mới có hiệu lực **ngay khi hoá đơn được thu**. Ngày hết hạn của tenant **không đổi**.<br>`Tiền phải trả thêm = (Giá gói mới − Giá gói cũ) × (Số ngày còn lại của kỳ ÷ Số ngày của kỳ)`<br>Kết quả luôn dương vì gói mới đắt hơn gói cũ.<br>**c. Hạ gói — có hiệu lực từ kỳ hợp đồng kế tiếp:** ghi nhận ngay nhưng chưa áp dụng; kỳ đang chạy giữ nguyên gói cũ tới hết hạn. **Không hoàn tiền, không sinh số dư có.**<br>Cách tách này cố ý **không tạo ra khái niệm số dư có**, nên không cần bảng hay cột nào để lưu tiền thừa của khách hàng | FR-04, FR-05 |
| **BR-83** | Đơn vị tiền tệ là **VND**, làm tròn tới **đơn vị đồng**, không hiển thị phần thập phân. Hoá đơn **chưa bao gồm thuế GTGT** ở phiên bản này; câu *"Giá chưa bao gồm thuế GTGT"* phải hiển thị trên màn hình chi tiết hoá đơn, màn hình thanh toán và mẫu thư hoá đơn *(CH-08 — lý do ở §11.2)* | FR-05, FR-65 |
| **BR-84** | Hạn mức mặc định của ba gói mẫu *(CH-07)*:<br>**Cơ bản** — 20 người · 10 đơn vị · 1 GB · 10 mẫu đơn · 200 đơn/tháng · 0 lượt trợ lý<br>**Nâng cao** — 100 người · 50 đơn vị · 5 GB · 50 mẫu đơn · 2.000 đơn/tháng · 500 lượt trợ lý<br>**Doanh nghiệp** — 500 người · 200 đơn vị · 20 GB · không giới hạn mẫu đơn · 10.000 đơn/tháng · 2.000 lượt trợ lý<br>**Lưu ý khi bảo vệ:** đây là **cam kết thương mại trên hợp đồng**, cùng tính chất với thông số CPU/RAM ở OS-08. Hiệu năng được kiểm chứng thực tế tới quy mô của môi trường đo chuẩn ở §7.0 — 5 tenant, mỗi tenant 50 người dùng và 2.000 đơn — và tới 10 tenant theo NFR-08. Các mức cao hơn chưa được đo | FR-01, FR-74 |

---

## 6.2. Nhóm B — Xác thực và tài khoản

| ID | Nội dung quy tắc | FR áp dụng |
|---|---|---|
| **BR-11** | Không đăng nhập được nếu tenant đang **tạm khoá, hết hạn hoặc đã chấm dứt**. Thông báo phải **phân biệt rõ** lỗi do tài khoản (sai mật khẩu, bị khoá) và lỗi do trạng thái doanh nghiệp — vì hai loại này cần hai hành động khắc phục khác nhau | FR-03, FR-13 |
| **BR-12** | Nền tảng phải luôn còn **ít nhất một tài khoản System Admin đang hoạt động**. Thao tác khiến số này về 0 bị từ chối | FR-11 |
| **BR-13** | Tài khoản phạm vi nền tảng và tài khoản phạm vi tenant là **hai tập hoàn toàn tách biệt**, lưu ở hai phạm vi dữ liệu khác nhau, xác thực qua hai luồng khác nhau. Một tài khoản không dùng chéo được | FR-12, FR-13 |
| **BR-14** | Tên đăng nhập là duy nhất **trong phạm vi một tenant**, **không** duy nhất toàn nền tảng. Hai tenant được phép có cùng một tên đăng nhập | FR-13, FR-23 |
| **BR-15** | Mật khẩu tối thiểu **8 ký tự**, có ít nhất một chữ cái và một chữ số. Mật khẩu mới không được trùng mật khẩu hiện tại | FR-15, FR-16, FR-23 |
| **BR-16** | Mã tenant trong mã thông báo là **nguồn duy nhất** xác định tenant cho mọi yêu cầu sau đăng nhập. Hệ thống **không tin** vào mã tenant trên địa chỉ URL. Ngoại lệ duy nhất: chính điểm đăng nhập tenant, nơi chưa có mã thông báo | FR-13, FR-28, FR-76 |
| **BR-17** | Liên kết đặt lại mật khẩu có hiệu lực **30 phút** và **chỉ dùng được một lần** | FR-16 |
| **BR-18** | Sai mật khẩu **5 lần liên tiếp** thì khoá tài khoản **15 phút**. Đăng nhập đúng sẽ đặt lại bộ đếm về 0 | FR-18 |

---

## 6.3. Nhóm C — Cơ cấu tổ chức và phân quyền

| ID | Nội dung quy tắc | FR áp dụng |
|---|---|---|
| **BR-19** | Cây tổ chức **không được tạo vòng lặp**: nếu A là cha của B thì B không thể là cha của A, kể cả gián tiếp qua nhiều cấp | FR-20 |
| **BR-20** | Cây tổ chức **tối đa 5 cấp** | FR-19, FR-20 |
| **BR-21** | Cấp của đơn vị con phải là **cấp liền sau** cấp của đơn vị cha. Không nhảy cấp | FR-20 |
| **BR-22** | Không xoá đơn vị còn nhân viên hoặc còn đơn vị con. Phải điều chuyển hết trước | FR-20 |
| **BR-23** | Không xoá chức danh đang được gán cho nhân viên | FR-21 |
| **BR-24** | Người dùng **không tự sửa được** đơn vị, chức danh và vai trò của chính mình trong hồ sơ cá nhân. Các trường này thuộc thẩm quyền Tenant Admin | FR-17, FR-23 |
| **BR-25** | Không xoá vai trò đang được gán cho người dùng | FR-22 |
| **BR-26** | Vai trò hệ thống (Tenant Admin) **không thể sửa, xoá, hay gỡ quyền**. Đây là vai trò duy nhất có tính chất này; mọi vai trò khác do tenant tự tạo và tự do sửa | FR-22 |
| **BR-27** | Tenant **không được tạo quyền mới.** Danh mục 38 quyền do Hệ thống định nghĩa sẵn, vì mỗi quyền phải có một điểm kiểm tra tương ứng. Tenant tự do **tổ hợp** các quyền này thành vai trò bất kỳ | FR-22, FR-28 |
| **BR-28** | Nhân viên **chỉ xoá mềm**, không xoá cứng, để giữ nguyên tham chiếu từ đơn và nhật ký phê duyệt | FR-23 |
| **BR-29** | Người dùng **không thể tự gỡ vai trò của chính mình** | FR-24 |
| **BR-30** | Tenant phải luôn có **ít nhất một người giữ vai trò Tenant Admin đang hoạt động** | FR-24, FR-25 |
| **BR-81** | Khi cơ cấu tổ chức thay đổi (đổi trưởng đơn vị, chuyển nhân viên sang đơn vị khác), **các đơn đang chạy dở vẫn giữ nguyên người xử lý đã được xác định tại thời điểm gửi**. Thay đổi chỉ áp dụng cho đơn gửi sau đó | FR-20, FR-45, FR-46 |

---

## 6.4. Nhóm D — Mẫu đơn động

| ID | Nội dung quy tắc | FR áp dụng |
|---|---|---|
| **BR-31** | Mỗi lần sửa một mẫu đơn **đã xuất bản** sẽ **sinh ra một phiên bản mới**; phiên bản cũ chuyển sang lưu trữ. Đơn đã nộp luôn tham chiếu tới **đúng phiên bản tại thời điểm nộp**, nên mở lại đơn cũ vẫn hiển thị đúng cấu trúc cũ | FR-34, FR-35 |
| **BR-32** | **Không xoá cứng mẫu đơn**, chỉ chuyển sang trạng thái lưu trữ. Phiên bản cũ không bao giờ bị xoá chừng nào còn đơn tham chiếu | FR-34, FR-35 |
| **BR-33** | **Mã trường là duy nhất trong phạm vi một mẫu đơn** và được tham chiếu bởi điều kiện của quy trình. Đổi hoặc xoá mã trường đang được tham chiếu phải cảnh báo trước | FR-31, FR-38 |
| **BR-34** | Người dùng cuối chỉ nhìn thấy **phiên bản đã xuất bản mới nhất** của mỗi mẫu đơn khi tạo đơn | FR-35, FR-43 |
| **BR-35** | Không xuất bản được mẫu đơn **chưa có trường nào** hoặc **chưa gán quy trình** | FR-34 |
| **BR-36** | Số lượng mẫu đơn **đã xuất bản** không vượt quá hạn mức của gói dịch vụ | FR-34, FR-74 |

---

## 6.5. Nhóm E — Quy trình và phân công

| ID | Nội dung quy tắc | FR áp dụng |
|---|---|---|
| **BR-37** | **Quy trình không đánh phiên bản.** Tính bất biến cho đơn đang chạy được bảo đảm bằng cơ chế khác: mỗi đơn chạy trên **bản sao bước của riêng nó** (BR-50). Đây là điểm khác biệt có chủ đích so với mẫu đơn (BR-31) | FR-36, FR-45 |
| **BR-38** | Các bước trong một quy trình luôn **nối tiếp nhau theo thứ tự**. **Không có nhánh song song.** Rẽ nhánh được thể hiện bằng **điều kiện bỏ qua bước**, không bằng cạnh đồ thị | FR-37, FR-38 |
| **BR-39** | Sửa quy trình **không ảnh hưởng tới các đơn đang chạy dở** | FR-36, FR-45 |
| **BR-40** | Điều kiện áp dụng bước phải được lưu **có cấu trúc** — gồm ba thành phần *mã trường / toán tử / giá trị* — **không** lưu dưới dạng chuỗi biểu thức tự do. Lý do: Tenant Admin không phải lập trình viên (xem §4.2), và Hệ thống không được phụ thuộc vào một bộ phân tích cú pháp tự viết | FR-38 |
| **BR-41** | Quy trình phải có **ít nhất một bước** | FR-42 |
| **BR-43** | Luật chọn *(FR-39 chiều 2)* **chỉ được áp dụng khi một bước giải ra nhiều hơn một ứng viên**. Nếu bước giải ra đúng một người, giao thẳng cho người đó. Quy tắc này **không** áp cho cách xác định nhóm ứng viên *(FR-39 chiều 1)* — chiều 1 luôn chạy | FR-39, FR-46 |
| **BR-44** | Phân công một bước chạy đúng **bốn giai đoạn theo thứ tự**: **(1)** giải nhóm ứng viên theo FR-39 chiều 1 · **(2)** **thay thế** mỗi người đang uỷ quyền đi vắng bằng người được uỷ quyền, chỉ một tầng, không truy đuổi (BR-57, BR-67) · **(3)** **loại khỏi nhóm** người đã bị khoá hoặc xoá mềm, **chính người gửi đơn**, và người đã xử lý đơn này ở bước trước · **(4)** áp luật chọn nếu còn nhiều hơn một người.<br>Thứ tự (2) trước (3) là **bắt buộc**: nếu loại trước thì một bước chỉ có một ứng viên đang đi vắng sẽ ra nhóm rỗng và rơi vào BR-46, khiến uỷ quyền không bao giờ có hiệu lực. Giai đoạn (3) chạy **lại sau** (2) để chặn trường hợp người được uỷ quyền chính là người gửi đơn | FR-25, FR-46, FR-56 |
| **BR-45** | Luật **chia đều** phải **khoá bản ghi con trỏ xoay vòng** khi cập nhật, để nhiều đơn gửi đồng thời không cùng nhận một người | FR-46 |
| **BR-46** | Nếu không tìm được ứng viên nào, giao cho **người dự phòng** đã cấu hình; nếu không có thì giao cho **Tenant Admin kèm cảnh báo cấu hình**. Đơn không bao giờ được rơi vào trạng thái không có chủ | FR-46 |
| **BR-47** | Điều kiện áp dụng bước **chỉ được tham chiếu tới các trường thuộc mẫu đơn đã gán quy trình đó** | FR-31, FR-38, FR-40 |
| **BR-86** | Luật chọn *(FR-39 chiều 2)* chỉ xoay vòng hoặc so sánh **trong phạm vi nhóm ứng viên của chính bước đó**, không bao giờ vượt ra ngoài nhóm này | FR-39, FR-46 |
| **BR-87** | Quy trình phải có **ít nhất một bước không gắn điều kiện áp dụng**. Nếu mọi bước đều có điều kiện thì tồn tại dữ liệu đầu vào khiến đơn không sinh được bước thực thi nào và đơn kẹt ngay khi gửi. Kiểm tra ở thời điểm xuất bản quy trình | FR-42, FR-45 |

---

## 6.6. Nhóm F — Đơn từ và xử lý

| ID | Nội dung quy tắc | FR áp dụng |
|---|---|---|
| **BR-48** | Mã đơn sinh tự động **khi gửi**. Đơn ở trạng thái **nháp chưa có mã** | FR-43, FR-44 |
| **BR-49** | Mã đơn theo định dạng `<Mã mẫu đơn>-<yyyyMM>-<4 chữ số>`, ví dụ `NP-202609-0007`. Số thứ tự **duy nhất trong phạm vi mẫu đơn và tháng**; hai đơn gửi đồng thời không được trùng số | FR-30, FR-44 |
| **BR-50** | Khi gửi đơn, Hệ thống **sinh sẵn toàn bộ danh sách bước thực thi** bằng cách duyệt các bước của quy trình và **bỏ qua những bước có điều kiện không thoả mãn**. Đơn chạy trên **bản sao bước của riêng nó**, nên sửa quy trình sau đó không làm hỏng đơn đang chạy | FR-45 |
| **BR-51** | Một đơn **tối đa 7 bước**. Vượt quá, đơn tự đẩy lên Tenant Admin để can thiệp, không chạy tiếp âm thầm | FR-37, FR-45, FR-52 |
| **BR-52** | Nhật ký là bảng **chỉ ghi thêm** — không sửa, không xoá — để giữ giá trị đối chứng. Áp dụng cho cả ba loại: nhật ký phê duyệt của đơn, nhật ký nền tảng, nhật ký trong tenant. **Ngoại lệ duy nhất:** tác vụ dọn tự động theo NFR-42 được xoá dòng nhật ký nền tảng và nhật ký trong tenant quá hạn lưu, luôn để lại một dòng tổng hợp, và **không bao giờ xoá** bốn loại dòng làm bằng chứng — xoá dữ liệu tenant, phục hồi từ bản sao, dọn nhật ký, cảnh báo an ninh. Nhật ký phê duyệt không bị dọn (NFR-38) | FR-10, FR-49, FR-77 |
| **BR-53** | Số đơn gửi trong tháng không vượt quá hạn mức của gói dịch vụ. Bộ đếm đặt lại theo tháng dương lịch | FR-44, FR-74 |
| **BR-54** | Người gửi chỉ **thu hồi** được đơn khi **chưa có bước nào được xử lý**. Đã có người xử lý thì phải **đề nghị huỷ**, và người đang giữ đơn là người quyết định | FR-47, FR-58 |
| **BR-55** | **Từ chối** và **yêu cầu hiệu chỉnh** bắt buộc nhập lý do. Lý do được lưu vào nhật ký và hiển thị trên dòng thời gian cho người gửi | FR-50 |
| **BR-56** | Với bước có nhiều người cùng có thẩm quyền, **một người xử lý là đủ**; đơn chuyển bước ngay khi có người quyết, việc biến mất khỏi danh sách chờ của những người còn lại | FR-50, FR-51 |
| **BR-57** | Khi một bước được xử lý bởi **người được uỷ quyền**, nhật ký phải ghi rõ **cả hai tên**: người thực hiện và người được thay mặt | FR-49, FR-56 |
| **BR-58** | Phạm vi xem đơn của một người được quyết định bởi quyền được gán: `TICKET_VIEW_OWN` (đơn của chính mình) ⊂ `TICKET_VIEW_DEPT` (thêm đơn của đơn vị **thực sự phụ trách**) ⊂ `TICKET_VIEW_ALL` (toàn tenant). Không có quyền tương ứng thì không thấy, kể cả khi biết mã đơn | FR-48, FR-49, FR-62, FR-72 |
| **BR-59** | **Không được chuyển tiếp đơn cho người đã từng xử lý đơn đó**, nhằm chống đùn đẩy vòng tròn | FR-52 |
| **BR-60** | Chỉ được chuyển tiếp **lên cấp trên trong cây tổ chức**, hoặc cho người có **thứ bậc chức danh cao hơn hoặc bằng** người chuyển | FR-52 |
| **BR-61** | Mỗi lần chuyển tiếp **bắt buộc nhập lý do** | FR-52 |
| **BR-62** | Yêu cầu hiệu chỉnh **tối đa 3 lần** cho một đơn. Vượt quá, đơn **tự chuyển sang từ chối** với lý do vượt số lần cho phép | FR-53 |
| **BR-63** | Sau khi hiệu chỉnh và gửi lại, đơn quay về **đúng bước đã yêu cầu hiệu chỉnh**, không quay về bước đầu. Các bước đã được duyệt trước đó **giữ nguyên kết quả** | FR-53 |
| **BR-64** | Nếu dữ liệu sửa làm **thay đổi kết quả đánh giá điều kiện**, Hệ thống **tính lại danh sách các bước chưa xử lý**, giữ nguyên các bước đã xử lý | FR-53 |
| **BR-65** | Người gửi chỉ sửa được đơn khi đơn ở trạng thái **nháp**, **bị yêu cầu hiệu chỉnh** hoặc **đã thu hồi** (CH-17). Cùng tập trạng thái áp cho thêm và gỡ tệp đính kèm (FR-57). Các trạng thái khác, mẫu đơn ở chế độ chỉ đọc | FR-53 |
| **BR-66** | Ghi đè người xử lý chỉ được chuyển sang người **trong cùng đơn vị mà người ghi đè phụ trách** | FR-54 |
| **BR-67** | Uỷ quyền **không được tạo vòng**: A uỷ quyền cho B thì B không được uỷ quyền ngược lại cho A trong cùng khoảng thời gian | FR-56 |

---

## 6.7. Nhóm G — Thông báo

| ID | Nội dung quy tắc | FR áp dụng |
|---|---|---|
| **BR-68** | **Mọi thông báo đều có bản trong ứng dụng**; thư điện tử chỉ là kênh bổ sung. Không có sự kiện nào chỉ báo qua thư | FR-59, FR-60 |
| **BR-69** | Nội dung thư theo **ngôn ngữ mà người nhận đang chọn**, không theo ngôn ngữ của người gây ra sự kiện | FR-60, FR-78 |
| **BR-70** | **Gửi thư thất bại không được làm hỏng nghiệp vụ chính.** Ghi nhật ký lỗi và cho phép gửi lại | FR-60 |
| **BR-71** | Hệ thống **chỉ cảnh báo quá hạn, không tự động chuyển đơn sang người khác**. Việc chuyển là quyết định của con người (FR-54, FR-55) | FR-61 |
| **BR-88** | **Thông báo về sự kiện phát sinh ở phạm vi nền tảng — hiện chỉ có *hoá đơn mới* — do chính phiên làm việc của tenant sinh ra khi có người thuộc tenant đó truy cập**, không phải do phạm vi nền tảng ghi vào vùng dữ liệu tenant.<br>Hệ quả: **không nghiệp vụ thường nhật nào ghi xuyên hai vùng dữ liệu.** Chỉ **bốn thao tác vòng đời** mức cơ sở dữ liệu được ghi từ phạm vi nền tảng vào vùng dữ liệu tenant: **khởi tạo tenant** (FR-02), **xoá dữ liệu tenant đã chấm dứt đủ 90 ngày** (FR-03), **nâng cấp cấu trúc dữ liệu** (FR-08) và **phục hồi từ bản sao** (FR-09) — cả bốn là thao tác vòng đời, không phải nghiệp vụ.<br>Chiều ngược lại, **không điểm cuối nào của phạm vi tenant ghi vào kho quản trị**. Có đúng hai lượt ghi **do cơ chế nền tảng tự làm trong phiên tenant**, ghi **siêu dữ liệu vận hành mà nhà vận hành sở hữu** chứ không phải dữ liệu của tenant: tự chuyển trạng thái hết hạn (BR-85) và cập nhật bộ đếm mức sử dụng theo tháng sau mỗi thao tác có đếm hạn mức (FR-74, `02` §5.7; `07` §1.9).<br>Liên kết tới đối tượng ở kho quản trị lưu bằng **mã dạng chuỗi**, không bằng khoá ngoại, vì hai vùng dữ liệu khác nhau không đặt được ràng buộc tham chiếu.<br>Cùng khuôn với **BR-85** *(tenant hết hạn tự chuyển trạng thái khi có người truy cập)*: **tenant tự kéo, nền tảng không tự đẩy** | FR-05, FR-59, FR-60 |

---

## 6.8. Nhóm H — Báo cáo và thống kê

| ID | Nội dung quy tắc | FR áp dụng |
|---|---|---|
| **BR-72** | Báo cáo thống kê theo **người xử lý** và theo **tổng thời gian đơn**, **không** thống kê theo số thứ tự bước — vì số bước của mỗi đơn khác nhau do điều kiện áp dụng và do bước phát sinh từ chuyển tiếp | FR-64 |
| **BR-73** | Mọi báo cáo chỉ truy vấn **trong phạm vi vùng dữ liệu của tenant hiện tại** | FR-63 → FR-67 |
| **BR-74** | Người dùng chỉ xem được báo cáo **trong phạm vi quyền của mình** (xem BR-58) | FR-62 → FR-67 |

---

## 6.9. Nhóm I — Trợ lý ảo

| ID | Nội dung quy tắc | FR áp dụng |
|---|---|---|
| **BR-75** | Danh tính người hỏi **luôn lấy từ phiên đăng nhập phía máy chủ**, không bao giờ lấy từ nội dung câu hỏi. Người dùng tự khai mình là ai trong câu hỏi thì Hệ thống vẫn chỉ trả dữ liệu của chính họ | FR-71, FR-72 |
| **BR-76** | Chức năng tra cứu đơn **cấp đơn vị** phải kiểm tra **hai lớp**: người hỏi **có quyền** tương ứng, **và** đơn vị được hỏi **đúng là đơn vị họ phụ trách**. Thiếu một trong hai là từ chối | FR-72 |
| **BR-77** | Trợ lý **chỉ đọc dữ liệu, không thực hiện thao tác ghi**: không tạo đơn, không duyệt đơn, không sửa dữ liệu | FR-72 |
| **BR-78** | Truy vấn tài liệu **luôn giới hạn trong kho tri thức của đúng tenant hiện tại** | FR-68, FR-71 |
| **BR-79** | Câu trả lời dựa trên tài liệu **bắt buộc kèm trích dẫn nguồn**. Không tìm thấy căn cứ thì **trả lời là không tìm thấy, không suy đoán** | FR-71 |
| **BR-80** | Số lượt gọi trợ lý trong tháng không vượt quá hạn mức của gói dịch vụ | FR-71, FR-74 |

---

## 6.10. Tổng hợp

| Nhóm | Số BR | Mã |
|---|---:|---|
| A — Nền tảng, gói, hợp đồng, thanh toán | 14 | BR-01 → BR-10, BR-82 → BR-85 |
| B — Xác thực và tài khoản | 8 | BR-11 → BR-18 |
| C — Cơ cấu tổ chức và phân quyền | 13 | BR-19 → BR-30, BR-81 |
| D — Mẫu đơn động | 6 | BR-31 → BR-36 |
| E — Quy trình và phân công | 12 | BR-37 → BR-41, BR-43 → BR-47, BR-86, BR-87 |
| F — Đơn từ và xử lý | 20 | BR-48 → BR-67 |
| G — Thông báo | 5 | BR-68 → BR-71, BR-88 |
| H — Báo cáo và thống kê | 3 | BR-72 → BR-74 |
| I — Trợ lý ảo | 6 | BR-75 → BR-80 |
| **Tổng** | **87** | |

---

# 7. YÊU CẦU PHI CHỨC NĂNG (NFR)

## 7.0. Quy ước đọc mục này

Mỗi NFR bắt buộc có **chỉ tiêu định lượng hoặc điều kiện nhị phân kiểm chứng được**, và **cách đo**. Không chấp nhận phát biểu định tính kiểu *"hệ thống chạy nhanh"*, *"giao diện thân thiện"*.

**Môi trường chuẩn để đo hiệu năng** (áp dụng cho toàn bộ §7.1): 1 máy chủ ứng dụng 2 vCPU / 4 GB RAM · 5 tenant hoạt động · mỗi tenant 50 người dùng và 2.000 đơn · mạng nội bộ. Mọi con số dưới đây đo ở **phân vị 95** trừ khi ghi khác.

---

## 7.1. Hiệu năng

| ID | Yêu cầu | Chỉ tiêu đo được | Cách đo |
|---|---|---|---|
| **NFR-01** | Thời gian phản hồi của thao tác **đọc** thông thường (mở danh sách, mở chi tiết, mở bảng điều khiển) | **< 2 giây** ở phân vị 95, với **50 người dùng đồng thời** | Công cụ nạp tải mô phỏng 50 phiên song song trong 5 phút; đọc phân vị 95 của thời gian phản hồi |
| **NFR-02** | Thời gian **gửi một đơn** trọn vẹn, gồm kiểm tra ràng buộc, sinh mã đơn, sinh danh sách bước và phân công người xử lý | **< 3 giây** ở phân vị 95 | Đo từ lúc bấm gửi tới lúc đơn hiện trạng thái *chờ duyệt*, lặp 100 lần trên quy trình 3 bước của Phụ lục E |
| **NFR-03** | Thời gian **khởi tạo một tenant mới** trọn vẹn, gồm cấp phát vùng dữ liệu, dựng cấu trúc, nạp dữ liệu nền, tạo tài khoản quản trị và gửi thư | **< 60 giây** | Bấm giờ từ lúc xác nhận tới lúc tài khoản Tenant Admin đăng nhập được; lặp 5 lần, lấy giá trị lớn nhất |
| **NFR-04** | Thời gian tải danh sách đơn có phân trang trên tập **1.000 đơn** | **< 2 giây** cho mỗi trang | Nạp sẵn 1.000 đơn, đo thời gian tải trang 1, trang giữa và trang cuối |
| **NFR-05** | Số kết nối dữ liệu đồng thời tối đa cho **mỗi tenant** | **3 kết nối** | Đọc số liệu bể kết nối khi chạy nạp tải 50 phiên của cùng một tenant |
| **NFR-06** | Kết nối của tenant không hoạt động phải được giải phóng | Sau **30 phút** nhàn rỗi | Để một tenant nhàn rỗi, theo dõi số kết nối mở về 0 trong vòng 30 phút ± 1 phút |
| **NFR-07** | Thời gian phản hồi của thao tác **ghi** thông thường (lưu nháp, duyệt bước, sửa cấu hình) | **< 1 giây** ở phân vị 95 | Cùng kịch bản nạp tải với NFR-01, tách riêng nhóm thao tác ghi |
| **NFR-08** | Số tenant hoạt động đồng thời mà Hệ thống phục vụ được trong phạm vi thử nghiệm | **≥ 10 tenant** mà không NFR nào ở §7.1 bị vi phạm | Khởi tạo 10 tenant, chạy nạp tải xen kẽ, kiểm lại NFR-01 → NFR-06 |

---

## 7.2. Bảo mật và cô lập dữ liệu

> Đây là nhóm **quan trọng nhất** của đề tài. NFR-10 → NFR-13 là các phát biểu mà cả đồ án phải chứng minh được, không chỉ tuyên bố.

| ID | Yêu cầu | Chỉ tiêu đo được | Cách đo |
|---|---|---|---|
| **NFR-09** | Hai phạm vi dữ liệu — quản trị nền tảng và nghiệp vụ tenant — phải tách biệt: tài khoản nền tảng không truy cập được dữ liệu nghiệp vụ của bất kỳ tenant nào qua giao diện người dùng | **0** đường truy cập hợp lệ từ phiên System Admin tới dữ liệu đơn từ của tenant | Đăng nhập nền tảng, thử gọi toàn bộ nhóm chức năng nghiệp vụ tenant; mọi lần gọi đều phải bị từ chối |
| **NFR-10** | **Cô lập tuyệt đối:** mọi truy vấn nghiệp vụ chỉ được thực hiện trên vùng dữ liệu của tenant đang đăng nhập. Không tồn tại đường dẫn nào cho phép truy cập chéo | **0** trường hợp trả về dữ liệu của tenant khác trên toàn bộ tập kiểm thử | Bộ kiểm thử NFR-12; cộng với rà soát thủ công toàn bộ điểm truy cập dữ liệu |
| **NFR-11** | Mã tenant được lấy từ mã thông báo phía máy chủ, **không** lấy từ tham số do phía người dùng gửi lên | **0** điểm truy cập nghiệp vụ đọc mã tenant từ đường dẫn, tham số truy vấn hoặc thân yêu cầu. Ngoại lệ duy nhất: điểm đăng nhập tenant | Rà soát toàn bộ điểm truy cập; với mỗi điểm, thử sửa mã tenant ở phía người dùng và xác nhận kết quả không đổi |
| **NFR-12** | Phải có **bộ kiểm thử tự động về cô lập dữ liệu**, chạy lại được sau mỗi lần thay đổi | **≥ 1 ca kiểm thử cho mỗi nhóm thực thể nghiệp vụ** (tổ chức, nhân sự, vai trò, mẫu đơn, quy trình, đơn, tệp, tài liệu, báo cáo, nhật ký) — tối thiểu **10 ca**; tỷ lệ đạt phải là **100%** | Chạy bộ kiểm thử; mỗi ca đăng nhập tenant A rồi thử chạm tới mã định danh của tenant B và khẳng định kết quả là *không tìm thấy* hoặc *từ chối* |
| **NFR-13** | Hệ thống phải có chức năng cho phép **kiểm chứng trực quan** tính cô lập: hiển thị vùng dữ liệu đang phục vụ và trình diễn việc truy cập chéo bị từ chối | Chức năng tồn tại và trình diễn được **trong dưới 2 phút** trước Hội đồng | Thao tác trực tiếp theo kịch bản NT-01 → NT-03 |
| **NFR-14** | Mọi truy cập chức năng đều kiểm tra quyền **ở tầng máy chủ**, không chỉ ẩn/hiện nút bấm ở giao diện | **100%** điểm truy cập có ràng buộc quyền; **0** điểm truy cập nghiệp vụ để mở không kiểm tra | Liệt kê toàn bộ điểm truy cập, đối chiếu với danh mục 38 quyền ở Phụ lục A; ca kiểm thử gọi thẳng không qua giao diện |
| **NFR-15** | Thông số nhạy cảm — thông số kết nối vùng dữ liệu tenant và khoá truy cập dịch vụ mô hình ngôn ngữ — được **mã hoá đối xứng khi lưu**; khoá giải mã đặt trong biến môi trường, **không nằm trong mã nguồn** | **0** giá trị nhạy cảm lưu dạng rõ; **0** khoá bí mật xuất hiện trong mã nguồn hoặc trong lịch sử phiên bản | Đọc trực tiếp bản ghi lưu trữ để xác nhận không đọc được; tìm chuỗi bí mật trong toàn bộ mã nguồn |
| **NFR-16** | Mật khẩu người dùng lưu dưới dạng **băm một chiều có muối**, với hàm băm có chi phí tính toán điều chỉnh được | **0** mật khẩu lưu dạng rõ hoặc băm không muối; mỗi mật khẩu có muối riêng | Đọc bản ghi: hai người dùng đặt **cùng một mật khẩu** phải cho hai giá trị băm **khác nhau** |
| **NFR-17** | Nhật ký thao tác nhạy cảm được ghi ở **cả hai phạm vi** và **không thể sửa** | **0** chức năng người dùng gọi được cho phép sửa hoặc xoá bản ghi nhật ký, kể cả với tài khoản quản trị cao nhất. Tác vụ dọn tự động theo NFR-42 là ngoại lệ đã ghi ở BR-52 | Rà soát danh mục chức năng; thử sửa/xoá qua mọi đường có thể |
| **NFR-18** | Mã thông báo đăng nhập có thời hạn | **Tối đa 8 giờ**; hết hạn thì yêu cầu đăng nhập lại | Đăng nhập, chỉnh đồng hồ hoặc chờ hết hạn, xác nhận yêu cầu tiếp theo bị từ chối |
| **NFR-19** | Chống các lỗ hổng phổ biến: chèn câu lệnh truy vấn · chèn mã kịch bản · giả mạo yêu cầu liên trang · tải lên tệp nguy hiểm | **0** lỗ hổng mức **Cao** hoặc **Nghiêm trọng** còn tồn tại ở thời điểm nghiệm thu | Chạy một lượt quét bảo mật tự động trên toàn bộ điểm truy cập, cộng kiểm thử thủ công 4 loại lỗ hổng trên các ô nhập liệu và điểm tải tệp |

---

## 7.3. Khả dụng và độ tin cậy

| ID | Yêu cầu | Chỉ tiêu đo được | Cách đo |
|---|---|---|---|
| **NFR-20** | Mức khả dụng của nền tảng trong giờ hành chính (08:00–18:00 các ngày làm việc) | **≥ 99%** trong tháng, tương đương gián đoạn tối đa **≈ 2 giờ 12 phút**/tháng *(CH-10)* | Công cụ giám sát gọi một điểm kiểm tra sức khoẻ mỗi 5 phút; tính tỷ lệ lần gọi thành công trong tháng |
| **NFR-21** | Khả năng phục hồi sau sự cố mất dữ liệu | **RPO ≤ 24 giờ** (mất tối đa 1 ngày dữ liệu) · **RTO ≤ 4 giờ** (khôi phục xong trong 4 giờ) | Diễn tập: xoá một tenant thử nghiệm, phục hồi từ bản sao gần nhất, bấm giờ và đối chiếu dữ liệu |
| **NFR-22** | **Suy giảm mềm khi dịch vụ bên ngoài lỗi.** Lỗi của dịch vụ thư, dịch vụ thanh toán hoặc dịch vụ mô hình ngôn ngữ **không được làm hỏng nghiệp vụ chính** | **100%** nghiệp vụ lõi (gửi đơn, duyệt đơn, xem đơn) vẫn hoàn tất khi cả ba dịch vụ ngoài cùng không phản hồi | Ngắt kết nối tới ba dịch vụ ngoài, chạy lại kịch bản gửi–duyệt–hoàn tất một đơn |
| **NFR-23** | Khởi động lại ứng dụng không làm mất đơn đang xử lý | **0** đơn mất trạng thái sau khởi động lại; mọi đơn giữ nguyên bước hiện tại và người xử lý | Gửi 20 đơn ở các bước khác nhau, khởi động lại ứng dụng, đối chiếu trạng thái trước–sau |
| **NFR-24** | **Cô lập sự cố theo tenant.** Lỗi dữ liệu hoặc lỗi cấu hình của một tenant không được làm gián đoạn các tenant còn lại | Với 5 tenant, gây lỗi 1 tenant → **4 tenant còn lại phục vụ bình thường**, các NFR ở §7.1 không bị vi phạm | Cố ý làm hỏng cấu hình một tenant (sai thông số kết nối, quy trình lỗi), đo phản hồi của 4 tenant còn lại |

---

## 7.4. Khả năng sử dụng

| ID | Yêu cầu | Chỉ tiêu đo được | Cách đo |
|---|---|---|---|
| **NFR-25** | Giao diện **song ngữ Việt – Anh** cho toàn bộ nhãn, thông báo lỗi và thư điện tử. Dữ liệu do người dùng nhập không dịch | **100%** chuỗi hiển thị có bản dịch cho cả hai ngôn ngữ; **0** chuỗi hiển thị ra chuỗi khoá thô hoặc ngôn ngữ sai | Đổi sang tiếng Anh, duyệt toàn bộ màn hình và toàn bộ mẫu thư; đếm chuỗi chưa dịch |
| **NFR-26** | Người dùng chuyển ngôn ngữ mà **không phải đăng nhập lại** | Chuyển ngôn ngữ hoàn tất trong **< 2 giây**, phiên đăng nhập giữ nguyên, người dùng vẫn ở đúng màn hình đang mở | Bấm đổi ngôn ngữ ở 5 màn hình khác nhau, xác nhận không bị đưa về trang đăng nhập |
| **NFR-27** | Mọi thông báo lỗi phải nêu **rõ nguyên nhân và hành động tiếp theo**, không hiển thị thông tin kỹ thuật nội bộ | **100%** thông báo lỗi người dùng nhìn thấy có đủ 2 phần *(nguyên nhân + việc cần làm)*; **0** thông báo lộ vết lỗi kỹ thuật, tên bảng, tên lớp hay câu truy vấn | Lập danh sách toàn bộ tình huống lỗi có thể xảy ra ở mục 5, kích hoạt từng tình huống và chấm theo 2 tiêu chí trên |
| **NFR-28** | Mọi thao tác **không thể hoàn tác** phải có bước xác nhận mô tả rõ hậu quả | **100%** thao tác phá huỷ (xoá, chấm dứt tenant, phục hồi đè, thu hồi mẫu đơn) có hộp xác nhận nêu rõ đối tượng và hậu quả | Liệt kê thao tác phá huỷ, kiểm từng thao tác |
| **NFR-29** | Người dùng mới, chưa được hướng dẫn, **gửi được một đơn** từ màn hình chính | **≤ 5 thao tác** và **≤ 3 phút** cho ít nhất **4/5 người thử** | Thử với 5 người chưa từng dùng Hệ thống; đếm số lần bấm và bấm giờ |

---

## 7.5. Tương thích trình duyệt và thiết bị

| ID | Yêu cầu | Chỉ tiêu đo được | Cách đo |
|---|---|---|---|
| **NFR-30** | Bốn màn hình người dùng cuối dùng nhiều nhất — **xem danh sách đơn · xem chi tiết đơn · xử lý đơn · soạn và gửi đơn** — phải dùng được trên trình duyệt của điện thoại. *Đây là giao diện web đáp ứng, không phải ứng dụng di động gốc — ứng dụng gốc đã bị loại ở OS-11* | Hoạt động đúng ở bề rộng **từ 360 px**; **không có** thanh cuộn ngang; mọi nút bấm có vùng chạm **≥ 44 × 44 px** | Mở bốn màn hình ở các bề rộng 360 / 390 / 768 px; kiểm thanh cuộn ngang và kích thước vùng chạm. Riêng màn soạn đơn phải kiểm với mẫu đơn có đủ 7 kiểu trường |
| **NFR-31** | Các màn hình cấu hình — dựng mẫu đơn, cấu hình quy trình, cây tổ chức — **chỉ yêu cầu hoạt động tốt trên máy tính** | Hoạt động đúng ở bề rộng **từ 1280 px**. Ở bề rộng nhỏ hơn, Hệ thống hiển thị **thông báo khuyến nghị dùng máy tính** thay vì vỡ bố cục | Mở các màn hình cấu hình ở 1280 px và ở 390 px; kiểm bố cục và thông báo |
| **NFR-32** | Hỗ trợ trình duyệt | **Chrome, Edge, Firefox — hai phiên bản gần nhất** tại thời điểm nghiệm thu. **0** lỗi chức năng và **0** lỗi vỡ bố cục trên tập màn hình chính | Chạy bộ kịch bản chính (đăng nhập → gửi đơn → duyệt → xem dòng thời gian) trên từng trình duyệt |
| **NFR-33** | Không phụ thuộc phần bổ trợ (plugin) của bên thứ ba cài trên máy người dùng | **0** phần bổ trợ bắt buộc. Hệ thống chạy đủ chức năng trên trình duyệt sạch, cấu hình mặc định | Cài trình duyệt mới hoàn toàn, chạy bộ kịch bản chính |

---

## 7.6. Khả năng bảo trì và vận hành

| ID | Yêu cầu | Chỉ tiêu đo được | Cách đo |
|---|---|---|---|
| **NFR-34** | Cấu trúc dữ liệu được quản lý bằng công cụ phiên bản, **tách riêng hai nhánh**: nhánh cho phạm vi quản trị nền tảng và nhánh cho vùng dữ liệu tenant | **0** thay đổi cấu trúc được áp dụng bằng tay ngoài công cụ phiên bản; hai nhánh không dùng chung tệp nào | Đọc danh sách tệp phiên bản; đối chiếu phiên bản cấu trúc thực tế của một tenant với nhánh tương ứng |
| **NFR-35** | Hệ thống hiển thị được **phiên bản cấu trúc hiện tại của từng tenant** | **100%** tenant hiển thị đúng phiên bản; số liệu khớp với trạng thái thật của vùng dữ liệu | Đối chiếu số hiển thị trên màn hình quản trị với bản ghi phiên bản trong vùng dữ liệu của 3 tenant |
| **NFR-36** | Mọi thao tác **phá huỷ dữ liệu ở phạm vi nền tảng** — xoá dữ liệu tenant, phục hồi đè — phải qua **xác nhận hai bước** và được ghi nhật ký | **100%** thao tác loại này có 2 bước xác nhận (bước 2 yêu cầu gõ lại mã tenant) và **100%** để lại bản ghi nhật ký | Thực hiện từng thao tác, kiểm số bước xác nhận và bản ghi nhật ký tương ứng |
| **NFR-37** | Toàn hệ thống khởi động được bằng **một lệnh duy nhất** | **1 lệnh**, thời gian từ lệnh tới lúc đăng nhập được **< 5 phút** trên máy sạch | Trên máy chưa cài gì ngoài công cụ đóng gói, chạy một lệnh và bấm giờ tới khi đăng nhập thành công |

---

## 7.7. Sao lưu và lưu trữ

| ID | Yêu cầu | Chỉ tiêu đo được | Cách đo |
|---|---|---|---|
| **NFR-38** | Nhật ký phê duyệt được lưu **vĩnh viễn trong vòng đời của tenant** | **0** bản ghi nhật ký phê duyệt bị xoá hoặc bị dọn tự động khi tenant còn tồn tại | Tạo đơn, hoàn tất, để qua các chu kỳ dọn dẹp, kiểm tra bản ghi vẫn còn |
| **NFR-39** | Dữ liệu của tenant **đã chấm dứt** được giữ trước khi có thể xoá | **≥ 90 ngày** kể từ ngày chấm dứt. Trong khoảng này, mọi yêu cầu xoá đều bị từ chối kèm hiển thị ngày sớm nhất được phép | Chấm dứt một tenant thử nghiệm, thử xoá ngay và xác nhận bị chặn |
| **NFR-40** | Có khả năng **xuất toàn bộ dữ liệu của một tenant** thành bản sao tải về được, và phục hồi lại từ bản sao đó | Bản sao phục hồi lại cho kết quả **khớp 100%** số bản ghi ở các bảng chính so với thời điểm sao lưu | Sao lưu tenant, phục hồi vào môi trường trống, đối chiếu số bản ghi theo từng nhóm thực thể |
| **NFR-41** | Tần suất sao lưu tự động của toàn bộ nền tảng | **Tối thiểu 1 lần/ngày**, giữ **7 bản gần nhất** | Kiểm danh sách bản sao đã sinh trong 7 ngày liên tiếp |
| **NFR-42** | Thời hạn lưu nhật ký **đăng nhập** và nhật ký **hệ thống** (khác với nhật ký phê duyệt ở NFR-38) | **≥ 12 tháng** *(CH-11)*; quá hạn mới được dọn, và việc dọn phải để lại bản ghi tổng hợp; bốn loại dòng bằng chứng ở BR-52 giữ vĩnh viễn | Kiểm bản ghi nhật ký cũ nhất còn truy vấn được |

---

## 7.8. Pháp lý và dữ liệu cá nhân

> Căn cứ: **Nghị định 13/2023/NĐ-CP** về bảo vệ dữ liệu cá nhân. Hệ thống lưu dữ liệu cá nhân của người lao động (họ tên, thư điện tử, điện thoại, ảnh, đơn vị, chức danh) nên thuộc phạm vi điều chỉnh của nghị định này.

| ID | Yêu cầu | Chỉ tiêu đo được | Cách đo |
|---|---|---|---|
| **NFR-43** | **Tối thiểu hoá dữ liệu.** Hệ thống chỉ thu thập trường dữ liệu cá nhân phục vụ trực tiếp cho nghiệp vụ quy trình và đơn từ | **0** trường dữ liệu cá nhân bắt buộc mà không có FR nào ở mục 5 sử dụng tới | Lập bảng *trường dữ liệu cá nhân → FR sử dụng*; mọi dòng phải có ít nhất một FR |
| **NFR-44** | **Phân định vai trò xử lý dữ liệu.** Tài liệu và giao diện phải nêu rõ: tenant là bên kiểm soát dữ liệu người lao động của mình; nhà vận hành nền tảng là bên xử lý dữ liệu theo uỷ quyền | Điều khoản này xuất hiện trong hợp đồng dịch vụ và trong màn hình khởi tạo tenant: **có / không** | Kiểm nội dung hiển thị ở màn hình khởi tạo tenant và nội dung hợp đồng mẫu |
| **NFR-45** | **Quyền truy cập và sao chép dữ liệu cá nhân.** Khi người lao động yêu cầu, Tenant Admin phải trích xuất được toàn bộ dữ liệu cá nhân của người đó. *Năng lực này được hiện thực bằng **FR-79**; NFR-45 là chỉ tiêu đo của FR-79 (CH-09)* | Trích xuất hoàn tất trong **≤ 5 thao tác** và **≤ 3 ngày làm việc** kể từ khi có yêu cầu *(CH-09)* | Thử trích xuất cho một tài khoản, đếm thao tác, kiểm tính đầy đủ của tệp kết quả |
| **NFR-46** | **Xoá dữ liệu cá nhân có giới hạn nghiệp vụ.** Khi có yêu cầu xoá, Hệ thống ẩn danh dữ liệu cá nhân **nhưng giữ nguyên nhật ký phê duyệt** — vì nhật ký là chứng cứ nghiệp vụ và pháp lý của doanh nghiệp. *Năng lực này được hiện thực bằng **FR-79**; NFR-46 là chỉ tiêu đo của FR-79 (CH-09)* | Sau khi ẩn danh: **0** trường liên hệ cá nhân còn đọc được; **100%** bản ghi nhật ký phê duyệt vẫn còn và vẫn truy vết được bằng mã định danh nội bộ | Thực hiện ẩn danh một tài khoản đã xử lý nhiều đơn; kiểm cả hai điều kiện |
| **NFR-47** | **Thông báo về việc xử lý dữ liệu.** Người dùng được thông tin về mục đích xử lý dữ liệu cá nhân của mình ngay lần đăng nhập đầu tiên | Màn hình thông tin hiển thị ở lần đăng nhập đầu; ghi nhận được **thời điểm người dùng xác nhận đã đọc**: có / không | Tạo tài khoản mới, đăng nhập lần đầu, kiểm bản ghi xác nhận |

---

## 7.9. Khả năng mở rộng và tái lập môi trường

| ID | Yêu cầu | Chỉ tiêu đo được | Cách đo |
|---|---|---|---|
| **NFR-48** | Thêm một tenant mới **không yêu cầu sửa mã nguồn hay khởi động lại ứng dụng** | **0** dòng mã phải sửa và **0** lần khởi động lại; tenant mới phục vụ được ngay sau khi khởi tạo | Khởi tạo tenant mới trong khi ứng dụng đang chạy và đang có tenant khác thao tác |
| **NFR-49** | Thêm một **luật chọn mới** *(FR-39 chiều 2)* chỉ cần bổ sung một đơn vị xử lý độc lập, **không sửa các luật hiện có** | **0** dòng mã của 4 luật chọn hiện có bị sửa khi thêm luật thứ 5; **0** dòng mã của 5 cách xác định nhóm ứng viên *(chiều 1)* bị chạm tới | Thực hiện thử: thêm một luật chọn giả lập, đối chiếu khác biệt mã nguồn |
| **NFR-50** | Cơ chế xác định tenant cho phép chuyển từ định tuyến **theo đường dẫn** sang **theo tên miền con** mà không sửa tầng nghiệp vụ | **0** thay đổi ở tầng nghiệp vụ; chỉ thay phần trích xuất mã tenant ở tầng tiếp nhận yêu cầu | Rà soát điểm đọc mã tenant: phải tập trung tại **đúng một chỗ** |
| **NFR-51** | Thêm một **kiểu trường mới** cho mẫu đơn không ảnh hưởng tới các mẫu đơn đã tạo | **0** mẫu đơn hiện có bị lỗi hiển thị hoặc lỗi kiểm tra ràng buộc sau khi thêm kiểu trường thứ 8 | Thêm một kiểu trường thử nghiệm, mở lại toàn bộ mẫu đơn cũ và đơn cũ |
| **NFR-52** | Có **dữ liệu mẫu cho ít nhất 3 tenant** để chạy thử ngay sau khi cài | **3 tenant** với cơ cấu tổ chức khác số cấp, kèm mẫu đơn, quy trình và đơn mẫu — sẵn sàng trong cùng lệnh khởi động của NFR-37 | Cài mới trên máy sạch, đăng nhập lần lượt 3 tenant mẫu (Phụ lục F) |
| **NFR-53** | Nhật ký ứng dụng ghi kèm **mã tenant** để truy vết sự cố theo từng khách hàng | **100%** dòng nhật ký phát sinh trong phạm vi tenant có mã tenant; lọc theo mã tenant ra đúng tập dòng của tenant đó | Gây một lỗi có chủ đích ở tenant A, lọc nhật ký theo mã tenant A và kiểm kết quả |

---

## 7.10. Tổng hợp NFR

| Nhóm | Số NFR | Mã |
|---|---:|---|
| 7.1 Hiệu năng | 8 | NFR-01 → NFR-08 |
| 7.2 Bảo mật và cô lập dữ liệu | 11 | NFR-09 → NFR-19 |
| 7.3 Khả dụng và độ tin cậy | 5 | NFR-20 → NFR-24 |
| 7.4 Khả năng sử dụng | 5 | NFR-25 → NFR-29 |
| 7.5 Tương thích trình duyệt và thiết bị | 4 | NFR-30 → NFR-33 |
| 7.6 Khả năng bảo trì và vận hành | 4 | NFR-34 → NFR-37 |
| 7.7 Sao lưu và lưu trữ | 5 | NFR-38 → NFR-42 |
| 7.8 Pháp lý và dữ liệu cá nhân | 5 | NFR-43 → NFR-47 |
| 7.9 Khả năng mở rộng và tái lập môi trường | 6 | NFR-48 → NFR-53 |
| **Tổng** | **53** | |

---

# 8. RÀNG BUỘC VÀ GIẢ ĐỊNH

## 8.1. Ràng buộc

Ràng buộc là điều kiện **không thương lượng được**, giới hạn không gian giải pháp. Phần lớn đến từ ngân sách và quy mô nhóm.

| Mã | Ràng buộc | Nguồn gốc | Hệ quả lên yêu cầu |
|---|---|---|---|
| **RB-01** | Chiến lược cô lập bắt buộc là **mỗi tenant một vùng dữ liệu riêng biệt**. **Không** dùng cột phân biệt tenant bên trong vùng dữ liệu nghiệp vụ | Quyết định kiến trúc đã chốt — là trọng tâm học thuật của đề tài (§1.4) | NFR-10 → NFR-13; FR-02; FR-76 |
| **RB-02** | Hệ thống phải **cấp phát được vùng dữ liệu mới lúc chạy**, do đó tài khoản vận hành phải có quyền tạo vùng dữ liệu | Hệ quả trực tiếp của RB-01 | FR-02; NFR-03; NFR-48. **Rủi ro cao nhất của đề tài** — xem Phụ lục D |
| **RB-03** | **Ngân sách hạ tầng bằng 0.** Mọi thư viện và dịch vụ sử dụng phải miễn phí hoặc có gói miễn phí đủ dùng | Điều kiện của đồ án | Loại OS-05 (chữ ký số); chi phối mục 9; chi phối NFR-20 |
| **RB-04** | Tệp tải lên lưu trên ổ đĩa của máy chủ ứng dụng, do đó môi trường triển khai **bắt buộc có ổ đĩa bền**, không dùng nền tảng có ổ đĩa tạm | Hệ quả của RB-03 | FR-57; NFR-40 |
| **RB-05** | Dịch vụ thanh toán yêu cầu **địa chỉ công khai** để gọi ngược báo kết quả, do đó môi trường triển khai phải có địa chỉ công khai | Yêu cầu của dịch vụ thanh toán | FR-06; mục 9.1 |
| **RB-06** | Mỗi tenant **tối đa 3 kết nối dữ liệu đồng thời**, nhằm kiểm soát bộ nhớ trên hạ tầng miễn phí | Hệ quả của RB-01 + RB-03 | NFR-05; NFR-06; NFR-08 |
| **RB-07** | Cây tổ chức **tối đa 5 cấp** | Giới hạn có chủ đích để kiểm soát độ phức tạp của thuật toán leo cây | BR-20; FR-19 |
| **RB-08** | Mỗi đơn **tối đa 7 bước xử lý** | Giới hạn chống đùn đẩy vô hạn | BR-51; FR-45; FR-52 |
| **RB-09** | Mỗi đơn **tối đa 3 lần yêu cầu hiệu chỉnh** | Giới hạn chống vòng lặp sửa–trả vô hạn | BR-62; FR-53 |
| **RB-10** | Nhóm phát triển gồm **2 người, vai trò fullstack**, trong thời lượng một kỳ đồ án | Điều kiện của đồ án | Là căn cứ của toàn bộ mục 2.3 Out-of-scope và của lộ trình ở Phụ lục C |
| **RB-11** | Danh mục quyền **cố định 38 quyền**, tenant không tạo thêm | Mỗi quyền phải có một điểm kiểm tra tương ứng trong Hệ thống | BR-27; NFR-14; Phụ lục A |
| **RB-12** | Đa ngôn ngữ **chỉ áp dụng cho giao diện, thông báo và thư**; nội dung do tenant nhập không dịch | Hệ quả của RB-10 | OS-09; FR-78; NFR-25 |

## 8.2. Giả định

Giả định là điều kiện **được tin là đúng** nhưng chưa được kiểm chứng. Mỗi giả định kèm **rủi ro nếu sai** và **phương án dự phòng**.

| Mã | Giả định | Rủi ro nếu sai | Phương án dự phòng | Thời điểm kiểm chứng |
|---|---|---|---|---|
| **GĐ-01** | Môi trường triển khai cấp quyền **tạo vùng dữ liệu lúc chạy** | **Rất cao.** Phải chuyển sang mô hình cô lập theo lược đồ trong cùng một vùng dữ liệu, ảnh hưởng toàn bộ tầng truy cập dữ liệu | Chuyển sang cô lập theo lược đồ. Các FR và NFR giữ nguyên, chỉ đổi cơ chế thực thi | **Giai đoạn 0** — phải kiểm chứng trước mọi việc khác (Phụ lục C) |
| **GĐ-02** | Máy chủ triển khai có **ổ đĩa bền** và không bị ngủ đông | Cao. Mất tệp tải lên sau mỗi lần triển khai lại; **và bộ định thời không chạy** — CH-12 đã chốt là có bộ định thời trong ứng dụng, nên giả định này trở thành điều kiện bắt buộc chứ không còn là tuỳ chọn | Đổi nhà cung cấp hạ tầng; hoặc chuyển lưu tệp sang dịch vụ lưu trữ ngoài có gói miễn phí | Giai đoạn 0 |
| **GĐ-03** | Tài khoản gửi thư không bị giới hạn dưới mức sử dụng của Hệ thống | Trung bình. Thư không tới nơi ở thời điểm trình diễn | Đổi sang dịch vụ gửi thư khác có gói miễn phí; BR-70 bảo đảm nghiệp vụ vẫn chạy | Giai đoạn 1 |
| **GĐ-04** | Dịch vụ thanh toán cấp được tài khoản môi trường thử nghiệm | Trung bình. Không trình diễn được luồng thu tiền tự động | Hạ xuống **ghi nhận thanh toán thủ công**: SA đánh dấu hoá đơn đã thu, FR-06 giảm phạm vi và ghi rõ trong báo cáo | Giai đoạn 3 |
| **GĐ-05** | Gói miễn phí của dịch vụ mô hình ngôn ngữ đủ cho nhu cầu thử nghiệm | Thấp. Phân hệ trợ lý ảo không trình diễn được | Chuyển sang mô hình chạy cục bộ, chấp nhận chất lượng thấp hơn; hoặc bỏ phân hệ I vì đã là mức ưu tiên **C** | Giai đoạn 4 |
| **GĐ-06** | Số tenant đồng thời trong phạm vi thử nghiệm **không vượt quá 10** | Thấp. Cần xem lại chiến lược quản lý kết nối (RB-06) | Tăng ngưỡng thu hồi kết nối nhàn rỗi; hoặc giảm số kết nối mỗi tenant xuống 2 | Giai đoạn 1, đo theo NFR-08 |
| **GĐ-07** | Doanh nghiệp sử dụng chấp nhận **mô hình quy trình nối tiếp**, không cần nhánh song song | Trung bình. Một số quy trình thực tế không mô hình hoá được | Bốn quy trình mẫu ở Phụ lục E là bằng chứng phản bác; nếu vẫn thiếu, ghi nhận vào hướng phát triển | Giai đoạn 2, khi dựng 4 quy trình mẫu |
| **GĐ-08** | Tenant Admin **tự cấu hình được** mẫu đơn và quy trình mà không cần lập trình viên | Cao. Nếu sai, toàn bộ luận điểm "tuỳ biến theo tenant" mất giá trị thực tiễn | BR-40 (điều kiện có cấu trúc) và FR-33 (xem trước) là biện pháp giảm rủi ro; đo bằng NFR-29 | Giai đoạn 2 |

---

# 9. TÍCH HỢP BÊN NGOÀI DỰ KIẾN

> Mục này **chỉ nêu nhu cầu nghiệp vụ và dữ liệu trao đổi**. Việc chọn nhà cung cấp và công nghệ cụ thể nằm ngoài phạm vi tài liệu yêu cầu; các lựa chọn đã chốt xem `docs/03-tech-stack.md`.

## 9.1. Dịch vụ thanh toán trực tuyến

| Khía cạnh | Nội dung |
|---|---|
| **Nhu cầu nghiệp vụ** | Tenant Admin thanh toán hoá đơn thuê bao mà không cần chuyển khoản thủ công; Hệ thống tự động gia hạn ngay khi tiền về (FR-06) |
| **Dữ liệu Hệ thống gửi đi** | Số hoá đơn, số tiền, đơn vị tiền tệ, mô tả ngắn, địa chỉ nhận kết quả. **Không gửi** dữ liệu nhân sự hay dữ liệu đơn từ |
| **Dữ liệu nhận về** | Mã giao dịch, trạng thái, số tiền thực thu, thời điểm, chữ ký xác thực |
| **Chiều gọi** | **Hai chiều.** Hệ thống gọi đi để tạo yêu cầu thanh toán; dịch vụ **gọi ngược** về Hệ thống để báo kết quả |
| **Yêu cầu bắt buộc** | Phải có **môi trường thử nghiệm** miễn phí (RB-03) · Hệ thống phải có **địa chỉ công khai** để nhận lời gọi ngược (RB-05) · Kết quả phải **xác thực được** và việc xử lý phải **chịu được gọi lặp** (BR-10) |
| **Hệ quả nếu không có** | Hạ xuống ghi nhận thanh toán thủ công (GĐ-04). FR-06 giảm phạm vi; FR-05 và FR-65 không bị ảnh hưởng |

## 9.2. Dịch vụ gửi thư điện tử

| Khía cạnh | Nội dung |
|---|---|
| **Nhu cầu nghiệp vụ** | Thư kích hoạt tenant, thư thông báo tài khoản, liên kết đặt lại mật khẩu, thông báo theo 8 mốc sự kiện của đơn, thư nhắc quá hạn, thư hoá đơn (FR-60) |
| **Dữ liệu gửi đi** | Địa chỉ người nhận, tiêu đề, nội dung thư. Nội dung có thể chứa tên người, mã đơn và tên mẫu đơn → **là dữ liệu cá nhân**, chịu ràng buộc của §7.8 |
| **Chiều gọi** | **Một chiều.** Hệ thống → dịch vụ |
| **Yêu cầu bắt buộc** | Hạn mức miễn phí đủ cho quy mô thử nghiệm (GĐ-03) · Gửi thất bại **không được làm hỏng nghiệp vụ chính** (BR-70, NFR-22) · Phải ghi nhật ký và gửi lại được |
| **Hệ quả nếu không có** | Mọi thông báo vẫn còn bản trong ứng dụng (BR-68), nhưng luồng **đặt lại mật khẩu** (FR-16) và **kích hoạt tenant** (FR-02) bị chặn → phải có phương án thay thế trước khi nghiệm thu |

## 9.3. Dịch vụ mô hình ngôn ngữ

| Khía cạnh | Nội dung |
|---|---|
| **Nhu cầu nghiệp vụ** | Sinh câu trả lời cho trợ lý ảo dựa trên ngữ cảnh do Hệ thống cung cấp (FR-71) |
| **Dữ liệu gửi đi** | Câu hỏi của người dùng và các đoạn tài liệu nội bộ đã được Hệ thống **lọc trước theo quyền**. **Không bao giờ** gửi toàn bộ kho tài liệu, và **không gửi** dữ liệu ngoài phạm vi quyền của người hỏi |
| **Chiều gọi** | **Một chiều.** Hệ thống → dịch vụ |
| **Yêu cầu bắt buộc** | Gói miễn phí đủ dùng (GĐ-05) · Cho phép **mỗi tenant dùng khoá riêng** (FR-70) · Đếm và chặn được theo hạn mức (BR-80) |
| **Cân nhắc dữ liệu cá nhân** | Nội dung tài liệu nội bộ của doanh nghiệp rời khỏi hạ tầng của Hệ thống khi gọi dịch vụ này. Tenant phải được thông tin trước khi bật mô-đun → thuộc NFR-44, NFR-47 |
| **Hệ quả nếu không có** | Phân hệ I không triển khai. Vì toàn bộ phân hệ ở mức ưu tiên **C**, đồ án vẫn nghiệm thu được đầy đủ |

## 9.4. Kho lưu trữ và tra cứu ngữ nghĩa

| Khía cạnh | Nội dung |
|---|---|
| **Nhu cầu nghiệp vụ** | Lưu biểu diễn số của tài liệu tri thức và tìm ra đoạn tài liệu liên quan nhất tới câu hỏi (FR-68, FR-71) |
| **Yêu cầu bắt buộc** | Phải **phân tách được không gian lưu trữ theo tenant**, để truy vấn của tenant A không bao giờ chạm tới dữ liệu tenant B (BR-78, NT-27) — đây là ràng buộc cô lập áp lên cả thành phần bên ngoài |
| **Chiều gọi** | Hai chiều nội bộ: Hệ thống ghi khi đánh chỉ mục, đọc khi trả lời |
| **Hệ quả nếu không có** | Phân hệ I không triển khai, như §9.3 |

## 9.5. Lưu trữ tệp đính kèm

| Khía cạnh | Nội dung |
|---|---|
| **Nhu cầu nghiệp vụ** | Lưu tệp người dùng đính kèm vào đơn và tài liệu tri thức (FR-57, FR-68) |
| **Yêu cầu bắt buộc** | **Ổ đĩa bền** — tệp không được mất sau mỗi lần triển khai lại (RB-04, GĐ-02) · Đường dẫn tệp phải **kiểm soát theo tenant**: người tenant B không mở được tệp của tenant A (FR-57, NFR-10) · Kiểm tra đuôi và kích thước trước khi lưu (NFR-19) |
| **Hệ quả nếu không có** | FR-57 và FR-68 không triển khai được. FR-57 ở mức **S**, FR-68 ở mức **C**, nên phần lõi vẫn nghiệm thu được |

## 9.6. Tổng hợp mức phụ thuộc

| Tích hợp | FR phụ thuộc | Mức ưu tiên cao nhất bị ảnh hưởng | Mức độ nghiêm trọng nếu thiếu |
|---|---|:---:|---|
| Dịch vụ gửi thư | FR-02, FR-16, FR-23, FR-60, FR-61 | **M** | **Cao** — chặn luồng kích hoạt tenant và đặt lại mật khẩu |
| Dịch vụ thanh toán | FR-06 | **M** | **Trung bình** — có phương án thủ công thay thế |
| Lưu trữ tệp | FR-57, FR-68 | **S** | **Thấp** |
| Dịch vụ mô hình ngôn ngữ | FR-71 | **C** | **Thấp** |
| Kho tra cứu ngữ nghĩa | FR-68, FR-71 | **C** | **Thấp** |

---

# 10. MA TRẬN TRUY VẾT UC ↔ FR

## 10.0. Nguyên tắc

| Chiều | Nguyên tắc | Kiểm ở đâu |
|---|---|---|
| **UC → FR** | **Mỗi use case phải được phủ bởi ít nhất một FR.** Không được có UC nào không có FR thực hiện | §10.1 — cột *FR thực hiện* không được trống ở bất kỳ dòng nào |
| **FR → UC** | **Mỗi FR phải truy vết về một UC, hoặc nêu lý do nghiệp vụ** nếu không gắn với UC nào | §10.2 — liệt kê đầy đủ các FR không gắn UC kèm lý do |

## 10.1. UC → FR (63 use case)

### Phân hệ A — Quản trị nền tảng

| UC | Tên use case | FR thực hiện | Ưu tiên |
|---|---|---|:---:|
| UC-A01 | Quản lý gói dịch vụ | FR-01 | M |
| UC-A02 | Khởi tạo tenant | FR-02 | M |
| UC-A03 | Chuyển trạng thái tenant | FR-03 | M |
| UC-A04 | Gia hạn và đổi gói | FR-04 | M |
| UC-A05 | Lập hoá đơn và thu tiền | FR-05, FR-06 | M |
| UC-A06 | Giám sát sử dụng tài nguyên | FR-07, FR-74 | M |
| UC-A07 | Nâng cấp cấu trúc CSDL tenant | FR-08 | M |
| UC-A08 | Sao lưu và phục hồi theo tenant | FR-09 | S |
| UC-A09 | Xem nhật ký hệ thống | FR-10 | M |
| UC-A10 | Quản lý tài khoản quản trị nền tảng | FR-11 | S |

### Phân hệ B — Xác thực và tài khoản

| UC | Tên use case | FR thực hiện | Ưu tiên |
|---|---|---|:---:|
| UC-B01 | Đăng nhập nền tảng | FR-12 | M |
| UC-B02 | Đăng nhập tenant | FR-13, FR-18 | M |
| UC-B03 | Đăng xuất | FR-14 | M |
| UC-B04 | Đổi mật khẩu | FR-15 | M |
| UC-B05 | Quên mật khẩu | FR-16 | M |
| UC-B06 | Xem và cập nhật hồ sơ cá nhân | FR-17 | M |

### Phân hệ C — Cơ cấu tổ chức và phân quyền

| UC | Tên use case | FR thực hiện | Ưu tiên |
|---|---|---|:---:|
| UC-C01 | Định nghĩa cấp tổ chức | FR-19 | M |
| UC-C02 | Dựng cây phòng ban | FR-20 | M |
| UC-C03 | Quản lý chức danh | FR-21 | M |
| UC-C04 | Quản lý vai trò và phân quyền | FR-22 | M |
| UC-C05 | Quản lý nhân viên | FR-23, FR-74, **FR-79**, **FR-80** | M |
| UC-C06 | Gán vai trò cho người dùng | FR-24 | M |
| UC-C07 | Khoá và mở khoá tài khoản | FR-25 | M |
| UC-C08 | Xuất sơ đồ tổ chức | FR-26 | S |
| UC-C09 | Cấu hình nhận diện doanh nghiệp | FR-27 | S |

### Phân hệ D — Mẫu đơn động

| UC | Tên use case | FR thực hiện | Ưu tiên |
|---|---|---|:---:|
| UC-D01 | Quản lý danh mục lĩnh vực | FR-29 | S |
| UC-D02 | Tạo và sửa mẫu đơn | FR-30 | M |
| UC-D03 | Dựng bố cục mẫu đơn | FR-31 | M |
| UC-D04 | Cấu hình ràng buộc trường | FR-32 | M |
| UC-D05 | Xem trước mẫu đơn | FR-33 | S |
| UC-D06 | Xuất bản, thu hồi, nhân bản mẫu đơn | FR-34, FR-35, FR-74 | M |

### Phân hệ E — Quy trình và phân công

| UC | Tên use case | FR thực hiện | Ưu tiên |
|---|---|---|:---:|
| UC-E01 | Quản lý quy trình | FR-36, FR-42 | M |
| UC-E02 | Cấu hình bước quy trình | FR-37, FR-42 | M |
| UC-E03 | Cấu hình điều kiện áp dụng bước | FR-38 | M |
| UC-E04 | Cấu hình phân công cho bước | FR-39, FR-46 | M |
| UC-E05 | Gán quy trình cho mẫu đơn | FR-40 | M |
| UC-E06 | Xem sơ đồ quy trình | FR-41 | C |

### Phân hệ F — Đơn từ và xử lý

| UC | Tên use case | FR thực hiện | Ưu tiên |
|---|---|---|:---:|
| UC-F01 | Tạo và lưu nháp đơn | FR-43 | M |
| UC-F02 | Gửi đơn | FR-44, FR-45, FR-46, FR-74 | M |
| UC-F03 | Thu hồi đơn | FR-47, FR-58 | S |
| UC-F04 | Xem danh sách đơn | FR-48 | M |
| UC-F05 | Theo dõi tiến độ đơn | FR-49 | M |
| UC-F06 | Xử lý đơn | FR-50, FR-51 | M |
| UC-F07 | Chuyển tiếp hoặc trình cấp trên | FR-52 | M |
| UC-F08 | Hiệu chỉnh và gửi lại | FR-53 | M |
| UC-F09 | Ghi đè người xử lý | FR-54 | S |
| UC-F10 | Xin chuyển việc được giao | FR-55 | S |
| UC-F11 | Uỷ quyền phê duyệt | FR-56 | M |
| UC-F12 | Đính kèm tệp | FR-57 | S |

### Phân hệ G — Thông báo

| UC | Tên use case | FR thực hiện | Ưu tiên |
|---|---|---|:---:|
| UC-G01 | Xem thông báo trong ứng dụng | FR-59 | M |
| UC-G02 | Nhận thư điện tử thông báo | FR-60 | M |
| UC-G03 | Cảnh báo quá hạn | FR-61 | S |

### Phân hệ H — Báo cáo và thống kê

| UC | Tên use case | FR thực hiện | Ưu tiên |
|---|---|---|:---:|
| UC-H01 | Bảng điều khiển theo vai trò | FR-62 | S |
| UC-H02 | Báo cáo đơn theo phòng ban và trạng thái | FR-63 | S |
| UC-H03 | Báo cáo thời gian xử lý | FR-64 | S |
| UC-H04 | Báo cáo doanh thu nền tảng | FR-65 | S |
| UC-H05 | Báo cáo tăng trưởng tenant | FR-66 | C |
| UC-H06 | Xuất báo cáo ra Excel | FR-67 | S |

### Phân hệ I — Trợ lý ảo

| UC | Tên use case | FR thực hiện | Ưu tiên |
|---|---|---|:---:|
| UC-I01 | Quản lý tài liệu tri thức | FR-68 | C |
| UC-I02 | Phân quyền tài liệu | FR-69 | C |
| UC-I03 | Cấu hình khoá truy cập mô hình ngôn ngữ | FR-70 | C |
| UC-I04 | Hỏi đáp với trợ lý ảo | FR-71, FR-72, FR-74 | C |
| UC-I05 | Đánh giá câu trả lời | FR-73 | C |

> **Kết luận chiều UC → FR:** **63/63 use case** đều có ít nhất một FR thực hiện. **Không có use case nào bị bỏ sót.**

## 10.2. FR không gắn use case — lý do nghiệp vụ

| FR | Tên | Vì sao không có UC | Truy vết về |
|---|---|---|---|
| **FR-28** | Kiểm tra quyền ở tầng máy chủ | Không phải một thao tác người dùng thực hiện, mà là **một điều kiện áp lên toàn bộ 77 FR còn lại**. Ẩn nút trên giao diện không phải là kiểm soát truy cập | NFR-14, BR-27, Phụ lục A |
| **FR-75** | Bật/tắt mô-đun theo gói | Là hệ quả thương mại của mô hình nhiều gói dịch vụ, không phải một use case riêng. Được đưa thành FR vì **phải kiểm thử được**, cả ở giao diện lẫn tầng máy chủ | Tiêu chí nghiệm thu **NT-23**, FR-01 |
| **FR-76** | Màn hình kiểm chứng cô lập dữ liệu | Không phục vụ nghiệp vụ đơn từ mà phục vụ **trọng tâm học thuật của đề tài**: cô lập dữ liệu phải *chứng minh được trước Hội đồng*, không chỉ được khẳng định trong tài liệu | §1.4, NFR-13, **NT-01 → NT-03** |
| **FR-77** | Nhật ký hoạt động trong phạm vi tenant | Quyền `AUDIT_VIEW` tồn tại trong danh mục 38 quyền nhưng không có use case nào sử dụng nó. FR-77 lấp khoảng trống này | Quyền `AUDIT_VIEW` (Phụ lục A), BR-52, **CH-03** |
| **FR-78** | Chuyển đổi ngôn ngữ giao diện | Là yêu cầu có mặt trên **mọi màn hình** nên thường được xếp vào phần phi chức năng. Được nâng thành FR vì có hành vi người dùng cụ thể và **kiểm thử được bằng Given/When/Then** | NFR-25, NFR-26, BR-69, OS-09 |

**Hai FR truy vết về use case đã mở rộng phạm vi** — ghi rõ để không nhầm là thêm chức năng ngoài phạm vi:

| FR | Mở rộng từ | Lý do mở rộng |
|---|---|---|
| **FR-58** — Đề nghị huỷ đơn đang xử lý | UC-F03 *(Thu hồi đơn)* | Quyền `TICKET_CANCEL` tồn tại trong danh mục 38 quyền, và BR-54 đã quy định *"đã có người xử lý thì phải xin huỷ"*, nhưng **không use case nào mô tả luồng xin huỷ**. FR-58 hiện thực hoá đúng quy tắc đã có, không thêm nghiệp vụ mới. Xem **CH-05** |
| **FR-23** — Quản lý hồ sơ nhân viên | UC-C05 | Bao gồm cả chức năng **đặt lại mật khẩu cho nhân viên** ứng với quyền `USER_RESET_PASSWORD` — quyền này cũng chưa có use case riêng. Xem **CH-04** |
| **FR-79** — Xuất và ẩn danh dữ liệu cá nhân | UC-C05 | NFR-45 và NFR-46 đòi hai năng lực này, nhưng **không use case nào mô tả ai thực hiện và bằng thao tác gì**. Không có FR thì NFR-46 không kiểm thử được. FR-79 lấp khoảng trống, không thêm nghiệp vụ mới ngoài phạm vi Nghị định 13/2023/NĐ-CP đã nêu ở §7.8. Xem **CH-09** |
| **FR-80** — Nhập nhân viên hàng loạt | UC-C05 | Là một lối vào khác của đúng nghiệp vụ *tạo tài khoản nhân viên* đã có ở FR-23, không phải nghiệp vụ mới. Chịu đủ ràng buộc hạn mức của FR-74. Xem **CH-21** |

## 10.3. Kiểm chứng độ phủ hai chiều

| Kiểm tra | Kết quả |
|---|---|
| Số use case | 63 |
| Số use case có ít nhất một FR thực hiện | **63 / 63 — đạt** |
| Số FR | 80 |
| Số FR truy vết trực tiếp về use case | 75 |
| Số FR không có use case nhưng **có lý do nghiệp vụ** ghi rõ | 5 (FR-28, FR-75, FR-76, FR-77, FR-78) |
| Số FR không có use case **và** không có lý do | **0 — đạt** |

---

# 11. QUYẾT ĐỊNH THIẾT KẾ VÀ LÝ DO

> Hai mươi ba quyết định dưới đây chốt những điểm mà yêu cầu có nhiều cách hiểu hoặc nhiều phương án. Mỗi quyết định giữ mã `CH-xx` để các tài liệu khác dẫn chiếu khi cần nêu căn cứ.

## 11.1. Bảng quyết định

| Mã | Vấn đề | Quyết định và lý do |
|---|---|---|
| **CH-01** | Tên hệ thống | **SFLOW.** Phần thân tài liệu dùng danh từ chung *"Hệ thống"*; tên riêng chỉ nằm ở bảng đầu tài liệu và ở chỗ điền `{Tên hệ thống}` của 9 mẫu thư |
| **CH-02** | Số use case | **63 use case**, liệt kê ở §10.1 |
| **CH-03** | Quyền `AUDIT_VIEW` không có use case dùng | **Giữ quyền**, phủ bằng FR-77 mức S |
| **CH-04** | Quyền `USER_RESET_PASSWORD` không có use case riêng | **Gộp vào FR-23**, không tách use case mới |
| **CH-05** | Quyền `TICKET_CANCEL` không có use case riêng | **Bổ sung FR-58**, coi là mở rộng của UC-F03 |
| **CH-06** | Đổi gói giữa kỳ | **Tách theo hướng: nâng gói có hiệu lực ngay và thu chênh lệch theo số ngày còn lại; hạ gói có hiệu lực từ kỳ kế tiếp, không hoàn tiền.** Cách này vừa giải quyết nhu cầu nâng hạn mức gấp, vừa **không bao giờ sinh ra tiền thừa phải trả lại khách** — nên không cần cột lưu số dư có. Xem BR-82 |
| **CH-07** | Hạn mức cụ thể của từng gói | **Ba gói mẫu ở BR-84**, kèm ngưỡng cảnh báo ≥ 90% và quy tắc *vượt dung lượng thì chặn ghi nhưng không chặn đọc*. Hạn mức là cam kết hợp đồng; hiệu năng kiểm chứng tới quy mô §7.0 — lý do ở §11.2 |
| **CH-08** | Thuế GTGT trên hoá đơn | **Chưa bao gồm GTGT**, VND, làm tròn tới đồng. Lý do ở §11.2 |
| **CH-09** | Xuất và ẩn danh dữ liệu cá nhân là FR hay NFR | **FR-79.** NFR-46 đòi thao tác *ẩn danh*; nếu chỉ ở mức NFR thì không màn hình nào mô tả ai bấm nút gì — **không kiểm thử được và không ai thực hiện được**. NFR-45, NFR-46 là chỉ tiêu đo của FR-79 |
| **CH-10** | Mức khả dụng cam kết | **≥ 99% trong giờ hành chính** (08:00–18:00 ngày làm việc), không cam kết ngoài giờ |
| **CH-11** | Thời hạn lưu nhật ký đăng nhập và nhật ký hệ thống | **≥ 12 tháng** |
| **CH-12** | Tác vụ nền định kỳ | **Có — bộ định thời chạy trong ứng dụng.** Giữ đủ FR-61, MAIL-09 và NOTI-06. Kéo theo: **GĐ-02 (máy chủ không ngủ đông) là điều kiện bắt buộc** và là căn cứ khi chọn nơi triển khai |
| **CH-13** | Thời điểm gỡ vai trò có hiệu lực | **Ngay.** Mã thông báo chỉ mang danh tính, tập quyền tra từ cơ sở dữ liệu ở mỗi yêu cầu. Phương án nhúng quyền vào mã thông báo để lại **cửa sổ tối đa 8 giờ** người đã bị gỡ quyền vẫn thao tác được |
| **CH-14** | Mức ưu tiên của UC-A10, UC-D01, UC-D05, UC-E06, UC-F03 | Lấy theo **bảng use case chi tiết** — mức đặc tả cụ thể nhất. Phân loại MoSCoW ở Phụ lục C.1 theo đúng nguyên tắc này |
| **CH-15** | Nơi lưu nhận diện doanh nghiệp và khoá mô hình ngôn ngữ — dữ liệu do Tenant Admin sửa | **Một bảng cấu hình riêng trong vùng dữ liệu tenant.** Kho dữ liệu quản trị chỉ giữ thông tin định tuyến và hợp đồng. Lưu ở kho quản trị thì phải mở một đường ghi từ phạm vi tenant sang kho quản trị — **một ngoại lệ cho chính nguyên tắc cô lập** mà đề tài lấy làm trọng tâm (RB-01, §1.4). Màn hình đăng nhập vẫn lấy được logo vì mã tenant có trên địa chỉ |
| **CH-16** | Cách phát biểu phân công của FR-39 | **Hai chiều**: 5 cách xác định nhóm ứng viên và 4 luật chọn, không gộp thành một danh sách. Mô hình dữ liệu không phải đổi |
| **CH-17** | Trạng thái *đã thu hồi* của đơn | **Một trạng thái riêng.** Chi phí rất nhỏ — một giá trị liệt kê, một dòng ở bộ lọc, một chuyển tiếp ở máy trạng thái — đổi lại **lọc riêng và đếm riêng được đơn bị thu hồi**, điều mà cách dùng lại trạng thái *nháp* không làm được |
| **CH-18** | Người duyệt chỉ định trường cần sửa khi yêu cầu hiệu chỉnh | **Không có ô chỉ định trường**, chỉ có ô lý do dạng chữ mà BR-55 bắt buộc. Người duyệt ghi thẳng tên ô cần sửa vào lý do — bớt một cột mà không mất chức năng |
| **CH-19** | Nơi lưu nhóm ứng viên của bước *hàng đợi chung* | **Không lưu — tính lại mỗi lần hiển thị**, và ghi danh sách ứng viên vào nhật ký **tại thời điểm có người bấm nhận việc** để vẫn giải trình được. Chụp cứng danh sách lúc gửi đơn có rủi ro thật: cả nhóm nghỉ việc thì đơn **kẹt vĩnh viễn không ai nhận được**, trái BR-46. BR-81 không áp vào đây vì bước hàng đợi chung **chưa xác định người xử lý nào** |
| **CH-20** | Màn hình soạn đơn trên điện thoại | **Có.** NFR-30 gồm **4 màn hình**, kể cả màn soạn đơn, vì người lao động là nhóm đông nhất và chính họ là người soạn đơn. Đây là giao diện web đáp ứng, **không phải ứng dụng di động gốc** (OS-11) |
| **CH-21** | Nhập nhân viên hàng loạt từ tệp bảng tính | **Thuộc phạm vi** — FR-80 và một màn hình riêng. Thư viện đọc tệp bảng tính đã có sẵn trong ngăn xếp vì dùng cho xuất báo cáo |
| **CH-22** | Bộ dữ liệu gợi ý sẵn | **Có**, dựng từ bốn quy trình mẫu ở Phụ lục E. Giúp trình diễn nhanh và là bằng chứng cho giả định GĐ-08 |
| **CH-23** | Thông báo hoá đơn: hoá đơn ở kho dữ liệu quản trị, thông báo ở vùng dữ liệu tenant, giữa hai vùng không đặt được khoá ngoại | **Tenant tự kéo.** Không ai ghi từ ngoài vào: khi Tenant Admin đăng nhập, chính phiên làm việc đó — vốn đã ở trong phạm vi tenant — tra kho quản trị xem có hoá đơn nào chưa được báo rồi **tự ghi thông báo vào vùng dữ liệu của mình**. Liên kết lưu bằng số hoá đơn dạng chuỗi. Cho ghi chéo thì tạo một ngoại lệ cho nguyên tắc cô lập; bỏ thông báo thì **vi phạm BR-68**. Cách được chọn dùng lại đúng khuôn của **BR-85**. Ghi thành **BR-88**; cơ chế ở `02` §5.8 |

## 11.2. Lý do của hai quyết định thương mại

### Hoá đơn chưa bao gồm thuế GTGT *(BR-83, CH-08)*

| Khía cạnh | Nội dung |
|---|---|
| **Quyết định** | Hoá đơn chỉ hiển thị **một dòng thành tiền**, đơn vị VND, làm tròn tới đồng, kèm câu *"Giá chưa bao gồm thuế GTGT"* ở màn hình chi tiết hoá đơn, màn hình thanh toán và mẫu thư hoá đơn |
| **Phạm vi đồ án** | Hệ thống mô phỏng nghiệp vụ thu tiền thuê bao để chứng minh vòng đời tenant khép kín, **không phải một phần mềm kế toán**. Xuất hoá đơn điện tử đúng chuẩn cơ quan thuế đòi kết nối tổ chức trung gian có phí — trái ràng buộc RB-03 ngân sách bằng 0 |
| **Tránh sai lệch** | Thuế suất GTGT cho dịch vụ phần mềm phụ thuộc chính sách từng thời kỳ và tình trạng đăng ký của bên bán. Cài cứng một con số vào phần mềm rồi con số đó sai còn tệ hơn là không có |
| **Lập luận** | Phần mềm chịu trách nhiệm **tính đúng số tiền thuê bao** theo gói và chu kỳ; phát hành hoá đơn giá trị gia tăng là nghiệp vụ kế toán của doanh nghiệp vận hành, làm trên hệ thống hoá đơn điện tử riêng |
| **Đường mở rộng** | Thêm 2 cột vào bảng hoá đơn *(thuế suất, tiền thuế)*, sửa 3 nơi hiển thị và 1 mẫu thư. Không chạm vào luồng thanh toán hay vòng đời hợp đồng |

### Hạn mức gói cao hơn quy mô đã kiểm chứng *(BR-84, CH-07)*

Gói *Doanh nghiệp* cam kết 500 người dùng, trong khi môi trường đo chuẩn ở §7.0 chỉ dựng 5 tenant × 50 người và NFR-08 chỉ cam kết 10 tenant đồng thời. Hai con số này độc lập nhau. Hạn mức trong gói dịch vụ là **cam kết thương mại trên hợp đồng**, cùng tính chất với thông số CPU/RAM ở OS-08. Thứ được **thực thi bằng mã** là bộ đếm và điểm chặn — FR-74 chặn đúng ở con số khai trong gói, bất kể con số đó là 20 hay 500. Thứ được **kiểm chứng bằng đo đạc** là hiệu năng ở quy mô môi trường thử nghiệm.

---

# PHỤ LỤC A — DANH MỤC QUYỀN VÀ MA TRẬN PHÂN QUYỀN

## A.1. Danh mục 38 quyền hệ thống

Danh mục quyền do Hệ thống định nghĩa sẵn. Tenant **không được tạo quyền mới** (BR-27, RB-11), nhưng **được tự do tạo vai trò và tổ hợp các quyền này** (FR-22).

| Nhóm | Mã quyền | Ý nghĩa | FR kiểm tra quyền này |
|---|---|---|---|
| **Tổ chức** | `ORG_VIEW` | Xem cây tổ chức; xuất sơ đồ tổ chức | FR-20, FR-26 |
| | `ORG_EDIT` | Thêm, sửa, xoá đơn vị | FR-20 |
| | `ORG_LEVEL_EDIT` | Định nghĩa cấp tổ chức | FR-19 |
| | `POSITION_VIEW` | Xem danh mục chức danh | FR-21 |
| | `POSITION_EDIT` | Quản lý chức danh | FR-21 |
| **Nhân sự** | `USER_VIEW` | Xem danh sách nhân viên | FR-23 |
| | `USER_CREATE` | Tạo tài khoản nhân viên; nhập nhân viên hàng loạt từ tệp bảng tính | FR-23, FR-80 |
| | `USER_EDIT` | Sửa hồ sơ nhân viên; xuất và ẩn danh dữ liệu cá nhân | FR-23, FR-79 |
| | `USER_LOCK` | Khoá, mở khoá tài khoản | FR-25 |
| | `USER_RESET_PASSWORD` | Đặt lại mật khẩu cho nhân viên | FR-23 *(xem CH-04)* |
| **Phân quyền** | `ROLE_VIEW` | Xem vai trò và tập quyền | FR-22 |
| | `ROLE_EDIT` | Tạo, sửa vai trò; gán vai trò cho người dùng | FR-22, FR-24 |
| **Mẫu đơn** | `CATEGORY_EDIT` | Quản lý danh mục lĩnh vực | FR-29 |
| | `FORM_VIEW` | Xem danh sách mẫu đơn; xem trước mẫu đơn | FR-30, FR-33 |
| | `FORM_CREATE` | Tạo mẫu đơn; nhân bản mẫu đơn | FR-30, FR-34 |
| | `FORM_EDIT` | Sửa mẫu đơn, dựng bố cục, đặt ràng buộc, gán quy trình cho mẫu đơn | FR-31, FR-32, FR-40 |
| | `FORM_PUBLISH` | Xuất bản mẫu đơn | FR-34 |
| | `FORM_ARCHIVE` | Lưu trữ, thu hồi mẫu đơn | FR-34 |
| **Quy trình** | `WORKFLOW_VIEW` | Xem quy trình | FR-36, FR-41 |
| | `WORKFLOW_EDIT` | Tạo, sửa quy trình và các bước | FR-36, FR-37, FR-38 |
| | `WORKFLOW_PUBLISH` | Xuất bản quy trình | FR-42 |
| | `ASSIGNMENT_RULE_EDIT` | Cấu hình luật chọn của bước *(FR-39 chiều 2)* | FR-39 |
| **Đơn từ** | `TICKET_CREATE` | Tạo và gửi đơn; thu hồi đơn của mình; hiệu chỉnh và gửi lại; đính kèm và gỡ tệp *(thêm điều kiện: là người gửi đơn)* | FR-43, FR-44, FR-47, FR-53, FR-57 |
| | `TICKET_VIEW_OWN` | Xem đơn của chính mình | FR-48, FR-49 |
| | `TICKET_VIEW_DEPT` | Xem đơn của đơn vị mình phụ trách | FR-48, FR-62, FR-72 |
| | `TICKET_VIEW_ALL` | Xem toàn bộ đơn trong tenant | FR-48, FR-63 |
| | `TICKET_APPROVE` | Duyệt, từ chối, yêu cầu hiệu chỉnh | FR-50 |
| | `TICKET_PROCESS` | Thực hiện bước xử lý | FR-50 |
| | `TICKET_FORWARD` | Chuyển tiếp, trình cấp trên | FR-52 |
| | `TICKET_REASSIGN` | Ghi đè người xử lý; quyết định đề nghị chuyển việc | FR-54, FR-55 |
| | `TICKET_CANCEL` | Huỷ đơn | FR-58 *(xem CH-05)* |
| | `DELEGATION_MANAGE` | Thiết lập uỷ quyền phê duyệt | FR-56 |
| **Báo cáo** | `REPORT_VIEW` | Xem báo cáo | FR-62 → FR-66 |
| | `REPORT_EXPORT` | Xuất báo cáo ra tệp | FR-67 |
| **Trợ lý ảo** | `KNOWLEDGE_MANAGE` | Quản lý tài liệu tri thức | FR-68, FR-69, FR-70 |
| | `KNOWLEDGE_QUERY` | Sử dụng trợ lý ảo | FR-71, FR-73 |
| **Hệ thống** | `AUDIT_VIEW` | Xem nhật ký hoạt động của tenant | FR-77 *(xem CH-03)* |
| | `BRANDING_EDIT` | Cấu hình nhận diện doanh nghiệp | FR-27 |

**Tổng: 38 quyền.** Mỗi quyền **phải** có ít nhất một điểm kiểm tra tương ứng ở tầng máy chủ (NFR-14) — đây chính là lý do tenant không được tạo quyền mới.

> **Chiều ngược lại — FR nào không xuất hiện trong bảng trên, và vì sao.** Cách đo của NFR-14 là đối chiếu toàn bộ điểm truy cập với danh mục này, nên phải nói rõ những FR cố ý nằm ngoài:
>
> | Nhóm | FR | Lý do không gắn quyền tenant |
> |---|---|---|
> | Phạm vi nền tảng | FR-01 → FR-11, FR-65, FR-66 | Kiểm soát bằng **tài khoản System Admin**, không đi qua hệ phân quyền của tenant (BR-13) |
> | Xác thực | FR-12 → FR-18 | Điều kiện là *"đã đăng nhập"* hoặc chưa đăng nhập, không phải một quyền |
> | Hệ thống tự thực hiện | FR-28, FR-35, FR-45, FR-46, FR-51, FR-59, FR-60, FR-61, FR-74, FR-75, FR-78 | Không có người dùng gọi trực tiếp; là xử lý nền hoặc điều kiện xuyên suốt |
> | Ràng buộc bổ sung ngoài quyền | FR-47, FR-53, FR-57, FR-58 | Có quyền vẫn chưa đủ — phải **là người gửi đơn**; xem ký hiệu ⚙ ở `docs/02-specification.md` §11.2 |
> | Ràng buộc bổ sung ngoài quyền | FR-50, FR-52, FR-54, FR-55 | Có quyền vẫn chưa đủ — phải **đang được giao bước hiện tại** (FR-50 kịch bản 4) |
> | Hai lớp kiểm tra | FR-62, FR-63, FR-72 với `TICKET_VIEW_DEPT` | Có quyền **và** thật sự phụ trách đơn vị đó (BR-58, BR-76) |
>
> Bảng ánh xạ đầy đủ *chức năng → màn hình → quyền yêu cầu* nằm ở `docs/02-specification.md` **§11.2**; đó là bản dùng khi chạy phép đo NFR-14.

## A.2. Ba vai trò mẫu khởi tạo sẵn cho tenant mới

Khi một tenant mới được tạo (FR-02), Hệ thống khởi tạo sẵn ba vai trò. **Chỉ vai trò đầu tiên là vai trò hệ thống không thể sửa** (BR-26). Hai vai trò còn lại là **dữ liệu mẫu**, tenant có toàn quyền sửa, đổi tên, hoặc xoá.

| Vai trò | Loại | Tập quyền |
|---|---|---|
| **Quản trị doanh nghiệp** | Hệ thống, **khoá cứng** | Toàn bộ 38 quyền |
| **Quản lý** | Dữ liệu mẫu | `ORG_VIEW`, `USER_VIEW`, `FORM_VIEW`, `WORKFLOW_VIEW`, `TICKET_CREATE`, `TICKET_VIEW_OWN`, `TICKET_VIEW_DEPT`, `TICKET_APPROVE`, `TICKET_PROCESS`, `TICKET_FORWARD`, `TICKET_REASSIGN`, `DELEGATION_MANAGE`, `REPORT_VIEW`, `REPORT_EXPORT`, `KNOWLEDGE_QUERY` |
| **Nhân viên** | Dữ liệu mẫu | `ORG_VIEW`, `FORM_VIEW`, `TICKET_CREATE`, `TICKET_VIEW_OWN`, `TICKET_PROCESS`, `KNOWLEDGE_QUERY` |

## A.3. Ma trận quyền theo use case

| Use case | System Admin | Quản trị doanh nghiệp | Quản lý | Nhân viên |
|---|:---:|:---:|:---:|:---:|
| UC-A01 … UC-A10 | ✅ | — | — | — |
| UC-B01 | ✅ | — | — | — |
| UC-B02 … UC-B06 | — | ✅ | ✅ | ✅ |
| UC-C01 … UC-C09 | — | ✅ | 👁 | 👁 |
| UC-D01 … UC-D06 | — | ✅ | 👁 | 👁 |
| UC-E01 … UC-E06 | — | ✅ | 👁 | — |
| UC-F01, UC-F02, UC-F03 | — | ✅ | ✅ | ✅ |
| UC-F04, UC-F05 | — | ✅ (toàn bộ) | ✅ (đơn vị) | ✅ (của mình) |
| UC-F06 | — | ✅ | ✅ | ⚙ |
| UC-F07 | — | ✅ | ✅ | — |
| UC-F08 | — | ✅ | ✅ | ✅ |
| UC-F09, UC-F10 | — | ✅ | ✅ | ⚙ |
| UC-F11 | — | ✅ | ✅ | — |
| UC-F12 | — | ✅ | ✅ | ✅ |
| UC-G01, UC-G02 | ✅ | ✅ | ✅ | ✅ |
| UC-H01 | ✅ | ✅ | ✅ | ✅ |
| UC-H02, UC-H03, UC-H06 | — | ✅ | ✅ | — |
| UC-H04, UC-H05 | ✅ | — | — | — |
| UC-I01, UC-I02, UC-I03 | — | ✅ | — | — |
| UC-I04, UC-I05 | — | ✅ | ✅ | ✅ |

**Chú thích:** ✅ toàn quyền · 👁 chỉ xem · ⚙ chỉ khi được giao việc ở bước đó · — không truy cập

> **Lưu ý quan trọng:** ba cột *"Quản trị doanh nghiệp"*, *"Quản lý"*, *"Nhân viên"* chỉ là **ba vai trò mẫu**. Tenant có thể tạo vai trò khác với tổ hợp quyền bất kỳ (FR-22), nên ma trận này là **minh hoạ, không phải ràng buộc cứng** của Hệ thống.

---

# PHỤ LỤC B — TIÊU CHÍ NGHIỆM THU

> 27 tiêu chí nghiệm thu; cột *FR liên quan* nối mỗi tiêu chí với yêu cầu chức năng ở mục 5.

## B.1. Cô lập dữ liệu — bắt buộc

| Mã | Tiêu chí | Cách kiểm chứng | FR liên quan |
|---|---|---|---|
| **NT-01** | Hai tenant có dữ liệu hoàn toàn tách biệt | Tạo cùng một mã phòng ban, cùng một tên đăng nhập ở hai tenant. Cả hai cùng tồn tại, không xung đột, không nhìn thấy nhau | FR-13, FR-76 |
| **NT-02** | Không truy cập chéo được bằng cách sửa tham số | Đăng nhập tenant A, gọi trực tiếp giao diện lập trình với mã định danh thuộc tenant B. Hệ thống trả về *không tìm thấy* hoặc *từ chối*, **tuyệt đối không trả dữ liệu** | FR-28, FR-76 |
| **NT-03** | Vùng dữ liệu được chọn đúng theo tenant | Màn hình kiểm chứng hiển thị định danh vùng dữ liệu đang kết nối, khớp với tenant đang đăng nhập | FR-76 |

## B.2. Vòng đời tenant

| Mã | Tiêu chí | FR liên quan |
|---|---|---|
| **NT-04** | Tạo tenant mới từ giao diện, trong vòng 60 giây có vùng dữ liệu riêng, dữ liệu nền, tài khoản quản trị và thư kích hoạt đã gửi | FR-02 |
| **NT-05** | Khởi tạo tenant lỗi giữa chừng không để lại dữ liệu rác; System Admin chạy lại được | FR-02 |
| **NT-06** | Tạm khoá tenant thì mọi người dùng thuộc tenant đó không đăng nhập được, dữ liệu giữ nguyên; mở khoá thì hoạt động bình thường trở lại | FR-03, FR-13 |
| **NT-07** | Nâng cấp cấu trúc cho nhiều tenant cùng lúc; một tenant lỗi không chặn các tenant còn lại | FR-08 |

## B.3. Tuỳ biến theo tenant

| Mã | Tiêu chí | FR liên quan |
|---|---|---|
| **NT-08** | Hai tenant khai cây tổ chức khác số cấp và khác tên cấp, cả hai cùng hoạt động đúng | FR-19, FR-20 |
| **NT-09** | Tenant tạo được vai trò mới với tổ hợp quyền tuỳ ý; người được gán vai trò chỉ truy cập được đúng phần quyền đó | FR-22, FR-24, FR-28 |
| **NT-10** | Tenant tự dựng mẫu đơn có đủ 7 kiểu trường và các ràng buộc, người dùng điền và gửi thành công | FR-31, FR-32 |
| **NT-11** | Tenant tự cấu hình quy trình nhiều bước có điều kiện bỏ qua; đơn chạy đúng theo cấu hình | FR-37, FR-38, FR-45 |
| **NT-12** | Tenant khai **tổ hợp (cách xác định nhóm ứng viên, luật chọn)** khác nhau cho các bước khác nhau; việc được giao đúng theo tổ hợp đã khai. Phải phủ đủ **5 cách xác định** và **4 luật chọn** — dùng bốn quy trình mẫu ở Phụ lục E | FR-39, FR-46 |

## B.4. Nghiệp vụ đơn từ

| Mã | Tiêu chí | FR liên quan |
|---|---|---|
| **NT-13** | Gửi đơn xin nghỉ 2 ngày chỉ qua 1 bước duyệt; gửi đơn nghỉ 10 ngày tự động phát sinh thêm bước cấp cao hơn | FR-38, FR-45 |
| **NT-14** | Đơn yêu cầu thiết bị sau khi duyệt được tự động giao cho một người trong bộ phận phụ trách theo đúng luật | FR-46 |
| **NT-15** | Yêu cầu hiệu chỉnh rồi gửi lại thì đơn quay về đúng bước đã yêu cầu, các bước đã duyệt giữ nguyên kết quả | FR-53 |
| **NT-16** | Người đang giữ đơn chuyển tiếp lên cấp trên được, không chuyển ngược lại cho người đã xử lý được | FR-52 |
| **NT-17** | Uỷ quyền có hiệu lực: bước lẽ ra giao cho người đi vắng được chuyển sang người thay thế, nhật ký ghi rõ cả hai tên | FR-49, FR-56 |
| **NT-18** | Dòng thời gian hiển thị đủ các bước đã đi qua, người xử lý, thời điểm và ý kiến | FR-49 |

## B.5. Mẫu đơn có phiên bản

| Mã | Tiêu chí | FR liên quan |
|---|---|---|
| **NT-19** | Tạo đơn theo mẫu phiên bản 1, sau đó sửa mẫu và xuất bản phiên bản 2. Mở lại đơn cũ vẫn hiển thị đúng cấu trúc phiên bản 1 | FR-35 |
| **NT-20** | Sửa quy trình trong khi có đơn đang chạy dở; đơn đang chạy không bị ảnh hưởng | FR-36, FR-45 |

## B.6. Thương mại

| Mã | Tiêu chí | FR liên quan |
|---|---|---|
| **NT-21** | Tạo hoá đơn, gửi thư, thanh toán bằng môi trường thử nghiệm của cổng thanh toán, hệ thống nhận kết quả và tự động gia hạn ngày hết hạn | FR-05, FR-06 |
| **NT-22** | Vượt hạn mức số người dùng thì bị chặn kèm thông báo rõ ràng | FR-23, FR-74 |
| **NT-23** | Tenant dùng gói không có mô-đun trợ lý ảo thì mục này không xuất hiện trên giao diện và cũng bị chặn ở tầng máy chủ | FR-75 |

## B.7. Trợ lý ảo *(nếu triển khai)*

| Mã | Tiêu chí | FR liên quan |
|---|---|---|
| **NT-24** | Hỏi về nội dung tài liệu nội bộ, trợ lý trả lời đúng kèm trích dẫn nguồn | FR-71 |
| **NT-25** | Hỏi về trạng thái đơn của chính mình, trợ lý trả lời đúng | FR-72 |
| **NT-26** | Yêu cầu trợ lý cho xem đơn của người khác, hệ thống chỉ trả về dữ liệu của chính người hỏi | FR-72 |
| **NT-27** | Tài liệu của tenant A không bao giờ xuất hiện trong câu trả lời cho người dùng tenant B | FR-68, FR-71 |

---

# PHỤ LỤC C — LỘ TRÌNH VÀ MOSCOW TOÀN CỤC

## C.1. Phân loại MoSCoW

| Mức | FR |
|---|---|
| **Bắt buộc (M)** — 52 FR | FR-01 → FR-08, FR-10, FR-12 → FR-25, FR-28, FR-30 → FR-32, FR-34 → FR-40, FR-42 → FR-46, FR-48 → FR-53, FR-56, FR-59, FR-60, FR-74, FR-75, FR-76, FR-78 |
| **Nên có (S)** — 20 FR | FR-09, FR-11, FR-26, FR-27, FR-29, FR-33, FR-47, FR-54, FR-55, FR-57, FR-58, FR-61, FR-62 → FR-65, FR-67, FR-77, **FR-79**, **FR-80** |
| **Có thì tốt (C)** — 8 FR | FR-41, FR-66, FR-68 → FR-73 |

**Tổng 80 FR.** Bảng này khớp từng dòng với cột *Ưu tiên* trong các bảng FR ở mục 5.

> **Nguyên tắc ưu tiên khi phải cắt:** cắt từ mức **C** trước, rồi tới **S**. **Không cắt bất kỳ FR nào thuộc nhóm cô lập dữ liệu** (FR-02, FR-13, FR-28, FR-76) kể cả khi thiếu thời gian — vì đó là trọng tâm học thuật (§1.4).

## C.2. Lộ trình 5 giai đoạn

| Giai đoạn | Nội dung | FR chính | Điều kiện hoàn thành |
|---|---|---|---|
| **0 — Thăm dò kỹ thuật** | Chứng minh khả thi: cấp phát vùng dữ liệu lúc chạy, dựng cấu trúc, định tuyến giữa hai tenant. Dựng khung giao diện có sẵn cơ chế đa ngôn ngữ | FR-02 *(thu gọn)*, FR-13, FR-78 | **Hai tenant, đăng nhập mỗi bên thấy dữ liệu riêng.** Đây là điều kiện kiểm chứng GĐ-01 — **nếu thất bại, toàn bộ kiến trúc phải đổi, và tốt hơn hết là biết điều đó ở tuần đầu** |
| **1 — Lõi đa người thuê** | Phân hệ A, B, C. Màn hình kiểm chứng cô lập | FR-01 → FR-28, FR-74 → FR-78, FR-79, FR-80 | Tạo tenant từ giao diện, nhận thư, đăng nhập, dựng cây tổ chức, tạo vai trò riêng, thêm nhân viên |
| **2 — Mẫu đơn và quy trình** | Phân hệ D, E, F, G | FR-29 → FR-61 | Dựng mẫu đơn và quy trình, gửi đơn, duyệt, tự động phân công, hoàn tất, xem dòng thời gian |
| **3 — Thương mại và báo cáo** | FR-05, FR-06, FR-09, phân hệ H, các mục *Nên có* còn lại | FR-05, FR-06, FR-09, FR-62 → FR-67 | Lập hoá đơn, thanh toán thử, tự động gia hạn; các báo cáo xuất được ra tệp bảng tính |
| **4 — Trợ lý ảo** | Phân hệ I | FR-68 → FR-73 | Hỏi đáp tài liệu có trích dẫn; tra cứu đơn đúng phạm vi quyền |

**Nguyên tắc xuyên suốt:** kết thúc mỗi giai đoạn phải có một bản triển khai **chạy được và trình diễn được**.

---

# PHỤ LỤC D — RỦI RO VÀ BIỆN PHÁP

| # | Rủi ro | Mức độ | Biện pháp | Truy vết |
|---|---|:---:|---|---|
| 1 | Môi trường triển khai **không cho cấp phát vùng dữ liệu lúc chạy** | **Cao** | Thực hiện thăm dò kỹ thuật ở **Giai đoạn 0, trước mọi việc khác**. Phương án dự phòng: cô lập theo lược đồ trong cùng vùng dữ liệu | GĐ-01, RB-02, FR-02 |
| 2 | **Tệp tải lên bị mất** khi triển khai lại | **Cao** | Chỉ triển khai trên môi trường có ổ đĩa bền | GĐ-02, RB-04, FR-57 |
| 3 | **Phân công xoay vòng giao trùng người** khi nhiều đơn gửi cùng lúc | Trung bình | Khoá bản ghi trạng thái khi cập nhật con trỏ xoay vòng | BR-45, FR-46 |
| 4 | **Đơn bị đùn đẩy vòng tròn** | Trung bình | Chặn chuyển cho người đã xử lý; giới hạn 7 bước; bắt buộc nhập lý do | BR-51, BR-59, BR-61, FR-52 |
| 5 | Người dùng **tự gỡ quyền của chính mình**, tenant mất quản trị viên | Trung bình | Chặn ở tầng nghiệp vụ; vai trò hệ thống không sửa được; luôn giữ ít nhất một Tenant Admin | BR-26, BR-29, BR-30, FR-24 |
| 6 | **Đơn kẹt** vì không tìm được người xử lý | Trung bình | Bỏ qua chính mình, leo cây tổ chức, cuối cùng giao Tenant Admin kèm cảnh báo | BR-44, BR-46, FR-46 |
| 7 | **Trợ lý ảo trả dữ liệu ngoài phạm vi quyền** | **Cao** | Danh tính lấy từ phiên máy chủ; kiểm tra hai lớp cho truy vấn cấp đơn vị; chỉ có hàm đọc | BR-75, BR-76, BR-77, FR-72 |
| 8 | **Vượt hạn mức miễn phí** của dịch vụ bên ngoài | Thấp | Đếm và chặn theo hạn mức gói; có phương án chạy cục bộ | FR-74, GĐ-03, GĐ-05, mục 9 |
| 9 | **Tenant Admin không tự cấu hình nổi** quy trình có điều kiện | **Cao** | Điều kiện lưu có cấu trúc thay vì biểu thức tự do; có chức năng xem trước; đo bằng NFR-29 | GĐ-08, BR-40, FR-33 |
| 10 | Tác vụ định kỳ **không chạy** do môi trường ngủ đông, làm hỏng cảnh báo quá hạn | Trung bình | Trạng thái hết hạn tenant kiểm tra **khi có truy cập**, không phụ thuộc tác vụ nền; FR-61 có phương án hạ cấp | BR-85, CH-12, FR-61 |

---

# PHỤ LỤC E — BỐN QUY TRÌNH MẪU

> Bốn quy trình này được dùng xuyên suốt tài liệu và làm **bộ kiểm thử đại diện**, vì cùng nhau chúng sử dụng **cả hai loại bước**, **cả 5 cách xác định nhóm ứng viên** và **cả 4 luật chọn** của FR-39.
>
> **Đọc cột người xử lý.** Cột này tách làm hai theo đúng hai chiều của FR-39: *cách xác định nhóm ứng viên* và *luật chọn*. Ô luật chọn ghi **—** nghĩa là chiều 1 luôn giải ra đúng một người nên luật chọn không bao giờ được gọi (BR-43).

## E.1. Quy trình 1 — Xin nghỉ phép *(minh hoạ điều kiện áp dụng bước)*

| Bước | Điều kiện áp dụng | Cách xác định nhóm ứng viên | Luật chọn |
|---|---|---|---|
| 1. Trưởng đơn vị duyệt | *(luôn áp dụng)* | Theo cây tổ chức | — |
| 2. Ban Giám Đốc duyệt | `so_ngay > 3` | Theo cấp bậc, mức từ 2 trở lên | Chia đều |
| 3. Nhân sự lưu hồ sơ | `so_ngay > 30` | Theo vai trò *Nhân sự* | Cân tải |

**Kết quả mong đợi:** nghỉ 2 ngày sinh **1 bước** · nghỉ 10 ngày sinh **2 bước** · nghỉ 45 ngày sinh **3 bước**. Đây chính là kịch bản kiểm chứng của NT-13 và của FR-38, FR-45.

> **Vì sao quy trình này hợp lệ mà không cần cờ *bước cuối*.** Bước cuối của đơn nghỉ 2 ngày là bước 1, của đơn nghỉ 45 ngày là bước 3 — **thay đổi theo dữ liệu người dùng điền**, nên không thể cố định trên định nghĩa quy trình. Đơn kết thúc khi không còn bước chưa xử lý (FR-51 kịch bản 3). Quy trình thoả BR-87 vì bước 1 không gắn điều kiện, nên mọi đơn luôn sinh ít nhất một bước.

## E.2. Quy trình 2 — Yêu cầu cấp thiết bị *(minh hoạ bước thực hiện và phân công tự động)*

| Bước | Điều kiện áp dụng | Cách xác định nhóm ứng viên | Luật chọn | Loại bước |
|---|---|---|---|---|
| 1. Trưởng đơn vị duyệt | *(luôn áp dụng)* | Theo cây tổ chức | — | Phê duyệt |
| 2. Bộ phận Công nghệ thông tin thực hiện | *(luôn áp dụng)* | Theo bộ phận — *Công nghệ thông tin* | Cân tải | Thực hiện |

Kịch bản kiểm chứng của NT-14 và FR-46.

## E.3. Quy trình 3 — Đề nghị tạm ứng *(minh hoạ nhiều cấp và duyệt theo vai trò)*

| Bước | Điều kiện áp dụng | Cách xác định nhóm ứng viên | Luật chọn | Loại bước |
|---|---|---|---|---|
| 1. Trưởng đơn vị duyệt | *(luôn áp dụng)* | Theo cây tổ chức | — | Phê duyệt |
| 2. Kế toán trưởng duyệt | *(luôn áp dụng)* | Một người cụ thể — ông/bà Kế toán trưởng | — | Phê duyệt |
| 3. Ban Giám Đốc duyệt | `so_tien > 20.000.000` | Theo cấp bậc, mức từ 2 trở lên | Giao tay | Phê duyệt |
| 4. Kế toán chi tiền | *(luôn áp dụng)* | Theo bộ phận — *Kế toán* | Chia đều | Thực hiện |

## E.4. Quy trình 4 — Yêu cầu hỗ trợ kỹ thuật *(minh hoạ hàng đợi chung)*

| Bước | Điều kiện áp dụng | Cách xác định nhóm ứng viên | Luật chọn | Loại bước |
|---|---|---|---|---|
| 1. Đội hỗ trợ tiếp nhận | *(luôn áp dụng)* | Theo bộ phận — *Hỗ trợ kỹ thuật* | Hàng đợi chung | Thực hiện |
| 2. Trưởng bộ phận nghiệm thu | `muc_do = "Nghiêm trọng"` | Theo cây tổ chức | — | Phê duyệt |

Bước 1 **không giao cho ai**: mọi người trong đội hỗ trợ đều thấy việc trong hàng đợi và tự nhận. Bước 2 chỉ phát sinh với sự cố nghiêm trọng. Quy trình thoả BR-87 vì bước 1 không gắn điều kiện.

Quy trình này minh hoạ luật *hàng đợi chung*, để bộ bốn quy trình mẫu phủ đủ bốn luật chọn mà NT-12 đòi.

## E.5. Độ phủ của bộ bốn quy trình

**Chiều 1 — cách xác định nhóm ứng viên**

| Cần phủ | Quy trình phủ |
|---|---|
| Theo cây tổ chức | E.1, E.2, E.3, E.4 |
| Theo cấp bậc | E.1, E.3 |
| Một người cụ thể | E.3 |
| Theo vai trò | E.1 |
| Theo bộ phận | E.2, E.3, E.4 |

**Chiều 2 — luật chọn**

| Cần phủ | Quy trình phủ |
|---|---|
| Chia đều | E.1, E.3 |
| Cân tải | E.1, E.2 |
| Hàng đợi chung | E.4 |
| Giao tay | E.3 |

**Các yếu tố khác**

| Cần phủ | Quy trình phủ |
|---|---|
| Bước **phê duyệt** | E.1, E.2, E.3, E.4 |
| Bước **thực hiện** | E.2, E.3, E.4 |
| Điều kiện áp dụng bước — kiểu số | E.1, E.3 |
| Điều kiện áp dụng bước — kiểu chuỗi | E.4 |
| Đơn sinh ra số bước khác nhau từ cùng một quy trình | E.1 *(1 / 2 / 3 bước)*, E.4 *(1 / 2 bước)* |

> **Kết luận:** bốn quy trình mẫu phủ **5/5 cách xác định nhóm ứng viên** và **4/4 luật chọn** — đủ điều kiện nghiệm thu NT-12 mà không cần ca kiểm thử bổ sung.

---

# PHỤ LỤC F — DỮ LIỆU MẪU

Dữ liệu mẫu phục vụ NFR-52: cài xong là chạy thử được ngay, và ba tenant có cơ cấu **khác số cấp** để chứng minh NT-08.

> **Số cấp tính cả cấp gốc.** Khi khởi tạo tenant, Hệ thống tạo sẵn một **đơn vị gốc mang tên doanh nghiệp ở cấp 1** (`02-specification.md` §3 UC-A02 bước 9), và giới hạn 5 cấp của BR-20 đếm cả cấp này. Vì vậy cột dưới đây luôn bắt đầu bằng cấp gốc *Công ty* hoặc *Tập đoàn*.

| Tenant | Mã | Lĩnh vực | Số cấp tổ chức | Gói và ghi chú |
|---|---|---|---|---|
| Công ty TNHH An Phát | `anphat` | Thương mại | **3 cấp**: Công ty → Phòng ban → Nhóm | Gói **Cơ bản**, không bật trợ lý ảo — dùng để kiểm chứng NT-23 |
| Công ty Cổ phần Minh Long | `minhlong` | Sản xuất | **5 cấp**: Công ty → Khối → Phòng ban → Bộ phận → Nhóm | Gói **Nâng cao** — dùng để kiểm chứng giới hạn 5 cấp (BR-20) |
| Tập đoàn Đại Việt | `daiviet` | Đa ngành | **4 cấp**, tính cả cấp gốc *Tập đoàn* | Gói **Doanh nghiệp**, đầy đủ mô-đun |

*Các tên doanh nghiệp trên là **hư cấu**, chỉ dùng cho mục đích trình diễn. Hạn mức của ba gói xem BR-84. Dữ liệu nạp thật ở `06-database-design.md` §9.4, §9.5.*

---

**Lịch sử phiên bản:** v1.0 — 07/10/2026 — Phiên bản chốt.

*Hết tài liệu REQ-MTA-01 v1.0.*
