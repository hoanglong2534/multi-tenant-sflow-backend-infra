# Thông tin đăng nhập SFLOW (cụm thật `sflow.io.vn`)


Cập nhật: 2026-11-19

## 1. Quản trị nền tảng (System Admin)

| Mục | Giá trị |
| --- | --- |
| URL | `https://sflow.io.vn/login` |
| Tên đăng nhập | `system_admin` |
| Mật khẩu | `system_admin@123` |

Nguồn: secret `sflow-backend-secrets` (namespace `sflow-app`), key `SFLOW_ADMIN_USERNAME` / `SFLOW_ADMIN_PASSWORD`.

## 2. Doanh nghiệp PTIT CORP (tenant `ptit`)

| Mục | Giá trị |
| --- | --- |
| URL | `https://sflow.io.vn/t/ptit/login` |
| Mã doanh nghiệp | `ptit` |
| Tên đăng nhập | `ptit_admin` |
| Mật khẩu | `ptit@1234` |

Đã đổi mới và **đối chiếu thành công với hash BCrypt** trong CSDL tenant `ptit` (`users.password_hash`). Các mật khẩu tạm thời cũ trong thư khởi tạo (`uel-pD8vCZCkrr4aSifFSeUT`, `aVXryqFDvSLtaWG1w5_J4Ns5`) **không còn hợp lệ**.

## 3. Grafana (giám sát log hệ thống)

| Mục | Giá trị |
| --- | --- |
| URL | `https://sflow.io.vn/admin/grafana/` |
| Tên đăng nhập | `admin` |
| Mật khẩu | `79ff52254e5b3a557f3e63e7abf90b52fd14` |

Nguồn: secret `grafana-admin` (namespace `sflow-observability`). Nếu mật khẩu bị đổi, lấy lại bằng:

```bash
kubectl -n sflow-observability get secret grafana-admin \
  -o jsonpath='{.data.password}' | base64 -d; echo
```

Truy cập nội bộ (dự phòng):

```bash
kubectl -n sflow-observability port-forward svc/grafana 3000:3000
# http://localhost:3000
```

## Ghi chú

- Dashboard admin báo lỗi `MSG-50` đã được sửa và deploy; API `/api/reports/admin/dashboard`, `/api/reports/admin/revenue` trả `success: true`.
- RAG đã deploy đầy đủ (key Gemini thật từ tệp `env`), tối ưu `RETRIEVAL_TOP_K=3`, `RETRIEVAL_CANDIDATES=10`.
- Các tài khoản mock (`admin` / `Sflow@2026`, `sysadmin` / `Sflow@2026`) **chỉ dùng khi chạy `npm run dev` với dữ liệu giả**, không phải tài khoản cụm thật.
